package com.adventnet.db.adapter;

import com.adventnet.cp.WrappedConnection;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.migration.util.DBMigrationUtil;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.ElementTransformer;
import com.adventnet.db.persistence.metadata.MetaDataAccess;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.DataSourcePlugIn;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.mfw.RestoreDB;
import com.adventnet.mfw.VersionHandler;
import com.adventnet.mfw.message.MessageListener;
import com.adventnet.mfw.message.Messenger;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.json.Json2DoConverter;
import com.adventnet.persistence.migration.MigrationUtil;
import com.zoho.conf.Configuration;
import com.zoho.dddiff.DataDictionaryAggregator;
import com.zoho.dddiff.DataDictionaryDiff;
import com.zoho.dddiff.ModifiedElement;
import com.zoho.framework.utils.FileCleanUpTracker;
import com.zoho.framework.utils.FileHandler;
import com.zoho.framework.utils.FileUtils;
import com.zoho.framework.utils.archive.SevenZipUtils;
import com.zoho.mickey.crypto.BackupPasswordProvider;
import com.zoho.mickey.crypto.PasswordProvider;
import com.zoho.mickey.exception.PasswordException;
import com.zoho.toolkit.commons.archive.SevenZip;
import com.zoho.toolkit.commons.archive.SevenZipArchiver;
import com.zoho.toolkit.commons.archive.SevenZipExtract.Builder;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.DataSource;
import javax.xml.parsers.ParserConfigurationException;
import org.xml.sax.SAXException;

public abstract class AbstractRestoreHandler implements RestoreHandler {
   private static final Logger LOGGER = Logger.getLogger(AbstractRestoreHandler.class.getName());
   public static final String RESTORE_STATUS_TOPIC = "RestoreStatusTopic";
   protected VersionHandler backupRestoreHandler = null;
   protected String restoreSanityChecker = null;
   protected String restoreRestoreListener = null;
   BackupRestoreSanityChecker restoreChecker = null;
   protected static final String SERVER_HOME = AppResources.SERVER_HOME;
   protected DBAdapter dbAdapter = null;
   protected SQLGenerator sqlGenerator = null;
   protected DBInitializer dbInitializer = null;
   protected DataSource dataSource = null;
   protected PasswordProvider passwordProvider = null;
   private WrappedDBAdapter wrappedDbAdapter = null;
   protected FileHandler fileHandler;
   protected FileCleanUpTracker fileCleanUpTracker;
   protected SevenZipArchiver archiverSevenZip = null;
   private File tempBackupDir;

