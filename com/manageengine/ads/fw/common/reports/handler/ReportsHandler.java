package com.manageengine.ads.fw.common.reports.handler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.reports.ReportsFieldInfo;
import com.manageengine.ads.fw.common.reports.adapter.DataFetchAdapter;
import com.manageengine.ads.fw.common.reports.adapter.ReportsAdapter;
import com.manageengine.ads.fw.common.reports.adapter.ReportsHandlerInterface;
import com.manageengine.ads.fw.common.reports.adapter.ReportsQueryAdapter;
import com.manageengine.ads.fw.common.reports.adapter.ReportsResponseAdapter;
import com.manageengine.ads.fw.common.reports.util.DataFetchUtil;
import com.manageengine.ads.fw.common.reports.util.FieldsUtil;
import com.manageengine.ads.fw.common.reports.util.ReportsFactory;
import com.manageengine.ads.fw.common.reports.util.ReportsUtil;
import com.manageengine.ads.fw.common.reports.util.ViewsUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.SingleKeyMultiValHolder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

public class ReportsHandler implements ReportsHandlerInterface {
   private static boolean isUserFields;

   @Override
   public int getOuterFrameData(JSONObject reqJSONObject, ResponseBuilder responseBuilder, ClientRequestHandler requestHandler) throws Exception {
      JSONObject result = new JSONObject();
      long selectedModuleId = reqJSONObject.optLong("MODULE_ID");
      long selectedCategoryId = reqJSONObject.optLong("CATEGORY_ID");
      long selectedReportId = reqJSONObject.optLong("REPORT_ID");
      long userId = reqJSONObject.optLong("USER_ID");
      boolean refreshFullPage = reqJSONObject.optBoolean("REFRESH_FULL_PAGE", false);
      this.prepareOuterFrameData(reqJSONObject, selectedModuleId, selectedCategoryId, selectedReportId, userId, result, requestHandler, refreshFullPage);
      responseBuilder.setResponse(result);
      return 0;
   }

