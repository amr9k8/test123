package com.manageengine.ads.fw.common.db.datasource;

import com.adventnet.customview.CustomViewManager;
import com.adventnet.customview.CustomViewRequest;
import com.adventnet.customview.ViewData;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.model.table.CVTableModel;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.constants.SearchCondition;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DBDataSource {
   private static final int MAX_LIMIT = 8000;
   private static final Logger LOGGER = Logger.getLogger(DBDataSource.class.getName());

   public static LinkedList<HashMap<Column, Object>> getRows(SelectQuery selectQuery, int offset, int limit) throws Exception {
      LinkedList<HashMap<Column, Object>> table = new LinkedList<>();
      if (limit == 0) {
         return table;
      } else if (selectQuery == null) {
         throw BaseStatusCode.getBaseStatusCode(7427);
      } else {
         if (limit > 8000) {
            limit = 8000;
         }

         selectQuery.setRange(new Range(offset, limit));
         loadRequestResult(selectQuery, table);
         return table;
      }
   }

   public static KeyBasedSearchResult getKeyBasedSearchResult(
      Column searchColumn, String condnString, SelectQuery selectQuery, Column conditionColumn, Locale locale, int offset, int limit
   ) throws Exception {
      return getKeyBasedSearchResult(searchColumn, condnString, selectQuery, conditionColumn, locale, offset, limit, SearchCondition.CONTAINS_IGNORE_CASE);
   }

   public static KeyBasedSearchResult getKeyBasedSearchResult(
      Column searchColumn,
      String condnString,
      SelectQuery selectQuery,
      Column conditionColumn,
      Locale locale,
      int offset,
      int limit,
      SearchCondition searchCondition
   ) throws Exception {
      return getKeyBasedSearchResult(searchColumn, condnString, selectQuery, conditionColumn, locale, offset, limit, searchCondition, false);
   }

   public static KeyBasedSearchResult getKeyBasedSearchResult(
      Column searchColumn,
      String condnString,
      SelectQuery selectQuery,
      Column conditionColumn,
      Locale locale,
      int offset,
      int limit,
      SearchCondition searchCondition,
      boolean uniqueResults
   ) throws Exception {
      if (limit == 0) {
         return KeyBasedSearchResult.getEmptyResultSet();
      } else if (selectQuery == null) {
         throw BaseStatusCode.getBaseStatusCode(7427);
      } else {
         if (limit > 8000) {
            limit = 8000;
         }

         if (selectQuery.getSortColumns().isEmpty()) {
            selectQuery.addSortColumn(new SortColumn(searchColumn, true));
         }

         SelectQuery modifiedQuery = (SelectQuery)selectQuery.clone();
         KeyBasedSearchResult initialSearchResult = getKeyBasedSearchList(
            modifiedQuery, searchColumn, condnString, conditionColumn, locale, offset, limit, searchCondition, uniqueResults
         );
         if (initialSearchResult.isEmpty()) {
            return KeyBasedSearchResult.getEmptyResultSet();
         } else {
            Criteria derivedCriteria = new Criteria(searchColumn, initialSearchResult.getSearchedList().toArray(), 8);
            selectQuery.setRange(new Range(0, limit));
            setCombinedCriteria(selectQuery, derivedCriteria);
            LinkedList<HashMap<Column, Object>> table = new LinkedList<>();
            loadRequestResult(selectQuery, table);
            initialSearchResult.setResultList(table);
            return initialSearchResult;
         }
      }
   }

   @Deprecated
   private static KeyBasedSearchResult getKeyBasedSearchList(
      SelectQuery modifiedQuery,
      Column searchColumn,
      String condnString,
      Column conditionColumn,
      Locale locale,
      int offset,
      int limit,
      SearchCondition searchCondition,
      boolean uniqueResults
   ) {
      for (Column column : (ArrayList)modifiedQuery.getSelectColumns()) {
         modifiedQuery.removeSelectColumn(column);
      }

      modifiedQuery.addSelectColumn(searchColumn);
      modifiedQuery.addSelectColumn(conditionColumn);
      Criteria notnullCriteria = new Criteria(searchColumn, null, 1);
      setCombinedCriteria(modifiedQuery, notnullCriteria);
      List<String> resultString = new ArrayList<>();
      Set<String> resultSet = new HashSet<>();
      Set<String> countSet = new HashSet<>();
      Connection connection = null;
      DataSet dataset = null;
      long totalCount = 0L;

      try {
         ADSResourceBundle resourceBundle = I18N.getInstance().getBundle(locale);
         String derivedString = condnString.toLowerCase();
         connection = DBUtilHandler.getRelationalAPI().getConnection();
         dataset = DBUtilHandler.executeQuery(modifiedQuery, connection);
         int counter = 1;

         while (dataset.next()) {
            String key = dataset.getValue(1).toString();
            Boolean condition = true;
            if (dataset.isBoolean(2)) {
               condition = (Boolean)dataset.getValue(2);
            }

            String value = condition ? resourceBundle.getString(key) : key;
            if (searchCondition.applyCondition(value, derivedString)) {
               if (uniqueResults) {
                  countSet.add(key);
                  if (offset <= countSet.size() && resultSet.size() <= limit) {
                     resultSet.add(key);
                  }
               } else {
                  if (offset > counter) {
                     counter++;
                  } else if (resultString.size() <= limit) {
                     resultString.add(key);
                  }

                  totalCount++;
               }
            }
         }
      } catch (Exception var27) {
         LOGGER.log(Level.SEVERE, "Exception while getting Search List based on Key", (Throwable)var27);
      } finally {
         closeResultSetOrDataSet(null, dataset);
         closeStmtAndConnection(null, connection);
      }

      if (uniqueResults) {
         resultString = new ArrayList<>();
         resultString.addAll(resultSet);
         totalCount = countSet.size();
      }

      return new KeyBasedSearchResult(resultString, totalCount);
   }

   private static void setCombinedCriteria(SelectQuery selectQuery, Criteria derivedCriteria) {
      Criteria existingCriteria = selectQuery.getCriteria();
      if (existingCriteria == null) {
         selectQuery.setCriteria(derivedCriteria);
      } else {
         selectQuery.setCriteria(existingCriteria.and(derivedCriteria));
      }
   }

   public static int loadArchiveRequestResult(String originalTable, SelectQuery selectQuery, LinkedList<HashMap<Column, Object>> table) throws Exception {
      DataSet dataSet = null;
      Connection connection = null;
      int totalRows = 0;

      try {
         RelationalAPI relapi = DBUtilHandler.getRelationalAPI();
         connection = relapi.getConnection();
         String query = relapi.getDBAdapter().getSQLGenerator().getSQLForSelect(selectQuery);
         dataSet = relapi.executeQuery(query, connection);

         while (dataSet.next()) {
            HashMap<Column, Object> singleRow = new HashMap<>();
            List<Column> columnList = selectQuery.getSelectColumns();

            for (int columnIndex = 0; columnIndex < columnList.size(); columnIndex++) {
               Column column = columnList.get(columnIndex);
               Column modified = Column.getColumn(originalTable, column.getColumnName(), column.getColumnAlias());
               singleRow.put(modified, dataSet.getValue(column.getColumnAlias()));
            }

            totalRows++;
            table.add(singleRow);
         }
      } finally {
         closeResultSetOrDataSet(null, dataSet);
         closeStmtAndConnection(null, connection);
      }

      return totalRows;
   }

   public static int loadRequestResult(SelectQuery selectQuery, LinkedList<HashMap<Column, Object>> table) throws Exception {
      CustomViewRequest customViewRequest = new CustomViewRequest(selectQuery);
      CustomViewManager customViewManager = ObjectFactory.getInstance().getDBAdapter().getCustomViewManager();
      ViewData viewData = customViewManager.getData(customViewRequest);
      CVTableModel model = (CVTableModel)viewData.getModel();
      int rowcount = model.getRowCount();

      for (int rowIndex = 0; rowIndex < rowcount; rowIndex++) {
         HashMap<Column, Object> singleRow = new HashMap<>();
         Column[] columnList = model.getColumns();

         for (int columnIndex = 0; columnIndex < columnList.length; columnIndex++) {
            singleRow.put(columnList[columnIndex], model.getValueAt(rowIndex, columnIndex));
         }

         table.add(singleRow);
      }

      return rowcount;
   }

   public static void closeStmtAndConnection(Statement stmt, Connection con) {
      try {
         if (stmt != null) {
            stmt.close();
         }
      } catch (Exception var4) {
         LOGGER.info("Exception while closing the statement");
      }

      try {
         if (con != null) {
            con.close();
         }
      } catch (Exception var3) {
         LOGGER.info("Exception while closing the connection");
      }
   }

   public static void closeResultSetOrDataSet(ResultSet rs, DataSet ds) {
      try {
         if (rs != null) {
            rs.close();
         }
      } catch (Exception var4) {
         LOGGER.info("Exception while closing Resultset");
      }

      try {
         if (ds != null) {
            ds.close();
         }
      } catch (Exception var3) {
         LOGGER.info("Exception while closing DataSet");
      }
   }
}
