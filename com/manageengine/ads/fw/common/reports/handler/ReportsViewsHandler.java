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
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.reports.adapter.ReportsResponseAdapter;
import com.manageengine.ads.fw.common.reports.util.ReportsFactory;
import com.manageengine.ads.fw.common.reports.util.ReportsUtil;
import com.manageengine.ads.fw.common.reports.util.ViewsUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.util.JSONUtil;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ReportsViewsHandler {
   public static void addViewTab(JSONObject requestJSON) throws Exception {
      long reportId = requestJSON.getLong("REPORT_ID");
      String name = requestJSON.getString("NAME");
      if (name.trim().length() == 0) {
         throw BaseStatusCode.getBaseStatusCode(7427);
      } else {
         JSONArray fields = requestJSON.getJSONArray("FIELDS");
         long enabledViewTabMaxlimit = Long.parseLong(ReportsUtil.getPropertyValue("VIEW_TAB_LIMIT", 5).toString());
         SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsViews"));
         query.addSelectColumn(Column.getColumn(null, "*"));
         query.setCriteria(new Criteria(Column.getColumn("FwReportsViews", "REPORT_ID"), reportId, 0));
         DataObject doo = DBHandler.getPersistenceObject().get(query);
         Iterator enabledViewsItet = doo.getRows("FwReportsViews", new Criteria(Column.getColumn("FwReportsViews", "IS_ENABLED"), true, 0));

         long enabledViewTabCount;
         for (enabledViewTabCount = 0L; enabledViewsItet.hasNext(); enabledViewTabCount++) {
            enabledViewsItet.next();
         }

         int totalViewTabs = doo.size("FwReportsViews");
         if (10 <= totalViewTabs) {
            throw BaseStatusCode.getBaseStatusCode(11067);
         } else {
            Iterator<?> reportsViewsIt = doo.getRows("FwReportsViews");

            while (reportsViewsIt.hasNext()) {
               Row row = (Row)reportsViewsIt.next();
               String viewDisplayName = ReportsUtil.getReportsViewName(
                  (String)row.get("VIEW_NAME"), (String)row.get("DISPLAY_NAME"), (Boolean)row.get("IS_PREDEFINED")
               );
               if (viewDisplayName.equalsIgnoreCase(name)) {
                  throw BaseStatusCode.getBaseStatusCode(2000, "ads.statuscode.displaytext.duplicateentry");
               }
            }

            DataObject dobj = new WritableDataObject();
            Row viewRow = new Row("FwReportsViews");
            viewRow.set("REPORT_ID", reportId);
            viewRow.set("VIEW_NAME", name);
            viewRow.set("DISPLAY_NAME", name);
            viewRow.set("VIEW_TYPE_ID", ViewsUtil.getViewTypeId("SUMMARY"));
            viewRow.set("PRIORITY", totalViewTabs + 1);
            viewRow.set("IS_PREDEFINED", Boolean.FALSE);
            if (enabledViewTabMaxlimit <= enabledViewTabCount) {
               viewRow.set("IS_ENABLED", Boolean.FALSE);
            }

            dobj.addRow(viewRow);
            ViewsUtil.addViewsRows(dobj, viewRow.get("VIEW_ID"), fields);
            DBHandler.getPersistenceObject().add(dobj);
         }
      }
   }

   public static void updateViewTab(JSONObject requestJSON) throws JSONException, DataAccessException, BaseStatusCode {
      long viewTabId = requestJSON.getLong("VIEW_TAB_ID");
      String name = requestJSON.getString("NAME");
      JSONArray fields = requestJSON.getJSONArray("FIELDS");
      long reportId = requestJSON.getLong("REPORT_ID");
      String[] viewTabIdKey = new String[]{"VIEW_ID"};
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsViews"));
      query.addSelectColumn(Column.getColumn(null, "*"));
      query.addJoin(new Join("FwReportsViews", "FwReportsViewsRows", viewTabIdKey, viewTabIdKey, 1));
      query.setCriteria(new Criteria(Column.getColumn("FwReportsViews", "VIEW_ID"), viewTabId, 0));
      DataObject dobj = DBHandler.getPersistenceObject().get(query);
      if ((Boolean)dobj.getFirstValue("FwReportsViews", "IS_PREDEFINED")) {
         throw BaseStatusCode.getBaseStatusCode(7426);
      } else {
         SelectQuery duplicateQueryCheck = new SelectQueryImpl(Table.getTable("FwReportsViews"));
         duplicateQueryCheck.addSelectColumn(Column.getColumn(null, "*"));
         Criteria crit = new Criteria(Column.getColumn("FwReportsViews", "REPORT_ID"), reportId, 0);
         crit = crit.and(new Criteria(Column.getColumn("FwReportsViews", "VIEW_NAME"), name, 0));
         crit = crit.and(new Criteria(Column.getColumn("FwReportsViews", "VIEW_ID"), viewTabId, 1));
         duplicateQueryCheck.setCriteria(crit);
         DataObject doo = DBHandler.getPersistenceObject().get(duplicateQueryCheck);
         if (doo.getRows("FwReportsViews", crit).hasNext()) {
            throw BaseStatusCode.getBaseStatusCode(2000, "ads.statuscode.displaytext.duplicateentry");
         } else {
            Row row = dobj.getFirstRow("FwReportsViews");
            row.set("VIEW_NAME", name);
            row.set("DISPLAY_NAME", name);
            dobj.updateRow(row);
            ViewsUtil.updateViewsRows(dobj, viewTabId, fields);
            DBHandler.getPersistenceObject().update(dobj);
         }
      }
   }

   public static void deleteViewTab(JSONObject requestJSON) throws JSONException, DataAccessException, BaseStatusCode {
      long viewTabId = requestJSON.getLong("VIEW_TAB_ID");
      Long reportId = requestJSON.getLong("REPORT_ID");
      if (ViewsUtil.isPredefined(viewTabId)) {
         throw BaseStatusCode.getBaseStatusCode(7426);
      } else {
         Criteria cri = new Criteria(Column.getColumn("FwReportsViews", "VIEW_ID"), viewTabId, 0);
         DBHandler.getPersistenceObject().delete(cri);
         SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsViews"));
         query.addJoin(new Join("FwReportsViews", "FwReports", new String[]{"REPORT_ID"}, new String[]{"REPORT_ID"}, 2));
         query.addSelectColumn(Column.getColumn(null, "*"));
         query.addSortColumn(new SortColumn(Column.getColumn("FwReportsViews", "PRIORITY"), true));
         query.setCriteria(new Criteria(Column.getColumn("FwReportsViews", "REPORT_ID"), reportId, 0));
         DataObject reorderDO = DBHandler.getPersistenceLiteObject().get(query);
         if (!reorderDO.isEmpty()) {
            Iterator<?> it = reorderDO.getRows("FwReportsViews");
            int priority = 1;

            while (it.hasNext()) {
               Row r = (Row)it.next();
               r.set("PRIORITY", priority);
               priority++;
               reorderDO.updateRow(r);
            }

            DBHandler.getPersistenceObject().update(reorderDO);
         }
      }
   }

   public static void enableDisableViewTab(JSONObject requestJSON) throws DataAccessException, JSONException, BaseStatusCode {
      long viewTabId = requestJSON.getLong("VIEW_TAB_ID");
      boolean isEnable = requestJSON.getBoolean("IS_ENABLE");
      DataObject dataObject = DBHandler.getPersistenceLiteObject()
         .get("FwReportsViews", new Criteria(Column.getColumn("FwReportsViews", "VIEW_ID"), viewTabId, 0));
      Long reportID = (Long)dataObject.getRow("FwReportsViews").get("REPORT_ID");
      Long count = DBUtilHandler.getTotalCount(
         "FwReportsViews",
         new Criteria(Column.getColumn("FwReportsViews", "REPORT_ID"), reportID, 0)
            .and(new Criteria(Column.getColumn("FwReportsViews", "IS_ENABLED"), true, 0))
      );
      if (isEnable && count > 4L) {
         throw BaseStatusCode.getBaseStatusCode(11070);
      } else if (!isEnable && count == 1L) {
         throw BaseStatusCode.getBaseStatusCode(11064);
      } else {
         UpdateQuery query = new UpdateQueryImpl("FwReportsViews");
         query.setCriteria(new Criteria(Column.getColumn("FwReportsViews", "VIEW_ID"), viewTabId, 0));
         query.setUpdateColumn("IS_ENABLED", isEnable);
         DBHandler.getPersistenceObject().update(query);
      }
   }

   public static void reOrderViewTabs(JSONObject requestJSON) throws JSONException, DataAccessException {
      JSONArray viewTabs = requestJSON.getJSONArray("VIEW_TAB_IDS");
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsViews"));
      query.addSelectColumn(Column.getColumn(null, "*"));
      query.setCriteria(new Criteria(Column.getColumn("FwReportsViews", "VIEW_ID"), JSONUtil.toLongArray(viewTabs), 8));
      DataObject dObj = DBHandler.getPersistenceObject().get(query);

      for (int i = 0; i < viewTabs.length(); i++) {
         Row row = dObj.getRow("FwReportsViews", new Criteria(Column.getColumn("FwReportsViews", "VIEW_ID"), viewTabs.get(i), 0));
         row.set("PRIORITY", i + 1);
         dObj.updateRow(row);
      }

      DBHandler.getPersistenceObject().update(dObj);
   }

   public static void getViewFields(JSONObject reqJSONObject, ClientRequestHandler requestHandler, ResponseBuilder responseBuilder) throws Exception {
      JSONObject result = new JSONObject();
      ReportsResponseAdapter reportsViewsResponseAdapter = ReportsFactory.getInstance().getReportsViewsResponseAdapter();
      if (reportsViewsResponseAdapter != null) {
         reqJSONObject.put("USER_ID", requestHandler.getUserID());
         result = reportsViewsResponseAdapter.getModifiedResponse(reqJSONObject, result);
      }

      responseBuilder.setResponse(result);
   }
}
