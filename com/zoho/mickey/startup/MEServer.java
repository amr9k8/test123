package com.zoho.mickey.startup;

import com.adventnet.db.adapter.BackupDBParams;
import com.adventnet.db.adapter.BackupHandler;
import com.adventnet.db.adapter.BackupResult;
import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.adapter.RestoreResult;
import com.adventnet.db.adapter.BackupRestoreConfigurations.BACKUP_CONTENT_TYPE;
import com.adventnet.db.adapter.BackupRestoreConfigurations.BACKUP_MODE;
import com.adventnet.db.adapter.BackupRestoreConfigurations.BACKUP_STATUS;
import com.adventnet.db.adapter.BackupRestoreConfigurations.BACKUP_TYPE;
import com.adventnet.db.adapter.BackupRestoreConfigurations.RESTORE_STATUS;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.DSUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.mfw.BackupDB;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.mfw.RestoreDB;
import com.adventnet.mfw.ServerFailureException;
import com.adventnet.mfw.ServerFailureHandler;
import com.adventnet.mfw.ServerInterface;
import com.adventnet.mfw.SplashScreen;
import com.adventnet.mfw.Starter;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.mfw.message.MessageListener;
import com.adventnet.mfw.message.Messenger;
import com.adventnet.mfw.modulestartup.ModuleStartStopProcessorUtil;
import com.adventnet.mfw.service.ServiceStarter;
import com.adventnet.mfw.service.ServiceUtil;
import com.adventnet.persistence.ConcurrentStartupUtil;
import com.adventnet.persistence.ConfigurationParser;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.SchemaBrowserUtil;
import com.adventnet.persistence.StandAlone;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.persistence.cache.CacheService;
import com.adventnet.persistence.fos.FOS;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.personality.PersonalityConfigurationUtil;
import com.adventnet.persistence.xml.Xml2DoConverter;
import com.zoho.conf.Configuration;
import com.zoho.framework.utils.FileCleanUpTracker;
import com.zoho.framework.utils.FileUtils;
import com.zoho.framework.utils.OSCheckUtil;
import com.zoho.framework.utils.archive.ZipUtils;
import com.zoho.framework.utils.crypto.CryptoUtil;
import com.zoho.framework.utils.crypto.EnDecryptUtil;
import com.zoho.framework.utils.crypto.EncryptionHandler;
import com.zoho.mickey.MEHelper;
import com.zoho.mickey.crypto.DBPasswordProvider;
import com.zoho.mickey.ha.HAHelper;
import com.zoho.net.handshake.HandShakeClient;
import com.zoho.net.handshake.HandShakePacket;
import com.zoho.net.handshake.HandShakeUtil;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.net.URL;
import java.net.URLClassLoader;
import java.net.URLDecoder;
import java.net.UnknownHostException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.Statement;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.swing.JFrame;

public class MEServer implements ServerInterface {
   private static final Logger OUT = Logger.getLogger(MEServer.class.getName());
   private boolean cold = false;
   private static boolean shutDownCompleted = false;
   private static boolean isSensitiveDataReEncryptionNeeded = false;
   private static String serverPath = AppResources.SERVER_HOME;
   private String confPath = serverPath + File.separator + "conf" + File.separator;
   int port = 33306;
   String mysqlstr = "NA";
   private DataObject serverStatusDO = null;
   private Row serverStatusRow = null;
   private static ServerFailureHandler serverFailure = null;
   private DataObject module = null;
   private boolean isAllModulesPopulated = true;
   private static String cur_module = null;

   public MEServer() {
      OUT.log(Level.INFO, "Creating new Server instance");

      try {
         String startUpListener = System.getProperty("startup.listener");
         Set<String> startUpListenerList = new HashSet<>(1);
         String auListener = "com.zoho.autoupgrade.AutoUpgrade";
         if (startUpListener != null) {
            startUpListenerList = Arrays.asList(startUpListener.split(",")).stream().map(String::trim).filter(str -> {
               return !str.isEmpty();
            }).collect(Collectors.toSet());
            startUpListenerList.removeIf(str -> {
               return str.contains(auListener);
            });
         }

         for (String listenerInstance : startUpListenerList) {
            MessageListener startupListenerInstance = (MessageListener)Thread.currentThread().getContextClassLoader().loadClass(listenerInstance).newInstance();
            Messenger.subscribe("startupNotification", startupListenerInstance, true, null);
         }

         try {
            MessageListener startupListenerInstance = (MessageListener)Thread.currentThread().getContextClassLoader().loadClass(auListener).newInstance();
            Messenger.subscribe("startupNotification", startupListenerInstance, true, null);
         } catch (Throwable var7) {
            OUT.log(Level.INFO, "Unable to find class {0} in JVM, disabling AutoUpgrade", auListener);
         }
      } catch (Exception var8) {
         throw new RuntimeException(var8.getMessage(), var8);
      }
   }

   public void setSplashMessage(String message, int progress) {
      if (this.checkForSplashScreen()) {
         try {
            Properties props = new Properties();
            props.setProperty("TopicName", "splashNotification");
            props.setProperty("message", message);
            props.setProperty("progress", Integer.toString(progress));
            Messenger.publish("splashNotification", props);
         } catch (Exception var4) {
            var4.printStackTrace();
         }
      }
   }

