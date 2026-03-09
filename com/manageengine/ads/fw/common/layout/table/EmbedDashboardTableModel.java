package com.manageengine.ads.fw.common.layout.table;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDataAdapter;
import com.manageengine.ads.fw.common.table.model.ClientTableDBModel;
import com.manageengine.ads.fw.common.table.request.handler.BaseClientTableRequestHandler;
import com.manageengine.ads.fw.common.table.request.handler.ClientTableDBRequestHandler;
import com.manageengine.ads.fw.common.user.UserHandler;
import org.json.JSONArray;
import org.json.JSONObject;

public class EmbedDashboardTableModel extends ClientTableDBModel {
   private String tableName;

   @Override
   public void preAction(ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ResponseBuilder responseBuilder) throws BaseStatusCode {
      String reqString = requestHandler.getRequestParameter("request");
      JSONObject request = new JSONObject(reqString);
      this.tableName = request.getString("TABLE_NAME").equals("EmbedDashboardManageLinks") ? "ADSEmbedDashboardDetails" : "ADSEmbedWidgetDetails";
   }

   @Override
   public SelectQuery getDefaultSelectQuery() {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable(this.tableName));
      Join dbjoin = new Join(this.tableName, "ADSLayoutTabs", new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 1);
      selectQuery.addJoin(dbjoin);
      selectQuery.addSelectColumn(Column.getColumn(this.tableName, "UNIQUE_ID"));
      selectQuery.addSelectColumn(Column.getColumn(this.tableName, "LINK_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLayoutTabs", "TAB_NAME"));
      selectQuery.addSelectColumn(Column.getColumn(this.tableName, "TIME_RANGE"));
      selectQuery.addSelectColumn(Column.getColumn(this.tableName, "EXPIRY_ON"));
      selectQuery.addSelectColumn(Column.getColumn(this.tableName, "CREATED_ON"));
      selectQuery.addSelectColumn(Column.getColumn(this.tableName, "ACCESS_TOKEN"));
      selectQuery.addSelectColumn(Column.getColumn(this.tableName, "REFRESH_INTERVAL"));
      selectQuery.addSelectColumn(Column.getColumn(this.tableName, "EXPIRY_VALUE"));
      selectQuery.addSelectColumn(Column.getColumn(this.tableName, "EXPIRY_UNIT"));
      if (this.tableName.equals("ADSEmbedWidgetDetails")) {
         Join dbjoinContainerId = new Join(this.tableName, "ADSLayoutContainers", new String[]{"CONTAINER_ID"}, new String[]{"CONTAINER_ID"}, 1);
         selectQuery.addJoin(dbjoinContainerId);
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutContainers", "CONTAINER_NAME"));
      }

      return selectQuery;
   }

   @Override
   protected Criteria getDefaultCriteria(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      return new Criteria(Column.getColumn(this.tableName, "USER_ID"), UserHandler.getUserId(), 0);
   }

   @Override
   protected SortColumn getDefaultSortColumn(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tablerequestHandler) throws BaseStatusCode {
      return new SortColumn(Column.getColumn(this.tableName, "LINK_NAME"), true);
   }

   @Override
   public JSONArray postProcessResult(
      ClientRequestHandler requestHandler,
      BaseClientTableRequestHandler tableRequestHandler,
      ClientTableDataAdapter tableDataAdapter,
      ResponseBuilder responseBuilder,
      JSONArray resultJSONArray
   ) {
      String context = null;
      if (resultJSONArray == null) {
         return null;
      } else {
         if (requestHandler.getRequest().getHeader("ReverseProxy") != null && requestHandler.getRequest().getHeader("ProductContext") != null) {
            context = requestHandler.getRequest().getHeader("ProductContext");
         }

         for (int i = 0; i < resultJSONArray.length(); i++) {
            JSONObject row = resultJSONArray.getJSONObject(i);
            JSONObject embedInfo = new JSONObject();
            String embedName = this.tableName.equals("ADSEmbedWidgetDetails")
               ? row.getString("ADSLayoutContainers_CONTAINER_NAME")
               : row.getString("ADSLayoutTabs_TAB_NAME");
            embedInfo.put("EMBED_NAME", embedName);
            embedInfo.put("UNIQUE_ID", row.get(this.tableName + "_" + "UNIQUE_ID"));
            embedInfo.put("LINK_NAME", row.get(this.tableName + "_" + "LINK_NAME"));
            embedInfo.put("REFRESH_INTERVAL", row.get(this.tableName + "_" + "REFRESH_INTERVAL"));
            embedInfo.put("TIME_VALUE", row.optString(this.tableName + "_" + "TIME_VALUE"));
            embedInfo.put("EXPIRY_UNIT", row.get(this.tableName + "_" + "EXPIRY_UNIT"));
            embedInfo.put("EXPIRY_VALUE", row.get(this.tableName + "_" + "EXPIRY_VALUE"));
            embedInfo.put("ADDITIONAL_PARAMS", row.optString(this.tableName + "_" + "ADDITIONAL_PARAMS"));
            embedInfo.put("ACCESS_TOKEN", row.optString(this.tableName + "_" + "ACCESS_TOKEN"));
            if (context != null) {
               embedInfo.put("CONTEXT", context);
            }

            row.put("EMBED_INFO", embedInfo);
            resultJSONArray.put(i, row);
         }

         return resultJSONArray;
      }
   }
}
