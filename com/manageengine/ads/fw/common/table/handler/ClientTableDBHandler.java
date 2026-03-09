package com.manageengine.ads.fw.common.table.handler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.manageengine.ads.fw.common.table.ClientTableDBMetaInterface;
import com.manageengine.ads.fw.common.table.util.ClientTableDBUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.StringUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ClientTableDBHandler {
   private static final Logger LOGGER = Logger.getLogger(ClientTableDBHandler.class.getName());
   private static final ClientTableDBMetaInterface DB_META_ADAPTER;

   public static Column getColumnFunction(JSONObject params) {
      return DB_META_ADAPTER.getColumnFunction(params);
   }

   public static SelectQuery getBaseQuery(JSONArray joinArr) throws Exception {
      SelectQuery query = null;
      if (joinArr.length() < 0) {
         return null;
      } else {
         for (int i = 0; i < joinArr.length(); i++) {
            JSONObject joinObj = joinArr.getJSONObject(i);
            if (joinObj.optBoolean("IS_INITIAL_TABLE")) {
               query = new SelectQueryImpl(Table.getTable(joinObj.getString("BASE_TABLE_NAME")));
            }
         }

         if (query == null) {
            LOGGER.log(Level.INFO, "Base Table Config missing :: {0}", joinArr);
            return null;
         } else {
            for (int ix = 0; ix < joinArr.length(); ix++) {
               JSONObject childObj = joinArr.getJSONObject(ix);
               String baseTableName = childObj.getString("BASE_TABLE_NAME");
               String baseTableColumn = childObj.optString("BASE_TABLE_COLUMN");
               String joinTableName = childObj.optString("JOIN_TABLE_NAME");
               String joinTableColumn = childObj.optString("JOIN_TABLE_COLUMN");
               Integer joinType = childObj.optInt("JOIN_TYPE");
               if (joinType == 1 || joinType == 2) {
                  query.addJoin(new Join(baseTableName, joinTableName, new String[]{baseTableColumn}, new String[]{joinTableColumn}, joinType));
               } else if (joinType == 3 || joinType == 4) {
                  query.addJoin(new Join(joinTableName, baseTableName, new String[]{joinTableColumn}, new String[]{baseTableColumn}, joinType));
               }
            }

            return query;
         }
      }
   }

   public static Column getColumnObj(JSONObject columnObject) throws Exception {
      String dbTableName = (String)columnObject.get("COLUMN_TABLENAME");
      String queryColumnName = columnObject.optString("DB_COLUMNNAME", columnObject.getString("COLUMNNAME"));
      String fieldName = (String)columnObject.opt("ALIAS_NAME");
      Column queryColumn = new Column(dbTableName, queryColumnName);
      if (columnObject.opt("COLUMN_FUNCTION") != null) {
         queryColumn = ClientTableDBUtil.getColumnFunction(queryColumn, columnObject);
         queryColumn.setTableAlias(dbTableName);
      }

      if (fieldName != null) {
         queryColumn.setColumnAlias(fieldName);
      }

      return queryColumn;
   }

   public static List<SortColumn> getDefaultDBSortColumn(JSONArray sortArr) throws Exception {
      List<SortColumn> sortList = new ArrayList<>();
      if (sortArr.length() < 0) {
         return null;
      } else {
         for (int i = 0; i < sortArr.length(); i++) {
            JSONObject sortObj = sortArr.getJSONObject(i);
            if (sortObj.optInt("ISSORTABLE") >= 2) {
               Column queryColumn = getColumnObj(sortObj);
               boolean isAscending = sortObj.getInt("ISSORTABLE") % 2 == 0;
               SortColumn sortColumn = new SortColumn(queryColumn, isAscending);
               sortList.add(sortColumn);
            }
         }

         return sortList;
      }
   }

   public static JSONObject getTableDefaultCriteria(JSONArray columnInfoArr, JSONArray defaultCritArr) {
      JSONObject defaultCriteriaObject = new JSONObject();
      if (defaultCritArr.length() < 0) {
         return null;
      } else {
         try {
            JSONArray defaultCriteriaArr = new JSONArray();

            for (int i = 0; i < defaultCritArr.length(); i++) {
               JSONObject defaultCriteriaRowObject = new JSONObject();
               JSONObject defaultCritObj = defaultCritArr.getJSONObject(i);
               int queryCriteria = 12;
               Object queryValue = defaultCritObj.opt("DEFAULT_VALUE");
               JSONObject columnObj = null;

               for (int j = 0; j < columnInfoArr.length(); j++) {
                  columnObj = columnInfoArr.getJSONObject(j);
                  if (columnObj.getInt("CONFIG_ID") == defaultCritObj.getInt("COLUMN_ID")) {
                     break;
                  }

                  columnObj = null;
               }

               if (columnObj == null) {
                  LOGGER.log(Level.INFO, "No corresponding adsuicolumnconfiguration found for :: {0}", columnObj.get("COLUMN_ID"));
               } else {
                  String columnName = columnObj.getString("ALIAS_NAME");
                  int fieldType = columnObj.optInt("FIELD_TYPE", 102);
                  if (fieldType == 110) {
                     queryCriteria = 14;
                     queryValue = queryValue != null ? new JSONArray((String)queryValue) : null;
                  }

                  if (fieldType == 101) {
                     queryCriteria = 0;
                     queryValue = queryValue != null ? Long.parseLong((String)queryValue) : null;
                  }

                  if (fieldType == 120) {
                     queryCriteria = 0;
                     queryValue = queryValue != null ? Boolean.valueOf((String)queryValue) : null;
                  }

                  queryCriteria = defaultCritObj.optInt("DEFAULT_CRITERIA_COMPARATOR", queryCriteria);
                  defaultCriteriaRowObject.put("fieldName", columnName);
                  defaultCriteriaRowObject.put("value", queryValue != null ? queryValue : JSONObject.NULL);
                  defaultCriteriaRowObject.put("fieldType", fieldType);
                  defaultCriteriaRowObject.put("queryCondition", queryCriteria);
                  defaultCriteriaRowObject.put("logic", defaultCritObj.optString("SEPERATOR", "and"));
                  defaultCriteriaArr.put(defaultCriteriaRowObject);
               }
            }

            defaultCriteriaObject = getTableFilterCriteria(columnInfoArr, defaultCriteriaArr);
         } catch (Exception var12) {
            LOGGER.log(Level.SEVERE, "Error while generating table default criteria: ", (Throwable)var12);
         }

         return defaultCriteriaObject;
      }
   }

   public static Criteria getCriteriaObject(JSONArray columnInfoArr, JSONObject fieldParam) throws Exception {
      JSONArray critArr = new JSONArray().put(fieldParam);
      JSONObject critObj = getTableFilterCriteria(columnInfoArr, critArr);
      return critObj.opt("whereClauseCriteria") != null ? (Criteria)critObj.get("whereClauseCriteria") : (Criteria)critObj.opt("groupByCriteria");
   }

   public static JSONObject getAdvSearchCriteria(JSONArray columnInfoArr, JSONArray dbRequestSearchArr) {
      JSONObject searchCriteriaObj = new JSONObject();

      try {
         JSONArray parsedSearchArr = new JSONArray();

         for (int i = 0; i < dbRequestSearchArr.length(); i++) {
            JSONObject searchObject = dbRequestSearchArr.getJSONObject(i);
            JSONObject parsedSearchObject = new JSONObject();
            String columnName = searchObject.getString("SEARCHBY");
            int queryCriteria = 12;
            JSONObject columnObj = null;

            for (int j = 0; j < columnInfoArr.length(); j++) {
               columnObj = columnInfoArr.getJSONObject(j);
               if (columnObj.optString("ALIAS_NAME").equals(columnName)) {
                  break;
               }

               columnObj = null;
            }

            int fieldType = columnObj.optInt("FIELD_TYPE", 102);
            if (fieldType == 110) {
               queryCriteria = 14;
            }

            if (fieldType == 101) {
               queryCriteria = 0;
            }

            if (fieldType == 120) {
               queryCriteria = 0;
            }

            Object queryValue = searchObject.get("SEARCH_VALUE");
            parsedSearchObject.put("fieldName", columnName);
            parsedSearchObject.put("value", queryValue);
            parsedSearchObject.put("queryCondition", queryCriteria);
            parsedSearchObject.put("logic", "and");
            parsedSearchArr.put(parsedSearchObject);
         }

         searchCriteriaObj = getTableFilterCriteria(columnInfoArr, parsedSearchArr);
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Error while generating search criteria : ", (Throwable)var12);
      }

      return searchCriteriaObj;
   }

   public static JSONObject getTableFilterCriteria(JSONArray columnInfoArr, JSONArray dbRequestFilterArr) {
      JSONObject criteriaObj = new JSONObject();

      try {
         Criteria filterCriteria = null;
         Criteria groupCriteria = null;

         for (int i = 0; i < dbRequestFilterArr.length(); i++) {
            Criteria columnCriteria = null;
            JSONObject filterObject = dbRequestFilterArr.getJSONObject(i);
            if (filterObject.has("value")) {
               JSONObject columnObj = null;
               String columnName = filterObject.getString("fieldName");

               for (int j = 0; j < columnInfoArr.length(); j++) {
                  columnObj = columnInfoArr.getJSONObject(j);
                  if (columnObj.optString("ALIAS_NAME").equals(columnName)) {
                     break;
                  }

                  columnObj = null;
               }

               String tableName = columnObj.getString("COLUMN_TABLENAME");
               boolean isGroupCriteria = columnObj.optBoolean("IS_GROUP_CRITERIA");
               int fieldType = filterObject.has("fieldType") ? filterObject.getInt("fieldType") : columnObj.optInt("FIELD_TYPE", 102);
               int queryCriteria = filterObject.getInt("queryCondition");
               Object queryValue = filterObject.get("value");
               String filterColumnName = columnObj.optString("COLUMNNAME", columnName);
               Column filterColumn = new Column(tableName, filterColumnName);
               if (columnObj.has("COLUMN_FUNCTION")) {
                  filterColumn = ClientTableDBUtil.getColumnFunction(filterColumn, columnObj);
                  filterColumn.setTableAlias(tableName);
               }

               if (columnObj.has("ALIAS_NAME")) {
                  filterColumn.setColumnAlias(columnName);
               }

               if (queryValue instanceof String) {
                  String filterValue = StringUtil.formatCriteriaValue((String)queryValue);
                  queryValue = filterValue;
               } else if (queryValue == null || queryValue == JSONObject.NULL) {
                  columnCriteria = new Criteria(filterColumn, null, queryCriteria);
               } else if (fieldType == 110) {
                  JSONArray dateRange = filterObject.getJSONArray("value");
                  columnCriteria = ClientTableDBUtil.getCriteriaForDate(filterColumn, dateRange, queryCriteria);
               }

               if (columnCriteria == null) {
                  columnCriteria = new Criteria(filterColumn, queryValue, queryCriteria, false);
               }

               if (i > 0) {
                  String logic = filterObject.getString("logic");
                  if (logic.equalsIgnoreCase("and")) {
                     if (isGroupCriteria) {
                        groupCriteria = groupCriteria == null ? columnCriteria : groupCriteria.and(columnCriteria);
                        continue;
                     }

                     filterCriteria = filterCriteria == null ? columnCriteria : filterCriteria.and(columnCriteria);
                  } else if (logic.equalsIgnoreCase("or")) {
                     if (isGroupCriteria) {
                        groupCriteria = groupCriteria == null ? columnCriteria : groupCriteria.or(columnCriteria);
                        continue;
                     }

                     filterCriteria = filterCriteria == null ? columnCriteria : filterCriteria.or(columnCriteria);
                  }
               }

               if (i == 0) {
                  if (isGroupCriteria) {
                     groupCriteria = columnCriteria;
                  } else {
                     filterCriteria = columnCriteria;
                  }
               }
            }
         }

         criteriaObj.put("whereClauseCriteria", filterCriteria);
         criteriaObj.put("groupByCriteria", groupCriteria);
      } catch (Exception var18) {
         LOGGER.log(Level.SEVERE, "error while getting table criteria ", (Throwable)var18);
      }

      return criteriaObj;
   }

   public static List<Column> getQueryGroupByColumns(JSONArray groupByArr) {
      if (groupByArr.length() < 0) {
         return null;
      } else {
         List<Column> groupList = new ArrayList<>();

         try {
            for (int i = 0; i < groupByArr.length(); i++) {
               JSONObject groupByObj = groupByArr.getJSONObject(i);
               String tableName = groupByObj.getString("GROUP_BY_TABLE");
               Column queryColumn;
               if (groupByObj.has("GROUP_BY_COLUMN_ALIAS_NAME")) {
                  Column queryColumnx = new Column(tableName, groupByObj.getString("GROUP_BY_COLUMN"));
                  queryColumn = ClientTableDBUtil.getColumnFunction(queryColumnx, groupByObj);
                  queryColumn.setColumnAlias(groupByObj.getString("GROUP_BY_COLUMN_ALIAS_NAME"));
               } else {
                  queryColumn = Column.getColumn(tableName, groupByObj.getString("GROUP_BY_COLUMN"));
                  queryColumn = ClientTableDBUtil.getColumnFunction(queryColumn, groupByObj);
               }

               groupList.add(queryColumn);
            }
         } catch (Exception var6) {
            LOGGER.log(Level.SEVERE, "Error while getting table group by columns: ", (Throwable)var6);
         }

         return groupList;
      }
   }

   static {
      ClientTableDBMetaInterface metaAdapter = null;

      try {
         metaAdapter = ObjectFactory.getInstance().getClientDBMetaAdapter();
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error while initialising  tableMetaAdapter :: ", (Throwable)var5);
      } finally {
         DB_META_ADAPTER = metaAdapter;
      }
   }
}
