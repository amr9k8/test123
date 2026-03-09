package com.zoho.mickey.tools.postgres;

import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.mfw.Starter;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.persistence.StandAlone;
import com.adventnet.persistence.internal.AppResources;
import com.zoho.mickey.tools.CreateDBUser;
import java.io.File;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.StringUtils;

public class CreatePostgresDBUser implements StandAlone, CreateDBUser {
   private static final Logger LOGGER = Logger.getLogger(CreatePostgresDBUser.class.getName());

   public void runStandAlone(String... args) {
      try {
         if (args == null || args.length == 0) {
            throw new IllegalArgumentException("Arguments not supplied");
         }

         if (args.length % 2 != 0) {
            throw new IllegalArgumentException("Arguments not supplied properly");
         }

         Properties p = new Properties();

         for (int i = 0; i < args.length; i += 2) {
            p.setProperty(args[i], args[i + 1]);
         }

         String userName = p.getProperty("-U");
         String password = p.getProperty("-p");
         String superUser = p.getProperty("-sU");
         String superUserPassword = p.getProperty("-sp");
         String role = p.getProperty("-r");
         String algorithm = p.getProperty("-a");
         this.validateUserInput(p);
         Starter.loadSystemProperties();
         PersistenceInitializer.initializeRelationalAPI(AppResources.SERVER_HOME + File.separator + "conf");
         if (!RelationalAPI.getInstance().getDBAdapter().getDBType().equalsIgnoreCase("postgres")) {
            throw new UnsupportedOperationException("CreatePostgresDBUser is applicable only for PostgreSQL databases");
         }

         Properties properties = RelationalAPI.getInstance().getDBAdapter().getDBProps();
         String url = properties.getProperty("url");

         try {
            this.startDB(url, userName);
            Properties userProperties = new Properties();
            if (algorithm != null && !algorithm.isEmpty()) {
               userProperties.put("algorithm", algorithm);
            }

            this.createUser(RelationalAPI.getInstance().getDBAdapter(), url, superUser, superUserPassword, userName, password, role, userProperties);
            if (role.equalsIgnoreCase("default")
               && !RelationalAPI.getInstance().getDBAdapter().getDBProps().containsKey("superuser_pass")
               && PersistenceUtil.addKeyInDBConf("superuser_pass", PersistenceUtil.getDBPasswordProvider("postgres").getEncryptedPassword(superUserPassword))) {
               LOGGER.log(Level.INFO, "Audit requisites has been logged successfully");
            }
         } finally {
            this.stopDB(url, userName);
         }

         System.exit(0);
      } catch (Throwable var16) {
         ConsoleOut.println(var16.getMessage());
         var16.printStackTrace();
         System.exit(1);
      }
   }

   private void validateUserInput(Properties p) {
      if (p.getProperty("-sU") == null || p.getProperty("-sU").isEmpty()) {
         throw new IllegalArgumentException("Super User name not supplied");
      } else if (p.getProperty("-sp") == null || p.getProperty("-sp").isEmpty()) {
         throw new IllegalArgumentException("Super User password not supplied");
      } else if (p.getProperty("-U") == null || p.getProperty("-U").isEmpty()) {
         throw new IllegalArgumentException("User name not supplied");
      } else if (p.getProperty("-p") == null || p.getProperty("-p").isEmpty()) {
         throw new IllegalArgumentException("Password not supplied");
      } else if (p.getProperty("-r") != null && !p.getProperty("-r").isEmpty()) {
         if (p.getProperty("-U").equalsIgnoreCase(p.getProperty("-r"))) {
            throw new IllegalArgumentException("User name should not be same as role name");
         } else if (p.getProperty("-U").contains("--") || p.getProperty("-U").contains(";") || p.getProperty("-U").contains("\\")) {
            throw new IllegalArgumentException("User name cannot have characters ::( -- , ; , \\)");
         } else if (!p.getProperty("-r").equalsIgnoreCase("default")
            && !p.getProperty("-r").equalsIgnoreCase("readonly")
            && !p.getProperty("-r").equalsIgnoreCase("replication")) {
            throw new IllegalArgumentException("Invalid rolename specified");
         } else if (!StringUtils.isEmpty(p.getProperty("-a")) && !p.getProperty("-a").equals("md5") && !p.getProperty("-a").equals("scram-sha-256")) {
            throw new IllegalArgumentException("Invalid algorithm specified");
         }
      } else {
         throw new IllegalArgumentException("Role not supplied");
      }
   }