   public void startServer(Properties startupNotifyProps) throws Throwable {
      this.validateStartup();
      startupNotifyProps.setProperty("message", "Going to start Server");
      this.sendStartUpNotification(startupNotifyProps);
      long startTime = System.currentTimeMillis();
      serverFailure = Starter.getServerFailureHandler();

      try {
         if (this.checkForSplashScreen()) {
            (new Thread() {
               @Override
               public void run() {
                  MEServer.SplashScreenThread ss = MEServer.this.new SplashScreenThread();
                  ss.run();
               }
            }).start();
         }

         if (Configuration.getBoolean("development.mode")) {
            ConsoleOut.println("\n\t\t\t\t\t\t**********************\n\t\t\t\t\t\t   DEVELOPMENT MODE\n\t\t\t\t\t\t**********************\n\n");
            ConsoleOut.println("Loading Build : " + this.getVersion() + "\n");
         }

         this.setSplashMessage("Initializing the Database ...", 0);
         int serverStatus = -1;
         Properties properties = new Properties();

         try {
            this.handleEncryptionOfConfValues();
            ServerFailureException sfe = null;
            properties.setProperty("IsDBInitialized", "true");
            properties.setProperty("IsPersistenceModuleLoaded", "true");

            try {
               if (ConcurrentStartupUtil.isConcurrentTableCreationEnabled()) {
                  ConcurrentStartupUtil.initializeConcurrentStartupUtil();
               }

               PersistenceInitializer.initialize(this.confPath);
            } catch (Exception var23) {
               if (var23.getMessage().equals("Exception while initializing DB.")) {
                  properties.setProperty("IsDBInitialized", "false");
                  properties.setProperty("IsPersistenceModuleLoaded", "false");
                  sfe = new ServerFailureException(10001, var23);
               } else if (var23.getMessage().equals("Exception while initializing Persistence Module.")) {
                  properties.setProperty("IsPersistenceModuleLoaded", "false");
                  sfe = new ServerFailureException(10008, var23);
               }

               if (!Starter.isSafeStart()) {
                  throw sfe;
               }

               var23.printStackTrace();
            }

            this.checkForDBMStatus();
            DataObject module_DO = null;

            try {
               this.serverStatusDO = this.getServerStatusDO();
               module_DO = this.getDO("Module", null);
            } catch (Exception var22) {
               if (!Starter.isSafeStart()) {
                  throw var22;
               }

               var22.printStackTrace();
            }

            if (this.serverStatusDO != null && this.serverStatusDO.isEmpty() && module_DO != null && module_DO.isEmpty()) {
               if (Starter.isSafeStart()) {
                  ConsoleOut.println("Safe mode is not possible during cold start...");
                  throw new ServerFailureException(10003, "Safe mode is not possible during cold start...");
               }

               this.cold = true;
               this.isAllModulesPopulated = false;
               OUT.log(Level.INFO, "Server startup mode is COLD");
               this.updateStatus(1, true);
               this.module = Xml2DoConverter.transform(
                  new URL(URLDecoder.decode(new File(this.confPath + "module.xml").toURI().toURL().toExternalForm(), "UTF-8"))
               );

               try {
                  DataAccess.getTransactionManager().begin();
                  DataAccess.add(this.module);
                  DataAccess.getTransactionManager().commit();
               } catch (Exception var20) {
                  DataAccess.getTransactionManager().rollback();
                  throw new ServerFailureException(10007, var20);
               }

               ConsoleOut.println("Loading Modules\n");
            } else {
               boolean addNode = false;
               if (this.serverStatusDO != null && this.serverStatusDO.isEmpty()) {
                  this.serverStatusDO = this.getDO("ServerStatus", null);
                  if (!FOS.isEnabled() && !HAHelper.isHAEnabled() && !HAHelper.isDataBaseHAEnabled()) {
                     OUT.log(Level.INFO, "Updating the server name in serverstatus table with current machine name");
                     this.updateServerName();
                  } else {
                     OUT.log(Level.INFO, "DO taken for processing current node {0}", new Object[]{this.serverStatusDO});
                     addNode = true;
                  }
               }

               if (!Starter.isSafeStart() || Starter.isSafeStart() && this.serverStatusDO != null && !this.serverStatusDO.isEmpty()) {
                  int starting = (Integer)this.serverStatusDO.getFirstValue("ServerStatus", "STATUS");
                  serverStatus = starting;
                  if (starting == 5) {
                     ConsoleOut.println("Previous start failed. Please, Reinitialize DB and restart server");
                     throw new ServerFailureException(10004, "Previous start failed. Please, Reinitialize DB and restart server");
                  }

                  if (starting == 6) {
                     ConsoleOut.println("Previous Patch not applied properly, hence contact support team");
                     throw new ServerFailureException(10005, "Previous Patch not applied properly, hence contact support team");
                  }

                  if (starting == 4) {
                     this.isAllModulesPopulated = false;
                     OUT.log(Level.INFO, "Server startup mode is COLD");
                  } else {
                     OUT.log(Level.INFO, "Server startup mode is WARM");
                     if (addNode) {
                        OUT.log(Level.INFO, "new node is adding in FOS system. Previous node's serverstatus DO {0}", new Object[]{this.serverStatusDO});
                        this.updateStatus(1, true);
                     }
                  }

                  OUT.log(Level.INFO, "status :: " + starting);
                  this.updateStatus(1, false);
               }

               try {
                  this.module = this.getDO("Module", "MODULEORDER");
               } catch (Exception var21) {
                  if (!Starter.isSafeStart()) {
                     throw var21;
                  }

                  var21.printStackTrace();
               }

               ConsoleOut.println("Modules already Populated\n");
            }

            this.checkForPPMErrors(this.serverStatusDO.getRow("ServerStatus"));
            if (this.module != null) {
               this.populateModules(this.module, serverStatus, properties);
            } else {
               ConsoleOut.println("UNABLE TO LOAD MODULES..");
            }

            this.isAllModulesPopulated = true;
            if (isSensitiveDataReEncryptionNeeded) {
               reEncryptSensitiveData();
            }
         } catch (Throwable var24) {
            var24.printStackTrace();
            if (this.cold || serverStatus == 4) {
               this.updateStatus(4, false);
            }

            throw var24;
         }

         try {
            ServiceStarter.initServices();
         } catch (Throwable var19) {
            throw new ServerFailureException(10006, var19);
         }

         if (!Starter.isSafeStart()) {
            this.enableCacheing();
         }

         startupNotifyProps.setProperty("TopicName", "startupNotification");
         long currentTime = System.currentTimeMillis();
         long startupTime = currentTime - startTime;
         System.setProperty("serverstarttime", String.valueOf(startupTime));
         startupNotifyProps.setProperty("start.type", this.cold ? "cold" : "warm");
         startupNotifyProps.setProperty("message", "Server Started");
         OUT.log(Level.INFO, "Startup Notification Props :: " + startupNotifyProps);
         this.sendStartUpNotification(startupNotifyProps);
         if (!Starter.isSafeStart() || Starter.isSafeStart() && this.serverStatusDO != null && !this.serverStatusDO.isEmpty()) {
            this.updateStatus(2, false);
         }

         this.setSplashMessage("Server Started.", 100);
         if (Starter.isSafeStart()) {
            OUT.log(Level.INFO, "Safe Start Properties :: {0}", properties);
            Messenger.publish("SafeStartTopic", properties);
         }
      } catch (Throwable var25) {
         ConsoleOut.println("");
         OUT.log(Level.SEVERE, "STACK TRACE", var25);
         if (var25 instanceof ServerFailureException) {
            serverFailure.handle((ServerFailureException)var25);
         }

         this.shutDown(false);
         throw var25;
      } finally {
         if (ConcurrentStartupUtil.isConcurrentTableCreationEnabled()) {
            ConcurrentStartupUtil.cleanup();
         }
      }
   }

