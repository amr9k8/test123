package com.manageengine.ads.fw.common.reports.handler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.logtypefields.Field;
import com.manageengine.ads.fw.common.logtypefields.LogtypeFieldUtil;
import com.manageengine.ads.fw.common.reports.ReportSourceTypes;
import com.manageengine.ads.fw.common.reports.adapter.CustomReportsAdapter;
import com.manageengine.ads.fw.common.reports.adapter.ReportsQueryAdapter;
import com.manageengine.ads.fw.common.reports.adapter.ReportsResponseAdapter;
import com.manageengine.ads.fw.common.reports.criteria.CriteriaGroup;
import com.manageengine.ads.fw.common.reports.criteria.CriteriaHandler;
import com.manageengine.ads.fw.common.reports.util.CustomReportDefaults;
import com.manageengine.ads.fw.common.reports.util.ReportsFactory;
import com.manageengine.ads.fw.common.reports.util.ReportsUtil;
import com.manageengine.ads.fw.common.reports.util.ViewsUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class CustomReportsHandler {
   private static final Logger LOGGER = Logger.getLogger(CustomReportsHandler.class.getName());

   public static int getCustomReportsDefault(JSONObject reqJSONObject, ResponseBuilder responseBuilder) throws Exception {
      JSONObject response = new JSONObject();
      response.put("REPORT_GROUPS", getCustomReportsGroups());
      getCriteriaFieldDetails(response);
      responseBuilder.setResponse(response);
      return 0;
   }

   public static int getCustomReportGroups(JSONObject reqJSONObject, ResponseBuilder responseBuilder) throws Exception {
      JSONObject response = new JSONObject();
      response.put("REPORT_GROUPS", getCustomReportsGroups());
      responseBuilder.setResponse(response);
      return 0;
   }

   private static void getCriteriaFieldDetails(JSONObject response) throws Exception {
      CustomReportsAdapter customReportsAdapter = ReportsFactory.getInstance().getCustomReportsAdapter();
      if (customReportsAdapter != null) {
         customReportsAdapter.getCriteriaFields(response);
      } else {
         JSONObject criteriaFields = new JSONObject();
         JSONObject summaryFields = new JSONObject();
         ADSResourceBundle i18n = I18N.getInstance().getBundle();
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSFields"));
         selectQuery.addJoin(new Join("ADSFields", "ADSFieldRunTimeTypes", new String[]{"RUN_TIME_TYPE_ID"}, new String[]{"RUN_TIME_TYPE_ID"}, 1));
         selectQuery.addSelectColumn(Column.getColumn("ADSFields", "FIELD_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSFields", "NAME"));
         selectQuery.addSelectColumn(Column.getColumn("ADSFields", "RUN_TIME_TYPE_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSFields", "IS_PREDEFINED"));
         selectQuery.addSelectColumn(Column.getColumn("ADSFields", "DISPLAY_NAME"));
         selectQuery.addSelectColumn(Column.getColumn("ADSFieldRunTimeTypes", "RUN_TIME_TYPE_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSFieldRunTimeTypes", "RUN_TIME_TYPE_CLIENT_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSFieldRunTimeTypes", "RUN_TIME_TYPE"));
         DataObject adsFieldsDO = DBHandler.getPersistenceObject().get(selectQuery);
         Iterator<?> it = adsFieldsDO.getRows("ADSFields");
         JSONArray criteriaFieldArray = new JSONArray();
         JSONArray summaryFieldArray = new JSONArray();
         DataObject adsFieldValueOptionsDO = LogtypeFieldUtil.getFieldTypeDataobject();

         while (it.hasNext()) {
            Row row = (Row)it.next();
            Field adsField = new Field(row);
            Object fieldId = adsField.getFieldId();
            String fieldName = adsField.getName();
            Criteria criteria = new Criteria(Column.getColumn("ADSFieldRunTimeTypes", "RUN_TIME_TYPE_ID"), row.get("RUN_TIME_TYPE_ID"), 0);
            Integer fieldRunTimeTypeClientID = (Integer)adsFieldsDO.getRow("ADSFieldRunTimeTypes", criteria).get("RUN_TIME_TYPE_CLIENT_ID");
            List<String> criteriaExcludeFields = ReportsUtil.getCriteriaExcludeFields();
            String title;
            if (adsField.isPredefinedField()) {
               title = i18n.getString(fieldName);
            } else {
               title = adsField.getDisplayName();
            }

            if (!criteriaExcludeFields.contains(fieldName)) {
               JSONObject criteriaField = new JSONObject();
               criteriaField.put("id", fieldName);
               criteriaField.put("title", title);
               criteriaField.put("value", fieldName);
               criteriaField.put("type", fieldRunTimeTypeClientID);
               criteriaField.put("valueOptions", ReportsUtil.getFieldValue(fieldName, adsFieldValueOptionsDO));
               criteriaFieldArray.put(criteriaField);
            }

            List<String> summaryExcludeFields = ReportsUtil.getSummaryExcludeFields();
            if (!summaryExcludeFields.contains(fieldName)) {
               JSONObject summaryField = new JSONObject();
               summaryField.put("id", fieldId);
               summaryField.put("title", title);
               summaryField.put("value", fieldName);
               summaryField.put("type", fieldRunTimeTypeClientID);
               summaryField.put("valueOptions", ReportsUtil.getFieldValue(fieldName, adsFieldValueOptionsDO));
               summaryFieldArray.put(summaryField);
            }
         }

         JSONArray criteriaFieldsGrps = new JSONArray();
         JSONObject criteriaFieldsGroup = new JSONObject();
         criteriaFieldsGroup.put("title", "All Fields");
         criteriaFieldsGroup.put("value", i18n.getString("ads.common.fields.all_fields"));
         criteriaFieldsGroup.put("options", criteriaFieldArray);
         criteriaFieldsGrps.put(criteriaFieldsGroup);
         JSONArray summaryFieldsGrps = new JSONArray();
         JSONObject summaryFieldsGroup = new JSONObject();
         summaryFieldsGroup.put("title", "All Fields");
         summaryFieldsGroup.put("value", i18n.getString("ads.common.fields.all_fields"));
         summaryFieldsGroup.put("options", summaryFieldArray);
         summaryFieldsGrps.put(summaryFieldsGroup);
         criteriaFields.put("groups", criteriaFieldsGrps);
         summaryFields.put("groups", summaryFieldsGrps);
         response.put("CRITERIA_FIELDS", criteriaFields);
         response.put("SUMMARY_FIELDS", summaryFields);
      }
   }

   private static JSONArray getCustomReportsGroups() throws Exception {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsGroups"));
      query.addSelectColumn(Column.getColumn("FwReportsGroups", "GROUP_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsGroups", "GROUP_NAME"));
      query.addSelectColumn(Column.getColumn("FwReportsGroups", "DISPLAY_NAME"));
      query.addSelectColumn(Column.getColumn("FwReportsGroups", "IS_PREDEFINED"));
      Criteria crit = new Criteria(Column.getColumn("FwReportsGroups", "IS_PREDEFINED"), Boolean.FALSE, 0);
      query.setCriteria(crit);
      DataObject dObj = DBHandler.getPersistence().get(query);
      ADSResourceBundle i18n = I18N.getInstance().getBundle();
      JSONArray groups = new JSONArray();
      if (dObj.isEmpty()) {
         long groupId = ReportsUtil.addAndGetGroupID("Default Group");
         JSONObject group = new JSONObject();
         group.put("SERVER_VALUE", groupId);
         group.put("CLIENT_VALUE", "Default Group");
         groups.put(group);
      } else {
         Iterator<?> it = dObj.getRows("FwReportsGroups");

         while (it.hasNext()) {
            Row row = (Row)it.next();
            JSONObject group = new JSONObject();
            group.put("SERVER_VALUE", row.get("GROUP_ID"));
            group.put("CLIENT_VALUE", ReportsUtil.getDisplayName(row, "GROUP_NAME", i18n));
            groups.put(group);
         }
      }

      return groups;
   }

   private static boolean checkForDuplicateReportNames(String repName, Long reportId, boolean excludeCurrReportID) throws Exception {
      SelectQuery sQuery = new SelectQueryImpl(Table.getTable("FwReports"));
      sQuery.addSelectColumn(Column.getColumn("FwReports", "REPORT_ID"));
      sQuery.addSelectColumn(Column.getColumn("FwReports", "IS_PREDEFINED"));
      sQuery.addSelectColumn(Column.getColumn("FwReports", "REPORT_NAME"));
      Criteria dCrit = new Criteria(Column.getColumn("FwReports", "IS_PREDEFINED"), Boolean.FALSE, 0);
      dCrit = dCrit.and(new Criteria(Column.getColumn("FwReports", "REPORT_NAME"), repName, 0));
      if (excludeCurrReportID) {
         dCrit = dCrit.and(new Criteria(Column.getColumn("FwReports", "REPORT_ID"), reportId, 1));
      }

      sQuery.setCriteria(dCrit);
      return DBUtilHandler.getTotalCount(sQuery) > 0L;
   }

   public static int getCustomReportCreators(ResponseBuilder responseBuilder) throws Exception {
      JSONArray result = new JSONArray();
      JSONArray usersObjects = new JSONArray();
      ADSResourceBundle i18n = I18N.getInstance().getBundle(UserHandler.getUserId());
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReports"));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "REPORT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "SOURCE"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsVsUsers", "UNIQUE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsVsUsers", "REPORT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsVsUsers", "USER_ID"));
      selectQuery.addJoin(new Join("FwReports", "FwReportsVsUsers", new String[]{"REPORT_ID"}, new String[]{"REPORT_ID"}, 1));
      selectQuery.setCriteria(new Criteria(Column.getColumn("FwReports", "SOURCE"), ReportSourceTypes.CUSTOM.getValue(), 0));
      CustomReportsAdapter customReportsAdapter = ReportsFactory.getInstance().getCustomReportsAdapter();
      if (customReportsAdapter != null) {
         selectQuery = customReportsAdapter.modifyCustomReportsCreatorsSQ(selectQuery);
      }

      DataObject dObj = DBHandler.getPersistence().get(selectQuery);
      JSONArray usersInfo = UserHandler.getAllUsersInfo();
      HashMap<Long, String> userIdVsUserMailMap = new HashMap<>();

      for (int i = 0; i < usersInfo.length(); i++) {
         JSONObject userInfo = (JSONObject)usersInfo.get(i);
         userIdVsUserMailMap.put(userInfo.getLong("aaaUserId"), userInfo.getString("userMail"));
      }

      Set<Long> processedUsers = new HashSet<>();
      Iterator<?> reportsRowsIterator = dObj.getRows("FwReports", new Criteria(Column.getColumn("FwReports", "SOURCE"), ReportSourceTypes.CUSTOM.getValue(), 0));

      while (reportsRowsIterator.hasNext()) {
         Row reportsRow = (Row)reportsRowsIterator.next();
         Row reportsVsUsersRow = dObj.getRow("FwReportsVsUsers", reportsRow);
         if (reportsVsUsersRow != null) {
            Long serverValue = (Long)reportsVsUsersRow.get("USER_ID");
            if (!processedUsers.contains(serverValue)) {
               String clientValue = userIdVsUserMailMap.get(serverValue);
               JSONObject userObject = new JSONObject();
               userObject.put("CLIENT_VALUE", clientValue);
               userObject.put("SERVER_VALUE", serverValue);
               usersObjects.put(userObject);
               processedUsers.add(serverValue);
            }
         }
      }

      if (usersObjects.length() != 0) {
         JSONObject userGroup = new JSONObject();
         userGroup.put("SERVER_VALUE", "USER");
         userGroup.put("CLIENT_VALUE", i18n.getString("its.common.text.users"));
         userGroup.put("OPT_GROUP", usersObjects);
         result.put(userGroup);
      }

      if (customReportsAdapter != null) {
         result = customReportsAdapter.getCustomReportsCreatorsPostProcess(dObj, result);
      }

      JSONObject reportCreatedByInfo = new JSONObject();
      reportCreatedByInfo.put("REPORT_CREATED_BY_INFO", result);
      responseBuilder.setResponse(reportCreatedByInfo);
      return 0;
   }

   public static int addCustomReport(JSONObject reqJSONObject, ResponseBuilder responseBuilder) throws Exception {
      CustomReportsAdapter customReportsAdapter = ReportsFactory.getInstance().getCustomReportsAdapter();
      if (customReportsAdapter != null) {
         customReportsAdapter.addCustomReportPreProcess(reqJSONObject);
      }

      JSONObject customReportDetails = reqJSONObject.getJSONObject("CUSTOM_REPORT_DETAILS");
      String repName = customReportDetails.getString("REPORTNAME");
      if (checkForDuplicateReportNames(repName, null, false)) {
         return 2000;
      } else {
         DataObject dObj = new WritableDataObject();
         if (customReportDetails.has("REPORT_ID") && !customReportDetails.optBoolean("IS_CLONE")) {
            prepareCopyCustomReportDO(reqJSONObject, dObj);
         } else {
            prepareCustomReportDO(customReportDetails, dObj, true);
         }

         ObjectFactory.getInstance()
            .getFeatureAdapter()
            .validateFeatureLimitAndPersist(
               "CUSTOM_REPORTS", true, 1L, Persistence.class.getMethod("update", DataObject.class), DBHandler.getPersistence(), dObj
            );
         Long reportId = (Long)dObj.getFirstValue("FwReports", "REPORT_ID");
         JSONObject result = new JSONObject();
         result.put("REPORT_ID", reportId);
         if (customReportsAdapter != null) {
            customReportsAdapter.addCustomReportPostProcess(reportId, UserHandler.getUserId());
         }

         responseBuilder.setResponse(result);
         return 0;
      }
   }

   private static void prepareCustomReportDO(JSONObject customReportDetails, DataObject dObj, boolean isAddOperation) throws Exception {
      CustomReportsAdapter customReportsAdapter = ReportsFactory.getInstance().getCustomReportsAdapter();
      Long reportGroupId = customReportDetails.optLong("REPORTGROUPID");
      String repName = customReportDetails.getString("REPORTNAME");
      String criteria = customReportDetails.optString("REPORTCRITERIA");
      String newRepType = customReportDetails.getString("REPORTTYPE");
      boolean isClone = customReportDetails.optBoolean("IS_CLONE");
      Long oldReportGroupID = 0L;
      String oldRepType;
      Row reportRow;
      if (isAddOperation) {
         reportRow = new Row("FwReports");
         oldRepType = null;
      } else {
         reportRow = dObj.getFirstRow("FwReports");
         oldRepType = (String)dObj.getFirstValue("FwReportsTypes", "REPORT_TYPE");
         oldReportGroupID = (Long)reportRow.get("GROUP_ID");
      }

      if (reportGroupId == 0L) {
         reportGroupId = ReportsUtil.addAndGetGroupID(customReportDetails.getString("REPORTGROUP"));
      }

      reportRow.set("GROUP_ID", reportGroupId);
      reportRow.set("REPORT_NAME", repName);
      DataAccess.generateValues(reportRow);
      String uniqueKey = "CUSTOM_REPORTS_" + reportRow.get("REPORT_ID");
      reportRow.set("UNIQUE_KEY", uniqueKey);
      reportRow.set("REPORT_TYPE_ID", ReportsUtil.getReportTypeId(newRepType));
      reportRow.set("SOURCE", ReportSourceTypes.CUSTOM.getValue());
      if (criteria != null && !criteria.isEmpty()) {
         CriteriaHandler ch = CriteriaHandler.populate(new JSONObject(criteria));
         reportRow.set("CRITERIA", ch.getJSON().toString());
      }

      reportRow.set("IS_PREDEFINED", Boolean.FALSE);
      if (isAddOperation) {
         dObj.addRow(reportRow);
      } else {
         dObj.updateRow(reportRow);
      }

      Object reportId = reportRow.get("REPORT_ID");
      if (!isAddOperation && !oldReportGroupID.equals(reportGroupId)) {
         ReportsUtil.assignReportGroupAccess(reportGroupId, UserHandler.getUserId());
         reassignCustomGroupAccess(reportGroupId, (Long)reportId);
      }

      switch (newRepType) {
         case "normal":
            if (!"normal".equalsIgnoreCase(oldRepType)) {
               if (isClone) {
                  long cloneReportId = customReportDetails.getLong("REPORT_ID");
                  getReportFields(dObj, reportRow, cloneReportId);
                  getReportView(dObj, reportRow, cloneReportId);
               } else {
                  CustomReportDefaults.setDefaultView(dObj, reportId, customReportDetails.optLong("USER_ID"));
                  CustomReportDefaults.setDefaultADSTableFields(dObj, reportId);
               }
            }
            break;
         case "matrix": {
            Row viewRow = new Row("FwReportsViews");
            viewRow.set("REPORT_ID", reportId);
            viewRow.set("VIEW_NAME", repName);
            viewRow.set("VIEW_TYPE_ID", ViewsUtil.getViewTypeId("MATRIX"));
            viewRow.set("IS_PREDEFINED", Boolean.FALSE);
            dObj.addRow(viewRow);
            CustomReportDefaults.setDefaultADSTableFields(dObj, reportId);
            JSONObject matrixFields = customReportDetails.getJSONObject("PIVOT_FIELDS");
            ViewsUtil.addViewsRow(dObj, viewRow.get("VIEW_ID"), matrixFields.getJSONObject("ROW_FIELD"));
            ViewsUtil.addViewsColumn(dObj, viewRow.get("VIEW_ID"), matrixFields.getJSONObject("COLUMN_FIELD"));
            break;
         }
         case "summary": {
            Row viewRow = new Row("FwReportsViews");
            viewRow.set("REPORT_ID", reportId);
            viewRow.set("VIEW_NAME", repName);
            viewRow.set("VIEW_TYPE_ID", ViewsUtil.getViewTypeId("SUMMARY"));
            viewRow.set("IS_PREDEFINED", Boolean.FALSE);
            dObj.addRow(viewRow);
            ViewsUtil.addViewsRows(dObj, viewRow.get("VIEW_ID"), customReportDetails.getJSONArray("SUMMARY_FIELDS"));
            CustomReportDefaults.setDefaultADSTableFields(dObj, reportId);
            break;
         }
         case "multi":
            JSONArray multiReportIds = customReportDetails.getJSONArray("REPORT_IDS");

            for (int i = 0; i < multiReportIds.length(); i++) {
               Row multiReportRow = new Row("FwMultiReportMapping");
               multiReportRow.set("REPORT_ID", reportId);
               multiReportRow.set("REFERENCE_REPORT_ID", multiReportIds.get(i));
               multiReportRow.set("PRIORITY", i + 1);
               dObj.addRow(multiReportRow);
            }
            break;
         case "custom_widget":
            if (customReportsAdapter != null) {
               customReportsAdapter.prepareDOForCustomWidgetReport(customReportDetails, dObj, (Long)reportId);
            }
      }

      if (customReportsAdapter != null) {
         customReportsAdapter.prepareCustomReportsDOPostProcess(customReportDetails, dObj, reportRow.get("REPORT_ID"));
      }
   }

   private static void reassignCustomGroupAccess(Long newGroupId, Long newReportId) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReportsGroupsVsUsers"));
      ReportsUtil.selectGroupsVsUsersColumns(selectQuery);
      selectQuery.setCriteria(new Criteria(Column.getColumn("FwReportsGroupsVsUsers", "GROUP_ID"), newGroupId, 0));
      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      if (!dataObject.isEmpty()) {
         Long uniqueID = (Long)dataObject.getFirstValue("FwReportsGroupsVsUsers", "UNIQUE_ID");
         UpdateQuery updateQuery = new UpdateQueryImpl("FwReportsVsUsers");
         updateQuery.setCriteria(new Criteria(Column.getColumn("FwReportsVsUsers", "REPORT_ID"), newReportId, 0));
         updateQuery.setUpdateColumn("REFERENCE_UNIQUE_ID", uniqueID);
         DBHandler.getPersistenceObject().update(updateQuery);
      } else {
         LOGGER.log(Level.INFO, "Error while getting new group id's access row");
      }
   }

   private static void prepareCopyCustomReportDO(JSONObject requestJSON, DataObject doo) throws Exception {
      JSONObject customReportDetails = requestJSON.getJSONObject("CUSTOM_REPORT_DETAILS");
      long reportId = customReportDetails.getLong("REPORT_ID");
      JSONObject filter = null;
      long groupId = customReportDetails.optLong("REPORTGROUPID");
      String repName = customReportDetails.getString("REPORTNAME");
      String filterCriteria = customReportDetails.optString("REPORTCRITERIA");
      String newRepType = customReportDetails.getString("REPORTTYPE");
      if (!filterCriteria.isEmpty()) {
         filter = new JSONObject(filterCriteria);
      }

      if (groupId == 0L) {
         groupId = ReportsUtil.addAndGetGroupID(customReportDetails.getString("REPORTGROUP"));
      }

      Row reportRow = getNewReportRow(reportId);
      reportRow.set("REPORT_NAME", repName);
      reportRow.set("DESCRIPTION", repName);
      reportRow.set("GROUP_ID", groupId);
      reportRow.set("SOURCE", ReportSourceTypes.CUSTOM.getValue());
      reportRow.set("IS_PREDEFINED", Boolean.FALSE);
      DataAccess.generateValues(reportRow);
      String uniqueKey = "CUSTOM_REPORTS_" + reportRow.get("REPORT_ID");
      reportRow.set("UNIQUE_KEY", uniqueKey);

      JSONObject jsonCriteria;
      try {
         jsonCriteria = new JSONObject((String)reportRow.get("CRITERIA"));
      } catch (Exception var20) {
         jsonCriteria = new JSONObject();
         LOGGER.log(Level.SEVERE, "JSON Exception Occurs in Criteria ::: {0}", reportRow.get("CRITERIA"));
      }

      CriteriaHandler criteriaHandler;
      if (jsonCriteria.length() > 0) {
         criteriaHandler = CriteriaHandler.populate(jsonCriteria);
      } else {
         criteriaHandler = new CriteriaHandler();
      }

      String logtype = jsonCriteria.optString("logtype", null);
      JSONArray firstFilter = filter.getJSONArray("crit");

      for (int i = 0; i < firstFilter.length(); i++) {
         JSONObject subFilter = firstFilter.getJSONObject(i);
         CriteriaGroup criteriaGroup = CriteriaGroup.populate(subFilter);
         criteriaHandler.addCriteriaGroup(criteriaGroup);
      }

      JSONObject criteriaJSON = criteriaHandler.getJSON();
      if (logtype != null) {
         criteriaJSON.put("logtype", logtype);
      }

      LOGGER.log(Level.INFO, "New Custom Report Criteria :: {0}", criteriaJSON.toString());
      reportRow.set("CRITERIA", criteriaJSON.toString());
      doo.addRow(reportRow);
      switch (newRepType) {
         case "normal":
            getReportFields(doo, reportRow, reportId);
            getReportView(doo, reportRow, reportId);
            break;
         case "matrix":
         case "summary":
            getReportView(doo, reportRow, reportId);
            break;
         case "multi":
            getMultiReportMapping(doo, reportRow, reportId);
      }
   }

   private static Row getNewReportRow(long reportId) throws DataAccessException {
      DataObject existingReportDO = DBHandler.getPersistence().get("FwReports", new Criteria(Column.getColumn("FwReports", "REPORT_ID"), reportId, 0));
      Row existingRow = existingReportDO.getFirstRow("FwReports");
      Row newRow = new Row("FwReports");
      newRow.set("REPORT_TYPE_ID", existingRow.get("REPORT_TYPE_ID"));
      newRow.set("CRITERIA", existingRow.get("CRITERIA"));
      return newRow;
   }

   private static void getReportFields(DataObject doo, Row reportRow, long reportId) throws DataAccessException {
      DataObject fieldDo = DBHandler.getPersistence()
         .get("FwReportsVsADSFields", new Criteria(Column.getColumn("FwReportsVsADSFields", "REPORT_ID"), reportId, 0));
      Iterator<?> it = fieldDo.getRows("FwReportsVsADSFields");

      while (it.hasNext()) {
         Row oldRow = (Row)it.next();
         Row newRow = new Row("FwReportsVsADSFields");
         newRow.set("REPORT_ID", reportRow.get("REPORT_ID"));
         newRow.set("FIELD_ID", oldRow.get("FIELD_ID"));
         newRow.set("DISPLAY_NAME", oldRow.get("DISPLAY_NAME"));
         newRow.set("IS_ENABLED", oldRow.get("IS_ENABLED"));
         newRow.set("PRIORITY", oldRow.get("PRIORITY"));
         doo.addRow(newRow);
      }
   }

   private static void getReportView(DataObject doo, Row reportRow, long reportId) throws Exception {
      ADSResourceBundle i18n = I18N.getInstance().getBundle();
      String[] viewIDStrArr = new String[]{"VIEW_ID"};
      String[] columnIDStrArr = new String[]{"COLUMN_ID"};
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsViews"));
      query.addSelectColumn(Column.getColumn(null, "*"));
      query.addJoin(new Join("FwReportsViews", "FwReportsViewsRows", viewIDStrArr, viewIDStrArr, 1));
      query.addJoin(new Join("FwReportsViews", "FwReportsViewsColumns", viewIDStrArr, viewIDStrArr, 1));
      query.addJoin(new Join("FwReportsViewsColumns", "FwReportsViewsColumnValues", columnIDStrArr, columnIDStrArr, 1));
      query.addJoin(new Join("FwReportsViews", "FwReportsViewsData", viewIDStrArr, viewIDStrArr, 1));
      query.setCriteria(new Criteria(Column.getColumn("FwReportsViews", "REPORT_ID"), reportId, 0));
      DataObject viewDO = DBHandler.getPersistence().get(query);
      Iterator<?> viewIT = viewDO.getRows("FwReportsViews");

      while (viewIT.hasNext()) {
         Row oldRow = (Row)viewIT.next();
         boolean isPredefined = (Boolean)oldRow.get("IS_PREDEFINED");
         Row newRow = new Row("FwReportsViews");
         if (isPredefined) {
            newRow.set("VIEW_NAME", i18n.getString((String)oldRow.get("VIEW_NAME")));
            newRow.set("DISPLAY_NAME", i18n.getString((String)oldRow.get("DISPLAY_NAME")));
         } else {
            newRow.set("VIEW_NAME", oldRow.get("VIEW_NAME"));
            newRow.set("DISPLAY_NAME", oldRow.get("DISPLAY_NAME"));
         }

         newRow.set("VIEW_TYPE_ID", oldRow.get("VIEW_TYPE_ID"));
         newRow.set("IS_ENABLED", oldRow.get("IS_ENABLED"));
         newRow.set("PRIORITY", oldRow.get("PRIORITY"));
         newRow.set("DESCRIPTION", oldRow.get("DESCRIPTION"));
         newRow.set("IS_PREDEFINED", Boolean.FALSE);
         newRow.set("REPORT_ID", reportRow.get("REPORT_ID"));
         doo.addRow(newRow);
         Iterator<?> rowsIT = viewDO.getRows("FwReportsViewsRows", new Criteria(Column.getColumn("FwReportsViewsRows", "VIEW_ID"), oldRow.get("VIEW_ID"), 0));

         while (rowsIT.hasNext()) {
            Row oldR = (Row)rowsIT.next();
            Row newR = new Row("FwReportsViewsRows");
            newR.set("VIEW_ID", newRow.get("VIEW_ID"));
            newR.set("FIELD_ID", oldR.get("FIELD_ID"));
            newR.set("PRIORITY", oldR.get("PRIORITY"));
            newR.set("SORT_BY", oldR.get("SORT_BY"));
            doo.addRow(newR);
         }

         Iterator<?> columnIT = viewDO.getRows(
            "FwReportsViewsColumns", new Criteria(Column.getColumn("FwReportsViewsColumns", "VIEW_ID"), oldRow.get("VIEW_ID"), 0)
         );

         while (columnIT.hasNext()) {
            newRow.set("IS_PREDEFINED", Boolean.TRUE);
            Row oldR = (Row)columnIT.next();
            Row newR = new Row("FwReportsViewsColumns");
            newR.set("VIEW_ID", newRow.get("VIEW_ID"));
            newR.set("FIELD_ID", oldR.get("FIELD_ID"));
            newR.set("PRIORITY", oldR.get("PRIORITY"));
            doo.addRow(newR);
            Iterator<?> valuesIT = viewDO.getRows(
               "FwReportsViewsColumnValues", new Criteria(Column.getColumn("FwReportsViewsColumnValues", "COLUMN_ID"), oldR.get("COLUMN_ID"), 0)
            );

            while (valuesIT.hasNext()) {
               Row oldV = (Row)valuesIT.next();
               Row newV = new Row("FwReportsViewsColumnValues");
               newV.set("COLUMN_ID", newR.get("COLUMN_ID"));
               newV.set("COLUMN_VALUE_NAME", oldV.get("COLUMN_VALUE_NAME"));
               newV.set("PRIORITY", oldV.get("PRIORITY"));
               newV.set("DISPLAY_NAME", oldV.get("DISPLAY_NAME"));
               doo.addRow(newV);
            }
         }

         Iterator<?> viewsDataIt = viewDO.getRows(
            "FwReportsViewsData", new Criteria(Column.getColumn("FwReportsViewsData", "VIEW_ID"), oldRow.get("VIEW_ID"), 0)
         );

         while (viewsDataIt.hasNext()) {
            Row oldR = (Row)viewsDataIt.next();
            Row newR = new Row("FwReportsViewsData");
            newR.set("VIEW_ID", newRow.get("VIEW_ID"));
            newR.set("FIELD_ID", oldR.get("FIELD_ID"));
            newR.set("DISPLAY_NAME", i18n.getString((String)oldR.get("DISPLAY_NAME")));
            newR.set("PRIORITY", oldR.get("PRIORITY"));
            newR.set("TYPE", oldR.get("TYPE"));
            doo.addRow(newR);
         }
      }
   }

   private static void getMultiReportMapping(DataObject doo, Row reportRow, long reportId) throws DataAccessException {
      DataObject multiReportDo = DBHandler.getPersistence()
         .get("FwMultiReportMapping", new Criteria(Column.getColumn("FwMultiReportMapping", "REPORT_ID"), reportId, 0));
      Iterator<?> it = multiReportDo.getRows("FwMultiReportMapping");

      while (it.hasNext()) {
         Row oldRow = (Row)it.next();
         Row newRow = new Row("FwMultiReportMapping");
         newRow.set("REPORT_ID", reportRow.get("REPORT_ID"));
         newRow.set("REFERENCE_REPORT_ID", oldRow.get("REFERENCE_REPORT_ID"));
         newRow.set("DISPLAY_NAME", oldRow.get("DISPLAY_NAME"));
         newRow.set("PRIORITY", oldRow.get("PRIORITY"));
         doo.addRow(newRow);
      }
   }

   public static int updateCustomReport(JSONObject reqJSONObject, ResponseBuilder responseBuilder) throws Exception {
      if (!UserHandler.isAdmin()) {
         throw BaseStatusCode.getBaseStatusCode(7426);
      } else {
         JSONObject customReportDetails = reqJSONObject.getJSONObject("CUSTOM_REPORT_DETAILS");
         long reportId = customReportDetails.getLong("REPORT_ID");
         String repName = customReportDetails.getString("REPORTNAME");
         if (checkForDuplicateReportNames(repName, reportId, true)) {
            return 2000;
         } else {
            SelectQuery query = new SelectQueryImpl(Table.getTable("FwReports"));
            ReportsUtil.selectReportsColumns(query);
            ReportsUtil.selectReportsTypesColumns(query);
            ReportsUtil.selectMultiReportsColumns(query);
            ReportsUtil.selectReportsVsFieldsColumns(query);
            ReportsUtil.selectReportsViewsColumns(query);
            ReportsUtil.selectReportsViewsRowsColumns(query);
            ReportsUtil.selectReportsViewsColColumns(query);
            ReportsUtil.selectReportsViewsColValuesColumns(query);
            query.addJoin(new Join("FwReports", "FwReportsTypes", new String[]{"REPORT_TYPE_ID"}, new String[]{"REPORT_TYPE_ID"}, 1));
            query.addJoin(new Join("FwReports", "FwReportsGroups", new String[]{"GROUP_ID"}, new String[]{"GROUP_ID"}, 1));
            query.addJoin(new Join("FwReports", "FwMultiReportMapping", new String[]{"REPORT_ID"}, new String[]{"REPORT_ID"}, 1));
            query.addJoin(new Join("FwReports", "FwReportsVsADSFields", new String[]{"REPORT_ID"}, new String[]{"REPORT_ID"}, 1));
            query.addJoin(new Join("FwReports", "FwReportsViews", new String[]{"REPORT_ID"}, new String[]{"REPORT_ID"}, 1));
            query.addJoin(new Join("FwReportsViews", "FwReportsViewsRows", new String[]{"VIEW_ID"}, new String[]{"VIEW_ID"}, 1));
            query.addJoin(new Join("FwReportsViews", "FwReportsViewsColumns", new String[]{"VIEW_ID"}, new String[]{"VIEW_ID"}, 1));
            query.addJoin(new Join("FwReportsViewsColumns", "FwReportsViewsColumnValues", new String[]{"COLUMN_ID"}, new String[]{"COLUMN_ID"}, 1));
            Criteria crit = new Criteria(Column.getColumn("FwReports", "REPORT_ID"), reportId, 0);
            query.setCriteria(crit);
            ReportsQueryAdapter customReportsQueryAdapter = ReportsFactory.getInstance().customReportsQueryAdapter();
            if (customReportsQueryAdapter != null) {
               query = customReportsQueryAdapter.getModifiedQuery(query);
            }

            DataObject dObj = DBHandler.getPersistenceLiteObject().get(query);
            CustomReportsAdapter customReportsAdapter = ReportsFactory.getInstance().getCustomReportsAdapter();
            JSONObject reportAccess = customReportsAdapter.hasEditAccess(UserHandler.getUserId(), reportId, dObj);
            if (!reportAccess.optBoolean("ACTION_ALLOWED")) {
               throw BaseStatusCode.getBaseStatusCode(7426);
            } else {
               String oldRepType = (String)dObj.getFirstValue("FwReportsTypes", "REPORT_TYPE");
               String newRepType = customReportDetails.getString("REPORTTYPE");
               if (!oldRepType.equalsIgnoreCase("normal") || !oldRepType.equalsIgnoreCase(newRepType)) {
                  dObj.deleteRows("FwReportsViews", new Criteria(Column.getColumn("FwReportsViews", "REPORT_ID"), reportId, 0));
                  dObj.deleteRows("FwReportsVsADSFields", new Criteria(Column.getColumn("FwReportsVsADSFields", "REPORT_ID"), reportId, 0));
               }

               dObj.deleteRows("FwMultiReportMapping", new Criteria(Column.getColumn("FwMultiReportMapping", "REPORT_ID"), reportId, 0));
               if (customReportsQueryAdapter != null) {
                  dObj = customReportsQueryAdapter.getModifiedDataObject(dObj);
               }

               dObj = DBHandler.getPersistenceLiteObject().update(dObj);
               prepareCustomReportDO(customReportDetails, dObj, false);
               DBHandler.getPersistenceLiteObject().update(dObj);
               JSONObject result = new JSONObject();
               result.put("REPORT_ID", reportId);
               responseBuilder.setResponse(result);
               return 0;
            }
         }
      }
   }

   public static int editCustomReport(JSONObject reqJSONObject, ResponseBuilder responseBuilder) throws Exception {
      if (!UserHandler.isAdmin()) {
         throw BaseStatusCode.getBaseStatusCode(7426);
      } else {
         JSONObject result = new JSONObject();
         long userID = UserHandler.getUserId();
         HashSet<Long> adminUserIDs = UserHandler.getAdminUserIDs();
         long reportId = reqJSONObject.getLong("REPORT_ID");
         boolean isClone = reqJSONObject.optBoolean("IS_CLONE");
         SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsModules"));
         ReportsUtil.selectReportsModulesColumns(query);
         ReportsUtil.selectReportsCategoriesColumns(query);
         ReportsUtil.selectReportsColumns(query);
         ReportsUtil.selectReportsGroupsColumns(query);
         ReportsUtil.selectReportsTypesColumns(query);
         ReportsUtil.selectMultiReportsColumns(query);
         ReportsUtil.selectReportsViewsColumns(query);
         ReportsUtil.selectReportsViewsRowsColumns(query);
         ReportsUtil.selectReportsViewsColColumns(query);
         ReportsUtil.selectReportsViewsColValuesColumns(query);
         query.addJoin(new Join("FwReportsModules", "FwReportsCategories", new String[]{"MODULE_ID"}, new String[]{"MODULE_ID"}, 2));
         query.addJoin(new Join("FwReportsCategories", "FwReportsGroups", new String[]{"CATEGORY_ID"}, new String[]{"CATEGORY_ID"}, 2));
         query.addJoin(new Join("FwReportsGroups", "FwReports", new String[]{"GROUP_ID"}, new String[]{"GROUP_ID"}, 2));
         query.addJoin(new Join("FwReports", "FwReportsTypes", new String[]{"REPORT_TYPE_ID"}, new String[]{"REPORT_TYPE_ID"}, 2));
         query.addJoin(new Join("FwReports", "FwMultiReportMapping", new String[]{"REPORT_ID"}, new String[]{"REPORT_ID"}, 1));
         query.addJoin(new Join("FwReports", "FwReportsViews", new String[]{"REPORT_ID"}, new String[]{"REPORT_ID"}, 1));
         query.addJoin(new Join("FwReportsViews", "FwReportsViewsRows", new String[]{"VIEW_ID"}, new String[]{"VIEW_ID"}, 1));
         query.addJoin(new Join("FwReportsViews", "FwReportsViewsColumns", new String[]{"VIEW_ID"}, new String[]{"VIEW_ID"}, 1));
         query.addJoin(new Join("FwReportsViewsColumns", "FwReportsViewsColumnValues", new String[]{"COLUMN_ID"}, new String[]{"COLUMN_ID"}, 1));
         Criteria crit = new Criteria(Column.getColumn("FwReports", "REPORT_ID"), reportId, 0);
         if (!adminUserIDs.contains(userID)) {
            ReportsUtil.selectReportsVsUsersColumns(query);
            ReportsUtil.selectGroupsVsUsersColumns(query);
            crit = crit.and(new Criteria(Column.getColumn("FwReportsVsUsers", "USER_ID"), userID, 0));
            query.addJoin(new Join("FwReportsGroups", "FwReportsGroupsVsUsers", new String[]{"GROUP_ID"}, new String[]{"GROUP_ID"}, 2));
            query.addJoin(new Join("FwReports", "FwReportsVsUsers", new String[]{"REPORT_ID"}, new String[]{"REPORT_ID"}, 2));
         }

         query.addSortColumn(new SortColumn(Column.getColumn("FwReportsViewsRows", "PRIORITY"), true));
         query.addSortColumn(new SortColumn(Column.getColumn("FwReportsViewsColumnValues", "PRIORITY"), true));
         query.setCriteria(crit);
         ReportsQueryAdapter customReportsQueryAdapter = ReportsFactory.getInstance().customReportsQueryAdapter();
         if (customReportsQueryAdapter != null) {
            query = customReportsQueryAdapter.getModifiedQuery(query);
         }

         DataObject dObj = DBHandler.getPersistenceLiteObject().get(query);
         result.put("REPORTGROUP", dObj.getFirstValue("FwReportsGroups", "GROUP_NAME"));
         Row reportRow = dObj.getFirstRow("FwReports");
         String reportName = (String)reportRow.get("REPORT_NAME");
         if (isClone) {
            ADSResourceBundle i18n = I18N.getInstance().getBundle(UserHandler.getUserId());
            reportName = i18n.getString("ads.common.text.copy_of") + " " + reportName;
         }

         result.put("REPORTNAME", reportName);
         String repType = (String)dObj.getFirstValue("FwReportsTypes", "REPORT_TYPE");
         result.put("REPORTTYPE", repType);
         if (!repType.equals("multi") && !repType.equals("custom_widget")) {
            result.put("REPORTCRITERIA", new JSONObject((String)reportRow.get("CRITERIA")));
         }

         switch (repType) {
            case "matrix":
               JSONObject pivotFields = new JSONObject();
               if (dObj.containsTable("FwReportsViewsRows")) {
                  pivotFields.put("ROW_FIELD", dObj.getFirstValue("FwReportsViewsRows", "FIELD_ID"));
               }

               if (dObj.containsTable("FwReportsViewsColumns")) {
                  pivotFields.put("COLUMN_FIELD", dObj.getFirstValue("FwReportsViewsColumns", "FIELD_ID"));
                  JSONArray columnValues = new JSONArray();
                  Iterator<?> it = dObj.getRows("FwReportsViewsColumnValues");

                  while (it.hasNext()) {
                     Row row = (Row)it.next();
                     columnValues.put(row.get("COLUMN_VALUE_NAME"));
                  }

                  pivotFields.put("COLUMN_VALUES", columnValues);
               }

               result.put("PIVOT_FIELDS", pivotFields);
               break;
            case "summary":
               JSONArray summaryFields = new JSONArray();
               Iterator<?> it = dObj.getRows("FwReportsViewsRows");

               while (it.hasNext()) {
                  Row row = (Row)it.next();
                  summaryFields.put(row.get("FIELD_ID"));
               }

               result.put("SUMMARY_FIELDS", summaryFields);
               break;
            case "multi":
               JSONArray mulitReportIds = new JSONArray();
               Iterator<?> it = dObj.getRows("FwMultiReportMapping");

               while (it.hasNext()) {
                  Row row = (Row)it.next();
                  mulitReportIds.put(row.get("REFERENCE_REPORT_ID"));
               }

               result.put("REPORT_IDS", mulitReportIds);
               result.put("selectedReportDetails", getSelectedReportsDetails(mulitReportIds));
               break;
            case "custom_widget":
               CustomReportsAdapter customReportsAdapter = ReportsFactory.getInstance().getCustomReportsAdapter();
               if (customReportsAdapter != null) {
                  result = customReportsAdapter.modifyEditCustomWidgetReportResponse(reqJSONObject, dObj, result);
               }
         }

         ReportsResponseAdapter customReportsResponseAdapter = ReportsFactory.getInstance().customReportsResponseAdapter();
         if (customReportsResponseAdapter != null) {
            result = customReportsResponseAdapter.getModifiedResponse(reqJSONObject, dObj, result);
         }

         responseBuilder.setResponse(result);
         return 0;
      }
   }

   public static JSONObject getSelectedReportsDetails(JSONArray reportList) throws Exception {
      ADSResourceBundle i18n = I18N.getInstance().getBundle();
      String[] IDs = new String[reportList.length()];

      for (int i = 0; i < reportList.length(); i++) {
         IDs[i] = String.valueOf(reportList.get(i));
      }

      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsGroups"));
      query.addSelectColumn(Column.getColumn(null, "*"));
      query.addJoin(new Join("FwReportsGroups", "FwReports", new String[]{"GROUP_ID"}, new String[]{"GROUP_ID"}, 1));
      Criteria crit = new Criteria(Column.getColumn("FwReports", "REPORT_ID"), IDs, 8);
      query.setCriteria(crit);
      DataObject doo = CommonUtil.getPersistence().get(query);
      JSONArray groups = new JSONArray();
      Iterator<?> gIT = doo.getRows("FwReportsGroups");

      while (gIT.hasNext()) {
         Row gr = (Row)gIT.next();
         JSONObject eachGroup = new JSONObject();
         Long groupID = (Long)gr.get("GROUP_ID");
         eachGroup.put("groupName", gr.get("GROUP_NAME"));
         eachGroup.put("groupID", groupID);
         Iterator<?> it = doo.getRows("FwReports", new Criteria(Column.getColumn("FwReports", "GROUP_ID"), groupID, 0));
         JSONArray reports = new JSONArray();

         while (it.hasNext()) {
            Row r = (Row)it.next();
            JSONObject eachReport = new JSONObject();
            Long reportID = (Long)r.get("REPORT_ID");
            eachReport.put("value", reportID);
            eachReport.put("title", i18n.getString(ReportsUtil.getReportName(reportID)));
            reports.put(eachReport);
         }

         eachGroup.put("groupReports", reports);
         groups.put(eachGroup);
      }

      JSONObject selectedReportDetails = new JSONObject();
      selectedReportDetails.put("groups", groups);
      return selectedReportDetails;
   }

   public static int deleteCustomReport(JSONObject reqJSONObject) throws Exception {
      if (!UserHandler.isAdmin()) {
         throw BaseStatusCode.getBaseStatusCode(7426);
      } else {
         JSONArray reportIds = reqJSONObject.getJSONArray("REPORT_IDS");
         Long[] reportIdArr = JSONUtil.toLongArray(reportIds);
         ArrayList<String> deletedReportNames = new ArrayList<>();
         Criteria crit = new Criteria(Column.getColumn("FwReports", "REPORT_ID"), reportIdArr, 8);
         SelectQuery query = new SelectQueryImpl(Table.getTable("FwReports"));
         ReportsUtil.selectReportsColumns(query);
         query.setCriteria(crit);
         DataObject dObj = DBHandler.getPersistenceLiteObject().get(query);
         Iterator<?> it = dObj.getRows("FwReports");
         Set<Long> groupIds = new HashSet<>();

         while (it.hasNext()) {
            Row row = (Row)it.next();
            if ((Boolean)row.get("IS_PREDEFINED")) {
               return 11071;
            }

            deletedReportNames.add((String)row.get("REPORT_NAME"));
            groupIds.add((Long)row.get("GROUP_ID"));
         }

         CustomReportsAdapter customReportsAdapter = ReportsFactory.getInstance().getCustomReportsAdapter();
         if (customReportsAdapter != null) {
            customReportsAdapter.deleteCustomReportsPreProcess(reqJSONObject, dObj);
         }

         dObj.deleteRows("FwReports", new Criteria(Column.getColumn("FwReports", "REPORT_ID"), reportIdArr, 8));
         DBHandler.getPersistenceLiteObject().update(dObj);
         checkAndDeleteReportGroup(groupIds);
         if (customReportsAdapter != null) {
            customReportsAdapter.deleteCustomReportsPostProcess(reqJSONObject);
         }

         return 0;
      }
   }

   private static ArrayList<String> checkAndDeleteReportGroup(Set<Long> groupIds) throws DataAccessException {
      ArrayList<Long> deletingGroupId = new ArrayList<>();
      ArrayList<String> deletedGroupNames = new ArrayList<>();
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReportsGroups"));
      selectQuery.addJoin(new Join("FwReportsGroups", "FwReports", new String[]{"GROUP_ID"}, new String[]{"GROUP_ID"}, 1));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "REPORT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "GROUP_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsGroups", "GROUP_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsGroups", "GROUP_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsGroups", "SOURCE"));
      Criteria criteria = new Criteria(Column.getColumn("FwReportsGroups", "GROUP_ID"), groupIds.toArray(new Long[0]), 8);
      selectQuery.setCriteria(criteria);
      DataObject dObj = DBHandler.getPersistenceObject().get(selectQuery);

      for (Long groupId : ReportsUtil.filterDeletableReportGroupIds(groupIds, dObj)) {
         Criteria groupCriteria = new Criteria(Column.getColumn("FwReportsGroups", "GROUP_ID"), groupId, 0);
         Row reportRow = dObj.getRow("FwReports", groupCriteria);
         if (reportRow == null) {
            Row groupRow = dObj.getRow("FwReportsGroups", groupCriteria);
            deletingGroupId.add(groupId);
            String grpName = (String)groupRow.get("GROUP_NAME");
            deletedGroupNames.add(grpName);
            dObj.deleteRow(groupRow);
         }
      }

      if (deletedGroupNames.size() != 0) {
         DBHandler.getPersistence().update(dObj);
      }

      return deletedGroupNames;
   }

   public static int enableCustomReport(JSONObject reqJSONObject) throws Exception {
      enableDisableReport(reqJSONObject, UserHandler.getUserId(), true);
      return 0;
   }

   public static int disableCustomReport(JSONObject reqJSONObject) throws Exception {
      enableDisableReport(reqJSONObject, UserHandler.getUserId(), false);
      return 0;
   }

   public static void enableDisableReport(JSONObject requestJSON, Long userId, boolean isEnable) throws Exception {
      JSONArray reportIds = requestJSON.getJSONArray("REPORT_IDS");
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReportsVsUsers"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsVsUsers", "UNIQUE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsVsUsers", "USER_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsVsUsers", "REPORT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsVsUsers", "IS_ENABLED"));
      Criteria selectCriteria = new Criteria(Column.getColumn("FwReportsVsUsers", "USER_ID"), userId, 0);
      selectQuery.setCriteria(selectCriteria.and(new Criteria(Column.getColumn("FwReportsVsUsers", "REPORT_ID"), JSONUtil.toLongArray(reportIds), 8)));
      DataObject dObj = DBHandler.getPersistenceLiteObject().get(selectQuery);
      Set<Long> reportIdsSet = new HashSet<>();
      if (dObj != null) {
         for (Object reportId : reportIds) {
            selectCriteria = new Criteria(Column.getColumn("FwReportsVsUsers", "REPORT_ID"), reportId, 0);
            Row row = dObj.getRow("FwReportsVsUsers", selectCriteria);
            if (row != null) {
               row.set("IS_ENABLED", isEnable);
               dObj.updateRow(row);
               DBHandler.getPersistenceLiteObject().update(dObj);
            } else {
               reportIdsSet.add((Long)reportId);
            }
         }
      }

      HashSet<Long> userIds = new HashSet<>();
      userIds.add(userId);
      ReportsUtil.assignReportAccess(null, userIds, reportIdsSet.toArray(new Long[0]));
      UpdateQuery updateQuery = new UpdateQueryImpl("FwReportsVsUsers");
      Criteria updateCriteria = new Criteria(Column.getColumn("FwReportsVsUsers", "USER_ID"), userId, 0);
      updateQuery.setCriteria(updateCriteria.and(new Criteria(Column.getColumn("FwReportsVsUsers", "REPORT_ID"), JSONUtil.toLongArray(reportIds), 8)));
      updateQuery.setUpdateColumn("IS_ENABLED", isEnable);
      DBHandler.getPersistenceLiteObject().update(updateQuery);
   }
}
