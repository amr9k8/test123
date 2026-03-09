package com.manageengine.ads.fw.db.changedb;

import com.adventnet.db.adapter.mssql.MssqlDBAdapter;
import com.adventnet.db.adapter.postgres.PostgresDBAdapter;
import com.adventnet.db.migration.util.DBMigrationUtil;
import com.adventnet.mfw.StopDB;
import com.adventnet.mfw.logging.LoggerUtil;
import com.adventnet.persistence.ConfigurationParser;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.tools.prevalent.LUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.FileUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import com.manageengine.ads.fw.db.backup.BackupDBUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.onpremise.util.ProcessUtil;
import com.manageengine.ads.fw.onpremise.util.SevenZipUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.MickeyLiteUtil;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.ads.fw.util.XMLHandler;
import com.zoho.framework.utils.crypto.CryptoUtil;
import com.zoho.framework.utils.crypto.EnDecryptUtil;
import com.zoho.mickey.tools.postgres.CreatePostgresDBUser;
import com.zoho.net.handshake.HandShakeClient;
import com.zoho.net.handshake.HandShakeUtil;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.lang.management.ManagementFactory;
import java.net.URI;
import java.net.URL;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.io.FileUtils;
import org.json.JSONObject;
import org.tanukisoftware.wrapper.WrapperManager;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

public class ChangeDBServer {
   private String separator;
   private PrintWriter log;
   private static ADSResourceBundle rb = null;
   private static String alertTitle = null;
   private static final Logger LOGGER = Logger.getLogger(ChangeDBServer.class.getName());
   private static String osName = System.getProperty("os.name");
   private static boolean isWindows = osName.toUpperCase().contains("WINDOWS");
   private static boolean isPostgresUserPasswordChanged = false;
   private static boolean isBundled = false;
   private static boolean isMssqlCustomMasterKeyPwdUpdated = false;
   private static ChangeDBImpl changeDBProductHandler = null;
   private static String oldMasterKeyPwd = null;

   public ChangeDBServer() {
      this.separator = File.separator;
      this.log = null;
   }

   public static void main(String[] args) throws Exception {
      if (args[0] != null && args[0].equals("migrateOffline")) {
         migrateOffline(Arrays.asList(args));
      } else {
         boolean status = true;
         String port = "";
         BufferedReader reader = null;
         InputStream error = null;

         try {
            boolean migrate = true;
            System.setProperty("server.home", args[0]);
            ChangeDBMigrationAlert.setMigrationProperties("MigrationPID", ManagementFactory.getRuntimeMXBean().getName().split("@")[0]);
            rb = I18N.getSystemInstance().getSystemBundle();
            alertTitle = System.getProperty("product.name") + " - " + rb.getString("ads.system.changedb.changedb_error");
            LoggerUtil.initLog("ChangeDB");
            LOGGER.info("Server home..... " + System.getProperty("server.home"));
            LOGGER.info("library path..... " + System.getProperty("java.library.path"));
            if (args.length >= 2 && args[1] != null && args[1].equalsIgnoreCase("false")) {
               migrate = false;
            }

            int dbPropArg = 1;
            if (args.length == 3 && migrate) {
               dbPropArg = 2;
            }

            Properties destProps = JSONUtil.getProperties(new JSONObject(args[dbPropArg]));
            isBundled = Boolean.parseBoolean((String)destProps.get("IS_BUNDLED"));
            port = (String)destProps.get("PORT");
            if (args.length != 1 && !migrate) {
               updateDBConfigFile(destProps);
            } else {
               XMLHandler xml = new XMLHandler("server.xml");
               JSONObject conSettings = xml.getConnectionSettings();
               int prodPort = Integer.valueOf(conSettings.optString("HTTP", conSettings.getString("HTTPS")));
               LOGGER.info("Product port : " + prodPort);
               HandShakeClient handShakeClient = HandShakeUtil.getHandShakeClient("localhost", prodPort);

               while (handShakeClient != null) {
                  handShakeClient = HandShakeUtil.getHandShakeClient("localhost", prodPort);
                  LOGGER.info("waiting for handshake...");
                  Thread.sleep(2000L);
               }

               LOGGER.info("Migration starting..... ");
               DBMigrationUtil.migrateTables((String)destProps.get("DESTINATION_DB"), getUpdatedDBParams(destProps));
               LOGGER.info("Migration over.... ");
               File lock = new File(".lock");
               if (lock.exists()) {
                  lock.delete();
               }

               LOGGER.info("Updating config files.... ");
               if (DBUtil.isBuiltInDB() && "postgres".equals(CommonUtil.getDBServerName())) {
                  URI connectionURI = ChangeDBHandler.getDBUrlProperties("url");
                  ProcessUtil.executeAdsfScriptFile("StopBundledDB" + (isWindows ? ".bat" : ".sh"), Integer.toString(connectionURI.getPort()), true);
               }

               updateDBConfigFile(destProps);
               if (isBundled) {
                  ProcessUtil.executeAdsfScriptFile("StopBundledDB" + (isWindows ? ".bat" : ".sh"), port, true);
               }

               ChangeDBMigrationAlert.setMigrationProperties("Migration", "Success");
               LOGGER.info("Starting product.... ");
               String serverHome = System.getProperty("server.home");
               Properties prop = getProperties(serverHome + File.separator + "conf" + File.separator + "wrapper.conf");
               String wrapperPath = serverHome
                  + ObjectFactory.getServiceProperty("ads.wrapper.path", File.separator + "conf" + File.separator + "wrapper.conf");
               String serviceName = ObjectFactory.getServiceProperty("ads.onprem.service.name", prop.get("wrapper.ntservice.name").toString());
               String[] productWrapperCommand;
               String[] serviceQuery;
               String[] productServiceCommand;
               if (isWindows) {
                  productServiceCommand = new String[]{serverHome + File.separator + "bin" + File.separator + "wrapper.exe", "-t", wrapperPath};
                  productWrapperCommand = new String[]{serverHome + File.separator + "bin" + File.separator + "wrapper.exe", wrapperPath};
                  serviceQuery = new String[]{"sc", "query", "\"" + serviceName + "\""};
               } else {
                  productServiceCommand = new String[]{"service", serviceName, "start"};
                  productWrapperCommand = new String[]{serverHome + File.separator + "bin" + File.separator + "wrapper", wrapperPath, "wrapper.daemonize=TRUE"};
                  serviceQuery = new String[]{"service", serviceName, "status"};
               }

               Process process = Runtime.getRuntime().exec(serviceQuery);
               error = process.getInputStream();
               reader = new BufferedReader(new InputStreamReader(error));
               StringBuilder out = new StringBuilder();

               String line;
               while ((line = reader.readLine()) != null) {
                  out.append(line);
               }

               LOGGER.info("Service detatils:" + out.toString());
               if (isWindows && out.toString().contains("FAILED 1060") || out.toString().isEmpty()) {
                  productServiceCommand = productWrapperCommand;
               }

               process = Runtime.getRuntime().exec(productServiceCommand);
               error = process.getInputStream();

               for (int i = 0; i < error.available(); i++) {
                  LOGGER.log(Level.SEVERE, "" + error.read());
               }

               LOGGER.info("Is service : " + WrapperManager.isLaunchedAsService());
               LOGGER.info("Product started.... ");
            }
         } catch (Throwable var27) {
            LOGGER.log(Level.SEVERE, "Exception occurred", var27);
            status = false;
            ChangeDBMigrationAlert.setMigrationProperties("Migration", "Failed");
            if (isBundled) {
               ProcessUtil.executeAdsfScriptFile("StopBundledDB" + (isWindows ? ".bat" : ".sh"), port, true);
            }

            if ("mysql".equals(CommonUtil.getDBServerName())) {
               StopDB.stopDBServer();
            }

            if ("postgres".equals(CommonUtil.getDBServerName()) && DBUtil.isBuiltInDB()) {
               PersistenceInitializer.stopDB();
            }

            if (oldMasterKeyPwd != null) {
               updateMasterKeyPwd(oldMasterKeyPwd);
            }
         } finally {
            if (reader != null) {
               reader.close();
            }

            if (error != null) {
               error.close();
            }

            ChangeDBHandler.stopDBMigration("DBMigrationLoadingGUIPID");
            if (!ChangeDBServerConsoleGUI.isConsole()) {
               if (status) {
                  ChangeDBMigrationAlert.GUIMessagePrompt(rb.getString("ads.system.changedb.alert_migration_success"), alertTitle, false);
               } else {
                  ChangeDBMigrationAlert.GUIMessagePrompt(
                     MessageFormat.format(rb.getString("ads.system.changedb.alert_migration_failed"), rb.getString("ads.common.text.email")), alertTitle, true
                  );
               }

               (new Thread() {
                  @Override
                  public void run() {
                     Runtime.getRuntime().exit(0);
                  }
               }).start();
            }
         }
      }
   }