   protected void validateStartup() throws Exception {
      Path ppmErrorFilePath = Paths.get(serverPath, "Patch", "ppm.err");
      File ppmErrorFile = ppmErrorFilePath.toFile();
      if (!ppmErrorFile.exists()) {
         ppmErrorFilePath = Paths.get(serverPath, "Patch", "pp.err");
         ppmErrorFile = ppmErrorFilePath.toFile();
      }

      if (ppmErrorFile.exists()) {
         String errMsg = "Problem occurred during previous patch installation / uninstallation and has not been reverted to actual state.\nHence, the setup becomes inconsistent. Please contact support to resolve the problem.";
         ConsoleOut.println(errMsg);
         throw new ServerFailureException(10005, errMsg);
      } else if ((HAHelper.isHAEnabled() || FOS.isEnabled()) && HAHelper.isDataBaseHAEnabled()) {
         throw new ServerFailureException(
            new Exception("Both HA and DataBase HA are enabled at the same time. Either of them should be enabled at a given times")
         );
      }
   }

   private void checkForPPMErrors(Row serverStatusRow) throws Exception {
      int ppmStatus = (Integer)serverStatusRow.get(3);
      if (ppmStatus == 6) {
         throw new ServerFailureException(
            10005, "PPM was not installed/reverted improperly, hence server cannot be started unless error rectified. Please contact support team."
         );
      }
   }

   public int backupDB(String backupDir, String backupFile, int backupContentType, String archivePassword) throws Exception {
      return this.backupDatabase(backupDir, backupFile, backupContentType, archivePassword).getBackupStatus().getValue();
   }

   protected BackupResult backupDatabase(String backupDir, String backupFile, int backupContentType, String archivePassword) throws Exception {
      BackupResult var10;
      try {
         BackupResult backupResult = null;
         BackupDB.BACKUP_DB_USING_SCRIPTS = true;
         BackupDB.SHOW_STATUS = true;
         backupFile = this.getBackUpFileName("OfflineBackup_", backupFile);
         if (new File(backupDir + File.separator + backupFile).exists()) {
            throw new IllegalArgumentException("Backup File [" + backupFile + "] already exists at [" + backupDir + "]");
         }

         ConsoleOut.println("");
         ConsoleOut.println("Backup Directory : " + backupDir);
         ConsoleOut.println("Backup File Name : " + backupFile);
         PersistenceInitializer.initializeDB(this.confPath);
         PersistenceInitializer.initializeMickey(true);
         this.checkForDBMStatus();
         BackupDBParams params = new BackupDBParams();
         params.incrementalBackupEnabled = false;
         params.backupStartTime = System.currentTimeMillis();
         params.backupContentType = BACKUP_CONTENT_TYPE.values()[backupContentType - 1];
         params.backupType = BACKUP_TYPE.FULL_BACKUP;
         params.backupFolder = new File(backupDir);
         params.backupLabelWaitDuration = 20;
         params.backupMode = BACKUP_MODE.OFFLINE_BACKUP;
         params.zipFileName = backupFile;
         params.archivePassword = archivePassword;
         BackupHandler backupHandler = RelationalAPI.getInstance().getDBAdapter().getBackupHandler();
         OUT.log(Level.INFO, "backupParams :: {0}", params);
         Properties backupProps = new Properties();
         backupProps.setProperty("backup.content.type", params.backupContentType.name().toLowerCase());
         if (!backupHandler.isValid(backupProps)) {
            throw new Exception("Backup failed");
         }

         backupResult = backupHandler.doBackup(params);
         backupHandler.doCleanup(backupResult.getFilesToBeCleaned());
         Path tempDir = Paths.get(backupResult.getBackupFolder(), backupResult.getBackupFile().substring(0, backupResult.getBackupFile().lastIndexOf(46)));
         if (!Files.exists(tempDir)) {
            FileCleanUpTracker.getInstance().removeFromCleanupOnStartup(tempDir);
         }

         if (backupResult.getBackupStatus() != BACKUP_STATUS.BACKUP_SUCCESSFULLY_COMPLETED) {
            throw new Exception("Backup failed");
         }

         ConsoleOut.println("Backup Start Time : " + new Timestamp(backupResult.getStartTime()));
         ConsoleOut.println("Backup End Time   : " + new Timestamp(backupResult.getEndTime()));
         ConsoleOut.println("Backup Duration   : " + backupResult.getDuration() + " ms");
         ConsoleOut.println("");
         OUT.log(Level.INFO, "BackedUp Successfully");
         var10 = backupResult;
      } catch (Exception var19) {
         this.printBackupStatus(BACKUP_STATUS.BACKUP_PROCESS_FAILED.getValue());
         throw var19;
      } finally {
         BackupDB.SHOW_STATUS = false;
         BackupDB.BACKUP_DB_USING_SCRIPTS = false;

         try {
            PersistenceInitializer.stopDB();
         } catch (Exception var18) {
            ConsoleOut.println(var18.getMessage());
            OUT.log(Level.INFO, "Problem while Stopping DB.", (Throwable)var18);
         }
      }

      return var10;
   }

   private void printBackupStatus(int backUpStatus) {
      if (backUpStatus == BACKUP_STATUS.BACKUP_SUCCESSFULLY_COMPLETED.getValue()) {
         ConsoleOut.println("\nBackedUp Successfully.");
      } else if (backUpStatus == BACKUP_STATUS.BACKUP_PROCESS_FAILED.getValue()) {
         ConsoleOut.println("\nProblem while taking backUp");
      } else if (backUpStatus == BACKUP_STATUS.BACKUP_PROCESS_IN_PROGRESS.getValue()) {
         ConsoleOut.println("\nAlready a backup / restore process is started, so please try again after some time.");
      }
   }