   private void prepareOuterFrameData(
      JSONObject reqJSONObject,
      long selectedModuleId,
      long selectedCategoryId,
      long selectedReportId,
      Long userId,
      JSONObject result,
      ClientRequestHandler requestHandler,
      boolean refreshFullPage
   ) throws Exception {
      String outerFrameVersion = reqJSONObject.optString("OUTER_FRAME_VERSION", "v1");
      int moduleIndex = reqJSONObject.optInt("MODULE_INDEX", -1);
      int categoryIndex = reqJSONObject.optInt("CATEGORY_INDEX", -1);
      ADSResourceBundle i18n = I18N.getInstance().getBundle(UserHandler.getUserId());
      if (selectedReportId == 0L && selectedCategoryId == 0L && selectedModuleId == 0L && moduleIndex == -1) {
         Criteria defCriteria = new Criteria(Column.getColumn("FwUserDefaultReports", "USER_ID"), userId, 0);
         DataObject dobj = DBHandler.getPersistenceObject().get("FwUserDefaultReports", defCriteria);
         if (!dobj.isEmpty()) {
            selectedReportId = (Long)dobj.getFirstValue("FwUserDefaultReports", "REPORT_ID");
         }
      }

      SelectQuery query = ReportsUtil.getReportsTableSelectQuery();
      ReportsQueryAdapter queryAdapter = ReportsFactory.getInstance().getOuterFrameQueryAdapter();
      if (queryAdapter != null) {
         query = queryAdapter.getModifiedQuery(reqJSONObject, query);
      }

      DataObject dobj = DBHandler.getPersistenceObject().get(query);
      queryAdapter = ReportsFactory.getInstance().getOuterFrameDataObjectAdapter();
      if (queryAdapter != null) {
         dobj = queryAdapter.getModifiedDataObject(dobj);
      }

      DataObject userDO = DBHandler.getPersistenceObject().get(ReportsUtil.getReportsUserTableSelectQuery(userId));
      if (selectedModuleId == 0L && selectedCategoryId == 0L || refreshFullPage) {
         JSONObject modules = new JSONObject();
         boolean includeCategories = outerFrameVersion.equals("v2");
         JSONArray modulesList = this.getModulesData(dobj, userDO, includeCategories);
         modules.put("DATA", modulesList);
         if (modulesList.length() == 0) {
            throw BaseStatusCode.getBaseStatusCode(11063);
         }

         selectedModuleId = ReportsUtil.getModuleId(selectedReportId);
         if (selectedModuleId == 0L) {
            if (moduleIndex != -1 && moduleIndex < modulesList.length()) {
               selectedModuleId = modulesList.getJSONObject(moduleIndex).getLong("ID");
            } else {
               selectedModuleId = modulesList.getJSONObject(0).getLong("ID");
            }
         }

         if (selectedCategoryId != 0L) {
            selectedModuleId = ReportsUtil.getModuleIDforCatgoryID(selectedCategoryId);
         }

         modules.put("SELECTED", selectedModuleId);
         result.put("REPORTS_MODULES", modules);
      }

      if (selectedCategoryId == 0L || refreshFullPage) {
         JSONObject categories = new JSONObject();
         JSONArray categoriesList = getCategoriesData(dobj, userDO, selectedModuleId);
         categories.put("DATA", categoriesList);
         boolean isCategoryAvailable = !categoriesList.isEmpty();
         if (selectedCategoryId != 0L) {
            isCategoryAvailable = false;

            for (Object category : categoriesList) {
               if (((JSONObject)category).get("ID").equals(selectedCategoryId)) {
                  isCategoryAvailable = true;
               }
            }
         }

         if (!isCategoryAvailable) {
            throw BaseStatusCode.getBaseStatusCode(11063);
         }

         if (selectedReportId == 0L) {
            if (categoryIndex != -1 && categoryIndex < categoriesList.length()) {
               selectedCategoryId = categoriesList.getJSONObject(categoryIndex).getLong("ID");
            } else if (selectedCategoryId == 0L) {
               selectedCategoryId = categoriesList.getJSONObject(0).getLong("ID");
               selectedReportId = 0L;
            }
         } else {
            selectedCategoryId = ReportsUtil.getCategoryId(selectedReportId);
            isCategoryAvailable = false;

            for (int i = 0; i < categoriesList.length(); i++) {
               if (categoriesList.getJSONObject(i).getLong("ID") == selectedCategoryId) {
                  isCategoryAvailable = true;
                  break;
               }
            }

            if (!isCategoryAvailable) {
               throw BaseStatusCode.getBaseStatusCode(11063);
            }
         }

         Row selctedCategoryRow = dobj.getRow(
            "FwReportsCategories", new Criteria(Column.getColumn("FwReportsCategories", "CATEGORY_ID"), selectedCategoryId, 0)
         );
         categories.put("SELECTED", selectedCategoryId);
         categories.put("SELECTED_TITLE", ReportsUtil.getDisplayName(selctedCategoryRow, "CATEGORY_NAME", i18n));
         result.put("REPORTS_CATEGORIES", categories);
      }

      JSONArray groupsList = ReportsUtil.getReportsGroups(dobj, selectedCategoryId);
      handleGroupAndReportData(groupsList, userDO, userId, selectedReportId);
      String selectedReportName = null;
      if (groupsList.length() > 0) {
         if (selectedReportId != 0L) {
            selectedReportName = ReportsUtil.getReportName(selectedReportId);
         } else {
            for (int ix = 0; ix < groupsList.length(); ix++) {
               JSONObject selectedReportJSONObj = groupsList.getJSONObject(ix).getJSONArray("LIST").optJSONObject(0);
               if (selectedReportJSONObj != null) {
                  selectedReportId = selectedReportJSONObj.getLong("ID");
                  selectedReportName = selectedReportJSONObj.getString("NAME");
                  break;
               }
            }
         }
      }

      if (selectedReportId != 0L && selectedReportName != null) {
         JSONObject groups = new JSONObject();
         groups.put("DATA", groupsList);
         groups.put("SELECTED", selectedReportId);
         groups.put("SELECTED_REPORT_TITLE", selectedReportName);
         result.put("REPORTS_GROUPS", groups);
      }

      ReportsResponseAdapter responseAdapter = ReportsFactory.getInstance().getOuterFrameDataAdapter();
      if (responseAdapter != null) {
         result = responseAdapter.getModifiedResponse(reqJSONObject, dobj, result);
      }
   }

