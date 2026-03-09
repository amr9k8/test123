package com.manageengine.ads.fw.common.db;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.Row;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RelationalAPIImpl implements RelationalAPIAdapter {
   private static final Logger LOGGER = Logger.getLogger(RelationalAPIImpl.class.getName());

   @Override
   public long getTotalCount(SelectQuery passedQuery) {
      Object dummyValue = getTotalCountFromQuery(passedQuery, null, "*", false);
      return dummyValue == null ? -1L : Long.parseLong(dummyValue.toString());
   }

   @Override
   public long getRowCount(SelectQuery passedQuery) {
      Object dummyValue = getCount(passedQuery);
      return dummyValue == null ? -1L : Long.parseLong(dummyValue.toString());
   }

   @Override
   public long getTotalCount(SelectQuery passedQuery, String tableName, String columnName, boolean isDistinct) {
      Object dummyValue = getTotalCountFromQuery(passedQuery, tableName, columnName, isDistinct);
      return dummyValue == null ? -1L : Long.parseLong(dummyValue.toString());
   }

   public static Object getTotalCountFromQuery(SelectQuery passedQuery, String tableName, String columnName, boolean isDistinct) {
      if (passedQuery == null) {
         throw new IllegalArgumentException("Invalid  parameter");
      } else {
         SelectQuery selectQuery = (SelectQuery)passedQuery.clone();

         for (SortColumn column : (ArrayList)selectQuery.getSortColumns()) {
            selectQuery.removeSortColumn(column);
         }

         for (Column column : (ArrayList)selectQuery.getSelectColumns()) {
            selectQuery.removeSelectColumn(column);
         }

         if (isDistinct) {
            selectQuery.addSelectColumn(Column.getColumn(tableName, columnName).distinct().count());
         } else {
            selectQuery.addSelectColumn(Column.getColumn(tableName, columnName).count());
         }

         if (selectQuery.getGroupByClause() != null && selectQuery.getGroupByClause().getCriteriaForHavingClause() != null) {
            Set<Column> havingClauseColumnsSet = getHavingClauseColumns(
               selectQuery.getGroupByClause().getCriteriaForHavingClause().toString(), selectQuery.getTableList()
            );
            List<Column> havingClauseColumns = new ArrayList<>();
            havingClauseColumns.addAll(havingClauseColumnsSet);
            selectQuery.addSelectColumns(havingClauseColumns);
         }

         return getCount(selectQuery);
      }
   }

   private static Set<Column> getHavingClauseColumns(String havingClauseString, List<Table> tableList) {
      Set<Column> havingClauseColumns = new LinkedHashSet<>();

      for (Table table : tableList) {
         String tableName = table.getTableName();
         String patternString = "(" + tableName + ".)[A-Z_]+";
         Pattern p = Pattern.compile(patternString);
         Matcher m = p.matcher(havingClauseString);

         while (m.find()) {
            String clauseColumn = m.group().split("[.]", 0)[1];
            havingClauseColumns.add(new Column(tableName, clauseColumn));
         }
      }

      return havingClauseColumns;
   }

   public static Object getCount(SelectQuery selectQuery) {
      Connection conn = null;
      Object count = null;
      DataSet ds = null;

      Integer rowCount;
      try {
         RelationalAPI relapi = RelationalAPI.getInstance();
         conn = relapi.getConnection();
         ds = relapi.executeQuery(selectQuery, conn);
         if (ds.next()) {
            if (selectQuery.getGroupByClause() == null) {
               count = ds.getValue(1);
            } else {
               int rowCountx = 1;

               while (ds.next()) {
                  rowCountx++;
               }

               count = rowCountx;
            }

            return count;
         }

         rowCount = 0;
      } catch (QueryConstructionException var10) {
         LOGGER.log(Level.SEVERE, "QueryConstructionException while getting count", (Throwable)var10);
         return count;
      } catch (SQLException var11) {
         LOGGER.log(Level.SEVERE, "SQLException while getting count", (Throwable)var11);
         return count;
      } finally {
         safeClose(null, ds, null, null, conn);
      }

      return rowCount;
   }

   @Override
   public RelationalAPI getRelationalAPI() {
      return RelationalAPI.getInstance();
   }

   @Override
   public Object generateUniqueId(String tableName, String columnName) throws DataAccessException {
      Row row = new Row(tableName);
      DataAccess.generateValues(row);
      return row.get(columnName);
   }

   @Override
   public DataSet executeQuery(SelectQuery sql, Connection connection) {
      try {
         return RelationalAPI.getInstance().executeQuery(sql, connection);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in  executeQuery(SelectQuery sql, Connection connection): ", (Throwable)var4);
         return null;
      }
   }

   @Override
   public DataSet executeQuery(String sql, Connection connection) {
      try {
         return RelationalAPI.getInstance().executeQuery(sql, connection);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in executeQuery(String sql, Connection connection): ", (Throwable)var4);
         return null;
      }
   }

   protected static void safeClose(ResultSet rs, DataSet ds, Statement stmt, PreparedStatement pStmt, Connection con) {
      try {
         if (rs != null) {
            rs.close();
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occurred during result set close", (Throwable)var10);
         ResultSet var11 = null;
      }

      try {
         if (ds != null) {
            ds.close();
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occurred during dataset close", (Throwable)var9);
         DataSet var12 = null;
      }

      try {
         if (stmt != null) {
            stmt.close();
         }
      } catch (Exception var8) {
         Statement var13 = null;
         LOGGER.log(Level.SEVERE, "Exception occurred during statement close", (Throwable)var8);
      }

      try {
         if (pStmt != null) {
            pStmt.close();
         }
      } catch (Exception var7) {
         PreparedStatement var14 = null;
         LOGGER.log(Level.SEVERE, "Exception occurred during prepared statement close", (Throwable)var7);
      }

      try {
         if (con != null) {
            con.close();
         }
      } catch (Exception var6) {
         Connection var15 = null;
         LOGGER.log(Level.SEVERE, "Exception occurred during connection close", (Throwable)var6);
      }
   }
}
