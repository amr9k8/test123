package com.adventnet.taskengine.backup;

import com.adventnet.db.adapter.BackupDBParams;
import com.adventnet.db.adapter.BackupHandler;
import com.adventnet.db.adapter.BackupRestoreException;
import com.adventnet.db.adapter.BackupResult;
import com.adventnet.db.adapter.BackupStatus;
import com.adventnet.db.adapter.BackupRestoreConfigurations.BACKUP_CONTENT_TYPE;
import com.adventnet.db.adapter.BackupRestoreConfigurations.BACKUP_MODE;
import com.adventnet.db.adapter.BackupRestoreConfigurations.BACKUP_STATUS;
import com.adventnet.db.adapter.BackupRestoreConfigurations.BACKUP_TYPE;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.DerivedTable;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.mfw.message.MessageListener;
import com.adventnet.mfw.message.Messenger;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.Scheduler;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.zoho.framework.utils.FileCleanUpTracker;
import com.zoho.framework.utils.FileUtils;
import com.zoho.mickey.ha.HAHelper;
import java.io.File;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.transaction.SystemException;

public class DbBackupTask implements Task, MessageListener {
   private static final Logger LOGGER = Logger.getLogger(DbBackupTask.class.getName());
   private static BackupHandler backupHandler;
   private DataObject backupDetailsDO = null;
   private static Properties defaultProps = new Properties();
   private static Properties backupProps = null;
   private static String backupNameSuffix = null;
   private static boolean isBackupScheduleEnabled = false;
   private static int backupFailurePolicy = 0;
   private static int backupFailed = 0;

   public DbBackupTask() {
      backupHandler = RelationalAPI.getInstance().getDBAdapter().getBackupHandler();
   }

   private Row init(Properties backupProps, BackupDBParams params) throws Exception {
      SelectQuery sq = this.getBackupDetailsSQ();
      this.backupDetailsDO = DataAccess.get(sq);
      LOGGER.log(Level.FINE, "backupDetailsDO :: {0}", this.backupDetailsDO);
      params.backupStartTime = System.currentTimeMillis();
      params.backupType = this.getCurrentBackupType(this.backupDetailsDO, backupProps, params);
      params.backupFolder = new File(backupProps.getProperty("backup.directory", "Backup"));
      params.backupLabelWaitDuration = Integer.parseInt(backupProps.getProperty("backuplabel.waitduration", "20"));
      params.remoteBackupDir = backupProps.getProperty("mssql.backup.directory");
      params.backupMode = BACKUP_MODE.ONLINE_BACKUP;
      String backupContentType = backupProps.getProperty("backup.content.type") != null ? backupProps.getProperty("backup.content.type") : "binary";
      if (backupContentType.equals("dump")) {
         params.backupContentType = BACKUP_CONTENT_TYPE.DUMP;
      } else {
         params.backupContentType = BACKUP_CONTENT_TYPE.BINARY;
      }

      Criteria c = null;
      if (HAHelper.isHAEnabled() || HAHelper.isDataBaseHAEnabled()) {
         c = new Criteria(new Column("ServerStatus", "SERVERNAME"), InetAddress.getLocalHost().getHostName(), 0);
      }

      DataObject serverStatusDO = DataAccess.get("ServerStatus", c);
      Row serverStatusRow = serverStatusDO.getRow("ServerStatus");
      Integer updatePPMStatus = (Integer)serverStatusRow.get(3);
      if (updatePPMStatus != null) {
         int ppmStatus = (Integer)serverStatusRow.get(3);
         if (ppmStatus == 6) {
            throw new RuntimeException("PPM not properly installed/reverted, hence backup is not possible.");
         }
      }

      params.zipFileName = backupProps.getProperty("zipFileName", this.getBackupZipFileName(params.backupType));
      Row newBackupDetailsRow = new Row("BackupDetails");
      newBackupDetailsRow.set("BACKUP_TYPE", params.backupType.getValue());
      newBackupDetailsRow.set("BACKUP_STARTTIME", params.backupStartTime);
      newBackupDetailsRow.set("BACKUP_STATUS", BACKUP_STATUS.BACKUP_PROCESS_STARTED.getValue());
      newBackupDetailsRow.set("BACKUP_ZIPNAME", params.zipFileName);
      newBackupDetailsRow.set("BACKUP_ZIP_CLEANED", false);
      this.backupDetailsDO.addRow(newBackupDetailsRow);
      DataAccess.update(this.backupDetailsDO);
      params.backupID = (Long)newBackupDetailsRow.get("BACKUP_ID");
      return newBackupDetailsRow;
   }