   private static void handleGroupAndReportData(JSONArray groupsList, DataObject userDO, Long userId, long selectedReportId) throws Exception {
      boolean manualSortRequired = false;

      for (int i = 0; i < groupsList.length(); i++) {
         JSONObject group = groupsList.getJSONObject(i);
         Long groupId = group.getLong("ID");
         Criteria criteria = new Criteria(Column.getColumn("FwReportsGroupsVsUsers", "GROUP_ID"), groupId, 0);
         Row row = userDO.getRow("FwReportsGroupsVsUsers", criteria);
         if (row != null) {
            boolean isEnabled = (Boolean)row.get("IS_ENABLED");
            if (group.getBoolean("IS_ENABLED") && isEnabled) {
               group.put("PRIORITY", row.get("PRIORITY"));
               manualSortRequired = true;
               JSONArray reportList = group.optJSONArray("LIST");
               boolean manualReportSortRequired = false;

               for (int j = 0; j < reportList.length(); j++) {
                  JSONObject reports = reportList.getJSONObject(j);
                  long reportId = reports.getLong("ID");
                  Criteria reportCriteria = new Criteria(Column.getColumn("FwReportsVsUsers", "REPORT_ID"), reportId, 0);
                  Row reportRow = userDO.getRow("FwReportsVsUsers", reportCriteria);
                  if (reportRow != null) {
                     boolean isReportEnabled = (Boolean)reportRow.get("IS_ENABLED");
                     if (reports.getBoolean("IS_ENABLED") && isReportEnabled) {
                        reports.put("PRIORITY", reportRow.get("PRIORITY"));
                        manualReportSortRequired = true;
                     } else {
                        if (selectedReportId != 0L && selectedReportId == reportId) {
                           selectedReportId = 0L;
                        }

                        reportList.remove(j--);
                     }
                  } else if (Boolean.parseBoolean((String)ReportsUtil.getPropertyValue("ACCESS_CONTROL_WITH_USERS_TABLE", "false"))) {
                     reportList.remove(j--);
                  }
               }

               if (reportList.length() == 0) {
                  groupsList.remove(i--);
               } else {
                  if (manualReportSortRequired) {
                     JSONUtil.sortJSONArray(reportList, "PRIORITY", true);
                  }

                  group.put("LIST", reportList);
               }
            } else {
               if (selectedReportId != 0L) {
                  JSONArray reportList = group.getJSONArray("LIST");

                  for (int jx = 0; jx < reportList.length(); jx++) {
                     JSONObject reports = reportList.getJSONObject(jx);
                     Long reportId = reports.getLong("ID");
                     if (reportId == selectedReportId) {
                        selectedReportId = 0L;
                        break;
                     }
                  }
               }

               groupsList.remove(i--);
            }
         }
      }

      if (manualSortRequired) {
         JSONUtil.sortJSONArray(groupsList, "PRIORITY", true);
      }
   }

   private JSONArray getModulesData(DataObject reportsDO, DataObject userDO, boolean includeCategories) throws Exception {
      JSONArray modulesList = ReportsUtil.getReportsModules(reportsDO);
      int i = 0;

      for (int index = 0; i < modulesList.length(); i++) {
         long id = modulesList.getJSONObject(i).getLong("ID");
         JSONArray categoriesList = getCategoriesData(reportsDO, userDO, id);
         if (categoriesList.length() == 0) {
            if (modulesList.length() >= 1) {
               modulesList.remove(i--);
            }
         } else {
            if (includeCategories) {
               modulesList.getJSONObject(i).put("CATEGORIES", categoriesList);
            }

            modulesList.getJSONObject(i).put("INDEX", index++);
         }
      }

      return modulesList;
   }

   private static JSONArray getCategoriesData(DataObject dobj, DataObject userDO, Long selectedModuleId) throws Exception {
      JSONArray categoriesArray = ReportsUtil.getReportsCategories(dobj, selectedModuleId);
      boolean manualSortRequired = false;
      List<JSONObject> categoriesList = new ArrayList<>();

      for (int i = 0; i < categoriesArray.length(); i++) {
         JSONObject category = categoriesArray.getJSONObject(i);
         Long categoryId = category.getLong("ID");
         Criteria criteria = new Criteria(Column.getColumn("FwReportsCategoriesVsUsers", "CATEGORY_ID"), categoryId, 0);
         Row row = userDO.getRow("FwReportsCategoriesVsUsers", criteria);
         if (row != null) {
            boolean isEnabled = (Boolean)row.get("IS_ENABLED");
            if (!isEnabled) {
               categoriesArray.remove(i--);
               continue;
            }

            category.put("PRIORITY", row.get("PRIORITY"));
            manualSortRequired = true;
         }

         categoriesList.add(category);
      }

      if (manualSortRequired) {
         Collections.sort(categoriesList, new Comparator<JSONObject>() {
            public int compare(JSONObject obj1, JSONObject obj2) {
               Long moduleID1 = obj1.optLong("MODULE_ID");
               Long moduleID2 = obj2.optLong("MODULE_ID");
               Long priority1 = obj1.optLong("PRIORITY");
               Long priority2 = obj2.optLong("PRIORITY");
               return moduleID1.equals(moduleID2) ? priority1.compareTo(priority2) : 0;
            }

            // $VF: synthetic method
            // $VF: bridge method
            @Override
            public int compare(Object var1, Object var2) {
               return this.compare((JSONObject)var1, (JSONObject)var2);
            }
         });
         categoriesArray = new JSONArray(categoriesList);
      }

      int index = 0;

      for (Object category : categoriesArray) {
         ((JSONObject)category).put("INDEX", index++);
      }

      return categoriesArray;
   }

