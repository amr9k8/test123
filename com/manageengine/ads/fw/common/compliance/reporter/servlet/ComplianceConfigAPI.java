package com.manageengine.ads.fw.common.compliance.reporter.servlet;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.compliance.reporter.ComplianceManager;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceCriteriaHandler;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceHandler;
import com.manageengine.ads.fw.common.compliance.reporter.util.ComplianceUtils;
import com.manageengine.ads.fw.common.customcomponent.CustomComponentsHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ComplianceConfigAPI {
   private static final Logger LOGGER = Logger.getLogger(ComplianceConfigAPI.class.getName());
   private static volatile ComplianceConfigAPI instance = null;

   private ComplianceConfigAPI() {
   }

   public static ComplianceConfigAPI getInstance() {
      if (instance == null) {
         synchronized (ComplianceConfigAPI.class) {
            if (instance == null) {
               instance = new ComplianceConfigAPI();
            }
         }
      }

      return instance;
   }

   public String getLeftPaneDetails(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         String operation = requestHandler.getRequestParameter("mTCall");
         boolean excludeSecurityPosture = "true".equals(requestHandler.getRequestParameter("excludeSecurityPosture"));
         if (!ComplianceHandler.handleDemoMode(null, operation, responseBuilder)) {
            JSONArray complianceDetails = ComplianceHandler.getCompliancePolicies(
               requestHandler.getUserID(),
               true,
               excludeSecurityPosture || !ComplianceHandler.isOperationAuthorized(null, "VIEW_RISK_POSTURE", null, requestHandler.getUserID()),
               false
            );
            JSONObject gapAnalysisDetails = ComplianceHandler.getGapAnalysisDetails();
            boolean isAddOnEnabled = gapAnalysisDetails.getBoolean("ADD_ON_ENABLED");
            boolean isGapAnalysisRestricted = !ComplianceHandler.isOperationAuthorized(request, "VIEW_GAP_ANALYSIS", null, requestHandler.getUserID());
            boolean isSourceConfiguredAnalysisCompliance = false;

            for (int i = 0; i < complianceDetails.length(); i++) {
               JSONObject complianceObject = complianceDetails.getJSONObject(i);
               if (complianceObject.getBoolean("IS_ANALYSIS_SUPPORTED") && !complianceObject.getBoolean("IS_SECURITY_POSTURE")) {
                  if (!isAddOnEnabled || isGapAnalysisRestricted) {
                     complianceObject.put("IS_ANALYSIS_SUPPORTED", false);
                  }

                  if (complianceObject.getBoolean("IS_SOURCE_CONFIGURED")) {
                     isSourceConfiguredAnalysisCompliance = true;
                  }
               }
            }

            if (!isSourceConfiguredAnalysisCompliance || isGapAnalysisRestricted) {
               gapAnalysisDetails.put("SHOW_ADD_ON", false);
            }

            responseBuilder.addKeyPair("GAP_ANALYSIS_DETAILS", gapAnalysisDetails);
            responseBuilder.addKeyPair("COMPLIANCE_DETAILS", complianceDetails);
         }
      } catch (BaseStatusCode var14) {
         responseBuilder.setStatus(var14);
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var14);
      } catch (JSONException var15) {
         LOGGER.log(Level.SEVERE, "JSON Exception in compliance Servlet", (Throwable)var15);
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var16);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String complianceHomePage(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         JSONObject reqJSONObject = this.getRequestJSON(requestHandler, request);
         String operation = requestHandler.getRequestParameter("mTCall");
         if (!ComplianceHandler.handleDemoMode(reqJSONObject, operation, responseBuilder)) {
            JSONObject responseObject = ComplianceHandler.getComplianceSpecificReportDetails(
               requestHandler.getUserID(), reqJSONObject, requestHandler.getLocale()
            );
            if (responseObject == null) {
               throw BaseStatusCode.getBaseStatusCode(7426);
            }

            responseBuilder.addKeyPair("COMP_NAME", responseObject.optString("LAYOUT_NAME", null));
            responseBuilder.addKeyPair("COMP_DESC", responseObject.optString("DESCRIPTION", null));
            responseBuilder.addKeyPair("ACT_AND_REPORT_LIST", responseObject.optJSONArray("ACT_AND_REPORT_LIST"));
            String isCompliancePromotionEnabled = CommonUtil.getProductParamValue("IS_COMPLIANCE_PROMOTION_ENABLED");
            if (isCompliancePromotionEnabled != null && UserHandler.isDefaultAdmin()) {
               responseBuilder.addKeyPair("IS_COMPLIANCE_PROMOTION_ENABLED", Boolean.parseBoolean(isCompliancePromotionEnabled));
            }
         }
      } catch (BaseStatusCode var9) {
         responseBuilder.setStatus(var9);
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var9);
      } catch (JSONException var10) {
         LOGGER.log(Level.SEVERE, "JSON Exception in compliance Servlet", (Throwable)var10);
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var11);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String complianceOverviewLeftPane(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         JSONObject reqJSONObject = this.getRequestJSON(requestHandler, request);
         String operation = requestHandler.getRequestParameter("mTCall");
         if (!ComplianceHandler.handleDemoMode(reqJSONObject, operation, responseBuilder)) {
            ComplianceHandler.trackModuleUsage(requestHandler);
            JSONArray resultArray = ComplianceHandler.getComplianceSpecificOverviewLeftPaneDetails(
               requestHandler.getUserID(), reqJSONObject, requestHandler.getLocale()
            );
            responseBuilder.addKeyPair("COMPLIANCE_DETAILS", resultArray);
            responseBuilder.addKeyPair(
               "DATE_TIME_FORMAT", PersonalizeUtil.getDateTimeFormat(requestHandler.getUserID(), request).optString("DATE_TIME_FORMAT", "YYYY-MM-DD HH:mm:ss")
            );
            responseBuilder.addKeyPair(
               "DATE_PICKER_COMPONENT_NAME", new CustomComponentsHandler().getCustomComponents("COMPLIANCE").get("COMPLIANCE_DATE_PICKER")
            );
         }
      } catch (BaseStatusCode var8) {
         responseBuilder.setStatus(var8);
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var8);
      } catch (JSONException var9) {
         LOGGER.log(Level.SEVERE, "JSON Exception in compliance Servlet", (Throwable)var9);
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var10);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String getComplianceTabs(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         JSONObject reqJSONObject = this.getRequestJSON(requestHandler, request);
         String operation = requestHandler.getRequestParameter("mTCall");
         if (!ComplianceHandler.handleDemoMode(reqJSONObject, operation, responseBuilder)) {
            JSONArray resultArray = ComplianceHandler.getComplianceTabs(requestHandler.getUserID(), reqJSONObject);
            responseBuilder.addKeyPair("TAB_DETAILS", resultArray);
         }
      } catch (BaseStatusCode var8) {
         responseBuilder.setStatus(var8);
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var8);
      } catch (JSONException var9) {
         LOGGER.log(Level.SEVERE, "JSON Exception in compliance Servlet", (Throwable)var9);
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var10);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String getCategoryCriteria(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         JSONObject reqJSONObject = this.getRequestJSON(requestHandler, request);
         String operation = requestHandler.getRequestParameter("mTCall");
         if (!ComplianceHandler.handleDemoMode(reqJSONObject, operation, responseBuilder)) {
            responseBuilder.addKeyPair(
               "REPORT_CRITERIA", ComplianceHandler.getCategoryCriteria(requestHandler.getUserID(), reqJSONObject, requestHandler.getLocale())
            );
         }
      } catch (BaseStatusCode var7) {
         responseBuilder.setStatus(var7);
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var7);
      } catch (JSONException var8) {
         LOGGER.log(Level.SEVERE, "JSON Exception in compliance Servlet", (Throwable)var8);
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var9);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String getReportGraphData(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         JSONObject reqJSONObject = this.getRequestJSON(requestHandler, request);
         String operation = requestHandler.getRequestParameter("mTCall");
         if (!ComplianceHandler.handleDemoMode(reqJSONObject, operation, responseBuilder)) {
            reqJSONObject.put("GET_GRAPH_DATA", true);
            responseBuilder.addKeyPair("REPORT_GRAPH_DATA", ComplianceHandler.getReportData(reqJSONObject, requestHandler.getLocale()));
         }
      } catch (BaseStatusCode var7) {
         responseBuilder.setStatus(var7);
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var7);
      } catch (JSONException var8) {
         LOGGER.log(Level.SEVERE, "JSON Exception in compliance Servlet", (Throwable)var8);
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var9);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String complianceEnableReportGroups(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         ComplianceUtils.enableReportGroupsFromProduct();
      } catch (BaseStatusCode var6) {
         responseBuilder.setStatus(var6);
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var6);
      } catch (JSONException var7) {
         LOGGER.log(Level.SEVERE, "JSON Exception in compliance Servlet", (Throwable)var7);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var8);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String manageCompliance(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      long userId = requestHandler.getUserID();

      try {
         JSONObject reqJSONObject = this.getRequestJSON(requestHandler, request);
         String action = reqJSONObject.optString("ACTION");
         if (!ComplianceHandler.handleDemoMode(reqJSONObject, action, responseBuilder)
            && ComplianceHandler.isOperationAuthorized(reqJSONObject, action, responseBuilder, userId)) {
            reqJSONObject.put("GET_GRAPH_DATA", true);
            ComplianceManager.manageCompliance(requestHandler.getUserID(), request, reqJSONObject, responseBuilder, requestHandler.getLocale());
         }
      } catch (BaseStatusCode var9) {
         responseBuilder.setStatus(var9);
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var9);
      } catch (JSONException var10) {
         LOGGER.log(Level.SEVERE, "JSON Exception in compliance Servlet", (Throwable)var10);
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var11);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String enableOrDisable(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      return this.manageCompliance(request, response);
   }

   public String loadForAddCompliance(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      return this.manageCompliance(request, response);
   }

   public String createCompliance(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      return this.manageCompliance(request, response);
   }

   public String editCompliance(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      return this.manageCompliance(request, response);
   }

   public String updateCompliance(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      return this.manageCompliance(request, response);
   }

   public String deleteCompliance(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      return this.manageCompliance(request, response);
   }

   public String addSchedule(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         JSONObject reqJSONObject = this.getRequestJSON(requestHandler, request);
         responseBuilder.addKeyPair(
            "COMPLIANCE_DETAILS",
            ComplianceHandler.getCompliancePolicies(
               requestHandler.getUserID(),
               false,
               ComplianceHandler.isSecurityPostureRestricted(null)
                  || !ComplianceHandler.isOperationAuthorized(null, "VIEW_RISK_POSTURE", null, requestHandler.getUserID()),
               true
            )
         );
         if (reqJSONObject == null) {
            reqJSONObject = new JSONObject();
         }

         reqJSONObject.put("DETAIL_REQUIRED", "BUSINESS_HOUR_DETAILS");
         JSONObject businessHourDetails = ComplianceHandler.getComplianceData(CommonUtil.getProductId(), "GET_COMPLIANCE_DATA", reqJSONObject, null, null);
         if (businessHourDetails != null && businessHourDetails.has("BUSINESS_HOUR_DETAILS")) {
            responseBuilder.addKeyPair("BUSINESS_HOUR_DETAILS", businessHourDetails.get("BUSINESS_HOUR_DETAILS"));
         }
      } catch (JSONException var7) {
         LOGGER.log(Level.SEVERE, "JSON Exception in compliance Servlet", (Throwable)var7);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var8);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String addUpdateSchedule(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      long userId = requestHandler.getUserID();

      try {
         JSONObject reqJSONObject = this.getRequestJSON(requestHandler, request);
         String operation = requestHandler.getRequestParameter("mTCall");
         if (!ComplianceHandler.handleDemoMode(reqJSONObject, operation, responseBuilder)
            && ComplianceHandler.isOperationAuthorized(reqJSONObject, operation, responseBuilder, userId)) {
            ComplianceHandler.addOrUpdateSchedule(requestHandler.getUserID(), reqJSONObject, requestHandler.getLocale(), responseBuilder);
         }
      } catch (BaseStatusCode var9) {
         responseBuilder.setStatus(var9);
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var9);
      } catch (JSONException var10) {
         LOGGER.log(Level.SEVERE, "JSON Exception in compliance Servlet", (Throwable)var10);
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var11);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String deleteSchedule(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      long userId = requestHandler.getUserID();

      try {
         JSONObject reqJSONObject = this.getRequestJSON(requestHandler, request);
         String operation = requestHandler.getRequestParameter("mTCall");
         if (!ComplianceHandler.handleDemoMode(reqJSONObject, operation, responseBuilder)
            && ComplianceHandler.isOperationAuthorized(reqJSONObject, operation, responseBuilder, userId)) {
            ComplianceHandler.deleteSchedule(requestHandler.getUserID(), reqJSONObject, responseBuilder);
         }
      } catch (BaseStatusCode var9) {
         responseBuilder.setStatus(var9);
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var9);
      } catch (JSONException var10) {
         LOGGER.log(Level.SEVERE, "JSON Exception in compliance Servlet", (Throwable)var10);
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var11);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String editSchedule(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      long userId = requestHandler.getUserID();

      try {
         JSONObject reqJSONObject = this.getRequestJSON(requestHandler, request);
         String operation = requestHandler.getRequestParameter("mTCall");
         if (!ComplianceHandler.handleDemoMode(reqJSONObject, operation, responseBuilder)
            && ComplianceHandler.isOperationAuthorized(reqJSONObject, operation, responseBuilder, userId)) {
            ComplianceHandler.getScheduleInfo(requestHandler.getUserID(), reqJSONObject, responseBuilder);
         }
      } catch (BaseStatusCode var9) {
         responseBuilder.setStatus(var9);
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var9);
      } catch (JSONException var10) {
         LOGGER.log(Level.SEVERE, "JSON Exception in compliance Servlet", (Throwable)var10);
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var11);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String enableOrDisableSchedule(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      long userId = requestHandler.getUserID();

      try {
         JSONObject reqJSONObject = this.getRequestJSON(requestHandler, request);
         String operation = requestHandler.getRequestParameter("mTCall");
         if (!ComplianceHandler.handleDemoMode(reqJSONObject, operation, responseBuilder)
            && ComplianceHandler.isOperationAuthorized(reqJSONObject, operation, responseBuilder, userId)) {
            ComplianceHandler.enableDisableSchedule(requestHandler.getUserID(), reqJSONObject, responseBuilder);
         }
      } catch (BaseStatusCode var9) {
         responseBuilder.setStatus(var9);
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var9);
      } catch (JSONException var10) {
         LOGGER.log(Level.SEVERE, "JSON Exception in compliance Servlet", (Throwable)var10);
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var11);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String getExportReportList(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      long userId = requestHandler.getUserID();

      try {
         JSONObject reqJSONObject = this.getRequestJSON(requestHandler, request);
         String operation = requestHandler.getRequestParameter("mTCall");
         if (!ComplianceHandler.handleDemoMode(reqJSONObject, operation, responseBuilder)
            && ComplianceHandler.isOperationAuthorized(reqJSONObject, operation, responseBuilder, userId)) {
            if (!reqJSONObject.has("LAYOUT_ID")) {
               throw BaseStatusCode.getBaseStatusCode(7427);
            }

            JSONArray reportListTabWiseArray = ComplianceHandler.tabWiseReportList(reqJSONObject.getLong("LAYOUT_ID"), requestHandler.getLocale());
            JSONArray exportModes = ComplianceHandler.getExportModes(false);
            responseBuilder.addKeyPair("GROUP_DATA", reportListTabWiseArray);
            responseBuilder.addKeyPair("EXPORT_MODES", exportModes);
         }
      } catch (BaseStatusCode var11) {
         responseBuilder.setStatus(var11);
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var11);
      } catch (JSONException var12) {
         LOGGER.log(Level.SEVERE, "JSON Exception in compliance Servlet", (Throwable)var12);
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var13);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String getAdditionalCriteriaComponentData(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         JSONObject reqJSONObject = this.getRequestJSON(requestHandler, request);
         String operation = requestHandler.getRequestParameter("mTCall");
         if (!ComplianceHandler.handleDemoMode(reqJSONObject, operation, responseBuilder)) {
            JSONObject additionalCriteriaData = ComplianceCriteriaHandler.getInstance().getAdditionalCriteria(reqJSONObject);
            responseBuilder.setCustomResponse(additionalCriteriaData);
         }
      } catch (BaseStatusCode var8) {
         responseBuilder.setStatus(var8);
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var8);
      } catch (JSONException var9) {
         LOGGER.log(Level.SEVERE, "JSON Exception in compliance Servlet", (Throwable)var9);
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var10);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String saveViewFields(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();
      long userId = requestHandler.getUserID();

      try {
         JSONObject reqJSONObject = this.getRequestJSON(requestHandler, request);
         String operation = requestHandler.getRequestParameter("mTCall");
         if (!ComplianceHandler.handleDemoMode(reqJSONObject, operation, responseBuilder)
            && ComplianceHandler.isOperationAuthorized(reqJSONObject, operation, responseBuilder, userId)) {
            JSONObject requestObject = reqJSONObject.getJSONArray("TABLES").getJSONObject(0);
            requestObject.put("TIME_ZONE", requestHandler.getTimeZone().getID());
            responseBuilder.setStatus(ComplianceHandler.saveViewFields(requestObject, requestHandler.getLocale()));
         }
      } catch (BaseStatusCode var10) {
         responseBuilder.setStatus(var10);
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var10);
      } catch (JSONException var11) {
         LOGGER.log(Level.SEVERE, "JSON Exception in compliance Servlet", (Throwable)var11);
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var12);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   public String getViewFields(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         JSONObject reqJSONObject = this.getRequestJSON(requestHandler, request);
         String operation = requestHandler.getRequestParameter("mTCall");
         if (!ComplianceHandler.handleDemoMode(reqJSONObject, operation, responseBuilder)) {
            responseBuilder.addKeyPair("REPORT_FIELDS", ComplianceHandler.getViewFields(reqJSONObject));
         }
      } catch (BaseStatusCode var7) {
         responseBuilder.setStatus(var7);
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var7);
      } catch (JSONException var8) {
         LOGGER.log(Level.SEVERE, "JSON Exception in compliance Servlet", (Throwable)var8);
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var9);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }

   private JSONObject getRequestJSON(ClientRequestHandler requestHandler, HttpServletRequest request) {
      JSONObject reqJSONObject = null;
      String params = requestHandler.getRequestParameter("params");
      if (params != null) {
         reqJSONObject = new JSONObject(params);
         reqJSONObject.put("TIME_ZONE", requestHandler.getTimeZone().getID());
         reqJSONObject.put("LOCALE", requestHandler.getLocale());
         reqJSONObject.put("UNIQUE_ID", request.getSession().getId());
      }

      return reqJSONObject;
   }

   public String disableCompliancePromotion(HttpServletRequest request, HttpServletResponse response) throws IOException {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         CommonUtil.setProductParamValue("IS_COMPLIANCE_PROMOTION_ENABLED", "false");
      } catch (Exception var6) {
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7432));
         LOGGER.log(Level.SEVERE, "Exception in compliance Servlet", (Throwable)var6);
      }

      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      return null;
   }
}