   public int reinitialize(boolean allTables) {
      this.deleteRestoreTouchFiles();
      Connection conn = null;

      byte e;
      try {
         if (!Starter.checkShutdownListenerPort()) {
            ConsoleOut.println("\nServer seems to be running. Please shutdown server and then reinitialize\n");
            return 1;
         }

         PersistenceInitializer.initializeDB(this.confPath);
         RelationalAPI relAPI = RelationalAPI.getInstance();
         conn = relAPI.getConnection();
         DBAdapter adapter = relAPI.getDBAdapter();
         if (RelationalAPI.getInstance().getDBAdapter().isTablePresentInDB(conn, null, "SeqGenState")) {
            PersistenceInitializer.initializeMickey(false, false);
            if (PersistenceInitializer.getConfigurationValue("DBName").equals("postgres") && adapter.isBundledDB()) {
               Persistence persistence = (Persistence)BeanUtil.lookup("Persistence");
               DataObject DBAuditDO = persistence.get("DBCredentialsAudit", new Criteria(Column.getColumn("DBCredentialsAudit", "USERNAME"), "postgres", 0));

               try {
                  Row userCred = DBAuditDO.getFirstRow("DBCredentialsAudit");
                  String superUserPass = (String)userCred.get("PASSWORD");
                  if (!PersistenceUtil.addKeyInDBConf("superuser_pass", PersistenceUtil.getDBPasswordProvider("postgres").getEncryptedPassword(superUserPass))) {
                     ConsoleOut.println("DB Credential write to database_params.conf failed, should be added manually");
                     OUT.log(Level.WARNING, "DB Credential write to database_params.conf failed. Required Credentials should be added manually");
                  }
               } catch (Exception var165) {
                  ConsoleOut.println("DB Credential write to database_params.conf failed");
                  OUT.log(
                     Level.WARNING,
                     "There are no matching rows present in Audit table hence write to database_params.conf failed. Required Credentials should be added manually"
                  );
               }
            }

            try {
               UpdateQuery uq = new UpdateQueryImpl("ServerStatus");
               uq.setUpdateColumn("STATUS", 5);
               Criteria c = new Criteria(new Column("ServerStatus", "SERVERNAME"), InetAddress.getLocalHost().getHostName(), 0);
               uq.setCriteria(c);
               DataAccess.update(uq);
            } catch (Exception var164) {
            }

            boolean onlyProductTables = !allTables;
            adapter.dropAllTables(conn, onlyProductTables);
            return 0;
         }

         ConsoleOut.println("\nNo Tables found in the specified DB.");
         e = 0;
      } catch (Exception var166) {
         ConsoleOut.println("Problem while reinitializing the DB");
         if (var166.getMessage() == null || !var166.getMessage().startsWith("Already Server seems to be running")) {
            var166.printStackTrace();
         }

         return 1;
      } finally {
         try {
            if (conn != null) {
               conn.close();
            }
         } catch (Exception var162) {
            var162.printStackTrace();
            OUT.log(Level.SEVERE, "Problem while closing the Database Connection..\n");
         } finally {
            try {
               PersistenceInitializer.stopDB();
            } catch (Exception var161) {
            }
         }
      }

      return e;
   }

   private void deleteRestoreTouchFiles() {
      Map<Integer, String> restoreStatus = new HashMap<>();
      restoreStatus.put(1, "restore_params_generated");
      restoreStatus.put(2, "restore_valid");
      restoreStatus.put(3, "restore_started");
      restoreStatus.put(4, "restore_db_completed");
      restoreStatus.put(5, "restore_status_updated");
      File checkStatusFile = null;

      for (int restoreLevel = 1; restoreLevel <= 5; restoreLevel++) {
         checkStatusFile = new File(serverPath + File.separator + "bin" + File.separator + restoreStatus.get(restoreLevel));
         if (checkStatusFile != null & checkStatusFile.exists()) {
            checkStatusFile.delete();
         }
      }
   }

   public int restoreDB(String src, String password) throws Exception {
      return this.restoreDatabase(src, password).getRestoreStatus().getValue();
   }

   protected RestoreResult restoreDatabase(String src, String password) throws Exception {
      RestoreResult var6;
      try {
         RestoreResult restoreResult = null;
         RestoreDB.RESTORING_DB_USING_SCRIPTS = true;
         PersistenceInitializer.initializeRelationalAPI(this.confPath);
         DBAdapter adapter = RelationalAPI.getInstance().getDBAdapter();
         if (OSCheckUtil.isWindows(OSCheckUtil.getOS())) {
            src = src.replace("/", "\\");
         }

         ConsoleOut.println("Restore DB Started");
         ConsoleOut.println("");
         ConsoleOut.println("File Name          : " + src);
         restoreResult = adapter.getRestoreHandler().restoreBackup(src, password);
         String msg = restoreResult.getBackupMode() == BACKUP_MODE.FILE_BACKUP ? "Files" : "DB";
         if (restoreResult.getRestoreStatus() == RESTORE_STATUS.RESTORE_SUCCESSFULLY_COMPLETED) {
            ConsoleOut.println("Restore Start Time : " + new Timestamp(restoreResult.getStartTime()));
            ConsoleOut.println("Restore End Time   : " + new Timestamp(restoreResult.getEndTime()));
            ConsoleOut.println("Restore Duration   : " + restoreResult.getDuration() + " ms");
            OUT.log(Level.INFO, "{0} Restored Successfully", msg);
            ConsoleOut.println("\n" + msg + " Restored Successfully");
         } else if (restoreResult.getRestoreStatus() == RESTORE_STATUS.RESTORE_PROCESS_FAILED) {
            ConsoleOut.println("\nProblem while restoring db");
         }

         var6 = restoreResult;
      } catch (Exception var10) {
         ConsoleOut.println("\nProblem while restoring db");
         OUT.log(Level.SEVERE, "Problem while restoring db");
         throw var10;
      } finally {
         RestoreDB.RESTORING_DB_USING_SCRIPTS = false;
      }

      return var6;
   }

   private void populateModules(DataObject module, int serverStatus, Properties properties) throws Exception {
      SortColumn sc = new SortColumn("Module", "MODULEORDER", true);
      module.sortRows("Module", new SortColumn[]{sc});
      Iterator it = module.getRows("Module");
      int size = module.size("Module");
      int progressRate = 60 / size;
      int progress = 0;
      boolean isLoadModule = true;
      boolean isModulesPopulated = false;
      long totalPopulationTime = 0L;
      if (this.cold && ConcurrentStartupUtil.isConcurrentTableCreation()) {
         OUT.log(Level.INFO, "Concurrent server startup ");
         isModulesPopulated = ConcurrentStartupUtil.concurrentModuleCreation();
      } else {
         OUT.log(Level.INFO, "Normal startup");
      }

      for (; !isModulesPopulated && it.hasNext(); progress += progressRate) {
         Row modRow = (Row)it.next();
         String modName = (String)modRow.get("MODULENAME");
         properties.setProperty("Is" + modName + "ModuleLoaded", "true");
         boolean isPopulated = modRow.get("ISPOPULATED") == null ? isLoadModule : (Boolean)modRow.get("ISPOPULATED");

         try {
            ModuleStartStopProcessorUtil.execute_preStartProcesses(modName);
         } catch (Exception var19) {
            ServerFailureException newException = new ServerFailureException(
               10014, "Exception while executing Module Pre invokation process in module" + modName
            );
            newException.initCause(var19);
            throw newException;
         }

         ConsoleOut.print(modName);
         this.setSplashMessage("Initializing the " + modName + " Module ...", progress);
         cur_module = modName;
         if (this.cold || serverStatus == 4 && !isPopulated) {
            try {
               isLoadModule = false;
               PersistenceInitializer.addModule(modName);
               print(modName, "POPULATED");
            } catch (Exception var21) {
               if (!Starter.isSafeStart()) {
                  throw new ServerFailureException(10002, "Module Loading Failed : " + modName, var21);
               }

               var21.printStackTrace();
            }
         } else {
            try {
               PersistenceInitializer.loadModule(modName);
               print(modName, " LOADED ");
            } catch (Exception var20) {
               if (!Starter.isSafeStart()) {
                  throw new ServerFailureException(10002, new Exception("Module Loading Failed : " + modName, var20));
               }

               print(modName, " FAILED ");
               properties.setProperty("Is" + modName + "ModuleLoaded", "false");
               var20.printStackTrace();
            }
         }

         cur_module = null;
         if (this.cold || serverStatus == 4) {
            modRow.set("ISPOPULATED", true);
            module.updateRow(modRow);
         }

         if (PersistenceInitializer.onSAS()) {
            PersistenceInitializer.loadBeans(this.confPath + modName);
            PersistenceInitializer.loadServices(this.confPath + modName);
         }

         try {
            ModuleStartStopProcessorUtil.execute_postStartProcesses(modName);
         } catch (Exception var18) {
            ServerFailureException newException = new ServerFailureException(
               10015, "Exception while executing Module Post invokation process in module" + modName
            );
            newException.initCause(var18);
            throw newException;
         }
      }

      SchemaBrowserUtil.setReady(true);
   }

