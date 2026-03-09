package com.adventnet.persistence.internal;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.archive.TableArchiverUtil;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.WritableDataObject;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.logging.Level;
import java.util.logging.Logger;

public class GetUtil {
   private static final String CLASS_NAME = GetUtil.class.getName();
   private static final Logger OUT = Logger.getLogger(CLASS_NAME);

   private GetUtil(String tableName) {
   }

   public static DataObject get(SelectQuery query) throws DataAccessException {
      return get(query, null);
   }

   public static DataObject get(SelectQuery query, Object[] values) throws DataAccessException {
      OUT.entering(CLASS_NAME, "get", query);
      WritableDataObject dob = null;
      Connection conn = null;
      DataSet dataSet = null;
      RelationalAPI relAPI = getRelationalAPI();

      try {
         conn = relAPI.getConnection();
         if (values == null) {
            dataSet = relAPI.executeQuery(query, conn);
         } else {
            dataSet = relAPI.executePreparedStmtSelect(query, conn, values);
         }

         dob = new WritableDataObject(dataSet);
      } catch (QueryConstructionException var15) {
         OUT.log(Level.FINER, "Exception occured while trying to form SQL for the SelectQuery {0}", query);
         OUT.log(Level.FINER, "Exception Stack trace:", (Throwable)var15);
         throw new DataAccessException(var15);
      } catch (SQLException var16) {
         SQLException sqle = var16;
         OUT.log(Level.FINER, "SQLException occured while trying to execute query {0}", query);
         OUT.log(Level.FINER, "Exception Stack trace:", (Throwable)var16);
         if (!PersistenceInitializer.onSAS()) {
            try {
               if (TableArchiverUtil.isArchiveEnabled()) {
                  for (Object table : query.getTableList()) {
                     relAPI.getArchiveAdapter().restoreUnArchivedInvisibleTable(((Table)table).getTableName(), conn, sqle);
                  }
               }
            } catch (Exception var14) {
               var14.printStackTrace();
            }
         }

         throw new DataAccessException(sqle);
      } finally {
         safeClose(dataSet);
         safeClose(conn);
      }

      dob.clearOperations();
      OUT.exiting(CLASS_NAME, "get", dob);
      return dob;
   }

   private static void safeClose(Connection conn) {
      try {
         if (conn != null) {
            conn.close();
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   private static void safeClose(Statement stmt) {
      try {
         if (stmt != null) {
            stmt.close();
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   private static void safeClose(DataSet ds) {
      try {
         if (ds != null) {
            ds.close();
         }
      } catch (Exception var2) {
         OUT.log(Level.FINEST, "Exception occured while closing DataSet {0}", ds);
         OUT.log(Level.FINEST, "Exception Stack trace:", (Throwable)var2);
      }
   }

   private static RelationalAPI getRelationalAPI() {
      return RelationalAPI.getInstance();
   }
}
