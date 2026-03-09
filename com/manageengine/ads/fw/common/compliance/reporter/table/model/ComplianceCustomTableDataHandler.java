package com.manageengine.ads.fw.common.compliance.reporter.table.model;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.compliance.reporter.constants.ComplianceConstants;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceCriteriaHandler;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.table.model.ClientTableModel;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ComplianceCustomTableDataHandler extends ClientTableModel {
   private static final Logger LOGGER = Logger.getLogger(ComplianceCustomTableDataHandler.class.getName());

   @Override
   public void execute(ClientRequestHandler requestHandler, JSONObject reqJsonObject, ResponseBuilder responseBuilder) throws IOException {
      try {
         if (!reqJsonObject.isNull("REPORT_ID")) {
            String timeZone = requestHandler.getTimeZone().getID();
            if (reqJsonObject.has("TIME_ZONE_STRING")) {
               timeZone = reqJsonObject.getString("TIME_ZONE_STRING");
            }

            reqJsonObject.put("TIME_ZONE", timeZone);
            reqJsonObject.put("USER_ID", requestHandler.getUserID());
            reqJsonObject.put("UNIQUE_ID", requestHandler.getRequest().getSession().getId());
            JSONObject response = ComplianceHandler.getReportData(reqJsonObject, requestHandler.getLocale());
            if (response.has("ROWS")) {
               responseBuilder.setResponse(response.optJSONArray("ROWS"));
            } else if (response.has("IS_ON_DEMAND_REPORT_GENERATED")) {
               JSONObject responseStatusObject = new JSONObject();
               ComplianceConstants.OnDemandReportStatus onDemandReportStatus = ComplianceConstants.OnDemandReportStatus.NOT_STARTED;
               if (response.has("REPORT_STATUS")) {
                  String reportStatus = response.optString("REPORT_STATUS", null);
                  onDemandReportStatus = ComplianceConstants.OnDemandReportStatus.getOnDemandReportStatus(reportStatus);
               }

               if (onDemandReportStatus.equals(ComplianceConstants.OnDemandReportStatus.RUNNING)
                  || onDemandReportStatus.equals(ComplianceConstants.OnDemandReportStatus.STARTED)) {
                  responseStatusObject.put("CHECK_FOR_COMPLETION", true);
                  responseStatusObject.put("CHECK_INTERVAL", 5000);
               } else if (onDemandReportStatus.equals(ComplianceConstants.OnDemandReportStatus.NOT_STARTED)
                  || onDemandReportStatus.equals(ComplianceConstants.OnDemandReportStatus.FAILED)
                  || onDemandReportStatus.equals(ComplianceConstants.OnDemandReportStatus.COMPLETED)) {
                  responseStatusObject.put("CHECK_FOR_COMPLETION", false);
                  responseStatusObject.put("IS_ON_DEMAND_REPORT_GENERATED", response.getBoolean("IS_ON_DEMAND_REPORT_GENERATED"));
               }

               responseStatusObject.put("STATUS_MESSAGE", onDemandReportStatus.getMessageString());
               responseStatusObject.put("IS_ON_DEMAND_REPORT", true);
               responseBuilder.setStatus(responseStatusObject);
            }

            if (!responseBuilder.getResponseJson().has("CUSTOM_STATUS") && response.has("IS_ON_DEMAND_REPORT_GENERATED")) {
               JSONObject responseStatusObjectx = new JSONObject();
               responseStatusObjectx.put("IS_ON_DEMAND_REPORT", true);
               responseStatusObjectx.put("IS_ON_DEMAND_REPORT_GENERATED", response.get("IS_ON_DEMAND_REPORT_GENERATED"));
               responseBuilder.setStatus(responseStatusObjectx);
            }

            responseBuilder.addKeyPair("ADDITIONAL_DETAILS", response.optJSONObject("ADDITIONAL_DETAILS"));
            responseBuilder.setTotalCount(response.optLong("COUNT", 0L));
            if (response.has("deviceNotAvailable")) {
               JSONObject customStatus = new JSONObject();
               customStatus.put("deviceNotAvailable", response.get("deviceNotAvailable"));
               responseBuilder.setStatus(customStatus);
            }

            return;
         }

         if (!reqJsonObject.isNull("CRITERIA_COMPONENT_ID") && !reqJsonObject.isNull("COMPONENT_ID")) {
            JSONObject responsex = ComplianceCriteriaHandler.getInstance().getAdditionalCriteria(reqJsonObject);
            responseBuilder.setResponse(responsex.optJSONArray("ROWS"));
            responseBuilder.setTotalCount(responsex.getLong("COUNT"));
            return;
         }

         throw BaseStatusCode.getBaseStatusCode(7427);
      } catch (BaseStatusCode var9) {
         LOGGER.log(Level.SEVERE, "Exception in ComplianceCustomTableDataHandler", (Throwable)var9);
         responseBuilder.setStatus(var9);
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception in ComplianceCustomTableDataHandler", (Throwable)var10);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }
   }
}