   @Override
   public int getInnerFrameData(JSONObject reqJSONObject, ResponseBuilder responseBuilder, ClientRequestHandler requestHandler) throws Exception {
      JSONObject result = new JSONObject();
      int statusCode = 0;
      long reportId = reqJSONObject.getLong("REPORT_ID");
      long viewId = reqJSONObject.optLong("VIEW_ID", 0L);
      JSONObject crit = reqJSONObject.optJSONObject("CRITERIA");
      ReportsAdapter reportsAdapter = ReportsFactory.getInstance().getReportsAdapter();
      if (reportsAdapter != null) {
         reportsAdapter.addMetrackerReportEntry(reportId);
      }

      Row row = (Row)ReportsUtil.getReportTypeDetails(reportId, null);
      String reportType = (String)row.get("REPORT_TYPE");
      result.put("REPORT_TITLE", ReportsUtil.getReportName(reportId));
      result.put("REPORT_TYPE", reportType);
      if (!reportType.equalsIgnoreCase("custom_widget")) {
         if (reportType.equalsIgnoreCase("adstable")) {
            result.put("TABLE_UNAME", ReportsUtil.getADSUITableName(reportId));
         }

         boolean hasViews = (Boolean)row.get("HAS_VIEWS");
         result.put("HAS_VIEWS", hasViews);
         JSONObject viewTabs = new JSONObject();

         try {
            if (!hasViews) {
               JSONObject reportData = DataFetchUtil.getReportData(reportId, requestHandler);
               result.put("REPORT_DATA", reportData);
            } else {
               JSONArray viewTabsList = ViewsUtil.getViewTabs(reportId);
               viewTabs.put("DATA", viewTabsList);
               if (viewTabsList.length() > 0) {
                  long selectedViewTabId = viewId != 0L
                     ? viewId
                     : (crit != null && crit.has("VIEW_ID") ? crit.getLong("VIEW_ID") : viewTabsList.getJSONObject(0).getLong("ID"));
                  viewTabs.put("SELECTED", selectedViewTabId);
                  JSONObject views = DataFetchUtil.getViewTabData(reportId, selectedViewTabId, requestHandler);
                  result.put("VIEWS", views);
               }

               result.put("VIEW_TABS", viewTabs);
            }
         } catch (BaseStatusCode var20) {
            if (var20.getOrgStatusCode() != 11065L) {
               throw var20;
            }

            result.put("REPORT_DATA", new JSONObject());
            result.put("VIEW_TABS", viewTabs);
            result.put("ERROR_LABEL", var20.getDisplayTextKey());
         }
      }

      ReportsResponseAdapter responseAdapter = ReportsFactory.getInstance().getInnerFrameDataAdapter();
      if (responseAdapter != null) {
         reqJSONObject.put("IS_ADMIN_REQUEST", requestHandler.getRequestParameter("isAdminReq"));
         result = responseAdapter.getModifiedResponse(reqJSONObject, result);
         statusCode = result.optInt("STATUS_CODE", statusCode);
      }

      responseBuilder.setResponse(result);
      return statusCode;
   }

   public static int getViewTabData(JSONObject reqJSONObject, ResponseBuilder responseBuilder, ClientRequestHandler requestHandler) throws Exception {
      JSONObject result = new JSONObject();
      long reportId = reqJSONObject.getLong("REPORT_ID");
      long viewTabId = reqJSONObject.getLong("VIEW_TAB_ID");

      try {
         JSONObject viewData = DataFetchUtil.getViewTabData(reportId, viewTabId, requestHandler);
         result.put("VIEWS", viewData);
      } catch (BaseStatusCode var9) {
         if (var9.getOrgStatusCode() == BaseStatusCode.getBaseStatusCode(11065).getOrgStatusCode()) {
            result.put("VIEWS", new JSONObject());
            result.put("ERROR_LABEL", var9.getDisplayTextKey());
         }
      }

      ReportsResponseAdapter responseAdapter = ReportsFactory.getInstance().getViewTabDataAdapter();
      if (responseAdapter != null) {
         result = responseAdapter.getModifiedResponse(reqJSONObject, result);
      }

      responseBuilder.setResponse(result);
      return 0;
   }

