package com.adventnet.db.adapter;

import com.adventnet.db.archive.TableArchiverUtil;
import com.adventnet.db.migration.fkgraph.HierarchyProcessor;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.db.persistence.metadata.util.TemplateMetaHandler;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.mfw.BackupDB;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.mfw.VersionHandler;
import com.adventnet.mfw.message.MessageListener;
import com.adventnet.mfw.message.Messenger;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.xml.Xml2DoConverter;
import com.zoho.framework.utils.FileCleanUpTracker;
import com.zoho.framework.utils.FileHandler;
import com.zoho.framework.utils.OSCheckUtil;
import com.zoho.framework.utils.archive.SevenZipUtils;
import com.zoho.framework.utils.archive.ZipUtils;
import com.zoho.framework.utils.crypto.CryptoUtil;
import com.zoho.mickey.crypto.BackupPasswordProvider;
import com.zoho.mickey.crypto.PasswordProvider;
import com.zoho.mickey.exception.PasswordException;
import com.zoho.toolkit.commons.archive.BaseDirInclusion;
import com.zoho.toolkit.commons.archive.SevenZip;
import com.zoho.toolkit.commons.archive.SevenZipArchiver;
import com.zoho.toolkit.commons.archive.Zip;
import com.zoho.toolkit.commons.archive.ZipArchiver;
import com.zoho.toolkit.commons.archive.SevenZipCompress.Builder;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.DataSource;
import org.xml.sax.SAXException;

public abstract class AbstractBackupHandler implements BackupHandler {
   protected static final String SERVER_HOME = AppResources.SERVER_HOME;
   private static final Logger LOGGER = Logger.getLogger(AbstractBackupHandler.class.getName());
   public static final String BACKUP_STATUS_TOPIC = "BackupStatusTopic";
   protected static boolean backupDBInProgress = false;
   protected VersionHandler backupRestoreHandler = null;
   protected String backupSanityChecker = null;
   protected String backupRestoreListener = null;
   private static BackupRestoreSanityChecker backupChecker = null;
   private static MessageListener backupListener = null;
   protected DBAdapter dbAdapter = null;
   protected SQLGenerator sqlGenerator = null;
   protected DBInitializer dbInitializer = null;
   protected DataSource dataSource = null;
   protected FileHandler fileHandler;
   protected FileCleanUpTracker fileCleanUpTracker;
   boolean backupNonMickeyTables = false;
   protected PasswordProvider passwordProvider = null;
   protected SevenZipArchiver archiverSevenZip = null;

   protected void initDBAdapter(DBAdapter dbAdapter) {
      if (this.dbAdapter == null) {
         if (dbAdapter instanceof WrappedDBAdapter) {
            this.dbAdapter = ((WrappedDBAdapter)dbAdapter).getDBAdapter(0);
         } else {
            this.dbAdapter = dbAdapter;
         }
      }
   }

   protected void initDBInitializer(DBInitializer dbInitializer) {
      if (this.dbInitializer == null) {
         this.dbInitializer = dbInitializer;
      }
   }

   protected void initSQLGenerator(SQLGenerator sqlGenerator) {
      if (this.sqlGenerator == null) {
         this.sqlGenerator = sqlGenerator;
      }
   }

   protected void initDataSource(DataSource dataSource) {
      if (this.dataSource == null) {
         this.dataSource = dataSource;
      }
   }

   protected void initialize(Properties dbProps) {
      try {
         this.initVersionHandler(dbProps.getProperty("VersionHandler"));
         this.backupRestoreListener = dbProps.getProperty("BackupRestoreListener");
         this.backupSanityChecker = dbProps.getProperty("BackupRestoreSanityChecker");
         this.backupNonMickeyTables = Boolean.parseBoolean(dbProps.getProperty("backup.nonmickey.tables", "false"));
         String handlerClass = dbProps.getProperty("PasswordProvider");
         if (handlerClass != null && !handlerClass.isEmpty()) {
            this.passwordProvider = (PasswordProvider)Thread.currentThread().getContextClassLoader().loadClass(handlerClass).newInstance();
         } else {
            this.passwordProvider = new BackupPasswordProvider();
         }

         if (this.backupRestoreListener != null && !this.backupRestoreListener.equals("") && backupListener == null) {
            String[] messageListeners = this.backupRestoreListener.split(",");

            for (String listener : messageListeners) {
               try {
                  backupListener = (MessageListener)Thread.currentThread().getContextClassLoader().loadClass(listener).newInstance();
                  Messenger.subscribe("BackupStatusTopic", backupListener, true, null);
               } catch (Exception var10) {
                  LOGGER.log(Level.SEVERE, "Exception occured while subscribing to {0}", "BackupStatusTopic");
                  var10.printStackTrace();
               }
            }
         }

         if (this.backupSanityChecker != null && !this.backupSanityChecker.equals("") && backupChecker == null) {
            try {
               backupChecker = (BackupRestoreSanityChecker)Thread.currentThread().getContextClassLoader().loadClass(this.backupSanityChecker).newInstance();
            } catch (Exception var9) {
               LOGGER.log(Level.SEVERE, "Exception occured while creating SanityChecker :: {0}", this.backupSanityChecker);
               var9.printStackTrace();
            }
         }

         this.fileHandler = BackupRestoreUtil.getFileHandler();
         this.fileCleanUpTracker = FileCleanUpTracker.getInstance();
         this.archiverSevenZip = SevenZip.archiverBinary(Paths.get(SevenZipUtils.get7zPath()));
      } catch (Exception var11) {
         throw new RuntimeException(var11);
      }
   }