   private DataObject getDO(String tableName, String colName) throws Exception {
      SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
      sq.addSelectColumn(Column.getColumn(tableName, "*"));
      if (colName != null) {
         sq.addSortColumn(new SortColumn(Column.getColumn(tableName, colName), true));
      }

      return DataAccess.get(sq);
   }

   private DataObject getServerStatusDO() throws DataAccessException {
      SelectQuery sq = new SelectQueryImpl(Table.getTable("ServerStatus"));
      sq.addSelectColumn(Column.getColumn("ServerStatus", "*"));

      String serverName;
      try {
         serverName = InetAddress.getLocalHost().getHostName();
      } catch (UnknownHostException var5) {
         OUT.info("Error in getting Cannot get InetAddress localhost name");
         serverName = "localhost";
         var5.printStackTrace();
      }

      Criteria c = new Criteria(new Column("ServerStatus", "SERVERNAME"), serverName, 0);
      sq.setCriteria(c);
      DataObject dobj = DataAccess.get(sq);
      OUT.finer("server status DO:" + dobj);
      return dobj;
   }

   private void removeModule(Row row) {
      try {
         if (new Integer(row.get(3).toString()) == 4) {
            if (Configuration.getString("development.mode", "false").equalsIgnoreCase("false")) {
               row.set(3, new Integer(5));
               return;
            }

            if (ConcurrentStartupUtil.isConcurrentModulePopulation()) {
               OUT.log(Level.SEVERE, "Removing module under development mode is not supported when 'Hierarchical Module Population' is enabled");
               row.set(3, new Integer(5));
               return;
            }

            if (cur_module != null) {
               DataObject dataObject = DataAccess.get(
                  "PersonalityConfiguration", new Criteria(Column.getColumn("PersonalityConfiguration", "MODULENAME"), cur_module, 0)
               );
               if (!dataObject.isEmpty()) {
                  PersonalityConfigurationUtil.removePersonalityConfiguration(cur_module);
               }

               if (MetaDataUtil.getDataDictionary(cur_module) != null) {
                  DataAccess.dropTables(cur_module);
               }

               DataAccess.delete(new Criteria(Column.getColumn("SB_Applications", "APPL_NAME"), cur_module, 0));
               Row modRow = this.module.getRow("Module", new Criteria(Column.getColumn("Module", "MODULENAME"), cur_module, 0));
               if (modRow != null) {
                  modRow.set("ISPOPULATED", false);
                  this.module.updateRow(modRow);
               }

               DataAccess.update(this.module);
            }
         }
      } catch (Exception var4) {
         OUT.log(Level.INFO, "Exception while removing the module " + cur_module, var4.getCause());
         var4.printStackTrace();
         row.set(3, new Integer(5));
      }
   }

   private void updateStatus(int status, boolean add) throws Exception {
      if (!MEHelper.isServerReadOnly()) {
         try (Connection connection = RelationalAPI.getInstance().getConnection()) {
            if (RelationalAPI.getInstance().getDBAdapter().isReadOnly(connection)) {
               return;
            }
         }

         String readOnly = PersistenceInitializer.getConfigurationValue("ReadOnly");
         if (readOnly == null || !readOnly.equalsIgnoreCase("true")) {
            try {
               String serverName = null;
               if (add) {
                  this.serverStatusDO = new WritableDataObject();
                  Row state = new Row("ServerStatus");

                  try {
                     serverName = InetAddress.getLocalHost().getHostName();
                     System.setProperty("server.name", serverName);
                  } catch (Exception var18) {
                     serverName = "localhost";
                     OUT.log(Level.WARNING, "Cannot get InetAddress localhost name");
                     if (Configuration.getString("resolve.servername", "false").equalsIgnoreCase("true")) {
                        ConsoleOut.println("");
                        ConsoleOut.println("Cannot get InetAddress for localhost.");
                        ConsoleOut.println("");
                        throw var18;
                     }
                  }

                  state.set(2, serverName);
                  state.set(3, new Integer(status));
                  this.removeModule(state);
                  this.serverStatusDO.addRow(state);
                  this.serverStatusRow = state;
               } else {
                  if (this.serverStatusDO == null || this.serverStatusDO.isEmpty()) {
                     throw new RuntimeException("There are no rows in ServerStatus table!!");
                  }

                  Row row = this.serverStatusDO.getFirstRow("ServerStatus");
                  int server_status = (Integer)row.get(3);
                  OUT.log(Level.INFO, "DB Server status number :: " + server_status);
                  OUT.log(Level.INFO, "Server status number :: " + status);
                  if (server_status != 7) {
                     if (!this.isAllModulesPopulated && status == 3) {
                        row.set(3, new Integer(5));
                     } else {
                        OUT.log(Level.INFO, "Updateing status ::::: " + status);
                        row.set(3, new Integer(status));
                     }
                  } else {
                     OUT.log(Level.INFO, "else part :: " + status);
                     if (status == 2) {
                        row.set(3, new Integer(2));
                     }
                  }

                  this.removeModule(row);
                  this.serverStatusDO.updateRow(row);
               }

               try {
                  DataAccess.getTransactionManager().begin();
                  DataAccess.update(this.serverStatusDO);
                  DataAccess.getTransactionManager().commit();
               } catch (Exception var17) {
                  DataAccess.getTransactionManager().rollback();
                  throw var17;
               }
            } catch (Exception var19) {
               OUT.log(Level.WARNING, "Exception while updating ServerStatus table");
               OUT.log(Level.FINE, "Exception while updating ServerStatus table", var19.getCause());
               throw var19;
            }
         }
      }
   }

   private static void print(String moduleName, String status) {
      for (int i = moduleName.length(); i < 50; i++) {
         ConsoleOut.print(" ");
      }

      ConsoleOut.println("[" + status + "]");
   }

   private void runCode(MEServer.RunCode code) {
      this.runCode(code, null);
   }

