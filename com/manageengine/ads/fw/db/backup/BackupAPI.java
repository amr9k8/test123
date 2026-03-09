package com.manageengine.ads.fw.db.backup;

import com.adventnet.db.adapter.postgres.PostgresBackupHandler;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.mfw.Starter;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.StandAlonePersistence;
import com.adventnet.tools.prevalent.Indication;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.ha.HAClusterHandler;
import com.manageengine.ads.fw.ha.HAClusterUtil;
import com.manageengine.ads.fw.ha.HAConstants;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import com.manageengine.ads.fw.ssl.SSLInterface;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JOptionPane;
import org.json.JSONObject;

public class BackupAPI {
   private static final String BACKUP = "Backup";
   private static final String RESTORE = "Restore";
   private static final int SUCCESS = 0;
   private static final int PRODUCT_NOT_STARTED_ONCE = 1;
   private static final int UNSUPPORTED_DB = 2;
   private static final int HA_SLAVE = 3;
   private static final int BINARY_NOT_SUPPORTED = 4;
   private static final int DUMP_NOT_SUPPORTED = 5;
   private static final int LB_SECONDARY = 6;
   private static final int PRODUCT_RUNNING = 7;
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static void main(String[] args) {
      try {
         String operation = "Backup";
         String backupType = "-b";
         int waitForShutdown = 0;
         if (args.length > 0 && args[0] != null) {
            operation = args[0];
         }

         if (args.length > 1 && args[1] != null) {
            if ("Backup".equalsIgnoreCase(operation)) {
               backupType = args[1];
            } else if ("Restore".equalsIgnoreCase(operation)) {
               waitForShutdown = Integer.valueOf(args[1]);
            }
         }

         String title = operation + "DB Information";
         String serverHome = System.getProperty("server.home");
         String supportMailId = "ad360-support@manageengine.com";
         String baseName = System.getProperty("java.i18n.resource.baseName");
         ADSResourceBundle rb = null;
         if (baseName != null) {
            rb = new ADSResourceBundle(baseName, new Locale("en", "US"), new Locale("en", "US"));
            supportMailId = rb.getString("ads.common.text.email");
         }

         if ("Backup".equalsIgnoreCase(operation)) {
            String petName = serverHome + File.separator + "lib" + File.separator + "petinfo.dat";
            String prdName = serverHome + File.separator + "lib" + File.separator + "productinfo.dat";
            Indication indication = Indication.getInstanceToWrite(petName, prdName);
            indication.deSerialize();
            if (!indication.getFirstTimeUser()) {
               PersistenceInitializer.stopDB();
               String errorMessage = "The product must be started at least once before you can back up its database. Please contact"
                  + supportMailId
                  + " for further suppport.";
               JOptionPane.showMessageDialog(null, errorMessage, title, 0);
               System.exit(1);
            }
         }

         if (("Backup".equalsIgnoreCase(operation) || "Restore".equalsIgnoreCase(operation)) && !Starter.checkShutdownListenerPort()) {
            if ("Restore".equalsIgnoreCase(operation) && waitForShutdown == 1) {
               while (!Starter.checkShutdownListenerPort()) {
                  Thread.sleep(300L);
               }
            } else {
               String errorMessage = "Server seems to be running. Please shutdown server and try invoking the script.";
               JOptionPane.showMessageDialog(null, errorMessage, title, 0);
               System.exit(7);
            }
         }

         String confFileDir = serverHome + File.separator + "conf";
         System.setProperty("concurrent.tablecreation", "false");
         StandAlonePersistence standAlonePersistence = new StandAlonePersistence();
         standAlonePersistence.startServer();
         CommonUtil.intializeCacheRepository();
         Properties props = StartupUtil.getProperties(HAHandler.getFilePath(HAConstants.HA_DB_PARAMS));
         String dbDriver = props.getProperty("drivername");
         if (!BackupDBUtil.isDBSupported() && (!"org.gjt.mm.mysql.Driver".equalsIgnoreCase(dbDriver) || !DBUtil.isBuiltInDB())) {
            String errorMessage;
            if (BackupDBUtil.getErrorKey().equals("ads.admin.autobackup.savesettings.dbversionnotsupported")) {
               errorMessage = "Configured database version is not supported. Please contact " + supportMailId + " for further suppport.";
            } else if (rb != null && !rb.getString(BackupDBUtil.getErrorKey()).isEmpty()) {
               errorMessage = rb.getString(BackupDBUtil.getErrorKey());
            } else {
               errorMessage = "Only PostgreSQL or MSSQL database "
                  + operation
                  + " is supported. You cannot "
                  + operation
                  + " other database using this command. Please contact"
                  + supportMailId
                  + " for further suppport.";
            }

            JOptionPane.showMessageDialog(null, errorMessage, title, 0);
            standAlonePersistence.stopDB();
            System.exit(2);
         }

         String startDB = PersistenceInitializer.getConfigurationValue("StartDBServer");
         boolean isBundledDB = startDB.equalsIgnoreCase("true");
         if (HAHandler.isHAEnabled()) {
            HAHandler.setProductHome(serverHome);
            if (!HAHandler.isMasterServer()) {
               String errorMessage = "Database "
                  + operation
                  + " can be carried out only from the primary server. Please contact"
                  + supportMailId
                  + " for further suppport.";
               JOptionPane.showMessageDialog(null, errorMessage, title, 0);
               PersistenceInitializer.stopDB();
               System.exit(3);
            }

            if ("Restore".equalsIgnoreCase(operation)) {
               String productName = CommonUtil.getProductName();
               JSONObject settings = HAHandler.getSettings(productName);
               String productConf = serverHome + File.separator + "conf" + File.separator + "product_detail.conf";
               Properties prop = new Properties();
               prop.load(new FileInputStream(productConf));
               settings.put("SLAVE_SERVER_PROTOCOL", prop.getProperty("PROTOCOL"));
               settings.put("SLAVE_SERVER_PORT", prop.getProperty("PORT"));
               settings.put("SLAVE_CONTEXT_PATH", prop.getProperty("CONTEXT"));
               if (HAClusterHandler.isServerUp("SLAVE", settings)) {
                  String errorMessage = "RestoreDB cannot be performed while secondary server is running. Please shutdown the server and try again.";
                  JOptionPane.showMessageDialog(null, errorMessage, title, 0);
                  standAlonePersistence.stopDB();
                  System.exit(3);
               }

               if (isBundledDB) {
                  String serviceName = CommonUtil.getProductName().replace(" ", "") + "Postgres";
                  HAClusterUtil.runAsAdmin("net", " stop " + serviceName);
                  logger.log(Level.INFO, "Stopping {0} service...", serviceName);

                  String errorLevel;
                  do {
                     Thread.sleep(3000L);
                     errorLevel = runAsAdmin("net", " start | find \"" + serviceName + "\"");
                  } while (!errorLevel.isEmpty() && errorLevel.equals(serviceName));

                  String changeDBPerm = serverHome + File.separator + "bin" + File.separator + "change_datadir_perm.bat";
                  HAClusterUtil.runAsAdmin("cmd.exe", changeDBPerm);
               }
            }
         }

         if ("true".equalsIgnoreCase(StartupUtil.getProductDetails("IS_CLUSTER_ENABLED", null))
            && !"true".equalsIgnoreCase(StartupUtil.getProductDetails("IS_CLUSTER_PRIMARY"))) {
            String errorMessage = "Database "
               + operation
               + " can be carried out only from the primary server. Please contact"
               + supportMailId
               + " for further suppport.";
            JOptionPane.showMessageDialog(null, errorMessage, title, 0);
            standAlonePersistence.stopDB();
            System.exit(6);
         }

         String DBName = PersistenceInitializer.getConfigurationValue("DBName");
         if ("postgres".equalsIgnoreCase(DBName)
            && "Backup".equalsIgnoreCase(operation)
            && backupType.equals("-b")
            && !new PostgresBackupHandler().checkBinaryForFullBackup()) {
            updateBackupConfig("DUMP");
            ConsoleOut.println("\n\nBinary backup is not supported by current version of PgSQL. Hence taking Dump backup...");
            standAlonePersistence.stopDB();
            System.exit(4);
         }

         if ("postgres".equalsIgnoreCase(DBName) && !isBundledDB) {
            if ("Backup".equalsIgnoreCase(operation) && backupType.equals("-b")) {
               updateBackupConfig("DUMP");
               ConsoleOut.println("\n\nPostgres Online Backup does not support binary backup for installed DB. Hence taking Dump backup...");
               standAlonePersistence.stopDB();
               System.exit(4);
            }
         } else if ("Backup".equalsIgnoreCase(operation) && "mssql".equalsIgnoreCase(DBName) && !backupType.equals("-b")) {
            updateBackupConfig("BINARY");
            ConsoleOut.println("\n\nMssql does not support dump backup solution. Hence taking binary backup...");
            standAlonePersistence.stopDB();
            System.exit(5);
         }

         if ("Restore".equalsIgnoreCase(operation)) {
            SSLInterface sslImpl = ADSObjectBuilder.getInstance().getSSLImpl();
            if (sslImpl.isSSLEnabled() && sslImpl.isKeystoreEncryptionEnabled()) {
               sslImpl.removeKeystoreMacro();
               sslImpl.setKeystoreEncryptionStatus(false);
               sslImpl.setKeystoreMacroRemoveStatus(true);
            }
         }

         PersistenceInitializer.stopDB();
      } catch (Exception var23) {
         var23.printStackTrace();
      }

      System.exit(0);
   }