   public static int getTopLeastData(JSONObject reqJSONObject, ResponseBuilder responseBuilder, ClientRequestHandler requestHandler) throws Exception {
      long reportId = reqJSONObject.getLong("REPORT_ID");
      String fieldName = reqJSONObject.optString("VIEWFIELD", null);
      JSONObject result = DataFetchUtil.getTopLeastData(reportId, fieldName, requestHandler);
      ReportsResponseAdapter responseAdapter = ReportsFactory.getInstance().getTopLeastDataAdapter();
      if (responseAdapter != null) {
         result = responseAdapter.getModifiedResponse(reqJSONObject, result);
      }

      responseBuilder.setResponse(result);
      return 0;
   }

   public static int getTopData(JSONObject reqJSONObject, ResponseBuilder responseBuilder, ClientRequestHandler requestHandler) throws Exception {
      long reportId = reqJSONObject.getLong("REPORT_ID");
      String fieldName = reqJSONObject.getString("VIEWFIELD");
      DataFetchAdapter dataFetchAdapter = DataFetchUtil.getDataFetchAdapter(ViewsUtil.getViewTypeHandler("TOPLEAST"));
      JSONObject result = DataFetchUtil.getTopData(dataFetchAdapter, reportId, fieldName, requestHandler);
      responseBuilder.setResponse(result);
      return 0;
   }

   public static int getLeastData(JSONObject reqJSONObject, ResponseBuilder responseBuilder, ClientRequestHandler requestHandler) throws Exception {
      long reportId = reqJSONObject.getLong("REPORT_ID");
      String fieldName = reqJSONObject.getString("VIEWFIELD");
      DataFetchAdapter dataFetchAdapter = DataFetchUtil.getDataFetchAdapter(ViewsUtil.getViewTypeHandler("TOPLEAST"));
      JSONObject result = DataFetchUtil.getLeastData(dataFetchAdapter, reportId, fieldName, requestHandler);
      responseBuilder.setResponse(result);
      return 0;
   }

   public static int pinToDashboard(JSONObject reqJSONObject, ResponseBuilder responseBuilder, ClientRequestHandler requestHandler) throws Exception {
      JSONObject result = new JSONObject();
      ReportsResponseAdapter responseAdapter = ReportsFactory.getInstance().pinToDashboardAdapter();
      if (responseAdapter != null) {
         result = responseAdapter.getModifiedResponse(reqJSONObject, result);
      }

      responseBuilder.setResponse(result);
      return 0;
   }

   public static int getCriteriaFields(JSONObject reqJSONObject, ResponseBuilder responseBuilder, ClientRequestHandler requestHandler) throws Exception {
      JSONObject result = new JSONObject();
      ReportsResponseAdapter responseAdapter = ReportsFactory.getInstance().getCriteriaFieldsAdapter();
      if (responseAdapter != null) {
         result = responseAdapter.getModifiedResponse(reqJSONObject, result);
      }

      responseBuilder.setResponse(result);
      return 0;
   }

   public static int getFilterFields(JSONObject reqJSONObject, ResponseBuilder responseBuilder, ClientRequestHandler requestHandler) throws Exception {
      JSONObject result = new JSONObject();
      ADSResourceBundle instance = I18N.getInstance().getBundle(requestHandler.getUserID());
      JSONArray availableFields = new JSONArray();
      long reportId = reqJSONObject.getLong("REPORT_ID");

      for (SingleKeyMultiValHolder<? extends ReportsFieldInfo, ReportsFieldInfo> fieldsInfo : FieldsUtil.getTableFields(reportId)) {
         ReportsFieldInfo fieldInfo = fieldsInfo.getKey();
         if (fieldInfo.isEnabled() && fieldInfo.isClickable() && fieldInfo.isFilterable() && !fieldInfo.isHidden()) {
            JSONObject field = new JSONObject();
            field.put("id", fieldInfo.getFieldKey());
            field.put("fieldId", fieldInfo.getFieldId());
            field.put("value", fieldInfo.getFieldKey());
            field.put("title", instance.getString(fieldInfo.getDisplayName()));
            field.put("type", fieldInfo.getFieldTypeClientID());
            field.put("runTimeType", fieldInfo.getRunTimeTypeClientID());
            availableFields.put(field);
         }
      }

      result.put("AVAILABLE_FIELDS", availableFields);
      ReportsResponseAdapter responseAdapter = ReportsFactory.getInstance().getFilterFieldsAdapter();
      if (responseAdapter != null) {
         result = responseAdapter.getModifiedResponse(reqJSONObject, result);
      }

      responseBuilder.setResponse(result);
      return 0;
   }

