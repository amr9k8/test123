package com.manageengine.ads.fw.db.backup;

import com.adventnet.db.adapter.BackupRestoreException;
import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.adapter.RestoreDBParams;
import com.adventnet.db.adapter.mssql.MssqlRestoreHandler;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.mfw.ConsoleOut;
import com.manageengine.ads.fw.db.restore.RestoreDBHandler;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import java.io.File;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodType;
import java.lang.invoke.MethodHandles.Lookup;
import java.lang.reflect.Constructor;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADSMssqlRestoreHandler extends MssqlRestoreHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");

   private void preRestore(String backupZipName, Properties props, String password) throws BackupRestoreException {
      try {
         if (!BackupZipUtil.isFileExistsInZip(backupZipName, "full_index.props", password)
            && !BackupZipUtil.isFileExistsInZip(backupZipName, "incremental_index.props", password)) {
            String msg = "Please select a valid MS SQL backup ZIP file.";
            logger.log(Level.SEVERE, "Please select a valid MS SQL backup ZIP file.");
            ConsoleOut.println("Please select a valid MS SQL backup ZIP file.");
            throw new BackupRestoreException("Please select a valid MS SQL backup ZIP file.");
         } else {
            String version = props.getProperty("version");
            if (!new BackUpRestoreHandler().isCompatible(version)) {
               String msg = "The backup file is not compatible with the current build of the product you are using.";
               logger.log(Level.SEVERE, "The backup file is not compatible with the current build of the product you are using.");
               ConsoleOut.println("The backup file is not compatible with the current build of the product you are using.");
               throw new BackupRestoreException("The backup file is not compatible with the current build of the product you are using.");
            } else {
               if (!BackupDBUtil.isFullBackup(backupZipName, password)) {
                  String fullBackupZipName = props.getProperty("fullbackup_zipname");
                  if (fullBackupZipName != null && !fullBackupZipName.isEmpty() && !new File(new File(backupZipName).getParent(), fullBackupZipName).exists()) {
                     String msg = "RestoreDB failed. " + fullBackupZipName + " Dependent zip file is missing...";
                     logger.log(Level.SEVERE, msg);
                     ConsoleOut.println(msg);
                     throw new BackupRestoreException(msg);
                  }
               }

               String dbVersion = props.getProperty("dbversion");
               String currentDBVersion = this.dbInitializer.getVersion();
               if (BackupDBUtil.compareVersion(dbVersion, currentDBVersion) > 0) {
                  String msg = "Backup DB version :: " + dbVersion + "\nCurrent DB version :: " + currentDBVersion + "\nIncompatible Database version.";
                  logger.log(Level.SEVERE, msg);
                  ConsoleOut.println(msg);
                  throw new BackupRestoreException(msg);
               } else {
                  RelationalAPI relAPI = RelationalAPI.getInstance();

                  try (Connection conn = relAPI.getConnection()) {
                     DBAdapter dbAdapter = relAPI.getDBAdapter();
                     if (!dbAdapter.isTablePresentInDB(conn, null, "SeqGenState")) {
                        String msg = "RestoreDB is not allowed if the product has not been started at-least once";
                        logger.log(Level.SEVERE, "RestoreDB is not allowed if the product has not been started at-least once");
                        ConsoleOut.println("RestoreDB is not allowed if the product has not been started at-least once");
                        throw new BackupRestoreException("RestoreDB is not allowed if the product has not been started at-least once");
                     }
                  }
               }
            }
         }
      } catch (Exception var22) {
         logger.log(Level.INFO, " ", (Throwable)var22);
         throw new BackupRestoreException(var22.getMessage());
      }
   }

   protected RestoreDBParams preRestoreDB(String backupZipName) throws BackupRestoreException {
      this.preRestore(backupZipName, BackupDBUtil.getProperties(backupZipName), null);
      RestoreDBParams rdbp = null;

      try {
         Constructor<Lookup> methodHandlesLookupConstructor = Lookup.class.getDeclaredConstructor(Class.class);
         methodHandlesLookupConstructor.setAccessible(true);
         Lookup lookup = methodHandlesLookupConstructor.newInstance(MssqlRestoreHandler.class);
         MethodHandle handle = lookup.findSpecial(
            MssqlRestoreHandler.class, "preRestoreDB", MethodType.methodType(RestoreDBParams.class, String.class), MssqlRestoreHandler.class
         );
         rdbp = (RestoreDBParams)handle.invokeWithArguments(this, backupZipName);
      } catch (Throwable var6) {
         logger.log(Level.INFO, " ", var6);
      }

      return rdbp;
   }

   protected RestoreDBParams preRestoreDB(String backupZipName, String password) throws BackupRestoreException {
      RestoreDBParams rdbp = null;

      try {
         password = ADSPostgresRestoreHandler.checkPassword(backupZipName, password);
         Properties props = BackupDBUtil.getProperties(backupZipName, password);
         this.preRestore(backupZipName, props, password);
         Constructor<Lookup> methodHandlesLookupConstructor = Lookup.class.getDeclaredConstructor(Class.class);
         methodHandlesLookupConstructor.setAccessible(true);
         Lookup lookup = methodHandlesLookupConstructor.newInstance(MssqlRestoreHandler.class);
         MethodHandle handle = lookup.findSpecial(
            MssqlRestoreHandler.class, "preRestoreDB", MethodType.methodType(RestoreDBParams.class, String.class, String.class), MssqlRestoreHandler.class
         );
         rdbp = (RestoreDBParams)handle.invokeWithArguments(this, backupZipName, password);
      } catch (Throwable var8) {
         logger.log(Level.INFO, " ", var8);
      }

      return rdbp;
   }

   protected void postRestoreDB(RestoreDBParams rdbp) {
      super.postRestoreDB(rdbp);

      try (Connection conn = this.dataSource.getConnection()) {
         logger.log(Level.INFO, "Truncating excluded tables...");
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         logger.log(Level.INFO, "Update last backup status from running to success.");
         int backupStatus = 1;
         String sql = "UPDATE ADSBackupDBAudit SET STATUS="
            + backupStatus
            + " WHERE STATUS=(SELECT TOP 1 STATUS FROM ADSBackupDBAudit ORDER BY BACKUP_STARTTIME DESC)";
         relationalAPI.execute(sql);

         for (String table : BackupDBUtil.getExcludedTableList(relationalAPI, conn)) {
            if (this.dbAdapter.isTablePresentInDB(conn, null, table)) {
               relationalAPI.truncateTable(table);
            } else {
               logger.log(Level.SEVERE, "Table to be truncated not found : " + table);
            }
         }
      } catch (SQLException var20) {
         logger.log(Level.INFO, "Exception during truncation of excluded tables. ", (Throwable)var20);
      }

      File udtOld = new File(System.getProperty("server.home") + File.separator + "conf" + File.separator + "udt_old");
      FileUtil.deleteDir(udtOld);
      RestoreDBHandler.updateLastRestoreStatus(1, false);
   }
}
