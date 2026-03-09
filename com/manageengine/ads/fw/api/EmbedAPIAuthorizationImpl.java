package com.manageengine.ads.fw.api;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class EmbedAPIAuthorizationImpl implements RestAPIAuthorization {
   @Override
   public boolean isAuthorized(HttpServletRequest request) throws Exception {
      String accessToken = request.getParameter("accessToken");
      String tableName = "ADSEmbedDashboardDetails";
      Long uniqueId = 0L;
      JSONObject params = null;
      if (request.getParameterMap().containsKey("UNIQUE_ID")) {
         uniqueId = Long.parseLong(request.getParameter("UNIQUE_ID"));
      }

      if (request.getParameterMap().containsKey("params")) {
         params = new JSONObject(request.getParameter("params"));
      }

      if (accessToken != null) {
         Criteria dashboardCriteria = new Criteria(Column.getColumn("ADSEmbedDashboardDetails", "ACCESS_TOKEN"), accessToken, 0);
         if (uniqueId != 0L) {
            dashboardCriteria = dashboardCriteria.and(new Criteria(Column.getColumn("ADSEmbedDashboardDetails", "UNIQUE_ID"), uniqueId, 0));
         }

         if (params != null) {
            dashboardCriteria = dashboardCriteria.and(new Criteria(Column.getColumn("ADSEmbedDashboardDetails", "TAB_ID"), params.optLong("tabId", 0L), 0));
            dashboardCriteria = dashboardCriteria.and(
               new Criteria(Column.getColumn("ADSEmbedDashboardDetails", "DOMAIN_NAME"), params.optString("domainName"), 0)
            );
         }

         Row dashboardRow = DBUtil.getRowFromTable("ADSEmbedDashboardDetails", dashboardCriteria);
         if (dashboardRow == null) {
            Criteria widgetCriteria = new Criteria(Column.getColumn("ADSEmbedWidgetDetails", "ACCESS_TOKEN"), accessToken, 0);
            if (uniqueId != 0L) {
               widgetCriteria = widgetCriteria.and(new Criteria(Column.getColumn("ADSEmbedWidgetDetails", "UNIQUE_ID"), uniqueId, 0));
            }

            if (params != null) {
               widgetCriteria = widgetCriteria.and(
                  new Criteria(Column.getColumn("ADSEmbedWidgetDetails", "CONTAINER_ID"), params.optLong("containerId", 0L), 0)
               );
               widgetCriteria = widgetCriteria.and(new Criteria(Column.getColumn("ADSEmbedWidgetDetails", "TAB_ID"), params.optLong("tabId", 0L), 0));
               widgetCriteria = widgetCriteria.and(new Criteria(Column.getColumn("ADSEmbedWidgetDetails", "DOMAIN_NAME"), params.optString("domainName"), 0));
            }

            Row widgetRow = DBUtil.getRowFromTable("ADSEmbedWidgetDetails", widgetCriteria);
            tableName = "ADSEmbedWidgetDetails";
            if (widgetRow == null) {
               throw new Exception("00000018");
            }
         }

         if (request.getParameterMap().containsKey("refreshInterval")) {
            long refreshInterval = Long.parseLong(request.getParameter("refreshInterval"));
            Criteria criteria = new Criteria(Column.getColumn(tableName, "ACCESS_TOKEN"), accessToken, 0);
            Row row = DBUtil.getRowFromTable(tableName, criteria);
            if (row != null) {
               Long refreshTime = (Long)row.get("REFRESH_INTERVAL");
               if (refreshTime != refreshInterval) {
                  throw new Exception("00000019");
               }
            }
         }

         return true;
      } else {
         throw new Exception("00000018");
      }
   }

   @Override
   public void cleanupTask(HttpServletRequest request, HttpServletResponse response) {
   }
}