   public static int addRemoveFields(JSONObject reqJSONObject, ResponseBuilder responseBuilder, ClientRequestHandler requestHandler) throws Exception {
      JSONObject result = new JSONObject();
      ReportsResponseAdapter responseAdapter = ReportsFactory.getInstance().addRemoveFieldsAdapter();
      if (responseAdapter != null) {
         result = responseAdapter.getModifiedResponse(reqJSONObject, result);
      }

      responseBuilder.setResponse(result);
      return 0;
   }

   public static int getFields(JSONObject reqJSONObject, ResponseBuilder responseBuilder) throws Exception {
      JSONObject result = new JSONObject();
      ADSResourceBundle instance = I18N.getInstance().getBundle(reqJSONObject.optLong("USER_ID"));
      JSONArray availableFields = new JSONArray();
      JSONArray selectedFields = new JSONArray();
      long reportId = reqJSONObject.getLong("REPORT_ID");

      for (SingleKeyMultiValHolder<? extends ReportsFieldInfo, ReportsFieldInfo> fieldsInfo : FieldsUtil.getTableFields(reportId)) {
         ReportsFieldInfo fieldInfo = fieldsInfo.getKey();
         if (!fieldInfo.isHidden()) {
            JSONObject field = new JSONObject();
            field.put("id", fieldInfo.getFieldId());
            field.put("field", fieldInfo.getFieldKey());
            field.put("title", instance.getString(fieldInfo.getDisplayName()));
            field.put("is_mandatory", fieldInfo.isMandatory());
            field.put("FIELD_ID", fieldInfo.getFieldId());
            field.put("DISPLAY_NAME", fieldInfo.getDisplayName());
            availableFields.put(field);
            if (fieldInfo.isEnabled()) {
               selectedFields.put(field);
            }
         }
      }

      result.put("AVAILABLE_FIELDS", availableFields);
      result.put("SELECTED_FIELDS", selectedFields);
      ReportsResponseAdapter responseAdapter = ReportsFactory.getInstance().getFieldsAdapter();
      if (responseAdapter != null) {
         result = responseAdapter.getModifiedResponse(reqJSONObject, result);
      }

      responseBuilder.setResponse(result);
      return 0;
   }

   public static int saveFields(JSONObject reqJSONObject, ResponseBuilder responseBuilder) throws Exception {
      JSONObject result = new JSONObject();
      long reportId = reqJSONObject.getLong("REPORT_ID");
      if (isUserFields) {
         return saveUserFields(reqJSONObject, responseBuilder);
      } else {
         UpdateQuery updateQuery = new UpdateQueryImpl("FwReportsVsADSFields");
         updateQuery.setCriteria(new Criteria(Column.getColumn("FwReportsVsADSFields", "REPORT_ID"), reportId, 0));
         updateQuery.setUpdateColumn("IS_ENABLED", Boolean.FALSE);
         DBHandler.getPersistenceObject().update(updateQuery);
         DataObject dobj = DBHandler.getPersistenceObject()
            .get("FwReportsVsADSFields", new Criteria(Column.getColumn("FwReportsVsADSFields", "REPORT_ID"), reportId, 0));
         JSONArray fields = new JSONArray(String.valueOf(reqJSONObject.get("FIELDS")));

         for (int i = 0; i < fields.length(); i++) {
            long fieldId = fields.getJSONObject(i).getLong("id");
            Criteria criteria = new Criteria(Column.getColumn("FwReportsVsADSFields", "FIELD_ID"), fieldId, 0);
            Row row = dobj.getRow("FwReportsVsADSFields", criteria);
            if (row == null) {
               row = new Row("FwReportsVsADSFields");
               row.set("REPORT_ID", reportId);
               row.set("FIELD_ID", fieldId);
               row.set("DISPLAY_NAME", fields.getJSONObject(i).getString("DISPLAY_NAME"));
               row.set("PRIORITY", i + 1);
               row.set("IS_ENABLED", Boolean.TRUE);
               dobj.addRow(row);
            } else if (!row.get("IS_HIDDEN").equals(true)) {
               row.set("PRIORITY", i + 1);
               row.set("IS_ENABLED", Boolean.TRUE);
               dobj.updateRow(row);
            }
         }

         DBHandler.getPersistenceObject().update(dobj);
         ReportsResponseAdapter responseAdapter = ReportsFactory.getInstance().getSaveFieldsAdapter();
         if (responseAdapter != null) {
            result = responseAdapter.getModifiedResponse(reqJSONObject, result);
         }

         responseBuilder.setResponse(result);
         return 0;
      }
   }

