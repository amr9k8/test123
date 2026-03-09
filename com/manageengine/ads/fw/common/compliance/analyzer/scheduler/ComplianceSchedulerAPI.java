package com.manageengine.ads.fw.common.compliance.analyzer.scheduler;

import com.adventnet.persistence.DataAccessException;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import java.util.HashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class ComplianceSchedulerAPI {
   private static volatile ComplianceSchedulerAPI instance = null;
   private static final Logger LOGGER = Logger.getLogger(ComplianceSchedulerAPI.class.getName());

   public static ComplianceSchedulerAPI getInstance() {
      if (instance == null) {
         synchronized (ComplianceSchedulerAPI.class) {
            if (instance == null) {
               instance = new ComplianceSchedulerAPI();
            }
         }
      }

      return instance;
   }

   public void getScheduleStatus(HttpServletRequest request, HttpServletResponse response) throws InstantiationException, IllegalAccessException, DataAccessException {
      try {
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         ResponseBuilder responseBuilder = new ResponseBuilder();
         ADSResourceBundle resourceBundle = I18N.getInstance().getBundle(requestHandler.getLocale());
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
         requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         Long compliancePolicyId = Long.parseLong(requestHandler.getRequestParameter("POLICY_ID"));
         boolean isCustomCompliance = false;
         HashMap scheduleDetails = ComplianceSchedulerUtil.getScheduleDetails(compliancePolicyId.longValue(), isCustomCompliance);
         responseBuilder.addKeyPair("SCHEDULE_STATUS", scheduleDetails.get("SCHEDULE_STATUS"));
         responseBuilder.addKeyPair("POLICY_ID", compliancePolicyId);
         requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception in fetching compliance schedules history", (Throwable)var9);
      }
   }

   public void runAnalysis(HttpServletRequest request, HttpServletResponse response) throws InstantiationException, IllegalAccessException, DataAccessException {
      this.initiateAnalysisSchedules(request, response);
   }

   public void initiateAnalysisSchedules(HttpServletRequest request, HttpServletResponse response) throws InstantiationException, IllegalAccessException, DataAccessException {
      try {
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         ResponseBuilder responseBuilder = new ResponseBuilder();
         if (!ComplianceHandler.handleDemoMode(null, "RUN_COMPLIANCE_ANALYSIS", responseBuilder)) {
            ComplianceHandler.trackModuleUsage(requestHandler);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
            requestHandler.setContentType(ResponseType.APPLICATIONJSON);
            Long compliancePolicyId = Long.parseLong(requestHandler.getRequestParameter("POLICY_ID"));
            boolean isCustomCompliance = false;
            ComplianceSchedulerUtil.initiateAnalysisSchedules(compliancePolicyId, isCustomCompliance, null);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
            requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         }

         requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      } catch (BaseStatusCode var7) {
         LOGGER.log(Level.SEVERE, "Exception in starting compliance schedules : Access Denied", (Throwable)var7);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception in starting compliance schedules", (Throwable)var8);
      }
   }

   public void saveAnalysisSchedule(HttpServletRequest request, HttpServletResponse response) {
      ClientRequestHandler clientRequestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      clientRequestHandler.setContentType(ResponseType.APPLICATIONJSON);
      responseBuilder.setResponse(BaseStatusCode.getBaseStatusCode(9002));
      JSONObject params = new JSONObject(clientRequestHandler.getRequestParameter("params")).getJSONObject("SCHEDULE_REQUEST_PARAMS");

      try {
         Long scheduleId = (Long)ComplianceHandler.getAnalyzerScheduleDetails(params.getLong("POLICY_ID")).get("SCHEDULE_ID");
         ObjectFactory.getInstance().getScheduler().updateCalenderRepetitiveSchedule(scheduleId, params);
         responseBuilder.addKeyPair(
            "NEXT_SCHEDULE_TIME",
            CommonUtil.millisecondsToDate(
               Long.parseLong(ComplianceHandler.getAnalyzerScheduleDetails(params.getLong("POLICY_ID")).get("NEXT_SCHEDULE_TIME").toString()),
               PersonalizeUtil.getDateTimeFormat(clientRequestHandler.getUserID(), request).optString("DATE_TIME_FORMAT", "yyyy-MM-dd HH:mm:ss"),
               clientRequestHandler.getTimeZone()
            )
         );
         responseBuilder.setResponse(BaseStatusCode.getBaseStatusCode(0));
         clientRequestHandler.writeResponse(responseBuilder.getResponse());
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred in saveAnalysisSchedule request", (Throwable)var7);
      }
   }
}