   private BACKUP_TYPE getCurrentBackupType(DataObject backupDetailsDO, Properties backupProps, BackupDBParams params) throws DataAccessException {
      int fullBackupInterval = Integer.parseInt(backupProps.getProperty("fullbackup.interval", "-1"));
      if (fullBackupInterval <= 0) {
         params.incrementalBackupEnabled = false;
         return BACKUP_TYPE.FULL_BACKUP;
      } else if (Boolean.parseBoolean(backupProps.getProperty("first.backup.after.ppm", "false"))) {
         return BACKUP_TYPE.FULL_BACKUP;
      } else {
         Row lastBackupRow = this.getLastBackupRow();
         if (lastBackupRow != null && !lastBackupRow.get(5).toString().equals(BACKUP_STATUS.RESTORED_BACKUP.toString())) {
            Row lastFullBackupRow = this.getLastFullBackupRow(backupDetailsDO);
            if (lastFullBackupRow == null) {
               LOGGER.log(Level.INFO, "Immediate Full Backup not present. So taking Full Backup");
               return BACKUP_TYPE.FULL_BACKUP;
            } else {
               long lastFullBackupID = (Long)lastFullBackupRow.get("BACKUP_ID");
               params.fullbackup_zipname = (String)lastFullBackupRow.get("BACKUP_ZIPNAME");
               params.previous_incr_backup_zipnames = "";
               String fullBackupIntervalType = backupProps.getProperty("fullbackup.intervaltype", "days");
               String backupFolder = backupProps.getProperty("backup.directory", ".." + File.separator + "Backup");
               File fullBackupFile = new File(backupFolder + File.separator + params.fullbackup_zipname);
               if (!fullBackupFile.exists()) {
                  return BACKUP_TYPE.FULL_BACKUP;
               } else if (fullBackupIntervalType.equals("days")) {
                  params.lastFullBackupStartTime = (Long)lastFullBackupRow.get("BACKUP_STARTTIME");
                  Object mt = lastFullBackupRow.get("LAST_DATAFILE_MODIFIEDTIME");
                  params.prevBackupLastDataFileModifiedTime = mt == null ? -1L : (Long)mt;
                  if (params.lastFullBackupStartTime + 86400000 * fullBackupInterval <= params.backupStartTime) {
                     return BACKUP_TYPE.FULL_BACKUP;
                  } else {
                     Row lastIncrementalBackupRow = this.getPrevSuccessfulBackupRow(backupDetailsDO);
                     LOGGER.log(Level.FINE, "lastIncrementalBackupRow :: [{0}]", lastIncrementalBackupRow);
                     if (lastIncrementalBackupRow != null) {
                        params.lastIncrementalBackupEndTime = (Long)lastIncrementalBackupRow.get("BACKUP_ENDTIME");
                        mt = lastIncrementalBackupRow.get("LAST_DATAFILE_MODIFIEDTIME");
                        params.prevBackupLastDataFileModifiedTime = mt == null ? -1L : (Long)mt;
                     }

                     Iterator iterator = backupDetailsDO.getRows("BackupDetails");

                     while (iterator.hasNext()) {
                        Row row = (Row)iterator.next();
                        long backupID = (Long)row.get("BACKUP_ID");
                        if (backupID > lastFullBackupID) {
                           params.lastIncrementalBackupEndTime = (Long)row.get("BACKUP_ENDTIME");
                           mt = row.get("LAST_DATAFILE_MODIFIEDTIME");
                           params.prevBackupLastDataFileModifiedTime = mt == null ? -1L : (Long)mt;
                           params.previous_incr_backup_zipnames = params.previous_incr_backup_zipnames
                              + (params.previous_incr_backup_zipnames.equals("") ? "" : ",");
                           params.previous_incr_backup_zipnames = params.previous_incr_backup_zipnames + (String)row.get("BACKUP_ZIPNAME");
                        }
                     }

                     return BACKUP_TYPE.INCREMENTAL_BACKUP;
                  }
               } else {
                  int incrBackupsCompleted = 0;
                  Iterator iterator = backupDetailsDO.getRows("BackupDetails");
                  if (!iterator.hasNext()) {
                     params.lastIncrementalBackupEndTime = (Long)lastFullBackupRow.get("BACKUP_ENDTIME");
                     Object mt = lastFullBackupRow.get("LAST_DATAFILE_MODIFIEDTIME");
                     params.prevBackupLastDataFileModifiedTime = mt == null ? -1L : (Long)mt;
                  } else {
                     while (iterator.hasNext()) {
                        Row row = (Row)iterator.next();
                        long backupID = (Long)row.get("BACKUP_ID");
                        if (backupID > lastFullBackupID) {
                           incrBackupsCompleted++;
                           params.lastIncrementalBackupEndTime = (Long)row.get("BACKUP_ENDTIME");
                           Object mt = row.get("LAST_DATAFILE_MODIFIEDTIME");
                           params.prevBackupLastDataFileModifiedTime = mt == null ? -1L : (Long)mt;
                           params.previous_incr_backup_zipnames = params.previous_incr_backup_zipnames
                              + (params.previous_incr_backup_zipnames.equals("") ? "" : ",");
                           params.previous_incr_backup_zipnames = params.previous_incr_backup_zipnames + (String)row.get("BACKUP_ZIPNAME");
                        }
                     }
                  }

                  return incrBackupsCompleted < fullBackupInterval ? BACKUP_TYPE.INCREMENTAL_BACKUP : BACKUP_TYPE.FULL_BACKUP;
               }
            }
         } else {
            return BACKUP_TYPE.FULL_BACKUP;
         }
      }
   }

   private Row getPrevSuccessfulBackupRow(DataObject backupDetailsDO) throws DataAccessException {
      Row lastIncrBackupRow = null;
      Iterator iterator = backupDetailsDO.getRows("BackupDetails");

      while (iterator.hasNext()) {
         lastIncrBackupRow = (Row)iterator.next();
      }

      return lastIncrBackupRow;
   }

   private Row getLastBackupRow() throws DataAccessException {
      SelectQuery sq = new SelectQueryImpl(Table.getTable("BackupDetails"));
      sq.addSelectColumn(Column.getColumn("BackupDetails", "*"));
      sq.setRange(new Range(1, 1));
      sq.addSortColumn(new SortColumn(Column.getColumn("BackupDetails", "BACKUP_ID"), false));
      int[] status = new int[]{BACKUP_STATUS.BACKUP_SUCCESSFULLY_COMPLETED.getValue(), BACKUP_STATUS.RESTORED_BACKUP.getValue()};
      Criteria criteria = new Criteria(Column.getColumn("BackupDetails", "BACKUP_STATUS"), status, 8);
      sq.setCriteria(criteria);
      DataObject lastBackupDO = DataAccess.get(sq);
      LOGGER.log(Level.INFO, "lastBackupRow :: {0}", lastBackupDO.getRow("BackupDetails"));
      return lastBackupDO.getRow("BackupDetails");
   }

   private Row getLastFullBackupRow(DataObject backupDetailsDO) throws DataAccessException {
      Row lastFullBackupRow = null;
      long lastFullBackupStartTime = -1L;
      Iterator iterator = backupDetailsDO.getRows("BackupDetails");

      while (iterator.hasNext()) {
         Row row = (Row)iterator.next();
         if ((Integer)row.get("BACKUP_TYPE") == BACKUP_TYPE.FULL_BACKUP.getValue() && (Long)row.get("BACKUP_STARTTIME") > lastFullBackupStartTime) {
            lastFullBackupRow = row;
            lastFullBackupStartTime = (Long)row.get("BACKUP_STARTTIME");
         }
      }

      return lastFullBackupRow;
   }

