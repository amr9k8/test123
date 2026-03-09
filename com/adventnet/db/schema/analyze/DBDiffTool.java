package com.adventnet.db.schema.analyze;

import com.adventnet.mfw.ConsoleOut;
import com.adventnet.persistence.internal.AppResources;
import java.io.File;
import java.io.FileInputStream;
import java.util.Properties;

public class DBDiffTool implements DBDiffHandler {
   public void compareSchema(String dbtype, String destinationDBParamsPath) throws Exception {
      try {
         String dbSpecificFilePath = null;
         if (dbtype != null && destinationDBParamsPath != null) {
            File dbPropsFile = new File(destinationDBParamsPath);
            if (!dbPropsFile.exists()) {
               ConsoleOut.println("DB property file [" + AppResources.SERVER_HOME + destinationDBParamsPath + "] not found...");
            } else {
               dbSpecificFilePath = dbPropsFile.getAbsolutePath();
            }
         } else {
            ConsoleOut.println("Unknown options specified");
         }

         ConsoleOut.println("Reading DB Properties from file path ::: " + dbSpecificFilePath);
         Properties props = new Properties();
         props.load(new FileInputStream(new File(dbSpecificFilePath)));
         long start = System.currentTimeMillis();
         ConsoleOut.println("Started comparing the databases..");
         SchemaAnalyzerUtil.generateDiffForDBVsDB(dbtype, props);
         long end = System.currentTimeMillis();
         ConsoleOut.println("DB compare finished in [" + (end - start) / 60L + "] seconds.");
         System.exit(0);
      } catch (Throwable var9) {
         ConsoleOut.println("\nError in generating diff. Refer logs for more details!!");
         var9.printStackTrace();
         System.exit(2016);
      }
   }

   public void compareSchemaVsTableDef() throws Exception {
      try {
         long start = System.currentTimeMillis();
         ConsoleOut.println("Started comparing the metadata and the database..");
         SchemaAnalyzerUtil.generateDiffForMetaDataVsDB();
         long end = System.currentTimeMillis();
         ConsoleOut.println("DB compare finished in [" + (end - start) / 60L + "] seconds.");
         System.exit(0);
      } catch (Throwable var5) {
         ConsoleOut.println("\nError in generating diff. Refer logs for more details!!");
         var5.printStackTrace();
         System.exit(2016);
      }
   }
}
