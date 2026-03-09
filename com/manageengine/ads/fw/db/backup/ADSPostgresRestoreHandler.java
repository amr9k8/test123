package com.manageengine.ads.fw.db.backup;

import com.adventnet.db.adapter.BackupRestoreException;
import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.adapter.RestoreDBParams;
import com.adventnet.db.adapter.RestoreResult;
import com.adventnet.db.adapter.postgres.PostgresRestoreHandler;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.persistence.ConfigurationParser;
import com.adventnet.persistence.PersistenceInitializer;
import com.manageengine.ads.fw.db.restore.RestoreDBHandler;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.ProductDataProvider;
import com.zoho.framework.utils.crypto.CryptoUtil;
import java.io.File;
import java.io.FileInputStream;
import java.io.FilenameFilter;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodType;
import java.lang.invoke.MethodHandles.Lookup;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.FileUtils;

public class ADSPostgresRestoreHandler extends PostgresRestoreHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");

   private RestoreDBParams preRestore(String backupZipName, Properties props, String password) throws BackupRestoreException {
      try {
         RestoreDBParams rdbp;
         if (BackupZipUtil.isFileExistsInZip(backupZipName, "index.props", password)) {
            if (!DBUtil.isBuiltInDB()) {
               String msg = "The given binary backup zip file is not supported. Please select PgSql dump backup file.";
               logger.log(Level.SEVERE, "The given binary backup zip file is not supported. Please select PgSql dump backup file.");
               ConsoleOut.println("The given binary backup zip file is not supported. Please select PgSql dump backup file.");
               throw new BackupRestoreException("The given binary backup zip file is not supported. Please select PgSql dump backup file.");
            }

            String version = props.getProperty("version");
            if (!new BackUpRestoreHandler().isCompatible(version)) {
               String msg = "The backup file is not compatible with the current build of the product you are using.";
               logger.log(Level.SEVERE, "The backup file is not compatible with the current build of the product you are using.");
               ConsoleOut.println("The backup file is not compatible with the current build of the product you are using.");
               throw new BackupRestoreException("The backup file is not compatible with the current build of the product you are using.");
            }

            if (!BackupDBUtil.isFullBackup(backupZipName, password)) {
               String fullBackupZipName = props.getProperty("fullbackup_zipname");
               if (fullBackupZipName != null && !fullBackupZipName.isEmpty() && !new File(new File(backupZipName).getParent(), fullBackupZipName).exists()) {
                  String msg = "RestoreDB failed. " + fullBackupZipName + " Dependent zip file is missing...";
                  logger.log(Level.SEVERE, msg);
                  ConsoleOut.println(msg);
                  throw new BackupRestoreException(msg);
               }
            }

            rdbp = password != null ? this.callSuper(backupZipName, password) : this.callSuper(backupZipName);
            this.checkProductStartedOnce(true);
         } else {
            if (!BackupZipUtil.isFileExistsInZip(backupZipName, "backuprestore.conf", password)) {
               String msg = "Please select a valid PgSQL backup ZIP file.";
               logger.log(Level.SEVERE, "Please select a valid PgSQL backup ZIP file.");
               ConsoleOut.println("Please select a valid PgSQL backup ZIP file.");
               throw new BackupRestoreException("Please select a valid PgSQL backup ZIP file.");
            }

            String versionx = props.getProperty("version");
            if (!new BackUpRestoreHandler().isCompatible(versionx)) {
               String msg = "The backup file is not compatible with the current build of the product you are using.";
               logger.log(Level.SEVERE, "The backup file is not compatible with the current build of the product you are using.");
               ConsoleOut.println("The backup file is not compatible with the current build of the product you are using.");
               throw new BackupRestoreException("The backup file is not compatible with the current build of the product you are using.");
            }

            rdbp = password != null ? this.callSuper(backupZipName, password) : this.callSuper(backupZipName);
            this.checkProductStartedOnce(false);
         }

         this.handleECTagRestore(rdbp);
         return rdbp;
      } catch (Throwable var8) {
         logger.log(Level.INFO, " ", var8);
         throw new BackupRestoreException(var8.getMessage());
      }
   }

   protected RestoreDBParams preRestoreDB(String backupZipName) throws BackupRestoreException {
      return this.preRestore(backupZipName, BackupDBUtil.getProperties(backupZipName), null);
   }

   private RestoreDBParams callSuper(String backupZipName) throws Throwable {
      Constructor<Lookup> methodHandlesLookupConstructor = Lookup.class.getDeclaredConstructor(Class.class);
      methodHandlesLookupConstructor.setAccessible(true);
      Lookup lookup = methodHandlesLookupConstructor.newInstance(PostgresRestoreHandler.class);
      MethodHandle handle = lookup.findSpecial(
         PostgresRestoreHandler.class, "preRestoreDB", MethodType.methodType(RestoreDBParams.class, String.class), PostgresRestoreHandler.class
      );
      return (RestoreDBParams)handle.invokeWithArguments(this, backupZipName);
   }

   protected RestoreDBParams preRestoreDB(String backupZipName, String password) throws BackupRestoreException {
      try {
         password = checkPassword(backupZipName, password);
         Properties props = BackupDBUtil.getProperties(backupZipName, password);
         return this.preRestore(backupZipName, props, password);
      } catch (Throwable var4) {
         logger.log(Level.INFO, " ", var4);
         throw new BackupRestoreException(var4.getMessage());
      }
   }

   public static String checkPassword(String backupZipName, String cipherText) throws Exception {
      String plainText = null;
      String passwordProvider = BackUpRestoreHandler.getPasswordProvider();
      boolean isDefaultPassword = false;
      Class aClass = Class.forName(passwordProvider);
      Object obj = aClass.newInstance();

      try {
         if (cipherText == null) {
            isDefaultPassword = true;
            ProductDataProvider dataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
            plainText = dataProvider.getDBBackupPassword(backupZipName, "RESTORE");
         } else {
            Method method = aClass.getMethod("getPlainText", String.class);
            plainText = (String)method.invoke(obj, cipherText);
         }
      } catch (NoSuchMethodException var9) {
         if (cipherText != null) {
            plainText = cipherText;
         }

         logger.info("No Such Method :" + var9.getMessage());
      }

      Properties props = BackupDBUtil.getProperties(backupZipName, plainText);
      if (props != null && !props.isEmpty()) {
         return plainText;
      } else {
         String msg = "The given password does not match with backup file`s password.";
         if (isDefaultPassword) {
            msg = "Default password does not match with backup file`s password. Please provide password.";
         } else if (passwordProvider.equalsIgnoreCase("com.manageengine.ads.fw.db.backup.ADSBackupPasswordProvider")) {
            ConsoleOut.println("Default password will be used if no password is provided.");
         }

         ConsoleOut.println(msg);
         logger.log(Level.INFO, msg);
         throw new BackupRestoreException(msg);
      }
   }

   private RestoreDBParams callSuper(String backupZipName, String password) throws Throwable {
      Constructor<Lookup> methodHandlesLookupConstructor = Lookup.class.getDeclaredConstructor(Class.class);
      methodHandlesLookupConstructor.setAccessible(true);
      Lookup lookup = methodHandlesLookupConstructor.newInstance(PostgresRestoreHandler.class);
      MethodHandle handle = lookup.findSpecial(
         PostgresRestoreHandler.class, "preRestoreDB", MethodType.methodType(RestoreDBParams.class, String.class, String.class), PostgresRestoreHandler.class
      );
      return (RestoreDBParams)handle.invokeWithArguments(this, backupZipName, password);
   }

   protected RestoreResult restoreDBBackup(RestoreDBParams rdbp) throws BackupRestoreException {
      try {
         return super.restoreDBBackup(rdbp);
      } catch (BackupRestoreException var4) {
         ConsoleOut.println(var4.getMessage());
         throw new BackupRestoreException(var4.getMessage());
      }
   }

   protected void postRestoreDB(RestoreDBParams rdbp) {
      super.postRestoreDB(rdbp);

      try (Connection conn = this.dataSource.getConnection()) {
         logger.log(Level.INFO, "Truncating excluded tables...");
         RelationalAPI relationalAPI = RelationalAPI.getInstance();

         try {
            logger.log(Level.INFO, "Update last backup status from running to success.");
            int backupStatus = 1;
            String sql = "UPDATE ADSBackupDBAudit SET STATUS="
               + backupStatus
               + " WHERE STATUS=(SELECT STATUS FROM ADSBackupDBAudit ORDER BY BACKUP_STARTTIME DESC LIMIT 1)";
            relationalAPI.execute(sql);
         } catch (Exception var19) {
            logger.log(Level.INFO, "Unable to update last backup status. ", (Throwable)var19);
         }

         for (String table : BackupDBUtil.getExcludedTableList(relationalAPI, conn)) {
            if (this.dbAdapter.isTablePresentInDB(conn, null, table)) {
               relationalAPI.truncateTable(table);
            } else {
               logger.log(Level.SEVERE, "Table to be truncated not found : " + table);
            }
         }
      } catch (SQLException var22) {
         logger.log(Level.INFO, "Exception during truncation of excluded tables. ", (Throwable)var22);
      }

      logger.log(Level.INFO, "Removing udt_old directory...");
      File udtOld = new File(System.getProperty("server.home") + File.separator + "conf" + File.separator + "udt_old");
      FileUtil.deleteDir(udtOld);
      File pgsqlDir = new File(System.getProperty("server.home") + File.separator + "pgsql");
      File[] dataDirs = pgsqlDir.listFiles(new FilenameFilter() {
         @Override
         public boolean accept(File dir, String name) {
            return name.startsWith("data_");
         }
      });
      if (dataDirs != null && dataDirs.length != 0) {
         logger.log(Level.INFO, "Removing old pgsql/data directory...");

         for (File dataDir : dataDirs) {
            FileUtil.deleteDir(dataDir);
         }
      }

      try {
         File srcArchiveFile = new File(
            System.getProperty("server.home")
               + File.separator
               + "tools"
               + File.separator
               + "postgres"
               + File.separator
               + "bin"
               + File.separator
               + "archive.bat"
         );
         File destArchiveFile = new File(
            System.getProperty("server.home") + File.separator + "pgsql" + File.separator + "data" + File.separator + "archive.bat"
         );
         FileUtils.copyFile(srcArchiveFile, destArchiveFile);
      } catch (Exception var17) {
         logger.log(Level.INFO, "Error in copying archive.bat file", (Throwable)var17);
      }

      RestoreDBHandler.updateLastRestoreStatus(1, false);
   }

   protected void handleECTagRestore(RestoreDBParams rdbp) throws Exception {
      FileInputStream fileInputStream = null;
      File ecTagBackupFile = new File(System.getProperty("server.home") + File.separator + "conf" + File.separator + "ectag.properties");

      try {
         String backupZip = rdbp.getSourceFile();
         List<String> list = new ArrayList<>();
         list.add(ecTagBackupFile.getName());
         this.unZip(new File(backupZip), new File(System.getProperty("server.home") + File.separator + "conf"), list, null, rdbp.getArchivePassword());
         fileInputStream = new FileInputStream(ecTagBackupFile);
         Properties properties = new Properties();
         properties.load(fileInputStream);
         if (properties.containsKey("ectag")) {
            logger.info("ECTag exists in backup");
            String ecTag = properties.getProperty("ectag");
            String currentECTag = CryptoUtil.decrypt(PersistenceInitializer.getConfigurationValue("ECTag"));
            if (!ecTag.equals(currentECTag)) {
               logger.info("ECTAg is different, going to update ectag in customer-config.xml");
               HashMap<String, String> confNameVsValue = new HashMap<>();
               confNameVsValue.put("ECTag", CryptoUtil.encrypt(ecTag));
               ConfigurationParser.writeExtendedPersistenceConfFile(confNameVsValue, null, null, null);
               logger.info("ECTag updated in customer-config.xml");
            } else {
               logger.info("ECTag is same as in the restoring product instance");
            }
         } else {
            logger.info("ECTag doesnt exist in backup");
         }
      } catch (Exception var13) {
         logger.log(Level.INFO, "", (Throwable)var13);
         throw new Exception("Problem while restoring ectag. Please contact support.");
      } finally {
         CommonUtil.closeSilently(fileInputStream);
         logger.info("Deleting ectag file" + ecTagBackupFile.delete());
      }
   }

   private void checkProductStartedOnce(boolean startDB) throws Exception {
      logger.log(Level.INFO, "Checking whether the product has been started at least once...");
      RelationalAPI relAPI = RelationalAPI.getInstance();
      DBAdapter dbAdapter = relAPI.getDBAdapter();
      String dbParamsFileName = PersistenceInitializer.getDBParamsFilePath();
      Properties dbProps = PersistenceInitializer.getDBProps(dbParamsFileName);
      if (startDB) {
         logger.log(Level.INFO, "Starting DB server...");
         dbAdapter.startDB(dbProps.getProperty("url"), dbProps.getProperty("username"), dbProps.getProperty("password"));
      }

      if (!dbAdapter.isTablePresentInDB(relAPI.getConnection(), null, "ADSProducts")) {
         dbAdapter.dropAllTables(relAPI.getConnection(), true);
         PersistenceInitializer.stopDB();
         String msg = "RestoreDB is not allowed if the product has not been started at-least once";
         logger.log(Level.SEVERE, "RestoreDB is not allowed if the product has not been started at-least once");
         ConsoleOut.println("RestoreDB is not allowed if the product has not been started at-least once");
         throw new BackupRestoreException("RestoreDB is not allowed if the product has not been started at-least once");
      } else {
         if (startDB) {
            logger.log(Level.INFO, "Stopping DB server...");
            dbAdapter.stopDB(dbProps.getProperty("url"), dbProps.getProperty("username"), dbProps.getProperty("password"));
         }
      }
   }
}
