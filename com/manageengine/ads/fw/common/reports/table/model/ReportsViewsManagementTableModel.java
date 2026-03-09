package com.manageengine.ads.fw.common.reports.table.model;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.reports.adapter.ReportsViewsAdapter;
import com.manageengine.ads.fw.common.reports.util.ReportsFactory;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.model.ClientTableDBModel;
import com.manageengine.ads.fw.common.table.request.handler.BaseClientTableRequestHandler;
import com.manageengine.ads.fw.common.table.request.handler.ClientTableDBRequestHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ReportsViewsManagementTableModel extends ClientTableDBModel {
   private static final Logger LOGGER = Logger.getLogger(ReportsViewsManagementTableModel.class.getName());

   @Override
   public SelectQuery getDefaultSelectQuery() {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwReportsViews"));
      selectQuery.addSortColumn(new SortColumn(Column.getColumn("FwReportsViews", "PRIORITY"), true));
      return selectQuery;
   }

   @Override
   protected Criteria getDefaultCriteria(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      long reportId = new JSONObject(requestHandler.getRequestParameter("request")).optLong("REPORT_ID");
      return new Criteria(Column.getColumn("FwReportsViews", "REPORT_ID"), reportId, 0);
   }

   @Override
   public JSONArray customizeSearchResults(ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, JSONArray resultJsonArray) throws BaseStatusCode {
      try {
         ReportsViewsAdapter reportsViewsAdapter = ReportsFactory.getInstance().getReportsViewsAdapter();
         if (reportsViewsAdapter != null) {
            resultJsonArray = reportsViewsAdapter.manageReportsViewsPostProcess(resultJsonArray);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error occurred while getting adapter class", (Throwable)var5);
      }

      return resultJsonArray;
   }
}