   private void runCode(MEServer.RunCode code, String exceptionMessage) {
      try {
         code.run();
      } catch (Throwable var4) {
         OUT.log(Level.WARNING, exceptionMessage != null ? exceptionMessage : var4.getMessage(), var4);
      }
   }

   public void shutDown(boolean normal) {
      Starter.extshutdown = true;
      this.runCode(() -> {
         if (this.isDebugMode()) {
            DSUtil.dumpInUseConnections();
         }
      });
      RelationalAPI relAPI = RelationalAPI.getInstance();
      if (relAPI != null) {
         this.runCode(() -> {
            relAPI.getDBAdapter().abortBackup();
         });
      }

      if (normal) {
         ConsoleOut.println("Shutting down the JVM now!");
         if (!Starter.isSafeStart() || Starter.isSafeStart() && this.serverStatusDO != null && !this.serverStatusDO.isEmpty()) {
            this.runCode(() -> {
               this.updateStatus(3, false);
            }, "Exception occurred while updating Server Status");
         }
      }

      this.runCode(() -> {
         Starter.shutDownDiskSpaceMonitor();
      });
      Properties shutdownProps = new Properties();
      shutdownProps.setProperty("TopicName", "SERVER_SHUTDOWN_NOTIFICATION");
      shutdownProps.setProperty("ShutDownInvocationTime", new Timestamp(System.currentTimeMillis()).toString());
      this.runCode(() -> {
         Messenger.publish("SERVER_SHUTDOWN_NOTIFICATION", shutdownProps);
      }, "Exception occurred while notifying Server Shutdown Listener");
      this.runCode(() -> {
         if (!ServiceStarter.destroyServices()) {
            new SimpleDateFormat("yyyy-MM-dd");
            ConsoleOut.println("Exception thrown while stopping/destroying the services. Please check the logs for more details.");
         }
      });
      this.runCode(() -> {
         ModuleStartStopProcessorUtil.execute_stopProcesses();
      });
      this.runCode(() -> {
         DSUtil.abortAllConnections(true);
      });
      this.runCode(() -> {
         PersistenceInitializer.stopDB();
      });
      this.runCode(() -> {
         Files.deleteIfExists(Paths.get(".lock"));
      });
      new Thread(() -> {
         Runtime.getRuntime().exit(normal ? 0 : -1);
      }).start();
   }

   private void enableCacheing() throws Exception {
      CacheService cacheService = (CacheService)ServiceUtil.lookup("CacheService");
      cacheService.setCacheingStatus(true);
   }

   public void sendStartUpNotification(Properties startupNotifyProps) throws Exception {
      Properties clonedProperties = (Properties)startupNotifyProps.clone();
      Messenger.publish("startupNotification", clonedProperties);
   }

   private boolean checkForSplashScreen() {
      if (GraphicsEnvironment.isHeadless()) {
         return false;
      } else {
         String splash = Configuration.getString("splash.filename");
         return splash != null && new File(splash).exists();
      }
   }

   public int fileBackup(String backupDir, String backupFileName) throws Exception {
      Properties props = loadBackupConfFile();
      OUT.log(Level.INFO, "properties from conf File :: {0}", props);
      ConsoleOut.println("\nBackup Directory  : " + backupDir);
      backupFileName = this.getBackUpFileName("FileBackup_", backupFileName);
      ConsoleOut.println("Backup File Name  : " + backupFileName);
      long startTime = System.currentTimeMillis();
      if (props == null) {
         ConsoleOut.println("There is no File/Directory specified in the backup_files.conf");
         return BACKUP_STATUS.BACKUP_PROCESS_FAILED.getValue();
      } else {
         Properties modifiedProps = new Properties();
         List<String> fileToBeBackup = new ArrayList<>();

         for (Entry entry : props.entrySet()) {
            String canonicalPath = new File(serverPath + File.separator + (String)entry.getKey()).getCanonicalPath();
            fileToBeBackup.add(canonicalPath);
            modifiedProps.setProperty(canonicalPath, entry.getValue().toString());
         }

         if (!fileToBeBackup.isEmpty()) {
            PersistenceInitializer.initializeRelationalAPI(this.confPath);
            PersistenceInitializer.loadPersistenceConfigurations();
            String adapterType = PersistenceInitializer.getConfigurationValue("DSAdapter");
            Properties adapterProps = PersistenceInitializer.getConfigurationProps(adapterType);
            DBAdapter adapter = PersistenceInitializer.createDBAdapter(adapterProps);
            int fileBackupStatus = adapter.fileBackup(backupDir, backupFileName, fileToBeBackup, adapterProps.getProperty("VersionHandler"), modifiedProps);
            long endTime = System.currentTimeMillis();
            if (fileBackupStatus == BACKUP_STATUS.BACKUP_SUCCESSFULLY_COMPLETED.getValue()) {
               ConsoleOut.println("Backup Start Time : " + new Timestamp(startTime));
               ConsoleOut.println("Backup End Time   : " + new Timestamp(endTime));
               ConsoleOut.println("Backup Duration   : " + (endTime - startTime) + " ms");
            }

            this.printBackupStatus(fileBackupStatus);
            return fileBackupStatus;
         } else {
            OUT.warning("backup_file.conf doesn't contain any entries, hence File backup process ignored");
            ConsoleOut.println("backup_file.conf doesn't contain any entries, hence File backup process ignored");
            return BACKUP_STATUS.BACKUP_PROCESS_FAILED.getValue();
         }
      }
   }

   private String getBackUpFileName(String prefix, String backupFile) {
      if (backupFile == null) {
         Date today = Calendar.getInstance().getTime();
         SimpleDateFormat formatter = new SimpleDateFormat("yyyyMMddHHmmss");
         return prefix + formatter.format(today) + ".ezip";
      } else {
         return !backupFile.endsWith(".ezip") ? backupFile + ".ezip" : backupFile;
      }
   }

   public static Properties loadBackupConfFile() throws Exception {
      String fileName = "backup_files.conf";
      File identifierFile = new File(serverPath + File.separator + "conf" + File.separator + fileName);
      Properties props = null;
      if (identifierFile.exists()) {
         props = FileUtils.readPropertyFile(identifierFile);
      } else {
         OUT.log(Level.WARNING, "Identifier [{0}] file not exist for this database", fileName);
      }

      return props;
   }

   protected boolean isFileExistsInZip(String zipNameWithFullPath, String entryNameWithPackage) throws Exception {
      return ZipUtils.isFileExistsInZip(zipNameWithFullPath, entryNameWithPackage);
   }

   public void startDB() throws Exception {
      PersistenceInitializer.loadPersistenceConfigurations();
      Properties props = PersistenceInitializer.getDBProps(PersistenceInitializer.getDBParamsFilePath());
      String url = props.getProperty("url");
      PersistenceInitializer.initializeRelationalAPI(serverPath + File.separator + "conf");
      RelationalAPI.getInstance().getDBAdapter().setUpDB(url, props.getProperty("username"), props.getProperty("password"));
   }

