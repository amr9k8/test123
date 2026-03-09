package com.adventnet.taskengine;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.ActionInfo;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.persistence.xml.ConfigurationPopulationException;
import com.adventnet.persistence.xml.ConfigurationPopulator;
import com.adventnet.taskengine.util.ScheduleUtil;
import java.io.File;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TaskEngineConfigPopulator implements ConfigurationPopulator {
   private static Logger logger = Logger.getLogger(TaskEngineConfigPopulator.class.getName());
   private static List<String> schTableNames = Collections.unmodifiableList(Arrays.asList("Schedule", "Periodic", "Calendar", "Composite"));

   public void populate(DataObject dobj) throws ConfigurationPopulationException {
      try {
         this.setScheduleTimeInTaskInputRows(dobj, TaskEngineConfigPopulator.OperationType.POPULATE);
         this.setDefaultPropsForPostgresWALBackupTask(dobj, TaskEngineConfigPopulator.OperationType.POPULATE);
         DataAccess.add(dobj);
      } catch (DataAccessException var3) {
         throw new ConfigurationPopulationException(var3);
      }
   }

   private void setScheduleTimeInTaskInputRows(DataObject dobj, TaskEngineConfigPopulator.OperationType oType) throws DataAccessException, ConfigurationPopulationException {
      List<Row> addedTaskInputRows = new ArrayList<>();
      if (oType == TaskEngineConfigPopulator.OperationType.UPDATE) {
         Map insertActionInfos = ((WritableDataObject)dobj).getActionsFor("insert");
         if (insertActionInfos != null) {
            List taskInputActionInfos = (List)insertActionInfos.get("Task_Input");
            if (taskInputActionInfos != null && taskInputActionInfos.size() > 0) {
               for (int index = 0; index < taskInputActionInfos.size(); index++) {
                  ActionInfo aInfo = (ActionInfo)taskInputActionInfos.get(index);
                  addedTaskInputRows.add(aInfo.getValue());
               }
            }
         }

         if (addedTaskInputRows.size() == 0) {
            return;
         }
      }

      Iterator<Row> schRows = dobj.getRows("Schedule");

      while (schRows.hasNext()) {
         long nextExecTime = -1L;
         Row schRow = schRows.next();
         Iterator<Row> taskInputRows = dobj.getRows("Task_Input", new Criteria(Column.getColumn("Task_Input", "SCHEDULE_ID"), schRow.get(1), 0));
         if (taskInputRows.hasNext()) {
            if (nextExecTime == -1L) {
               nextExecTime = this.getNextExecutionTime(schRow, dobj);
            }

            while (taskInputRows.hasNext()) {
               Row taskInputRow = taskInputRows.next();
               if (oType != TaskEngineConfigPopulator.OperationType.UPDATE || addedTaskInputRows.contains(taskInputRow)) {
                  taskInputRow.set("SCHEDULE_TIME", nextExecTime != -1L ? new Timestamp(nextExecTime) : null);
                  taskInputRow.set("ACTUAL_SCHEDULED_TIME", nextExecTime != -1L ? new Timestamp(nextExecTime) : null);
                  logger.log(Level.INFO, "After setting Schedule-Time [{0}]", taskInputRow);
                  Row scheduledTaskRow = dobj.getRow("Scheduled_Task", taskInputRow);
                  Object retryScheduleID = scheduledTaskRow.get(8);
                  if (retryScheduleID != null && scheduledTaskRow.get(11) == null) {
                     scheduledTaskRow.set(11, "com.adventnet.taskengine.internal.ScheduledRetryHandler");
                     logger.log(Level.INFO, "After setting SCHEDULED_TASK.RETRY_HANDLER :: {0}", scheduledTaskRow);
                  }
               }
            }
         }
      }
   }

   private long getNextExecutionTime(Row schRow, DataObject dobj) throws ConfigurationPopulationException, DataAccessException {
      DataObject schDO = dobj.getDataObject(schTableNames, schRow);
      Long nextExecTime = schDO == null ? null : ScheduleUtil.calculateNextScheduleTime(schDO, -1L, false);
      if (nextExecTime == null) {
         throw new ConfigurationPopulationException("Not able to find next-exec-time for Schedule [" + schRow + "]");
      } else {
         return nextExecTime;
      }
   }

   private void setDefaultPropsForPostgresWALBackupTask(DataObject data, TaskEngineConfigPopulator.OperationType opType) throws DataAccessException {
      Row ttRow = data.getRow(
         "TaskEngine_Task", new Criteria(Column.getColumn("TaskEngine_Task", "CLASS_NAME"), "com.adventnet.taskengine.backup.PgsqlBackupTask", 0)
      );
      if (ttRow != null) {
         Properties defaultProps = new Properties();
         defaultProps.setProperty("backup.directory", ".." + File.separator + "Backup");
         defaultProps.setProperty("fullbackup.interval", "6");
         defaultProps.setProperty("fullbackup.intervaltype", "days");
         defaultProps.setProperty("fullbackup.retaincount", "5");
         Row tiRow = data.getRow("Task_Input", ttRow);
         Iterator iterator = data.getRows("Default_Task_Input", tiRow);

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            String key = row.get(2).toString().toLowerCase(Locale.ENGLISH);
            String value = ((String)row.get(4)).toLowerCase(Locale.ENGLISH);
            if (key.equals("backup.directory")) {
               row.set(4, new File((String)row.get(4)).getAbsolutePath());
            }

            row.set(2, key);
            if (key.equals("fullbackup.interval")) {
               int number = Integer.parseInt(value);
               if (number < -1) {
                  throw new IllegalArgumentException("Improper value [" + value + "] set for the parameter [fullbackup.interval]");
               }

               if (number == 0) {
                  row.set(4, "-1");
               }
            } else if (key.equals("fullbackup.retaincount")) {
               int numberx = Integer.parseInt(value);
               if (numberx < -1) {
                  throw new IllegalArgumentException("Improper value [" + value + "] set for the parameter [fullbackup.retaincount]");
               }

               if (numberx == 0) {
                  row.set(4, "-1");
               }
            } else if (key.equals("fullbackup.intervaltype") && !value.equals("days") && !value.equals("backups")) {
               throw new IllegalArgumentException("Improper value [" + value + "] set for the parameter [fullbackup.intervaltype]");
            }

            if (opType == TaskEngineConfigPopulator.OperationType.UPDATE) {
               data.updateRow(row);
            }

            defaultProps.remove(key);
         }

         for (String keyx : defaultProps.keySet()) {
            String valuex = defaultProps.getProperty(keyx);
            Row rowx = new Row("Default_Task_Input");
            rowx.set(1, tiRow.get(1));
            rowx.set(2, keyx);
            rowx.set(3, "java.lang.String");
            rowx.set(4, valuex);
            data.addRow(rowx);
         }
      }
   }

   public void update(DataObject data) throws ConfigurationPopulationException {
      try {
         this.setScheduleTimeInTaskInputRows(data, TaskEngineConfigPopulator.OperationType.UPDATE);
         this.setDefaultPropsForPostgresWALBackupTask(data, TaskEngineConfigPopulator.OperationType.UPDATE);
         DataAccess.update(data);
      } catch (DataAccessException var3) {
         throw new ConfigurationPopulationException(var3);
      }
   }

   private static enum OperationType {
      POPULATE,
      UPDATE;
   }
}
