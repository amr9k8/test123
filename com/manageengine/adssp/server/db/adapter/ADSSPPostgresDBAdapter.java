package com.manageengine.adssp.server.db.adapter;

import com.adventnet.persistence.PersistenceInitializer;
import com.manageengine.ads.fw.db.adapter.ADSPostgresDBAdapter;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADSSPPostgresDBAdapter extends ADSPostgresDBAdapter {
   private static Logger logger = Logger.getLogger(ADSSPPostgresDBAdapter.class.getName());
   public static final Float MAX_DB_VERSION_EXCLUSIVE = 16.0F;
   public static final Float MIN_DB_VERSION_INCLUSIVE = 10.0F;

   public boolean validateVersion(Connection con) {
      try {
         DatabaseMetaData dbm = con.getMetaData();
         logger.log(Level.INFO, "Postgres version ::: {0}", dbm.getDatabaseProductVersion());
         Float dbVer = new Float(dbm.getDatabaseMajorVersion() + "." + dbm.getDatabaseMinorVersion());
         return dbVer < MIN_DB_VERSION_INCLUSIVE ? true : super.validateVersion(con);
      } catch (SQLException var4) {
         var4.printStackTrace();
         return false;
      }
   }

   protected void startAndCheckDBServer(String connectionURL, String userName, String password, int port) throws IOException {
      try {
         if (!this.dbProps.containsKey("url")) {
            Properties dbProps = PersistenceInitializer.getDBProps(PersistenceInitializer.getDBParamsFilePath());
            if (dbProps != null && dbProps.containsKey("superuser_pass")) {
               this.dbProps.put("superuser_pass", dbProps.getProperty("superuser_pass"));
            }
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "Exception while getting superuser password", (Throwable)var9);
      } finally {
         super.startAndCheckDBServer(connectionURL, userName, password, port);
      }
   }
}