   protected DBAdapter getDBAdapter() throws Exception {
      PersistenceInitializer.loadPersistenceConfigurations();
      String adapterType = PersistenceInitializer.getConfigurationValue("DSAdapter");
      Properties configurationProps = PersistenceInitializer.getConfigurationProps(adapterType);
      DBAdapter adapter = PersistenceInitializer.createDBAdapter(configurationProps);
      adapter.initialize(configurationProps);
      return adapter;
   }

   public void stopDB() throws Exception {
      PersistenceInitializer.loadPersistenceConfigurations();
      Properties dbProps = PersistenceInitializer.getDBProps(PersistenceInitializer.getDBParamsFilePath());
      String url = dbProps.getProperty("url");
      PersistenceInitializer.initializeRelationalAPI(serverPath + File.separator + "conf");
      RelationalAPI.getInstance().getDBAdapter().stopDB(url, dbProps.getProperty("username"), dbProps.getProperty("password"));
   }

   private void checkForDBMStatus() throws Exception {
      Connection connection = null;
      Statement statement = null;
      DataSet statusTable = null;

      try {
         OUT.log(Level.INFO, "Checking DB migration status.");
         connection = RelationalAPI.getInstance().getConnection();
         if (RelationalAPI.getInstance().getDBAdapter().isTablePresentInDB(connection, null, "DBMStatus")) {
            OUT.log(Level.INFO, "DBMStatus table exists in database.");
            SelectQuery sq = new SelectQueryImpl(Table.getTable("DBMStatus"));
            sq.addSelectColumn(Column.getColumn(null, "*"));

            try {
               statement = connection.createStatement();
               statusTable = RelationalAPI.getInstance()
                  .executeQuery(RelationalAPI.getInstance().getDBAdapter().getSQLGenerator().getSQLForSelect(sq), connection);

               while (statusTable.next()) {
                  HandShakeClient handShakeClient = HandShakeUtil.getHandShakeClient(statusTable.getAsString("HOST_NAME"), statusTable.getInt("LISTEN_PORT"));
                  if (handShakeClient != null) {
                     HandShakePacket pingMessagePacket = handShakeClient.getPingMessageAndExit("PING");
                     if (pingMessagePacket.getMessage().equals("ALIVE")) {
                        ConsoleOut.println("\nDBMigration process seems to be running.\n");
                        ConsoleOut.println(pingMessagePacket.toString());
                        ConsoleOut.println("\nPlease try again after DB migration process completed.");
                        throw new Exception("DBMigration process seems to be running.");
                     }
                  }

                  List<String> dbmStatusColumns = RelationalAPI.getInstance().getDBAdapter().getColumnNames(connection, null, "DBMStatus");
                  if (dbmStatusColumns.stream().anyMatch("status"::equalsIgnoreCase)
                     && statusTable.getAsString("STATUS") != null
                     && !statusTable.getAsString("STATUS").equalsIgnoreCase("completed")) {
                     OUT.log(Level.INFO, "The last DB migration process was not completed successfully. Please check the logs!");
                     ConsoleOut.println("The last DB migration process was not completed successfully. Please check the logs!");
                     throw new IllegalStateException("Error occurred as the last DB migration process was not completed successfully.");
                  }

                  OUT.log(Level.INFO, "The last performed DB migration was successful, hence deleting the DBMStatus table");
                  RelationalAPI.getInstance().dropTable("DBMStatus", false, null);
               }
            } finally {
               if (statusTable != null) {
                  statusTable.close();
               }

               if (statement != null) {
                  statement.close();
               }
            }
         }
      } catch (QueryConstructionException var28) {
         var28.printStackTrace();
      } catch (IOException var29) {
         var29.printStackTrace();
      } catch (ClassNotFoundException var30) {
         var30.printStackTrace();
      } finally {
         if (connection != null) {
            try {
               connection.close();
            } catch (Exception var26) {
               var26.printStackTrace();
            }
         }
      }
   }

   public void runStandAlone() throws Exception {
      this.runStandAlone(null);
   }

   public void runStandAlone(String[] args) throws Exception {
      String standAloneClass = System.getProperty("run.standalone.class", "com.adventnet.persistence.StandAlonePersistence");
      URLClassLoader ucl = (URLClassLoader)Thread.currentThread().getContextClassLoader();
      ((StandAlone)ucl.loadClass(standAloneClass).newInstance()).runStandAlone(args);
   }

   private void updateServerName() throws Exception {
      String readOnly = PersistenceInitializer.getConfigurationValue("ReadOnly");
      if (readOnly == null || !readOnly.equalsIgnoreCase("true")) {
         if (MEHelper.isServerReadOnly()) {
            OUT.log(Level.INFO, "RO server.. returning!!");
         } else {
            try {
               String serverName = null;
               if (this.serverStatusDO.isEmpty()) {
                  OUT.severe("Cannot update servername in empty row");
               } else {
                  Row row = this.serverStatusDO.getFirstRow("ServerStatus");

                  try {
                     serverName = InetAddress.getLocalHost().getHostName();
                     System.setProperty("server.name", serverName);
                  } catch (Exception var6) {
                     serverName = "localhost";
                     OUT.log(Level.WARNING, "Cannot get InetAddress localhost name");
                     if (Configuration.getString("resolve.servername", "false").equalsIgnoreCase("true")) {
                        ConsoleOut.println("");
                        ConsoleOut.println("Cannot get InetAddress for localhost.");
                        ConsoleOut.println("");
                        throw var6;
                     }
                  }

                  row.set(2, serverName);
                  this.serverStatusDO.updateRow(row);

                  try {
                     DataAccess.getTransactionManager().begin();
                     DataAccess.update(this.serverStatusDO);
                     DataAccess.getTransactionManager().commit();
                  } catch (Exception var5) {
                     DataAccess.getTransactionManager().rollback();
                     throw var5;
                  }
               }
            } catch (Exception var7) {
               OUT.log(Level.WARNING, "Exception while updating ServerStatus table");
               OUT.log(Level.FINE, "Exception while updating ServerStatus table", var7.getCause());
               throw var7;
            }
         }
      }
   }

   private String generateCryptTag() throws Exception {
      String existingCryptTag = PersistenceInitializer.getConfigurationValue("CryptTag");
      if (existingCryptTag != null && !existingCryptTag.equals("MLITE_ENCRYPT_DECRYPT")) {
         return null;
      } else {
         String newCryptTag = PersistenceUtil.generateRandomValue(20);
         isSensitiveDataReEncryptionNeeded = true;
         return newCryptTag;
      }
   }

