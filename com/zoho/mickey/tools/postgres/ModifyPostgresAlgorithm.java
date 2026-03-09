package com.zoho.mickey.tools.postgres;

import com.adventnet.db.adapter.postgres.PostgresConfUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.mfw.Starter;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.persistence.StandAlone;
import com.adventnet.persistence.internal.AppResources;
import com.zoho.framework.utils.FileUtils;
import com.zoho.mickey.api.TransactionUtil;
import com.zoho.mickey.ha.HAHelper;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.StringUtils;

public class ModifyPostgresAlgorithm implements StandAlone {
   private static final Logger LOGGER = Logger.getLogger(ModifyPostgresAlgorithm.class.getName());

   public void runStandAlone(String... args) {
      try {
         if (args == null || args.length == 0) {
            throw new IllegalArgumentException("Arguments not supplied");
         }

         if (args.length % 2 != 0) {
            throw new IllegalArgumentException("Arguments not supplied properly");
         }

         Map<String, String> credentials = new HashMap<>(2);

         for (int i = 0; i < args.length; i += 2) {
            credentials.put(args[i], args[i + 1]);
         }

         String superUser = credentials.get("-sU");
         String superUserPassword = credentials.get("-sp");
         String algorithm = credentials.get("-a");
         if (StringUtils.isEmpty(superUser) || StringUtils.isEmpty(superUserPassword)) {
            throw new IllegalArgumentException("Super User credential should be supplied");
         }

         credentials.remove("-sU");
         credentials.remove("-sp");
         credentials.remove("-a");
         Starter.loadSystemProperties();
         PersistenceInitializer.initializeRelationalAPI(AppResources.SERVER_HOME + File.separator + "conf");
         Properties properties = RelationalAPI.getInstance().getDBAdapter().getDBProps();
         String url = properties.getProperty("url");

         try {
            this.startDB(url, "postgresUser");

            try (Connection connection = DriverManager.getConnection(url, "postgres", superUserPassword)) {
               for (String userName : credentials.keySet()) {
                  validatePassword(url, connection, userName, credentials.get(userName));
               }
            }

            for (String userName : credentials.keySet()) {
               modifyAlgorithmForUser(superUser, superUserPassword, userName, credentials.get(userName), algorithm);
            }
         } finally {
            this.stopDB(url, "postgresUser");
         }

         System.exit(0);
      } catch (Throwable var31) {
         ConsoleOut.println(var31.getMessage());
         var31.printStackTrace();
         System.exit(1);
      }
   }

   private static void validateDetails(String superUser, String superUserPassword, String algorithm) throws Exception {
      if (RelationalAPI.getInstance() == null) {
         Starter.loadSystemProperties();
         PersistenceInitializer.initializeRelationalAPI(System.getProperty("server.home") + File.separator + "conf");
      }

      if (!RelationalAPI.getInstance().getDBAdapter().getDBType().equalsIgnoreCase("postgres")) {
         throw new UnsupportedOperationException("ModifyPostgresAlgorithm is applicable only for PostgreSQL databases");
      } else if (!RelationalAPI.getInstance().getDBAdapter().isBundledDB()) {
         throw new UnsupportedOperationException("ModifyPostgresAlgorithm is supported for bundled DB only");
      } else if (!StringUtils.isEmpty(algorithm) && !algorithm.equals("md5") && !algorithm.equals("scram-sha-256")) {
         throw new IllegalArgumentException("Invalid algorithm specified");
      }
   }

   private static boolean isVersionValid(String superUser, String superUserPassword, String algorithm) throws SQLException {
      Properties properties = RelationalAPI.getInstance().getDBAdapter().getDBProps();
      String url = properties.getProperty("url");

      boolean var9;
      try (Connection connection = DriverManager.getConnection(url, superUser, superUserPassword)) {
         DatabaseMetaData dbm = connection.getMetaData();
         Float version = new Float(dbm.getDatabaseMajorVersion() + "." + dbm.getDatabaseMinorVersion());
         if (!(version < 10.0F) || !Objects.equals(algorithm, "scram-sha-256")) {
            return true;
         }

         LOGGER.log(Level.INFO, "Modifying algorithm to SCRAM is not supported as postgres version is less than 10");
         var9 = false;
      }

      return var9;
   }