   protected String getBackupZipFileName(BACKUP_TYPE backupType) {
      Calendar c = Calendar.getInstance();
      SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMddHHmmss");
      String retVal = (backupType == BACKUP_TYPE.INCREMENTAL_BACKUP ? "IncrementalBackup_" : "FullBackup_") + sdf.format(c.getTime());
      if (backupNameSuffix != null) {
         retVal = retVal + "_" + backupNameSuffix;
      }

      retVal = retVal + ".ezip";
      LOGGER.log(Level.FINE, "Returning getBackupZipFileName :: [{0}]", retVal);
      return retVal;
   }

   private SelectQuery getBackupDetailsSQ() {
      SelectQuery sq = new SelectQueryImpl(Table.getTable("BackupDetails"));
      sq.addSelectColumn(Column.getColumn("BackupDetails", "*"));
      int[] status = new int[]{BACKUP_STATUS.BACKUP_SUCCESSFULLY_COMPLETED.getValue(), BACKUP_STATUS.RESTORED_BACKUP.getValue()};
      Criteria criteria = new Criteria(Column.getColumn("BackupDetails", "BACKUP_STATUS"), status, 8);
      criteria = criteria.and(new Criteria(Column.getColumn("BackupDetails", "BACKUP_ZIP_CLEANED"), false, 0));
      sq.setCriteria(criteria);
      sq.addSortColumn(new SortColumn(Column.getColumn("BackupDetails", "BACKUP_ID"), true));
      return sq;
   }

   @Override
   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      LOGGER.log(Level.INFO, "Entering into the executeTask");
      Row currentBackupDetailsRow = null;

      try {
         if (backupProps == null) {
            taskContext.flushConfigurations();
            backupProps = getBackupPropsFromDB(taskContext.getDefaultTaskInputs());
            LOGGER.log(Level.INFO, "executeTask :: backupProps :: {0}", backupProps);
         }

         String value = backupProps.getProperty("framework.online.backup");
         if (value == null) {
            LOGGER.log(Level.INFO, "Disabling the scheduler as the framework.online.backup configuration is not found");
            disableSchedule(taskContext.getTaskID());
            backupHandler.cleanBackupConfigFiles();
         } else {
            currentBackupDetailsRow = this.doBackup(backupProps);
            LOGGER.log(Level.INFO, "currentBackupDetailsRow :: {0}", currentBackupDetailsRow);
            if (Boolean.parseBoolean(backupProps.getProperty("first.backup.after.ppm", "false"))) {
               int status = (Integer)currentBackupDetailsRow.get("BACKUP_STATUS");
               if (status == BACKUP_STATUS.BACKUP_SUCCESSFULLY_COMPLETED.getValue()) {
                  Criteria c = new Criteria(Column.getColumn("Default_Task_Input", "VARIABLE_NAME"), "first.backup.after.ppm", 0);
                  DataAccess.delete(c);
                  backupProps = null;
               }
            }
         }

         backupFailed = 0;
      } catch (Throwable var15) {
         backupFailed++;
         Properties p = new Properties();
         p.setProperty("backupFailureCount", "" + backupFailed);
         p.setProperty("backupFailurePolicy", "" + backupFailurePolicy);
         if (backupFailurePolicy <= 0) {
            p.setProperty("failureMessage", "Backup has failed. Backup failures will not be handled as backupFailurePolicy is " + backupFailurePolicy);
         } else {
            p.setProperty("failureMessage", "Backup has failed due to " + var15.getMessage());

            try {
               if (backupFailed >= backupFailurePolicy) {
                  p.setProperty("failureMessage", "Backup Failed more than the failure policy. Disabling backup scheduler.");
                  LOGGER.log(Level.SEVERE, "Failure Message Published :: {0}", p);
                  Messenger.publish("BackupStatusTopic", p);
                  disableDbBackupTask();
               } else {
                  LOGGER.log(Level.SEVERE, "Failure Message Published :: {0}", p);
                  Messenger.publish("BackupStatusTopic", p);
               }
            } catch (Exception var14) {
               throw new TaskExecutionException(var14);
            }
         }

         throw new TaskExecutionException(var15.getMessage(), var15);
      } finally {
         if (currentBackupDetailsRow != null && currentBackupDetailsRow.get(2).equals(BACKUP_TYPE.FULL_BACKUP.getValue())) {
            if (backupProps == null) {
               taskContext.flushConfigurations();

               try {
                  backupProps = getBackupPropsFromDB(getTaskInputDO().getRows("Default_Task_Input"));
               } catch (DataAccessException var13) {
                  var13.printStackTrace();
               }
            }

            doCleanup(backupProps);
         }
      }