   private static void updateBackupConfig(String backupContentType) throws Exception {
      JSONObject backupConfig = new JSONObject();
      backupConfig.put("BACKUP_CONTENT_TYPE", backupContentType);
      AutoBackupHandler.setBackupConfig(backupConfig);
   }

   public static String runAsAdmin(String cmd, String params) throws Exception {
      String runAsExe = HAClusterUtil.getFilePath(HAConstants.HA_RUN_AS_ADMIN);
      ProcessBuilder pb = new ProcessBuilder(runAsExe, cmd, params, "replace");
      Process process = pb.start();
      BufferedReader br = new BufferedReader(new InputStreamReader(process.getInputStream()));
      StringBuilder output = new StringBuilder();

      String line;
      while ((line = br.readLine()) != null) {
         output.append(line).append(System.lineSeparator());
      }

      process.waitFor();
      return output.toString();
   }

   public static String runWinCmd(String cmd) throws Exception {
      StringBuilder output = new StringBuilder();
      Process p = Runtime.getRuntime().exec("cmd /c " + cmd);

      String line;
      try (BufferedReader in = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
         while ((line = in.readLine()) != null) {
            output.append(line).append(System.lineSeparator());
         }
      } catch (Exception var16) {
         logger.log(Level.INFO, "Unable to run cmd:: " + cmd, (Throwable)var16);
      }

      return output.toString();
   }