   private void handleEncryptionOfConfValues() throws Exception {
      PersistenceInitializer.loadPersistenceConfigurations();
      if (PersistenceInitializer.getConfigurationValue("ECTag") == null) {
         throw new IllegalArgumentException("ECTag value is mandatory in configuration");
      } else {
         String cryptTag = this.generateCryptTag();
         if (cryptTag != null) {
            EnDecryptUtil.setCryptTag(cryptTag);
            reEncryptConfigurationValuesAndPasswords(cryptTag);
         }
      }
   }

   private static void reEncryptConfigurationValuesAndPasswords(String generatedCryptTag) throws Exception {
      HashMap<String, String> configurationProps = new HashMap<>();
      configurationProps.put("CryptTag", generatedCryptTag);

      for (String confKey : PersistenceUtil.getEncryptedConfigurations()) {
         String decryptedConfValue = PersistenceInitializer.getConfigurationValue(confKey);
         if (decryptedConfValue != null) {
            String confValue = CryptoUtil.encrypt(decryptedConfValue, generatedCryptTag);
            configurationProps.put(confKey, confValue);
         }
      }

      HashMap<String, Properties> encryptedProps = new HashMap<>();
      Properties encryptedSqlProps = new Properties();
      if (PersistenceInitializer.getConfigurationProps("mssql") != null) {
         Properties decryptedSqlProps = PersistenceInitializer.getConfigurationProps("mssql");

         for (Object sqlProp : decryptedSqlProps.keySet()) {
            if (PersistenceUtil.getEncryptedSqlServerProps().contains(sqlProp)) {
               String confValue = CryptoUtil.encrypt(decryptedSqlProps.getProperty((String)sqlProp), generatedCryptTag);
               encryptedSqlProps.put(sqlProp, confValue);
            }
         }
      }

      if (!encryptedSqlProps.isEmpty()) {
         encryptedProps.put("mssql", encryptedSqlProps);
      }

      ConfigurationParser.writeExtendedPersistenceConfFile(configurationProps, encryptedProps, null, null);
      DBPasswordProvider dbPasswordProvider = PersistenceUtil.getDBPasswordProvider();
      Properties dbProps = PersistenceInitializer.getDBProps(PersistenceInitializer.getDBParamsFilePath());
      Properties decryptedPasswordProps = new Properties();
      decryptedPasswordProps.put("CryptTag", "MLITE_ENCRYPT_DECRYPT");
      decryptedPasswordProps.put("password", dbProps.getProperty("password"));
      String decryptedPassword = dbPasswordProvider.getPassword(decryptedPasswordProps);
      String decryptedSuperUserPassword = null;
      if (dbProps.getProperty("superuser_pass") != null) {
         Properties decryptedSUPasswordProps = new Properties();
         decryptedSUPasswordProps.put("CryptTag", "MLITE_ENCRYPT_DECRYPT");
         decryptedSUPasswordProps.put("password", dbProps.getProperty("superuser_pass"));
         decryptedSuperUserPassword = dbPasswordProvider.getPassword(decryptedSUPasswordProps);
      }

      PersistenceUtil.updatePasswordInDBConf(dbPasswordProvider.getEncryptedPassword(decryptedPassword));
      if (decryptedSuperUserPassword != null) {
         PersistenceUtil.addKeyInDBConf("superuser_pass", dbPasswordProvider.getEncryptedPassword(decryptedSuperUserPassword));
      }

      EncryptionHandler encryptionHandler = EnDecryptUtil.getEncryptionHandler();
      if (encryptionHandler != null) {
         encryptionHandler.handleConfiguration("MLITE_ENCRYPT_DECRYPT", generatedCryptTag);
         encryptionHandler.handlePassword("MLITE_ENCRYPT_DECRYPT", generatedCryptTag);
      }
   }

   private static void reEncryptSensitiveData() throws Exception {
      String generatedCryptTag = PersistenceInitializer.getConfigurationValue("CryptTag");
      EncryptionHandler encryptionHandler = EnDecryptUtil.getEncryptionHandler();
      if (encryptionHandler != null) {
         encryptionHandler.handleData("MLITE_ENCRYPT_DECRYPT", generatedCryptTag);
      }
   }

   public long getServerID() {
      try {
         if (this.serverStatusRow != null) {
            Long id = Long.parseLong(this.serverStatusRow.get(1).toString());
            return id;
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return -1L;
   }

   private boolean isDebugMode() {
      boolean developmentMode = Boolean.getBoolean("development.mode");
      boolean connectionTrack = Boolean.getBoolean("connection.track");
      return developmentMode || connectionTrack;
   }

   public String getVersion() throws Exception {
      String version = "";
      new ArrayList();
      Path filePath = Paths.get(serverPath + "/blog/", "mickeylite.txt");

      List filteredLines;
      try (Stream<String> lines = Files.lines(filePath)) {
         filteredLines = lines.filter(s -> {
            return s.contains("BuildLabel=MICKEYLITE_");
         }).collect(Collectors.toList());
      }

      if (filteredLines.size() > 0) {
         version = (String)filteredLines.get(filteredLines.size() - 1);
      }

      return !version.equals("") ? version.replace("BuildLabel=MICKEYLITE_", "") : "undefined";
   }

   private interface RunCode {
      void run() throws Throwable;
   }

   class SplashScreenThread extends Thread implements MessageListener {
      boolean start = true;
      SplashScreen splash = null;

      @Override
      public void run() {
         try {
            Messenger.subscribe("startupNotification", this, true, null);
            Messenger.subscribe("splashNotification", this, true, null);
         } catch (Exception var2) {
            MEServer.OUT.warning("Exception occured while subscribing the splash screen ...");
            var2.printStackTrace();
         }

         this.splash = new SplashScreen(new JFrame(), Configuration.getString("splash.filename"), true);
         this.splash.setVisible(true);
         boolean alwaysOnTop = true;
         if (!Configuration.getString("splash.alwaysontop", "true").equals("false")) {
            alwaysOnTop = false;
         }

         this.splash.setAlwaysOnTop(alwaysOnTop);
         if (!Configuration.getString("splash.percentage", "false").equals("true")) {
            if (Configuration.getBoolean("development.mode")) {
               this.splash.showString("Starting the server in development mode...");
            } else {
               this.splash.showString("Starting the server...");
            }
         }
      }

      @Override
      public void onMessage(Object message) {
         if (this.splash != null) {
            Properties props = (Properties)message;
            if (!props.getProperty("TopicName").equals("startupNotification") && !props.getProperty("TopicName").equals("SERVER_SHUTDOWN_NOTIFICATION")) {
               if (Configuration.getString("splash.percentage", "false").equals("true")) {
                  this.splash.showString(props.getProperty("progress") + "%");
               } else {
                  this.splash.showString(props.getProperty("message"));
               }

               this.splash.showProgress(Integer.valueOf(props.getProperty("progress")));
            } else {
               this.splash.setVisible(false);
            }
         }
      }
   }
}
