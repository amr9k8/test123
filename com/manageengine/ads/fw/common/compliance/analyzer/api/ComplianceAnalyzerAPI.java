package com.manageengine.ads.fw.common.compliance.analyzer.api;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.compliance.analyzer.ComplianceAnalyzerHandler;
import com.manageengine.ads.fw.common.compliance.analyzer.constants.ComplianceAnalyzerConstants;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceData;
import com.manageengine.ads.fw.common.compliance.analyzer.db.ComplianceDBUtil;
import com.manageengine.ads.fw.common.compliance.analyzer.scheduler.ComplianceSchedulerUtil;
import com.manageengine.ads.fw.common.compliance.common.ComplianceUtil;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import java.io.IOException;
import java.util.HashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class ComplianceAnalyzerAPI {
   private static final Logger LOGGER = Logger.getLogger(ComplianceAnalyzerAPI.class.getName());
   private static volatile ComplianceAnalyzerAPI instance = null;

   private ComplianceAnalyzerAPI() {
   }

   public static ComplianceAnalyzerAPI getInstance() {
      if (instance == null) {
         synchronized (ComplianceAnalyzerAPI.class) {
            if (instance == null) {
               instance = new ComplianceAnalyzerAPI();
            }
         }
      }

      return instance;
   }

   public static void getRuleAnalysisResults(HttpServletRequest request, HttpServletResponse response) {
      try {
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         ResponseBuilder responseBuilder = new ResponseBuilder();
         ADSResourceBundle resourceBundle = I18N.getInstance().getBundle(requestHandler.getLocale());
         Long complianceId = Long.parseLong(requestHandler.getRequestParameter("POLICY_ID"));
         if (ComplianceHandler.isSecurityPostureRestricted(null)) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
            responseBuilder.addKeyPair("CUSTOM_ERROR_MSG", resourceBundle.getString("ads.compliance.custom_error.restart_product"));
         } else if (!ComplianceUtil.isSecurityPosture(complianceId) && !ComplianceUtil.isAnalysisSupported(null, null, requestHandler.getUserID(), request)) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
         } else {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
            requestHandler.setContentType(ResponseType.APPLICATIONJSON);
            ComplianceHandler.trackModuleUsage(requestHandler);
            boolean isCustomCompliance = !Boolean.parseBoolean(requestHandler.getRequestParameter("IS_PREDEFINED"));
            String selectedSourceFilter = requestHandler.getRequestParameter("SOURCE_ID");
            ComplianceData complianceData = new ComplianceData(complianceId, isCustomCompliance);
            DataObject dataObject = complianceData.getDataObject();
            Row complianceRow = dataObject.getFirstRow("CompliancePolicy");
            boolean isSecurityPosture = (Boolean)complianceRow.get("IS_SECURITY_POSTURE");
            JSONArray jsonArray = new JSONArray();
            if (selectedSourceFilter != null && isSecurityPosture) {
               jsonArray.put(selectedSourceFilter);
            }

            complianceData.setSelectedSourceFilter(jsonArray);
            Row layoutRow = dataObject.getFirstRow("ADSLayout");
            responseBuilder.addKeyPair("POLICY_ID", complianceId.toString());
            responseBuilder.addKeyPair("LAYOUT_ID", String.valueOf(layoutRow.get("LAYOUT_ID")));
            responseBuilder.addKeyPair("DESCRIPTION", resourceBundle.getString((String)layoutRow.get("DESCRIPTION")));
            String layoutName = layoutRow.get("LAYOUT_NAME").toString();
            responseBuilder.addKeyPair("NAME", resourceBundle.getString(layoutName));
            responseBuilder.addKeyPair("DISCLAIMER_NAME", resourceBundle.getString(layoutName + ".disclaimer_name"));
            responseBuilder.addKeyPair("IS_PREDEFINED", true);
            HashMap scheduleDetails = ComplianceSchedulerUtil.getScheduleDetails(complianceId, dataObject);
            responseBuilder.addKeyPair("IS_ANALYSIS_RUNNING", false);
            responseBuilder.addKeyPair("SCHEDULE_STATUS", scheduleDetails.get("SCHEDULE_STATUS"));
            if (scheduleDetails.get("SCHEDULE_STATUS").equals("RUNNING")) {
               responseBuilder.addKeyPair("IS_ANALYSIS_RUNNING", true);
            }

            if (scheduleDetails.containsKey(ComplianceAnalyzerConstants.RequestConstants.LAST_EXECUTED_TIME)) {
               responseBuilder.addKeyPair(
                  "LAST_ANALYSED_TIME",
                  CommonUtil.millisecondsToDate(
                     Long.parseLong(scheduleDetails.get(ComplianceAnalyzerConstants.RequestConstants.LAST_EXECUTED_TIME).toString()),
                     PersonalizeUtil.getDateTimeFormat(requestHandler.getUserID(), request).optString("TIME_FORMAT", "yyyy-MM-dd HH:mm:ss"),
                     requestHandler.getTimeZone()
                  )
               );
            }

            JSONObject exportParams = new JSONObject();
            exportParams.put("EXPORT_MODES", ComplianceHandler.getExportModes(true));
            responseBuilder.addKeyPair("EXPORT", exportParams);
            JSONArray actResults = ComplianceAnalyzerHandler.getComplianceAnalyzerActResults(complianceData, responseBuilder, resourceBundle, true, true, false);
            if (ComplianceUtil.isSecurityPosture(complianceId)) {
               JSONObject sourceJSON = complianceData.getSelectedSourceDataForClient();
               if (!responseBuilder.hasKey("deviceNotAvailable") && !responseBuilder.hasKey("componentNotAvailable")) {
                  responseBuilder.addKeyPair("SOURCE", sourceJSON);
               }

               Criteria sourceCriteria = new Criteria(Column.getColumn("CompliancePolicy", "POLICY_ID"), complianceId, 0);
               responseBuilder.addKeyPair(
                  "IS_SOURCE_CONFIGURED", ComplianceDBUtil.isSourceConfigured(ComplianceDBUtil.isSourceConfiguredDataObject(sourceCriteria), null)
               );
            }

            responseBuilder.addKeyPair("ACT_LIST", actResults);
            JSONObject scheduleDetailsJson = ComplianceHandler.getAnalyzerScheduleDetails(complianceId);
            scheduleDetailsJson.put(
               "NEXT_SCHEDULE_TIME",
               CommonUtil.millisecondsToDate(
                  Long.parseLong(scheduleDetailsJson.get("NEXT_SCHEDULE_TIME").toString()),
                  PersonalizeUtil.getDateTimeFormat(requestHandler.getUserID(), request).optString("TIME_FORMAT", "yyyy-MM-dd HH:mm:ss"),
                  requestHandler.getTimeZone()
               )
            );
            responseBuilder.addKeyPair("SCHEDULE_ANALYZER_DETAILS", scheduleDetailsJson);
            responseBuilder.addKeyPair("IS_ANALYSIS_SUPPORTED", complianceRow.get("IS_ANALYSIS_SUPPORTED"));
            responseBuilder.addKeyPair("IS_SECURITY_POSTURE", complianceRow.get("IS_SECURITY_POSTURE"));
         }

         requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      } catch (Exception var20) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting rule results", (Throwable)var20);
      }
   }

   public static void enableDisableGapAnalysisAddOn(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      String isEnable = requestHandler.getRequestParameter("IS_ENABLE");
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      if (ComplianceHandler.isOperationAuthorized(isEnable, "enableDisableGapAnalysisAddOn", responseBuilder, requestHandler.getUserID())) {
         CommonUtil.setProductParamValue("COMPLIANCE_GAP_ANALYSIS_ADD_ON", isEnable);
         JSONArray complianceDetails = ComplianceHandler.getCompliancePolicies(requestHandler.getUserID(), true, false, false);
         JSONArray failedPolicies = new JSONArray();

         for (int i = 0; i < complianceDetails.length(); i++) {
            JSONObject complianceObject = complianceDetails.getJSONObject(i);
            if (complianceObject.getBoolean("IS_ANALYSIS_SUPPORTED") && !complianceObject.getBoolean("IS_SECURITY_POSTURE")) {
               Long scheduleId = (Long)DBUtil.getColumnValue(
                  "FWComplianceAnalysisScheduleConfiguration",
                  "SCHEDULE_ID",
                  new Criteria(
                     Column.getColumn("FWComplianceAnalysisScheduleConfiguration", "COMPLIANCE_POLICY_ID"), complianceObject.optString("POLICY_ID"), 0
                  )
               );
               ObjectFactory.getInstance().getScheduler().enableOrDisableSchedule(new JSONArray().put(scheduleId), Boolean.parseBoolean(isEnable));
               if (!Boolean.parseBoolean(isEnable)) {
                  complianceObject.put("IS_ANALYSIS_SUPPORTED", false);
               } else if (complianceObject.getBoolean("IS_SOURCE_CONFIGURED")) {
                  Long policyId = complianceObject.getLong("POLICY_ID");

                  try {
                     ComplianceSchedulerUtil.initiateAnalysisSchedules(policyId, false, null);
                     complianceObject.put("IS_ANALYSIS_RUNNING", true);
                  } catch (Exception var13) {
                     failedPolicies.put(policyId);
                     LOGGER.log(
                        Level.SEVERE,
                        String.format("Exception occurred while initiating analysis for %s", complianceObject.getString("LAYOUT_NAME")),
                        (Throwable)var13
                     );
                  }
               }
            }
         }

         if (!failedPolicies.isEmpty()) {
            responseBuilder.addKeyPair("FAILED_RUN_ANALYSIS_POLICIES", failedPolicies);
         }

         responseBuilder.addKeyPair("COMPLIANCE_DETAILS", complianceDetails);
      }

      try {
         requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      } catch (IOException var12) {
         LOGGER.log(Level.SEVERE, "Exception occurred while writing response", (Throwable)var12);
      }
   }
}
