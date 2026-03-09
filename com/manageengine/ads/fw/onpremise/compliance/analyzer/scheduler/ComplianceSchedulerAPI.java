package com.manageengine.ads.fw.onpremise.compliance.analyzer.scheduler;

import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.compliance.analyzer.scheduler.ComplianceScheduleExecutor;
import com.manageengine.ads.fw.common.compliance.analyzer.scheduler.ComplianceSchedulerUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import com.manageengine.ads.fw.onpremise.compliance.analyzer.db.ComplianceDBUtil;
import java.util.HashSet;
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

   public void updateScheduleHistory(HttpServletRequest request, HttpServletResponse response) {
      ClientRequestHandler clientRequestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      responseBuilder.setResponse(BaseStatusCode.getBaseStatusCode(7428));
      clientRequestHandler.setContentType(ResponseType.APPLICATIONJSON);
      responseBuilder.setResponse(BaseStatusCode.getBaseStatusCode(9002));

      try {
         String paramString = clientRequestHandler.getRequestParameter("request");
         if (paramString != null) {
            JSONObject params = new JSONObject(paramString);
            boolean isSameProductStorage = params.optBoolean("IS_SAME_PRODUCT_STORAGE", true);
            Row complianceAnalyzerSchedulerRow = ComplianceDBUtil.getComplianceAnalyzerSchedulerRow(params.getString("SCHEDULE_NAME"));
            Long scheduleId = (Long)complianceAnalyzerSchedulerRow.get("SCHEDULE_ID");
            Long endTime = params.optLong("END_TIME", System.currentTimeMillis());
            Long startTime = params.optLong("START_TIME", System.currentTimeMillis());
            String status = params.optString("STATUS");
            String policyUniqueName = params.optString("POLICY_UNIQUE_NAME");
            if (!isSameProductStorage) {
               String schedulerClassName = (String)complianceAnalyzerSchedulerRow.get("SCHEDULE_CLASS");
               WhitelistedReflectionHandler schedulerClassHandler = new WhitelistedReflectionHandler();
               Class<?> implClass = schedulerClassHandler.forName(ComplianceScheduleExecutor.class.getName(), (HashSet<String>)null, schedulerClassName);
               ComplianceScheduleExecutor schedulerInterface = (ComplianceScheduleExecutor)implClass.getConstructor(Long.class).newInstance(scheduleId);
               String analysisResult = params.optString("ANALYSIS_RESULT");
               if (analysisResult != null && !analysisResult.isEmpty()) {
                  boolean throwException = schedulerInterface.setResults(new JSONObject(analysisResult));
                  status = throwException ? "FAILED" : "COMPLETED";
               }
            }

            if (status != null) {
               ComplianceSchedulerUtil.updateScheduleStatus(null, policyUniqueName, scheduleId, status, startTime, endTime);
            }

            responseBuilder.setResponse(BaseStatusCode.getBaseStatusCode(0));
         }

         clientRequestHandler.writeResponse(responseBuilder.getResponse());
      } catch (Exception var20) {
         LOGGER.log(Level.SEVERE, "Exception occurred in saveAnalysisScheduleHistory request", (Throwable)var20);
      }
   }
}
