package com.manageengine.ads.fw.common.reports.table.model;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.reports.adapter.ReportsQueryAdapter;
import com.manageengine.ads.fw.common.reports.util.ReportsFactory;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.model.ClientTableDBModel;
import com.manageengine.ads.fw.common.table.request.handler.BaseClientTableRequestHandler;
import com.manageengine.ads.fw.common.table.request.handler.ClientTableDBRequestHandler;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ReportsGroupManagementEmberTableModel extends ClientTableDBModel {
   private static final Logger LOGGER = Logger.getLogger(ReportsGroupManagementEmberTableModel.class.getName());

   @Override
   public SelectQuery getDefaultSelectQuery() {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReportsGroups"));
      String[] groupID = new String[]{"GROUP_ID"};
      selectQuery.addJoin(new Join("FwReportsGroups", "FwReportsGroupsVsUsers", groupID, groupID, 1));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsGroups", "GROUP_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsGroups", "CATEGORY_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsGroups", "GROUP_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsGroups", "DISPLAY_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsGroups", "IS_VISIBLE"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsGroups", "IS_PREDEFINED"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsGroupsVsUsers", "USER_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsGroupsVsUsers", "IS_ENABLED"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsGroupsVsUsers", "PRIORITY"));
      return selectQuery;
   }

   @Override
   protected SortColumn getDefaultSortColumn(ClientRequestHandler requestHandler, ClientTableDBRequestHandler dbRequestHandler) {
      return new SortColumn(Column.getColumn("FwReportsGroupsVsUsers", "PRIORITY"), true);
   }

   @Override
   protected Column getKeyBasedSearchConditionColumn(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) {
      return Column.getColumn("FwReportsGroups", "IS_PREDEFINED");
   }

   @Override
   protected Criteria getDefaultCriteria(ClientRequestHandler requestHandler, ClientTableDBRequestHandler dbRequestHandler) throws BaseStatusCode {
      Criteria crit = new Criteria(Column.getColumn("FwReportsGroups", "CATEGORY_ID"), dbRequestHandler.getLong("CATEGORY_ID"), 0);
      return crit.and(new Criteria(Column.getColumn("FwReportsGroupsVsUsers", "USER_ID"), requestHandler.getUserID(), 0));
   }

   @Override
   public JSONArray customizeSearchResults(ClientRequestHandler requestHandler, BaseClientTableRequestHandler dbRequestHandler, JSONArray resultJsonArray) throws BaseStatusCode {
      JSONArray outputResult = new JSONArray();

      try {
         ADSResourceBundle adsResourceBundle = I18N.getInstance().getBundle(requestHandler.getUserID());
         String[] groupIDArr = new String[]{"GROUP_ID"};
         String[] reportIDArr = new String[]{"REPORT_ID"};
         SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsGroups"));
         Join join1 = new Join(Table.getTable("FwReportsGroups"), Table.getTable("FwReports"), groupIDArr, groupIDArr, 1);
         Join join2 = new Join(Table.getTable("FwReportsGroups"), Table.getTable("FwReportsGroupsVsUsers"), groupIDArr, groupIDArr, 1);
         Join join3 = new Join(Table.getTable("FwReports"), Table.getTable("FwReportsVsUsers"), reportIDArr, reportIDArr, 1);
         query.addJoin(join1);
         query.addJoin(join2);
         query.addJoin(join3);
         query.addSelectColumn(Column.getColumn(null, "*"));
         Criteria reportCrit = new Criteria(Column.getColumn("FwReportsVsUsers", "USER_ID"), requestHandler.getUserID(), 0);
         query.setCriteria(reportCrit);
         ReportsFactory reportsFactory = ReportsFactory.getInstance();
         ReportsQueryAdapter predefinedReportsFilterQueryAdapter = reportsFactory.predefinedReportsFilterQueryAdapter();
         if (predefinedReportsFilterQueryAdapter != null) {
            query = predefinedReportsFilterQueryAdapter.getModifiedQuery(query);
         }

         DataObject doo = DBHandler.getPersistenceObject().get(query);

         for (int i = 0; i < resultJsonArray.length(); i++) {
            JSONObject eachRow = resultJsonArray.getJSONObject(i);
            eachRow.put(
               "FwReportsGroups_DISPLAY_NAME", adsResourceBundle.getString(eachRow.optString("FwReportsGroups_DISPLAY_NAME", "FwReportsGroups_GROUP_NAME"))
            );
            Long groupID = eachRow.optLong("FwReportsGroups_GROUP_ID");
            if (groupID == 0L) {
               outputResult.put(eachRow);
            } else {
               int total = 0;
               int enabled = 0;
               Criteria groupcrit = new Criteria(Column.getColumn("FwReportsGroupsVsUsers", "GROUP_ID"), groupID, 0);
               groupcrit = groupcrit.and(new Criteria(Column.getColumn("FwReportsGroupsVsUsers", "USER_ID"), requestHandler.getUserID(), 0));
               Iterator userGroupIT = doo.getRows("FwReportsGroupsVsUsers", groupcrit);
               boolean isEnabled = true;
               if (userGroupIT.hasNext()) {
                  Row userGroupRow = (Row)userGroupIT.next();
                  isEnabled = (Boolean)userGroupRow.get("IS_ENABLED");
               }

               eachRow.put("FwReportsGroups_ENABLE_DISABLE_GROUP", isEnabled);
               if (!isEnabled) {
                  eachRow.put("disabledRow", true);
               }

               Criteria groupReport = new Criteria(Column.getColumn("FwReportsGroups", "GROUP_ID"), groupID, 0);
               Iterator it = doo.getRows("FwReports", groupReport);

               while (it.hasNext()) {
                  total++;
                  Row r = (Row)it.next();
                  Long reportID = (Long)r.get("REPORT_ID");
                  Criteria reportcrit = new Criteria(Column.getColumn("FwReportsVsUsers", "REPORT_ID"), reportID, 0);
                  Iterator reportIT = doo.getRows("FwReportsVsUsers", reportcrit);
                  if (reportIT.hasNext()) {
                     Row reportRow = (Row)reportIT.next();
                     boolean isreportEnabled = (Boolean)reportRow.get("IS_ENABLED");
                     if (!isreportEnabled) {
                        continue;
                     }
                  }

                  enabled++;
               }

               eachRow.put("FwReportsGroups_REPORTS_COUNT", String.valueOf(enabled).concat("/").concat(String.valueOf(total)));
               if (total > 0) {
                  outputResult.put(eachRow);
               }
            }
         }
      } catch (Exception var32) {
         LOGGER.log(Level.SEVERE, "Exception while getting customised results : ", (Throwable)var32);
      }

      return outputResult;
   }
}