   public static int saveUserFields(JSONObject reqJSONObject, ResponseBuilder responseBuilder) throws Exception {
      JSONObject result = new JSONObject();
      long userID = UserHandler.getUserId();
      long reportId = reqJSONObject.getLong("REPORT_ID");
      DataObject fwReportsVsFieldsDObj = DBHandler.getPersistenceObject()
         .get("FwReportsVsADSFields", new Criteria(Column.getColumn("FwReportsVsADSFields", "REPORT_ID"), reportId, 0));
      Criteria userIdcrit = new Criteria(Column.getColumn("FwReportsUserFields", "USER_ID"), userID, 0);
      DataObject dataObj = DBHandler.getPersistenceObject().get("FwReportsUserFields", userIdcrit);
      JSONArray fields = new JSONArray(String.valueOf(reqJSONObject.get("FIELDS")));

      for (int i = 0; i < fields.length(); i++) {
         JSONObject fieldObject = fields.getJSONObject(i);
         long fieldId = fieldObject.getLong("id");
         Row fwReportsVsFieldsRow = fwReportsVsFieldsDObj.getRow(
            "FwReportsVsADSFields", new Criteria(Column.getColumn("FwReportsVsADSFields", "FIELD_ID"), fieldId, 0)
         );
         Long uniqueID = (Long)fwReportsVsFieldsRow.get("UNIQUE_ID");
         Row fieldRow = dataObj.getRow("FwReportsUserFields", new Criteria(Column.getColumn("FwReportsUserFields", "MAPPING_ID"), uniqueID, 0));
         boolean isAdd = fieldRow == null;
         fieldRow = isAdd ? new Row("FwReportsUserFields") : fieldRow;
         fieldRow.set("MAPPING_ID", fwReportsVsFieldsRow.get("UNIQUE_ID"));
         fieldRow.set("PRIORITY", i + 1);
         fieldRow.set("IS_ENABLED", fieldObject.optBoolean("is_visible", true));
         fieldRow.set("USER_ID", userID);
         if (isAdd) {
            dataObj.addRow(fieldRow);
         } else {
            dataObj.updateRow(fieldRow);
         }
      }

      DBHandler.getPersistenceObject().update(dataObj);
      ReportsResponseAdapter saveUserFieldsResponseAdapter = ReportsFactory.getInstance().saveUserFieldsResponseAdapter();
      if (saveUserFieldsResponseAdapter != null) {
         result = saveUserFieldsResponseAdapter.getModifiedResponse(reqJSONObject, result);
      }

      responseBuilder.setResponse(result);
      return 0;
   }

   public static int getAllCategories(JSONObject reqJSONObject, ResponseBuilder responseBuilder, Long userId) throws Exception {
      SelectQuery query = ReportsUtil.getReportsTableSelectQuery(false);
      ReportsUtil.selectReportsCategoriesColumns(query);
      ReportsQueryAdapter queryAdapter = ReportsFactory.getInstance().getOuterFrameQueryAdapter();
      if (queryAdapter != null) {
         query = queryAdapter.getModifiedQuery(reqJSONObject, query);
      }

      DataObject dobj = DBHandler.getPersistenceObject().get(query);
      queryAdapter = ReportsFactory.getInstance().getOuterFrameDataObjectAdapter();
      if (queryAdapter != null) {
         dobj = queryAdapter.getModifiedDataObject(dobj);
      }

      SelectQuery selectQuery = ReportsUtil.getReportsUserTableSelectQuery(userId, false);
      ReportsUtil.selectCategoriesVsUsersColumns(selectQuery);
      ReportsUtil.selectReportsCategoriesColumns(selectQuery);
      DataObject userDO = DBHandler.getPersistenceObject().get(selectQuery);
      JSONArray categoriesList = getCategoriesData(dobj, userDO, 0L);
      JSONArray resultArray = new JSONArray();

      for (int i = 0; i < categoriesList.length(); i++) {
         JSONObject categoryData = categoriesList.getJSONObject(i);
         JSONObject resultJSON = new JSONObject();
         resultJSON.put("id", categoryData.get("ID"));
         resultJSON.put("title", categoryData.get("TITLE"));
         resultArray.put(resultJSON);
      }

      responseBuilder.setResponse(new JSONObject().put("REPORTFORMATS", resultArray));
      return 0;
   }

