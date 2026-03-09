package com.adventnet.db.adapter.mysql;

import com.adventnet.db.adapter.UUIDDTAdapter;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MysqlUuidDTAdapter extends UUIDDTAdapter {
   private static final Logger LOGGER = Logger.getLogger(MysqlUuidDTAdapter.class.getName());

   @Override
   public void validateVersion(Connection conn) {
      try {
         DatabaseMetaData dbm = conn.getMetaData();
         String version = dbm.getDatabaseProductVersion();
         String[] versionDetails = version.split("\\.");
         LOGGER.log(Level.INFO, "Mysql version : {0}", version);
         int majorVersion = Integer.parseInt(versionDetails[0]);
         int minorVersion = Integer.parseInt(versionDetails[1]);
         if (majorVersion < 4) {
            throw new UnsupportedOperationException("This version of Mysql :: " + version + " is not supported for UUID");
         }

         if (minorVersion < 0) {
            throw new UnsupportedOperationException("This version of Mysql :: " + version + " is not supported for UUID");
         }

         LOGGER.log(Level.INFO, "This version of Mysql :: {0} is supported for UUID", version);
      } catch (SQLException var7) {
         LOGGER.log(Level.INFO, "Unable to validate version for UUID");
         var7.printStackTrace();
      }
   }

   @Override
   public byte[] getBytes(Object value) {
      return value.toString().getBytes();
   }

   @Override
   public int getJavaSQLType() {
      return 1111;
   }

   @Override
   public int getJavaSQLTypeForCriteriaValue() {
      return 1;
   }
}