   protected void initVersionHandler(String versionHandler) throws BackupRestoreException {
      LOGGER.log(Level.INFO, "BackUp/Restore Version handler :::: {0}", versionHandler);
      if (versionHandler != null) {
         try {
            this.backupRestoreHandler = (VersionHandler)Thread.currentThread().getContextClassLoader().loadClass(versionHandler).newInstance();
         } catch (Exception var3) {
            throw new BackupRestoreException(BackupErrors.PROBLEM_INITIALIZING_VERSION_HANDLER, var3);
         }
      }
   }

   protected abstract void flushBuffers(Statement var1) throws BackupRestoreException;

   protected abstract BackupResult doIncrementalBackup(BackupDBParams var1) throws BackupRestoreException;

   protected abstract BackupResult doFullBackup(BackupDBParams var1) throws BackupRestoreException;

   protected abstract File generateIndexFile(BackupDBParams var1, BackupStatus var2) throws BackupRestoreException;

   protected Properties generateIndexProperties(BackupDBParams params, BackupStatus status) {
      Properties p = new Properties();
      p.setProperty("zipfilename", status.getZipFileName());
      p.setProperty("backup_type", String.valueOf(status.getBackupType()));
      p.setProperty("backup_tag", CryptoUtil.encrypt(String.valueOf(System.currentTimeMillis())));
      p.setProperty("sizeOfDB", params.databaseSize + " Bytes");
      p.setProperty("osname", OSCheckUtil.getOSName());
      String oldCryptTag = PersistenceInitializer.getConfigurationValue("CryptTag") == null
         ? "MLITE_ENCRYPT_DECRYPT"
         : PersistenceInitializer.getConfigurationValue("CryptTag");
      p.put("oldCryptTag", oldCryptTag);
      if (params.backupMode == BackupRestoreConfigurations.BACKUP_MODE.ONLINE_BACKUP) {
         p.setProperty("fullbackup_zipname", params.fullbackup_zipname == null ? "" : params.fullbackup_zipname);
         p.setProperty("previous_incr_backup_zipnames", params.previous_incr_backup_zipnames == null ? "" : params.previous_incr_backup_zipnames);
      }

      return p;
   }

   @Override
   public void enableIncrementalBackup() throws BackupRestoreException {
      LOGGER.log(Level.FINE, "No specific handling required for enabling Incremental Backup");
   }

   @Override
   public void disableIncrementalBackup() throws BackupRestoreException {
      LOGGER.log(Level.FINE, "No specific handling required for disabling Incremental Backup");
   }