   protected void initDBAdapter(DBAdapter dbAdapter) {
      if (this.dbAdapter == null) {
         if (dbAdapter instanceof WrappedDBAdapter) {
            this.wrappedDbAdapter = (WrappedDBAdapter)dbAdapter;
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
         this.restoreRestoreListener = dbProps.getProperty("BackupRestoreListener");
         this.restoreSanityChecker = dbProps.getProperty("BackupRestoreSanityChecker");
         if (this.restoreRestoreListener != null && !this.restoreRestoreListener.equals("")) {
            String[] messageListeners = this.restoreRestoreListener.split(",");

            for (String listener : messageListeners) {
               try {
                  Messenger.subscribe(
                     "RestoreStatusTopic", (MessageListener)Thread.currentThread().getContextClassLoader().loadClass(listener).newInstance(), true, null
                  );
               } catch (Exception var9) {
                  LOGGER.log(Level.SEVERE, "Exception occured while subscribing to {0}", "RestoreStatusTopic");
                  var9.printStackTrace();
               }
            }
         }

         if (this.restoreSanityChecker != null && !this.restoreSanityChecker.equals("")) {
            try {
               this.restoreChecker = (BackupRestoreSanityChecker)Thread.currentThread()
                  .getContextClassLoader()
                  .loadClass(this.restoreSanityChecker)
                  .newInstance();
            } catch (Exception var8) {
               LOGGER.log(Level.SEVERE, "Exception occured while creating SanityChecker :: {0}", this.restoreSanityChecker);
               var8.printStackTrace();
            }
         }

         try {
            String handlerClass = dbProps.getProperty("PasswordProvider");
            if (handlerClass != null && !handlerClass.isEmpty()) {
               this.passwordProvider = (PasswordProvider)Thread.currentThread().getContextClassLoader().loadClass(handlerClass).newInstance();
            } else {
               this.passwordProvider = new BackupPasswordProvider();
            }
         } catch (IllegalAccessException | ClassNotFoundException | InstantiationException var10) {
            var10.printStackTrace();
            throw var10;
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
            throw new BackupRestoreException(RestoreErrors.PROBLEM_INITIALIZING_VERSION_HANDLER, var3);
         }
      }
   }

   protected boolean isBackupCompatible(String fullBackupZipFileName, BackupRestoreConfigurations.RESET_MICKEY resetMickeyType, String password) throws BackupRestoreException {
      File tmpDir = new File("tmp");
      if (System.getProperty("force.restore") == null
         ? !Configuration.getBoolean("force.restore", "false")
         : !System.getProperty("force.restore").equalsIgnoreCase("true")) {
         boolean var56;
         try {
            try {
               List<String> includeFileList = new ArrayList<>();
               includeFileList.add("conf");
               includeFileList.add("dcinfo.json");
               includeFileList.add("edtinfo.json");
               this.unZip(new File(fullBackupZipFileName), tmpDir, includeFileList, null, password);
            } catch (Exception var45) {
               throw new BackupRestoreException(RestoreErrors.PROBLEM_WHILE_UNZIPPING, var45);
            }

            if (resetMickeyType == BackupRestoreConfigurations.RESET_MICKEY.RESET) {
               try {
                  PersistenceInitializer.resetMickey(true);
               } catch (Exception var44) {
                  throw new BackupRestoreException(RestoreErrors.PROBLEM_RESETTING_MICKEY, var44);
               }
            }

            boolean ddCompatibility = false;
            boolean customAttributeCompatibility = false;
            DataDictionary metaDD = null;
            DataDictionary persDD = null;

            try {
               File tmpConf = new File(tmpDir, "conf");
               String backUpConfDir = tmpConf.toString();
               String existingConfDir = SERVER_HOME + "/conf";
               LOGGER.log(Level.INFO, "backupConfDir :: [{0}]", backUpConfDir);
               LOGGER.log(Level.INFO, "existingConfDir :: [{0}]", existingConfDir);
               URL metaDDURL = DataDictionary.class.getResource("conf/meta-dd.xml");
               metaDD = MetaDataAccess.loadDataDictionary(metaDDURL, false);
               URL persDDURL = DataDictionary.class.getResource("conf/data-dictionary.xml");
               persDD = MetaDataAccess.loadDataDictionary(persDDURL, false);
               DataDictionaryAggregator oldAggregator = MigrationUtil.getAllDataDictionaries(backUpConfDir);
               DataDictionaryAggregator newAggregator = MigrationUtil.getAllDataDictionaries(existingConfDir);
               File persdd = new File(backUpConfDir + "/Persistence/data-dictionary.xml");
               if (persdd.exists()) {
                  oldAggregator.addFile(new URL(URLDecoder.decode(persdd.toURI().toURL().toExternalForm(), "UTF-8")));
                  String path = "jar:file:" + existingConfDir + "/../lib/AdvPersistence.jar!/com/adventnet/db/persistence/metadata/conf/data-dictionary.xml";
                  URL existingPersDDurl = new URL(path);
                  newAggregator.addFile(existingPersDDurl);
               }

               DataDictionaryDiff diff = oldAggregator.diff(newAggregator);
               List<?> changes = diff.getAllChanges();
               LOGGER.log(Level.INFO, "Changed files :: {0}", changes);
               List<URL> backUpCustomAttrFiles = this.getCustomAttributeFiles(backUpConfDir);
               List<URL> existingCustomAttrFiles = this.getCustomAttributeFiles(existingConfDir);
               new HashMap();
               new HashMap();
               HashMap<String, String> backUpCustomAttributes = MetaDataUtil.getCustomAttributes(backUpCustomAttrFiles, true);
               HashMap<String, String> existingCustomAttributes = MetaDataUtil.getCustomAttributes(existingCustomAttrFiles, true);
               this.loadDynamicProperties(backUpConfDir, backUpCustomAttributes);
               this.loadDynamicProperties(existingConfDir, existingCustomAttributes);
               ddCompatibility = this.areBackUpDDsCompatible(diff);
               if (ddCompatibility) {
                  for (ModifiedElement modify : diff.getModifiedColumns()) {
                     ColumnDefinition oldCD = ElementTransformer.getColumnDefinition(modify.getOldElement());
                     ColumnDefinition newCD = ElementTransformer.getColumnDefinition(modify.getNewElement());
                     String tableName = modify.getTableName();
                     String key = tableName + "." + newCD.getColumnName() + ".maxsize";
                     String oldExtendedMaxValue = (String)backUpCustomAttributes.get(key);
                     String newExtendedMaxValue = (String)existingCustomAttributes.get(key);
                     if (oldExtendedMaxValue != null) {
                        oldCD.setMaxLength(Integer.parseInt(oldExtendedMaxValue));
                     }

                     if (newExtendedMaxValue != null) {
                        newCD.setMaxLength(Integer.parseInt(newExtendedMaxValue));
                     }

                     key = tableName + "." + newCD.getColumnName() + ".defaultvalue";
                     String newExtendedDefValue = (String)existingCustomAttributes.get(key);
                     String oldExtendedDefValue = (String)backUpCustomAttributes.get(key);
                     if (newExtendedDefValue != null) {
                        newCD.setDefaultValue(newExtendedDefValue);
                     }

                     if (oldExtendedDefValue != null) {
                        oldCD.setDefaultValue(oldExtendedDefValue);
                     }

                     if (!oldCD.equals(newCD)) {
                        ddCompatibility = false;
                        break;
                     }
                  }
               }

               if (!this.fileHandler.delete(new File[]{new File(backUpConfDir)})) {
                  LOGGER.log(Level.INFO, "tmp files not cleared properly !!!");
               } else {
                  LOGGER.log(Level.INFO, "tmp conf files cleared");
               }

               LOGGER.log(Level.INFO, "isBackupCompatible :: data-dictionary :: " + ddCompatibility);
               List<String> ignorableCustomAttributes = PersistenceInitializer.getConfigurationList("BackupRestore");
               this.refineCustomAttributes(backUpCustomAttributes, ignorableCustomAttributes);
               this.refineCustomAttributes(existingCustomAttributes, ignorableCustomAttributes);
               if (backUpCustomAttributes.equals(existingCustomAttributes)) {
                  customAttributeCompatibility = true;
               }

               LOGGER.log(Level.INFO, "isBackupCompatible :: customAttributes  :: " + customAttributeCompatibility);
            } catch (Exception var46) {
               throw new BackupRestoreException(RestoreErrors.PROBLEM_GENERATING_DD_DIFF, var46);
            }

            boolean dcCompatibility = false;

            try {
               if (!Configuration.getBoolean("ignore.dynamic.columns", "false")) {
                  File oldDCInfo = new File(tmpDir, "dcinfo.json");
                  DataObject oldDCInfoDO = Json2DoConverter.transform(oldDCInfo.getCanonicalPath(), false);
                  ((WritableDataObject)oldDCInfoDO).clearOperations();
                  File newDCInfo = new File(SERVER_HOME + File.separator + "bin" + File.separator + "dcinfo.json");
                  DataObject newDCInfoDO = Json2DoConverter.transform(newDCInfo.getCanonicalPath(), false);
                  ((WritableDataObject)newDCInfoDO).clearOperations();
                  dcCompatibility = oldDCInfoDO.equals(newDCInfoDO);
                  LOGGER.log(Level.INFO, "isBackupCompatible :: DC :: " + dcCompatibility);
               } else {
                  dcCompatibility = true;
               }
            } catch (Exception var43) {
               throw new BackupRestoreException(RestoreErrors.PROBLEM_TRANSFORMING_DYNAMIC_COLUMN_INFO, var43);
            }

            try {
               MetaDataUtil.removeDataDictionaryConfiguration(metaDD.getName());
               MetaDataUtil.removeDataDictionaryConfiguration(persDD.getName());
            } catch (MetaDataException var42) {
               throw new BackupRestoreException(RestoreErrors.PROBLEM_RESETTING_MICKEY, var42);
            }

            var56 = ddCompatibility && dcCompatibility && customAttributeCompatibility;
         } catch (BackupRestoreException var47) {
            throw new BackupRestoreException(RestoreErrors.PROBLEM_WHILE_CHECKING_COMPATIBILITY, var47);
         } finally {
            this.fileHandler.delete(new File[]{tmpDir});
            this.fileHandler.delete(new File[]{new File(AppResources.SERVER_HOME + File.separator + "bin", "edtinfo.json")});
            this.fileHandler.delete(new File[]{new File(AppResources.SERVER_HOME + File.separator + "bin", "dcinfo.json")});
         }

         return var56;
      } else {
         return true;
      }
   }

   private void refineCustomAttributes(HashMap<String, String> customAttributes, List<String> ignorableCustomAttributes) {
      Iterator<String> iter = customAttributes.keySet().iterator();
      String key = null;

      while (iter.hasNext()) {
         key = iter.next();
         if (ignorableCustomAttributes.contains(key.substring(key.lastIndexOf(".") + 1))) {
            iter.remove();
         }
      }
   }

   private boolean areBackUpDDsCompatible(DataDictionaryDiff diff) {
      return diff.getDroppedForeignKeys().isEmpty()
         && diff.getNewForeignKeys().isEmpty()
         && diff.getModifiedForeignKeys().isEmpty()
         && diff.getDroppedUniquesKeys().isEmpty()
         && diff.getNewUniqueKeys().isEmpty()
         && diff.getModifiedUniqueKeys().isEmpty()
         && diff.getDroppedIndexes().isEmpty()
         && diff.getNewIndexes().isEmpty()
         && diff.getModifiedIndexes().isEmpty()
         && diff.getModifiedPrimaryKeys().isEmpty()
         && diff.getNewColumns().isEmpty()
         && diff.getDroppedColumns().isEmpty()
         && diff.getNewTables().isEmpty()
         && diff.getDroppedTables().isEmpty()
         && diff.getModifiedDDs().isEmpty()
         && diff.getModifiedTables().isEmpty();
   }

   private List<URL> getCustomAttributeFiles(String confDir) throws SAXException, IOException, ParserConfigurationException {
      List<URL> listOfExtendedDDFiles = new ArrayList<>();

      for (String moduleName : PersistenceInitializer.getModuleNames()) {
         File confFilePath = new File(confDir + File.separator + moduleName + File.separator + "extended_dd.attr");
         if (confFilePath.exists() && confFilePath.isFile()) {
            listOfExtendedDDFiles.add(new URL(URLDecoder.decode(confFilePath.toURI().toURL().toExternalForm(), "UTF-8")));
         }
      }

      return listOfExtendedDDFiles;
   }

   private void loadDynamicProperties(String confDir, HashMap<String, String> attributes) throws IOException {
      File dynamicFile = new File(confDir + File.separator + "CustomAttr" + File.separator + "dynamic.atr");
      if (dynamicFile.exists()) {
         Properties properties = new Properties();

         try (FileInputStream fis = new FileInputStream(dynamicFile)) {
            properties.load(fis);
         }

         for (String key : properties.stringPropertyNames()) {
            attributes.put(key, properties.getProperty(key));
         }
      }
   }

   protected File touchFile(String fileName) throws BackupRestoreException {
      try {
         File file = new File(SERVER_HOME + File.separator + "bin" + File.separator + fileName);
         file.createNewFile();
         return file;
      } catch (IOException var3) {
         throw new BackupRestoreException(RestoreErrors.PROBLEM_CREATING_TOUCH_FILE, var3);
      }
   }

   @Override
   public RestoreResult restoreBackup(String backupZipFileName, String password) throws BackupRestoreException {
      RestoreResult e;
      try {
         RestoreResult restoreResult = null;
         RestoreDBParams rdbp = this.preRestoreDB(backupZipFileName, password);
         LOGGER.log(Level.INFO, "RestoreDBParams generated by preRestoreDB :: {0}", rdbp.toString());
         RestoreStatus restoreStatus = getRestoreStatus(rdbp);
         this.sendRestoreNotification(restoreStatus);
         File statusFile = this.touchFile("restore_params_generated");
         if (rdbp.isValid()) {
            try {
               if (this.dbInitializer.isServerStarted() && !this.hasPermissionForRestore()) {
                  String message = "Not enough permission for restore";
                  LOGGER.log(Level.SEVERE, message);
                  restoreStatus = getRestoreStatus(rdbp);
                  restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_PROCESS_FAILED);
                  this.sendRestoreNotification(restoreStatus);
                  throw new BackupRestoreException(RestoreErrors.NOT_ENOUGH_PERMISSION_FOR_RESTORE);
               }
            } catch (IOException var70) {
               throw new BackupRestoreException(RestoreErrors.PROBLEM_CHECKING_DB_SERVER_STATUS, var70);
            }

            statusFile.delete();
            statusFile = this.touchFile("restore_valid");

            try {
               if (rdbp.getInitializePersistenceType() == BackupRestoreConfigurations.INIT_PERSISTENCE.BEFORE_RESTORE) {
                  try {
                     PersistenceInitializer.checkAndPrepareDatabase(this.dbAdapter, this.dataSource);
                  } catch (Exception var69) {
                     throw new BackupRestoreException(RestoreErrors.PROBLEM_PREPARING_DB_SERVER, var69);
                  }
               }

               statusFile.delete();
               statusFile = this.touchFile("restore_started");
               if (rdbp.getRestoreBackupContentType() == BackupRestoreConfigurations.BACKUP_CONTENT_TYPE.BINARY) {
                  ProgressBar progressBar = new ProgressBar(0L, ProgressBar.PROGRESS_BAR_TYPE.LOADING_CIRCLE, "Restoring ...", false);
                  progressBar.startProgressBar();
                  restoreResult = this.restoreDBBackup(rdbp);

                  try {
                     progressBar.endProgressBar();
                  } catch (InterruptedException var68) {
                     throw new BackupRestoreException(RestoreErrors.PROGRESS_BAR_INTERRUPTED, var68);
                  }
               } else if (rdbp.getRestoreBackupContentType() == BackupRestoreConfigurations.BACKUP_CONTENT_TYPE.DUMP) {
                  restoreResult = this.restoreTableBackup(rdbp);
               } else {
                  if (rdbp.getRestoreBackupMode() != BackupRestoreConfigurations.BACKUP_MODE.FILE_BACKUP) {
                     throw new BackupRestoreException(RestoreErrors.UNSUPPORTED_RESTORE_TYPE);
                  }

                  restoreResult = this.restoreFileBackup(rdbp);
               }

               restoreResult.setOldCryptTag(rdbp.getOldCryptTag());
               statusFile.delete();
               statusFile = this.touchFile("restore_db_completed");
               this.postRestoreDB(rdbp);
               LOGGER.log(Level.INFO, "Resetting password");
               this.resetPassword();
               if (rdbp.getInitializePersistenceType() == BackupRestoreConfigurations.INIT_PERSISTENCE.AFTER_RESTORE) {
                  try {
                     PersistenceInitializer.checkAndPrepareDatabase(this.dbAdapter, this.dataSource);
                  } catch (Exception var67) {
                     throw new BackupRestoreException(RestoreErrors.PROBLEM_PREPARING_DB_SERVER, var67);
                  }
               }

               try {
                  if (rdbp.getRestoreBackupContentType() == BackupRestoreConfigurations.BACKUP_CONTENT_TYPE.BINARY
                     || rdbp.getRestoreBackupContentType() == BackupRestoreConfigurations.BACKUP_CONTENT_TYPE.DUMP) {
                     try {
                        DataTypeManager.initialize(null);
                        PersistenceInitializer.initializeMickey(true);
                     } catch (Exception var66) {
                        throw new BackupRestoreException(RestoreErrors.PROBLEM_INITIALIZING_METADATA, var66);
                     }

                     this.dbAdapter.logDatabaseDetails();
                     LOGGER.log(Level.INFO, "Trying to update restore status in database");
                     String zipFileName = backupZipFileName.substring(backupZipFileName.lastIndexOf(File.separator) + 1);
                     Criteria c = new Criteria(Column.getColumn("BackupDetails", "BACKUP_ZIPNAME"), zipFileName, 12);
                     SelectQuery sq = new SelectQueryImpl(Table.getTable("BackupDetails"));
                     sq.addSelectColumn(Column.getColumn(null, "*"));
                     sq.setCriteria(c);
                     DataObject backupDO = DataAccess.get(sq);
                     if (!backupDO.isEmpty()) {
                        LOGGER.log(Level.INFO, "Full BackupDetails table entries :: {0}", DataAccess.get("BackupDetails", (Criteria)null));
                        LOGGER.log(Level.INFO, "DO before updating :: {0}", backupDO);
                        Row row = backupDO.getRow("BackupDetails");
                        row.set("BACKUP_STATUS", BackupRestoreConfigurations.BACKUP_STATUS.RESTORED_BACKUP.getValue());
                        backupDO.updateRow(row);
                        DataAccess.update(backupDO);
                        LOGGER.log(Level.INFO, "DO after updating :: {0}", backupDO);
                        statusFile.delete();
                        statusFile = this.touchFile("restore_status_updated");
                     } else {
                        LOGGER.log(Level.WARNING, "Restoration status not updated in DB. backupDO :: {0}", backupDO);
                     }
                  }
               } catch (DataAccessException var73) {
                  throw new BackupRestoreException(RestoreErrors.PROBLEM_UPDATING_RESTORE_STATUS_IN_DB, var73);
               }

               statusFile.delete();
               boolean restoreTestResult = true;
               boolean var89 = doRestoreSanityTesting();
               if (!var89) {
                  restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_PROCESS_FAILED);
                  this.sendRestoreNotification(restoreStatus);
                  restoreResult.setRestoreStatus(restoreStatus.getStatus());
               }

               restoreResult.setArchivePassword(rdbp.getArchivePassword());
               if (this.restoreChecker != null) {
                  try {
                     boolean var90 = this.restoreChecker.checkRestore(restoreResult);
                     if (!var90) {
                        LOGGER.log(Level.SEVERE, "Sanity Checker returned Restore Failed");
                        restoreResult.setRestoreStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_PROCESS_FAILED);
                     }
                  } catch (Exception var65) {
                     throw new BackupRestoreException(RestoreErrors.SANITY_TEST_FAILED, var65);
                  }
               }

               if (restoreResult.getRestoreStatus() == BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_SUCCESSFULLY_COMPLETED
                  && PersistenceInitializer.getConfigurationValue("EnableMWSR") != null
                  && PersistenceInitializer.getConfigurationValue("EnableMWSR").equals("true")) {
                  try {
                     Connection conn = null;

                     try {
                        conn = this.dataSource.getConnection();
                        WrappedConnection wrappedConnection = (WrappedConnection)conn;

                        for (int i = 1; i < PersistenceInitializer.getDatabases().size(); i++) {
                           DBAdapter dbAdapter = this.wrappedDbAdapter.getDBAdapter(i);
                           dbAdapter.dropAllTables(wrappedConnection.getConnection(i), false);
                        }
                     } finally {
                        if (conn != null) {
                           conn.close();
                        }
                     }

                     DBMigrationUtil.dbMigrationForMWSR();
                  } catch (Exception var72) {
                     throw new BackupRestoreException(RestoreErrors.PROBLEM_MIGRATING_DB_MWSR, var72);
                  }
               }
            } catch (BackupRestoreException var74) {
               throw var74;
            } finally {
               try {
                  if (rdbp.isDBStopRequired()) {
                     PersistenceInitializer.stopDB();
                     rdbp.requiresDBStop(false);
                  }
               } catch (Exception var64) {
                  LOGGER.log(Level.INFO, "Problem while Stopping DB.", (Throwable)var64);
               }
            }

            LOGGER.log(Level.INFO, "restoreResult :: {0}", restoreResult.toString());
            return restoreResult;
         }

