package com.manageengine.ads.fw.common.compliance.reporter.data;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceHandler;
import com.manageengine.ads.fw.common.compliance.reporter.util.ComplianceUtils;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.layout.ComponentDataProvider;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class CommonComplianceDataProvider implements ComponentDataProvider {
   JSONObject dataReceived;
   private static final Logger LOGGER = Logger.getLogger(CommonComplianceDataProvider.class.getName());

   @Override
   public boolean isDataAvailable() {
      return this.dataReceived != null && this.dataReceived.length() > 0;
   }

   @Override
   public JSONObject getDataModel(HttpServletRequest httpServletRequest, JSONObject parameter) {
      try {
         if (parameter != null && parameter.length() > 0) {
            if (parameter.has("componentId")) {
               TimeZone timeZone = TimeZone.getTimeZone(parameter.get("TIME_ZONE").toString());
               JSONObject userPersonalizeDetails = PersonalizeUtil.getDateTimeFormat(
                  parameter.getLong("userId"), httpServletRequest, parameter.get("TIME_ZONE").toString()
               );

               try {
                  timeZone = (TimeZone)userPersonalizeDetails.get("TIME_ZONE_VALUE");
               } catch (JSONException var11) {
                  LOGGER.log(Level.SEVERE, "Exception in getting timezone", (Throwable)var11);
               }

               Long componentId = parameter.getLong("componentId");
               Long productID = parameter.optLong("PRODUCT_ID", 0L);
               if (productID == 0L) {
                  Criteria criteria = new Criteria(Column.getColumn("ComplianceReportGroup", "COMPONENT_ID"), componentId, 0);
                  productID = ComplianceUtils.getProductId(criteria, false).get(0);
               }

               if (productID == null || productID == 0L) {
                  return null;
               }

               parameter.put("PRODUCT_ID", productID);
               parameter.put("GROUP_ID", componentId);
               parameter.put("COMPONENT_ID", componentId);
               parameter.put("IS_GRAPH_FORMAT_REQUIRED", true);
               parameter.put("TIME_ZONE", timeZone.getID());
               parameter.put("UNIQUE_ID", httpServletRequest.getSession().getId());
               JSONArray reportList = ComplianceUtils.getReportList(
                  new Criteria(Column.getColumn("ComplianceReportGroup", "COMPONENT_ID"), componentId, 0), I18NUtil.getLocale(httpServletRequest)
               );
               if (reportList == null || reportList.length() <= 0) {
                  return null;
               }

               parameter.put("REPORT_LIST", reportList);

               try {
                  this.dataReceived = ComplianceHandler.getReportGroupOverviewData(
                     parameter.getLong("userId"), parameter, I18NUtil.getLocale(httpServletRequest)
                  );
               } catch (BaseStatusCode var9) {
                  this.dataReceived = new JSONObject();
                  this.dataReceived.put("responseType", "JSON");
                  this.dataReceived.put("status", var9.getDisplayText());
               } catch (Exception var10) {
                  this.dataReceived = new JSONObject();
                  this.dataReceived.put("responseType", "JSON");
                  this.dataReceived.put("status", var10.getMessage());
               }
            }

            return this.dataReceived;
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception in getting dataModel", (Throwable)var12);
      }

      return null;
   }
}