   public static int getReportListforCategory(JSONObject reqJSONObject, ResponseBuilder responseBuilder) throws Exception {
      JSONObject result = new JSONObject();
      JSONObject groups = new JSONObject();
      long categoryId = reqJSONObject.getLong("REPORTGROUP");
      SelectQuery selectQuery = ReportsUtil.getReportsTableSelectQuery();
      selectQuery.setCriteria(new Criteria(Column.getColumn("FwReportsCategories", "CATEGORY_ID"), categoryId, 0));
      ReportsQueryAdapter predefinedReportsFilterQueryAdapter = ReportsFactory.getInstance().predefinedReportsFilterQueryAdapter();
      if (predefinedReportsFilterQueryAdapter != null) {
         selectQuery = predefinedReportsFilterQueryAdapter.getModifiedQuery(reqJSONObject, selectQuery);
      }

      DataObject dataObject = DBHandler.getPersistenceLiteObject().get(selectQuery);
      JSONArray groupsList = ReportsUtil.getReportsGroups(dataObject, categoryId);
      Long userID = UserHandler.getUserId();
      handleGroupAndReportData(groupsList, DBHandler.getPersistenceObject().get(ReportsUtil.getReportsUserTableSelectQuery(userID)), userID, 0L);
      groups.put("DATA", groupsList);
      result.put("REPORTS_GROUPS", groups);
      responseBuilder.setResponse(result);
      return 0;
   }

   public static int getReportDetailsForUITable(JSONObject reqJSONObject, ClientRequestHandler requestHandler, ResponseBuilder responseBuilder) throws Exception {
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      String tableName = reqJSONObject.optString("TABLE_NAME");
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSUITableDetails"));
      selectQuery.addJoin(new Join("ADSUITableDetails", "FwReportsVsUITable", new String[]{"TABLEID"}, new String[]{"TABLEID"}, 2));
      selectQuery.addJoin(new Join("FwReportsVsUITable", "FwReports", new String[]{"REPORT_ID"}, new String[]{"REPORT_ID"}, 2));
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSUITableDetails", "NAME"), tableName, 0));
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      DataObject doo = DBHandler.getPersistenceObject().get(selectQuery);
      Iterator iterator = doo.getRows("FwReports");
      JSONObject reportDetails = new JSONObject();

      while (iterator.hasNext()) {
         Row row = (Row)iterator.next();
         reportDetails.put((String)row.get("REPORT_NAME"), row.get("REPORT_ID"));
      }

      responseBuilder.addKeyPair("reportDetails", reportDetails);
      return 0;
   }

   public static int getSelectedReportDetails(JSONObject reqJSONObject, ResponseBuilder responseBuilder, Locale locale) throws Exception {
      JSONObject result = new JSONObject();
      ADSResourceBundle resourceBundle = I18N.getInstance().getBundle(locale);
      JSONArray reportList = reqJSONObject.getJSONArray("selectedReportIDs");
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReportsGroups"));
      selectQuery.addJoin(new Join("FwReportsGroups", "FwReports", new String[]{"GROUP_ID"}, new String[]{"GROUP_ID"}, 1));
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      selectQuery.setCriteria(new Criteria(Column.getColumn("FwReports", "REPORT_ID"), JSONUtil.toLongArray(reportList), 8));
      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      JSONArray groups = new JSONArray();
      if (!dataObject.isEmpty()) {
         Iterator<?> reportGroupIt = dataObject.getRows("FwReportsGroups");

         while (reportGroupIt.hasNext()) {
            Row reportGroupRow = (Row)reportGroupIt.next();
            JSONObject eachGroup = new JSONObject();
            Object groupID = reportGroupRow.get("GROUP_ID");
            eachGroup.put("groupName", ReportsUtil.getDisplayName(reportGroupRow, "GROUP_NAME", resourceBundle));
            eachGroup.put("groupID", groupID);
            Iterator<?> reportsIt = dataObject.getRows("FwReports", new Criteria(Column.getColumn("FwReports", "GROUP_ID"), groupID, 0));
            JSONArray reports = new JSONArray();

            while (reportsIt.hasNext()) {
               Row reportsRow = (Row)reportsIt.next();
               JSONObject eachReport = new JSONObject();
               eachReport.put("value", reportsRow.get("REPORT_ID"));
               eachReport.put("title", resourceBundle.getString((String)reportsRow.get("REPORT_NAME")));
               reports.put(eachReport);
            }

            eachGroup.put("groupReports", reports);
            groups.put(eachGroup);
         }
      }

      JSONObject selectedReportDetails = new JSONObject();
      selectedReportDetails.put("groups", groups);
      result.put("selectedReportDetails", selectedReportDetails);
      responseBuilder.setResponse(result);
      return 0;
   }

   static {
      try {
         isUserFields = Boolean.valueOf(ObjectFactory.getServiceProperty("ads.report.fields.is_user_based", "false"));
      } catch (Exception var1) {
      }
   }
}