   private void stopDB(String url, String userName) throws Exception {
      RelationalAPI.getInstance().getDBAdapter().stopDB(url, userName, null);
   }

   private void startDB(String url, String userName) throws Exception {
      if (!RelationalAPI.getInstance().getDBAdapter().getDBInitializer().isServerStarted()) {
         RelationalAPI.getInstance().getDBAdapter().startDB(url, userName, null);
      } else {
         throw new IllegalStateException("DB Server seems to be running. Please stop the DB Server and retry.");
      }
   }

   /** @deprecated */
   @Override
   public void createUser(DBAdapter dbAdapter, String url, String superUser, String superUserPassword, String userName, String password, String roleName) throws Exception {
      this.createUser(dbAdapter, url, superUser, superUserPassword, userName, password, roleName, null);
   }

   @Override
   public void createUser(
      DBAdapter dbAdapter, String url, String superUser, String superUserPassword, String userName, String password, String roleName, Properties properties
   ) throws Exception {
      Map urlProps = dbAdapter.splitConnectionURL(url);
      String database = (String)urlProps.get("DBName");
      if (roleName.equalsIgnoreCase("default")) {
         url = url.replaceAll(database, "template1");
      }

      Class.forName("org.postgresql.Driver");
      String algorithm = null;

      try (Connection connection = DriverManager.getConnection(url, superUser, superUserPassword)) {
         DatabaseMetaData dbm = connection.getMetaData();
         Float version = new Float(dbm.getDatabaseMajorVersion() + "." + dbm.getDatabaseMinorVersion());
         if (properties != null && !StringUtils.isEmpty((String)properties.get("algorithm"))) {
            algorithm = (String)properties.get("algorithm");
            if (algorithm.equals("md5") && this.getDefaultDBAlgo(connection, version).equals("scram-sha-256")) {
               throw new Exception("Default algorithm of database is SCRAM-SHA-256 but trying to create user with MD5");
            }
         } else {
            algorithm = this.getDefaultDBAlgo(connection, version);
         }

         if (!algorithm.equals("md5") && !algorithm.equals("scram-sha-256")) {
            throw new IllegalArgumentException("Algorithm is not supported :: " + algorithm);
         } else {
            if (version < 10.0F) {
               if (!algorithm.equals("md5")) {
                  LOGGER.log(
                     Level.INFO,
                     "Postgres versions less than 10 does not support :: {0} :: algorithm, hence revrting back to {1}",
                     new Object[]{algorithm, "md5"}
                  );
               }

               algorithm = "md5";
            }

            String finalPassword = PersistenceUtil.getDBPasswordProvider().getPassword(password);
            finalPassword = algorithm.equals("md5") ? PgAlgorithm.getMD5Password(userName, finalPassword) : PgAlgorithm.getScramPassword(finalPassword);
            LOGGER.log(Level.INFO, "Going to create PostgreSQL User :: {0}", userName);

            try (Statement stmt = connection.createStatement()) {
               String backupStartFunction = "pg_start_backup";
               String backupStopFunction = "pg_stop_backup(boolean, boolean)";
               if (version >= 15.0F) {
                  backupStartFunction = "pg_backup_start";
                  backupStopFunction = "pg_backup_stop";
               }

               if (roleName.equalsIgnoreCase("default")) {
                  if (version >= new Float("10")) {
                     String sql = "CREATE USER \"" + userName + "\" WITH CREATEDB NOCREATEROLE LOGIN REPLICATION ENCRYPTED PASSWORD '" + finalPassword + "';";
                     stmt.execute(sql);
                     stmt.execute("GRANT pg_monitor TO \"" + userName + "\"");
                     stmt.execute("GRANT EXECUTE ON FUNCTION " + backupStartFunction + " TO \"" + userName + "\"");
                     stmt.execute("GRANT EXECUTE ON FUNCTION " + backupStopFunction + " TO \"" + userName + "\"");
                     stmt.execute("GRANT EXECUTE ON FUNCTION pg_switch_wal() TO \"" + userName + "\"");
                     if (version >= new Float("12")) {
                        stmt.execute("GRANT EXECUTE ON FUNCTION pg_promote TO \"" + userName + "\"");
                     }

                     if (version < 15.0F) {
                        stmt.execute("GRANT EXECUTE ON FUNCTION pg_stop_backup() TO \"" + userName + "\"");
                     }

                     stmt.execute("GRANT ALL ON SCHEMA public TO \"" + userName + "\"");
                     if (dbAdapter.getDBProps().getProperty("extension.schema") != null && version >= new Float("14")) {
                        stmt.execute("GRANT ALL ON SCHEMA \"" + dbAdapter.getDBProps().getProperty("extension.schema") + "\" TO \"" + userName + "\"");
                     }
                  } else {
                     String sqlx = "CREATE USER \""
                        + userName
                        + "\" WITH SUPERUSER CREATEDB NOCREATEROLE LOGIN REPLICATION ENCRYPTED PASSWORD '"
                        + finalPassword
                        + "';";
                     stmt.execute(sqlx);
                     stmt.execute("GRANT ALL ON SCHEMA public TO \"" + userName + "\"");
                  }
               } else if (roleName.equalsIgnoreCase("replication")) {
                  version = new Float(dbm.getDatabaseMajorVersion() + "." + dbm.getDatabaseMinorVersion());
                  if (!(version >= new Float("10"))) {
                     throw new UnsupportedOperationException("Replication Role not supported for versions below 10.0");
                  }

                  String sqlx = "CREATE USER \"" + userName + "\" WITH NOCREATEDB NOCREATEROLE LOGIN REPLICATION ENCRYPTED PASSWORD '" + finalPassword + "';";
                  stmt.execute(sqlx);
                  stmt.execute("GRANT pg_monitor TO \"" + userName + "\"");
                  stmt.execute("GRANT EXECUTE ON FUNCTION " + backupStartFunction + " TO \"" + userName + "\"");
                  stmt.execute("GRANT EXECUTE ON FUNCTION " + backupStopFunction + " TO \"" + userName + "\"");
                  stmt.execute("GRANT ALL ON SCHEMA public TO \"" + userName + "\"");
                  if (version < 15.0F) {
                     stmt.execute("GRANT EXECUTE ON FUNCTION pg_stop_backup() TO \"" + userName + "\"");
                  }
               } else {
                  if (!roleName.equalsIgnoreCase("readonly")) {
                     throw new IllegalArgumentException("Invalid rolename specified");
                  }

                  String defaultUser = dbAdapter.getDBProps().getProperty("username");
                  if (defaultUser == null || defaultUser.isEmpty()) {
                     throw new IllegalArgumentException("Default User Name cannot be null or empty");
                  }

                  String sqlx = "CREATE USER \"" + userName + "\" WITH ENCRYPTED PASSWORD '" + finalPassword + "';";
                  stmt.execute(sqlx);
                  stmt.execute("REVOKE ALL ON SCHEMA public FROM \"" + userName + "\", public");
                  stmt.execute("GRANT CONNECT ON DATABASE \"" + database + "\" TO \"" + userName + "\", public");
                  stmt.execute("GRANT USAGE ON SCHEMA public TO \"" + userName + "\", public");
                  stmt.execute("GRANT SELECT ON ALL TABLES IN SCHEMA public TO \"" + userName + "\", public");
                  stmt.execute(
                     "ALTER DEFAULT PRIVILEGES FOR ROLE \"" + defaultUser + "\" IN SCHEMA public GRANT SELECT ON TABLES TO \"" + userName + "\", public"
                  );
               }
            }

            LOGGER.log(Level.INFO, "PostgreSQL User {0} created successfully", userName);
         }
      } catch (Exception var50) {
         LOGGER.log(Level.INFO, "PostgreSQL User {0} creation failed", userName);
         throw var50;
      }
   }

   private String getDefaultDBAlgo(Connection connection, Float version) throws Exception {
      if (version < 10.0F) {
         return "md5";
      } else {
         try (
            Statement statement = connection.createStatement();
            ResultSet rs = statement.executeQuery("show password_encryption");
         ) {
            if (rs.next()) {
               return rs.getString(1);
            }
         }

         throw new Exception("Unable to get default algorithm of database");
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