      LOGGER.log(Level.INFO, "Coming out of the DbBackupTask.executeTask");
   }

   public static void doCleanup() {
      DataObject taskInputDO = null;

      try {
         taskInputDO = getTaskInputDO();
         if (taskInputDO.isEmpty()) {
            LOGGER.log(Level.SEVERE, "Configuration Incomplete. Hence Online Backup is skipped");
            return;
         }

         if (backupProps == null) {
            backupProps = getBackupPropsFromDB(taskInputDO.getRows("Default_Task_Input"));
         }

         doCleanup(backupProps);
      } catch (DataAccessException var2) {
         var2.printStackTrace();
      }
   }

   private static void doCleanup(Properties props) {
      try {
         LOGGER.log(Level.INFO, "Entered doCleanup(props) :: {0}", props);
         int retainCount = Integer.parseInt(props.getProperty("fullbackup.retaincount"));
         LOGGER.log(Level.INFO, "retainCount :: {0}", retainCount);
         if (retainCount == -1) {
            LOGGER.log(Level.INFO, "backupzip cleanup ignored since its configured to retain all");
            return;
         }

         Criteria c = new Criteria(Column.getColumn("BackupDetails", "BACKUP_TYPE"), BACKUP_TYPE.FULL_BACKUP.getValue(), 0);
         int[] status = new int[]{BACKUP_STATUS.BACKUP_SUCCESSFULLY_COMPLETED.getValue(), BACKUP_STATUS.RESTORED_BACKUP.getValue()};
         c = c.and(new Criteria(Column.getColumn("BackupDetails", "BACKUP_STATUS"), status, 8));
         SelectQuery sq = new SelectQueryImpl(Table.getTable("BackupDetails"));
         sq.addSelectColumn(Column.getColumn(null, "*"));
         sq.setCriteria(c);
         sq.setRange(new Range(0, retainCount));
         sq.addSortColumn(new SortColumn(Column.getColumn("BackupDetails", "BACKUP_ID"), false));
         long firstBackupIDToBeRetained = -1L;
         DataObject fullBackupDetailsDO = DataAccess.get(sq);
         LOGGER.log(Level.FINE, "fullBackupDetailsDO :: {0}", fullBackupDetailsDO);
         Iterator iterator = fullBackupDetailsDO.getRows("BackupDetails");
         Row lastRow = null;
         if (!iterator.hasNext()) {
            LOGGER.log(Level.INFO, "No zipFiles present for cleanup, hence returning");
            return;
         }

         int prevFullBackupCount = 0;

         while (iterator.hasNext()) {
            lastRow = (Row)iterator.next();
            firstBackupIDToBeRetained = (Long)lastRow.get(1);
            if (++prevFullBackupCount == retainCount) {
               break;
            }
         }

         if (prevFullBackupCount < retainCount) {
            LOGGER.log(
               Level.INFO,
               "previousFullBackupCount is [{0}] and retainCount is [{1}] hence there is nothing for cleanup",
               new Object[]{prevFullBackupCount, retainCount}
            );
            return;
         }

         LOGGER.log(Level.FINE, "lastRow :: {0}", lastRow);
         c = new Criteria(Column.getColumn("BackupDetails", "BACKUP_ID"), firstBackupIDToBeRetained, 7);
         c = c.and(new Criteria(Column.getColumn("BackupDetails", "BACKUP_ZIP_CLEANED"), false, 0));
         DataObject backupDetailsDO_ToBeCleaned = DataAccess.get("BackupDetails", c);
         LOGGER.log(Level.INFO, "backupDetailsDO_ToBeCleaned :: {0}", backupDetailsDO_ToBeCleaned);
         iterator = backupDetailsDO_ToBeCleaned.getRows("BackupDetails");
         if (iterator.hasNext()) {
            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               LOGGER.log(Level.INFO, "Going to process the BackupDetails row :: {0}", row);
               String zipName = (String)row.get(6);
               File zipFile = new File(props.getProperty("backup.directory") + File.separator + zipName);
               LOGGER.log(Level.INFO, "Going to cleanup the zip :: [{0}]", zipFile.getAbsolutePath());
               if (zipFile.exists()) {
                  boolean deleted = FileUtils.deleteFile(zipFile);
                  LOGGER.log(Level.INFO, "ZipFile :: [{0}], Deleted :: [{1}]", new Object[]{zipFile, deleted});
                  row.set("BACKUP_ZIP_CLEANED", Boolean.TRUE);
                  backupDetailsDO_ToBeCleaned.updateRow(row);
               } else {
                  LOGGER.log(Level.INFO, "zipFile :: [{0}] not found, probably deleted already - hence ignoring", zipFile);
               }
            }

            DataAccess.update(backupDetailsDO_ToBeCleaned);
            return;
         }

         LOGGER.log(Level.INFO, "No zipFiles present for cleanup, hence returning");
      } catch (Exception var18) {
         LOGGER.log(Level.INFO, "Exception occurred while doing cleanup :: {0}", (Throwable)var18);
         var18.printStackTrace();
         return;
      } finally {
         LOGGER.log(Level.INFO, "Exiting doCleanup(props) :: {0}", props);
      }
   }

   public Row doBackup(Properties props) throws TaskExecutionException {
      LOGGER.log(Level.INFO, "Entering into doBackup(backupProps) :: {0}", props);

      try {
         if (DataAccess.getTransactionManager().getTransaction() != null) {
            throw new TaskExecutionException("Online DB Backup should not be invoked within a transaction context");
         }
      } catch (SystemException var21) {
         throw new TaskExecutionException(var21);
      }

      BackupDBParams params = new BackupDBParams();
      Row currentBackupDetailsRow = null;

      Row var6;
      try {
         currentBackupDetailsRow = this.init(props, params);
         Messenger.subscribe("BackupStatusTopic", this, true, null);
         BackupResult backupResult = backupHandler.doBackup(params);
         backupHandler.doCleanup(backupResult.getFilesToBeCleaned());
         Path tempDir = Paths.get(backupResult.getBackupFolder(), backupResult.getBackupFile().substring(0, backupResult.getBackupFile().lastIndexOf(46)));
         if (!Files.exists(tempDir)) {
            FileCleanUpTracker.getInstance().removeFromCleanupOnStartup(tempDir);
         }

         currentBackupDetailsRow.set("DATABASE_SIZE", params.databaseSize);
         currentBackupDetailsRow.set(4, params.backupEndTime);
         currentBackupDetailsRow.set(5, BACKUP_STATUS.BACKUP_SUCCESSFULLY_COMPLETED.getValue());
         currentBackupDetailsRow.set("FIRST_BACKUP_AFTER_PPM", Boolean.parseBoolean(props.getProperty("first.backup.after.ppm", "false")));
         currentBackupDetailsRow.set("BACKUP_ZIPSIZE", backupResult.getBackupSize());
         var6 = currentBackupDetailsRow;
      } catch (Exception var19) {
         var19.printStackTrace();
         if (currentBackupDetailsRow != null) {
            currentBackupDetailsRow.set(4, params.backupEndTime);
            currentBackupDetailsRow.set(5, BACKUP_STATUS.BACKUP_PROCESS_FAILED.getValue());
         }

         throw new TaskExecutionException(var19);
      } finally {
         try {
            if (currentBackupDetailsRow != null) {
               this.backupDetailsDO.updateRow(currentBackupDetailsRow);
               DataAccess.update(this.backupDetailsDO);
            }

            Messenger.unsubscribe("BackupStatusTopic", this);
         } catch (DataAccessException var17) {
            LOGGER.log(Level.INFO, "backupDetailsDO :: {0}", this.backupDetailsDO);
            throw new TaskExecutionException(var17);
         } catch (Exception var18) {
            LOGGER.log(Level.WARNING, "Exception occurred while unsubscribing from the Messenger");
            var18.printStackTrace();
         }
      }

      return var6;
   }

   @Override
   public void stopTask() throws TaskExecutionException {
   }

   private UpdateQuery getUpdateQuery(BackupStatus backupStatus) {
      UpdateQuery uq = new UpdateQueryImpl("BackupDetails");
      uq.setUpdateColumn("BACKUP_STATUS", Integer.parseInt(backupStatus.getStatus().toString()));
      if (backupStatus.getBackupEndTime() > backupStatus.getBackupStartTime()) {
         uq.setUpdateColumn("BACKUP_ENDTIME", backupStatus.getBackupEndTime());
      }

      if (backupStatus.getDataFileCount() > 0) {
         uq.setUpdateColumn("DATAFILE_COUNT", backupStatus.getDataFileCount());
      }

      if (backupStatus.getLastDataFileName() != null) {
         uq.setUpdateColumn("LAST_DATAFILE_NAME", backupStatus.getLastDataFileName());
      }

      if (backupStatus.getLastDataFileModifiedTime() > 0L) {
         uq.setUpdateColumn("LAST_DATAFILE_MODIFIEDTIME", backupStatus.getLastDataFileModifiedTime());
      }

      uq.setCriteria(new Criteria(Column.getColumn("BackupDetails", "BACKUP_ID"), backupStatus.getBackupID(), 0));
      return uq;
   }

   private static DataObject getTaskInputDO() throws DataAccessException {
      List<String> list = new ArrayList<>();
      list.add("TaskEngine_Task");
      list.add("Scheduled_Task");
      list.add("Task_Input");
      list.add("Default_Task_Input");
      SelectQuery sqWhere = new SelectQueryImpl(Table.getTable("Default_Task_Input"));
      sqWhere.addSelectColumn(Column.getColumn("Default_Task_Input", "INSTANCE_ID"));
      sqWhere.setCriteria(new Criteria(Column.getColumn("Default_Task_Input", "VARIABLE_NAME"), "framework.online.backup", 0));
      Criteria c = new Criteria(new Column("Task_Input", "INSTANCE_ID"), new DerivedColumn("INSTANCE_ID", sqWhere), 0);
      DataObject taskInputDO = DataAccess.get(list, c);
      LOGGER.log(Level.FINE, "taskInputDO :: {0}", taskInputDO);
      if (taskInputDO.size("Task_Input") > 1) {
         throw new IllegalStateException("There cannot be more than 1 schedule for DbBackupTask :: " + taskInputDO);
      } else {
         return taskInputDO;
      }
   }

   public void onMessage(Object msg) {
      if (msg instanceof BackupStatus) {
         BackupStatus backupStatus = null;
         backupStatus = (BackupStatus)msg;
         UpdateQuery uq = this.getUpdateQuery(backupStatus);

         try {
            this.getPersistence().update(uq);
            LOGGER.log(Level.INFO, "BackupStatus updated in DB :: {0}", backupStatus);
         } catch (Exception var25) {
            var25.printStackTrace();
            LOGGER.log(Level.INFO, "Exception occurred while updating the status :: [{0}] in the BackupDetails table", backupStatus);
         }
      } else if (msg instanceof Properties) {
         DataSet ds = null;
         Connection conn = null;

         try {
            DataObject taskInputDO = getTaskInputDO();
            if (taskInputDO.isEmpty()) {
               LOGGER.log(Level.SEVERE, "Configuration Incomplete. Hence Online Backup is skipped");
               return;
            }

            if (backupProps == null) {
               backupProps = getBackupPropsFromDB(taskInputDO.getRows("Default_Task_Input"));
            }

            Row stRow = taskInputDO.getRow("Scheduled_Task");
            Row tiRow = taskInputDO.getRow("Task_Input");
            isBackupScheduleEnabled = (Integer)stRow.get(5) == 3 && (Integer)tiRow.get("ADMIN_STATUS") == 3;
            if (isBackupScheduleEnabled) {
               if (backupHandler == null) {
                  throw new BackupRestoreException("BackupHandler not initialized");
               }

               LOGGER.log(Level.INFO, "serverStartupNotification :: onMessage :: backupProps :: {0}", backupProps);
               if (!validateProps(backupProps)) {
                  ConsoleOut.println("Validation for DbBackupTask failed. Refer Logs.");
                  throw new BackupRestoreException("Validation for DbBackupTask failed");
               }

               if (!backupHandler.isValid(backupProps)) {
                  ConsoleOut.println("DB Specific Validation for DbBackupTask failed. Refer Logs.");
                  throw new BackupRestoreException("DB Specific Validation for DbBackupTask failed");
               }

               this.updateInconsistentData(backupProps.getProperty("backup.directory"));
               backupFailurePolicy = Integer.parseInt(backupProps.getProperty("backup.failure.policy", "5"));
               SelectQuery backupFailureCountSubQuery = new SelectQueryImpl(Table.getTable("BackupDetails"));
               Column max = new Column("BackupDetails", "BACKUP_ID");
               Column fn = Column.createFunction("COALESCE", new Object[]{Column.createFunction("MAX", new Object[]{max}), 0});
               fn.setDataType("BIGINT");
               fn.setColumnAlias("BACKUP_ID");
               backupFailureCountSubQuery.addSelectColumn(fn);
               backupFailureCountSubQuery.setCriteria(new Criteria(Column.getColumn("BackupDetails", "BACKUP_STATUS"), new int[]{12, 16}, 8));
               DerivedTable dt = new DerivedTable("BACKUP_SUCCESS_MAX_ID", backupFailureCountSubQuery);
               SelectQuery backupFailureCount = new SelectQueryImpl(Table.getTable("BackupDetails"));
               backupFailureCount.addSelectColumn(Column.getColumn("BackupDetails", "BACKUP_ID").count());
               backupFailureCount.addJoin(
                  new Join(
                     Table.getTable("BackupDetails"),
                     dt,
                     new Criteria(Column.getColumn("BackupDetails", "BACKUP_ID"), new Column("BACKUP_SUCCESS_MAX_ID", "BACKUP_ID"), 5),
                     2
                  )
               );
               conn = RelationalAPI.getInstance().getConnection();
               ds = RelationalAPI.getInstance().executeQuery(backupFailureCount, conn);
               ds.next();
               backupFailed = Integer.parseInt(ds.getAsString(1));
               LOGGER.log(Level.INFO, "Previous Backup Failures :: {0}", backupFailed);
            } else if (backupHandler != null) {
               backupHandler.cleanBackupConfigFiles();
            }
         } catch (Exception var26) {
            throw new RuntimeException(var26);
         } finally {
            if (ds != null) {
               try {
                  ds.close();
               } catch (SQLException var24) {
                  var24.printStackTrace();
               }
            }

            if (conn != null) {
               try {
                  conn.close();
               } catch (SQLException var23) {
                  var23.printStackTrace();
               }
            }
         }
      }
   }

   private static Properties getBackupPropsFromDB(Iterator iterator) {
      Properties newProps = new Properties();

      while (iterator.hasNext()) {
         Row row = (Row)iterator.next();
         String key = (String)row.get(2);
         String value = (String)row.get(4);
         newProps.setProperty(key, value);
      }

      for (String key : defaultProps.keySet()) {
         if (!newProps.containsKey(key)) {
            newProps.setProperty(key, defaultProps.getProperty(key));
         }
      }

      backupFailurePolicy = Integer.parseInt(newProps.getProperty("backup.failure.policy", "5"));
      return newProps;
   }

   private Persistence getPersistence() throws Exception {
      return (Persistence)BeanUtil.lookup("Persistence");
   }

   private void updateInconsistentData(String backupFolder) {
      try {
         SelectQuery sq = new SelectQueryImpl(Table.getTable("BackupDetails"));
         sq.addSelectColumn(Column.getColumn(null, "*"));
         sq.setCriteria(new Criteria(new Column("BackupDetails", "BACKUP_ZIP_CLEANED"), "false", 0));
         sq.addSortColumn(new SortColumn(Column.getColumn("BackupDetails", "BACKUP_ID"), false));
         DataObject fullBackupDetailsDO = DataAccess.get(sq);
         Iterator i = fullBackupDetailsDO.getRows("BackupDetails");
         File f = null;
         int rowsChanged = 0;

         while (i.hasNext()) {
            Row row = (Row)i.next();
            String zipName = (String)row.get("BACKUP_ZIPNAME");
            f = new File(backupFolder + File.separator + zipName);
            if (!f.exists()) {
               row.set("BACKUP_ZIP_CLEANED", Boolean.TRUE);
               fullBackupDetailsDO.updateRow(row);
               LOGGER.log(Level.INFO, "fullBackupDetailsDO :: {0}", fullBackupDetailsDO);
               rowsChanged++;
            }
         }

         if (rowsChanged != 0) {
            DataAccess.update(fullBackupDetailsDO);
         }
      } catch (DataAccessException var9) {
         var9.printStackTrace();
      }
   }

   public static Properties getBackupConfigurations() throws BackupRestoreException {
      if (backupProps == null) {
         try {
            backupProps = getBackupPropsFromDB(getTaskInputDO().getRows("Default_Task_Input"));
         } catch (Exception var1) {
            throw new BackupRestoreException(var1.getMessage(), var1);
         }
      }

      return (Properties)backupProps.clone();
   }

   public static void setBackupConfigurations(Properties newBackupProps) throws BackupRestoreException {
      DataObject backupDO = null;
      Row r = null;

      try {
         backupDO = getTaskInputDO();
         if (backupProps == null) {
            backupProps = getBackupPropsFromDB(backupDO.getRows("Default_Task_Input"));
         }
      } catch (DataAccessException var4) {
         throw new BackupRestoreException(var4.getMessage(), var4);
      }

      if (backupDO.isEmpty()) {
         LOGGER.log(Level.SEVERE, "backupDO :: {0}", backupDO);
         throw new BackupRestoreException("Compulsory Configuration missing");
      } else if (!validateProps(newBackupProps)) {
         LOGGER.log(Level.WARNING, "Configuration not updated. Old configuration persists.");
         throw new BackupRestoreException("Backup Configuration is invalid");
      } else if (!backupHandler.isValid(newBackupProps)) {
         LOGGER.log(Level.WARNING, "Configuration not updated. Old configuration persists.");
         throw new BackupRestoreException("Backup Configuration for this database is invalid");
      } else {
         try {
            if (newBackupProps.getProperty("backup.directory") != null) {
               r = backupDO.getRow("Default_Task_Input", new Criteria(Column.getColumn("Default_Task_Input", "VARIABLE_NAME"), "backup.directory", 0));
               if (r != null) {
                  r.set("VARIABLE_VALUE", newBackupProps.getProperty("backup.directory"));
                  backupDO.updateRow(r);
               }
            }

            if (newBackupProps.getProperty("fullbackup.interval") != null) {
               r = backupDO.getRow("Default_Task_Input", new Criteria(Column.getColumn("Default_Task_Input", "VARIABLE_NAME"), "fullbackup.interval", 0));
               if (r != null) {
                  r.set("VARIABLE_VALUE", newBackupProps.getProperty("fullbackup.interval"));
                  backupDO.updateRow(r);
               }
            }

            if (newBackupProps.getProperty("fullbackup.intervaltype") != null) {
               r = backupDO.getRow("Default_Task_Input", new Criteria(Column.getColumn("Default_Task_Input", "VARIABLE_NAME"), "fullbackup.intervaltype", 0));
               if (r != null) {
                  r.set("VARIABLE_VALUE", newBackupProps.getProperty("fullbackup.intervaltype"));
                  backupDO.updateRow(r);
               }
            }

            if (newBackupProps.getProperty("fullbackup.retaincount") != null) {
               r = backupDO.getRow("Default_Task_Input", new Criteria(Column.getColumn("Default_Task_Input", "VARIABLE_NAME"), "fullbackup.retaincount", 0));
               if (r != null) {
                  r.set("VARIABLE_VALUE", newBackupProps.getProperty("fullbackup.retaincount"));
                  backupDO.updateRow(r);
               }
            }

            if (newBackupProps.getProperty("backup.content.type") != null) {
               r = backupDO.getRow("Default_Task_Input", new Criteria(Column.getColumn("Default_Task_Input", "VARIABLE_NAME"), "backup.content.type", 0));
               if (r != null) {
                  r.set("VARIABLE_VALUE", newBackupProps.getProperty("backup.content.type"));
                  backupDO.updateRow(r);
               }
            }

            if (newBackupProps.getProperty("backuplabel.waitduration") != null) {
               r = backupDO.getRow("Default_Task_Input", new Criteria(Column.getColumn("Default_Task_Input", "VARIABLE_NAME"), "backuplabel.waitduration", 0));
               if (r != null) {
                  r.set("VARIABLE_VALUE", newBackupProps.getProperty("backuplabel.waitduration"));
                  backupDO.updateRow(r);
               }
            }

            if (newBackupProps.getProperty("mssql.backup.directory") != null) {
               if (newBackupProps.getProperty("mssql.backup.directory").isEmpty()) {
                  r = backupDO.getRow("Default_Task_Input", new Criteria(Column.getColumn("Default_Task_Input", "VARIABLE_NAME"), "mssql.backup.directory", 0));
                  if (r != null) {
                     backupDO.deleteRow(r);
                  }
               } else {
                  r = backupDO.getRow("Default_Task_Input", new Criteria(Column.getColumn("Default_Task_Input", "VARIABLE_NAME"), "mssql.backup.directory", 0));
                  if (r != null) {
                     r.set("VARIABLE_VALUE", newBackupProps.getProperty("mssql.backup.directory"));
                     backupDO.updateRow(r);
                  } else {
                     r = backupDO.getRow(
                        "Default_Task_Input", new Criteria(Column.getColumn("Default_Task_Input", "VARIABLE_NAME"), "framework.online.backup", 0)
                     );
                     Row newRow = new Row("Default_Task_Input");
                     newRow.set("VARIABLE_NAME", "mssql.backup.directory");
                     newRow.set("VARIABLE_VALUE", newBackupProps.getProperty("mssql.backup.directory"));
                     newRow.set("INSTANCE_ID", r.get("INSTANCE_ID"));
                     backupDO.addRow(newRow);
                  }
               }
            }

            if (newBackupProps.getProperty("backup.failure.policy") != null) {
               r = backupDO.getRow("Default_Task_Input", new Criteria(Column.getColumn("Default_Task_Input", "VARIABLE_NAME"), "backup.failure.policy", 0));
               if (r != null) {
                  r.set("VARIABLE_VALUE", newBackupProps.getProperty("backup.failure.policy"));
                  backupDO.updateRow(r);
               } else {
                  r = backupDO.getRow("Default_Task_Input", new Criteria(Column.getColumn("Default_Task_Input", "VARIABLE_NAME"), "framework.online.backup", 0));
                  Row newRow = new Row("Default_Task_Input");
                  newRow.set("VARIABLE_NAME", "backup.failure.policy");
                  newRow.set("VARIABLE_VALUE", newBackupProps.getProperty("backup.failure.policy"));
                  newRow.set("INSTANCE_ID", r.get("INSTANCE_ID"));
                  backupDO.addRow(newRow);
               }
            }

            LOGGER.log(Level.INFO, "newBackupPropsDO :: {0}", backupDO);
            DataAccess.update(backupDO);
         } catch (Exception var5) {
            throw new BackupRestoreException(var5.getMessage(), var5);
         }

         backupProps = null;
      }
   }

   static boolean validateProps(Properties newBackupProps) {
      boolean isValid = true;
      if (newBackupProps.getProperty("fullbackup.interval") != null) {
         try {
            if (Integer.parseInt(newBackupProps.getProperty("fullbackup.interval")) > 0) {
               if (backupHandler.isIncrementalBackupValid()) {
                  backupHandler.enableIncrementalBackup();
               } else {
                  LOGGER.log(Level.SEVERE, "Backup Configuration mismatch :: fullbackup.interval is invalid for installed db. Specify 0 or -1");
                  isValid = false;
               }
            } else {
               backupHandler.disableIncrementalBackup();
            }
         } catch (BackupRestoreException var4) {
            var4.printStackTrace();
            isValid = false;
         }
      } else {
         newBackupProps.setProperty("fullbackup.interval", backupProps.getProperty("fullbackup.interval"));
      }

      if (newBackupProps.getProperty("fullbackup.intervaltype") != null) {
         String fullBackupIntervalType = newBackupProps.getProperty("fullbackup.intervaltype");
         if (!fullBackupIntervalType.equals("backups") && !fullBackupIntervalType.equals("days")) {
            LOGGER.log(Level.SEVERE, "Backup Configuration :: fullbackup.intervaltype is invalid. Specify backups or days");
            isValid = false;
         }
      } else {
         newBackupProps.setProperty("fullbackup.intervaltype", backupProps.getProperty("fullbackup.intervaltype"));
      }

      if (newBackupProps.getProperty("fullbackup.retaincount") != null) {
         int fullBackupRetainCount = Integer.parseInt(newBackupProps.getProperty("fullbackup.retaincount"));
         if (fullBackupRetainCount <= 0) {
            LOGGER.log(Level.FINEST, "Backup Configuration :: fullbackup.retaincount disabled");
         } else {
            LOGGER.log(Level.FINEST, "Backup Configuration :: fullbackup.retaincount is {0}", fullBackupRetainCount);
         }
      } else {
         newBackupProps.setProperty("fullbackup.retaincount", backupProps.getProperty("fullbackup.retaincount"));
      }

      if (newBackupProps.getProperty("backup.content.type") != null) {
         String backupContentType = newBackupProps.getProperty("backup.content.type");
         if (!backupContentType.equals("dump") && !backupContentType.equals("binary")) {
            LOGGER.log(Level.SEVERE, "Backup Configuration :: backup.content.type is invalid. Specify dump or binary");
            isValid = false;
         }

         if (backupContentType.equals("dump")) {
            int fullBackupInterval = 0;
            if (newBackupProps.getProperty("fullbackup.interval") != null) {
               fullBackupInterval = Integer.parseInt(newBackupProps.getProperty("fullbackup.interval"));
            } else {
               fullBackupInterval = Integer.parseInt(backupProps.getProperty("fullbackup.interval"));
            }

            if (fullBackupInterval > 0) {
               LOGGER.log(Level.SEVERE, "Backup Configuration mismatch :: fullbackup.interval is invalid for dump backup. Specify 0 or -1");
               isValid = false;
            }
         }
      } else {
         newBackupProps.setProperty("backup.content.type", backupProps.getProperty("backup.content.type"));
      }

      if (newBackupProps.getProperty("backuplabel.waitduration") != null) {
         int backupLabelWaitDuration = Integer.parseInt(newBackupProps.getProperty("backuplabel.waitduration"));
         if (backupLabelWaitDuration < 20) {
            LOGGER.log(Level.SEVERE, "Backup Configuration :: backuplabel.waitduration is invalid. Specify 20 and above");
            isValid = false;
         }
      } else {
         newBackupProps.setProperty("backuplabel.waitduration", backupProps.getProperty("backuplabel.waitduration"));
      }

      if (newBackupProps.getProperty("backupname.suffix") != null) {
         String tempSuffix = newBackupProps.getProperty("backupname.suffix");
         tempSuffix = tempSuffix.trim();
         if (!tempSuffix.equals("") && !tempSuffix.contains(" ")) {
            backupNameSuffix = tempSuffix;
         } else {
            LOGGER.log(Level.SEVERE, "Backup Configuration :: backupname.suffix is not used. Check whether it contains space or is null");
            isValid = false;
         }
      }

      if (newBackupProps.getProperty("backup.failure.policy") != null) {
         int backupFailurePolicyCount = Integer.parseInt(newBackupProps.getProperty("backup.failure.policy"));
         if (backupFailurePolicyCount <= 0) {
            LOGGER.log(Level.INFO, "Backup Configuration :: backup.failure.policy is {0}. Backup Failure cannot be notified.", backupFailurePolicyCount);
         } else {
            LOGGER.log(Level.FINEST, "Backup Configuration :: backup.failure.policy is {0}", backupFailurePolicyCount);
         }
      } else {
         String backupPropFailurePolicy = backupProps.getProperty("backup.failure.policy");
         if (backupPropFailurePolicy == null) {
            backupPropFailurePolicy = defaultProps.getProperty("backup.failure.policy");
         }

         newBackupProps.setProperty("backup.failure.policy", backupPropFailurePolicy);
      }

      LOGGER.log(Level.INFO, "newBackupProps :: {0}", newBackupProps);
      return isValid;
   }

   public static boolean isEnabled() {
      return isBackupScheduleEnabled;
   }

   public static void disableDbBackupTask() throws Exception {
      DataObject dataObject = getTaskInputDO();
      if (dataObject == null) {
         throw new Exception("Task cannot be disabled using this API. framework.online.backup configuration not found");
      } else {
         Criteria c = new Criteria(Column.getColumn("Default_Task_Input", "VARIABLE_NAME"), "framework.online.backup", 0);
         Long instanceId = (Long)dataObject.getRow("Default_Task_Input", c).get("INSTANCE_ID");
         disableSchedule(instanceId);
         backupHandler.cleanBackupConfigFiles();
         isBackupScheduleEnabled = false;
      }
   }

   public static void enableDbBackupTask() throws Exception {
      DataObject dataObject = getTaskInputDO();
      if (dataObject == null) {
         throw new Exception("Task cannot be enabled using this API. framework.online.backup configuration not found");
      } else {
         Criteria c = new Criteria(Column.getColumn("Default_Task_Input", "VARIABLE_NAME"), "framework.online.backup", 0);
         Long instanceId = (Long)dataObject.getRow("Default_Task_Input", c).get("INSTANCE_ID");
         backupProps = getBackupConfigurations();
         if (!validateProps(backupProps)) {
            ConsoleOut.println("Validation for DbBackupTask failed. Refer Logs.");
            throw new BackupRestoreException("Validation for DbBackupTask failed");
         } else if (!backupHandler.isValid(backupProps)) {
            ConsoleOut.println("DB Specific Validation for DbBackupTask failed. Refer Logs.");
            throw new BackupRestoreException("DB Specific Validation for DbBackupTask failed");
         } else {
            LOGGER.log(Level.INFO, "Enabling the DbBackupTask");
            Scheduler s = (Scheduler)BeanUtil.lookup("Scheduler");
            s.setTaskInputAdminStatus(instanceId, 3);
            LOGGER.log(Level.INFO, "DbBackupTask enabled successfully");
            isBackupScheduleEnabled = true;
         }
      }
   }

   private static void disableSchedule(Long instanceId) throws Exception {
      LOGGER.log(Level.INFO, "Disabling the DbBackupTask");
      Scheduler s = (Scheduler)BeanUtil.lookup("Scheduler");
      s.setTaskInputAdminStatus(instanceId, 4);
      LOGGER.log(Level.INFO, "DbBackupTask disabled successfully");
   }

   static {
      defaultProps.setProperty("backup.directory", ".." + File.separator + "Backup");
      defaultProps.setProperty("fullbackup.interval", "6");
      defaultProps.setProperty("fullbackup.intervaltype", "days");
      defaultProps.setProperty("fullbackup.retaincount", "5");
      defaultProps.setProperty("backup.content.type", "binary");
      defaultProps.setProperty("backuplabel.waitduration", "20");
      defaultProps.setProperty("backup.failure.policy", "5");
   }
}