   public static void migrateOffline(List<String> args) {
      try {
         String classPath = args.get(1);
         boolean isMigrateEnabled = Boolean.parseBoolean(args.get(2));
         String productHome = System.getProperty("server.home");
         String command = "java -cp \""
            + classPath
            + "\" -Djava.library.path=\""
            + productHome
            + File.separator
            + "lib"
            + File.separator
            + "native\"  -Djava.util.logging.manager=\"org.apache.juli.ClassLoaderLogManager\" -Duser.language=\"en\" -Dfile.encoding=\"utf8\" com.manageengine.ads.fw.db.changedb.ChangeDBServer \"..\"";
         if (!isMigrateEnabled) {
            command = command + " \"false\"";
         }

         if (args.size() == 4) {
            String encoded = args.get(3).replace("\"", "\\\"");
            command = command + " \"" + encoded + "\"";
         }

         Process var7 = Runtime.getRuntime().exec(command);
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static Properties getUpdatedDBParams(Properties destDBProps) throws Exception {
      Properties updatedDBConfig = new Properties();
      String connectionUrl = null;
      String driverName = null;
      String userName = (String)destDBProps.get("USERNAME");
      String passWord = (String)destDBProps.get("PASSWORD");
      String domain = (String)destDBProps.get("DOMAIN");
      String dbAdapter = null;
      String sqlGenerator = null;
      String host = (String)destDBProps.get("HOST");
      String port = (String)destDBProps.get("PORT");
      String destDB = (String)destDBProps.get("DESTINATION_DB");
      String dbName = (String)destDBProps.get("DB_NAME");
      String superUserPass = (String)destDBProps.get("SUPERUSER_PASS");
      Boolean isWinAuthType = Boolean.parseBoolean((String)destDBProps.get("IS_WIN_AUTH"));
      Properties defaultDBProps = getProperties(System.getProperty("server.home") + "/conf/DefaultDBProps.properties");
      Boolean status = Boolean.parseBoolean((String)destDBProps.get("MIGRATE_DATA"));
      Boolean isSuperpassRequired = Boolean.parseBoolean((String)destDBProps.get("IS_SUPERPASS_REQUIRED"));
      Boolean isBundled = Boolean.parseBoolean((String)destDBProps.get("IS_BUNDLED"));
      passWord = ChangeDBHandler.getEncryptedPassword(passWord);
      if ("mysql".equals(destDB)) {
         updatedDBConfig.setProperty("username", userName);
         connectionUrl = "jdbc:mysql://" + host + ":" + port + "/" + dbName + "?useUnicode=true&characterEncoding=UTF-8";
         driverName = defaultDBProps.getProperty("mysql_drivername");
         dbAdapter = defaultDBProps.getProperty("mysql_dbadapter");
         sqlGenerator = defaultDBProps.getProperty("mysql_sqlgenerator");
         if (passWord != null && !"".equals(passWord)) {
            updatedDBConfig.setProperty("password", passWord);
         }
      } else if ("mssql".equals(destDB)) {
         HashMap<String, Object> dbSettings = new HashMap<>();
         dbSettings.put("serverName", host);
         dbSettings.put("port", port);
         dbSettings.put("databaseName", dbName);
         dbSettings.put("isWinAuth", isWinAuthType);
         dbSettings.put("domain", domain);
         connectionUrl = getMssqlConnectionUrl(dbSettings);
         if (userName != null && !userName.equals("")) {
            updatedDBConfig.setProperty("username", userName);
         }

         if (passWord != null && !"".equals(passWord)) {
            updatedDBConfig.setProperty("password", passWord);
         }

         driverName = defaultDBProps.getProperty("mssql_drivername");
         dbAdapter = defaultDBProps.getProperty("mssql_dbadapter");
         sqlGenerator = defaultDBProps.getProperty("mssql_sqlgenerator");
         updatedDBConfig.setProperty("exceptionsorterclassname", defaultDBProps.getProperty("mssql_exceptionsorterclassname"));
         String isCustomMasterKeyPasswdLengthProvided = ObjectFactory.getServiceProperty("ads.changedb.custom_masterkey_password_length");
         if (isCustomMasterKeyPasswdLengthProvided != null && !isMssqlCustomMasterKeyPwdUpdated) {
            int passwordLength = Integer.parseInt(isCustomMasterKeyPasswdLengthProvided);
            PersistenceInitializer.loadPersistenceConfigurations();
            Properties propVal = PersistenceInitializer.getConfigurationProps("mssql");
            if (propVal.getProperty("masterkey.password") != null) {
               String generatedMasterKeyPasswd = getMasterKeyPwd(passwordLength);
               updatedDBConfig.setProperty("masterkey.password", generatedMasterKeyPasswd);
               updateMasterKeyPwd(generatedMasterKeyPasswd);
               oldMasterKeyPwd = propVal.getProperty("masterkey.password");
               isMssqlCustomMasterKeyPwdUpdated = true;
            }
         }
      } else if ("postgres".equals(destDB)) {
         connectionUrl = "jdbc:postgresql://" + host + ":" + port + "/" + dbName + "?useUnicode=true&characterEncoding=UTF-8";
         updatedDBConfig.setProperty("username", userName);
         if (passWord != null && !"".equals(passWord)) {
            updatedDBConfig.setProperty("password", passWord);
         }

         driverName = defaultDBProps.getProperty("pgsql_drivername");
         dbAdapter = defaultDBProps.getProperty("pgsql_dbadapter");
         sqlGenerator = defaultDBProps.getProperty("pgsql_sqlgenerator");
         updatedDBConfig.setProperty("exceptionsorterclassname", defaultDBProps.getProperty("pgsql_exceptionsorterclassname"));
      }

      updatedDBConfig.setProperty("minsize", "1");
      updatedDBConfig.setProperty("maxsize", "20");
      updatedDBConfig.setProperty("transaction_isolation", "TRANSACTION_READ_COMMITTED");
      updatedDBConfig.setProperty("url", connectionUrl);
      updatedDBConfig.setProperty("drivername", driverName);
      updatedDBConfig.setProperty("dbadapter", dbAdapter);
      updatedDBConfig.setProperty("sqlgenerator", sqlGenerator);
      if (isBundled && !status || isBundled && isSuperpassRequired) {
         superUserPass = ChangeDBHandler.getEncryptedPassword(superUserPass);
         updatedDBConfig.setProperty("superuser_pass", superUserPass);
      }

      return updatedDBConfig;
   }

   private static String getMasterKeyPwd(int passwordLength) {
      String matrix = "ABCDEFGHIJKLM$#%NOPQRSTUVWXYZ$#%0123456789$#%abcdefghijklmn$#%opqrstuvwxyz$#%0123456789$#%";
      return StringUtil.generateUniqueCode(passwordLength, matrix, StringUtil.SecureRandomDRBGType.HASH_DRBG);
   }

   private static void updateMasterKeyPwd(String password) throws Exception {
      int cryptAlgo = EnDecryptUtil.getIntValueForAlgorithm(PersistenceInitializer.getConfigurationValue("cryptAlgo"));
      HashMap<String, Properties> encryptedSqlMap = new HashMap<>();
      Properties encryptedSqlProps = new Properties();
      encryptedSqlProps.put("masterkey.password", CryptoUtil.encrypt(password, cryptAlgo));
      encryptedSqlMap.put("mssql", encryptedSqlProps);
      ConfigurationParser.writeExtendedPersistenceConfFile(null, encryptedSqlMap, null, null);
   }

   static String isDBExists(
      String stype, String server, String port, String dbName, boolean isWinAuthType, String domain, String user, String pword, String instanceName
   ) throws Exception {
      String conUrl = getConnectionURL(stype, server, port, isWinAuthType, domain, instanceName);
      String query = null;
      if ("mssql".equalsIgnoreCase(stype)) {
         query = "SELECT * FROM master.dbo.sysdatabases WHERE name =?";
      } else if ("postgres".equalsIgnoreCase(stype)) {
         query = "SELECT * from pg_database WHERE datname=?;";
      }

      String dbUrl = null;
      Connection conn = null;
      PreparedStatement stmt = null;
      ResultSet rstSet = null;
      String message = "true";

      try {
         conn = DriverManager.getConnection(conUrl, user, pword);
         stmt = conn.prepareStatement(query);
         stmt.setString(1, dbName);
         rstSet = stmt.executeQuery();
         message = rstSet.next() ? "true" : "false";
      } catch (Exception var33) {
         message = var33.getMessage();
      } finally {
         try {
            if (conn != null && !conn.isClosed()) {
               conn.close();
            }
         } catch (Exception var32) {
            var32.printStackTrace();
         }

         try {
            if (stmt != null) {
               stmt.close();
            }
         } catch (Exception var31) {
            var31.printStackTrace();
         }

         try {
            if (rstSet != null) {
               rstSet.close();
            }
         } catch (Exception var30) {
            var30.printStackTrace();
         }
      }

      return message;
   }

   static String createDB(
      String stype, String server, String port, String dbName, boolean isWinAuthType, String domain, String user, String pword, String instanceName
   ) throws Exception {
      String conUrl = getConnectionURL(stype, server, port, isWinAuthType, domain, instanceName);
      return dbName.matches("^[a-zA-Z0-9_]*$") ? executeQuery(conUrl, user, pword, "create database " + dbName, isWinAuthType) : "syntax";
   }

   protected static void dropExistingDB(String conUrl, String user, String pword) throws Exception {
      Connection conn = null;
      PreparedStatement stmt = null;
      ResultSet rst = null;

      try {
         conn = DriverManager.getConnection(conUrl, user, pword);
         String dbName = ChangeDBHandler.getBundledDBProperties().get("dbname").toString();
         String whiteList = dbName.replaceAll("[A-Za-z0-9-_]", "");
         if (!whiteList.equals("")) {
            throw new Exception("invalid Database Name while whitelisting");
         }

         if (dbName != null && !dbName.equals("postgres")) {
            String query = "DROP DATABASE IF EXISTS " + dbName + ";";
            stmt = conn.prepareStatement(query);
            stmt.executeUpdate();
         }
      } catch (SQLException var26) {
         throw new SQLException(var26);
      } catch (Exception var27) {
         LOGGER.log(Level.SEVERE, var27.getMessage(), (Throwable)var27);
      } finally {
         try {
            if (conn != null && !conn.isClosed()) {
               conn.close();
            }
         } catch (Exception var25) {
            LOGGER.log(Level.SEVERE, var25.getMessage(), (Throwable)var25);
         }

         try {
            if (stmt != null) {
               stmt.close();
            }
         } catch (Exception var24) {
            LOGGER.log(Level.SEVERE, var24.getMessage(), (Throwable)var24);
         }

         try {
            if (rst != null) {
               rst.close();
            }
         } catch (Exception var23) {
            LOGGER.log(Level.SEVERE, var23.getMessage(), (Throwable)var23);
         }
      }
   }

   private static String getDBParam(String columnName, ArrayList paramList) {
      String fetchedDBParam = null;

      try {
         JSONObject prop = ChangeDBHandler.getBundledDBProperties();
         String dbValue = prop.get(columnName).toString();

         for (int j = paramList.size() - 1; j >= 0; j--) {
            if (paramList.contains(dbValue)) {
               fetchedDBParam = dbValue;
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }

      return fetchedDBParam;
   }

   protected static boolean checkExistingUser(String conUrl, String superUser, String superPass) throws Exception {
      boolean status = false;
      Connection conn = null;
      Statement stmt = null;
      ResultSet rst = null;
      ArrayList<String> userList = new ArrayList<>();
      String userNames = null;

      try {
         conn = DriverManager.getConnection(conUrl, superUser, superPass);
         stmt = conn.createStatement();
         rst = stmt.executeQuery("SELECT usename FROM pg_catalog.pg_user;");

         while (rst.next()) {
            userNames = rst.getString("usename");
            userList.add(userNames);
         }

         if (getDBParam("username", userList) != null) {
            status = true;
         }
      } catch (SQLException var27) {
         throw new SQLException(var27);
      } catch (Exception var28) {
         LOGGER.log(Level.SEVERE, var28.getMessage(), (Throwable)var28);
      } finally {
         try {
            if (conn != null && !conn.isClosed()) {
               conn.close();
            }
         } catch (Exception var26) {
            LOGGER.log(Level.SEVERE, var26.getMessage(), (Throwable)var26);
         }

         try {
            if (stmt != null) {
               stmt.close();
            }
         } catch (Exception var25) {
            LOGGER.log(Level.SEVERE, var25.getMessage(), (Throwable)var25);
         }

         try {
            if (rst != null) {
               rst.close();
            }
         } catch (Exception var24) {
            LOGGER.log(Level.SEVERE, var24.getMessage(), (Throwable)var24);
         }
      }

      return status;
   }

   protected static boolean checkDBPassword(String url, String superUser, String superPass) {
      Connection connection = null;
      boolean isSuperPassword = false;

      try {
         if (!isSuperPassword) {
            connection = DriverManager.getConnection(url, superUser, superPass);
            isSuperPassword = true;
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, var14.getMessage(), (Throwable)var14);
      } finally {
         try {
            if (connection != null && !connection.isClosed()) {
               connection.close();
            }
         } catch (Exception var13) {
            LOGGER.log(Level.SEVERE, var13.getMessage(), (Throwable)var13);
         }
      }

      return isSuperPassword;
   }

   protected static String checkAndDownloadPgsqlFolder(boolean isBundledDB) {
      String status = "true";

      try {
         rb = I18N.getSystemInstance().getSystemBundle();
         String dbHome = System.getProperty("db.home").replace("mysql", "pgsql");
         String autoDownload = ObjectFactory.getServiceProperty("ads.changedb.pgsql_bundle_link", "false");
         File file = new File(dbHome);
         if (!file.exists()) {
            LOGGER.log(Level.WARNING, status);
            file.mkdir();
            String bundleStatus = downloadBundledPgsql(autoDownload);
            if ("false".equals(autoDownload)) {
               status = MessageFormat.format(rb.getString("ads.system.changedb.required_files_missing"), rb.getString("ads.common.text.email"));
            } else if (!"true".equals(bundleStatus)) {
               status = bundleStatus;
            }
         }

         boolean binFolder = false;
         boolean libFolder = false;
         boolean dataFolder = false;

         for (String folder : file.list()) {
            if ("bin".equals(folder)) {
               binFolder = true;
            }

            if ("data".equals(folder)) {
               dataFolder = true;
            }

            if ("lib".equals(folder)) {
               libFolder = true;
            }
         }

         if (isBundledDB) {
            if (binFolder || dataFolder || libFolder) {
               if (!ChangeDBHandler.isValidBundledDBVersion(ObjectFactory.getServiceProperty("ads.changedb.pgsql_max_version", "10.16"), dbHome)) {
                  LOGGER.log(Level.WARNING, "Bundled pgsql version is not correct.");
                  if ("false".equals(autoDownload)) {
                     status = MessageFormat.format(rb.getString("ads.system.changedb.wrong_bundled_pgsql_version"), rb.getString("ads.common.text.email"));
                  } else {
                     ChangeDBHandler.executeBundledDBScriptFile("StopBundledDB" + (isWindows ? ".bat" : ".sh"), true);
                     status = checkAccessAndDownloadPgsql(dbHome, autoDownload);
                  }
               }
            } else if ("false".equals(autoDownload)) {
               status = MessageFormat.format(rb.getString("ads.system.changedb.required_files_missing"), rb.getString("ads.common.text.email"));
            } else {
               String bundleStatus = downloadBundledPgsql(autoDownload);
               if (!"true".equals(bundleStatus)) {
                  status = bundleStatus;
               }
            }
         } else if (!binFolder) {
            String bundleStatus = downloadBundledPgsql(autoDownload);
            if (!"true".equals(bundleStatus)) {
               status = rb.getString("ads.system.changedb.pgsql_ext_version_mismatch");
            }
         } else if (!"false".equals(autoDownload)) {
            String pgVersion = ChangeDBHandler.getBundledDBVersion(dbHome);
            String supportedVersion = ObjectFactory.getServiceProperty("ads.changedb.pgsql_max_version", "10.16");
            if (BackupDBUtil.compareMajorVersion(pgVersion, supportedVersion) != 0) {
               ChangeDBHandler.executeBundledDBScriptFile("StopBundledDB" + (isWindows ? ".bat" : ".sh"), true);
               status = checkAccessAndDownloadPgsql(dbHome, autoDownload);
            }
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception occured while checking pgsql folder: ", (Throwable)var12);
      }

      return status;
   }

   protected static String checkAccessAndDownloadPgsql(String dbHome, String autoDownload) throws IOException {
      String status = "true";
      File pgBundle = new File(dbHome);
      File oldPgBundle = new File(dbHome + "_old");
      if (pgBundle.renameTo(oldPgBundle)) {
         String bundleStatus = downloadBundledPgsql(autoDownload);
         if (!"true".equals(bundleStatus)) {
            if (pgBundle.exists()) {
               FileUtils.deleteDirectory(pgBundle);
            }

            oldPgBundle.renameTo(pgBundle);
            status = bundleStatus;
         } else {
            FileUtils.deleteDirectory(oldPgBundle);
         }
      } else {
         status = rb.getString("ads.system.changedb.pgsql_bundle_running");
      }

      return status;
   }

   protected static String downloadBundledPgsql(String status) {
      if (!"false".equals(status)) {
         try {
            String serverHome = System.getProperty("server.home");
            String osBitType = System.getProperty("sun.arch.data.model");
            String osTypePathExt;
            String osType;
            if (isWindows) {
               osType = "windows";
               osTypePathExt = "pgsql_" + osBitType + "_win";
            } else {
               osType = "linux";
               osTypePathExt = "pgsql_" + osBitType + "_lin";
            }

            String osTypePath = osTypePathExt + ".zip";
            String[] dbVersion = ObjectFactory.getServiceProperty("ads.changedb.pgsql_max_version", "10.16").split("\\.");
            status = status
               + "/postgresql_"
               + dbVersion[0]
               + "/POSTGRESQL_"
               + dbVersion[0]
               + "_"
               + dbVersion[1]
               + "/postgres_trimmed/"
               + osType
               + "/"
               + osBitType
               + "bit/"
               + osTypePath;
            String bundleUrl = status;
            URL url = new URL(status);
            status = rb.getString("ads.system.changedb.network_error")
               + ", "
               + MessageFormat.format(rb.getString("ads.system.changedb.pgsql_bundle_download"), status);
            File file = new File(serverHome + File.separator + osTypePath);
            boolean isdownloadStarted = false;
            if (!file.exists()) {
               LOGGER.log(Level.INFO, "Downloading the pgsql bundle in " + bundleUrl);
               isdownloadStarted = true;
               if (isWindows) {
                  FileUtils.copyURLToFile(url, file, 60000, 120000);
               } else {
                  ProcessBuilder processBuilder = new ProcessBuilder();
                  String[] bundle = new String[]{
                     "wget", "--connect-timeout=60", "--read-timeout=120", "--tries=1", "-P", serverHome, bundleUrl, "--no-check-certificate"
                  };
                  processBuilder.command(bundle);
                  Process process = processBuilder.start();
                  process.waitFor();
               }

               LOGGER.log(Level.INFO, "Bundled postgres zip file downloaded successfully");
            }

            if (!file.exists()) {
               if (isdownloadStarted) {
                  status = MessageFormat.format(rb.getString("ads.system.changedb.network_error"), osTypePath)
                     + ", "
                     + MessageFormat.format(rb.getString("ads.system.changedb.pgsql_bundle_download"), bundleUrl);
               } else {
                  status = MessageFormat.format(rb.getString("ads.system.changedb.file_not_exits"), osTypePath)
                     + ", "
                     + MessageFormat.format(rb.getString("ads.system.changedb.pgsql_bundle_download"), bundleUrl);
               }
            } else if (checkPgBundleHashCode(serverHome + File.separator + osTypePath, osTypePathExt)) {
               String sevenZipExePath = serverHome + File.separator + "tools" + File.separator + "archiver";
               File sevenZipFile = new File(SevenZipUtil.get7zPath(sevenZipExePath));
               if (sevenZipFile.exists()) {
                  SevenZipUtil.unZip(
                     new File(serverHome + File.separator + osTypePath),
                     new File(serverHome),
                     null,
                     null,
                     null,
                     null,
                     serverHome + File.separator + "tools" + File.separator + "archiver"
                  );
                  LOGGER.log(Level.WARNING, "Unzipped the bundled postgres zip file successfully");
                  File pgsqlFolder = new File(serverHome + File.separator + "pgsql");
                  File oldPgsqlFolder = new File(System.getProperty("db.home").replace("mysql", "pgsql"));
                  pgsqlFolder.renameTo(oldPgsqlFolder);
                  if (!isWindows) {
                     String dbHome = System.getProperty("db.home").replace("mysql", "pgsql") + File.separator;
                     List foldersList = new ArrayList();
                     foldersList.add(dbHome + "data");
                     foldersList.add(dbHome + "ext_conf");
                     foldersList.add(dbHome + "tmp");
                     FileUtil.updateLinuxFolderUserPermission("postgres", foldersList);
                  }

                  status = "true";
               } else {
                  LOGGER.log(Level.INFO, "7za file not exists in the product");
                  status = MessageFormat.format(rb.getString("ads.system.changedb.sevenzip_exe_not_exists"), osTypePath, rb.getString("ads.common.text.email"));
               }
            } else {
               LOGGER.log(Level.INFO, "Check sum failed for the file: " + osTypePath);
               status = MessageFormat.format(rb.getString("ads.system.changedb.checksum_error"), rb.getString("ads.common.text.email"));
            }

            file.delete();
         } catch (Exception var17) {
            LOGGER.log(Level.WARNING, "Exception occured while downloading pgsql bundle.", (Throwable)var17);
         }
      } else {
         status = MessageFormat.format(
            rb.getString("ads.system.changedb.alert_different_version_Exception"), ObjectFactory.getServiceProperty("ads.changedb.pgsql_max_version", "10")
         );
      }

      return status;
   }

   protected static boolean checkPgBundleHashCode(String file, String bundleName) {
      boolean status = false;

      try {
         if (changeDBProductHandler == null) {
            String productHandlingClass = ObjectFactory.getServiceProperty("ads.migration.impl.class", "com.manageengine.ads.fw.db.changedb.ChangeDBImpl");
            changeDBProductHandler = (ChangeDBImpl)new WhitelistedReflectionHandler().forName(productHandlingClass, ChangeDBImpl.class.getName()).newInstance();
         }

         HashMap hash = changeDBProductHandler.getPgBundleHashKey();
         if (hash != null) {
            try (FileInputStream zipFile = new FileInputStream(file)) {
               if (hash.get(bundleName).equals(DigestUtils.sha256Hex(zipFile))) {
                  status = true;
               }
            }
         }
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception occured while checking checksum for pgsql bundled zip: ", (Throwable)var17);
      }

      return status;
   }

   protected static void createPostgresUser(String conUrl, String superUser, String superPass, String userName, String pass) {
      try {
         if (!checkExistingUser(conUrl, superUser, superPass)) {
            String mickeyconUrl = conUrl.replace("/postgres", "/temp");
            PostgresDBAdapter adapter = new PostgresDBAdapter();
            Properties props = PersistenceInitializer.getConfigurationProps("postgres");
            props.put("DSName", "RelationalAPI");
            props.put("SQLGeneratorName", props.getProperty("sqlgenerator", "com.zoho.mickey.db.postgres.PostgresSQLModifier"));
            props.put("url", conUrl);
            props.put("username", userName);
            props.put("password", pass);
            adapter.initialize(props);
            CreatePostgresDBUser userCreate = new CreatePostgresDBUser();
            userCreate.createUser(adapter, mickeyconUrl, superUser, superPass, userName, pass, "default");
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, var9.getMessage(), (Throwable)var9);
      }
   }

   protected static void changePostgresPassword(String conUrl, String superUser, String superPass, String userName) throws Exception {
      if (!isPostgresUserPasswordChanged) {
         try {
            String password = PersistenceUtil.generateRandomPassword();
            changePostgresUserPassword(conUrl, superUser, superPass, userName, password);
            ChangeDBHandler.updateBundledDBSettings("password", password);
            isPostgresUserPasswordChanged = true;
         } catch (Exception var5) {
            throw var5;
         }
      }
   }

   protected static void changePostgresUserPassword(String conUrl, String superUser, String superPass, String userName, String password) throws SQLException {
      Connection connection = null;
      Statement stmt = null;

      try {
         connection = DriverManager.getConnection(conUrl, superUser, superPass);
         String query = "ALTER USER " + userName + " WITH ENCRYPTED PASSWORD '" + password + "'";
         stmt = connection.createStatement();
         stmt.executeUpdate(query);
         LOGGER.log(Level.INFO, "Password updated successfully");
      } finally {
         CommonUtil.closeSilently(connection, stmt);
      }
   }

   public static String getActiveDB() throws Exception {
      String stype = "mssql";
      String driverName = getPropertyValue("drivername");
      if (driverName.equals("org.gjt.mm.mysql.Driver")) {
         stype = "mysql";
      } else if (driverName.equals("org.postgresql.Driver")) {
         stype = "postgres";
      }

      return stype;
   }

   public static String getPropertyValue(String key) throws Exception {
      FileInputStream fis = null;
      String dbfile = System.getProperty("server.home") + File.separator + "conf" + File.separator + "database_params.conf";
      if (!new File(dbfile).isFile()) {
         throw new Exception("datasource file not found [" + dbfile + "]");
      } else {
         Properties pro = new Properties();

         try {
            fis = new FileInputStream(new File(dbfile));
            pro.load(fis);
         } catch (Exception var8) {
            var8.printStackTrace();
         } finally {
            if (fis != null) {
               fis.close();
            }
         }

         return pro.getProperty(key);
      }
   }

   public static boolean isWinAuthType() throws Exception {
      String url = getPropertyValue("url");
      return url.contains("integratedSecurity") || url.contains("Integrated Security");
   }

   public static HashMap getDBDetails(String selectedServer) throws Exception {
      HashMap hash = new LinkedHashMap();
      String activeDB = getActiveDB();
      String connectionURL = getPropertyValue("url");
      String userName = getPropertyValue("username");
      String dbName = "";
      String dbServer = "localhost";
      String port = "";
      String instanceName = "";
      URI connectionURI = null;
      LOGGER.info("connectionURL : " + connectionURL);
      if ("mysql".equals(activeDB) && selectedServer.equals("mysql")) {
         String uriString = connectionURL.substring(5);
         connectionURI = URI.create(uriString);
         port = Integer.toString(connectionURI.getPort());
         dbName = connectionURL.substring(connectionURL.indexOf(port) + port.length() + 1, connectionURL.indexOf("?"));
         dbServer = connectionURI != null ? connectionURI.getHost() : "";
      } else if ("mssql".equals(activeDB) && selectedServer.equals("mssql")) {
         Map connSettings = new MssqlDBAdapter().splitConnectionURL(connectionURL);
         port = (String)connSettings.get("Port");
         if (connectionURL.contains("instance")) {
            instanceName = connSettings.get("instance") != null ? (String)connSettings.get("instance") : (String)connSettings.get("instanceName");
         }

         dbName = (String)connSettings.get("DBName");
         if (connSettings.containsKey("Domain")) {
            hash.put("DOMAINNAME", connSettings.get("Domain"));
         } else if (connSettings.containsKey("urlProps")) {
            Properties urlProps = (Properties)connSettings.get("urlProps");
            if (urlProps.containsKey("Domain")) {
               hash.put("DOMAINNAME", urlProps.getProperty("Domain"));
            }
         }

         hash.put("DATABASE", dbName);
         dbServer = (String)connSettings.get("Server");
      } else if ("postgres".equals(activeDB) && selectedServer.equals("postgres")) {
         String uriString = connectionURL.substring(5);
         connectionURI = URI.create(uriString);
         port = Integer.toString(connectionURI.getPort());
         dbServer = connectionURI != null ? connectionURI.getHost() : "";
      }

      hash.put("HOST", dbServer);
      hash.put("PORT", port);
      hash.put("DATABASE", dbName);
      hash.put("USERNAME", userName);
      hash.put("INSTANCENAME", instanceName);
      return hash;
   }

   static String getConnectionURL(String stype, String server, String port, boolean isWinAuthType, String domain, String instanceName) throws Exception {
      String dbUrl = "";
      ChangeDBHandler.validateConnectionParams(server, port, domain);
      if ("mssql".equals(stype)) {
         HashMap<String, Object> dbSettings = new HashMap<>();
         dbSettings.put("serverName", server);
         dbSettings.put("port", port);
         dbSettings.put("instanceName", instanceName);
         dbSettings.put("isWinAuth", isWinAuthType);
         dbSettings.put("domain", domain);
         dbUrl = getMssqlConnectionUrl(dbSettings);
         String sqlDriver = "com.microsoft.sqlserver.jdbc.SQLServerDriver";
         if (MickeyLiteUtil.getAvailableClass(Arrays.asList("com.microsoft.sqlserver.jdbc.SQLServerDriver")) != null) {
            Class.forName("com.microsoft.sqlserver.jdbc.SQLServerDriver");
         } else {
            Class.forName("net.sourceforge.jtds.jdbc.Driver");
         }
      } else if ("mysql".equals(stype)) {
         dbUrl = "jdbc:mysql://" + server + ":" + port + "/";
         Class.forName("org.gjt.mm.mysql.Driver");
      } else if ("postgres".equals(stype)) {
         dbUrl = "jdbc:postgresql://" + server + ":" + port + "/postgres";
         Class.forName("org.postgresql.Driver");
      }

      return dbUrl;
   }

   public static String executeQuery(String conUrl, String user, String pword, String query, Boolean isWinAuthType) throws Exception {
      String message = "Successfully Executed !!!";
      String dbUrl = null;
      Connection conn = null;
      Statement stmt = null;

      try {
         conn = DriverManager.getConnection(conUrl, user, pword);
         stmt = conn.createStatement();
         stmt.executeUpdate(query);
      } catch (Exception var22) {
         message = var22.getMessage();
      } finally {
         try {
            if (conn != null && !conn.isClosed()) {
               conn.close();
            }
         } catch (Exception var21) {
            var21.printStackTrace();
         }

         try {
            if (stmt != null) {
               stmt.close();
            }
         } catch (Exception var20) {
            var20.printStackTrace();
         }
      }

      return message;
   }

   static String isDBServerRunning(
      String stype, String server, String port, boolean isWinAuthType, String domain, String user, String pword, String instanceName
   ) throws Exception {
      return isDBServerRunning(stype, server, port, isWinAuthType, domain, user, pword, instanceName, false);
   }

   public static String isDBServerRunning(
      String stype, String server, String port, boolean isWinAuthType, String domain, String user, String pword, String instanceName, boolean isBundled
   ) throws Exception {
      String isRunning = "yes";

      try {
         ChangeDBHandler.validateConnectionParams(server, port, domain);
         if (rb == null) {
            rb = I18N.getSystemInstance().getSystemBundle();
         }

         String[] notSupportedDBs = ObjectFactory.getServiceProperty("ads.not.supported.db.migration", "null").split(",");
         if (!Arrays.asList(notSupportedDBs).contains(stype)) {
            String dbUrl = null;
            if ("mssql".equals(stype)) {
               HashMap<String, Object> dbSettings = new HashMap<>();
               dbSettings.put("serverName", server);
               dbSettings.put("instanceName", instanceName);
               dbSettings.put("port", port);
               dbSettings.put("isWinAuth", isWinAuthType);
               dbSettings.put("domain", domain);
               dbUrl = getMssqlConnectionUrl(dbSettings);
               String sqlDriver = "com.microsoft.sqlserver.jdbc.SQLServerDriver";
               if (MickeyLiteUtil.getAvailableClass(Arrays.asList("com.microsoft.sqlserver.jdbc.SQLServerDriver")) != null) {
                  Class.forName("com.microsoft.sqlserver.jdbc.SQLServerDriver");
               } else {
                  Class.forName("net.sourceforge.jtds.jdbc.Driver");
               }
            } else if ("mysql".equals(stype)) {
               dbUrl = "jdbc:mysql://" + server + ":" + port + "/";
               Class.forName("org.gjt.mm.mysql.Driver");
            } else if ("postgres".equals(stype)) {
               dbUrl = "jdbc:postgresql://" + server + ":" + port + "/postgres";
               Class.forName("org.postgresql.Driver");
            }

            Connection conn = null;

            try {
               conn = DriverManager.getConnection(dbUrl, user, pword);
            } catch (Exception var19) {
               LOGGER.log(Level.SEVERE, var19.getMessage(), (Throwable)var19);
               String errorMessage = var19.getMessage().toLowerCase();
               if (errorMessage.indexOf("refused") <= 0 && !errorMessage.contains("network error")) {
                  if (errorMessage.contains("access denied")) {
                     isRunning = rb.getString("ads.system.changedb.jdbc_access_exception");
                  } else if (errorMessage.contains("port out of range")) {
                     isRunning = rb.getString("ads.system.changedb.jdbc_portrange_exception");
                  } else if (errorMessage.contains("unknown server")
                     || errorMessage.contains("no suitable driver")
                     || errorMessage.contains("connection attempt")
                     || errorMessage.contains("unknown host")) {
                     isRunning = rb.getString("ads.system.changedb.jdbc_host_exception");
                  } else if (errorMessage.contains("no pg_hba.conf")) {
                     isRunning = rb.getString("ads.system.changedb.jdbc_hba_exception");
                  } else if (errorMessage.contains("fatal: role") && errorMessage.contains("does not exist")) {
                     isRunning = rb.getString("ads.system.changedb.jdbc_user_exception");
                  } else if (errorMessage.contains("password authentication failed") || errorMessage.contains("login failed")) {
                     isRunning = rb.getString("ads.system.changedb.jdbc_authentication_exception");
                  } else if (errorMessage.contains("protocol_violation")) {
                     isRunning = rb.getString("ads.system.changedb.port_alert");
                  } else if (errorMessage.contains("is not permitted to log in")) {
                     isRunning = rb.getString("ads.system.changedb.jdbc_permission_exception");
                  } else if (errorMessage.contains("connection limit exceeded")) {
                     isRunning = rb.getString("ads.system.changedb.jdbc_maxcon_exception");
                  } else if (errorMessage.contains("server closed")) {
                     isRunning = rb.getString("ads.system.changedb.jdbc_connection_io_exception");
                  } else if ("08003".equals(((SQLException)var19).getSQLState())) {
                     isRunning = MessageFormat.format(rb.getString("ads.system.changedb.jdbc_no_instance_found"), instanceName, server);
                  } else {
                     isRunning = var19.getMessage();
                  }
               } else if (errorMessage.contains("unable to find valid certification path")) {
                  isRunning = rb.getString("ads.system.changedb.jdbc_certificate_exception");
               } else if (errorMessage.contains("signature check failed")) {
                  isRunning = rb.getString("ads.system.changedb.jdbc_invalid_certificate_exception");
               } else if ("mssql".equals(stype)) {
                  isRunning = rb.getString("ads.system.changedb.jdbc_mssql_exception");
               } else if (isBundled) {
                  isRunning = MessageFormat.format(rb.getString("ads.system.changedb.jdbc_bundled_pgsql_exception"), rb.getString("ads.common.text.email"));
               } else {
                  isRunning = rb.getString("ads.system.changedb.jdbc_pgsql_exception");
               }
            } finally {
               if (conn != null && !conn.isClosed()) {
                  conn.close();
               }
            }
         } else {
            isRunning = MessageFormat.format(rb.getString("ads.system.changedb.not_supported_db"), stype.toUpperCase());
         }
      } catch (Exception var21) {
         LOGGER.log(Level.SEVERE, var21.getMessage(), (Throwable)var21);
      }

      return isRunning;
   }

   public static void setADSResourceBundle(ADSResourceBundle resourceBundle) {
      rb = resourceBundle;
   }

   public static String isActiveDBServerRunning() {
      String isRunning = "yes";

      try {
         if (rb == null) {
            rb = I18N.getSystemInstance().getSystemBundle();
         }

         String dbUrl = getPropertyValue("url");
         Class.forName(getPropertyValue("drivername"));
         String userName = getPropertyValue("username");
         String passwd = ChangeDBHandler.getDecryptedPassword(getPropertyValue("password"));
         String stype = getActiveDB();
         Connection conn = null;

         try {
            conn = DriverManager.getConnection(dbUrl, userName != null ? userName : "", passwd != null ? passwd : "");
         } catch (Exception var11) {
            if (var11.getMessage().indexOf("refused") > 0) {
               if ("mssql".equals(stype)) {
                  isRunning = rb.getString("ads.system.changedb.jdbc_mssql_exception");
               } else {
                  isRunning = rb.getString("ads.system.changedb.jdbc_pgsql_exception");
               }
            } else if (var11.getMessage().toLowerCase().indexOf("access denied") > 0) {
               isRunning = rb.getString("ads.system.changedb.jdbc_access_exception");
            } else if (var11.getMessage().toLowerCase().indexOf("port out of range") > 0) {
               isRunning = rb.getString("ads.system.changedb.jdbc_portrange_exception");
            } else if (var11.getMessage().toLowerCase().indexOf("unknownhost") > 0) {
               isRunning = "Unknown Host " + rb.getString("ads.system.changedb.jdbc_host_exception");
            } else {
               isRunning = var11.getMessage();
            }
         } finally {
            if (conn != null && !conn.isClosed()) {
               conn.close();
            }
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return isRunning;
   }

   public static void updateDBConfigFile(Properties destDBProps) throws Exception {
      try {
         Properties updatedDBConfig = getUpdatedDBParams(destDBProps);
         String newHost = (String)destDBProps.get("HOST");
         int newPort = Integer.parseInt((String)destDBProps.get("PORT"));
         String server = (String)destDBProps.get("DESTINATION_DB");
         String productHome = System.getProperty("SERVER_HOME");
         if (productHome == null) {
            productHome = System.getProperty("server.home") != null ? System.getProperty("server.home") : System.getProperty("product.home");
         }

         if (changeDBProductHandler == null) {
            String productHandlingClass = ObjectFactory.getServiceProperty("ads.migration.impl.class", "com.manageengine.ads.fw.db.changedb.ChangeDBImpl");
            changeDBProductHandler = (ChangeDBImpl)new WhitelistedReflectionHandler()
               .forName(productHandlingClass, ChangeDBImpl.class.getName(), ChangeDBInterface.class.getName())
               .newInstance();
         }

         changeDBProductHandler.updateProductFiles(server);
         String dbParmasFile = productHome + File.separator + "conf" + File.separator + "database_params.conf";
         updateXMLFile(server, newPort, newHost, Boolean.parseBoolean((String)destDBProps.get("IS_BUNDLED")));
         OutputStream out = new FileOutputStream(dbParmasFile);
         updatedDBConfig.store(out, null);
         out.close();
         if (CommonUtil.isFIPSModeEnabled() && Boolean.parseBoolean(destDBProps.getProperty("IS_BUNDLED"))) {
            ChangeDBHandler.configureDBRelatedFIPSChanges(destDBProps);
         }

         updateWrapperConf(server);
         updateDBHomeSetCommonEnv(destDBProps);
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   private static void updateXMLFile(String newDBServer, int newPort, String newHost, boolean isBundled) throws Exception {
      int oldPort = 0;
      String dbCrachHandler = "com.adventnet.db.adapter.mysql.MysqlExceptionSorter";
      if ("postgres".equals(newDBServer)) {
         Properties props = PersistenceInitializer.getConfigurationProps("postgres");
         dbCrachHandler = props.getProperty("DBCrashHandler", "com.adventnet.db.adapter.postgres.PostgresExceptionSorter");
      } else if ("mssql".equals(newDBServer)) {
         Properties props = PersistenceInitializer.getConfigurationProps("mssql");
         dbCrachHandler = props.getProperty("DBCrashHandler", "com.adventnet.db.adapter.mssql.MssqlExceptionSorter");
      }

      if ("mssql".equals(newDBServer)) {
         Map properties = new MssqlDBAdapter().splitConnectionURL(getPropertyValue("url"));
         oldPort = Integer.parseInt((String)properties.get("Port"));
      } else {
         Map properties = new PostgresDBAdapter().splitConnectionURL(getPropertyValue("url"));
         oldPort = (Integer)properties.get("Port");
      }

      String productHome = System.getProperty("SERVER_HOME");
      if (productHome == null) {
         productHome = System.getProperty("server.home") != null ? System.getProperty("server.home") : System.getProperty("product.home");
      }

      String productConfigFile = productHome + File.separator + "conf" + File.separator + "product-config.xml";
      if (new File(productConfigFile).exists()) {
         HashMap<String, String> confNameVsValue = new HashMap<>();
         confNameVsValue.put("DBName", newDBServer);
         if (oldPort != newPort || !newHost.equalsIgnoreCase("localhost") && !isBundled) {
            confNameVsValue.put("StartDBServer", "false");
         }

         if ("mssql".equals(newDBServer)) {
            confNameVsValue.put("StartDBServer", "false");
         }

         if (isBundled) {
            confNameVsValue.put("StartDBServer", "true");
         }

         confNameVsValue.put("DSAdapter", newDBServer);
         if (PersistenceInitializer.getConfigurationValue("DBCrashHandler") != null) {
            confNameVsValue.put("DBCrashHandler", dbCrachHandler);
         }

         ConfigurationParser.writeExtendedPersistenceConfFile(confNameVsValue, null, null, null);
      } else {
         String xml_path = productHome + File.separator + "conf" + File.separator + "Persistence" + File.separator + "persistence-configurations.xml";
         String value = "false";
         DocumentBuilderFactory docFactory = DocumentBuilderFactory.newInstance();
         DocumentBuilder docBuilder = docFactory.newDocumentBuilder();
         Document doc = docBuilder.parse(new FileInputStream(xml_path));
         NodeList attributes = doc.getElementsByTagName("configuration");

         for (int i = 0; i < attributes.getLength(); i++) {
            Element ele = (Element)attributes.item(i);
            String attributeName = ele.getAttribute("name");
            if ("DBName".equals(attributeName)) {
               ele.setAttribute("value", newDBServer);
            }

            if ("StartDBServer".equals(attributeName)) {
               ele.setAttribute("value", value);
            }

            if ("DSAdapter".equals(attributeName)) {
               ele.setAttribute("value", newDBServer);
            }

            if ("DBCrashHandler".equals(attributeName)) {
               ele.setAttribute("value", dbCrachHandler);
            }
         }

         Transformer transformer = TransformerFactory.newInstance().newTransformer();
         transformer.setOutputProperty("indent", "yes");
         StreamResult result = new StreamResult(new File(xml_path));
         DOMSource source = new DOMSource(doc);
         transformer.transform(source, result);
      }
   }

   private static void updateWrapperConf(String destDB) throws IOException {
      BufferedReader reader = null;
      FileWriter writer = null;

      try {
         String wrapperPath = System.getProperty("server.home") + ObjectFactory.getServiceProperty("ads.wrapper.path", "/conf/wrapper.conf");
         reader = new BufferedReader(new FileReader(wrapperPath));
         ArrayList<String> filecontent = new ArrayList<>();

         String line;
         while ((line = reader.readLine()) != null) {
            if (line.contains("Ddb.home")) {
               String[] tempArr = line.split("=");
               if (destDB.equalsIgnoreCase("postgres")) {
                  tempArr[2] = "../pgsql/";
               }

               line = StringUtil.joinString("=", tempArr);
            } else if (line.contains("DDBType")) {
               String[] tempArr = line.split("=");
               tempArr[2] = destDB;
               line = StringUtil.joinString("=", tempArr);
            }

            filecontent.add(line);
         }

         writer = new FileWriter(wrapperPath);

         for (String params : filecontent) {
            writer.write(params + "\n");
         }

         writer.flush();
      } catch (Exception var12) {
         LOGGER.log(Level.WARNING, "Exception occurred while changing wrapper.conf ", (Throwable)var12);
      } finally {
         if (reader != null) {
            reader.close();
         }

         if (writer != null) {
            writer.close();
         }
      }
   }

   public static void updateDBHomeSetCommonEnv(Properties destDBProps) throws IOException {
      if (destDBProps.getProperty("DESTINATION_DB").equalsIgnoreCase("postgres")) {
         BufferedReader reader = null;
         FileWriter writer = null;

         try {
            String commonEnvPath = System.getProperty("server.home") + File.separator + "bin" + File.separator + "setCommonEnv" + (isWindows ? ".bat" : ".sh");
            reader = new BufferedReader(new FileReader(commonEnvPath));
            ArrayList<String> filecontent = new ArrayList<>();
            boolean status = true;

            String line;
            while ((line = reader.readLine()) != null) {
               if (line.contains("DB_HOME") && line.contains("mysql")) {
                  line = line.replace("mysql", "pgsql");
               } else if (status && destDBProps.getProperty("IS_BUNDLED").equals("true") && line.contains("DB_PORT")) {
                  line = line.replaceAll("\\d+", destDBProps.getProperty("PORT"));
                  status = false;
               }

               filecontent.add(line);
            }

            writer = new FileWriter(commonEnvPath);

            for (String params : filecontent) {
               writer.write(params + "\n");
            }

            writer.flush();
         } catch (Exception var12) {
            LOGGER.log(Level.WARNING, "Exception occurred while changing setCommonEnv ", (Throwable)var12);
         } finally {
            if (reader != null) {
               reader.close();
            }

            if (writer != null) {
               writer.close();
            }
         }
      }
   }

   private static String executeBCPQuery(String serverName, boolean isWinAuthType, String userName, String pwd, String query, String instanceName) {
      String output = "";
      List<String> commandList = new ArrayList<>();
      commandList.add("bcp.exe");
      commandList.add("\"" + query + "\"");
      commandList.add("queryout");
      commandList.add("query.out");
      commandList.add("-S");
      commandList.add("\"" + serverName + "\\" + instanceName + "\"");
      commandList.add("-c");
      if (isWinAuthType) {
         commandList.add("-T");
      } else {
         commandList.add("-U");
         commandList.add("\"" + userName + "\"");
      }

      String[] commandToExecute = new String[commandList.size()];
      commandList.toArray(commandToExecute);
      BufferedReader in = null;

      try {
         ProcessBuilder processBuilder = new ProcessBuilder();
         processBuilder.command(commandToExecute);
         Process p = processBuilder.start();
         if (pwd != null && !pwd.isEmpty()) {
            BufferedWriter bw = new BufferedWriter(new OutputStreamWriter(p.getOutputStream()));
            bw.write(pwd);
            bw.flush();
            bw.close();
         }

         in = new BufferedReader(new InputStreamReader(p.getInputStream()));
         String line = "";

         while ((line = in.readLine()) != null) {
            output = output + line;
         }
      } catch (Exception var21) {
         var21.printStackTrace();
      } finally {
         if (in != null) {
            try {
               in.close();
            } catch (Exception var20) {
               var20.printStackTrace();
            }
         }
      }

      return output;
   }

   public static String checkBCPQuery(String serverName, boolean isWinAuthType, String userName, String pwd, String instanceName) {
      String queryOut = executeBCPQuery(serverName, isWinAuthType, userName, pwd, "select * from INFORMATION_SCHEMA.Tables", instanceName);
      return queryOut.indexOf("Named Pipes") != -1 ? "ads.system.changedb.alert_bcp_query_error" : "BCP OK";
   }

   public static String getLicenseType() {
      String productType = "Standard Edition";
      String userType = "Evaluation";
      String licenseType = new String();

      try {
         String license_path = LUtil.getDir() + File.separator + LUtil.getLicenseDir() + File.separator + "AdventNetLicense.xml";
         DocumentBuilderFactory docFactory = DocumentBuilderFactory.newInstance();
         DocumentBuilder docBuilder = docFactory.newDocumentBuilder();
         Document doc = docBuilder.parse(new FileInputStream(license_path));
         licenseType = ((Element)doc.getElementsByTagName("UserInfo").item(0)).getAttribute("LicenseType");
         if (licenseType.equals("Registered")) {
            licenseType = licenseType + "-" + ((Element)doc.getElementsByTagName("Product").item(0)).getAttribute("Type");
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return licenseType;
   }

   private static String getDBName() {
      String dbName = "postgres";
      String dbHome = System.getProperty("server.home") + File.separator + "mysql";
      File file = new File(dbHome);
      if (file.exists()) {
         dbName = "mysql";
      }

      return dbName;
   }

   public static Properties getProperties(String confFileName) {
      Properties props = new Properties();
      FileInputStream fis = null;

      try {
         if (new File(confFileName).exists()) {
            fis = new FileInputStream(confFileName);
            props.load(fis);
         }
      } catch (Exception var12) {
         var12.printStackTrace();
         LOGGER.log(Level.WARNING, "Caught exception: " + var12);
      } finally {
         try {
            if (fis != null) {
               fis.close();
            }
         } catch (Exception var11) {
            var11.printStackTrace();
         }
      }

      return props;
   }

   public static void createReInitializeFile() {
      String productHome = System.getProperty("SERVER_HOME");
      if (productHome == null) {
         productHome = System.getProperty("server.home") != null ? System.getProperty("server.home") : System.getProperty("product.home");
      }

      String fileName = productHome + File.separator + "bin" + File.separator + ".reinitialised";

      try {
         File file = new File(fileName);
         Boolean status = file.createNewFile();
         LOGGER.log(Level.INFO, "reinitialised file created status : " + status);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static boolean removeReInitializeFile(boolean markForRemoval) {
      boolean status = false;
      String productHome = System.getProperty("SERVER_HOME");
      if (productHome == null) {
         productHome = System.getProperty("server.home") != null ? System.getProperty("server.home") : System.getProperty("product.home");
      }

      String fileName = productHome + File.separator + "bin" + File.separator + ".reinitialised";
      String markedFileName = productHome + File.separator + "bin" + File.separator + ".reinitialisedDelete";

      try {
         File file = new File(fileName);
         File markedFile = new File(markedFileName);
         if (file.exists()) {
            if (markForRemoval) {
               status = file.renameTo(markedFile);
            } else {
               status = file.delete();
            }
         } else if (markedFile.exists() && !markForRemoval) {
            status = markedFile.delete();
         } else if (markedFile.exists() && markForRemoval) {
            status = true;
         } else {
            LOGGER.log(Level.INFO, "reinitialised file does not exist");
         }

         LOGGER.log(Level.INFO, "reinitialised file removal status : " + status);
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return status;
   }

   public static String getMssqlConnectionUrl(HashMap settings) {
      String serverName = (String)settings.get("serverName");
      String port = (String)settings.get("port");
      String domain = (String)settings.get("domain");
      String instanceName = (String)settings.get("instanceName");
      String databaseName = (String)settings.get("databaseName");
      boolean isWinAuth = (Boolean)settings.get("isWinAuth");
      boolean sslConnection = Boolean.parseBoolean(System.getProperty("isMSSQLSSLConnection"));
      Properties defaultDBProps = getProperties(System.getProperty("server.home") + "/conf/DefaultDBProps.properties");
      boolean isSqlDriver = defaultDBProps.getProperty("mssql_drivername").equals("com.microsoft.sqlserver.jdbc.SQLServerDriver");
      String url = isSqlDriver ? "jdbc:sqlserver://" : "jdbc:jtds:sqlserver://";
      url = url + serverName;
      url = url + (StrUtil.hasLength(port) ? ":" + port : "");
      if (isSqlDriver) {
         url = url + (StrUtil.hasLength(databaseName) ? ";databaseName=" + databaseName : "");
         url = url + (StrUtil.hasLength(instanceName) ? ";instanceName=" + instanceName : "");
      } else {
         url = url + (StrUtil.hasLength(databaseName) ? "/" + databaseName : "");
         url = url + (StrUtil.hasLength(instanceName) ? ";instance=" + instanceName : "");
      }

      if (sslConnection) {
         url = url + (isSqlDriver ? ";encrypt=true;trustServerCertificate=false" : ";ssl=authenticate");
      }

      if (isWinAuth) {
         if (StrUtil.hasLength(domain)) {
            url = url + ";Domain=" + domain;
            url = url + (isSqlDriver ? "" : ";useNTLMv2=true");
         }

         url = url + (isSqlDriver ? ";integratedSecurity=true" : ";Integrated Security=SSPI");
      }

      return url;
   }
}
