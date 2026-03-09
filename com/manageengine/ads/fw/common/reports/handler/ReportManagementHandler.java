package com.manageengine.ads.fw.common.reports.handler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.reports.ReportsConstants;
import com.manageengine.ads.fw.common.reports.adapter.ReportsAdapter;
import com.manageengine.ads.fw.common.reports.util.ReportsFactory;
import com.manageengine.ads.fw.common.reports.util.ReportsUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ReportManagementHandler {
   public static void enableOrDisableReportCategories(JSONObject reqJSONObject, Long userID) throws Exception {
      ReportsAdapter reportsAdapter = ReportsFactory.getInstance().getReportsAdapter();
      if (reportsAdapter != null) {
         reportsAdapter.preReportsManagement(reqJSONObject, userID);
      }

      Long categoryID = reqJSONObject.optLong("REPORT_CATEGORY_ID");
      boolean status = Boolean.parseBoolean(reqJSONObject.optString("REPORT_CATEGORY_STATUS"));
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsCategories"));
      query.addJoin(
         new Join(Table.getTable("FwReportsCategories"), Table.getTable("FwReportsModules"), new String[]{"MODULE_ID"}, new String[]{"MODULE_ID"}, 1)
      );
      query.addJoin(
         new Join(
            Table.getTable("FwReportsCategories"), Table.getTable("FwReportsCategoriesVsUsers"), new String[]{"CATEGORY_ID"}, new String[]{"CATEGORY_ID"}, 1
         )
      );
      Criteria crit = new Criteria(Column.getColumn("FwReportsModules", "IS_PREDEFINED"), Boolean.TRUE, 0);
      crit = crit.and(new Criteria(Column.getColumn("FwReportsModules", "IS_VISIBLE"), Boolean.TRUE, 0));
      crit = crit.and(new Criteria(Column.getColumn("FwReportsCategories", "IS_VISIBLE"), Boolean.TRUE, 0));
      if (userID != null) {
         crit = crit.and(new Criteria(Column.getColumn("FwReportsCategoriesVsUsers", "USER_ID"), userID, 0));
      }

      query.setCriteria(crit);
      query.addSelectColumn(Column.getColumn("FwReportsCategories", "CATEGORY_ID"));
      query.addSelectColumn(Column.getColumn("FwReportsCategories", "CATEGORY_NAME"));
      query.addSelectColumn(Column.getColumn("FwReportsCategoriesVsUsers", "*"));
      DataObject doo = DBHandler.getPersistenceObject().get(query);
      Iterator<?> itr = doo.getRows("FwReportsCategoriesVsUsers", new Criteria(Column.getColumn("FwReportsCategoriesVsUsers", "IS_ENABLED"), Boolean.TRUE, 0));
      if (!status && itr.hasNext()) {
         itr.next();
         if (!itr.hasNext()) {
            throw BaseStatusCode.getBaseStatusCode(11000);
         }
      }

      Iterator<?> it = doo.getRows("FwReportsCategoriesVsUsers", new Criteria(Column.getColumn("FwReportsCategoriesVsUsers", "CATEGORY_ID"), categoryID, 0));

      while (it.hasNext()) {
         Row r = (Row)it.next();
         r.set("IS_ENABLED", status);
         doo.updateRow(r);
      }

      DBHandler.getPersistenceObject().update(doo);
      it = doo.getRows("FwReportsCategories", new Criteria(Column.getColumn("FwReportsCategories", "CATEGORY_ID"), categoryID, 0));
      String categoryName = "";
      if (it.hasNext()) {
         categoryName = ReportsUtil.getCategoryName(categoryID);
      }

      if (reportsAdapter != null) {
         reportsAdapter.postReportsManagement(reqJSONObject, userID);
         reportsAdapter.addReportsAuditEntry(status ? ReportsConstants.AuditConstants.ENABLED : ReportsConstants.AuditConstants.DISABLED, categoryName);
      }
   }

   public static void enableOrDisableReportGroups(JSONObject reqJSONObject, Long userID) throws Exception {
      Long group_id = reqJSONObject.optLong("GROUP_ID");
      boolean status = Boolean.parseBoolean(reqJSONObject.optString("GROUP_STATUS"));
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsGroupsVsUsers"));
      Criteria crit = new Criteria(Column.getColumn("FwReportsGroupsVsUsers", "GROUP_ID"), group_id, 0);
      crit = crit.and(new Criteria(Column.getColumn("FwReportsGroupsVsUsers", "USER_ID"), userID, 0));
      query.addSelectColumn(Column.getColumn("FwReportsGroupsVsUsers", "*"));
      query.setCriteria(crit);
      DataObject doo = DBHandler.getPersistenceObject().get(query);
      Iterator<?> it = doo.getRows("FwReportsGroupsVsUsers");
      if (it.hasNext()) {
         Row r = (Row)it.next();
         r.set("IS_ENABLED", status);
         doo.updateRow(r);
      } else {
         Row r = new Row("FwReportsGroupsVsUsers");
         r.set("IS_ENABLED", status);
         r.set("USER_ID", userID);
         r.set("GROUP_ID", group_id);
         doo.addRow(r);
      }

      DBHandler.getPersistenceObject().update(doo);
      ReportsAdapter reportsAdapter = ReportsFactory.getInstance().getReportsAdapter();
      if (reportsAdapter != null) {
         String groupName = ReportsUtil.getReportGroupName(group_id);
         reportsAdapter.addReportsAuditEntry(status ? ReportsConstants.AuditConstants.ENABLED : ReportsConstants.AuditConstants.DISABLED, groupName);
      }
   }

   public static void enableOrDisableReports(JSONObject reqJsonObject, Long userID) throws Exception {
      Long report_id = reqJsonObject.optLong("REPORT_ID");
      boolean status = Boolean.parseBoolean(reqJsonObject.optString("REPORT_STATUS"));
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsVsUsers"));
      Criteria crit = new Criteria(Column.getColumn("FwReportsVsUsers", "REPORT_ID"), report_id, 0);
      crit = crit.and(new Criteria(Column.getColumn("FwReportsVsUsers", "USER_ID"), userID, 0));
      query.setCriteria(crit);
      query.addSelectColumn(Column.getColumn("FwReportsVsUsers", "*"));
      DataObject doo = DBHandler.getPersistenceObject().get(query);
      Iterator<?> it = doo.getRows("FwReportsVsUsers");
      if (it.hasNext()) {
         Row r = (Row)it.next();
         r.set("IS_ENABLED", status);
         doo.updateRow(r);
      } else {
         Row r = new Row("FwReportsVsUsers");
         r.set("IS_ENABLED", status);
         r.set("USER_ID", userID);
         r.set("REPORT_ID", report_id);
         doo.addRow(r);
      }

      DBHandler.getPersistenceObject().update(doo);
      ReportsAdapter reportsAdapter = ReportsFactory.getInstance().getReportsAdapter();
      if (reportsAdapter != null) {
         String reportName = ReportsUtil.getReportName(report_id);
         reportsAdapter.addReportsAuditEntry(status ? ReportsConstants.AuditConstants.ENABLED : ReportsConstants.AuditConstants.DISABLED, reportName);
      }
   }

   public static void reorderReportsCategory(JSONObject reqJsonObject, Long userID) throws JSONException, DataAccessException {
      JSONArray viewJSON = reqJsonObject.getJSONArray("DATA");
      Long[] viewList = new Long[viewJSON.length()];

      for (int i = 0; i < viewJSON.length(); i++) {
         viewList[i] = viewJSON.getLong(i);
      }

      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsCategoriesVsUsers"));
      Criteria crit = new Criteria(Column.getColumn("FwReportsCategoriesVsUsers", "CATEGORY_ID"), viewList, 8);
      crit = crit.and(new Criteria(Column.getColumn("FwReportsCategoriesVsUsers", "USER_ID"), userID, 0));
      query.addSelectColumn(Column.getColumn("FwReportsCategoriesVsUsers", "*"));
      query.setCriteria(crit);
      DataObject doo = DBHandler.getPersistenceObject().get(query);

      for (int i = 0; i < viewJSON.length(); i++) {
         Long categoryID = viewJSON.getLong(i);
         Row r = doo.getRow("FwReportsCategoriesVsUsers", new Criteria(Column.getColumn("FwReportsCategoriesVsUsers", "CATEGORY_ID"), categoryID, 0));
         if (r == null) {
            r = new Row("FwReportsCategoriesVsUsers");
            r.set("IS_ENABLED", Boolean.TRUE);
            r.set("USER_ID", userID);
            r.set("CATEGORY_ID", categoryID);
            r.set("PRIORITY", i + 1);
            doo.addRow(r);
         } else {
            r.set("PRIORITY", i + 1);
            doo.updateRow(r);
         }
      }

      DBHandler.getPersistenceObject().update(doo);
   }

   public static void reorderReportGroups(JSONObject reqJsonObject, Long userID) throws JSONException, DataAccessException {
      JSONArray viewJSON = reqJsonObject.getJSONArray("DATA");
      Long[] viewList = new Long[viewJSON.length()];

      for (int i = 0; i < viewJSON.length(); i++) {
         viewList[i] = viewJSON.getLong(i);
      }

      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsGroupsVsUsers"));
      Criteria crit = new Criteria(Column.getColumn("FwReportsGroupsVsUsers", "GROUP_ID"), viewList, 8);
      crit = crit.and(new Criteria(Column.getColumn("FwReportsGroupsVsUsers", "USER_ID"), userID, 0));
      query.addSelectColumn(Column.getColumn("FwReportsGroupsVsUsers", "*"));
      query.setCriteria(crit);
      DataObject doo = DBHandler.getPersistenceObject().get(query);

      for (int i = 0; i < viewJSON.length(); i++) {
         Long groupID = viewJSON.getLong(i);
         Row r = doo.getRow("FwReportsGroupsVsUsers", new Criteria(Column.getColumn("FwReportsGroupsVsUsers", "GROUP_ID"), groupID, 0));
         if (r == null) {
            r = new Row("FwReportsGroupsVsUsers");
            r.set("IS_ENABLED", Boolean.TRUE);
            r.set("USER_ID", userID);
            r.set("GROUP_ID", groupID);
            r.set("PRIORITY", i + 1);
            doo.addRow(r);
         } else {
            r.set("PRIORITY", i + 1);
            doo.updateRow(r);
         }
      }

      DBHandler.getPersistenceObject().update(doo);
   }

   public static void reorderReports(JSONObject reqJsonObject, Long userID) throws JSONException, DataAccessException {
      JSONArray viewJSON = reqJsonObject.getJSONArray("DATA");
      Long[] viewList = new Long[viewJSON.length()];

      for (int i = 0; i < viewJSON.length(); i++) {
         viewList[i] = viewJSON.getLong(i);
      }

      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsVsUsers"));
      Criteria crit = new Criteria(Column.getColumn("FwReportsVsUsers", "REPORT_ID"), viewList, 8);
      crit = crit.and(new Criteria(Column.getColumn("FwReportsVsUsers", "USER_ID"), userID, 0));
      query.setCriteria(crit);
      query.addSelectColumn(Column.getColumn("FwReportsVsUsers", "*"));
      DataObject doo = DBHandler.getPersistenceObject().get(query);

      for (int i = 0; i < viewJSON.length(); i++) {
         Long reportID = viewJSON.getLong(i);
         Row r = doo.getRow("FwReportsVsUsers", new Criteria(Column.getColumn("FwReportsVsUsers", "REPORT_ID"), reportID, 0));
         if (r == null) {
            r = new Row("FwReportsVsUsers");
            r.set("IS_ENABLED", Boolean.TRUE);
            r.set("USER_ID", userID);
            r.set("REPORT_ID", reportID);
            r.set("PRIORITY", i + 1);
            doo.addRow(r);
         } else {
            r.set("PRIORITY", i + 1);
            doo.updateRow(r);
         }
      }

      DBHandler.getPersistenceObject().update(doo);
   }
}