   @Override
   public BackupResult doBackup(BackupDBParams params) throws BackupRestoreException {
      try {
         LOGGER.log(Level.INFO, "BackupDBParams for performing backup :: {0}", params.toString());
         if (backupDBInProgress) {
            LOGGER.log(Level.WARNING, "Already a backup DB process is running.");
            throw new BackupRestoreException(BackupErrors.ALREADY_BACKUP_RUNNING);
         } else {
            File backupFile = new File(params.backupFolder + File.separator + params.zipFileName);
            if (backupFile.exists()) {
               LOGGER.log(Level.INFO, "Already a file/directory with this name [{0}] is found.", backupFile.getAbsolutePath());
               throw new BackupRestoreException(BackupErrors.BACKUP_FILE_ALREADY_EXISTS);
            } else {
               this.validateBackupDBParams(params);

               try (Connection conn = this.dataSource.getConnection()) {
                  params.databaseSize = this.dbAdapter.getSizeOfDB(conn);
               } catch (SQLException var50) {
                  var50.printStackTrace();
                  params.databaseSize = -1L;
               }

               if (!params.backupFolder.exists() && !params.backupFolder.mkdirs()) {
                  throw new BackupRestoreException(BackupErrors.UNABLE_TO_CREATE_BACKUP_DIRECTORY);
               } else {
                  BackupResult backupResult = null;
                  long expectedTime = -1L;
                  Row prevBackup = this.getPreviousBackupDetails(params.backupType.getValue());
                  if (this.passwordProvider != null) {
                     try {
                        params.archivePassword = this.passwordProvider.getPassword(params);
                     } catch (PasswordException var45) {
                        throw new BackupRestoreException(BackupErrors.PROBLEM_GENERATING_PASSWORD, var45);
                     }
                  }

                  if (prevBackup != null && params.databaseSize > 0L) {
                     long databaseOldSize = (Long)prevBackup.get("DATABASE_SIZE");
                     if (databaseOldSize > 0L) {
                        long prevBackupSize = (Long)prevBackup.get("BACKUP_ZIPSIZE");
                        if (prevBackupSize > 0L) {
                           params.expectedBackupSize = prevBackupSize * params.databaseSize / databaseOldSize;
                           LOGGER.log(Level.INFO, "Expected Backup Size :: " + params.expectedBackupSize + " Bytes");
                        } else {
                           LOGGER.log(Level.INFO, "Expected Backup Size cannot be found.");
                        }

                        long prevBackupStartTime = (Long)prevBackup.get("BACKUP_STARTTIME");
                        long prevBackupEndTime = (Long)prevBackup.get("BACKUP_ENDTIME");
                        if (prevBackupEndTime > 0L && prevBackupStartTime > 0L) {
                           expectedTime = (prevBackupEndTime - prevBackupStartTime) * params.databaseSize / databaseOldSize;
                           LOGGER.log(Level.INFO, "Expected Backup Time :: " + expectedTime + " ms");
                        } else {
                           LOGGER.log(Level.INFO, "Expected backup time cannot be found.");
                        }
                     } else {
                        LOGGER.log(Level.INFO, "Approximate time and space for backup can't be calculated.");
                     }
                  } else {
                     LOGGER.log(Level.INFO, "This is the first backup of this type. So approximate time and space for backup can't be calculated.");
                  }

                  boolean enableProgressBar = false;
                  ProgressBar.PROGRESS_BAR_TYPE progressBarType = null;
                  if (params.backupContentType == BackupRestoreConfigurations.BACKUP_CONTENT_TYPE.BINARY) {
                     if (BackupDB.BACKUP_DB_USING_SCRIPTS) {
                        if (expectedTime > 0L) {
                           progressBarType = ProgressBar.PROGRESS_BAR_TYPE.FLOW_BAR;
                        } else {
                           progressBarType = ProgressBar.PROGRESS_BAR_TYPE.LOADING_CIRCLE;
                        }

                        enableProgressBar = true;
                     } else if (expectedTime > 0L) {
                        progressBarType = ProgressBar.PROGRESS_BAR_TYPE.SIMPLE_PERCENTAGE;
                        enableProgressBar = true;
                     }
                  }

                  ProgressBar progressBar = null;
                  if (enableProgressBar) {
                     progressBar = new ProgressBar(expectedTime, progressBarType, "Backing-up ...", BackupDB.BACKUP_DB_USING_SCRIPTS);
                     progressBar.startProgressBar();
                  }

                  try {
                     backupDBInProgress = true;
                     if (!this.hasPermissionForBackup()) {
                        BackupStatus backupStatus = getBackupStatus(params);
                        backupStatus.setStatus(BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_FAILED);
                        sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_FAILED);
                        LOGGER.log(Level.SEVERE, "Not Enough Permission to execute Backup");
                        throw new BackupRestoreException(BackupErrors.NOT_ENOUGH_PERMISSION_FOR_BACKUP);
                     }

                     this.checkForSpace(params);
                     if (params.backupContentType == BackupRestoreConfigurations.BACKUP_CONTENT_TYPE.DUMP) {
                        backupResult = this.doTableBackup(params);
                     } else {
                        backupResult = this.doDBBackup(params);
                     }

                     backupResult.setArchivePassword(params.archivePassword);
                     backupResult.setArchiveEncAlgo(params.archiveEncAlgo);
                     if (backupChecker != null) {
                        try {
                           boolean backupTestResult = backupChecker.checkBackup(backupResult);
                           if (!backupTestResult) {
                              LOGGER.log(Level.SEVERE, "Sanity Checker returned Backup Failed");
                              backupResult.setBackupStatus(BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_FAILED);
                           }
                        } catch (Exception var44) {
                           throw new BackupRestoreException(BackupErrors.SANITY_TEST_FAILED, var44);
                        }
                     }
                  } finally {
                     if (enableProgressBar) {
                        try {
                           progressBar.endProgressBar();
                        } catch (InterruptedException var43) {
                           throw new BackupRestoreException(BackupErrors.PROGRESS_BAR_INTERRUPTED, var43);
                        }
                     }

                     backupDBInProgress = false;
                     if (BackupDB.SHOW_STATUS) {
                        ConsoleOut.println("\nBackup OS         : " + OSCheckUtil.getOSName());

                        try {
                           byte arch = this.dbInitializer.getDBArchitecture();
                           if (arch > 0) {
                              ConsoleOut.println("Database Arch     : " + arch);
                           }

                           String version = this.dbInitializer.getVersion();
                           if (version != null && !version.equals("")) {
                              ConsoleOut.println("Database Version  : " + version);
                           }
                        } catch (Exception var42) {
                           var42.printStackTrace();
                        }

                        ConsoleOut.println("");
                     }
                  }

                  LOGGER.log(Level.INFO, "backupResult :: {0}", backupResult.toString());
                  return backupResult;
               }
            }
         }
      } catch (BackupRestoreException var51) {
         BackupStatus backupStatus = getBackupStatus(params);
         backupStatus.setStatus(BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_FAILED);
         backupStatus.setExceptionContext(var51);
         sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_FAILED);
         throw var51;
      }
   }

   protected void validateBackupDBParams(BackupDBParams params) throws BackupRestoreException {
      if (params.backupFolder == null) {
         throw new BackupRestoreException(BackupErrors.BACKUP_DIRECTORY_NOT_SPECIFIED);
      } else if (params.zipFileName == null) {
         throw new BackupRestoreException(BackupErrors.ZIPFILE_NAME_NOT_SPECIFIED);
      } else if (params.backupContentType == null) {
         throw new BackupRestoreException(BackupErrors.BACKUP_CONTENT_TYPE_NOT_SPECIFIED);
      } else {
         if (params.backupType == null) {
            params.backupType = BackupRestoreConfigurations.BACKUP_TYPE.FULL_BACKUP;
         }
      }
   }

   private Row getPreviousBackupDetails(int type) {
      Criteria c = new Criteria(Column.getColumn("BackupDetails", "BACKUP_TYPE"), type, 0);
      c = c.and(Column.getColumn("BackupDetails", "BACKUP_STATUS"), BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_SUCCESSFULLY_COMPLETED.getValue(), 0);
      SelectQuery sq = new SelectQueryImpl(Table.getTable("BackupDetails"));
      sq.addSelectColumn(Column.getColumn("BackupDetails", "BACKUP_ID").maximum());
      sq.setCriteria(c);
      c = new Criteria(new Column("BackupDetails", "BACKUP_ID"), new DerivedColumn("BACKUP_ID", sq), 0);
      sq = new SelectQueryImpl(Table.getTable("BackupDetails"));
      sq.addSelectColumn(Column.getColumn("BackupDetails", "*"));
      sq.setCriteria(c);

      try {
         DataObject dob = DataAccess.get(sq);
         if (!dob.isEmpty()) {
            return dob.getRow("BackupDetails");
         }
      } catch (DataAccessException var5) {
         var5.printStackTrace();
      }

      return null;
   }

   protected BackupResult doDBBackup(BackupDBParams params) throws BackupRestoreException {
      LOGGER.log(Level.INFO, params.toString());
      return params.backupType == BackupRestoreConfigurations.BACKUP_TYPE.FULL_BACKUP ? this.doFullBackup(params) : this.doIncrementalBackup(params);
   }

   @Deprecated
   protected abstract BackupResult doTableBackup(BackupDBParams var1) throws BackupRestoreException;

   protected static void sendBackupStatusNotification(BackupStatus backupStatus, BackupRestoreConfigurations.BACKUP_STATUS status) throws BackupRestoreException {
      backupStatus.setStatus(status);
      LOGGER.log(Level.INFO, "backupStatus :: {0}", backupStatus.toString());

      try {
         Messenger.publish("BackupStatusTopic", backupStatus);
      } catch (Exception var3) {
         throw new BackupRestoreException(BackupErrors.PROBLEM_PUBLISHING_BACKUP_STATUS, var3);
      }
   }

   protected static BackupStatus getBackupStatus(BackupDBParams params) {
      BackupStatus status = new BackupStatus();
      status.setBackupFolder(params.backupFolder);
      status.setBackupID(params.backupID);
      status.setBackupStartTime(params.backupStartTime);
      status.setBackupType(params.backupType);
      status.setZipFileName(params.zipFileName);
      status.setBackupEndTime(params.backupEndTime);
      return status;
   }

   private Map<String, List<File>> getConfFiles() throws DataAccessException, MalformedURLException, SAXException, IOException, InterruptedException {
      Map<String, List<File>> ddMap = new HashMap<>();
      DataObject moduleDO = DataAccess.get("Module", (Criteria)null);
      LOGGER.log(Level.INFO, "moduleDO :: {0}", moduleDO);
      Iterator<?> iterator = moduleDO.getRows("Module");
      Row moduleRow = null;
      String confHome = SERVER_HOME + File.separator + "conf" + File.separator;
      this.addFile(ddMap, "conf", new File(confHome, "module.xml"));
      List<String> includeFileList = new ArrayList<>();
      includeFileList.add("com/adventnet/db/persistence/metadata/conf/data-dictionary.xml");
      this.unZip(new File(SERVER_HOME + "/lib/AdvPersistence.jar"), new File("tmp"), includeFileList, null);
      this.addFile(ddMap, "conf/Persistence", new File("tmp/com/adventnet/db/persistence/metadata/conf/data-dictionary.xml"));

      while (iterator.hasNext()) {
         moduleRow = (Row)iterator.next();
         LOGGER.log(Level.INFO, "Processing the moduleRow :: {0}", moduleRow);
         String moduleName = (String)moduleRow.get(3);
         String key = "conf/" + moduleName;
         File ddFile = new File(confHome, moduleName + File.separator + "dd-files.xml");
         LOGGER.log(Level.INFO, "dd File :: [{0}]", ddFile);
         if (ddFile.exists()) {
            this.addFile(ddMap, key, ddFile);
            DataObject ddFilesDO = Xml2DoConverter.transform(new URL(URLDecoder.decode(ddFile.toURI().toURL().toExternalForm(), "UTF-8")));
            LOGGER.log(Level.INFO, "DD File Entries for module [{0}] :: {1}", new Object[]{moduleName, ddFilesDO});
            Iterator<?> ddFileIterator = ddFilesDO.getRows("ConfFile", (Criteria)null);

            while (ddFileIterator.hasNext()) {
               Row confFileRow = (Row)ddFileIterator.next();
               String url = (String)confFileRow.get(2);
               File customAttributeFile = new File(confHome + moduleName + File.separator + url);
               String newKey = "conf/" + moduleName + "/" + url;
               newKey = newKey.substring(0, newKey.lastIndexOf("/"));
               this.addFile(ddMap, newKey, customAttributeFile);
            }
         } else {
            ddFile = new File(confHome + moduleName + File.separator + "data-dictionary.xml");
            LOGGER.log(Level.INFO, "data-dictionary File :: [{0}]", ddFile);
            if (ddFile.exists()) {
               this.addFile(ddMap, key, ddFile);
            } else {
               LOGGER.log(Level.INFO, "Neither dd-files.xml nor data-dictionary.xml is present in the module :: [{0}], hence ignoring", moduleName);
            }
         }

         File customAttributeFile = new File(confHome + moduleName + File.separator + "extended_dd.attr");
         if (customAttributeFile.exists()) {
            this.addFile(ddMap, key, customAttributeFile);
         }
      }

      File dynamicFile = new File(confHome + "CustomAttr" + File.separator + "dynamic.atr");
      if (dynamicFile.exists()) {
         this.addFile(ddMap, "conf" + File.separator + "CustomAttr", dynamicFile);
      }

      LOGGER.log(Level.INFO, "Finished copyDDFiles ... :: {0}", ddMap);
      return ddMap;
   }

   protected String getConfFilesLocation(File backupFolder) throws BackupRestoreException {
      try {
         this.copyConfFiles(backupFolder);
         this.copyUDTFiles(backupFolder);
         return new File(backupFolder + File.separator + "conf").getCanonicalPath();
      } catch (Exception var3) {
         throw new BackupRestoreException(BackupErrors.PROBLEM_COPYING_CONF_FILES, var3);
      }
   }

   protected void copyConfFiles(File backupFolder) throws IOException, DataAccessException, SAXException, InterruptedException {
      Map<String, List<File>> confFiles = this.getConfFiles();

      for (Entry<String, List<File>> me : confFiles.entrySet()) {
         String key = me.getKey();
         List<File> value = me.getValue();
         File tempFile = new File(backupFolder, key);

         for (File file : value) {
            this.fileHandler.copy(file, new File(tempFile, file.getName()));
         }
      }

      this.fileHandler.delete(new File[]{new File("tmp")});
   }

   protected void copyUDTFiles(File backupFolder) throws IOException {
      File udtDir = new File(SERVER_HOME + File.separator + "conf" + File.separator + "udt");
      File backupUdtDir = new File(backupFolder + File.separator + "conf" + File.separator + "udt");
      if (!backupUdtDir.exists()) {
         backupUdtDir.mkdirs();
      }

      File[] listOfFiles = udtDir.listFiles();
      if (listOfFiles != null && listOfFiles.length != 0) {
         for (File udtFile : listOfFiles) {
            this.fileHandler.copy(udtFile, new File(backupUdtDir, udtFile.getName()));
         }
      }
   }

   private void addFile(Map<String, List<File>> fileMap, String key, File file) {
      List<File> ddFiles = fileMap.get(key);
      if (ddFiles == null) {
         ddFiles = new ArrayList<>();
         fileMap.put(key, ddFiles);
      }

      ddFiles.add(file);
   }

   @Override
   public void doCleanup(List<String> filesToBeDeleted) {
      File[] files = filesToBeDeleted.stream().map(File::new).toArray(File[]::new);
      this.fileHandler.delete(files);
   }

   @Override
   public BackupResult doFileBackup(
      String backupDir, String backupFileName, List<String> directoriesToBeArchived, String versionHandlerName, Properties prefProps
   ) throws BackupRestoreException {
      BackupResult backupResult = new BackupResult(backupFileName, backupDir);
      backupResult.setBackupMode(BackupRestoreConfigurations.BACKUP_MODE.FILE_BACKUP);

      BackupResult var9;
      try {
         if (backupDBInProgress) {
            LOGGER.log(Level.WARNING, "Already a backup DB process is running.");
            throw new BackupRestoreException(BackupErrors.ALREADY_BACKUP_RUNNING);
         }

         backupDBInProgress = true;
         this.initVersionHandler(versionHandlerName);
         backupFileName = this.getBackUpFileName(backupFileName);
         backupResult.setBackupFile(backupFileName);
         File backUpDirPath = new File(backupDir == null ? "../Backup/" : backupDir);
         if (!backUpDirPath.exists()) {
            backUpDirPath.mkdir();
         }

         backupDir = backUpDirPath.getCanonicalPath();
         backupResult.setBackupFolder(backupDir);
         LOGGER.log(Level.INFO, "BackUp file directory ::: {0}", backupDir);
         String zipFileName = backupDir + File.separator + backupFileName;
         LOGGER.log(Level.INFO, "Zip file path ::: {0}", zipFileName);
         backupResult.setStartTime(System.currentTimeMillis());
         ZipUtils.zip(zipFileName, directoriesToBeArchived, true, prefProps);
         backupResult.setEndTime(System.currentTimeMillis());
         backupResult.calculateDuration();
         backupResult.setBackupStatus(BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_SUCCESSFULLY_COMPLETED);
         var9 = backupResult;
      } catch (Exception var13) {
         var13.printStackTrace();
         backupResult.setBackupStatus(BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_FAILED);
         return backupResult;
      } finally {
         backupDBInProgress = false;
      }

      return var9;
   }

   @Override
   public boolean abortBackup() throws BackupRestoreException {
      if (!backupDBInProgress) {
         return false;
      } else {
         backupDBInProgress = false;
         return true;
      }
   }

   protected String getBackUpFileName(String backupFile) {
      if (backupFile == null) {
         Date today = Calendar.getInstance().getTime();
         SimpleDateFormat formatter = new SimpleDateFormat("yyMMdd-HHmm");
         backupFile = formatter.format(today);
      }

      return backupFile;
   }

   protected void addSpecXMLEntryToProps(Properties props) throws IOException {
      FileInputStream fis = null;

      try {
         File specsFile = new File(SERVER_HOME + "/Patch/specs.xml");
         if (specsFile.exists()) {
            props.setProperty("AllVersions", this.getAllVersions(specsFile));
         }
      } finally {
         if (fis != null) {
            fis.close();
         }
      }
   }

   protected String getAllVersions(File specsFile) throws IOException {
      byte[] b = Files.readAllBytes(specsFile.toPath());
      String strFromSpecsFile = new String(b);
      return strFromSpecsFile.substring(strFromSpecsFile.indexOf(" AllVersions=") + 14, strFromSpecsFile.indexOf(" Versions=") - 1);
   }

   protected List<String> getTableNamesForBackUp() throws BackupRestoreException {
      if (this.backupNonMickeyTables) {
         LOGGER.log(Level.INFO, "Backup Non Mickey Tables");
         return this.getTablesFromDatabaseMetaData();
      } else {
         LOGGER.log(Level.INFO, "Backup Mickey Tables");
         return this.getTablesFromMickeyMetaData();
      }
   }

   private List<String> getTablesFromMickeyMetaData() throws BackupRestoreException {
      List<String> tableList = new ArrayList<>();

      try {
         for (String tableName : MetaDataUtil.getTableNamesInDefinedOrder()) {
            TableDefinition tDef = MetaDataUtil.getTableDefinitionByName(tableName);
            if (tDef.isTemplate()) {
               TemplateMetaHandler templateHandler = MetaDataUtil.getTemplateHandler(tDef.getModuleName());
               List<String> templateInstances = templateHandler.getTemplateInstancesForBackUp(tDef.getTableName());
               if (templateInstances != null) {
                  for (int k = 0; k < templateInstances.size(); k++) {
                     if (!tableList.contains(templateInstances.get(k))) {
                        tableList.add(templateInstances.get(k));
                     }
                  }
               }
            } else if (tDef.creatable()) {
               if (!tableList.contains(tDef.getTableName())) {
                  tableList.add(tDef.getTableName());
               }
            } else {
               try (Connection c = this.dataSource.getConnection()) {
                  if (this.dbAdapter.isTablePresentInDB(c, null, tableName) && !tableList.contains(tDef.getTableName())) {
                     tableList.add(tDef.getTableName());
                  }
               } catch (SQLException var19) {
                  throw new BackupRestoreException(BackupErrors.PROBLEM_FETCHING_TABLE_NAMES, var19);
               }
            }
         }

         tableList.addAll(TableArchiverUtil.getTableNamesForBackup());
      } catch (MetaDataException var20) {
         var20.printStackTrace();
      }

      return tableList;
   }

   private List<String> getTablesFromDatabaseMetaData() throws BackupRestoreException {
      List<String> tableList = new ArrayList<>();
      Connection c = null;
      ResultSet rs = null;

      try {
         c = this.dataSource.getConnection();
         DatabaseMetaData md = c.getMetaData();
         String[] types = new String[]{"TABLE"};
         rs = md.getTables(null, null, "%", types);

         while (rs.next()) {
            tableList.add(rs.getString("TABLE_NAME"));
         }
      } catch (SQLException var20) {
         var20.printStackTrace();
      } finally {
         if (rs != null) {
            try {
               rs.close();
            } catch (SQLException var18) {
               var18.printStackTrace();
            }
         }

         if (c != null) {
            try {
               c.close();
            } catch (SQLException var17) {
               var17.printStackTrace();
            }
         }
      }

      try {
         HierarchyProcessor hp = new HierarchyProcessor(tableList, this.dataSource, this.dbAdapter);
         int levels = hp.getTotalLevels();
         List<String> newTableList = new ArrayList<>();

         for (int i = 1; i <= levels; i++) {
            LOGGER.log(Level.INFO, "Adding Tables to List :: Level :: {0}", i);
            newTableList.addAll(hp.getLevel(i));
         }

         return newTableList;
      } catch (Exception var19) {
         throw new BackupRestoreException(BackupErrors.PROBLEM_FETCHING_TABLE_NAMES, var19);
      }
   }

   @Override
   public void cleanBackupConfigFiles() throws BackupRestoreException {
      LOGGER.log(Level.FINE, "No clean up required");
   }

   protected boolean hasPermissionForBackup() {
      boolean backupPermission = true;

      try {
         if (!this.dbAdapter.isBundledDB()) {
            try (Connection conn = this.dataSource.getConnection()) {
               backupPermission = this.dbAdapter.hasPermissionForBackup(conn);
            }
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Could not check for backup permission. Assuming there is permission for backup.");
         var15.printStackTrace();
      }

      LOGGER.log(Level.INFO, "Has permission for backup : " + backupPermission);
      return backupPermission;
   }

   protected void checkForSpace(BackupDBParams params) throws BackupRestoreException {
      if (!params.backupFolder.exists()) {
         LOGGER.log(Level.SEVERE, "Backup Folder :: [{0}] does not exists.", params.backupFolder);
         throw new BackupRestoreException(BackupErrors.BACKUP_DIRECTORY_DOES_NOT_EXIST);
      } else {
         long freeSpace = params.backupFolder.getFreeSpace();
         if (params.expectedBackupSize > 0L && freeSpace > 0L) {
            if (params.expectedBackupSize * 2L >= freeSpace) {
               LOGGER.log(
                  Level.SEVERE,
                  "Free space in the location where the backup needs to be saved is "
                     + freeSpace
                     + ". The free space required is around "
                     + 2L * params.expectedBackupSize
                     + " since the expected backup size is "
                     + params.expectedBackupSize
               );
               throw new BackupRestoreException(BackupErrors.INSUFFICIENT_STORAGE_SPACE);
            }

            LOGGER.log(Level.INFO, "Assuming that there is enough space to store the backup file");
         } else {
            LOGGER.log(Level.WARNING, "The space check cannot be performed.");
         }
      }
   }

   @Override
   public boolean isIncrementalBackupValid() throws BackupRestoreException {
      return !this.isIncrementalDisabled() && this.dbAdapter.isBundledDB();
   }

   protected boolean isIncrementalDisabled() {
      String value = PersistenceInitializer.getConfigurationProps("BackupRestore").getProperty("backup.incremental.disable", "false");
      return Boolean.parseBoolean(value);
   }

   protected void executeCommand(List<String> cmds, Properties envProps, String errorMsgToIgnore) throws BackupRestoreException {
      BackupRestoreUtil.executeCommand(cmds, envProps, errorMsgToIgnore);
   }

   protected void zip(
      File zipFolder,
      String zipFileName,
      File contentDirectory,
      boolean includeContentDirectoryToo,
      boolean includeFilesInContentDirectory,
      List<String> includeFileList,
      List<String> excludeFileList,
      String archivePassword,
      String encAlgo
   ) throws BackupRestoreException {
      BaseDirInclusion baseDirInclusion = includeContentDirectoryToo
         ? BaseDirInclusion.ENTIRE
         : (includeFilesInContentDirectory ? BaseDirInclusion.ONLY_FILES : BaseDirInclusion.SELECTIVE);

      try {
         Builder compress = SevenZip.compressBuilder()
            .archiveFile(zipFolder.toPath().toAbsolutePath().resolve(zipFileName))
            .baseDirInclusion(baseDirInclusion)
            .validateExtension(false);
         compress.baseDirectory(contentDirectory != null ? contentDirectory.toPath() : zipFolder.toPath().getParent());
         compress.entriesToInclude((List)(includeFileList != null ? includeFileList : new ArrayList()));
         compress.entriesToExclude((List)(excludeFileList != null ? excludeFileList : new ArrayList()));
         compress.password(archivePassword.toCharArray());
         this.archiverSevenZip.compress(compress.build());
      } catch (Exception var12) {
         throw new BackupRestoreException(BackupErrors.PROBLEM_WHILE_ZIPPING, var12);
      }
   }

   protected void appendInZip(String zipFilePath, List<String> includeFileList, String archivePassword, String encAlgo) throws BackupRestoreException {
      try {
         Builder compress = SevenZip.compressBuilder()
            .archiveFile(Paths.get(zipFilePath))
            .baseDirectory(Paths.get(zipFilePath).getParent())
            .baseDirInclusion(BaseDirInclusion.SELECTIVE)
            .password(archivePassword.toCharArray())
            .validateExtension(false);
         compress.entriesToInclude((List)(includeFileList != null ? includeFileList : new ArrayList()));
         this.archiverSevenZip.compress(compress.build());
      } catch (Exception var6) {
         throw new BackupRestoreException(BackupErrors.PROBLEM_WHILE_ZIPPING, var6);
      }
   }

   protected void unZip(File zipFile, File destinationFolder, List<String> includeFileList, List<String> excludeFileList) throws IOException, InterruptedException {
      try {
         ZipArchiver archiverZip = Zip.archiverBinary(Paths.get(SevenZipUtils.get7zPath()));
         com.zoho.toolkit.commons.archive.ZipExtract.Builder extract = Zip.extractBuilder()
            .archiveFile(zipFile.toPath())
            .destination(destinationFolder.toPath());
         extract.entriesToInclude((List)(includeFileList != null ? includeFileList : new ArrayList()));
         extract.entriesToExclude((List)(excludeFileList != null ? excludeFileList : new ArrayList()));
         archiverZip.extract(extract.build());
      } catch (Exception var7) {
         throw new IOException("Exception occurs while extracting the archive", var7);
      }
   }
}