   public static void modifyAlgorithmForSystemUsers(String superUser, String superUserPassword, String algorithm) throws Throwable {
      TransactionUtil.transactional(() -> {
         String algorithmToUpgrade = algorithm;
         Map<String, String> credentials = new HashMap<>();
         validateDetails(superUser, superUserPassword, algorithm);
         if (StringUtils.isEmpty(algorithm)) {
            algorithmToUpgrade = "md5";
         }

         if (isVersionValid(superUser, superUserPassword, algorithmToUpgrade)) {
            Objects.requireNonNull(credentials, "user credentials are not supplied");
            Properties properties = RelationalAPI.getInstance().getDBAdapter().getDBProps();
            String databaseURL = properties.getProperty("url");

            try (Connection connection = DriverManager.getConnection(databaseURL, "postgres", superUserPassword)) {
               credentials.put(superUser, superUserPassword);
               String defaultUser = properties.getProperty("username");
               String password = PersistenceUtil.getDBPasswordProvider("postgres").getPassword(properties.getProperty("password"));
               credentials.put(defaultUser, password);
               String replUserinDBHA = properties.getProperty("repl.username");
               if (HAHelper.isDataBaseHAEnabled() && StringUtils.isNotEmpty(replUserinDBHA)) {
                  credentials.put(replUserinDBHA, PersistenceUtil.getDBPasswordProvider("postgres").getPassword(properties.getProperty("repl.password")));
               }

               for (String userName : credentials.keySet()) {
                  validatePassword(databaseURL, connection, userName, credentials.get(userName));
               }

               for (String userName : credentials.keySet()) {
                  modifyPassword(databaseURL, connection, superUser, superUserPassword, userName, credentials.get(userName), algorithmToUpgrade);
               }
            }
         }
      }, 2, 600);
   }

   public static void modifyAlgorithmForUser(String superUser, String superUserPassword, String userName, String password, String algorithm) throws Throwable {
      TransactionUtil.withNewTransaction(() -> {
         String algorithmToUpgrade = algorithm;
         validateDetails(superUser, superUserPassword, algorithm);
         if (StringUtils.isEmpty(algorithm)) {
            algorithmToUpgrade = "md5";
         }

         if (isVersionValid(superUser, superUserPassword, algorithmToUpgrade)) {
            if (!StringUtils.isEmpty(userName) && !StringUtils.isEmpty(password)) {
               Properties properties = RelationalAPI.getInstance().getDBAdapter().getDBProps();
               String databaseURL = properties.getProperty("url");

               try (Connection connection = DriverManager.getConnection(databaseURL, "postgres", superUserPassword)) {
                  validatePassword(databaseURL, connection, userName, password);
                  modifyPassword(databaseURL, connection, superUser, superUserPassword, userName, password, algorithmToUpgrade);
               }
            } else {
               throw new IllegalArgumentException("credentials cannot be null/empty");
            }
         }
      });
   }

   private static void validatePassword(String databaseURL, Connection connection, String userName, String password) throws Exception {
      String isUserExists = "SELECT rolname, rolpassword FROM pg_authid where rolname::text = ?::text";
      DataSet ds = RelationalAPI.getInstance().executeQuery(connection, isUserExists, new Object[]{userName});
      Throwable var6 = null;

      try {
         if (!ds.next()) {
            throw new Exception("User :: " + userName + " :: does not exist");
         }
      } catch (Throwable var15) {
         var6 = var15;
         throw var15;
      } finally {
         if (ds != null) {
            if (var6 != null) {
               try {
                  ds.close();
               } catch (Throwable var14) {
                  var6.addSuppressed(var14);
               }
            } else {
               ds.close();
            }
         }
      }

      checkConnection(databaseURL, userName, password);
   }

   private static void modifyPassword(
      String url, Connection connection, String superUser, String superUserPassword, String userName, String password, String algorithm
   ) throws Exception {
      String algoCheck = "SELECT rolpassword ~ '"
         + (algorithm.equals("md5") ? "^md5" : "^SCRAM-SHA-256\\$")
         + "' AS has_upgraded FROM pg_authid where rolname::text = ?::text";
      DataSet ds = RelationalAPI.getInstance().executeQuery(connection, algoCheck, new Object[]{userName});
      Throwable var9 = null;

      try {
         if (ds.next() && ds.getAsBoolean(1)) {
            LOGGER.log(Level.INFO, "password algorithm of user {0} is already in {1} hash", new Object[]{userName, algorithm});
            return;
         }
      } catch (Throwable var19) {
         var9 = var19;
         throw var19;
      } finally {
         if (ds != null) {
            if (var9 != null) {
               try {
                  ds.close();
               } catch (Throwable var18) {
                  var9.addSuppressed(var18);
               }
            } else {
               ds.close();
            }
         }
      }

      LOGGER.log(Level.INFO, "Modifying password algorithm of user :: {0}", userName);
      String queryTomodifyPassword = "ALTER ROLE \""
         + userName
         + "\" PASSWORD '"
         + (algorithm.equals("scram-sha-256") ? PgAlgorithm.getScramPassword(password) : PgAlgorithm.getMD5Password(userName, password))
         + "'";
      RelationalAPI.getInstance().execute(connection, queryTomodifyPassword);
      updateAlgorithmInConfigurations(connection, algorithm);
      checkConnection(url, userName, password);
      LOGGER.log(Level.INFO, "password algorithm modified for user :: {0}", userName);
   }

   private static boolean checkConnection(String url, String userName, String password) throws Exception {
      boolean var7;
      try (Connection conn = DriverManager.getConnection(url, userName, password)) {
         DataSet ds = RelationalAPI.getInstance().executeQuery("SELECT 1", conn);
         Throwable var6 = null;

         try {
            if (!ds.next()) {
               throw new Exception("Password validation failed for user :: " + userName);
            }

            var7 = true;
         } catch (Throwable var30) {
            var6 = var30;
            throw var30;
         } finally {
            if (ds != null) {
               if (var6 != null) {
                  try {
                     ds.close();
                  } catch (Throwable var29) {
                     var6.addSuppressed(var29);
                  }
               } else {
                  ds.close();
               }
            }
         }
      }

      return var7;
   }

