package com.manageengine.ads.fw.common.adsync.querygenerator;

import com.manageengine.ads.fw.common.adsync.handler.ADSyncDBDumpInterface;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.io.BufferedReader;
import java.io.FileReader;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.postgresql.copy.CopyManager;
import org.postgresql.core.BaseConnection;

public class PostGreSQLQueryGenerator extends SQLGenerator {
   private static final Logger LOGGER = Logger.getLogger(PostGreSQLQueryGenerator.class.getName());

   @Override
   public String loadDataQuery(
      String targetTableName, String columnOrder, String filePath, String fieldTerminator, String lineTerminator, String encloseChar, String escapeChar
   ) throws SQLException {
      LOGGER.log(Level.INFO, "Entering query construction for file dump");
      StringBuilder loadDataBuffer = new StringBuilder();
      loadDataBuffer.append("COPY ");
      loadDataBuffer.append(targetTableName);
      if (columnOrder != null) {
         loadDataBuffer.append(" (").append(columnOrder).append(")");
      }

      loadDataBuffer.append(" FROM STDIN ");
      if (fieldTerminator != null) {
         loadDataBuffer.append("DELIMITER E'");
         loadDataBuffer.append(fieldTerminator);
         loadDataBuffer.append("'");
         loadDataBuffer.append(" CSV");
         if (escapeChar != null) {
            loadDataBuffer.append(" ESCAPE ");
            loadDataBuffer.append("'");
            loadDataBuffer.append(escapeChar);
            loadDataBuffer.append("'");
         } else {
            loadDataBuffer.append(" ESCAPE ");
            loadDataBuffer.append("'\\'");
         }

         loadDataBuffer.append(" NULL '\\N' ");
      }

      return loadDataBuffer.toString();
   }

   @Override
   public void dumpDatainTable(String sql, String filePath) throws Exception {
      LOGGER.log(Level.INFO, "dumping data into table from file: {0} ", new Object[]{filePath});
      Connection connection = null;
      BufferedReader freader = null;

      try {
         connection = ObjectFactory.getInstance().getDBAdapter().getRelationalApi().getConnection();
         freader = new BufferedReader(new FileReader(filePath));
         CopyManager copyManager = new CopyManager(
            (BaseConnection)((ADSyncDBDumpInterface)ObjectFactory.getInstance().getImpl("ADSYNC_DBHANDLER", true)).getBaseConnection(connection)
         );
         long rowCount = copyManager.copyIn(sql, freader);
         LOGGER.log(Level.INFO, "no of Rows inserted  : {0} ", new Object[]{rowCount});
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception occurred with e : ", (Throwable)var11);
         throw new Exception("file dump failed for " + filePath);
      } finally {
         if (connection != null) {
            connection.close();
         }

         if (freader != null) {
            freader.close();
         }
      }
   }
}
