package com.manageengine.ads.fw.common.reports.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.customcomponent.ComponentAdapter;
import com.manageengine.ads.fw.common.customcomponent.CustomComponentsHandler;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.feature.FeatureAdapter;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.logtypefields.LogtypeFieldUtil;
import com.manageengine.ads.fw.common.reports.ReportSourceTypes;
import com.manageengine.ads.fw.common.reports.adapter.ReportsAdapter;
import com.manageengine.ads.fw.common.reports.adapter.ReportsQueryAdapter;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ReportsUtil {
   private static final Logger LOGGER = Logger.getLogger(ReportsUtil.class.getName());

   public static SelectQuery getReportsTableSelectQuery() {
      return getReportsTableSelectQuery(true);
   }

   public static void selectReportsModulesColumns(SelectQuery query) {
      query.addSelectColumn(Column.getColumn("FwReportsModules", "MODULE_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsModules", "MODULE_NAME"));
      query.addSelectColumn(Column.getColumn("FwReportsModules", "DISPLAY_NAME"));
      query.addSelectColumn(Column.getColumn("FwReportsModules", "DESCRIPTION"));
      query.addSelectColumn(Column.getColumn("FwReportsModules", "IS_VISIBLE"));
      query.addSelectColumn(Column.getColumn("FwReportsModules", "IS_ENABLED"));
      query.addSelectColumn(Column.getColumn("FwReportsModules", "IS_PREDEFINED"));
      query.addSelectColumn(Column.getColumn("FwReportsModules", "PRIORITY"));
   }

   public static void selectReportsCategoriesColumns(SelectQuery query) {
      query.addSelectColumn(Column.getColumn("FwReportsCategories", "CATEGORY_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsCategories", "MODULE_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsCategories", "CATEGORY_NAME"));
      query.addSelectColumn(Column.getColumn("FwReportsCategories", "DISPLAY_NAME"));
      query.addSelectColumn(Column.getColumn("FwReportsCategories", "DESCRIPTION"));
      query.addSelectColumn(Column.getColumn("FwReportsCategories", "IS_VISIBLE"));
      query.addSelectColumn(Column.getColumn("FwReportsCategories", "ICON"));
      query.addSelectColumn(Column.getColumn("FwReportsCategories", "PRIORITY"));
      query.addSelectColumn(Column.getColumn("FwReportsCategories", "IS_PREDEFINED"));
      query.addSelectColumn(Column.getColumn("FwReportsCategories", "IS_ENABLED"));
      query.addSelectColumn(Column.getColumn("FwReportsCategories", "SOURCE"));
   }

   public static void selectReportsGroupsColumns(SelectQuery query) {
      query.addSelectColumn(Column.getColumn("FwReportsGroups", "GROUP_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsGroups", "CATEGORY_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsGroups", "GROUP_NAME"));
      query.addSelectColumn(Column.getColumn("FwReportsGroups", "DISPLAY_NAME"));
      query.addSelectColumn(Column.getColumn("FwReportsGroups", "DESCRIPTION"));
      query.addSelectColumn(Column.getColumn("FwReportsGroups", "IS_VISIBLE"));
      query.addSelectColumn(Column.getColumn("FwReportsGroups", "PRIORITY"));
      query.addSelectColumn(Column.getColumn("FwReportsGroups", "IS_PREDEFINED"));
      query.addSelectColumn(Column.getColumn("FwReportsGroups", "IS_ENABLED"));
      query.addSelectColumn(Column.getColumn("FwReportsGroups", "SOURCE"));
   }

   public static void selectReportsSubGroupsColumns(SelectQuery query) {
      query.addSelectColumn(Column.getColumn("FwReportsGroupReportMapping", "UNIQUE_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsGroupReportMapping", "REPORT_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsGroupReportMapping", "REFERENCE_REPORT_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsGroupReportMapping", "PRIORITY"));
   }

   public static void selectReportsColumns(SelectQuery query) {
      query.addSelectColumn(Column.getColumn("FwReports", "REPORT_ID"));
      query.addSelectColumn(Column.getColumn("FwReports", "GROUP_ID"));
      query.addSelectColumn(Column.getColumn("FwReports", "REPORT_NAME"));
      query.addSelectColumn(Column.getColumn("FwReports", "UNIQUE_KEY"));
      query.addSelectColumn(Column.getColumn("FwReports", "DISPLAY_NAME"));
      query.addSelectColumn(Column.getColumn("FwReports", "REPORT_TYPE_ID"));
      query.addSelectColumn(Column.getColumn("FwReports", "DESCRIPTION"));
      query.addSelectColumn(Column.getColumn("FwReports", "CRITERIA"));
      query.addSelectColumn(Column.getColumn("FwReports", "IS_VISIBLE"));
      query.addSelectColumn(Column.getColumn("FwReports", "CRITERIA_LEVEL"));
      query.addSelectColumn(Column.getColumn("FwReports", "PRIORITY"));
      query.addSelectColumn(Column.getColumn("FwReports", "IS_PREDEFINED"));
      query.addSelectColumn(Column.getColumn("FwReports", "SHARED_TO_ALL"));
      query.addSelectColumn(Column.getColumn("FwReports", "IS_REDIRECTION_ALLOWED"));
      query.addSelectColumn(Column.getColumn("FwReports", "QL_REFERENCE_REPORT_ID"));
      query.addSelectColumn(Column.getColumn("FwReports", "IS_COMPARISON_ENABLED"));
      query.addSelectColumn(Column.getColumn("FwReports", "COMPARISON_RANGE"));
      query.addSelectColumn(Column.getColumn("FwReports", "IS_ENABLED"));
      query.addSelectColumn(Column.getColumn("FwReports", "INDEX_TYPE"));
      query.addSelectColumn(Column.getColumn("FwReports", "SOURCE"));
   }

   public static void selectCategoriesVsUsersColumns(SelectQuery query) {
      query.addSelectColumn(Column.getColumn("FwReportsCategoriesVsUsers", "UNIQUE_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsCategoriesVsUsers", "USER_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsCategoriesVsUsers", "CATEGORY_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsCategoriesVsUsers", "IS_ENABLED"));
      query.addSelectColumn(Column.getColumn("FwReportsCategoriesVsUsers", "PRIORITY"));
   }

   public static void selectGroupsVsUsersColumns(SelectQuery query) {
      query.addSelectColumn(Column.getColumn("FwReportsGroupsVsUsers", "UNIQUE_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsGroupsVsUsers", "REFERENCE_UNIQUE_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsGroupsVsUsers", "USER_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsGroupsVsUsers", "GROUP_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsGroupsVsUsers", "IS_ENABLED"));
      query.addSelectColumn(Column.getColumn("FwReportsGroupsVsUsers", "PRIORITY"));
   }

   public static void selectReportsVsUsersColumns(SelectQuery query) {
      query.addSelectColumn(Column.getColumn("FwReportsVsUsers", "UNIQUE_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsVsUsers", "REFERENCE_UNIQUE_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsVsUsers", "USER_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsVsUsers", "REPORT_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsVsUsers", "IS_ENABLED"));
      query.addSelectColumn(Column.getColumn("FwReportsVsUsers", "PRIORITY"));
      query.addSelectColumn(Column.getColumn("FwReportsVsUsers", "IS_OWNER"));
   }

   public static void selectReportsTypesColumns(SelectQuery query) {
      query.addSelectColumn(Column.getColumn("FwReportsTypes", "REPORT_TYPE_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsTypes", "REPORT_TYPE"));
      query.addSelectColumn(Column.getColumn("FwReportsTypes", "HAS_VIEWS"));
      query.addSelectColumn(Column.getColumn("FwReportsTypes", "HANDLER_CLASS"));
   }

   public static void selectMultiReportsColumns(SelectQuery query) {
      query.addSelectColumn(Column.getColumn("FwMultiReportMapping", "UNIQUE_ID"));
      query.addSelectColumn(Column.getColumn("FwMultiReportMapping", "REPORT_ID"));
      query.addSelectColumn(Column.getColumn("FwMultiReportMapping", "REFERENCE_REPORT_ID"));
      query.addSelectColumn(Column.getColumn("FwMultiReportMapping", "DISPLAY_NAME"));
      query.addSelectColumn(Column.getColumn("FwMultiReportMapping", "PRIORITY"));
   }

   public static void selectReportsVsFieldsColumns(SelectQuery query) {
      query.addSelectColumn(Column.getColumn("FwReportsVsADSFields", "UNIQUE_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsVsADSFields", "REPORT_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsVsADSFields", "FIELD_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsVsADSFields", "DISPLAY_NAME"));
      query.addSelectColumn(Column.getColumn("FwReportsVsADSFields", "IS_ENABLED"));
      query.addSelectColumn(Column.getColumn("FwReportsVsADSFields", "PRIORITY"));
      query.addSelectColumn(Column.getColumn("FwReportsVsADSFields", "IS_EXCLUDED_IN_EXPORT"));
      query.addSelectColumn(Column.getColumn("FwReportsVsADSFields", "CUSTOMEXPRESSION"));
      query.addSelectColumn(Column.getColumn("FwReportsVsADSFields", "IS_MANDATORY"));
      query.addSelectColumn(Column.getColumn("FwReportsVsADSFields", "IS_SEARCHABLE"));
      query.addSelectColumn(Column.getColumn("FwReportsVsADSFields", "IS_FILTERABLE"));
   }

   public static void selectReportsViewsColumns(SelectQuery query) {
      query.addSelectColumn(Column.getColumn("FwReportsViews", "VIEW_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsViews", "REPORT_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsViews", "VIEW_NAME"));
      query.addSelectColumn(Column.getColumn("FwReportsViews", "DISPLAY_NAME"));
      query.addSelectColumn(Column.getColumn("FwReportsViews", "VIEW_TYPE_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsViews", "DESCRIPTION"));
      query.addSelectColumn(Column.getColumn("FwReportsViews", "IS_ENABLED"));
      query.addSelectColumn(Column.getColumn("FwReportsViews", "PRIORITY"));
      query.addSelectColumn(Column.getColumn("FwReportsViews", "IS_PREDEFINED"));
      query.addSelectColumn(Column.getColumn("FwReportsViews", "SHOW_PERCENTAGE"));
      query.addSelectColumn(Column.getColumn("FwReportsViews", "LIMIT"));
   }

   public static void selectReportsViewsTypesColumns(SelectQuery query) {
      query.addSelectColumn(Column.getColumn("FwReportsViewsTypes", "VIEW_TYPE_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsViewsTypes", "VIEW_TYPE"));
      query.addSelectColumn(Column.getColumn("FwReportsViewsTypes", "HANDLER_CLASS"));
   }

   public static void selectReportsViewsRowsColumns(SelectQuery query) {
      query.addSelectColumn(Column.getColumn("FwReportsViewsRows", "ROW_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsViewsRows", "VIEW_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsViewsRows", "FIELD_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsViewsRows", "PRIORITY"));
      query.addSelectColumn(Column.getColumn("FwReportsViewsRows", "SORT_BY"));
      query.addSelectColumn(Column.getColumn("FwReportsViewsRows", "SIZE"));
   }

   public static void selectReportsViewsColColumns(SelectQuery query) {
      query.addSelectColumn(Column.getColumn("FwReportsViewsColumns", "COLUMN_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsViewsColumns", "VIEW_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsViewsColumns", "FIELD_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsViewsColumns", "PRIORITY"));
      query.addSelectColumn(Column.getColumn("FwReportsViewsColumns", "SORT_BY"));
      query.addSelectColumn(Column.getColumn("FwReportsViewsColumns", "SIZE"));
   }

   public static void selectReportsViewsColValuesColumns(SelectQuery query) {
      query.addSelectColumn(Column.getColumn("FwReportsViewsColumnValues", "COLUMN_VALUE_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsViewsColumnValues", "COLUMN_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsViewsColumnValues", "COLUMN_VALUE_NAME"));
      query.addSelectColumn(Column.getColumn("FwReportsViewsColumnValues", "PRIORITY"));
   }

   public static void selectReportsViewsDataColumns(SelectQuery query) {
      query.addSelectColumn(Column.getColumn("FwReportsViewsData", "DATA_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsViewsData", "FIELD_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsViewsData", "VIEW_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsViewsData", "DISPLAY_NAME"));
      query.addSelectColumn(Column.getColumn("FwReportsViewsData", "TYPE"));
      query.addSelectColumn(Column.getColumn("FwReportsViewsData", "PRIORITY"));
   }

   public static SelectQuery getReportsTableSelectQuery(boolean addSelectColumn) {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsModules"));
      if (addSelectColumn) {
         selectReportsModulesColumns(query);
         selectReportsCategoriesColumns(query);
         selectReportsGroupsColumns(query);
         selectReportsSubGroupsColumns(query);
         selectReportsColumns(query);
         selectReportsTypesColumns(query);
      }

      String[] moduleIdKey = new String[]{"MODULE_ID"};
      String[] categoryIdKey = new String[]{"CATEGORY_ID"};
      String[] groupIdKey = new String[]{"GROUP_ID"};
      String[] repTypeIdKey = new String[]{"REPORT_TYPE_ID"};
      String[] reportIdKey = new String[]{"REPORT_ID"};
      String[] reportReferenceId = new String[]{"REFERENCE_REPORT_ID"};
      query.addJoin(new Join("FwReportsModules", "FwReportsCategories", moduleIdKey, moduleIdKey, 1));
      query.addJoin(new Join("FwReportsCategories", "FwReportsGroups", categoryIdKey, categoryIdKey, 1));
      query.addJoin(new Join("FwReportsGroups", "FwReports", groupIdKey, groupIdKey, 1));
      query.addJoin(new Join("FwReports", "FwReportsTypes", repTypeIdKey, repTypeIdKey, 1));
      query.addJoin(new Join("FwReports", "FwReportsGroupReportMapping", reportIdKey, reportReferenceId, 1));
      query.addSortColumn(new SortColumn(Column.getColumn("FwReportsModules", "PRIORITY"), true));
      query.addSortColumn(new SortColumn(Column.getColumn("FwReportsCategories", "PRIORITY"), true));
      query.addSortColumn(new SortColumn(Column.getColumn("FwReportsGroups", "PRIORITY"), true));
      query.addSortColumn(new SortColumn(Column.getColumn("FwReports", "PRIORITY"), true));
      query.addSortColumn(new SortColumn(Column.getColumn("FwReportsGroupReportMapping", "PRIORITY"), true));
      return query;
   }

   public static SelectQuery getReportsUserTableSelectQuery(long userID) {
      return getReportsUserTableSelectQuery(userID, true);
   }

   public static SelectQuery getReportsUserTableSelectQuery(long userID, boolean addSelectColumn) {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsCategories"));
      if (addSelectColumn) {
         selectReportsCategoriesColumns(query);
         selectCategoriesVsUsersColumns(query);
         selectGroupsVsUsersColumns(query);
         selectReportsVsUsersColumns(query);
      }

      query.addJoin(new Join("FwReportsCategories", "FwReportsCategoriesVsUsers", new String[]{"CATEGORY_ID"}, new String[]{"CATEGORY_ID"}, 1));
      query.addJoin(new Join("FwReportsCategoriesVsUsers", "FwReportsGroupsVsUsers", new String[]{"UNIQUE_ID"}, new String[]{"REFERENCE_UNIQUE_ID"}, 1));
      query.addJoin(new Join("FwReportsGroupsVsUsers", "FwReportsVsUsers", new String[]{"UNIQUE_ID"}, new String[]{"REFERENCE_UNIQUE_ID"}, 1));
      Criteria criteria = new Criteria(Column.getColumn("FwReportsCategoriesVsUsers", "USER_ID"), userID, 0);
      query.setCriteria(criteria);
      return query;
   }

   public static JSONArray getReportsModules(DataObject dobj) throws Exception {
      JSONArray modules = new JSONArray();
      ADSResourceBundle instance = I18N.getInstance().getBundle(UserHandler.getUserId());
      Iterator<?> it = dobj.getRows("FwReportsModules", new Criteria(Column.getColumn("FwReportsModules", "IS_VISIBLE"), Boolean.TRUE, 0));

      while (it.hasNext()) {
         Row row = (Row)it.next();
         String moduleName = (String)row.get("MODULE_NAME");
         String title = (String)row.get("DISPLAY_NAME");
         if (title == null) {
            title = moduleName;
         }

         JSONObject module = new JSONObject();
         module.put("ID", row.get("MODULE_ID"));
         module.put("NAME", moduleName);
         module.put("TITLE", instance.getString(title));
         modules.put(module);
      }

      return modules;
   }

   public static JSONArray getReportsCategories(DataObject dobj, long moduleId) throws Exception {
      JSONArray categories = new JSONArray();
      ADSResourceBundle instance = I18N.getInstance().getBundle(UserHandler.getUserId());
      Criteria c0 = new Criteria(Column.getColumn("FwReportsCategories", "IS_VISIBLE"), Boolean.TRUE, 0);
      if (moduleId != 0L) {
         c0 = c0.and(new Criteria(Column.getColumn("FwReportsCategories", "MODULE_ID"), moduleId, 0));
      }

      Iterator<?> it = dobj.getRows("FwReportsCategories", c0);

      while (it.hasNext()) {
         Row row = (Row)it.next();
         String categoryName = (String)row.get("CATEGORY_NAME");
         String title = (String)row.get("DISPLAY_NAME");
         if (title == null) {
            title = categoryName;
         }

         JSONObject category = new JSONObject();
         category.put("ID", row.get("CATEGORY_ID"));
         category.put("NAME", categoryName);
         category.put("TITLE", instance.getString(title));
         category.put("IS_PREDEFINED", row.get("IS_PREDEFINED"));
         category.put("ICON", row.get("ICON"));
         category.put("PRIORITY", row.get("PRIORITY"));
         category.put("MODULE_ID", row.get("MODULE_ID"));
         categories.put(category);
      }

      return categories;
   }

   public static JSONArray getReportsGroups(DataObject dobj, long categoryId) throws Exception {
      JSONArray groups = new JSONArray();
      ADSResourceBundle instance = I18N.getInstance().getBundle(UserHandler.getUserId());
      Criteria c0 = new Criteria(Column.getColumn("FwReportsGroups", "CATEGORY_ID"), categoryId, 0);
      Iterator<?> it = dobj.getRows("FwReportsGroups", c0.and(new Criteria(Column.getColumn("FwReportsGroups", "IS_VISIBLE"), Boolean.TRUE, 0)));

      while (it.hasNext()) {
         Row row = (Row)it.next();
         JSONObject group = new JSONObject();
         long groupId = (Long)row.get("GROUP_ID");
         JSONArray reportList = getReports(dobj, groupId);
         if (reportList.length() != 0) {
            group.put("LIST", reportList);
            String title = (String)row.get("DISPLAY_NAME");
            if (title == null) {
               title = (String)row.get("GROUP_NAME");
            }

            group.put("ID", groupId);
            group.put("NAME", instance.getString(title));
            group.put("PRIORITY", row.get("PRIORITY"));
            group.put("IS_ENABLED", row.get("IS_ENABLED"));
            groups.put(group);
         }
      }

      return groups;
   }

   public static JSONArray getReports(DataObject dobj, Long groupId) throws Exception {
      JSONArray reports = new JSONArray();
      Set<Long> loadedReports = new HashSet<>();
      ADSResourceBundle instance = I18N.getInstance().getBundle(UserHandler.getUserId());
      Row reportTypeRow = dobj.getRow("FwReportsTypes", new Criteria(Column.getColumn("FwReportsTypes", "REPORT_TYPE"), "group", 0));
      Criteria c0 = new Criteria(Column.getColumn("FwReports", "GROUP_ID"), groupId, 0);
      Criteria criteriaToGetRows = null;
      if (reportTypeRow != null) {
         reports = getReportswithSubgroups(dobj, reportTypeRow, loadedReports, c0, instance);
         Criteria excludeReports = new Criteria(Column.getColumn("FwReports", "REPORT_ID"), loadedReports.toArray(), 9);
         criteriaToGetRows = c0.and(new Criteria(Column.getColumn("FwReports", "IS_VISIBLE"), Boolean.TRUE, 0).and(excludeReports));
      } else {
         criteriaToGetRows = c0.and(new Criteria(Column.getColumn("FwReports", "IS_VISIBLE"), Boolean.TRUE, 0));
      }

      Iterator<?> it = dobj.getRows("FwReports", criteriaToGetRows);

      while (it.hasNext()) {
         Row row = (Row)it.next();
         Object reportId = row.get("REPORT_ID");
         String title = (String)row.get("DISPLAY_NAME");
         if (title == null) {
            title = (String)row.get("REPORT_NAME");
         }

         String reportType = (String)dobj.getValue(
            "FwReportsTypes", "REPORT_TYPE", new Criteria(Column.getColumn("FwReportsTypes", "REPORT_TYPE_ID"), row.get("REPORT_TYPE_ID"), 0)
         );
         int priority = (Integer)row.get("PRIORITY");
         JSONObject report = new JSONObject();
         if (reportType.equalsIgnoreCase("quicklink")) {
            report.put("REDIRECT_ID", row.get("QL_REFERENCE_REPORT_ID"));
         }

         report.put("ID", reportId);
         report.put("NAME", instance.getString(title));
         report.put("REPORT_TYPE", reportType);
         report.put("PRIORITY", priority);
         report.put("IS_ENABLED", row.get("IS_ENABLED"));
         reports.put(report);
      }

      JSONUtil.sortJSONArray(reports, "PRIORITY", true);
      return reports;
   }

   public static JSONArray getReportswithSubgroups(DataObject dobj, Row reportTypeRow, Set<Long> loadedReports, Criteria c0, ADSResourceBundle instance) throws Exception {
      JSONArray reports = new JSONArray();
      long reportTypeId = (Long)reportTypeRow.get("REPORT_TYPE_ID");
      Criteria groupCriteria = new Criteria(Column.getColumn("FwReports", "REPORT_TYPE_ID"), reportTypeId, 0);
      Iterator<?> reportWithSubGroups = dobj.getRows(
         "FwReports", c0.and(new Criteria(Column.getColumn("FwReports", "IS_VISIBLE"), Boolean.TRUE, 0)).and(groupCriteria)
      );

      while (reportWithSubGroups.hasNext()) {
         JSONArray subgroup = new JSONArray();
         Row row = (Row)reportWithSubGroups.next();
         Object reportId = row.get("REPORT_ID");
         String title = (String)row.get("DISPLAY_NAME");
         if (title == null) {
            title = (String)row.get("REPORT_NAME");
         }

         String reportType = (String)dobj.getValue(
            "FwReportsTypes", "REPORT_TYPE", new Criteria(Column.getColumn("FwReportsTypes", "REPORT_TYPE_ID"), row.get("REPORT_TYPE_ID"), 0)
         );
         int priority = (Integer)row.get("PRIORITY");
         JSONObject report = new JSONObject();
         report.put("ID", reportId);
         report.put("NAME", instance.getString(title));
         report.put("REPORT_TYPE", reportType);
         report.put("PRIORITY", priority);
         loadedReports.add((Long)reportId);
         Criteria criteria = new Criteria(Column.getColumn("FwReportsGroupReportMapping", "REPORT_ID"), reportId, 0);
         Iterator<Row> subGroupMapping = dobj.getRows("FwReportsGroupReportMapping", criteria);

         while (subGroupMapping.hasNext()) {
            Row mappingRow = subGroupMapping.next();
            Row reportRow = dobj.getRow("FwReports", new Criteria(Column.getColumn("FwReports", "REPORT_ID"), mappingRow.get("REFERENCE_REPORT_ID"), 0));
            loadedReports.add((Long)reportRow.get("REPORT_ID"));
            Object subGroupReportId = reportRow.get("REPORT_ID");
            String subGroupTitle = (String)reportRow.get("DISPLAY_NAME");
            if (subGroupTitle == null) {
               subGroupTitle = (String)reportRow.get("REPORT_NAME");
            }

            String subGroupReportType = (String)dobj.getValue(
               "FwReportsTypes", "REPORT_TYPE", new Criteria(Column.getColumn("FwReportsTypes", "REPORT_TYPE_ID"), reportRow.get("REPORT_TYPE_ID"), 0)
            );
            int subGroupReportPriority = (Integer)reportRow.get("PRIORITY");
            JSONObject subGroupReport = new JSONObject();
            subGroupReport.put("ID", subGroupReportId);
            subGroupReport.put("NAME", instance.getString(subGroupTitle));
            subGroupReport.put("REPORT_TYPE", subGroupReportType);
            subGroupReport.put("PRIORITY", subGroupReportPriority);
            subgroup.put(subGroupReport);
         }

         report.put("SUB_GROUP", subgroup);
         report.put("PRIORITY", row.get("PRIORITY"));
         report.put("IS_ENABLED", row.get("IS_ENABLED"));
         reports.put(report);
      }

      return reports;
   }

   public static long getModuleId(Long reportId) throws DataAccessException {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReports"));
      query.addSelectColumn(Column.getColumn(null, "*"));
      String[] moduleIdKey = new String[]{"MODULE_ID"};
      String[] categoryIdKey = new String[]{"CATEGORY_ID"};
      String[] groupIdKey = new String[]{"GROUP_ID"};
      Join join1 = new Join("FwReports", "FwReportsGroups", groupIdKey, groupIdKey, 2);
      Join join2 = new Join("FwReportsGroups", "FwReportsCategories", categoryIdKey, categoryIdKey, 2);
      Join join3 = new Join("FwReportsCategories", "FwReportsModules", moduleIdKey, moduleIdKey, 2);
      query.addJoin(join1);
      query.addJoin(join2);
      query.addJoin(join3);
      Criteria cri = new Criteria(Column.getColumn("FwReports", "REPORT_ID"), reportId, 0);
      query.setCriteria(cri);
      DataObject dobj = DBHandler.getPersistenceObject().get(query);
      return dobj.size("FwReportsModules") > 0 ? (Long)dobj.getFirstValue("FwReportsModules", "MODULE_ID") : 0L;
   }

   public static long getCategoryId(Long reportId) throws DataAccessException {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReports"));
      query.addSelectColumn(Column.getColumn("FwReports", "REPORT_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsCategories", "CATEGORY_ID"));
      String[] categoryIdKey = new String[]{"CATEGORY_ID"};
      String[] groupIdKey = new String[]{"GROUP_ID"};
      Join join1 = new Join("FwReports", "FwReportsGroups", groupIdKey, groupIdKey, 2);
      Join join2 = new Join("FwReportsGroups", "FwReportsCategories", categoryIdKey, categoryIdKey, 2);
      query.addJoin(join1);
      query.addJoin(join2);
      Criteria cri = new Criteria(Column.getColumn("FwReports", "REPORT_ID"), reportId, 0);
      query.setCriteria(cri);
      DataObject dobj = DBHandler.getPersistenceObject().get(query);
      return dobj.size("FwReportsCategories") > 0 ? (Long)dobj.getFirstValue("FwReportsCategories", "CATEGORY_ID") : getDefaultCustomReportCategoryId();
   }

   public static Long getCategoryIdFromGroupId(Long groupId) throws DataAccessException {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsGroups"));
      query.addSelectColumn(Column.getColumn("FwReportsGroups", "GROUP_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsGroups", "CATEGORY_ID"));
      query.setCriteria(new Criteria(Column.getColumn("FwReportsGroups", "GROUP_ID"), groupId, 0));
      DataObject dobj = DBHandler.getPersistenceObject().get(query);
      return dobj != null && !dobj.isEmpty() ? (Long)dobj.getFirstValue("FwReportsGroups", "CATEGORY_ID") : null;
   }

   public static Long getGroupId(Long reportId) throws DataAccessException {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReports"));
      query.addSelectColumn(Column.getColumn(null, "*"));
      query.setCriteria(new Criteria(Column.getColumn("FwReports", "REPORT_ID"), reportId, 0));
      DataObject dobj = DBHandler.getPersistenceObject().get(query);
      return dobj != null && !dobj.isEmpty() ? (Long)dobj.getFirstValue("FwReports", "GROUP_ID") : null;
   }

   public static long getFieldId(String fieldName) throws DataAccessException {
      SelectQuery query = new SelectQueryImpl(Table.getTable("ADSFields"));
      query.addSelectColumn(Column.getColumn("ADSFields", "FIELD_ID"));
      query.addSelectColumn(Column.getColumn("ADSFields", "NAME"));
      query.setCriteria(new Criteria(Column.getColumn("ADSFields", "NAME"), fieldName, 0));
      DataObject dObj = DBHandler.getPersistenceObject().get(query);
      return (Long)dObj.getFirstValue("ADSFields", "FIELD_ID");
   }

   public static HashMap<String, Long> getFieldIds(String[] fieldNames) throws DataAccessException {
      HashMap<String, Long> fieldNameVsIdMap = new HashMap<>();
      SelectQuery query = new SelectQueryImpl(Table.getTable("ADSFields"));
      query.addSelectColumn(Column.getColumn("ADSFields", "FIELD_ID"));
      query.addSelectColumn(Column.getColumn("ADSFields", "NAME"));
      query.setCriteria(new Criteria(Column.getColumn("ADSFields", "NAME"), fieldNames, 8));
      DataObject dObj = DBHandler.getPersistenceObject().get(query);
      Iterator<?> it = dObj.getRows("ADSFields");

      while (it.hasNext()) {
         Row row = (Row)it.next();
         fieldNameVsIdMap.put((String)row.get("NAME"), (Long)row.get("FIELD_ID"));
      }

      return fieldNameVsIdMap;
   }

   public static String getReportName(Long reportId) throws Exception {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReports"));
      query.addSelectColumn(Column.getColumn("FwReports", "REPORT_ID"));
      query.addSelectColumn(Column.getColumn("FwReports", "REPORT_NAME"));
      query.addSelectColumn(Column.getColumn("FwReports", "DISPLAY_NAME"));
      query.setCriteria(new Criteria(Column.getColumn("FwReports", "REPORT_ID"), reportId, 0));
      DataObject dobj = DBHandler.getPersistenceObject().get(query);
      if (!dobj.isEmpty()) {
         Row row = dobj.getFirstRow("FwReports");
         String displayName = (String)row.get("DISPLAY_NAME");
         if (displayName == null) {
            displayName = (String)row.get("REPORT_NAME");
         }

         ADSResourceBundle instance = I18N.getInstance().getBundle(UserHandler.getUserId());
         return instance.getString(displayName);
      } else {
         return null;
      }
   }

   public static Long getReportID(String reportUniqueKey) throws Exception {
      Row row = (Row)DBUtil.getRowFromTable("FwReports", "UNIQUE_KEY", reportUniqueKey);
      return row != null ? (Long)row.get("REPORT_ID") : null;
   }

   public static Long[] getReportIds(Object[] reportUniqueKeys) throws DataAccessException {
      Long[] reportIDs = null;
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReports"));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "REPORT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "UNIQUE_KEY"));
      selectQuery.setCriteria(new Criteria(Column.getColumn("FwReports", "UNIQUE_KEY"), reportUniqueKeys, 8));
      DataObject dobj = DBHandler.getPersistenceObject().get(selectQuery);
      if (!dobj.isEmpty()) {
         reportIDs = new Long[dobj.size("FwReports")];

         for (int i = 0; i < reportUniqueKeys.length; i++) {
            Row row = dobj.getRow("FwReports", new Criteria(Column.getColumn("FwReports", "UNIQUE_KEY"), reportUniqueKeys[i], 0));
            reportIDs[i] = (Long)row.get("REPORT_ID");
         }
      }

      return reportIDs;
   }

   public static Object getReportTypeDetails(long reportId, String columnName) throws DataAccessException {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReports"));
      if (columnName == null) {
         query.addSelectColumn(Column.getColumn(null, "*"));
      } else {
         query.addSelectColumn(Column.getColumn("FwReportsTypes", "REPORT_TYPE_ID"));
         query.addSelectColumn(Column.getColumn("FwReportsTypes", columnName));
      }

      query.setCriteria(new Criteria(Column.getColumn("FwReports", "REPORT_ID"), reportId, 0));
      String[] repTypeIdKey = new String[]{"REPORT_TYPE_ID"};
      query.addJoin(new Join("FwReports", "FwReportsTypes", repTypeIdKey, repTypeIdKey, 2));
      DataObject doo = DBHandler.getPersistenceObject().get(query);
      return columnName == null ? doo.getFirstRow("FwReportsTypes") : doo.getFirstValue("FwReportsTypes", columnName);
   }

   public static Long getDefaultCustomReportModuleId() throws DataAccessException {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsModules"));
      query.addSelectColumn(Column.getColumn(null, "*"));
      query.setCriteria(new Criteria(Column.getColumn("FwReportsModules", "MODULE_NAME"), "Custom Reports", 0));
      DataObject dobj = DBHandler.getPersistenceObject().get(query);
      return (Long)dobj.getFirstValue("FwReportsModules", "MODULE_ID");
   }

   public static Long getDefaultCustomReportCategoryId() throws DataAccessException {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsCategories"));
      query.addSelectColumn(Column.getColumn(null, "*"));
      query.setCriteria(new Criteria(Column.getColumn("FwReportsCategories", "CATEGORY_NAME"), "Custom Reports", 0));
      DataObject dobj = DBHandler.getPersistenceObject().get(query);
      return (Long)dobj.getFirstValue("FwReportsCategories", "CATEGORY_ID");
   }

   public static String getADSUITableName(Long reportID) throws DataAccessException, JSONException {
      return getADSUITableDetails(reportID).getString("NAME");
   }

   public static JSONObject getADSUITableDetails(Long reportID) throws DataAccessException, JSONException {
      Long tableID = getADSUITableID(reportID);
      Row r = (Row)DBUtil.getRowFromTable("ADSUITableDetails", "TABLEID", tableID);
      return JSONUtil.rowToJSON(r);
   }

   public static Long getADSUITableID(Long reportID) throws DataAccessException, JSONException {
      Row r = (Row)DBUtil.getRowFromTable("FwReportsVsUITable", "REPORT_ID", reportID);
      return (Long)r.get("TABLEID");
   }

   public static long getReportTypeId(String reportType) throws DataAccessException {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsTypes"));
      query.addSelectColumn(Column.getColumn(null, "*"));
      query.setCriteria(new Criteria(Column.getColumn("FwReportsTypes", "REPORT_TYPE"), reportType, 0));
      DataObject dobj = DBHandler.getPersistenceObject().get(query);
      return dobj.size("FwReportsTypes") > 0 ? (Long)dobj.getFirstValue("FwReportsTypes", "REPORT_TYPE_ID") : -1L;
   }

   public static String getCategoryNameFromReportId(Long reportId) throws Exception {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReports"));
      query.addSelectColumn(Column.getColumn("FwReportsCategories", "CATEGORY_NAME"));
      query.addSelectColumn(Column.getColumn("FwReportsCategories", "DISPLAY_NAME"));
      query.addSelectColumn(Column.getColumn("FwReportsCategories", "CATEGORY_ID"));
      String[] categoryIdKey = new String[]{"CATEGORY_ID"};
      String[] groupIdKey = new String[]{"GROUP_ID"};
      Join join1 = new Join("FwReports", "FwReportsGroups", groupIdKey, groupIdKey, 2);
      Join join2 = new Join("FwReportsGroups", "FwReportsCategories", categoryIdKey, categoryIdKey, 2);
      query.addJoin(join1);
      query.addJoin(join2);
      Criteria cri = new Criteria(Column.getColumn("FwReports", "REPORT_ID"), reportId, 0);
      query.setCriteria(cri);
      DataObject dobj = DBHandler.getPersistenceObject().get(query);
      String categoryName = null;
      if (!dobj.isEmpty()) {
         Row row = dobj.getFirstRow("FwReportsCategories");
         ADSResourceBundle instance = I18N.getInstance().getBundle(UserHandler.getUserId());
         categoryName = (String)getDisplayName(row, "CATEGORY_NAME", instance);
      }

      return categoryName;
   }

   public static String getReportTypeHandler(String reportType) throws DataAccessException {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsTypes"));
      query.addSelectColumn(Column.getColumn(null, "*"));
      query.setCriteria(new Criteria(Column.getColumn("FwReportsTypes", "REPORT_TYPE"), reportType, 0));
      DataObject dobj = DBHandler.getPersistenceObject().get(query);
      return dobj.size("FwReportsTypes") > 0 ? (String)dobj.getFirstValue("FwReportsTypes", "HANDLER_CLASS") : null;
   }

   public static ReportsUtil.ReportDetails getReportDetails(Long reportId) throws Exception {
      ADSResourceBundle instance = I18N.getInstance().getBundle();
      SelectQuery query = getReportsTableSelectQuery(false);
      query.addSelectColumn(Column.getColumn("FwReports", "REPORT_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsGroups", "GROUP_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsCategories", "CATEGORY_ID"));
      query.addSelectColumn(Column.getColumn("FwReports", "REPORT_NAME"));
      query.addSelectColumn(Column.getColumn("FwReportsGroups", "GROUP_NAME"));
      query.addSelectColumn(Column.getColumn("FwReportsCategories", "CATEGORY_NAME"));
      query.addSelectColumn(Column.getColumn("FwReports", "DISPLAY_NAME"));
      query.addSelectColumn(Column.getColumn("FwReportsGroups", "DISPLAY_NAME"));
      query.addSelectColumn(Column.getColumn("FwReportsCategories", "DISPLAY_NAME"));
      query.setCriteria(new Criteria(Column.getColumn("FwReports", "REPORT_ID"), reportId, 0));
      DataObject dObj = DBHandler.getPersistenceObject().get(query);
      Row reportRow = dObj.getRow("FwReports");
      Row groupRow = dObj.getRow("FwReportsGroups");
      Row categoryRow = dObj.getRow("FwReportsCategories");
      return new ReportsUtil.ReportDetails(
         (String)getDisplayName(reportRow, "REPORT_NAME", instance),
         (String)getDisplayName(groupRow, "GROUP_NAME", instance),
         (String)getDisplayName(categoryRow, "CATEGORY_NAME", instance)
      );
   }

   public static String getCategoryNameForReportId(Long reportID) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReportsCategories"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsCategories", "CATEGORY_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsCategories", "CATEGORY_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "GROUP_ID"));
      selectQuery.addJoin(
         new Join(
            "FwReportsCategories",
            "FwReportsGroups",
            new Criteria(Column.getColumn("FwReportsCategories", "CATEGORY_ID"), Column.getColumn("FwReportsGroups", "CATEGORY_ID"), 0),
            2
         )
      );
      selectQuery.addJoin(
         new Join(
            "FwReportsGroups", "FwReports", new Criteria(Column.getColumn("FwReportsGroups", "GROUP_ID"), Column.getColumn("FwReports", "GROUP_ID"), 0), 2
         )
      );
      selectQuery.setCriteria(new Criteria(Column.getColumn("FwReports", "REPORT_ID"), reportID, 0));
      DataObject dobj = DBHandler.getPersistenceObject().get(selectQuery);
      Row r1 = dobj.getRow("FwReportsCategories");
      return (String)r1.get("CATEGORY_NAME");
   }

   public static String getGroupNameForReportId(Long reportID) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReportsGroups"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsGroups", "GROUP_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsGroups", "GROUP_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "GROUP_ID"));
      selectQuery.addJoin(
         new Join(
            "FwReportsGroups", "FwReports", new Criteria(Column.getColumn("FwReportsGroups", "GROUP_ID"), Column.getColumn("FwReports", "GROUP_ID"), 0), 2
         )
      );
      selectQuery.setCriteria(new Criteria(Column.getColumn("FwReports", "REPORT_ID"), reportID, 0));
      DataObject dobj = DBHandler.getPersistenceObject().get(selectQuery);
      Row r1 = dobj.getRow("FwReportsGroups");
      return (String)r1.get("GROUP_NAME");
   }

   public static DataObject getReportCategoryDO() throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReportsCategories"));
      selectReportsCategoriesColumns(selectQuery);
      selectQuery.setCriteria(new Criteria(Column.getColumn("FwReportsCategories", "IS_VISIBLE"), true, 0));
      return DBHandler.getPersistenceLiteObject().get(selectQuery);
   }

   public static Object getDisplayName(Row row, String columnName, ADSResourceBundle resourceBundle) {
      String displayName = (String)row.get("DISPLAY_NAME");
      if (displayName == null) {
         displayName = (String)row.get(columnName);
      }

      return resourceBundle.handleGetObject(displayName);
   }

   public static Long getModuleIDforCatgoryID(Long catogoryID) throws DataAccessException {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsCategories"));
      query.addSelectColumn(Column.getColumn("FwReportsCategories", "CATEGORY_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsCategories", "MODULE_ID"));
      query.setCriteria(new Criteria(Column.getColumn("FwReportsCategories", "CATEGORY_ID"), catogoryID, 0));
      DataObject doo = DBHandler.getPersistenceObject().get(query);
      return (Long)doo.getFirstValue("FwReportsCategories", "MODULE_ID");
   }

   public static DataObject getPredefinedReportModules() throws DataAccessException {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsModules"));
      selectReportsModulesColumns(query);
      query.addSortColumn(new SortColumn(Column.getColumn("FwReportsModules", "PRIORITY"), true));
      Criteria cri = new Criteria(Column.getColumn("FwReportsModules", "IS_PREDEFINED"), Boolean.TRUE, 0);
      cri = cri.and(new Criteria(Column.getColumn("FwReportsModules", "IS_VISIBLE"), Boolean.TRUE, 0));
      query.setCriteria(cri);
      return DBHandler.getPersistenceObject().get(query);
   }

   public static JSONObject getReportModules(Long userID) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(userID);
      JSONArray modulesList = new JSONArray();
      JSONObject modules = new JSONObject();
      DataObject doo = getPredefinedReportModules();
      Iterator<?> it = doo.getRows("FwReportsModules");
      List<Long> visibleModuleList = getVisibleModules(userID);

      while (it.hasNext()) {
         Row row = (Row)it.next();
         String moduleName = (String)row.get("MODULE_NAME");
         String title = (String)row.get("DISPLAY_NAME");
         if (title == null) {
            title = moduleName;
         }

         JSONObject module = new JSONObject();
         Long moduleId = (Long)row.get("MODULE_ID");
         if (visibleModuleList == null || visibleModuleList.contains(moduleId)) {
            module.put("id", moduleId);
            module.put("title", rb.getString(title));
            modulesList.put(module);
         }
      }

      modules.put("DATA", modulesList);
      if (modulesList.length() > 0) {
         modules.put("SELECTED", modulesList.getJSONObject(0).get("id"));
      }

      JSONObject result = new JSONObject();
      result.put("REPORT_MODULES", modules);
      return result;
   }

   public static boolean hasCategories(Long moduleId, Long userId) throws Exception {
      ReportsAdapter reportsAdapter = ReportsFactory.getInstance().getReportsAdapter();
      boolean hasCategories = true;
      if (reportsAdapter != null) {
         hasCategories = reportsAdapter.hasCategories(moduleId, userId);
      }

      return hasCategories;
   }

   public static JSONObject getReportCategories(Long userID, Long moduleid) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(userID);
      JSONArray categoryList = new JSONArray();
      DataObject doo = getReportCategoryDOForModule(moduleid);
      Iterator<?> it = doo.getRows("FwReportsCategories");

      while (it.hasNext()) {
         Row row = (Row)it.next();
         JSONObject category = new JSONObject();
         category.put("id", row.get("CATEGORY_ID"));
         category.put("title", rb.getString((String)row.get("DISPLAY_NAME")));
         categoryList.put(category);
      }

      JSONObject result = new JSONObject();
      result.put("REPORTCATEGORIES", categoryList);
      return result;
   }

   public static JSONObject getReports(Long userID, Long groupID) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(userID);
      JSONArray reportsList = new JSONArray();
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReports"));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "REPORT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "REPORT_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "GROUP_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "IS_ENABLED"));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "IS_VISIBLE"));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "IS_PREDEFINED"));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "DISPLAY_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "PRIORITY"));
      Criteria crit = new Criteria(Column.getColumn("FwReports", "IS_VISIBLE"), Boolean.TRUE, 0);
      crit = crit.and(new Criteria(Column.getColumn("FwReports", "GROUP_ID"), groupID, 0));
      selectQuery.setCriteria(crit);
      ReportsQueryAdapter predefinedReportsFilterQueryAdapter = ReportsFactory.getInstance().predefinedReportsFilterQueryAdapter();
      if (predefinedReportsFilterQueryAdapter != null) {
         selectQuery = predefinedReportsFilterQueryAdapter.getModifiedQuery(selectQuery);
      }

      DataObject reportsDO = DBHandler.getPersistenceObject().get(selectQuery);
      selectQuery = new SelectQueryImpl(Table.getTable("FwReportsVsUsers"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsVsUsers", "UNIQUE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsVsUsers", "REPORT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsVsUsers", "USER_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsVsUsers", "IS_ENABLED"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsVsUsers", "PRIORITY"));
      selectQuery.setCriteria(new Criteria(Column.getColumn("FwReportsVsUsers", "USER_ID"), userID, 0));
      DataObject reportsVsUsrDO = DBHandler.getPersistenceObject().get(selectQuery);
      Iterator<?> it = reportsDO.getRows("FwReports");

      while (it.hasNext()) {
         Row r = (Row)it.next();
         JSONObject report = new JSONObject();
         Boolean isPredefined = (Boolean)r.get("IS_PREDEFINED");
         String reportName;
         if (isPredefined && r.get("DISPLAY_NAME") != null) {
            reportName = (String)r.get("DISPLAY_NAME");
         } else {
            reportName = (String)r.get("REPORT_NAME");
         }

         reportName = rb.getString(reportName);
         report.put("name", reportName);
         Long reportID = (Long)r.get("REPORT_ID");
         report.put("id", reportID);
         Criteria reportCrit = new Criteria(Column.getColumn("FwReportsVsUsers", "REPORT_ID"), reportID, 0);
         Iterator<?> userit = reportsVsUsrDO.getRows("FwReportsVsUsers", reportCrit);
         if (userit.hasNext()) {
            Row reportsVsUsrRow = (Row)userit.next();
            report.put("is_enabled", reportsVsUsrRow.get("IS_ENABLED"));
            report.put("priority", reportsVsUsrRow.get("PRIORITY"));
         } else {
            report.put("is_enabled", r.get("IS_ENABLED"));
            report.put("priority", r.get("PRIORITY"));
         }

         reportsList.put(report);
      }

      JSONUtil.sortJSONArray(reportsList, "priority", true);
      JSONObject result = new JSONObject();
      result.put("REPORTGROUPS_REPORTS", reportsList);
      return result;
   }

   public static JSONObject getReportGroups(Long userID, Long groupID) throws Exception {
      JSONObject result = new JSONObject();
      JSONArray reportsList = new JSONArray();
      new JSONObject();
      DataObject doo = getReportsDOForReportGroup(groupID, userID);
      Row reportTypeRow = doo.getRow("FwReportsTypes", new Criteria(Column.getColumn("FwReportsTypes", "REPORT_TYPE"), "group", 0));
      ADSResourceBundle rb = I18N.getInstance().getBundle(userID);
      Set<Long> loadedreports = new HashSet<>();
      Criteria excludeRepo = null;
      if (reportTypeRow != null) {
         reportsList = getReportGroupsAndSubGroups(doo, reportTypeRow, rb, loadedreports);
         excludeRepo = new Criteria(Column.getColumn("FwReports", "REPORT_ID"), loadedreports.toArray(), 9);
      }

      Iterator<?> it = doo.getRows("FwReports", excludeRepo);

      while (it.hasNext()) {
         Row r = (Row)it.next();
         JSONObject report = new JSONObject();
         Boolean isPredefined = (Boolean)r.get("IS_PREDEFINED");
         String reportName;
         if (isPredefined && r.get("DISPLAY_NAME") != null) {
            reportName = (String)r.get("DISPLAY_NAME");
         } else {
            reportName = (String)r.get("REPORT_NAME");
         }

         reportName = rb.getString(reportName);
         report.put("name", reportName);
         Long reportID = (Long)r.get("REPORT_ID");
         report.put("id", reportID);
         int priority = (Integer)r.get("PRIORITY");
         report.put("PRIORITY", priority);
         Criteria usercrit = new Criteria(Column.getColumn("FwReportsVsUsers", "REPORT_ID"), reportID, 0);
         usercrit = usercrit.and(new Criteria(Column.getColumn("FwReportsVsUsers", "IS_ENABLED"), Boolean.FALSE, 0));
         Iterator<?> userit = doo.getRows("FwReportsVsUsers", usercrit);
         report.put("is_enabled", !userit.hasNext());
         reportsList.put(report);
      }

      if (reportTypeRow != null) {
         JSONUtil.sortJSONArray(reportsList, "PRIORITY", true);
      }

      result.put("REPORTGROUPS_REPORTS", reportsList);
      return result;
   }

   public static JSONArray getReportGroupsAndSubGroups(DataObject doo, Row reportTypeRow, ADSResourceBundle rb, Set<Long> loadedreports) throws Exception {
      JSONArray reportsList = new JSONArray();
      JSONObject report = new JSONObject();
      JSONArray subgroup = new JSONArray();
      long reportTypeId = (Long)reportTypeRow.get("REPORT_TYPE_ID");
      Criteria groupCriteria = new Criteria(Column.getColumn("FwReports", "REPORT_TYPE_ID"), reportTypeId, 0);
      Iterator<?> subGroupReport = doo.getRows("FwReports", groupCriteria);

      while (subGroupReport.hasNext()) {
         Row subGroupReportRow = (Row)subGroupReport.next();
         Boolean isPredefined = (Boolean)subGroupReportRow.get("IS_PREDEFINED");
         String reportName;
         if (isPredefined && subGroupReportRow.get("DISPLAY_NAME") != null) {
            reportName = (String)subGroupReportRow.get("DISPLAY_NAME");
         } else {
            reportName = (String)subGroupReportRow.get("REPORT_NAME");
         }

         reportName = rb.getString(reportName);
         report.put("name", reportName);
         Long reportID = (Long)subGroupReportRow.get("REPORT_ID");
         report.put("id", reportID);
         int priority = (Integer)subGroupReportRow.get("PRIORITY");
         report.put("PRIORITY", priority);
         Criteria usercrit = new Criteria(Column.getColumn("FwReportsVsUsers", "REPORT_ID"), reportID, 0);
         usercrit = usercrit.and(new Criteria(Column.getColumn("FwReportsVsUsers", "IS_ENABLED"), Boolean.FALSE, 0));
         Iterator<?> userit = doo.getRows("FwReportsVsUsers", usercrit);
         report.put("is_enabled", !userit.hasNext());
         loadedreports.add(reportID);
         Criteria criteria = new Criteria(Column.getColumn("FwReportsGroupReportMapping", "REPORT_ID"), reportID, 0);
         Iterator<Row> groupmapping = doo.getRows("FwReportsGroupReportMapping", criteria);

         while (groupmapping.hasNext()) {
            Row mappingRow = groupmapping.next();
            Row reportRow = doo.getRow("FwReports", new Criteria(Column.getColumn("FwReports", "REPORT_ID"), mappingRow.get("REFERENCE_REPORT_ID"), 0));
            Boolean subGroupIsPredefined = (Boolean)reportRow.get("IS_PREDEFINED");
            String subGroupReportName;
            if (subGroupIsPredefined && reportRow.get("DISPLAY_NAME") != null) {
               subGroupReportName = (String)reportRow.get("DISPLAY_NAME");
            } else {
               subGroupReportName = (String)reportRow.get("REPORT_NAME");
            }

            JSONObject subGrpReport = new JSONObject();
            subGroupReportName = rb.getString(subGroupReportName);
            subGrpReport.put("name", subGroupReportName);
            Long subGroupReportID = (Long)reportRow.get("REPORT_ID");
            subGrpReport.put("id", subGroupReportID);
            int subGroupPriority = (Integer)reportRow.get("PRIORITY");
            subGrpReport.put("PRIORITY", subGroupPriority);
            loadedreports.add(subGroupReportID);
            Criteria subGroupusercrit = new Criteria(Column.getColumn("FwReportsVsUsers", "REPORT_ID"), subGroupReportID, 0);
            subGroupusercrit = subGroupusercrit.and(new Criteria(Column.getColumn("FwReportsVsUsers", "IS_ENABLED"), Boolean.FALSE, 0));
            Iterator<?> subGroupuserit = doo.getRows("FwReportsVsUsers", subGroupusercrit);
            subGrpReport.put("is_enabled", !subGroupuserit.hasNext());
            subgroup.put(subGrpReport);
         }

         report.put("SUB_GROUP", subgroup);
         reportsList.put(report);
      }

      return reportsList;
   }

   public static DataObject getReportCategoryDOForModule(Long moduleid) throws DataAccessException {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsCategories"));
      query.addSelectColumn(Column.getColumn(null, "*"));
      String[] moduleIdKey = new String[]{"MODULE_ID"};
      query.addJoin(new Join(Table.getTable("FwReportsCategories"), Table.getTable("FwReportsModules"), moduleIdKey, moduleIdKey, 1));
      Criteria cri = new Criteria(Column.getColumn("FwReportsCategories", "IS_VISIBLE"), Boolean.TRUE, 0);
      cri = cri.and(new Criteria(Column.getColumn("FwReportsCategories", "IS_PREDEFINED"), Boolean.TRUE, 0));
      if (moduleid != null && moduleid != 0L) {
         cri = cri.and(new Criteria(Column.getColumn("FwReportsCategories", "MODULE_ID"), moduleid, 0));
      }

      query.setCriteria(cri);
      query.addSortColumn(new SortColumn(Column.getColumn("FwReportsCategories", "PRIORITY"), true));
      return DBHandler.getPersistenceObject().get(query);
   }

   public static DataObject getReportsDOForReportGroup(Long groupID, Long userID) throws Exception {
      String[] repTypeIdKey = new String[]{"REPORT_TYPE_ID"};
      String[] reportIdKey = new String[]{"REPORT_ID"};
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReports"));
      selectReportsColumns(query);
      selectReportsVsUsersColumns(query);
      query.addJoin(new Join("FwReports", "FwReportsTypes", repTypeIdKey, repTypeIdKey, 1));
      query.addJoin(new Join("FwReports", "FwReportsGroupReportMapping", reportIdKey, reportIdKey, 1));
      query.addJoin(new Join(Table.getTable("FwReports"), Table.getTable("FwReportsVsUsers"), reportIdKey, reportIdKey, 1));
      Criteria crit = new Criteria(Column.getColumn("FwReports", "GROUP_ID"), groupID, 0);
      crit = crit.and(new Criteria(Column.getColumn("FwReportsVsUsers", "USER_ID"), userID, 0));
      query.setCriteria(crit);
      query.addSortColumn(new SortColumn(Column.getColumn("FwReportsVsUsers", "PRIORITY"), true));
      ReportsQueryAdapter predefinedReportsFilterQueryAdapter = ReportsFactory.getInstance().predefinedReportsFilterQueryAdapter();
      if (predefinedReportsFilterQueryAdapter != null) {
         query = predefinedReportsFilterQueryAdapter.getModifiedQuery(query);
      }

      return DBHandler.getPersistenceObject().get(query);
   }

   public static Object getPropertyValue(String propertyKey, Object defaultIfNull) throws DataAccessException {
      DataObject dObj = DBHandler.getCachedReadPersistence()
         .get("FwReportsProperties", new Criteria(Column.getColumn("FwReportsProperties", "KEY"), propertyKey, 0));
      Row row = dObj.getRow("FwReportsProperties");
      Object value = null;
      if (row != null) {
         value = row.get("VALUE");
      }

      return value != null ? value : defaultIfNull;
   }

   public static List<String> getExcludedFields(String columnName) throws DataAccessException {
      List<String> fieldsList = new ArrayList<>();
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReportsFieldConfig"));
      Criteria criteria1 = new Criteria(Column.getColumn("FwReportsFieldConfig", "IS_CLICKABLE"), true, 0);
      criteria1 = criteria1.and(new Criteria(Column.getColumn("FwReportsFieldConfig", columnName), false, 0));
      Criteria criteria2 = new Criteria(Column.getColumn("FwReportsFieldConfig", "IS_CLICKABLE"), false, 0);
      selectQuery.setCriteria(criteria1.or(criteria2));
      selectQuery.addJoin(new Join("FwReportsFieldConfig", "ADSFields", new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 1));
      selectQuery.addSelectColumn(Column.getColumn("ADSFields", "FIELD_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFields", "NAME"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsFieldConfig", "UNIQUE_ID"));
      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      Iterator<?> adsFieldsIt = dataObject.getRows("ADSFields");

      while (adsFieldsIt.hasNext()) {
         Row row = (Row)adsFieldsIt.next();
         fieldsList.add((String)row.get("NAME"));
      }

      return fieldsList;
   }

   public static String getCategoryName(Long categoryID) {
      Row row = DBUtil.getFirstRow("FwReportsCategories", new Criteria(Column.getColumn("FwReportsCategories", "CATEGORY_ID"), categoryID, 0));
      return row != null ? (String)row.get("CATEGORY_NAME") : null;
   }

   public static String getReportGroupName(Long groupId) {
      Row row = DBUtil.getFirstRow("FwReportsGroups", new Criteria(Column.getColumn("FwReportsGroups", "GROUP_ID"), groupId, 0));
      return row != null ? (String)row.get("GROUP_NAME") : null;
   }

   public static boolean isViewEnabled(Long viewId) throws DataAccessException {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsViews"));
      query.addSelectColumn(Column.getColumn(null, "*"));
      query.setCriteria(new Criteria(new Column("FwReportsViews", "VIEW_ID"), viewId, 0).and(new Criteria(new Column("FwReportsViews", "IS_ENABLED"), true, 0)));
      return !DBHandler.getPersistenceObject().get(query).isEmpty();
   }

   public static void modifyReportsRequest(JSONObject reqJSONObject, ClientRequestHandler requestHandler) throws Exception {
      ReportsAdapter reportsAdapter = ReportsFactory.getInstance().getReportsAdapter();
      if (reportsAdapter != null) {
         JSONObject jsonObject = reportsAdapter.modifyReportsRequest(reqJSONObject, requestHandler);
         if (jsonObject != null) {
            JSONArray allowedGroups = jsonObject.optJSONArray("ALLOWED_GROUPS");
            if (allowedGroups != null) {
               reqJSONObject.put("ALLOWED_GROUPS", allowedGroups);
            }
         }
      }

      reqJSONObject.put("USER_ID", requestHandler.getUserID());
      reqJSONObject.put("IS_ADMIN_REQUEST", requestHandler.getRequestParameter("isAdminReq"));
   }

   public static JSONObject getPromotionDetails(Long promotionID) throws Exception {
      JSONObject promotionDetails = new JSONObject();
      Criteria promoCrit = new Criteria(new Column("FwPromotionDetails", "PROMOTION_ID"), promotionID, 0);
      DataObject promoDataObj = DBHandler.getCachedReadPersistence().get("FwPromotionDetails", promoCrit);
      if (!promoDataObj.isEmpty()) {
         Row row = promoDataObj.getRow("FwPromotionDetails");
         promotionDetails.put("IS_PROMO_NEEDED", (Boolean)row.get("IS_PROMO_NEEDED"));
         promotionDetails.put("PROMO_ICON_CLASS", row.get("PROMO_ICON_CLASS"));
         promotionDetails.put("PROMO_TEXT", row.get("PROMO_TEXT"));
         promotionDetails.put("PROMOTION_ADAPTER", row.get("PROMOTION_ADAPTER"));
         promotionDetails.put("PROMO_ANCHORTAG", row.get("PROMO_ANCHORTAG"));
         promotionDetails.put("PROMO_LINKURL", row.get("PROMO_LINKURL"));
      }

      return promotionDetails;
   }

   public static List<Long> getVisibleModules(Long userID) throws Exception {
      ReportsAdapter reportsAdapter = ReportsFactory.getInstance().getReportsAdapter();
      List<Long> visibleModules = new ArrayList<>();
      if (reportsAdapter != null) {
         visibleModules = reportsAdapter.getVisibleModules(userID);
      }

      return visibleModules;
   }

   public static Criteria getCriteriaForExcludingHiddenFieldsInReportsVsFields() {
      return new Criteria(Column.getColumn("FwReportsVsADSFields", "IS_HIDDEN"), false, 0);
   }

   public static JSONArray getAllCategories(ADSResourceBundle i18N) throws Exception {
      DataObject dataObject = getReportCategoryDO();
      Iterator<?> iterator = dataObject.getRows("FwReportsCategories");
      JSONArray resultArray = new JSONArray();

      while (iterator.hasNext()) {
         Row row = (Row)iterator.next();
         JSONObject jsonObject = new JSONObject();
         jsonObject.put("SERVER_VALUE", row.get("CATEGORY_ID"));
         jsonObject.put("CLIENT_VALUE", getDisplayName(row, "CATEGORY_NAME", i18N));
         resultArray.put(jsonObject);
      }

      return resultArray;
   }

   public static JSONArray getFieldValue(String fieldName, DataObject dataObject) throws Exception {
      JSONObject fieldtypeOption = LogtypeFieldUtil.getFieldTypeAndOptions(dataObject, fieldName);
      return fieldtypeOption.optJSONArray("options");
   }

   public static long addAndGetGroupID(String customGroupName) throws Exception {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReportsGroups"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsGroups", "GROUP_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsGroups", "GROUP_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsGroups", "IS_PREDEFINED"));
      Criteria crit = new Criteria(Column.getColumn("FwReportsGroups", "IS_PREDEFINED"), Boolean.FALSE, 0);
      crit = crit.and(new Criteria(Column.getColumn("FwReportsGroups", "GROUP_NAME"), customGroupName, 0));
      selectQuery.setCriteria(crit);
      DataObject dObj = DBHandler.getPersistence().get(selectQuery);
      if (dObj.isEmpty()) {
         Row groupRow = new Row("FwReportsGroups");
         groupRow.set("CATEGORY_ID", getDefaultCustomReportCategoryId());
         groupRow.set("GROUP_NAME", customGroupName);
         groupRow.set("IS_PREDEFINED", Boolean.FALSE);
         groupRow.set("SOURCE", ReportSourceTypes.CUSTOM.getValue());
         dObj.addRow(groupRow);
         dObj = DBHandler.getPersistence().update(dObj);
      }

      return (Long)dObj.getFirstValue("FwReportsGroups", "GROUP_ID");
   }

   public static Set<Long> filterDeletableReportGroupIds(Set<Long> groupIds, DataObject reportsDO) {
      try {
         ReportsAdapter reportsAdapter = ReportsFactory.getInstance().getReportsAdapter();
         if (reportsAdapter != null) {
            reportsAdapter.filterDeletableReportGroupIds(groupIds, reportsDO);
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error while filtering report group ids", (Throwable)var3);
      }

      return groupIds;
   }

   public static DataObject getAssignReportAccessDO(Long... reportIds) throws Exception {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsCategories"));
      selectReportsCategoriesColumns(query);
      selectReportsGroupsColumns(query);
      selectReportsColumns(query);
      selectCategoriesVsUsersColumns(query);
      selectGroupsVsUsersColumns(query);
      selectReportsVsUsersColumns(query);
      query.addJoin(new Join("FwReportsCategories", "FwReportsGroups", new String[]{"CATEGORY_ID"}, new String[]{"CATEGORY_ID"}, 2));
      query.addJoin(new Join("FwReportsGroups", "FwReports", new String[]{"GROUP_ID"}, new String[]{"GROUP_ID"}, 2));
      query.addJoin(new Join("FwReportsCategories", "FwReportsCategoriesVsUsers", new String[]{"CATEGORY_ID"}, new String[]{"CATEGORY_ID"}, 1));
      query.addJoin(new Join("FwReportsGroups", "FwReportsGroupsVsUsers", new String[]{"GROUP_ID"}, new String[]{"GROUP_ID"}, 1));
      query.addJoin(new Join("FwReports", "FwReportsVsUsers", new String[]{"REPORT_ID"}, new String[]{"REPORT_ID"}, 1));
      Criteria crit = new Criteria(Column.getColumn("FwReports", "REPORT_ID"), reportIds, 8);
      query.setCriteria(crit);
      return DBHandler.getPersistence().get(query);
   }

   public static DataObject getAssignReportGroupAccessDO(Long... groupIds) throws Exception {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsCategories"));
      selectReportsCategoriesColumns(query);
      selectReportsGroupsColumns(query);
      selectCategoriesVsUsersColumns(query);
      selectGroupsVsUsersColumns(query);
      query.addJoin(new Join("FwReportsCategories", "FwReportsGroups", new String[]{"CATEGORY_ID"}, new String[]{"CATEGORY_ID"}, 2));
      query.addJoin(new Join("FwReportsCategories", "FwReportsCategoriesVsUsers", new String[]{"CATEGORY_ID"}, new String[]{"CATEGORY_ID"}, 1));
      query.addJoin(new Join("FwReportsGroups", "FwReportsGroupsVsUsers", new String[]{"GROUP_ID"}, new String[]{"GROUP_ID"}, 1));
      Criteria crit = new Criteria(Column.getColumn("FwReportsGroups", "GROUP_ID"), groupIds, 8);
      query.setCriteria(crit);
      return DBHandler.getPersistence().get(query);
   }

   public static void assignReportAccess(Long reportId, Long ownerUserId, HashSet<Long> userIds) throws Exception {
      DataObject dObj = getAssignReportAccessDO(reportId);
      assignReportAccess(dObj, reportId, ownerUserId, userIds);
      DBHandler.getPersistence().update(dObj);
   }

   public static void assignReportGroupAccess(Long groupId, Long userId) throws Exception {
      DataObject dObj = getAssignReportGroupAccessDO(groupId);
      assignGroupAccess(dObj, groupId, userId);
      DBHandler.getPersistence().update(dObj);
   }

   public static void assignReportAccess(Long ownerUserId, HashSet<Long> userIds, Long... reportIds) throws Exception {
      DataObject dObj = getAssignReportAccessDO(reportIds);

      for (int i = 0; i < reportIds.length; i++) {
         assignReportAccess(dObj, reportIds[i], ownerUserId, userIds);
      }

      DBHandler.getPersistence().update(dObj);
   }

   public static void assignReportAccess(DataObject dObj, Long reportId, Long ownerUserId, HashSet<Long> userIds) throws DataAccessException {
      Row reportRow = dObj.getFirstRow("FwReports");
      Long groupId = (Long)reportRow.get("GROUP_ID");
      Object reportPriority = reportRow.get("PRIORITY");
      Boolean isEnabled = (Boolean)reportRow.get("IS_ENABLED");

      for (Long userId : userIds) {
         Criteria crit = new Criteria(Column.getColumn("FwReportsVsUsers", "USER_ID"), userId, 0);
         crit = crit.and(new Criteria(Column.getColumn("FwReportsVsUsers", "REPORT_ID"), reportId, 0));
         Row repVsUserRow = dObj.getRow("FwReportsVsUsers", crit);
         if (repVsUserRow == null) {
            crit = new Criteria(Column.getColumn("FwReportsGroupsVsUsers", "USER_ID"), userId, 0);
            Row grpVsUserRow = dObj.getRow("FwReportsGroupsVsUsers", crit);
            if (grpVsUserRow == null) {
               assignGroupAccess(dObj, groupId, userId);
            }

            repVsUserRow = new Row("FwReportsVsUsers");
            repVsUserRow.set("REFERENCE_UNIQUE_ID", dObj.getValue("FwReportsGroupsVsUsers", "UNIQUE_ID", crit));
            repVsUserRow.set("REPORT_ID", reportId);
            repVsUserRow.set("USER_ID", userId);
            repVsUserRow.set("IS_ENABLED", isEnabled);
            repVsUserRow.set("PRIORITY", reportPriority);
            if (ownerUserId != null) {
               repVsUserRow.set("IS_OWNER", userId.equals(ownerUserId));
            }

            dObj.addRow(repVsUserRow);
         }
      }
   }

   public static void assignGroupAccess(DataObject dObj, Long groupId, Long... userIds) throws DataAccessException {
      Row groupRow = dObj.getFirstRow("FwReportsGroups");
      Long categoryId = (Long)groupRow.get("CATEGORY_ID");
      Object groupPriority = groupRow.get("PRIORITY");
      Boolean isEnabled = (Boolean)groupRow.get("IS_ENABLED");

      for (Long userId : userIds) {
         Criteria crit = new Criteria(Column.getColumn("FwReportsGroupsVsUsers", "USER_ID"), userId, 0);
         Row grpVsUserRow = dObj.getRow("FwReportsGroupsVsUsers", crit);
         if (grpVsUserRow == null) {
            crit = new Criteria(Column.getColumn("FwReportsCategoriesVsUsers", "USER_ID"), userId, 0);
            Row catVsUserRow = dObj.getRow("FwReportsCategoriesVsUsers", crit);
            if (catVsUserRow == null) {
               assignCategoryAccess(dObj, categoryId, userId);
            }

            grpVsUserRow = new Row("FwReportsGroupsVsUsers");
            grpVsUserRow.set("REFERENCE_UNIQUE_ID", dObj.getValue("FwReportsCategoriesVsUsers", "UNIQUE_ID", crit));
            grpVsUserRow.set("GROUP_ID", groupId);
            grpVsUserRow.set("USER_ID", userId);
            grpVsUserRow.set("IS_ENABLED", isEnabled);
            grpVsUserRow.set("PRIORITY", groupPriority);
            dObj.addRow(grpVsUserRow);
         }
      }
   }

   public static JSONObject createAccessConfig(boolean isActionAllowed) {
      JSONObject accessConfig = new JSONObject();
      accessConfig.put("ACTION_ALLOWED", isActionAllowed);
      return accessConfig;
   }

   public static JSONObject getReportCreatedByConfig(String className, String createdBy) {
      JSONObject createdByJson = new JSONObject();
      createdByJson.put("iconClass", className);
      createdByJson.put("TEXT", createdBy);
      createdByJson.put("IS_PLAN_TEXT", Boolean.TRUE);
      JSONObject configObj = new JSONObject();
      configObj.put("json", createdByJson);
      configObj.put("tagName", "span");
      return configObj;
   }

   public static void assignCategoryAccess(DataObject dObj, Long categoryId, Long... userIds) throws DataAccessException {
      Row categoryRow = dObj.getFirstRow("FwReportsCategories");
      Object categoryPriority = categoryRow.get("PRIORITY");
      Boolean isEnabled = (Boolean)categoryRow.get("IS_ENABLED");

      for (Long userId : userIds) {
         Criteria crit = new Criteria(Column.getColumn("FwReportsCategoriesVsUsers", "USER_ID"), userId, 0);
         Row catVsUserRow = dObj.getRow("FwReportsCategoriesVsUsers", crit);
         if (catVsUserRow == null) {
            catVsUserRow = new Row("FwReportsCategoriesVsUsers");
            catVsUserRow.set("CATEGORY_ID", categoryId);
            catVsUserRow.set("USER_ID", userId);
            catVsUserRow.set("IS_ENABLED", isEnabled);
            catVsUserRow.set("PRIORITY", categoryPriority);
            dObj.addRow(catVsUserRow);
         }
      }
   }

   public static void addSelectColumnsFromMap(SelectQuery selectQuery, HashMap<String, List<String>> tablesToColumnMap) {
      for (String tableName : tablesToColumnMap.keySet()) {
         for (String columnName : tablesToColumnMap.get(tableName)) {
            selectQuery.addSelectColumn(Column.getColumn(tableName, columnName));
         }
      }
   }

   public static boolean isCategoryEnabled(long userId, Long categoryId) throws DataAccessException {
      if (categoryId != null) {
         SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsCategories"));
         query.addSortColumn(new SortColumn(Column.getColumn("FwReportsCategories", "PRIORITY"), true));
         query.addSelectColumn(Column.getColumn("FwReportsCategories", "CATEGORY_ID"));
         query.setCriteria(
            new Criteria(new Column("FwReportsCategories", "IS_ENABLED"), true, 0)
               .and(new Criteria(new Column("FwReportsCategories", "CATEGORY_ID"), categoryId, 0))
         );
         boolean categoryIsEnabled = !DBHandler.getPersistenceObject().get(query).isEmpty();
         if (categoryIsEnabled) {
            query = new SelectQueryImpl(Table.getTable("FwReportsCategories"));
            query.addJoin(new Join("FwReportsCategories", "FwReportsCategoriesVsUsers", new String[]{"CATEGORY_ID"}, new String[]{"CATEGORY_ID"}, 1));
            query.addSelectColumn(Column.getColumn("FwReportsCategoriesVsUsers", "IS_ENABLED"));
            query.addSelectColumn(Column.getColumn("FwReportsCategoriesVsUsers", "UNIQUE_ID"));
            query.setCriteria(
               new Criteria(new Column("FwReportsCategoriesVsUsers", "CATEGORY_ID"), categoryId, 0)
                  .and(new Criteria(new Column("FwReportsCategoriesVsUsers", "USER_ID"), userId, 0))
            );
            DataObject dataObject = DBHandler.getPersistenceObject().get(query);
            if (!dataObject.isEmpty()) {
               return dataObject.getRow("FwReportsCategoriesVsUsers", new Criteria(new Column("FwReportsCategoriesVsUsers", "IS_ENABLED"), true, 0)) != null;
            }

            return categoryIsEnabled;
         }
      }

      return false;
   }

   public static boolean isGroupEnabled(long userId, Long groupId) throws DataAccessException {
      if (groupId != null && isCategoryEnabled(userId, getCategoryIdFromGroupId(groupId))) {
         SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsGroups"));
         query.addSortColumn(new SortColumn(Column.getColumn("FwReportsGroups", "PRIORITY"), true));
         query.addSelectColumn(Column.getColumn("FwReportsGroups", "GROUP_ID"));
         query.setCriteria(
            new Criteria(new Column("FwReportsGroups", "IS_ENABLED"), true, 0).and(new Criteria(new Column("FwReportsGroups", "GROUP_ID"), groupId, 0))
         );
         boolean groupIsEnabled = !DBHandler.getPersistenceObject().get(query).isEmpty();
         if (groupIsEnabled) {
            query = new SelectQueryImpl(Table.getTable("FwReportsGroups"));
            query.addJoin(new Join("FwReportsGroups", "FwReportsGroupsVsUsers", new String[]{"GROUP_ID"}, new String[]{"GROUP_ID"}, 1));
            query.addSelectColumn(Column.getColumn("FwReportsGroupsVsUsers", "IS_ENABLED"));
            query.addSelectColumn(Column.getColumn("FwReportsGroupsVsUsers", "UNIQUE_ID"));
            query.setCriteria(
               new Criteria(new Column("FwReportsGroupsVsUsers", "GROUP_ID"), groupId, 0)
                  .and(new Criteria(new Column("FwReportsGroupsVsUsers", "USER_ID"), userId, 0))
            );
            DataObject dataObject = DBHandler.getPersistenceObject().get(query);
            if (!dataObject.isEmpty()) {
               return dataObject.getRow("FwReportsGroupsVsUsers", new Criteria(new Column("FwReportsGroupsVsUsers", "IS_ENABLED"), true, 0)) != null;
            }

            return groupIsEnabled;
         }
      }

      return false;
   }

   public static boolean isReportEnabled(long userId, long reportId) throws DataAccessException {
      if (isGroupEnabled(userId, getGroupId(reportId))) {
         SelectQuery query = new SelectQueryImpl(Table.getTable("FwReports"));
         query.addSortColumn(new SortColumn(Column.getColumn("FwReports", "PRIORITY"), true));
         query.addSelectColumn(Column.getColumn("FwReports", "REPORT_ID"));
         query.setCriteria(new Criteria(new Column("FwReports", "IS_ENABLED"), true, 0).and(new Criteria(new Column("FwReports", "REPORT_ID"), reportId, 0)));
         boolean reportsIsEnabled = !DBHandler.getPersistenceObject().get(query).isEmpty();
         if (reportsIsEnabled) {
            query = new SelectQueryImpl(Table.getTable("FwReports"));
            query.addJoin(new Join("FwReports", "FwReportsVsUsers", new String[]{"REPORT_ID"}, new String[]{"REPORT_ID"}, 1));
            query.addSelectColumn(Column.getColumn("FwReportsVsUsers", "IS_ENABLED"));
            query.addSelectColumn(Column.getColumn("FwReportsVsUsers", "UNIQUE_ID"));
            query.setCriteria(
               new Criteria(new Column("FwReportsVsUsers", "REPORT_ID"), reportId, 0).and(new Criteria(new Column("FwReportsVsUsers", "USER_ID"), userId, 0))
            );
            DataObject dataObject = DBHandler.getPersistenceObject().get(query);
            if (!dataObject.isEmpty()) {
               return dataObject.getRow("FwReportsVsUsers", new Criteria(new Column("FwReportsVsUsers", "IS_ENABLED"), true, 0)) != null;
            }

            return reportsIsEnabled;
         }
      }

      return false;
   }

   public static Object getMaxAggregationLimit() throws DataAccessException {
      return getPropertyValue("AGGREGATION_FIELDS_LIMIT", 4);
   }

   public static List<String> getSummaryExcludeFields() throws Exception {
      List<String> summaryExcludeFields = getExcludedFields("IS_AGGREGATABLE");
      ReportsAdapter reportsAdapter = ReportsFactory.getInstance().getReportsAdapter();
      if (reportsAdapter != null) {
         List<String> fields = reportsAdapter.getSummaryExcludeFields();
         if (fields != null) {
            summaryExcludeFields.addAll(fields);
         }
      }

      return summaryExcludeFields;
   }

   public static List<String> getCriteriaExcludeFields() throws Exception {
      List<String> criteriaExcludeFields = getExcludedFields("IS_FILTERABLE");
      ReportsAdapter reportsAdapter = ReportsFactory.getInstance().getReportsAdapter();
      if (reportsAdapter != null) {
         List<String> fields = reportsAdapter.getCriteriaExcludeFields();
         if (fields != null) {
            criteriaExcludeFields.addAll(fields);
         }
      }

      return criteriaExcludeFields;
   }

   public static void validateFeatureLimit(String featureName) throws BaseStatusCode {
      try {
         FeatureAdapter featureAdapter = ObjectFactory.getInstance().getFeatureAdapter();
         featureAdapter.validateFeatureLimit(featureName);
      } catch (BaseStatusCode var2) {
         throw var2;
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while validating license: ", (Throwable)var3);
         throw BaseStatusCode.getBaseStatusCode();
      }
   }

   public static String getReportsViewName(String viewName, String displayName, boolean isPredefined) throws Exception {
      return displayName != null && isPredefined ? I18N.getInstance().getBundle().getString(displayName) : viewName;
   }

   public static SelectQuery getReportComponentSelectQuery(long reportId) {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReportsToComponentMapping"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsToComponentMapping", "COMPONENT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsToComponentMapping", "REPORT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsToComponentMapping", "ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSCustomComponentsMapping", "MAP_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSCustomComponentsMapping", "RENDER_TO_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSCustomComponentsMapping", "COMPONENT_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ADSCustomComponentsMapping", "HANDLER"));
      selectQuery.addSelectColumn(Column.getColumn("ADSComponentParams", "UNIQUE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSComponentParams", "COMPONENT_MAPPING_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSComponentParams", "PARAM_KEY"));
      selectQuery.addSelectColumn(Column.getColumn("ADSComponentParams", "PARAM_VALUE"));
      selectQuery.addSelectColumn(Column.getColumn("ADSCustomComponentsRenderTo", "ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSCustomComponentsRenderTo", "MODULE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSCustomComponentsRenderTo", "RENDER_TO"));
      Join mapReportsToClientJoin = new Join(
         "FwReportsToComponentMapping", "ADSCustomComponentsMapping", new String[]{"COMPONENT_ID"}, new String[]{"MAP_ID"}, 2
      );
      selectQuery.addJoin(mapReportsToClientJoin);
      Join componentToRenderName = new Join("ADSCustomComponentsMapping", "ADSCustomComponentsRenderTo", new String[]{"RENDER_TO_ID"}, new String[]{"ID"}, 2);
      selectQuery.addJoin(componentToRenderName);
      Join paramToComponent = new Join("ADSCustomComponentsMapping", "ADSComponentParams", new String[]{"MAP_ID"}, new String[]{"COMPONENT_MAPPING_ID"}, 1);
      selectQuery.addJoin(paramToComponent);
      Criteria criteria = new Criteria(Column.getColumn("FwReportsToComponentMapping", "REPORT_ID"), reportId, 0);
      selectQuery.addSortColumn(new SortColumn(Column.getColumn("FwReportsToComponentMapping", "PRIORITY"), true));
      selectQuery.setCriteria(criteria);
      return selectQuery;
   }

   public static void addReportVsCustomComponent(long reportId, JSONObject response) throws Exception {
      SelectQuery selectQuery = getReportComponentSelectQuery(reportId);
      Persistence persistence = DBHandler.getPersistence();
      DataObject dataObject = persistence.get(selectQuery);
      Iterator<Row> reportCompRows = dataObject.getRows("FwReportsToComponentMapping");

      while (reportCompRows.hasNext()) {
         Row reportComprow = reportCompRows.next();
         long componentId = (Long)reportComprow.get("COMPONENT_ID");
         Criteria compMapCriteria = new Criteria(Column.getColumn("ADSCustomComponentsMapping", "MAP_ID"), componentId, 0);
         Row compRow = dataObject.getRow("ADSCustomComponentsMapping", compMapCriteria);
         String compName = (String)compRow.get("COMPONENT_NAME");
         long renderToId = (Long)compRow.get("RENDER_TO_ID");
         long mapId = (Long)compRow.get("MAP_ID");
         String className = (String)compRow.get("HANDLER");
         Criteria compRenderTo = new Criteria(Column.getColumn("ADSCustomComponentsRenderTo", "ID"), renderToId, 0);
         Row renderToRow = dataObject.getRow("ADSCustomComponentsRenderTo", compRenderTo);
         String renderToName = (String)renderToRow.get("RENDER_TO");
         JSONObject param = new JSONObject();
         Criteria criteria = new Criteria(Column.getColumn("ADSComponentParams", "COMPONENT_MAPPING_ID"), mapId, 0);
         Iterator<Row> paramRows = dataObject.getRows("ADSComponentParams", criteria);

         while (paramRows.hasNext()) {
            Row paramRow = paramRows.next();
            String paramKey = (String)paramRow.get("PARAM_KEY");
            String paramValue = (String)paramRow.get("PARAM_VALUE");
            param.put(paramKey, paramValue);
         }

         JSONObject customComponent = new JSONObject();
         customComponent.put("name", compName);
         if (param.length() > 0) {
            customComponent.put("param", param);
         }

         response.put(renderToName, customComponent);
         if (className != null && !className.isEmpty()) {
            ComponentAdapter handler = CustomComponentsHandler.getInstance().getComponentAdapter(className);
            handler.getComponentData(response);
         }
      }
   }

   public static DataObject getReportsDOWithCriteria(Criteria criteria) throws DataAccessException {
      SelectQuery selectQuery = getReportsTableSelectQuery();
      selectQuery.setCriteria(criteria);
      return DBHandler.getPersistenceObject().get(selectQuery);
   }

   public static JSONArray getReportsDataForGlobalSearch(Long userId) throws Exception {
      JSONArray resultArray = new JSONArray();
      ADSResourceBundle rb = I18N.getInstance().getBundle(userId);
      SelectQuery selectQuery = getReportsTableSelectQuery();
      Criteria baseCri = new Criteria(Column.getColumn("FwReportsCategories", "IS_VISIBLE"), true, 0);
      baseCri = baseCri.and(new Criteria(Column.getColumn("FwReportsGroups", "IS_VISIBLE"), true, 0));
      baseCri = baseCri.and(new Criteria(Column.getColumn("FwReports", "IS_VISIBLE"), true, 0));
      selectQuery.setCriteria(baseCri);
      JSONObject reqJSONObject = new JSONObject();
      reqJSONObject.put("MODULE", "globalsearch");
      reqJSONObject.put("USER_ID", userId);
      ReportsQueryAdapter queryAdapter = ReportsFactory.getInstance().predefinedReportsFilterQueryAdapter();
      if (queryAdapter != null) {
         selectQuery = queryAdapter.getModifiedQuery(reqJSONObject, selectQuery);
      }

      DataObject reportsTableDo = DBHandler.getPersistenceLiteObject().get(selectQuery);
      Iterator<?> categoryItr = reportsTableDo.getRows("FwReportsCategories");
      int maxPriority = 0;
      int basePriority = 0;
      int currentModuleProperty = 0;

      while (categoryItr.hasNext()) {
         Row categoryRow = (Row)categoryItr.next();
         Row moduleRow = reportsTableDo.getRow("FwReportsModules", categoryRow);
         JSONObject subTabGlobalSearch = new JSONObject();
         Long categoryId = (Long)categoryRow.get("CATEGORY_ID");
         int priorityOrder = (Integer)categoryRow.get("PRIORITY");
         if (priorityOrder > maxPriority) {
            maxPriority = priorityOrder;
         }

         if (currentModuleProperty != (Integer)moduleRow.get("PRIORITY")) {
            basePriority = maxPriority;
         }

         currentModuleProperty = (Integer)moduleRow.get("PRIORITY");
         priorityOrder += basePriority;
         String categoryName = (String)getDisplayName(categoryRow, "CATEGORY_NAME", rb);
         JSONArray categoryArray = new JSONArray();
         subTabGlobalSearch.put("DISPLAYNAME", categoryName);
         subTabGlobalSearch.put("TYPE", "SUBTAB");
         subTabGlobalSearch.put("PRIORITY_ORDER", priorityOrder);
         subTabGlobalSearch.put("NAME", categoryRow.get("CATEGORY_NAME").toString().toUpperCase());
         subTabGlobalSearch.put("LIST", categoryArray);
         Iterator<?> reportGroupItr = reportsTableDo.getRows("FwReportsGroups", new Criteria(Column.getColumn("FwReportsGroups", "CATEGORY_ID"), categoryId, 0));

         while (reportGroupItr.hasNext()) {
            Row reportGroupRow = (Row)reportGroupItr.next();
            JSONObject categoryGlobalSearch = new JSONObject();
            Long groupId = (Long)reportGroupRow.get("GROUP_ID");
            String reportGroupName = (String)getDisplayName(reportGroupRow, "GROUP_NAME", rb);
            JSONArray childArray = new JSONArray();
            Iterator<?> reportItr = reportsTableDo.getRows("FwReports", new Criteria(Column.getColumn("FwReports", "GROUP_ID"), groupId, 0));

            while (reportItr.hasNext()) {
               Row reportRow = (Row)reportItr.next();
               JSONObject childGlobalSearch = new JSONObject();
               Long reportId = (Long)reportRow.get("REPORT_ID");
               childGlobalSearch.put("DISPLAYNAME", getDisplayName(reportRow, "REPORT_NAME", rb));
               childGlobalSearch.put("MODELID", reportId);
               childGlobalSearch.put("LINKTO", "adsfreports");
               childGlobalSearch.put("TYPE", "CHILDMENU");
               childGlobalSearch.put("SEARCH_TAG", categoryName + "," + reportGroupName);
               childGlobalSearch.put("NAME", reportRow.get("REPORT_NAME").toString().toUpperCase());
               childArray.put(childGlobalSearch);
            }

            categoryGlobalSearch.put("DISPLAYNAME", reportGroupName);
            categoryGlobalSearch.put("TYPE", "CATEGORY");
            categoryGlobalSearch.put("LIST", childArray);
            categoryGlobalSearch.put("NAME", reportGroupRow.get("GROUP_NAME").toString().toUpperCase());
            categoryArray.put(categoryGlobalSearch);
         }

         resultArray.put(subTabGlobalSearch);
      }

      return resultArray;
   }

   public static String getUniqueKeyFromReportId(Long reportId) throws DataAccessException {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReports"));
      query.addSelectColumn(Column.getColumn("FwReports", "REPORT_ID"));
      query.addSelectColumn(Column.getColumn("FwReports", "UNIQUE_KEY"));
      Criteria crit = new Criteria(Column.getColumn("FwReports", "REPORT_ID"), reportId, 0);
      query.setCriteria(crit);
      DataObject uniqueKeyDo = DBHandler.getPersistenceLiteObject().get(query);
      return !uniqueKeyDo.isEmpty() ? String.valueOf(uniqueKeyDo.getRow("FwReports").get("UNIQUE_KEY")) : null;
   }

   public static Long getGroupId(String groupName, Long categoryId) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReportsGroups"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsGroups", "GROUP_ID"));
      Criteria criteria = new Criteria(Column.getColumn("FwReportsGroups", "GROUP_NAME"), groupName, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("FwReportsGroups", "CATEGORY_ID"), categoryId, 0));
      selectQuery.setCriteria(criteria);
      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      return !dataObject.isEmpty() ? (Long)dataObject.getFirstRow("FwReportsGroups").get("GROUP_ID") : null;
   }

   public static Long getCustomReportsCount() {
      SelectQuery selectQuery = getReportsTableSelectQuery(false);
      selectQuery.addSelectColumn(Column.getColumn("FwReports", "REPORT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsCategories", "CATEGORY_NAME"));
      Criteria criteria = new Criteria(Column.getColumn("FwReportsCategories", "CATEGORY_NAME"), "Custom Reports", 0);
      selectQuery.setCriteria(criteria);
      return DBUtilHandler.getTotalCount(selectQuery, "FwReports", "REPORT_ID", true);
   }

   public static Long getCategoryId(String categoryName) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReportsCategories"));
      selectReportsCategoriesColumns(selectQuery);
      Criteria criteria = new Criteria(Column.getColumn("FwReportsCategories", "CATEGORY_NAME"), categoryName, 0);
      selectQuery.setCriteria(criteria);
      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      return !dataObject.isEmpty() ? (Long)dataObject.getRow("FwReportsCategories").get("CATEGORY_ID") : null;
   }

   public static Criteria addUserCriteriaForCreatedBy(boolean isGroupSelected, Criteria c, JSONObject createdByObj) {
      if (isGroupSelected) {
         return new Criteria(Column.getColumn("FwReports", "SOURCE"), ReportSourceTypes.CUSTOM.getValue(), 0);
      } else {
         JSONArray optGroups = createdByObj.getJSONArray("OPT_GROUP");
         HashSet<Object> optionsSet = new HashSet<>();

         for (int j = 0; j < optGroups.length(); j++) {
            JSONObject options = optGroups.getJSONObject(j);
            Object optServerVal = options.get("SERVER_VALUE");
            optionsSet.add(optServerVal);
         }

         return new Criteria(Column.getColumn("FwReportsVsUsers", "USER_ID"), optionsSet.toArray(new Object[0]), 8)
            .and(new Criteria(Column.getColumn("FwReports", "SOURCE"), ReportSourceTypes.CUSTOM.getValue(), 0));
      }
   }

   public static class ReportDetails {
      private final String name;
      private final String group;
      private final String category;

      public ReportDetails(String name, String group, String category) {
         this.name = Objects.requireNonNull(name);
         this.group = Objects.requireNonNull(group);
         this.category = Objects.requireNonNull(category);
      }

      public String getName() {
         return this.name;
      }

      public String getGroup() {
         return this.group;
      }

      public String getCategory() {
         return this.category;
      }
   }
}
