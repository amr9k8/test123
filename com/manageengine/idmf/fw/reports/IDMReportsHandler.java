package com.manageengine.idmf.fw.reports;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.GroupByClause;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.api.jsonapi.JSONAPIUtil;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.api.json.IDMResources;
import com.manageengine.idmf.fw.util.IDMCommonUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMReportsHandler {
   private static Logger logger = Logger.getLogger(IDMReportsHandler.class.getName());
   public static final String IS_VISIBLE_CLIENT = "IS_VISIBLE_CLIENT";
   public static final String FIELD_INDEX_CLIENT = "FIELD_INDEX_CLIENT";
   private static final IDMReportGenerationInteface REPORT_ADAPTER;

   public static Criteria getCustomCriteria(Row r, JSONObject criteria) {
      return REPORT_ADAPTER.getCustomCriteria(r, criteria);
   }

   public static void getCustomResponseParse(JSONObject rowDetails, String columnName, String mode) {
      REPORT_ADAPTER.getCustomResponseParse(rowDetails, columnName, mode);
   }

   public static Object getCustomSubjectAttributes(String columnName, String columnValue) {
      return REPORT_ADAPTER.getCustomSubjectAttributes(columnName, columnValue);
   }

   public static Column getFunctionForColumn(JSONObject params) {
      return REPORT_ADAPTER.getFunctionForColumn(params);
   }

   public static JSONArray getResourceFields(String resourceName) {
      SelectQuery reportFieldsQuery = getResourceFieldsQueryByName(resourceName);
      reportFieldsQuery.addSelectColumn(Column.getColumn("IDMFResourceFields", "RESOURCE_ID"));
      reportFieldsQuery.addSelectColumn(Column.getColumn("IDMFResourceFields", "FIELD_ID"));
      reportFieldsQuery.addSelectColumn(Column.getColumn("IDMFResourceFields", "FIELD_NAME"));
      reportFieldsQuery.addSelectColumn(Column.getColumn("IDMFResourceFields", "FIELD_INDEX"));
      reportFieldsQuery.addSelectColumn(Column.getColumn("IDMFResourceFields", "FIELD_DISPLAY_NAME"));
      reportFieldsQuery.addSelectColumn(Column.getColumn("IDMFResourceFields", "FIELD_TYPE"));
      reportFieldsQuery.addSelectColumn(Column.getColumn("IDMFResourceFields", "IS_SEARCHABLE"));
      reportFieldsQuery.addSelectColumn(Column.getColumn("IDMFResourceFields", "IS_FILTERABLE"));
      reportFieldsQuery.addSelectColumn(Column.getColumn("IDMFResourceFields", "IS_VISIBLE"));
      reportFieldsQuery.addSelectColumn(Column.getColumn("IDMFResourceFields", "IS_MANDATORY"));
      return getVisibleFields(reportFieldsQuery);
   }

   public static JSONArray getAllResourceFields(String resourceName) {
      JSONArray reportFields = new JSONArray();

      try {
         SelectQuery reportFieldsQuery = getResourceFieldsQueryByName(resourceName);
         reportFieldsQuery.addSelectColumn(Column.getColumn("IDMFResourceFields", "FIELD_ID"));
         reportFieldsQuery.addSelectColumn(Column.getColumn("IDMFResourceFields", "FIELD_NAME"));
         reportFieldsQuery.addSelectColumn(Column.getColumn("IDMFResourceFields", "FIELD_INDEX"));
         reportFieldsQuery.addSelectColumn(Column.getColumn("IDMFResourceFields", "FIELD_DISPLAY_NAME"));
         reportFieldsQuery.addSelectColumn(Column.getColumn("IDMFResourceFields", "FIELD_TYPE"));
         reportFieldsQuery.addSelectColumn(Column.getColumn("IDMFResourceFields", "IS_SEARCHABLE"));
         reportFieldsQuery.addSelectColumn(Column.getColumn("IDMFResourceFields", "IS_FILTERABLE"));
         reportFieldsQuery.addSelectColumn(Column.getColumn("IDMFResourceFields", "IS_VISIBLE"));
         reportFieldsQuery.addSelectColumn(Column.getColumn("IDMFResourceFields", "IS_MANDATORY"));
         Criteria reportFieldsCriteria = reportFieldsQuery.getCriteria();
         Criteria uiColumnCriteria = new Criteria(Column.getColumn("IDMFResourceFields", "IS_UI_COLUMN"), true, 0);
         reportFieldsCriteria = reportFieldsCriteria == null ? uiColumnCriteria : reportFieldsCriteria.and(uiColumnCriteria);
         reportFieldsQuery.setCriteria(reportFieldsCriteria);
         DataObject reportFieldsDO = CommonUtil.getPersistence(new boolean[0]).get(reportFieldsQuery);
         if (reportFieldsDO.containsTable("IDMFResourceFields")) {
            String TYPE = IDMResources.ResourceType.REPORT_FIELD.getResType();
            Iterator<Row> reportFieldsItr = reportFieldsDO.getRows("IDMFResourceFields");

            while (reportFieldsItr.hasNext()) {
               Row reportFieldsRow = reportFieldsItr.next();
               JSONObject reportFiledAttrs = DBUtil.getRowAsJSON(reportFieldsRow);
               JSONObject reportField = new JSONObject();
               reportField.put("id", reportFiledAttrs.get("FIELD_ID"));
               reportField.put("type", TYPE);
               reportField.put("attributes", reportFiledAttrs);
               reportFields.put(reportField);
            }
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Error occurred getting all resource fields :: " + var11.getMessage(), (Throwable)var11);
      }

      return reportFields;
   }

   private static JSONArray getVisibleFields(SelectQuery reportFieldsQuery) {
      JSONArray reportFields = new JSONArray();

      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         SelectQuery fieldQuery = new SelectQueryImpl(Table.getTable("IDMFUsersResourceFieldsMapping"));
         fieldQuery.setCriteria(new Criteria(Column.getColumn("IDMFUsersResourceFieldsMapping", "USER_ID"), IDMCommonUtil.getCurrentUserId(), 0));
         fieldQuery.addSelectColumn(Column.getColumn("IDMFUsersResourceFieldsMapping", "*"));
         DataObject fieldDO = persistence.get(fieldQuery);
         Criteria reportFieldsCriteria = reportFieldsQuery.getCriteria();
         Criteria columnCriteria = new Criteria(Column.getColumn("IDMFResourceFields", "IS_UI_COLUMN"), true, 0);
         columnCriteria = columnCriteria.and(new Criteria(Column.getColumn("IDMFResourceFields", "IS_CUSTOMIZABLE"), true, 0));
         reportFieldsCriteria = reportFieldsCriteria == null ? columnCriteria : reportFieldsCriteria.and(columnCriteria);
         reportFieldsQuery.setCriteria(reportFieldsCriteria);
         reportFieldsQuery.addSortColumn(new SortColumn(Column.getColumn("IDMFResourceFields", "FIELD_INDEX"), true));
         DataObject reportFieldsDO = persistence.get(reportFieldsQuery);
         JSONArray currReportFields = new JSONArray();
         if (reportFieldsDO.containsTable("IDMFResourceFields")) {
            String TYPE = IDMResources.ResourceType.REPORT_FIELD.getResType();
            Iterator<Row> reportFieldsItr = reportFieldsDO.getRows("IDMFResourceFields");

            while (reportFieldsItr.hasNext()) {
               Row reportFieldRow = reportFieldsItr.next();
               JSONObject reportFieldAttrs = DBUtil.getRowAsJSON(reportFieldRow);
               Criteria fieldCriteria = new Criteria(Column.getColumn("IDMFUsersResourceFieldsMapping", "FIELD_ID"), reportFieldRow.get("FIELD_ID"), 0);
               Row fieldRow = fieldDO.getRow("IDMFUsersResourceFieldsMapping", fieldCriteria);
               if (!fieldDO.isEmpty() && fieldRow != null) {
                  reportFieldAttrs.put("IS_VISIBLE", fieldRow.get("IS_VISIBLE"));
                  reportFieldAttrs.put("FIELD_INDEX", fieldRow.get("FIELD_INDEX"));
               }

               reportFieldAttrs.put("IS_VISIBLE_CLIENT", reportFieldAttrs.get("IS_VISIBLE"));
               reportFieldAttrs.put("FIELD_INDEX_CLIENT", reportFieldAttrs.get("FIELD_INDEX"));
               getDropDownOption(reportFieldAttrs);
               JSONObject reportField = new JSONObject();
               reportField.put("id", reportFieldAttrs.get("FIELD_ID"));
               reportField.put("type", TYPE);
               reportField.put("attributes", reportFieldAttrs);
               currReportFields.put((int)reportFieldAttrs.getLong("FIELD_INDEX") - 1, reportField);
            }
         }

         for (int itr = 0; itr < currReportFields.length(); itr++) {
            if (!currReportFields.isNull(itr)) {
               reportFields.put(currReportFields.get(itr));
            }
         }
      } catch (Exception var16) {
         logger.log(Level.SEVERE, "Error occurred getting visible resource fields :: " + var16.getMessage(), (Throwable)var16);
      }

      return reportFields;
   }

   private static SelectQuery getResourceFieldsQueryByName(String resourceName) {
      Criteria criteria = new Criteria(Column.getColumn("IDMFResources", "RESOURCE_NAME"), resourceName, 0);
      return com.manageengine.ads.fw.common.db.DBUtil.getJoinQuery("IDMFResources", "IDMFResourceFields", "RESOURCE_ID", "RESOURCE_ID", 2, criteria);
   }

   public static JSONObject updateReportFields(JSONArray columns) {
      Long userId = IDMCommonUtil.getCurrentUserId();
      JSONObject resp = new JSONObject();
      ADSResourceBundle rb = null;

      try {
         Criteria userIdcrit = new Criteria(Column.getColumn("IDMFUsersResourceFieldsMapping", "USER_ID"), userId, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("IDMFUsersResourceFieldsMapping", (Criteria)null);

         for (int i = 0; i < columns.length(); i++) {
            JSONObject column = columns.getJSONObject(i);
            Criteria crit = userIdcrit.and(new Criteria(Column.getColumn("IDMFUsersResourceFieldsMapping", "FIELD_ID"), column.getLong("FIELD_ID"), 0));
            Row columnToCustomize = dataObj.getRow("IDMFUsersResourceFieldsMapping", crit);
            boolean isAdd = columnToCustomize == null;
            columnToCustomize = isAdd ? new Row("IDMFUsersResourceFieldsMapping") : columnToCustomize;
            columnToCustomize.set("USER_ID", userId);
            columnToCustomize.set("FIELD_ID", column.get("FIELD_ID"));
            columnToCustomize.set("FIELD_INDEX", column.get("FIELD_INDEX_CLIENT"));
            columnToCustomize.set("IS_VISIBLE", column.get("IS_VISIBLE_CLIENT"));
            if (isAdd) {
               dataObj.addRow(columnToCustomize);
            } else {
               dataObj.updateRow(columnToCustomize);
            }
         }

         CommonUtil.getPersistence(new boolean[0]).update(dataObj);
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Error while update Report Fields : " + var12.getMessage(), (Throwable)var12);
         JSONArray errorsArray = new JSONArray();

         try {
            rb = I18N.getInstance().getBundle();
            errorsArray.put(JSONAPIUtil.getBaseErrorObject(rb.getString("idmf.reports.add_remove_columns.status_msg.error_occurred")));
            resp.put("errors", errorsArray);
         } catch (Exception var11) {
            logger.log(Level.SEVERE, var11.getMessage(), (Throwable)var11);
         }
      }

      return resp;
   }

   public static SelectQuery generateQuery(JSONObject request) {
      SelectQuery reportQuery = null;

      try {
         JSONObject requestParams = processRequest(request);
         reportQuery = generateResourceQuery(requestParams);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Error while generating report at start of process: " + var3.getMessage(), (Throwable)var3);
      }

      return reportQuery;
   }

   public static SelectQuery generateResourceQuery(JSONObject requestParams) {
      SelectQuery reportQuery = null;

      try {
         long resourceID = requestParams.getLong("RESOURCE_ID");
         DataObject columnsDO = getResourceColumnDO(resourceID);
         reportQuery = generateResourceQuery(columnsDO, requestParams, resourceID);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Error while generating report at start of process: " + var5.getMessage(), (Throwable)var5);
      }

      return reportQuery;
   }

   public static JSONObject generateResource(JSONObject request) {
      JSONObject resp = null;

      try {
         JSONObject requestParams = processRequest(request);
         logger.log(Level.INFO, "Genrate resource startTime :: {0}", System.currentTimeMillis());
         long resourceID = requestParams.getLong("RESOURCE_ID");
         DataObject columnsDO = getResourceColumnDO(resourceID);
         SelectQuery reportQuery = generateResourceQuery(columnsDO, requestParams, resourceID);
         resp = generateResourceData(reportQuery, columnsDO, requestParams);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Error while generating report at start of process: " + var7.getMessage(), (Throwable)var7);
      }

      return resp;
   }

   public static JSONObject processRequest(JSONObject request) throws DataAccessException {
      JSONObject requestParams = new JSONObject();

      try {
         requestParams.put("PAGE_NUMBER", request.optInt("PAGE_NUMBER", 1));
         requestParams.put("PAGE_SIZE", request.optInt("PAGE_SIZE", 25));
         requestParams.put("filter", request.has("filter") ? new JSONArray(request.getString("filter")) : null);
         requestParams.put("search", request.has("search") ? new JSONArray(request.getString("search")) : null);
         requestParams.put("RESOURCE_NAME", request.optString("RESOURCE_NAME"));
         Row dataModelRow = (Row)com.manageengine.ads.fw.common.db.DBUtil.getRowFromTable("IDMFResources", "RESOURCE_NAME", request.optString("RESOURCE_NAME"));
         requestParams.put("RESOURCE_ID", (Long)dataModelRow.get("RESOURCE_ID"));
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage());
      }

      return requestParams;
   }

   public static DataObject getResourceColumnDO(long resourceID) throws DataAccessException {
      SelectQuery query = new SelectQueryImpl(Table.getTable("IDMFResourceFields"));
      Criteria resourceColumnCrit = new Criteria(Column.getColumn("IDMFResourceFields", "RESOURCE_ID"), resourceID, 0);
      SortColumn sc = new SortColumn(Column.getColumn("IDMFResourceFields", "FIELD_INDEX"), true);
      query.addSelectColumn(Column.getColumn("IDMFResourceFields", "*"));
      query.addSortColumn(sc);
      query.setCriteria(resourceColumnCrit);
      return CommonUtil.getPersistence(new boolean[0]).get(query);
   }

   public static SelectQuery generateResourceQuery(DataObject columnsDO, JSONObject requestParams, long resourceID) {
      SelectQuery reportQuery = getBaseQuery(columnsDO, requestParams, resourceID);
      JSONObject reportCriteriaObject = getReportCriteria(columnsDO, requestParams);
      reportQuery.setCriteria((Criteria)reportCriteriaObject.opt("whereClauseCriteria"));
      constructQueryGroupByColumns(reportQuery, resourceID, (Criteria)reportCriteriaObject.opt("groupByCriteria"));
      return reportQuery;
   }

   public static SelectQuery getBaseQuery(DataObject columnDO, JSONObject requestParams, long resourceID) {
      SelectQuery query = null;

      try {
         Row reportRow = (Row)com.manageengine.ads.fw.common.db.DBUtil.getRowFromTable("IDMFResourceMetaDetails", "RESOURCE_ID", resourceID);
         Table table = Table.getTable((String)reportRow.get("BASE_TABLE_NAME"));
         query = new SelectQueryImpl(table);
         constructQueryJoins(query, resourceID);
         constructQueryColumns(columnDO, requestParams, query);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Error while constructing base query: " + var7.getMessage(), (Throwable)var7);
      }

      return query;
   }

   public static void constructQueryJoins(SelectQuery query, long resourceID) throws Exception {
      JSONArray joinArray = getJoinDetails(resourceID);

      for (int i = 0; i < joinArray.length(); i++) {
         JSONObject joinObject = (JSONObject)joinArray.get(i);
         String baseTableName = joinObject.getString("BASE_TABLE_NAME");
         String baseTableColumn = joinObject.getString("BASE_TABLE_COLUMN");
         String joinTableName = joinObject.getString("JOIN_TABLE_NAME");
         String joinTableColumn = joinObject.getString("JOIN_TABLE_COLUMN");
         int joinType = joinObject.getInt("JOIN_TYPE");
         if (joinType != 3 && joinType != 4) {
            query.addJoin(new Join(baseTableName, joinTableName, new String[]{baseTableColumn}, new String[]{joinTableColumn}, joinType));
         } else {
            query.addJoin(new Join(joinTableName, baseTableName, new String[]{joinTableColumn}, new String[]{baseTableColumn}, joinType));
         }
      }
   }

   public static void constructQueryColumns(DataObject columnDO, JSONObject requestParams, SelectQuery query) throws Exception {
      String resourceName = requestParams.getString("RESOURCE_NAME");
      ArrayList<String> fieldsList = IDMReportUtils.getResourceFieldsList(resourceName);
      List<SortColumn> sortList = new ArrayList<>();

      for (String fieldName : fieldsList) {
         Column queryColumn = IDMReportUtils.getColumnObject(columnDO, resourceName, fieldName, true);
         if (queryColumn != null) {
            query.addSelectColumn(queryColumn);
         }
      }

      if (sortList.size() == 0) {
         Row defaultSortRow = IDMReportUtils.getDefaultSortColumn(resourceName);
         if (defaultSortRow != null) {
            Column queryColumn = IDMReportUtils.getColumnObject(columnDO, resourceName, (String)defaultSortRow.get("FIELD_NAME"), false);
            boolean isAscending = (Boolean)defaultSortRow.get("IS_ASCENDING");
            SortColumn sort = new SortColumn(queryColumn, isAscending);
            sortList.add(sort);
         }
      }

      if (requestParams.has("SORT_COLUMN")) {
         sortList.clear();
         String requestSortColumn = requestParams.optString("SORT_COLUMN");
         Row r = columnDO.getRow(
            "IDMFResourceFields", new Criteria(Column.getColumn("IDMFResourceFields", "FIELD_NAME"), requestParams.getString("SORT_COLUMN"), 0)
         );
         boolean isAscending = requestParams.getBoolean("IS_ASCENDING");
         sortList.add(new SortColumn(Column.getColumn((String)r.get("TABLE_NAME"), requestSortColumn), isAscending));
      }

      if (sortList.size() > 0) {
         query.addSortColumns(sortList);
      }
   }

   public static void constructQueryGroupByColumns(SelectQuery query, long modeId, Criteria groupByCriteria) {
      List groupList = new ArrayList();

      try {
         DataObject groupDetails = com.manageengine.ads.fw.common.db.DBUtil.getDataObject("IDMFResourceColumnGroupDetails", "RESOURCE_ID", modeId);
         Iterator<Row> rows = groupDetails.getRows("IDMFResourceColumnGroupDetails");

         while (rows.hasNext()) {
            Row r = rows.next();
            String tableName = (String)r.get("GROUP_BY_TABLE");
            Column queryColumn;
            if (r.get("GROUP_BY_COLUMN_ALIAS_NAME") != null) {
               Column queryColumnx = new Column(tableName, (String)r.get("GROUP_BY_COLUMN"));
               queryColumn = getAggregateColumn(queryColumnx, r.get("AGGREGATE_FUNCTION"));
               queryColumn.setColumnAlias((String)r.get("GROUP_BY_COLUMN_ALIAS_NAME"));
            } else {
               queryColumn = Column.getColumn(tableName, (String)r.get("GROUP_BY_COLUMN"));
               queryColumn = getAggregateColumn(queryColumn, r.get("AGGREGATE_FUNCTION"));
            }

            if (r.get("AGGREGATE_FUNCTION") != null) {
               queryColumn.setColumnName((String)r.get("GROUP_BY_COLUMN"));
            }

            groupList.add(queryColumn);
         }

         if (groupDetails.size("IDMFResourceColumnGroupDetails") > 0) {
            GroupByClause gbc = new GroupByClause(groupList, groupByCriteria);
            query.setGroupByClause(gbc);
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Error while getting report group by columns: " + var10.getMessage(), (Throwable)var10);
      }
   }

   public static Column getAggregateColumn(Column queryColumn, Object aggregateFunc) {
      if (aggregateFunc == null) {
         return queryColumn;
      } else {
         String aggregateFunction = (String)aggregateFunc;
         if (aggregateFunction.equalsIgnoreCase("count")) {
            queryColumn = queryColumn.count();
            queryColumn.setType(4);
         } else if (aggregateFunction.equalsIgnoreCase("average")) {
            queryColumn = queryColumn.average();
            queryColumn.setType(6);
         } else if (aggregateFunction.equalsIgnoreCase("minimum")) {
            queryColumn = queryColumn.minimum();
            queryColumn.setType(-5);
         } else if (aggregateFunction.equalsIgnoreCase("maximum")) {
            queryColumn = queryColumn.maximum();
            queryColumn.setType(-5);
         } else if (aggregateFunction.equalsIgnoreCase("summation")) {
            queryColumn = queryColumn.summation();
            queryColumn.setType(-5);
         }

         return queryColumn;
      }
   }

   public static JSONArray getJoinDetails(long resourceID) throws Exception {
      JSONArray joinArray = new JSONArray();
      SelectQuery query = new SelectQueryImpl(Table.getTable("IDMFResourceColumnJoinDetails"));
      query.addSelectColumn(Column.getColumn("IDMFResourceColumnJoinDetails", "*"));
      query.setCriteria(new Criteria(Column.getColumn("IDMFResourceColumnJoinDetails", "RESOURCE_ID"), resourceID, 0));
      query.addSortColumn(new SortColumn(Column.getColumn("IDMFResourceColumnJoinDetails", "JOIN_ORDER"), true));
      DataObject joinDO = CommonUtil.getPersistence(new boolean[0]).get(query);
      Iterator<Row> itr = joinDO.getRows("IDMFResourceColumnJoinDetails");

      while (itr.hasNext()) {
         JSONObject joinDetail = new JSONObject();
         Row r = itr.next();
         joinDetail.put("BASE_TABLE_NAME", r.get("BASE_TABLE_NAME"));
         joinDetail.put("BASE_TABLE_COLUMN", r.get("BASE_TABLE_COLUMN"));
         joinDetail.put("JOIN_TABLE_NAME", r.get("JOIN_TABLE_NAME"));
         joinDetail.put("JOIN_TABLE_COLUMN", r.get("JOIN_TABLE_COLUMN"));
         joinDetail.put("JOIN_TYPE", r.get("JOIN_TYPE"));
         joinArray.put(joinDetail);
      }

      return joinArray;
   }

   public static JSONObject getReportCriteria(DataObject columnsDO, JSONObject requestParams) {
      JSONObject reportCriteria = new JSONObject();

      try {
         Criteria queryColumnCriteria = null;
         Criteria groupByCriteria = null;
         JSONArray dbRequestFilterArr = requestParams.optJSONArray("filter");
         JSONArray dbRequestSearchArr = requestParams.optJSONArray("search");
         JSONObject criteriaObject = getReportDefaultCriteria(columnsDO, requestParams.getLong("RESOURCE_ID"));
         if (criteriaObject != null && criteriaObject.length() > 0) {
            queryColumnCriteria = (Criteria)criteriaObject.opt("whereClauseCriteria");
            groupByCriteria = (Criteria)criteriaObject.opt("groupByCriteria");
         }

         if (dbRequestFilterArr != null && dbRequestFilterArr.length() > 0) {
            criteriaObject = getReportFilterCriteria(columnsDO, dbRequestFilterArr);
            queryColumnCriteria = queryColumnCriteria == null
               ? (Criteria)criteriaObject.opt("whereClauseCriteria")
               : queryColumnCriteria.and((Criteria)criteriaObject.opt("whereClauseCriteria"));
            groupByCriteria = groupByCriteria == null
               ? (Criteria)criteriaObject.opt("groupByCriteria")
               : groupByCriteria.and((Criteria)criteriaObject.opt("groupByCriteria"));
         }

         if (dbRequestSearchArr != null && dbRequestSearchArr.length() > 0) {
            criteriaObject = getReportSearchCriteria(columnsDO, dbRequestSearchArr);
            queryColumnCriteria = queryColumnCriteria == null
               ? (Criteria)criteriaObject.opt("whereClauseCriteria")
               : queryColumnCriteria.and((Criteria)criteriaObject.opt("whereClauseCriteria"));
            groupByCriteria = groupByCriteria == null
               ? (Criteria)criteriaObject.opt("groupByCriteria")
               : groupByCriteria.and((Criteria)criteriaObject.opt("groupByCriteria"));
         }

         reportCriteria.put("whereClauseCriteria", queryColumnCriteria);
         reportCriteria.put("groupByCriteria", groupByCriteria);
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Error while getting report criteria: " + var8.getMessage(), (Throwable)var8);
      }

      return reportCriteria;
   }

   public static JSONObject getReportDefaultCriteria(DataObject columnsDO, long resourceId) {
      JSONObject defaultCriteriaObject = new JSONObject();

      try {
         JSONArray defaultCriteriaArr = new JSONArray();
         Criteria defaultCriteria = new Criteria(Column.getColumn("IDMFResourceFields", "RESOURCE_ID"), resourceId, 0);
         defaultCriteria = defaultCriteria.and(new Criteria(Column.getColumn("IDMFResourceFields", "IS_DEFAULT_CRITERIA"), true, 0));
         Iterator<Row> itr = columnsDO.getRows("IDMFResourceFields", defaultCriteria);

         while (itr.hasNext()) {
            JSONObject defaultCriteriaRowObject = new JSONObject();
            Row row = itr.next();
            String columnName = (String)row.get("FIELD_NAME");
            long fieldType = row.get("FIELD_TYPE") != null ? (Long)row.get("FIELD_TYPE") : 0L;
            Row defaultCritRow = (Row)com.manageengine.ads.fw.common.db.DBUtil.getRowFromTable("IDMFDefaultCriteria", "FIELD_ID", (Long)row.get("FIELD_ID"));
            int queryCriteria = 12;
            Object queryValue = defaultCritRow.get("DEFAULT_VALUE");
            if (fieldType == 3L) {
               queryCriteria = 14;
            }

            if (fieldType == 13L || fieldType == 14L) {
               queryValue = Long.parseLong((String)defaultCritRow.get("DEFAULT_VALUE"));
               queryCriteria = 0;
            }

            if (fieldType == 8L) {
               queryValue = Boolean.parseBoolean((String)defaultCritRow.get("DEFAULT_VALUE"));
               queryCriteria = 0;
            }

            queryCriteria = defaultCritRow.get("DEFAULT_CRITERIA_COMPARATOR") != null
               ? (Integer)defaultCritRow.get("DEFAULT_CRITERIA_COMPARATOR")
               : queryCriteria;
            defaultCriteriaRowObject.put("column", columnName);
            defaultCriteriaRowObject.put("value", queryValue);
            defaultCriteriaRowObject.put("fieldType", fieldType);
            defaultCriteriaRowObject.put("query", queryCriteria);
            defaultCriteriaRowObject.put("seperator", defaultCritRow.get("SEPERATOR") != null ? (String)defaultCritRow.get("SEPERATOR") : "and");
            defaultCriteriaArr.put(defaultCriteriaRowObject);
         }

         defaultCriteriaObject = getReportFilterCriteria(columnsDO, defaultCriteriaArr);
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Error while generating report default criteria: " + var15.getMessage(), (Throwable)var15);
      }

      return defaultCriteriaObject;
   }

   public static JSONObject getReportSearchCriteria(DataObject columnsDO, JSONArray dbRequestSearchArr) {
      JSONObject searchCriteriaObj = new JSONObject();

      try {
         JSONArray parsedSearchArr = new JSONArray();

         for (int i = 0; i < dbRequestSearchArr.length(); i++) {
            JSONObject searchObject = dbRequestSearchArr.getJSONObject(i);
            JSONObject parsedSearchObject = new JSONObject();
            String columnName = searchObject.getString("COLUMN_NAME");
            Row row = columnsDO.getRow("IDMFResourceFields", new Criteria(Column.getColumn("IDMFResourceFields", "FIELD_NAME"), columnName, 0));
            long fieldType = searchObject.has("FIELD_TYPE")
               ? searchObject.getLong("FIELD_TYPE")
               : (row.get("FIELD_TYPE") != null ? (Long)row.get("FIELD_TYPE") : 0L);
            int queryCriteria = 12;
            Object queryValue = searchObject.get("SEARCH_VALUE");
            if (fieldType == 3L) {
               queryCriteria = 14;
            }

            if (fieldType == 13L || fieldType == 14L || fieldType == 8L) {
               queryCriteria = 0;
            }

            parsedSearchObject.put("column", columnName);
            parsedSearchObject.put("value", queryValue);
            parsedSearchObject.put("fieldType", fieldType);
            parsedSearchObject.put("query", queryCriteria);
            parsedSearchObject.put("seperator", "and");
            parsedSearchArr.put(parsedSearchObject);
         }

         searchCriteriaObj = getReportFilterCriteria(columnsDO, parsedSearchArr);
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Error while generating search criteria : " + var13.getMessage(), (Throwable)var13);
      }

      return searchCriteriaObj;
   }

   public static JSONObject getReportFilterCriteria(DataObject columnsDO, JSONArray dbRequestFilterArr) {
      JSONObject criteriaObj = new JSONObject();

      try {
         Criteria filterCriteria = null;
         Criteria groupCriteria = null;
         String[] escapeChars = new String[]{"%", "\\*", "\\[", "\\]", "\\+", "\\?", "\\(", "\\)", "\\$", "\\^", "\\{", "\\}"};

         for (int i = 0; i < dbRequestFilterArr.length(); i++) {
            Criteria columnCriteria = null;
            JSONObject persistVariables = new JSONObject();
            JSONObject filterObject = dbRequestFilterArr.getJSONObject(i);
            if (filterObject.has("value")) {
               String columnName = filterObject.getString("column");
               Row row = columnsDO.getRow("IDMFResourceFields", new Criteria(Column.getColumn("IDMFResourceFields", "FIELD_NAME"), columnName, 0));
               String tableName = (String)row.get("TABLE_NAME");
               boolean isGroupCriteria = (Boolean)row.get("IS_GROUP_CRITERIA");
               long fieldType = filterObject.has("fieldType")
                  ? filterObject.getLong("fieldType")
                  : (row.get("FIELD_TYPE") != null ? (Long)row.get("FIELD_TYPE") : 0L);
               int queryCriteria = filterObject.getInt("query");
               Object queryValue = filterObject.get("value");
               String filterColumnName = row.get("DB_COLUMN_NAME") != null ? (String)row.get("DB_COLUMN_NAME") : columnName;
               Column filterColumn = Column.getColumn(tableName, filterColumnName);
               if (row.get("DB_COLUMN_NAME") != null) {
                  Column var23 = new Column(tableName, (String)row.get("DB_COLUMN_NAME"));
                  filterColumn = getAggregateColumn(var23, row.get("CRITERIA_AGGREGATE_FUNCTION"));
                  filterColumn.setColumnAlias(columnName);
               } else {
                  filterColumn = Column.getColumn(tableName, columnName);
                  filterColumn = getAggregateColumn(filterColumn, row.get("CRITERIA_AGGREGATE_FUNCTION"));
               }

               if (row.get("CRITERIA_AGGREGATE_FUNCTION") != null) {
                  filterColumn.setColumnName(filterColumnName);
               }

               if (row.get("FUNCTION") != null) {
                  JSONObject resourceParams = new JSONObject();
                  resourceParams.put("ROW_INFO", row);
                  resourceParams.put("FIELD_NAME", columnName);
                  Column functionColumn = getFunctionForColumn(resourceParams);
                  filterColumn = (Column)(functionColumn != null
                     ? functionColumn
                     : Column.createFunction((String)row.get("FUNCTION"), new Object[]{filterColumn}));
                  filterColumn.setColumnAlias(columnName);
               }

               persistVariables.put("queryValue", queryValue);
               persistVariables.put("queryCriteria", queryCriteria);
               persistVariables.put("queryColumn", filterColumn);
               persistVariables.put("queryTable", tableName);
               if (queryValue instanceof String) {
                  String filterValue = StringUtil.escapeString(((String)queryValue).toLowerCase().trim(), escapeChars);
                  queryValue = filterValue;
               }

               if ((Boolean)row.get("HAS_CUSTOM_CRITERIA_HANDLE_METHOD")) {
                  columnCriteria = getCustomCriteria(row, persistVariables);
               } else if (queryValue == null || queryValue == JSONObject.NULL) {
                  columnCriteria = new Criteria(filterColumn, null, queryCriteria);
               } else if (fieldType == 3L) {
                  if (queryValue instanceof String) {
                     String customEmptyMessage = row.get("EMPTY_DATA_CUSTOM_MESSAGE") != null ? (String)row.get("EMPTY_DATA_CUSTOM_MESSAGE") : "";
                     if (((String)queryValue).equalsIgnoreCase(customEmptyMessage)) {
                        columnCriteria = new Criteria(filterColumn, null, queryCriteria);
                     }
                  }

                  if (columnCriteria == null) {
                     JSONArray dateRange = filterObject.getJSONArray("value");
                     columnCriteria = IDMReportUtils.getCriteriaForDate(filterColumn, dateRange, queryCriteria);
                  }
               }

               if (columnCriteria == null) {
                  columnCriteria = new Criteria(filterColumn, queryValue, queryCriteria, false);
               }

               if (i > 0) {
                  String seperator = filterObject.getString("seperator");
                  if (seperator.equalsIgnoreCase("and")) {
                     if (isGroupCriteria) {
                        groupCriteria = groupCriteria == null ? columnCriteria : groupCriteria.and(columnCriteria);
                        continue;
                     }

                     filterCriteria = filterCriteria == null ? columnCriteria : filterCriteria.and(columnCriteria);
                  } else if (seperator.equalsIgnoreCase("or")) {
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
      } catch (Exception var22) {
         logger.log(Level.SEVERE, "error while getting report criteria " + var22.getMessage(), (Throwable)var22);
      }

      return criteriaObj;
   }

   public static JSONObject generateResourceData(SelectQuery reportQuery, DataObject columnsDO, JSONObject requestParams) {
      JSONArray events = new JSONArray();
      JSONObject resp = new JSONObject();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         long resourceID = requestParams.getLong("RESOURCE_ID");
         Row reportRow = (Row)com.manageengine.ads.fw.common.db.DBUtil.getRowFromTable("IDMFResourceMetaDetails", "RESOURCE_ID", resourceID);
         String resourceType = IDMResources.ResourceType.valueOf((String)reportRow.get("RESOURCE_TYPE")).getResType();
         String pkColumn = (String)reportRow.get("PK_COLUMN");
         List<String> nonDBColumns = IDMReportUtils.getNonDBColumns(columnsDO);
         JSONObject meta = new JSONObject();
         int page_number = requestParams.getInt("PAGE_NUMBER");
         int page_size = requestParams.getInt("PAGE_SIZE");
         Range range = com.manageengine.ads.fw.common.db.DBUtil.constructRange(page_number, page_size);
         Integer totalCount = (int)DBUtilHandler.getTotalCount(reportQuery);
         meta = JSONAPIUtil.getPaginationMeta(meta, page_number, page_size, totalCount);
         reportQuery.setRange(range);
         Connection connection = null;
         DataSet dataSet = null;

         try {
            RelationalAPI relationalAPI = DBHandler.getRelationalAPI(new String[0]);
            connection = relationalAPI.getConnection();
            dataSet = relationalAPI.executeQuery(reportQuery, connection);
            logger.log(Level.INFO, "endTime for queryGeneration :: {0}", System.currentTimeMillis());

            while (dataSet.next()) {
               JSONObject eventAttrs = JSONUtil.datasetToJson(dataSet, new ADSResourceBundle[]{rb});
               JSONObject event = new JSONObject();
               Iterator<String> attribNames = eventAttrs.keys();
               parseReportResponse(attribNames, columnsDO, eventAttrs, rb);
               Iterator<String> nonDBcolumnsItr = nonDBColumns.iterator();
               parseReportResponse(nonDBcolumnsItr, columnsDO, eventAttrs, rb);
               event.put("id", eventAttrs.get(pkColumn));
               event.put("type", resourceType);
               event.put("attributes", eventAttrs);
               events.put(event);
            }

            logger.log(Level.INFO, "endTime for dategeneration and exit :: {0}", System.currentTimeMillis());
         } catch (Exception var28) {
            logger.log(Level.SEVERE, "Error while generating individual report data : " + var28.getMessage(), (Throwable)var28);
         } finally {
            com.manageengine.ads.fw.common.db.DBUtil.safeClose(null, dataSet, null, null, connection);
         }

         resp.put("data", events);
         resp.put("meta", meta);
      } catch (Exception var30) {
         logger.log(Level.SEVERE, "Error while generating report data : " + var30.getMessage(), (Throwable)var30);
      }

      return resp;
   }

   private static void parseReportResponse(Iterator<String> attribNames, DataObject columnsDO, JSONObject eventAttrs, ADSResourceBundle rb) throws Exception {
      while (attribNames.hasNext()) {
         String columnName = attribNames.next();
         Row r = columnsDO.getRow("IDMFResourceFields", new Criteria(Column.getColumn("IDMFResourceFields", "FIELD_NAME"), columnName, 0));
         if (r != null) {
            if (eventAttrs.has(columnName) && eventAttrs.get(columnName) instanceof Boolean) {
               boolean resultStatus = eventAttrs.getBoolean(columnName);
               String successResult = r.get("CUSTOM_BOOLEAN_TRUE_MESSAGE") != null ? rb.getString((String)r.get("CUSTOM_BOOLEAN_TRUE_MESSAGE")) : "true";
               String failureResult = r.get("CUSTOM_BOOLEAN_FALSE_MESSAGE") != null ? rb.getString((String)r.get("CUSTOM_BOOLEAN_FALSE_MESSAGE")) : "false";
               eventAttrs.put(columnName, resultStatus ? successResult : failureResult);
            }

            if ((Boolean)r.get("HAS_CUSTOM_RESPONSE_METHOD")) {
               getCustomResponseParse(eventAttrs, columnName, "report");
            }

            if ((Boolean)r.get("REQUIRES_I18N")) {
               eventAttrs.put(columnName, rb.getString(eventAttrs.getString(columnName)));
            }
         }
      }

      Iterator<Row> emptyDataColumns = columnsDO.getRows(
         "IDMFResourceFields", new Criteria(Column.getColumn("IDMFResourceFields", "EMPTY_DATA_CUSTOM_MESSAGE"), null, 1)
      );

      while (emptyDataColumns.hasNext()) {
         Row r = emptyDataColumns.next();
         String columnName = (String)r.get("FIELD_NAME");
         if (!eventAttrs.has(columnName)) {
            eventAttrs.put(columnName, rb.getString((String)r.get("EMPTY_DATA_CUSTOM_MESSAGE")));
         }
      }
   }

   public static void getDropDownOption(Long dropDownID, JSONObject result) {
      try {
         ArrayList tablesList = new ArrayList();
         tablesList.add("IDMFDropDown");
         tablesList.add("IDMFDropDownOptions");
         tablesList.add("IDMFDropDownGroups");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria dropDownCrit = new Criteria(Column.getColumn("IDMFDropDown", "DROPDOWN_ID"), dropDownID, 0);
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, dropDownCrit);
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get(query);
         if (dObj.isEmpty()) {
            return;
         }

         JSONObject dropDown = new JSONObject();
         Row r = dObj.getFirstRow("IDMFDropDown");
         JSONObject dropDownMeta = new JSONObject()
            .put("DROPDOWN_HINT", r.get("DROPDOWN_HINT"))
            .put("DROPDOWN_DEFAULT_VALUE", r.get("DROPDOWN_DEFAULT_SERVER_VALUE"))
            .put("HAS_OPT_GROUP", true);
         if (dObj.size("IDMFDropDownGroups") < 1) {
            JSONArray allOptions = getFieldDropDownOptions(dObj);
            dropDown.put("DROPDOWN_META", dropDownMeta.put("HAS_OPT_GROUP", false));
            dropDown.put("DROPDOWN_DATA", allOptions);
            result.put("DROPDOWN_VALUES", dropDown);
            return;
         }

         dropDown.put("DROPDOWN_META", dropDownMeta);
         dropDown.put("DROPDOWN_DATA", getFieldDropDownGroups(dObj));
         result.put("DROPDOWN_VALUES", dropDown);
      } catch (Exception var11) {
         logger.log(Level.SEVERE, " Error while getting dropdownoptions");
      }
   }

   public static void getDropDownOption(JSONObject reportFieldAttrs) {
      try {
         Row resourceDetail = (Row)com.manageengine.ads.fw.common.db.DBUtil.getRowFromTable(
            "IDMFResources", "RESOURCE_ID", reportFieldAttrs.getLong("RESOURCE_ID")
         );
         String resourceName = (String)resourceDetail.get("RESOURCE_NAME");
         String dropDownName = resourceName + "_" + reportFieldAttrs.getString("FIELD_NAME");
         ArrayList tablesList = new ArrayList();
         tablesList.add("IDMFDropDown");
         tablesList.add("IDMFDropDownOptions");
         tablesList.add("IDMFDropDownGroups");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria dropDownCrit = new Criteria(Column.getColumn("IDMFDropDown", "DROPDOWN_NAME"), dropDownName, 0);
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, dropDownCrit);
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get(query);
         if (dObj.isEmpty()) {
            return;
         }

         JSONObject dropDown = new JSONObject();
         Row r = dObj.getFirstRow("IDMFDropDown");
         JSONObject dropDownMeta = new JSONObject()
            .put("DROPDOWN_HINT", r.get("DROPDOWN_HINT"))
            .put("DROPDOWN_DEFAULT_VALUE", r.get("DROPDOWN_DEFAULT_SERVER_VALUE"))
            .put("HAS_OPT_GROUP", true);
         if (dObj.size("IDMFDropDownGroups") < 1) {
            JSONArray allOptions = getFieldDropDownOptions(dObj);
            dropDown.put("DROPDOWN_META", dropDownMeta.put("HAS_OPT_GROUP", false));
            dropDown.put("DROPDOWN_DATA", allOptions);
            reportFieldAttrs.put("DROPDOWN_VALUES", dropDown);
            return;
         }

         dropDown.put("DROPDOWN_META", dropDownMeta);
         dropDown.put("DROPDOWN_DATA", getFieldDropDownGroups(dObj));
         reportFieldAttrs.put("DROPDOWN_VALUES", dropDown);
      } catch (Exception var13) {
         logger.log(Level.SEVERE, " Error while getting dropdownoptions");
      }
   }

   public static JSONArray getFieldDropDownOptions(DataObject dObj, Long groupID, String optionKey, String optionValue) throws Exception {
      JSONArray allOptions = new JSONArray();
      if (dObj.size("IDMFDropDownOptions") > 0) {
         dObj.sortRows("IDMFDropDownOptions", new SortColumn[]{new SortColumn(Column.getColumn("IDMFDropDownOptions", "PRIORITY"), true)});
      }

      Criteria grpCrit = groupID != null ? new Criteria(Column.getColumn("IDMFDropDownOptions", "GROUP_ID"), groupID, 0) : null;
      Iterator<Row> options = dObj.getRows("IDMFDropDownOptions", grpCrit);

      while (options.hasNext()) {
         JSONObject rowObj = DBUtil.getRowAsJSON(options.next());
         allOptions.put(new JSONObject().put(optionValue, rowObj.getString("CLIENT_VALUE")).put(optionKey, rowObj.getString("SERVER_VALUE")));
      }

      return allOptions;
   }

   public static JSONArray getFieldDropDownOptions(DataObject dObj, long... groupID) throws Exception {
      return getFieldDropDownOptions(dObj, groupID.length > 0 ? groupID[0] : null, "SERVER_VALUE", "CLIENT_VALUE");
   }

   public static JSONObject getFieldDropDownGroups(DataObject dObj, String optionKey, String optionValue) throws Exception {
      JSONObject optGroups = new JSONObject();
      dObj.sortRows("IDMFDropDownGroups", new SortColumn[]{new SortColumn(Column.getColumn("IDMFDropDownGroups", "PRIORITY"), true)});
      Iterator<Row> grps = dObj.getRows("IDMFDropDownGroups");

      while (grps.hasNext()) {
         JSONObject rowObj = DBUtil.getRowAsJSON(grps.next());
         optGroups.put(rowObj.getString("GROUP_DISPLAY_NAME"), getFieldDropDownOptions(dObj, rowObj.getLong("GROUP_ID"), optionKey, optionValue));
      }

      return optGroups;
   }

   public static JSONObject getFieldDropDownGroups(DataObject dObj) throws Exception {
      return getFieldDropDownGroups(dObj, "SERVER_VALUE", "CLIENT_VALUE");
   }

   public static int getDropDownOptionsCount(JSONArray dropDownOptions) {
      if (dropDownOptions == null) {
         return 0;
      } else {
         int total = 0;

         for (int i = 0; i < dropDownOptions.length(); i++) {
            JSONObject dropDownOption = dropDownOptions.getJSONObject(i);
            total++;
            if (dropDownOption.has("OPT_GROUP")) {
               total += getDropDownOptionsCount(dropDownOption.getJSONArray("OPT_GROUP"));
            }
         }

         return total;
      }
   }

   static {
      IDMReportGenerationInteface reportAdapter = null;

      try {
         reportAdapter = IDMAPIFactory.getReportGenerationDetailsImpl();
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Error while initialising  REPORT_ADAPTER :: ", (Throwable)var5);
      } finally {
         REPORT_ADAPTER = reportAdapter;
      }
   }
}