   private void stopDB(String url, String userName) throws Exception {
      RelationalAPI.getInstance().getDBAdapter().stopDB(url, userName, null);
   }

   private void startDB(String url, String userName) throws Exception {
      if (!RelationalAPI.getInstance().getDBAdapter().getDBInitializer().isServerStarted()) {
         RelationalAPI.getInstance().getDBAdapter().startDB(url, userName, null);
      }
   }

   private static void updateAlgorithmInConfigurations(Connection connection, String algorithm) throws SQLException, QueryConstructionException, IOException {
      if (algorithm.equals("scram-sha-256")) {
         String algoUpdated = "SELECT rolpassword ~ '^SCRAM-SHA-256\\$' AS has_upgraded FROM pg_authid WHERE rolcanlogin";
         boolean updated = true;
         DataSet ds = RelationalAPI.getInstance().executeQuery(algoUpdated, connection);
         Throwable var5 = null;

         try {
            while (ds.next()) {
               if (!ds.getAsBoolean(1)) {
                  updated = false;
                  break;
               }
            }
         } catch (Throwable var14) {
            var5 = var14;
            throw var14;
         } finally {
            if (ds != null) {
               if (var5 != null) {
                  try {
                     ds.close();
                  } catch (Throwable var13) {
                     var5.addSuppressed(var13);
                  }
               } else {
                  ds.close();
               }
            }
         }

         if (updated) {
            updateAuthInPGConf(connection, algorithm);
            PostgresConfUtil.changeAuthMode(algorithm, true);
            updateAuthInDataBaseParams(algorithm);
         }
      } else {
         updateAuthInPGConf(connection, algorithm);
         PostgresConfUtil.changeAuthMode(algorithm, true);
         updateAuthInDataBaseParams(algorithm);
      }
   }

   private static void updateAuthInPGConf(Connection connection, String algorithm) throws SQLException, QueryConstructionException, IOException {
      String defaultAlgoInDB = null;
      DataSet ds = RelationalAPI.getInstance().executeQuery("show password_encryption", connection);
      Throwable buffer = null;

      try {
         if (ds.next()) {
            defaultAlgoInDB = ds.getAsString(1);
         }
      } catch (Throwable var52) {
         buffer = var52;
         throw var52;
      } finally {
         if (ds != null) {
            if (buffer != null) {
               try {
                  ds.close();
               } catch (Throwable var47) {
                  buffer.addSuppressed(var47);
               }
            } else {
               ds.close();
            }
         }
      }

      if (!Objects.equals(defaultAlgoInDB, algorithm)) {
         File pgExtConfFile = Paths.get(System.getProperty("db.home"), "ext_conf", "zzframework_ext.conf").toFile();
         LOGGER.log(
            Level.INFO, "Going to update password_encryption param in ext_conf file :: {0} ::  with algorithm :: {1}", new Object[]{pgExtConfFile, algorithm}
         );
         StringBuilder bufferx = new StringBuilder();
         if (pgExtConfFile.exists()) {
            try (BufferedReader br = new BufferedReader(new FileReader(pgExtConfFile))) {
               String str = br.readLine();

               while (str != null) {
                  if (str.contains("password_encryption")) {
                     str = br.readLine();
                  } else {
                     bufferx.append(str).append("\n");
                     str = br.readLine();
                  }
               }
            }
         } else {
            LOGGER.log(Level.INFO, "Creating new file {0}, isCreated :: {1}", new Object[]{pgExtConfFile, pgExtConfFile.createNewFile()});
         }

         bufferx.append("password_encryption = ").append(algorithm).append("\n");

         try (BufferedWriter bw = new BufferedWriter(new FileWriter(pgExtConfFile))) {
            bw.write(bufferx.toString());
         }
      }
   }

   private static void updateAuthInDataBaseParams(String algorithm) throws IOException {
      String fileNameWithAbsolutePath = PersistenceInitializer.getDBParamsFilePath();
      Properties props = FileUtils.readPropertyFile(new File(fileNameWithAbsolutePath));
      String authMode = props.getProperty("db.default.authmode");
      if (authMode != null && !authMode.equals(algorithm)) {
         PersistenceUtil.removeKeyInDBConf("db.default.authmode");
      } else {
         authMode = "md5";
      }

      if (!authMode.equals(algorithm)) {
         PersistenceUtil.addKeyInDBConf("db.default.authmode", algorithm);
         RelationalAPI.getInstance().getDBAdapter().getDBProps().setProperty("db.default.authmode", algorithm);
      }
   }

   public void postPopulation() {
   }

   public void prePopulation() {
   }

   public void startDB() {
   }

   public void loadModule(String moduleName) {
   }

   public void populateServerStatus() {
   }

   public void stopDB() {
   }

   public void startServer() {
   }
}
