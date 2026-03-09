package com.manageengine.adssp.client.selfservice;

import com.manageengine.adssp.server.api.ADSSPAPIErrorHandler;
import com.manageengine.adssp.server.authentication.ADAuthHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.workflow.WFConstants;
import com.manageengine.adssp.server.workflow.WorkFlowRequestHandler;
import com.manageengine.adssp.server.workflow.WorkflowConfigHandler;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class WorkFlowRequestServlet implements WFConstants {
   private static Logger logger = Logger.getLogger(WorkFlowRequestServlet.class.getName());
   private static volatile WorkFlowRequestServlet instance = null;

   public static WorkFlowRequestServlet getInstance() {
      if (instance == null) {
         synchronized (WorkFlowRequestServlet.class) {
            if (instance == null) {
               instance = new WorkFlowRequestServlet();
            }
         }
      }

      return instance;
   }

   public void getRequestList(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseObject = new JSONObject();

      try {
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Long policyId = (Long)session.getAttribute("POLICY_ID");
         JSONObject requestObject = new JSONObject();
         CommonUtil.parseRequest(request, requestObject);
         if (!WorkflowConfigHandler.isWorkflowConfigured(policyId)) {
            responseObject.put("ERROR", "WORK_FLOW_NOT_CONFIGURED");
            throw new ADSSPException("WORK_FLOW_NOT_CONFIGURED");
         }

         if (!LicenseUtil.isUserLicensedForSSPR(loginId)) {
            response.setHeader("Location", "/Unauthorized.do");
            response.sendError(401);
         }

         WorkFlowRequestHandler.createPendingRequests(loginId);
         JSONObject requestParams = null;
         JSONObject defaultParams = this.getDefaultParams();
         if (requestObject.has("reportProps")) {
            requestParams = new JSONObject(requestObject.optString("reportProps"));
            requestParams.put("SHOW_COLUMNS", defaultParams.getJSONArray("SHOW_COLUMNS"));
            requestParams.put("REMAINING_COLUMNS", defaultParams.getJSONArray("REMAINING_COLUMNS"));
         } else {
            String requestAction = requestObject.optString("requestActionId", null);
            if (!StringUtil.isEmpty(requestAction)) {
               defaultParams.put("FILTER_PARAMS", "1");
               defaultParams.put(
                  "SEARCH_PARAMS", new JSONObject("{\"CL_REQ_ACTION\":\"" + WorkFlowRequestHandler.requestActions[Integer.parseInt(requestAction)] + "\",}")
               );
            }

            requestParams = defaultParams;
         }

         Properties domainDetails = ADAuthHandler.getLoginUserDetails(loginId);

         try {
            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
            requestParams.put("startIndex", -1);
            requestParams.put("requestAction", WorkFlowRequestHandler.requestActions[0]);
            requestParams.put("searchFilter", WorkFlowRequestHandler.reqStatusFilters[0]);
            requestParams.put("locale", rb.getLocale());
            JSONObject requestDetails = WorkFlowRequestHandler.getAllRequests(loginId, policyId, requestParams, true);
            responseObject.put("isProviderAvailable", true);
            if (requestDetails.has("ERROR_CODE")) {
               if (requestDetails.optString("ERROR_CODE", null).equalsIgnoreCase("00000010")) {
                  WorkFlowRequestHandler.deleteAllRequests(domainDetails.getProperty("LOGIN_DOMAIN_NAME"));
               } else {
                  Properties errorProperties = new ADSSPAPIErrorHandler().getErrorProperties(requestDetails.optString("ERROR_CODE", null));
                  responseObject.put("errorStatus", errorProperties.getProperty("STATUS_MESSAGE"));
               }
            }
         } catch (Exception var18) {
            responseObject.put("isProviderAvailable", false);
         }

         JSONObject requestResult = WorkFlowRequestHandler.getAllRequestsFromDB(loginId, requestParams);
         int totalWFRequestCount = requestResult.optInt("REQUEST_COUNT", 0);
         JSONObject navigationParam = requestParams.optJSONObject("NAVIGATION_PARAMS");
         int range = navigationParam.optInt("range", 25);
         int startIndex = navigationParam.optInt("startIndex", 1);
         if (totalWFRequestCount <= 0) {
            startIndex = 0;
         } else if (startIndex <= 0) {
            startIndex = 1;
         }

         int toIndex = startIndex + range - 1;
         if (totalWFRequestCount < toIndex) {
            toIndex = totalWFRequestCount;
         }

         navigationParam.put("toIndex", toIndex);
         navigationParam.put("startIndex", startIndex);
         navigationParam.put("totalRecordCount", totalWFRequestCount);
         JSONArray requests = requestResult.getJSONArray("REQUESTS");
         responseObject.put("reportData", requests);
         responseObject.put("reportParams", requestParams);
         responseObject.put("pendingRequestCount", WorkFlowRequestHandler.getPendingRequestCount(loginId));
      } catch (Exception var19) {
         logger.log(Level.SEVERE, ":: Exception in the getRequestList ::" + var19.getMessage(), (Throwable)var19);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void viewRequest(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseObject = new JSONObject();
      String forward = "endUserView";

      try {
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Long policyId = (Long)session.getAttribute("POLICY_ID");
         if (!WorkflowConfigHandler.isWorkflowConfigured(policyId)) {
            responseObject.put("ERROR", "WORK_FLOW_NOT_CONFIGURED");
         }

         if (!LicenseUtil.isUserLicensedForSSPR(loginId)) {
            response.setHeader("Location", "/Unauthorized.do");
            response.sendError(401);
         }

         Boolean isDUAsTech = ADSSPRoleHandler.isDomainUserTechnician(loginId);
         if (isDUAsTech) {
            forward = "adminViewRequest";
         }

         responseObject.put("FORWARD_VIEW", forward);
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         String requestId = request.getParameter("requestId");
         JSONObject requestParams = new JSONObject();
         requestParams.put("REQUEST_ID", requestId);
         requestParams.put("locale", rb.getLocale());

         try {
            if (requestId != null && !requestId.equals("0")) {
               if (WorkFlowRequestHandler.isDeletedRequest(loginId, Long.valueOf(requestId))) {
                  JSONObject wfRequest = WorkFlowRequestHandler.getWorkflowRequestFromReqId(loginId, Long.parseLong(requestId));
                  responseObject.put("requestDetails", convertToProviderRequest(wfRequest, rb));
                  responseObject.put("deletedRequest", true);
                  responseObject.put("isProviderAvailable", false);
               } else {
                  JSONObject requestDetails = WorkFlowRequestHandler.getRequestDetails(loginId, policyId, requestParams);
                  if (requestDetails.length() > 0 && !requestDetails.has("ERROR_CODE")) {
                     responseObject.put("requestDetails", requestDetails);
                     responseObject.put("isProviderAvailable", true);
                  } else if (requestDetails.has("ERROR_CODE")) {
                     Properties errorProperties = new ADSSPAPIErrorHandler().getErrorProperties(requestDetails.optString("ERROR_CODE", null));
                     responseObject.put("errorStatus", errorProperties.getProperty("STATUS_MESSAGE"));
                  } else {
                     responseObject.put("errorStatus", "adssp.domain_user.workflow.request.requestdetails_not_available");
                  }
               }
            }
         } catch (Exception var14) {
            logger.log(Level.FINE, "", var14.getMessage());
            responseObject.put("errorStatus", "adssp.workflow.connection.connection_problem");
         }
      } catch (Exception var15) {
         logger.log(Level.SEVERE, ":: Exception in the viewRequest ::" + var15.getMessage(), (Throwable)var15);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void viewObjects(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();

      try {
         String forward = "viewObjects";
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Long policyId = (Long)session.getAttribute("POLICY_ID");
         if (!WorkflowConfigHandler.isWorkflowConfigured(policyId)) {
            responseObject.put("ERROR", "WORK_FLOW_NOT_CONFIGURED");
         }

         Boolean isDUAsTech = ADSSPRoleHandler.isDomainUserTechnician(loginId);
         if (isDUAsTech) {
            forward = "adminViewObjects";
         }

         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         String requestId = request.getParameter("requestId");
         String taskId = request.getParameter("taskId");
         JSONObject requestParams = new JSONObject();
         requestParams.put("REQUEST_ID", requestId);
         requestParams.put("locale", rb.getLocale());

         try {
            JSONObject requestDetails = WorkFlowRequestHandler.getRequestDetails(loginId, policyId, requestParams);
            if (requestDetails.length() > 0 && !requestDetails.has("ERROR_CODE")) {
               responseObject.put("requestDetails", requestDetails);
               responseObject.put("taskId", taskId);
            } else if (requestDetails.has("ERROR_CODE")) {
               Properties errorProperties = new ADSSPAPIErrorHandler().getErrorProperties(requestDetails.optString("ERROR_CODE", null));
               responseObject.put("errorStatus", errorProperties.getProperty("STATUS_MESSAGE"));
            } else {
               responseObject.put("errorStatus", "adssp.domain_user.workflow.request.requestdetails_not_available");
            }
         } catch (Exception var15) {
            logger.log(Level.FINE, "", (Throwable)var15);
            responseObject.put("errorStatus", "adssp.workflow.connection.connection_problem");
         }
      } catch (Exception var16) {
         logger.log(Level.SEVERE, ":: Exception in the viewObjects ::" + var16.getMessage(), (Throwable)var16);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   private static JSONObject convertToProviderRequest(JSONObject wfRequest, ADSSPResourceBundle rb) {
      JSONObject result = new JSONObject();

      try {
         JSONArray taskList = new JSONArray();
         JSONObject wfInputDetails = wfRequest.getJSONObject("INPUT_DETAILS");
         JSONArray inputDetails = new JSONArray();
         JSONArray wfInputNames = wfInputDetails.names();
         JSONObject requestDetails = wfRequest.getJSONObject("REQUEST_DETAILS");
         String requestAction = requestDetails.optString("REQUEST_ACTION", null);
         if (requestAction.equals("adssp.config.admin_tools.helpdesk.action_self_update")) {
            requestAction = rb.getString("adssp.config.admin_tools.helpdesk.action_self_update_action");
         }

         if (requestDetails.has("WF_ACTION")) {
            String wfAction = requestDetails.optString("WF_ACTION", null);
            if (wfAction.equalsIgnoreCase("RESET_PASSWORD")) {
               requestAction = rb.getString("adssp.config.admin_tools.helpdesk.action_reset_pwd_action");
            }

            if (wfAction.equalsIgnoreCase("UNLOCK_ACCOUNT")) {
               requestAction = rb.getString("adssp.config.admin_tools.helpdesk.action_unlock_account_action");
            }
         }

         for (int i = 0; i < wfInputNames.length(); i++) {
            JSONObject input = new JSONObject();
            String label = wfInputNames.getString(i);
            String value = wfInputDetails.optString(label, null);
            input.put("label", label);
            input.put("value", value);
            inputDetails.put(input);
            if (requestAction.equalsIgnoreCase("adssp.config.admin_tools.helpdesk.action_grp_subscription") && label.equalsIgnoreCase("operation")) {
               if (value.equalsIgnoreCase("subscribe")) {
                  requestAction = rb.getString("adssp.config.admin_tools.helpdesk.action_grp_subscription_subscribe_action");
               } else {
                  requestAction = rb.getString("adssp.config.admin_tools.helpdesk.action_grp_subscription_unsubscribe_action");
               }
            }
         }

         result.put("REQUEST_DETAILS", requestDetails);
         JSONObject task = new JSONObject();
         task.put("TASK_ID", 0);
         task.put("REQUEST_ACTION", requestAction);
         task.put("INPUT_DETAILS", inputDetails);
         task.put("RESULT_COUNT", 1);
         String inputDetailsAsString = "";
         Iterator wfInputDetailsKeys = wfInputDetails.keys();

         while (wfInputDetailsKeys.hasNext()) {
            String ldapName = (String)wfInputDetailsKeys.next();
            if (!ldapName.equalsIgnoreCase("operation")) {
               if (!inputDetailsAsString.equals("")) {
                  inputDetailsAsString = inputDetailsAsString + ",";
               }

               inputDetailsAsString = inputDetailsAsString + ldapName;
            }
         }

         task.put("APPENDED_INPUT_DETAILS", inputDetailsAsString);
         taskList.put(task);
         result.put("TASK_DETAILS", taskList);
      } catch (Exception var13) {
         logger.log(Level.FINE, "", (Throwable)var13);
      }

      return result;
   }

   private JSONObject getDefaultParams() throws Exception {
      String defaultNavigationParams = "{\"startIndex\":1,\"range\":25,\"toIndex\":25,\"ascending\":\"false\",\"attributeId\":11001,\"requestId\":\"\",\"searchFilter\":\"1\",\"isNavigation\":false}";
      String defaultShowColumns = "[{\"COLUMN_ID\":\"CL_REQ_ID\",\"DISPLAY_NAME\":\"adssp.domain_user.workflow.request.request_id\",\"SORTABLE\":true,\"ORDER\":1,\"SEARCHABLE\":\"true\",\"FIELD_MAX_LENGTH\":\"19\"},{\"COLUMN_ID\":\"CL_SUB_ID\",\"DISPLAY_NAME\":\"adssp.domain_user.workflow.request.subject\",\"SORTABLE\":true,\"ORDER\":2,\"SEARCHABLE\":false},{\"COLUMN_ID\":\"CL_CREATION_TIME\",\"DISPLAY_NAME\":\"adssp.domain_user.workflow.request.created_date\",\"SORTABLE\":true,\"ORDER\":3,\"SEARCHABLE\":false},{\"COLUMN_ID\":\"CL_UPDATION_TIME\",\"DISPLAY_NAME\":\"adssp.domain_user.workflow.request.updated_date\",\"SORTABLE\":true,\"ORDER\":4,\"SEARCHABLE\":false},{\"COLUMN_ID\":\"CL_WF_STATUS\",\"DISPLAY_NAME\":\"adssp.domain_user.workflow.request.workflow_status\",\"SORTABLE\":true,\"ORDER\":5,\"SEARCHABLE\":false},{\"COLUMN_ID\":\"CL_REQ_STATUS\",\"DISPLAY_NAME\":\"adssp.domain_user.workflow.request.request_status\",\"SORTABLE\":true,\"ORDER\":6,\"SEARCHABLE\":false},{\"COLUMN_ID\":\"CL_REQ_OWNER\",\"DISPLAY_NAME\":\"adssp.domain_user.workflow.request.assigned_to\",\"SORTABLE\":true,\"ORDER\":7,\"SEARCHABLE\":false},{\"COLUMN_ID\":\"CL_REQ_ACTION\",\"DISPLAY_NAME\":\"adssp.domain_user.workflow.request.action\",\"SORTABLE\":false,\"ORDER\":8,\"SEARCHABLE\":false}]";
      String filterParams = "0";
      String defaultRemainingColumns = "[{\"COLUMN_ID\":\"CL_DESC\",\"DISPLAY_NAME\":\"adssp.domain_user.workflow.request.description\",\"SORTABLE\":false,\"ORDER\":-1,\"SEARCHABLE\":false},{\"COLUMN_ID\":\"CL_PRIORITY\",\"DISPLAY_NAME\":\"adssp.domain_user.workflow.request.priority\",\"SORTABLE\":false,\"ORDER\":-1,\"SEARCHABLE\":false}]";
      JSONObject defaultRequestParamsJSON = new JSONObject();
      defaultRequestParamsJSON.put("NAVIGATION_PARAMS", new JSONObject(defaultNavigationParams));
      defaultRequestParamsJSON.put("FILTER_PARAMS", filterParams);
      defaultRequestParamsJSON.put("SHOW_COLUMNS", new JSONArray(defaultShowColumns));
      defaultRequestParamsJSON.put("REMAINING_COLUMNS", new JSONArray(defaultRemainingColumns));
      defaultRequestParamsJSON.put("SEARCH_PARAMS", new JSONObject("{\"CL_REQ_ID\":\"\",}"));
      return defaultRequestParamsJSON;
   }
}
