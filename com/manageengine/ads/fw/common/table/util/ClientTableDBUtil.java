package com.manageengine.ads.fw.common.table.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.manageengine.ads.fw.common.table.handler.ClientTableDBHandler;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ClientTableDBUtil {
   public static Criteria getCriteriaForDate(String tableName, String columnName, JSONArray dateRange, int query) throws JSONException {
      return getCriteriaForDate(Column.getColumn(tableName, columnName), dateRange, query);
   }

   public static Criteria getCriteriaForDate(Column tableCol, JSONArray dateRange, int query) throws JSONException {
      Criteria subCrit = null;
      Object[] dateRangeArr = new Object[dateRange.length()];

      for (int i = 0; i < dateRange.length(); i++) {
         dateRangeArr[i] = dateRange.get(i);
      }

      if (query == 0 || query == 14) {
         subCrit = new Criteria(tableCol, dateRangeArr, 14);
      }

      if (query == 1 || query == 15) {
         subCrit = new Criteria(tableCol, dateRangeArr, 15);
      } else if (query == 5) {
         Long endDate = Long.parseLong(dateRange.get(1).toString());
         subCrit = new Criteria(tableCol, endDate, query);
      } else if (query == 7) {
         Long startDate = Long.parseLong(dateRange.get(0).toString());
         subCrit = new Criteria(tableCol, startDate, 7);
      }

      return subCrit;
   }

   public static Column getColumnFunction(Column queryColumn, JSONObject columnFunctionConfig) throws Exception {
      String columnFunction = columnFunctionConfig.optString("COLUMN_FUNCTION", null);
      if (columnFunction == null) {
         return queryColumn;
      } else {
         if (columnFunction.equalsIgnoreCase("count")) {
            queryColumn = queryColumn.count();
            queryColumn.setType(4);
         } else if (columnFunction.equalsIgnoreCase("distinct_count")) {
            Column var5 = queryColumn.distinct();
            queryColumn = var5.count();
            queryColumn.setType(4);
         } else if (columnFunction.equalsIgnoreCase("average")) {
            queryColumn = queryColumn.average();
            queryColumn.setType(6);
         } else if (columnFunction.equalsIgnoreCase("minimum")) {
            queryColumn = queryColumn.minimum();
            queryColumn.setType(-5);
         } else if (columnFunction.equalsIgnoreCase("maximum")) {
            queryColumn = queryColumn.maximum();
            queryColumn.setType(-5);
         } else if (columnFunction.equalsIgnoreCase("summation")) {
            queryColumn = queryColumn.summation();
            queryColumn.setType(-5);
         } else {
            Column functionColumn = ClientTableDBHandler.getColumnFunction(columnFunctionConfig);
            queryColumn = (Column)(functionColumn != null ? functionColumn : Column.createFunction(columnFunction, new Object[]{queryColumn}));
         }

         return queryColumn;
      }
   }
}
