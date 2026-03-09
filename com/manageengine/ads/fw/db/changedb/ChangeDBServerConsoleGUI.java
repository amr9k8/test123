package com.manageengine.ads.fw.db.changedb;

import com.adventnet.mfw.StopDB;
import com.adventnet.mfw.logging.LoggerUtil;
import com.adventnet.persistence.PersistenceInitializer;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.onpremise.util.ProcessUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.BufferedReader;
import java.io.Console;
import java.io.File;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.net.URI;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.LogManager;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ChangeDBServerConsoleGUI {
   public static String superUserPassword = null;
   public static boolean isBundledEnabled = false;
   public static boolean allowToConfigureExistingDB = false;
   public static boolean isConsole = false;
   private static ADSResourceBundle rb = null;
   private static Properties dbDetails = new Properties();
   private static String osName = System.getProperty("os.name");
   private static boolean isWindows = osName.toLowerCase().contains("windows");
   public static String serverDir = System.getProperty("server.home");
   public static PrintStream out = System.out;
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static void main(String[] args) throws Exception {
      CommonUtil.intializeCacheRepository();
      LogManager.getLogManager().reset();
      rb = I18N.getSystemInstance().getSystemBundle();
      dbDetails.put("IS_WIN_AUTH", "false");
      if ("true".equals(args[args.length - 1].trim())) {
         isBundledEnabled = true;
      }

      args = Arrays.copyOf(args, args.length - 1);
      if (args.length > 0 && args.length <= 2 && "--console".equals(args[0].trim())) {
         if (!HAHandler.isHAEnabled()) {
            if (args.length == 2 && "--config".equals(args[1].trim())) {
               allowToConfigureExistingDB = true;
            }

            update();
         } else {
            out.println("High availability setup must be disabled before you can change the database.");
         }

         System.exit(0);
      } else if (args.length != 1 || !"--config".equals(args[0].trim())) {
         ChangeDBServerGUI.main(args);
      } else if (!HAHandler.isHAEnabled()) {
         allowToConfigureExistingDB = true;
         ChangeDBServerGUI.main(args);
      } else {
         out.println("High availability setup is already enabled.");
      }
   }

   protected static void setShutdownHook() {
      Runtime.getRuntime()
         .addShutdownHook(
            new Thread(
               new Runnable() {
                  @Override
                  public void run() {
                     if (ChangeDBMigrationAlert.getMigrationProperties("Migration").equals("Started")) {
                        ChangeDBServerConsoleGUI.logger.log(Level.WARNING, "Migration stopped abruptly.");

                        try {
                           if (DBUtil.isBuiltInDB() && "mysql".equals(CommonUtil.getDBServerName())) {
                              StopDB.stopDBServer();
                           }
                        } catch (Exception var2) {
                           ChangeDBServerConsoleGUI.logger.log(Level.SEVERE, "Exception occured while stopping database: ", (Throwable)var2);
                        }

                        ProcessUtil.executeAdsfScriptFile(
                           "StopBundledDB" + (CommonUtil.isWindows() ? ".bat" : ".sh"), ChangeDBServerConsoleGUI.dbDetails.getProperty("PORT"), false
                        );
                        if (!ChangeDBServerConsoleGUI.isConsole()) {
                           ChangeDBHandler.stopDBMigration("DBMigrationLoadingGUIPID");
                        }

                        ChangeDBMigrationAlert.deleteMigrationFile();
                     }
                  }
               }
            )
         );
   }

   protected static void update() throws Exception {
      LoggerUtil.initLog("changedbserver");
      dbDetails.put("MIGRATE_DATA", "true");
      boolean migrationCompleted = false;
      isConsole = true;

      try {
         try {
            if (ChangeDBMigrationAlert.isActiveMigrationRunning()) {
               out.println("Migration process is already running.");
               return;
            }

            PersistenceInitializer.loadPersistenceConfigurations();
            File logFile = new File(serverDir + File.separator + "logs");
            if (!logFile.exists()) {
               logFile.mkdir();
            }

            logger.info("************************************************************");
            logger.info("\t\t DB Server Setup wizard Error Log");
            logger.info("************************************************************");
            logger.info("");
            Console console = System.console();
            BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
            out.println();
            out.println("************************************************************");
            out.println("\t\t DB Server Setup wizard");
            out.println("************************************************************");
            out.println("");
            if (allowToConfigureExistingDB) {
               out.println("NOTE: Configuring the product with database");
            } else {
               out.println("NOTE: Kindly fill the credentials required for migration");
            }

            out.println("");
            boolean mysqlServer = "mysql".equals(CommonUtil.getDBServerName());
            ArrayList<Object> list = new ArrayList<>();
            list.add("Setup POSTGRES Server");
            if ((mysqlServer || !DBUtil.isBuiltInDB()) && !allowToConfigureExistingDB && isBundledEnabled) {
               list.add("Setup Bundled POSTGRES Server");
            }

            if (isWindows) {
               list.add("Setup MSSQL Server");
            }

            if (mysqlServer) {
               list.add("Setup MYSQL Server");
            }

            for (int i = 0; i < list.size(); i++) {
               out.println("\t" + (i + 1) + ") " + list.get(i));
            }

            out.println("\t" + (list.size() + 1) + ") Quit");
            out.print("Enter the option: ");
            String command = in.readLine();
            int selected = 1;
            if (command != null) {
               selected = Integer.parseInt(command.trim());
            }

            if (selected < 0 || selected > list.size()) {
               logger.info(MessageFormat.format("Exit [selecting option {0}]", list.size()));
               return;
            }

            command = (String)list.get(selected - 1);
            if ("Setup POSTGRES Server".equals(command)) {
               dbDetails.put("DESTINATION_DB", "postgres");
            } else if ("Setup Bundled POSTGRES Server".equals(command)) {
               dbDetails.put("DESTINATION_DB", "bundledPostgres");
            } else if ("Setup MYSQL Server".equals(command)) {
               dbDetails.put("DESTINATION_DB", "mysql");
            } else {
               dbDetails.put("DESTINATION_DB", "mssql");
            }

            out.println("");
            String authType = "";
            String migrateType = "";
            if ("mssql".equals(dbDetails.getProperty("DESTINATION_DB"))) {
               String alertMsg = ChangeDBHandler.checkBCPFiles();
               out.println("Configuration of MsSql DataBase\n");
               if (!"BCP OK".equals(alertMsg)) {
                  out.println("WARNING: " + alertMsg);
                  return;
               }

               out.print("\tHost Name : ");
               dbDetails.put("HOST", in.readLine());
               out.print("\tInstance Name : ");
               dbDetails.put("INSTANCE_NAME", in.readLine().toUpperCase());
               out.print("\tPort : ");
               dbDetails.put("PORT", in.readLine());
               out.print("\tDatabase Name : ");
               dbDetails.put("DB_NAME", in.readLine());
               out.println("\nSQL Authentication type");
               out.println("\t 1) Windows Authentication");
               out.println("\t 2) SQL Server Authentication");
               out.print("\t\tGo to [1/2] : ");
               authType = in.readLine();
               if (authType != null) {
                  authType = authType.trim();
               }

               if ("1".equals(authType)) {
                  dbDetails.put("IS_WIN_AUTH", "true");
                  out.print("\tDomain Name : ");
                  dbDetails.put("DOMAIN", in.readLine().trim());
               }

               out.print("\tUser Name : ");
               dbDetails.put("USERNAME", in.readLine());
               out.print("\tPassword : ");
               char[] consolePassword = console.readPassword();
               dbDetails.put("PASSWORD", String.valueOf(consolePassword));
               out.println("\t 1) SSL connection");
               out.println("\t 2) Skip");
               out.print("\t\tGo to [1/2] : ");
               authType = in.readLine();
               if (authType != null) {
                  authType = authType.trim();
               }

               if ("1".equals(authType)) {
                  System.setProperty("isSSLConnection", String.valueOf(true));
               } else {
                  System.setProperty("isSSLConnection", String.valueOf(false));
               }
            } else if ("mysql".equals(dbDetails.getProperty("DESTINATION_DB"))) {
               out.println("Configuration of MySql DataBase\n");
               out.print("\tHost Name : ");
               dbDetails.put("HOST", in.readLine());
               out.print("\tPort : ");
               dbDetails.put("PORT", in.readLine());
               out.print("\tDatabase Name : ");
               dbDetails.put("DB_NAME", in.readLine());
               out.print("\tUser Name : ");
               dbDetails.put("USERNAME", in.readLine());
               out.print("\tPassword : ");
               char[] consolePasswordx = console.readPassword();
               dbDetails.put("PASSWORD", String.valueOf(consolePasswordx));
            } else if ("bundledPostgres".equals(dbDetails.getProperty("DESTINATION_DB"))) {
               dbDetails.put("IS_BUNDLED", "true");
               String status = ChangeDBServer.checkAndDownloadPgsqlFolder(Boolean.parseBoolean((String)dbDetails.get("IS_BUNDLED")));
               if (!"true".equals(status)) {
                  out.println("----------------------------");
                  out.println("WARNING: " + status);
                  out.println("----------------------------");
                  return;
               }

               JSONObject bundleProp = ChangeDBHandler.getBundledDBProperties();
               dbDetails.put("HOST", bundleProp.getString("host"));
               dbDetails.put("PORT", bundleProp.getString("port"));
               dbDetails.put("USERNAME", bundleProp.getString("username"));
               dbDetails.put("PASSWORD", bundleProp.getString("password"));
               dbDetails.put("DB_NAME", bundleProp.getString("dbname").toLowerCase());
               superUserPassword = bundleProp.getString("superuser_pass");
               out.println("Configuration of Bundled Postgres DataBase\n");
               out.println("\tHost Name : localhost");
               out.print("\tPort (default " + dbDetails.getProperty("PORT") + "): ");
               String port = in.readLine();
               if (!StrUtil.isNullOrEmpty(port)) {
                  dbDetails.put("PORT", port);
                  ChangeDBHandler.updateBundledDBSettings("port", dbDetails.getProperty("PORT"));
               }

               ChangeDBHandler.executeBundledDBScriptFile("StartBundledDB" + (isWindows ? ".bat" : ".sh"), false);
               if (DBUtil.isBuiltInDB()) {
                  URI connectionURI = ChangeDBHandler.getDBUrlProperties("url");
                  if (Integer.toString(connectionURI.getPort()).equals(dbDetails.getProperty("PORT"))) {
                     out.println("----------------------------");
                     out.println("Existing port is in use, kindly use different port");
                     out.println("----------------------------");
                     return;
                  }
               }

               String dbUrl = ChangeDBServer.getConnectionURL("postgres", dbDetails.getProperty("HOST"), dbDetails.getProperty("PORT"), false, null, null);
               String running = ChangeDBServer.isDBServerRunning(
                  Boolean.parseBoolean((String)dbDetails.get("IS_BUNDLED")) ? "postgres" : dbDetails.getProperty("DESTINATION_DB"),
                  dbDetails.getProperty("HOST"),
                  dbDetails.getProperty("PORT"),
                  Boolean.parseBoolean((String)dbDetails.get("IS_WIN_AUTH")),
                  dbDetails.getProperty("DOMAIN"),
                  "postgres",
                  superUserPassword,
                  dbDetails.getProperty("INSTANCE_NAME")
               );
               if (!"yes".equals(running)) {
                  if (running.indexOf("Invalid username or password") == -1) {
                     out.println("----------------------------");
                     out.println("WARNING: " + running.replaceAll("<br>", "\n\t"));
                     out.println("----------------------------");
                     return;
                  }

                  out.print("\tSuper user password : ");
                  char[] consolePasswordx = console.readPassword();
                  superUserPassword = String.valueOf(consolePasswordx);
                  if (!ChangeDBServer.checkDBPassword(dbUrl, "postgres", superUserPassword)) {
                     out.println("----------------------------");
                     out.println("Invalid super user password");
                     out.println("----------------------------");
                     return;
                  }

                  ChangeDBHandler.updateBundledDBSettings("superuser_pass", superUserPassword);
               }

               if (bundleProp.getBoolean("changePassword") && ChangeDBServer.checkExistingUser(dbUrl, "postgres", superUserPassword)) {
                  ChangeDBServer.changePostgresPassword(dbUrl, "postgres", superUserPassword, dbDetails.getProperty("USERNAME"));
                  dbDetails.put("PASSWORD", bundleProp.getString("password"));
               }

               try {
                  ChangeDBServer.createPostgresUser(dbUrl, "postgres", superUserPassword, dbDetails.getProperty("USERNAME"), dbDetails.getProperty("PASSWORD"));
                  ChangeDBServer.dropExistingDB(dbUrl, dbDetails.getProperty("USERNAME"), dbDetails.getProperty("PASSWORD"));
               } catch (Exception var20) {
                  out.println(var20.getMessage());
                  logger.log(Level.SEVERE, var20.getMessage(), (Throwable)var20);
                  ChangeDBMigrationAlert.GUIMessagePrompt("ads.system.changedb.pgsql_bundle_preconfig_fail", ChangeDBMigrationAlert.getGUITitle(), true);
                  ChangeDBHandler.executeBundledDBScriptFile("StopBundledDB" + (isWindows ? ".bat" : ".sh"), true);
                  System.exit(0);
               }
            } else {
               String statusx = ChangeDBServer.checkAndDownloadPgsqlFolder(Boolean.parseBoolean((String)dbDetails.get("IS_BUNDLED")));
               if (!"true".equals(statusx)) {
                  out.println("----------------------------");
                  out.println("WARNING: " + statusx);
                  out.println("----------------------------");
                  return;
               }

               out.println("Configuration of Postgres DataBase\n");
               out.print("\tHost Name : ");
               dbDetails.put("HOST", in.readLine());
               out.print("\tPort : ");
               dbDetails.put("PORT", in.readLine());
               out.print("\tDatabase Name : ");
               dbDetails.put("DB_NAME", in.readLine().toLowerCase());
               out.print("\tUser Name : ");
               dbDetails.put("USERNAME", in.readLine());
               out.print("\tPassword : ");
               char[] consolePasswordx = console.readPassword();
               dbDetails.put("PASSWORD", String.valueOf(consolePasswordx));
            }

            if (!allowToConfigureExistingDB) {
               out.println("\nMigration options:");
               out.println("\t 1) Migrate with data");
               out.println("\t 2) Migrate without data");
               out.print("\t\tGo to [1/2] : ");
               migrateType = in.readLine();
               if (migrateType != null) {
                  migrateType = migrateType.trim();
               }
            }

            out.println("Going to check & start DB Server");
            String runningx = ChangeDBServer.isDBServerRunning(
               Boolean.parseBoolean((String)dbDetails.get("IS_BUNDLED")) ? "postgres" : dbDetails.getProperty("DESTINATION_DB"),
               dbDetails.getProperty("HOST"),
               dbDetails.getProperty("PORT"),
               Boolean.parseBoolean((String)dbDetails.get("IS_WIN_AUTH")),
               dbDetails.getProperty("DOMAIN"),
               dbDetails.getProperty("USERNAME"),
               dbDetails.getProperty("PASSWORD"),
               dbDetails.getProperty("INSTANCE_NAME")
            );
            if (!"yes".equals(runningx)) {
               out.println("");
               out.println("DB Server status : [ Not Available ]");
               out.println("----------------------------");
               out.println("WARNING: " + runningx.replaceAll("<br>", "\n\t"));
               out.println("----------------------------");
               return;
            }

            out.println("");
            out.println("DB Server status : [ Available ]");
            if (!ChangeDBHandler.versionCheck(
               dbDetails.getProperty("DESTINATION_DB"),
               dbDetails.getProperty("HOST"),
               dbDetails.getProperty("PORT"),
               Boolean.parseBoolean((String)dbDetails.get("IS_WIN_AUTH")),
               dbDetails.getProperty("USERNAME"),
               dbDetails.getProperty("PASSWORD")
            )) {
               out.println("----------------------------");
               out.println(
                  "WARNING: "
                     + MessageFormat.format(
                        "This version of {0} is not supported. Kindly check the {1} help document.",
                        dbDetails.getProperty("DESTINATION_DB"),
                        CommonUtil.getProductName()
                     )
               );
               out.println("----------------------------");
               return;
            }

            logger.info("Setting up " + dbDetails.getProperty("DESTINATION_DB") + " Server");
            if (allowToConfigureExistingDB) {
               out.println("------Checking Database------");
            } else {
               out.println("------Creating Database------");
            }

            out.println("------------------------------");
            String alert = ChangeDBServer.createDB(
               dbDetails.getProperty("DESTINATION_DB"),
               dbDetails.getProperty("HOST"),
               dbDetails.getProperty("PORT"),
               dbDetails.getProperty("DB_NAME"),
               Boolean.parseBoolean((String)dbDetails.get("IS_WIN_AUTH")),
               dbDetails.getProperty("DOMAIN"),
               dbDetails.getProperty("USERNAME"),
               dbDetails.getProperty("PASSWORD"),
               dbDetails.getProperty("INSTANCE_NAME")
            );
            if (alert.toLowerCase().indexOf("database") != -1 && alert.indexOf("already exist") != -1) {
               if (!allowToConfigureExistingDB) {
                  out.println("WARNING: " + MessageFormat.format("Database {0} already exists, Please give a different name", dbDetails.getProperty("DB_NAME")));
                  return;
               }

               out.println(MessageFormat.format("Database {0} exists", dbDetails.getProperty("DB_NAME")));
            } else {
               out.println("Database successfully created!");
               logger.info(dbDetails.getProperty("DESTINATION_DB").toUpperCase() + " Sever configuration is added successfully.");
            }

            out.println("------------------------------");
            if (!StartupUtil.isFirstTimeStartup()) {
               if (!CommonUtil.getProductParamBooleanValue(CommonUtil.getProductId(), "SKIP_MIGRATION_BACKUP")) {
                  out.println("Backup initiated...");
                  ChangeDBHandler.backupDB();
                  ChangeDBHandler.backupFiles();
                  out.println("Backup completed.");
               }
            } else {
               out.println("Product has not started so DB backup skipped.");
            }

            if ("2".equals(migrateType) || allowToConfigureExistingDB) {
               dbDetails.put("MIGRATE_DATA", "false");
            }

            ChangeDBMigrationAlert.setMigrationProperties("Migration", "Started");
            if (Boolean.parseBoolean((String)dbDetails.get("MIGRATE_DATA"))) {
               setShutdownHook();
               updateDBProperties();
               String[] args = new String[]{serverDir, JSONUtil.getJSONString(dbDetails)};
               ChangeDBServer.main(args);
            } else {
               out.println("Configuring the database");
               updateDBProperties();
               ChangeDBServer.updateDBConfigFile(dbDetails);
               ChangeDBServer.createReInitializeFile();
               ChangeDBMigrationAlert.setMigrationProperties("Migration", "Success");
               File restoreStarted = new File(serverDir + File.separator + "bin" + File.separator + "restore_started");
               if (restoreStarted.exists() && restoreStarted.delete()) {
                  out.println("\nrestore_started file removed successfully");
               }

               out.println("\nConfiguration completed");
            }

            migrationCompleted = true;
            String statusx = "Please restart the product for the changes to take effect.";
            if (Boolean.parseBoolean((String)dbDetails.get("MIGRATE_DATA"))) {
               if (ChangeDBMigrationAlert.getMigrationProperties("Migration").equals("Success")) {
                  statusx = "Migration completed. Please wait for the product to start.";
               } else {
                  statusx = "Migration failed. Please contact the support team. Email: " + rb.getString("ads.common.text.email");
               }
            }

            out.println("----------------------------");
            out.println(statusx);
            out.println("----------------------------");
         } catch (Exception var21) {
            logger.log(Level.WARNING, "Exception while migrating db in console: ", (Throwable)var21);
         }
      } finally {
         if (Boolean.parseBoolean((String)dbDetails.get("IS_BUNDLED")) && !migrationCompleted) {
            ChangeDBHandler.executeBundledDBScriptFile("StopBundledDB" + (isWindows ? ".bat" : ".sh"), false);
         }
      }
   }

   public static void updateDBProperties() {
      dbDetails.put("DESTINATION_DB", Boolean.parseBoolean((String)dbDetails.get("IS_BUNDLED")) ? "postgres" : dbDetails.getProperty("DESTINATION_DB"));
      Boolean isBundledDBMigration = Boolean.parseBoolean(dbDetails.getProperty("IS_BUNDLED"));
      Boolean isSuperUserPasswordRequired = ChangeDBMigrationAlert.isSuperPassRequired() || !Boolean.parseBoolean(dbDetails.getProperty("MIGRATE_DATA"));
      if (!isBundledDBMigration || !isSuperUserPasswordRequired && !CommonUtil.isFIPSModeEnabled()) {
         dbDetails.put("IS_SUPERPASS_REQUIRED", "false");
      } else {
         dbDetails.put("IS_SUPERPASS_REQUIRED", "true");
         dbDetails.put("SUPERUSER_PASS", superUserPassword);
      }
   }

   protected static boolean isAllowToConfigureExistingDB() {
      return allowToConfigureExistingDB;
   }

   protected static boolean isConsole() {
      return isConsole;
   }
}