   public static void backupDB(JSONObject configuration) {
      try {
         if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING") && !ClusterUtil.isSchedulerRunningNode()) {
            HashMap<String, Object> data = new HashMap<>();
            data.put("OPERATION", "BACKUP_DB_NOW");
            data.put("PARAMS", configuration);
            ClusterManager.getInstance().sendMessage(data, ClusterUtil.getSchedulerRunningNode());
         } else {
            JSONObject auditTableDetails = AutoBackupHandler.getRecentBackupDetails();
            if (!auditTableDetails.getBoolean("BACKUP_RUNNING")) {
               configuration = AutoBackupHandler.getValidBackupLocation(configuration);
               if (configuration.has("LOCATION")) {
                  BackupAPI.BackupThread backup = new BackupAPI.BackupThread(configuration);
                  backup.start();
               }
            } else {
               logger.log(Level.INFO, "Already a backup process has been running.");
            }
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }
   }

   public static class BackupThread extends Thread {
      private JSONObject configuration = new JSONObject();

      public BackupThread(JSONObject configuration) {
         this.configuration = configuration;
      }

      @Override
      public void run() {
         try {
            String backupProcessorClass = AutoBackupHandler.getBackupProcessorClass(this.configuration);
            BackupProcessor backupProcessorImpl = (BackupProcessor)Class.forName(backupProcessorClass).newInstance();
            backupProcessorImpl.preAutoBackup(this.configuration);
            if (BackupDBUtil.isDBSupported()) {
               String backupDir = this.configuration.optString("LOCATION", null);
               int status = BackUpRestoreHandler.backupDB(backupDir, null);
               this.configuration.put("BackupStatus", status);
            } else {
               AutoBackupHandler.disableAutoBackup();
               this.configuration.put("BackupStatus", 5);
            }

            backupProcessorImpl.postAutoBackup(this.configuration);
         } catch (Exception var5) {
            BackupAPI.logger.log(Level.INFO, " ", (Throwable)var5);
         }
      }
   }
}
