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

public class ReportsManagementEmberTableModel extends ClientTableDBModel {
   private static final Logger LOGGER = Logger.getLogger(ReportsManagementEmberTableModel.class.getName());

   @Override
   public SelectQuery getDefaultSelectQuery() {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReportsCategories"));
      String[] categoryIDArr = new String[]{"CATEGORY_ID"};
      selectQuery.addJoin(new Join("FwReportsCategories", "FwReportsCategoriesVsUsers", categoryIDArr, categoryIDArr, 1));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsCategories", "CATEGORY_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsCategories", "MODULE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsCategories", "CATEGORY_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsCategories", "DISPLAY_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsCategories", "IS_VISIBLE"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsCategories", "ICON"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsCategoriesVsUsers", "USER_ID"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsCategoriesVsUsers", "IS_ENABLED"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsCategoriesVsUsers", "PRIORITY"));
      return selectQuery;
   }

   @Override
   protected SortColumn getDefaultSortColumn(ClientRequestHandler requestHandler, ClientTableDBRequestHandler dbRequestHandler) {
      return new SortColumn(Column.getColumn("FwReportsCategoriesVsUsers", "PRIORITY"), true);
   }

   @Override
   protected Column getKeyBasedSearchConditionColumn(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) {
      return Column.getColumn("FwReportsCategories", "IS_PREDEFINED");
   }

   @Override
   protected Criteria getDefaultCriteria(ClientRequestHandler requestHandler, ClientTableDBRequestHandler dbRequestHandler) throws BaseStatusCode {
      Criteria baseCri = new Criteria(Column.getColumn("FwReportsCategories", "MODULE_ID"), dbRequestHandler.getString("MODULE_ID"), 0);
      baseCri = baseCri.and(new Criteria(Column.getColumn("FwReportsCategories", "IS_VISIBLE"), Boolean.TRUE, 0));
      return baseCri.and(new Criteria(Column.getColumn("FwReportsCategoriesVsUsers", "USER_ID"), requestHandler.getUserID(), 0));
   }

   @Override
   public JSONArray customizeSearchResults(ClientRequestHandler requestHandler, BaseClientTableRequestHandler dbRequestHandler, JSONArray resultJsonArray) {
      try {
         ADSResourceBundle adsResourceBundle = I18N.getInstance().getBundle(requestHandler.getUserID());
         String reportCategoriesDisplayName = "FwReportsCategories_DISPLAY_NAME";
         String reportCategoriesCategoryName = "FwReportsCategories_CATEGORY_NAME";
         String reportCategoriesVSUsersIsEnable = "FwReportsCategoriesVsUsers_IS_ENABLED";
         String reportGroupCount = "FwReportsCategories_REPORT_GROUPS_COUNT";
         String reportCategoryID = "FwReportsCategories_CATEGORY_ID";
         String reportCategoriesIsEnabled = "FwReportsCategories_IS_ENABLED";
         String[] groupIDArr = new String[]{"GROUP_ID"};
         SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsGroups"));
         query.addJoin(new Join(Table.getTable("FwReportsGroups"), Table.getTable("FwReportsGroupsVsUsers"), groupIDArr, groupIDArr, 1));
         query.addJoin(new Join(Table.getTable("FwReportsGroups"), Table.getTable("FwReports"), groupIDArr, groupIDArr, 1));
         query.addSelectColumn(Column.getColumn(null, "*"));
         ReportsQueryAdapter predefinedReportsFilterQueryAdapter = ReportsFactory.getInstance().predefinedReportsFilterQueryAdapter();
         if (predefinedReportsFilterQueryAdapter != null) {
            query = predefinedReportsFilterQueryAdapter.getModifiedQuery(query);
         }

         DataObject reportGroupDO = DBHandler.getPersistenceObject().get(query);

         for (int i = 0; i < resultJsonArray.length(); i++) {
            JSONObject eachRow = resultJsonArray.getJSONObject(i);
            Long formatID = eachRow.optLong(reportCategoryID);
            if (formatID != 0L) {
               eachRow.put(
                  reportCategoriesDisplayName, adsResourceBundle.getString(eachRow.optString(reportCategoriesDisplayName, reportCategoriesCategoryName))
               );
               eachRow.put(reportCategoriesIsEnabled, eachRow.optString(reportCategoriesVSUsersIsEnable));
               if (eachRow.has(reportCategoriesVSUsersIsEnable) && eachRow.optString(reportCategoriesVSUsersIsEnable).equalsIgnoreCase("false")) {
                  eachRow.put("disabledRow", true);
               }

               int total = 0;
               int enabled = 0;
               Criteria categoryCri = new Criteria(Column.getColumn("FwReportsGroups", "CATEGORY_ID"), formatID, 0);
               Criteria userDisabledGroupCriteria = new Criteria(Column.getColumn("FwReportsGroupsVsUsers", "USER_ID"), requestHandler.getUserID(), 0);
               userDisabledGroupCriteria = userDisabledGroupCriteria.and(
                  new Criteria(Column.getColumn("FwReportsGroupsVsUsers", "IS_ENABLED"), Boolean.FALSE, 0)
               );
               Iterator it = reportGroupDO.getRows("FwReportsGroups", categoryCri);

               while (it.hasNext()) {
                  total++;
                  Row r = (Row)it.next();
                  Long groupID = (Long)r.get("GROUP_ID");
                  Criteria groupcrit = new Criteria(Column.getColumn("FwReportsGroupsVsUsers", "GROUP_ID"), groupID, 0);
                  groupcrit = userDisabledGroupCriteria.and(groupcrit);
                  Iterator userGroupIT = reportGroupDO.getRows("FwReportsGroupsVsUsers", groupcrit);
                  if (!userGroupIT.hasNext()) {
                     enabled++;
                  }
               }

               eachRow.put(reportGroupCount, String.valueOf(enabled).concat("/").concat(String.valueOf(total)));
            }
         }
      } catch (Exception var27) {
         LOGGER.log(Level.SEVERE, "Exception while getting customised results : ", (Throwable)var27);
      }

      return resultJsonArray;
   }
}