         restoreResult = new RestoreResult(backupZipFileName);
         restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_PROCESS_FAILED);
         restoreResult.setRestoreStatus(restoreStatus.getStatus());
         this.sendRestoreNotification(restoreStatus);
         e = restoreResult;
      } catch (BackupRestoreException var76) {
         RestoreStatus restoreStatus = new RestoreStatus();
         restoreStatus.setZipFileName(backupZipFileName);
         restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_PROCESS_FAILED);
         restoreStatus.setExceptionContext(var76);
         this.sendRestoreNotification(restoreStatus);
         throw var76;
      } catch (Throwable var77) {
         var77.printStackTrace();
         throw var77;
      } finally {
         if (this.tempBackupDir != null) {
            boolean folderDeleted = this.fileHandler.delete(new File[]{this.tempBackupDir});
            LOGGER.log(Level.INFO, "Delete [{0}] :: [{1}]", new Object[]{this.tempBackupDir, folderDeleted});
            if (!this.tempBackupDir.exists()) {
               this.fileCleanUpTracker.removeFromCleanupOnStartup(this.tempBackupDir.toPath());
            }

            this.tempBackupDir = null;
         }
      }

      return e;
   }

   protected boolean isBackupEncrypted(RestoreDBParams rdbp, String password) throws BackupRestoreException {
      try {
         return this.archiverSevenZip.isPasswordCorrect(Paths.get(rdbp.getSourceFile()).toAbsolutePath(), password.toCharArray());
      } catch (Exception var4) {
         throw new BackupRestoreException(RestoreErrors.INCORRECT_CONTENTS_OR_PASSWORD_IN_ZIP);
      }
   }

   protected abstract RestoreResult restoreDBBackup(RestoreDBParams var1) throws BackupRestoreException;

   @Deprecated
   protected abstract RestoreResult restoreTableBackup(RestoreDBParams var1) throws BackupRestoreException;

   protected RestoreDBParams preRestoreDB(String backupZipName, String password) throws BackupRestoreException {
      RestoreDBParams rdbp = new RestoreDBParams(backupZipName);
      rdbp.setArchivePassword(password);
      if (this.passwordProvider != null) {
         try {
            password = this.passwordProvider.getPassword(rdbp);
            rdbp.setArchivePassword(password);
         } catch (PasswordException var5) {
            var5.printStackTrace();
            throw new BackupRestoreException(RestoreErrors.PASSWORD_REQUIRED_FOR_ENCRYPTED_ZIP);
         }
      }

      if (this.isBackupEncrypted(rdbp, password) && password == null) {
         throw new BackupRestoreException(RestoreErrors.PASSWORD_REQUIRED_FOR_ENCRYPTED_ZIP);
      } else {
         this.extractNecessaryFiles(backupZipName, rdbp.getArchivePassword());
         if (!RestoreDB.RESTORING_DB_USING_SCRIPTS) {
            LOGGER.log(Level.WARNING, "Restore db can be called via RestoreDB.restoreDB only.");
            rdbp.setValid(false);
         }

         if (!new File(this.getTempBackupDirectory(), "backuprestore.conf").exists()) {
            rdbp.setRestoreBackupMode(BackupRestoreConfigurations.BACKUP_MODE.FILE_BACKUP);
         }

         return rdbp;
      }
   }

   protected File getTempBackupDirectory() {
      return this.tempBackupDir;
   }

   protected void extractNecessaryFiles(String backupZipName, String archivePassword) throws BackupRestoreException {
      this.tempBackupDir = new File(backupZipName.substring(0, backupZipName.lastIndexOf(46)));
      this.fileCleanUpTracker.addToCleanupOnStartup(this.tempBackupDir.toPath());
      LOGGER.log(Level.INFO, "Deleted directory [{0}] :: {1}", new Object[]{this.tempBackupDir, this.fileHandler.delete(new File[]{this.tempBackupDir})});
      LOGGER.log(Level.INFO, "Created temp directory [{0}] :: {1}", new Object[]{this.tempBackupDir, this.tempBackupDir.mkdirs()});
      this.unZip(new File(backupZipName), this.tempBackupDir, this.getNecessaryFiles(), null, archivePassword);
   }

   protected List<String> getNecessaryFiles() {
      return Arrays.asList("backuprestore.conf", "version.conf", "full_index.props", "incremental_index.props", "index.props", "postgresql.conf");
   }

   protected void postRestoreDB(RestoreDBParams rdbp) {
   }

   protected void setOldCryptTag(File file, RestoreDBParams dbParams) throws IOException {
      Properties props = FileUtils.readPropertyFile(file);
      String oldCryptTag = props.getProperty("oldCryptTag", "MLITE_ENCRYPT_DECRYPT");
      dbParams.setOldCryptTag(oldCryptTag);
   }

   protected RestoreResult restoreFileBackup(RestoreDBParams rdbp) throws BackupRestoreException {
      RestoreResult restoreResult = new RestoreResult(rdbp.getSourceFile());
      RestoreStatus restoreStatus = getRestoreStatus(rdbp);
      restoreResult.setBackupMode(BackupRestoreConfigurations.BACKUP_MODE.FILE_BACKUP);

      try {
         try {
            if (this.dbInitializer.isServerStarted()) {
               LOGGER.log(Level.SEVERE, "DB Server is already running, hence please stop the Database and then try restoring ...");
               throw new BackupRestoreException(RestoreErrors.DATABASE_ALREADY_RUNNING);
            }
         } catch (IOException var5) {
            throw new BackupRestoreException(RestoreErrors.PROBLEM_CHECKING_DB_SERVER_STATUS, var5);
         }

         restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.GOING_TO_UNZIP_BACKUPZIP);
         this.sendRestoreNotification(restoreStatus);
         restoreResult.setRestoreStatus(restoreStatus.getStatus());
         restoreStatus.setRestoreStartTime(System.currentTimeMillis());
         this.unZip(new File(rdbp.getSourceFile()), new File(SERVER_HOME), null, null, rdbp.getArchivePassword());
         restoreStatus.setRestoreEndTime(System.currentTimeMillis());
         restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.UNZIP_BACKUPZIP_COMPLETED);
         this.sendRestoreNotification(restoreStatus);
         restoreResult.setRestoreStatus(restoreStatus.getStatus());
         restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_SUCCESSFULLY_COMPLETED);
         this.sendRestoreNotification(restoreStatus);
         restoreResult.setStartTime(restoreStatus.getRestoreStartTime());
         restoreResult.setEndTime(restoreStatus.getRestoreEndTime());
         restoreResult.calculateDuration();
         restoreResult.setRestoreStatus(restoreStatus.getStatus());
         return restoreResult;
      } catch (BackupRestoreException var6) {
         restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_PROCESS_FAILED);
         this.sendRestoreNotification(restoreStatus);
         restoreResult.setRestoreStatus(restoreStatus.getStatus());
         throw var6;
      }
   }

   protected boolean isCompatibleVersion(String zipFilePath, Properties backupRestoreProps, String archivePassword) {
      if (System.getProperty("force.restore") == null
         ? !Configuration.getBoolean("force.restore", "false")
         : !System.getProperty("force.restore").equalsIgnoreCase("true")) {
         boolean isCompatible = true;

         try {
            File backupRestoreConfFile = new File(this.tempBackupDir, "backuprestore.conf");
            if (backupRestoreConfFile.exists()) {
               backupRestoreProps.putAll(FileUtils.readPropertyFile(backupRestoreConfFile));
            }

            File versionConfFile = new File(this.tempBackupDir, "version.conf");
            if (versionConfFile.exists()) {
               Properties props = FileUtils.readPropertyFile(versionConfFile);
               String handlerClass = props.getProperty("handler");
               LOGGER.log(Level.INFO, "RestoreDB handler class ::: {0}", handlerClass);
               VersionHandler handler = (VersionHandler)Thread.currentThread().getContextClassLoader().loadClass(handlerClass).newInstance();
               String version = props.getProperty("version");
               LOGGER.log(Level.INFO, "RestoreDB zip version ::: {0}", version);
               isCompatible = handler.isCompatible(version);
            } else {
               LOGGER.info("version.conf file does not exist. Hence compatible check done using spec.xml property.");
               File specsFile = new File(SERVER_HOME + "/Patch/specs.xml");
               String allVersionsFromPatchDir = null;
               if (specsFile.exists()) {
                  allVersionsFromPatchDir = this.getAllVersions(specsFile);
               }

               LOGGER.info("Checking compatibility with spec.xml");
               String allVersionsFromZip = backupRestoreProps.getProperty("AllVersions");
               if ((allVersionsFromZip != null || allVersionsFromPatchDir != null)
                  && (!"".equals(allVersionsFromZip) || allVersionsFromPatchDir != null)
                  && (allVersionsFromZip != null || !"".equals(allVersionsFromPatchDir))
                  && (allVersionsFromZip == null || allVersionsFromPatchDir == null || !allVersionsFromZip.equals(allVersionsFromPatchDir))) {
                  ConsoleOut.println("This backup file [" + zipFilePath + "] and the current version of the product are not compatible.");
                  ConsoleOut.println("Versions from zip file  ::: " + allVersionsFromZip);
                  ConsoleOut.println("Versions from patch dir ::: " + allVersionsFromPatchDir);
                  isCompatible = false;
               } else {
                  isCompatible = true;
               }
            }
         } catch (Exception var11) {
            var11.printStackTrace();
         }

         LOGGER.log(Level.INFO, "isCompatible returns :::: {0}", isCompatible);
         return isCompatible;
      } else {
         return true;
      }
   }

   protected String getAllVersions(File specsFile) throws Exception {
      FileInputStream fis = null;

      String var6;
      try {
         fis = new FileInputStream(specsFile);
         byte[] b = new byte[4096];
         fis.read(b);
         String strFromSpecsFile = new String(b);
         String versionString = strFromSpecsFile.substring(strFromSpecsFile.indexOf(" AllVersions=") + 14, strFromSpecsFile.indexOf(" Versions=") - 1);
         var6 = versionString;
      } finally {
         if (fis != null) {
            fis.close();
         }
      }

      return var6;
   }

   public static boolean doRestoreSanityTesting() {
      Map<Integer, String> restoreStatus = new HashMap<>();
      restoreStatus.put(1, "restore_params_generated");
      restoreStatus.put(2, "restore_valid");
      restoreStatus.put(3, "restore_started");
      restoreStatus.put(4, "restore_db_completed");
      restoreStatus.put(5, "restore_status_updated");
      File checkStatusFile = null;

      int restoreLevel;
      for (restoreLevel = 1; restoreLevel <= 5; restoreLevel++) {
         checkStatusFile = new File(SERVER_HOME + File.separator + "bin" + File.separator + restoreStatus.get(restoreLevel));
         if (checkStatusFile != null & checkStatusFile.exists()) {
            break;
         }
      }

      if (restoreLevel == 6) {
         LOGGER.log(Level.INFO, "Restore process fully completed.");
         return true;
      } else if (restoreLevel >= 4) {
         LOGGER.log(Level.WARNING, "DB Restored Successfully. Restore process not fully completed.");
         return true;
      } else if (restoreLevel <= 2) {
         LOGGER.log(Level.WARNING, "DB not restored. Old DB is consistent.");
         return false;
      } else {
         LOGGER.log(Level.SEVERE, "DB corrupted.");
         return false;
      }
   }

   protected void sendRestoreNotification(RestoreStatus restoreStatus) {
      LOGGER.log(Level.INFO, "restoreStatus :: {0}", restoreStatus.toString());

      try {
         Messenger.publish("RestoreStatusTopic", restoreStatus);
      } catch (Exception var3) {
         throw new RuntimeException(var3);
      }
   }

   protected static RestoreStatus getRestoreStatus(RestoreDBParams params) {
      RestoreStatus status = new RestoreStatus();
      status.setBackupMode(params.getRestoreBackupMode());
      status.setZipFileName(params.getSourceFile());
      return status;
   }

   protected boolean hasPermissionForRestore() {
      boolean restorePermission = true;

      try {
         if (!this.dbAdapter.isBundledDB()) {
            try (Connection conn = this.dataSource.getConnection()) {
               restorePermission = this.dbAdapter.hasPermissionForRestore(conn);
            }
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Could not check for the restore permission. Assuming there is permission for restore.");
         var15.printStackTrace();
      }

      LOGGER.log(Level.INFO, "Has permission for restoration : " + restorePermission);
      return restorePermission;
   }

   protected void resetPassword() throws BackupRestoreException {
   }

   protected void resetDataSource() throws BackupRestoreException {
      try {
         DataSourcePlugIn dsp = PersistenceInitializer.createDataSourcePlugIn(this.dbAdapter.getDBProps());
         Properties confProps = new Properties();
         confProps.setProperty("StreamingResultSet", "false");
         RelationalAPI relApi = new RelationalAPI(this.dbAdapter, dsp.getDataSource(), RelationalAPI.getInstance().getArchiveAdapter(), confProps);
         this.dataSource = relApi.getDataSource();
      } catch (Exception var4) {
         throw new BackupRestoreException(RestoreErrors.PROBLEM_RESETTING_DATA_SOURCE, var4);
      }
   }

   protected void replaceUDTFiles(String fullBackupZipFileName, String password) throws BackupRestoreException {
      File tmpDir = new File("tmp");

      try {
         List<String> includeFileList = new ArrayList<>();
         includeFileList.add("conf/udt");
         this.unZip(new File(fullBackupZipFileName), tmpDir, includeFileList, null, password);
         File udtDir = new File(SERVER_HOME + File.separator + "conf" + File.separator + "udt");
         if (udtDir.exists()) {
            File oldUdtDir = new File(SERVER_HOME + File.separator + "conf" + File.separator + "udt_old");
            if (oldUdtDir.exists()) {
               LOGGER.log(Level.WARNING, "Deleting old UDT directory :: {0}");
               this.fileHandler.delete(new File[]{oldUdtDir});
            }

            udtDir.renameTo(oldUdtDir);
         } else {
            udtDir.mkdirs();
         }

         File tmpUDTConf = new File(tmpDir + File.separator + "conf" + File.separator + "udt");
         File[] listOfFiles = tmpUDTConf.listFiles();
         if (listOfFiles != null && listOfFiles.length != 0) {
            for (File udtFile : listOfFiles) {
               try {
                  FileUtils.copyFile(udtFile, new File(udtDir, udtFile.getName()));
               } catch (IOException var16) {
                  throw new BackupRestoreException(RestoreErrors.PROBLEM_WHILE_COPYING_CONF, var16);
               }
            }
         }
      } finally {
         this.fileHandler.delete(new File[]{tmpDir});
      }
   }

   protected void executeCommand(List<String> cmds, Properties envProps, String errorMsgToIgnore) throws BackupRestoreException {
      BackupRestoreUtil.executeCommand(cmds, envProps, errorMsgToIgnore);
   }

   protected void unZip(File zipFile, File destinationFolder, List<String> includeFileList, List<String> excludeFileList, String archivePassword) throws BackupRestoreException {
      try {
         Builder extract = SevenZip.extractBuilder()
            .archiveFile(zipFile.toPath())
            .destination(destinationFolder.toPath())
            .password(archivePassword.toCharArray());
         extract.entriesToInclude((List)(includeFileList != null ? includeFileList : new ArrayList()));
         extract.entriesToExclude((List)(excludeFileList != null ? excludeFileList : new ArrayList()));
         this.archiverSevenZip.extract(extract.build());
      } catch (Exception var7) {
         throw new BackupRestoreException(BackupErrors.PROBLEM_WHILE_ZIPPING, var7);
      }
   }

   protected Properties readProperty(String zipNameWithFullPath, String entryNameWithPackage, String archivePassword) throws BackupRestoreException, IOException {
      Properties readEntry = null;

      try {
         Function<Path, Properties> function = path -> {
            try {
               return FileUtils.readPropertyFile(path.toFile());
            } catch (IOException var2x) {
               throw new RuntimeException("Problem while reading file", var2x);
            }
         };
         return (Properties)this.archiverSevenZip
            .readEntry(Paths.get(zipNameWithFullPath).toAbsolutePath(), entryNameWithPackage, archivePassword.toCharArray(), function);
      } catch (Exception var6) {
         throw new BackupRestoreException(RestoreErrors.PROBLEM_WHILE_CHECKING_FILE_IN_ZIP, var6);
      }
   }
}
