package com.manageengine.adssp.server.db.util;

import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.PersistenceInitializer;
import com.manageengine.adssp.server.util.StringUtil;
import java.io.Closeable;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class QueryUtil {
   private static Logger logger = Logger.getLogger(QueryUtil.class.getName());
   private static final String CURRENT_DB_INSTANCE = PersistenceInitializer.getConfigurationValue("DBName");
   private static final HashMap<String, String> DB_VS_ESCAPE_CHARS_LIKE_COMPARATOR = new HashMap<>();
   private static final HashMap<String, String> DB_VS_ESCAPE_CHARS_EQUAL_COMPARATOR = new HashMap<>();

   public static int getRowsCount(String query) {
      Connection connection = null;
      Statement statement = null;
      ResultSet resultSet = null;
      Integer count = 0;

      try {
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         statement = connection.createStatement();
         query = escape(query);
         resultSet = executeQuery("Report Count", statement, query);

         while (resultSet.next()) {
            count = resultSet.getInt(1);
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }

            if (resultSet != null) {
               resultSet.close();
            }

            if (statement != null) {
               statement.close();
            }
         } catch (SQLException var13) {
            var13.printStackTrace();
         }
      }

      return count;
   }

   public static void executeSingleQuery(String name, String query) {
      Connection connection = null;
      Statement statement = null;

      try {
         connection = RelationalAPI.getInstance().getConnection();
         statement = connection.createStatement();
         logger.log(Level.INFO, "Executing Query [{0} for [{1}]]: " + new Object[]{name, query});
         statement.execute(query);
      } catch (Exception var13) {
         logger.log(Level.INFO, "Problem while executing the query: " + query);
         var13.printStackTrace();
      } finally {
         try {
            if (statement != null) {
               statement.close();
            }

            if (connection != null) {
               connection.close();
            }
         } catch (Exception var12) {
            var12.printStackTrace();
         }
      }
   }

   private static String escape(String query) {
      return query.replaceAll("\"", "&quot;");
   }

   public static String mySqlCritEscape(String critString) {
      if (critString == null) {
         return null;
      } else {
         if (critString.contains("\\") || critString.contains("%") || critString.contains("*") || critString.contains("[") || critString.contains("]")) {
            critString = critString.replaceAll("\\\\", "\\\\\\\\\\\\\\\\")
               .replaceAll("%", "\\\\\\\\%")
               .replaceAll("\\*", "\\\\*")
               .replaceAll("\\[", "\\\\[")
               .replaceAll("\\]", "\\\\]")
               .replaceAll("_", "\\\\\\\\_");
         }

         return StringUtil.queryEscape(critString);
      }
   }

   public static String criteriaEscape(String critString) {
      String dbServerName = PersistenceInitializer.getConfigurationValue("DBName");
      if (critString == null) {
         return null;
      } else {
         if (critString.contains("\\")
            || critString.contains("%")
            || critString.contains("*")
            || critString.contains("[")
            || critString.contains("]")
            || critString.contains("_")) {
            if (dbServerName.equals("mssql")) {
               critString = critString.replaceAll("\\[", "[[]")
                  .replaceAll("\\\\", "[\\\\]")
                  .replaceAll("%", "[%]")
                  .replaceAll("\\*", "[*]")
                  .replaceAll("\\_", "[_]");
            } else {
               critString = critString.replaceAll("\\\\", "\\\\\\\\")
                  .replaceAll("%", "\\\\%")
                  .replaceAll("\\*", "\\\\*")
                  .replaceAll("\\[", "\\\\[")
                  .replaceAll("\\]", "\\\\]")
                  .replaceAll("\\_", "\\\\_");
            }
         }

         return StringUtil.queryEscape(critString);
      }
   }

   public static String mickeyCriteriaEscape(String critString) {
      try {
         if (critString != null) {
            critString = critString.replaceAll("\\\\", "\\\\\\\\").replaceAll("\\*", "\\\\*").replaceAll("\\?", "\\\\?");
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return critString;
   }

   public static ResultSet executeQuery(String name, Statement statement, String sql) throws Exception {
      return executeQuery(name, statement, sql, true);
   }

   public static ResultSet executeQuery(String name, Statement statement, String sql, Boolean esc) throws Exception {
      ResultSet resultSet = null;

      try {
         long queryTime = System.currentTimeMillis();
         if (esc) {
            sql = escape(sql);
         }

         logger.log(Level.FINE, "Executing query [{0}] for [{1}]", new Object[]{sql, name});
         resultSet = statement.executeQuery(sql);
         queryTime = System.currentTimeMillis() - queryTime;
         logger.log(Level.FINE, "Time taken for executing query [{0}] for [{1}] time taken is [{2}]", new Object[]{sql, name, new Long(queryTime)});
         return resultSet;
      } catch (Exception var7) {
         logger.log(Level.INFO, "executeQuery exception... SQL is " + sql);
         var7.printStackTrace();
         throw new Exception(var7);
      }
   }

   public static int executeUpdate(String name, Statement stmt, String sql) throws Exception {
      int count = 0;

      try {
         long intime2 = System.currentTimeMillis();
         logger.log(Level.FINE, "Executing query [{0}] for [{1}]", new Object[]{sql, name});
         boolean result = stmt.execute(sql);
         if (!result) {
            count = stmt.getUpdateCount();
         }

         intime2 = System.currentTimeMillis() - intime2;
         logger.log(Level.INFO, "Time taken for executing query [{0}] for [{1}] time taken is [{2}]", new Object[]{sql, name, new Long(intime2)});
         return count;
      } catch (Exception var7) {
         logger.log(Level.INFO, "executeUpdate exception... SQL is " + sql);
         var7.printStackTrace();
         throw new Exception(var7);
      }
   }

   public static int getQueryResultCount(SelectQuery query) {
      int count = 0;
      DataSet dataSet = null;
      Connection connection = null;

      try {
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         SelectQuery sq = new SelectQueryImpl((Table)query.getTableList().get(0));

         for (Join j : query.getJoins()) {
            sq.addJoin(j);
         }

         sq.setCriteria(query.getCriteria());
         Column countColumn = new Column(null, "*");
         countColumn.setColumnAlias("COUNT_COLUMN");
         sq.addSelectColumn(countColumn.count());
         dataSet = relationalAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            count = (Integer)dataSet.getValue(1);
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      } finally {
         safeClose(connection, dataSet);
      }

      return count;
   }

   public static void safeClose(Connection connection, DataSet... dataSets) {
      safeClose(connection);

      for (DataSet dataSet : dataSets) {
         safeClose(dataSet);
      }
   }

   public static void safeClose(ResultSet rs, Statement stmt, Connection con) {
      safeClose(rs, null, stmt, null, con);
   }

   public static void safeClose(ResultSet rs, DataSet ds, Statement stmt, PreparedStatement pStmt, Connection con) {
      safeClose(rs);
      safeClose(stmt);
      safeClose(pStmt);
      safeClose(con);
      safeClose(ds);
   }

   public static void safeClose(AutoCloseable closeable) {
      if (closeable != null) {
         try {
            closeable.close();
         } catch (Exception var2) {
            AutoCloseable var3 = null;
         }
      }
   }

   public static void safeClose(Closeable closeable) {
      if (closeable != null) {
         try {
            closeable.close();
         } catch (Exception var2) {
            Closeable var3 = null;
         }
      }
   }

   public static void safeClose(DataSet closeable) {
      if (closeable != null) {
         try {
            closeable.close();
         } catch (Exception var2) {
            DataSet var3 = null;
         }
      }
   }

   public static String getDecryptSQL(String tableName, String columnName, String dataType, boolean appendTableColumnName) {
      DBAdapter dbAdapter = RelationalAPI.getInstance().getDBAdapter();
      Column col = new Column(tableName, columnName);
      ColumnDefinition colDef = new ColumnDefinition();
      colDef.setDataType(dataType);
      colDef.setColumnName(columnName);
      col.setDefinition(colDef);
      return dbAdapter.getSQLGenerator().getDBSpecificDecryptionString(col, appendTableColumnName ? tableName + "." + columnName : columnName);
   }

   public static String escapeDBSpecificSpecialChars(String valueStr, int comparator) {
      if (valueStr == null) {
         return null;
      } else {
         if (comparator == 0 && "mssql".equalsIgnoreCase(CURRENT_DB_INSTANCE) && valueStr.contains("\\")) {
            valueStr = valueStr.replaceAll("\\\\", DB_VS_ESCAPE_CHARS_EQUAL_COMPARATOR.get(CURRENT_DB_INSTANCE));
         } else if (comparator == 2 || comparator == 11) {
            if (valueStr.contains("\\")) {
               valueStr = valueStr.replaceAll("\\\\", DB_VS_ESCAPE_CHARS_LIKE_COMPARATOR.get(CURRENT_DB_INSTANCE));
            }

            valueStr = escapeDBWildCard(valueStr);
            valueStr = escapeWildCard(valueStr);
            if ("mssql".equalsIgnoreCase(CURRENT_DB_INSTANCE) && valueStr.contains(String.valueOf('['))) {
               valueStr = escapeSquareBracket(valueStr);
            }
         }

         return StringUtil.queryEscape(valueStr);
      }
   }

   private static String escapeDBWildCard(String valueStr) {
      valueStr = valueStr.replaceAll("%", "\\\\%");
      return valueStr.replaceAll("_", "\\\\_");
   }

   private static String escapeWildCard(String valueStr) {
      valueStr = valueStr.replaceAll("\\*", "%");
      return valueStr.replaceAll("\\?", "_");
   }

   private static String escapeSquareBracket(String value) {
      if (value.contains("[")) {
         value = value.replaceAll("\\[", "\\\\[");
      }

      return value;
   }

   static {
      DB_VS_ESCAPE_CHARS_LIKE_COMPARATOR.put("mysql", "\\\\\\\\\\\\\\\\");
      DB_VS_ESCAPE_CHARS_LIKE_COMPARATOR.put("mssql", "\\\\\\\\");
      DB_VS_ESCAPE_CHARS_LIKE_COMPARATOR.put("postgres", "\\\\\\\\");
      DB_VS_ESCAPE_CHARS_EQUAL_COMPARATOR.put("mysql", "\\\\\\\\");
      DB_VS_ESCAPE_CHARS_EQUAL_COMPARATOR.put("postgres", "\\\\");
   }
}
