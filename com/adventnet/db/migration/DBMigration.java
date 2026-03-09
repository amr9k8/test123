package com.adventnet.db.migration;

import com.adventnet.db.migration.util.DBMigrationUtil;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.persistence.internal.AppResources;
import java.io.File;
import java.io.FileInputStream;
import java.util.Properties;

public class DBMigration implements DBMigrationInterface {
   public void migrateDB(String dsName, String dbPropsPath) throws Exception {
      try {
         String dbSpecificFilePath = null;
         if (dsName != null && dbPropsPath != null) {
            File dbPropsFile = new File(dbPropsPath);
            if (!dbPropsFile.exists()) {
               ConsoleOut.println("DB property file [" + AppResources.SERVER_HOME + dbPropsPath + "] not found...");
            } else {
               dbSpecificFilePath = dbPropsFile.getAbsolutePath();
            }
         } else {
            ConsoleOut.println("Unknown options specified");
         }

         ConsoleOut.println("Reading DB Properties from file path ::: " + dbSpecificFilePath);
         Properties props = new Properties();
         props.load(new FileInputStream(new File(dbSpecificFilePath)));
         DBMigrationUtil.migrateTables(dsName, props);
         ConsoleOut.println("\nDatabase migration process completed...");
         System.exit(0);
      } catch (Throwable var5) {
         ConsoleOut.println("\nDatabase migration failed !!!!!!!!");
         var5.printStackTrace();
         System.exit(2013);
      }
   }
}
