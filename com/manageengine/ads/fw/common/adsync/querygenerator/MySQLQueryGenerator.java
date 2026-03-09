package com.manageengine.ads.fw.common.adsync.querygenerator;

import com.manageengine.ads.fw.common.db.DBHandler;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MySQLQueryGenerator extends SQLGenerator {
   private static final Logger LOGGER = Logger.getLogger(MySQLQueryGenerator.class.getName());

   @Override
   public String loadDataQuery(
      String targetTableName, String columnOrder, String filePath, String fieldTerminator, String lineTerminator, String encloseChar, String escapeChar
   ) throws SQLException {
      LOGGER.log(Level.INFO, "Entering query construction for file dump");
      StringBuilder loadDataBuffer = new StringBuilder();
      loadDataBuffer.append("load data local infile ");
      loadDataBuffer.append("'");
      loadDataBuffer.append(filePath);
      loadDataBuffer.append("'");
      loadDataBuffer.append(" into table ");
      loadDataBuffer.append(targetTableName);
      if (fieldTerminator != null) {
         loadDataBuffer.append(" fields terminated by ");
         loadDataBuffer.append("'");
         loadDataBuffer.append(fieldTerminator);
         loadDataBuffer.append("'");
      }

      if (escapeChar != null) {
         loadDataBuffer.append(" escaped by ");
         loadDataBuffer.append("'");
         loadDataBuffer.append(escapeChar);
         loadDataBuffer.append("'");
      }

      if (encloseChar != null) {
         loadDataBuffer.append(" ENCLOSED BY ");
         loadDataBuffer.append("'");
         loadDataBuffer.append(encloseChar);
         loadDataBuffer.append("'");
      }

      if (lineTerminator != null) {
         loadDataBuffer.append(" lines terminated by ");
         loadDataBuffer.append("'");
         loadDataBuffer.append(lineTerminator);
         loadDataBuffer.append("'");
      }

      if (columnOrder != null) {
         loadDataBuffer.append(" (");
         StringTokenizer columns = new StringTokenizer(columnOrder, ",");
         loadDataBuffer.append(targetTableName).append(".").append(columns.nextToken());

         while (columns.hasMoreTokens()) {
            loadDataBuffer.append(",").append(targetTableName).append(".").append(columns.nextToken());
         }

         loadDataBuffer.append(")");
      }

      return loadDataBuffer.toString();
   }

   @Override
   public void dumpDatainTable(String sql, String filePath) throws Exception {
      try (
         Connection connection = DBHandler.getRelationalAPI().getConnection();
         Statement statement = connection.createStatement();
      ) {
         statement.execute(sql);
      } catch (Exception var35) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var35);
         throw new Exception("file dump failed for " + filePath);
      }
   }
}
