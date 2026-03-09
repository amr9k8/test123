package com.adventnet.sym.adsm.common.webclient.workflow;

import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.configuration.ADQuestionsHandler;
import com.adventnet.sym.adsm.common.server.configuration.WorkflowConfigHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.workflow.WFConstants;
import com.adventnet.sym.adsm.common.server.workflow.WFRequestHandler;
import com.adventnet.sym.adsm.common.server.workflow.interfaces.WFProviderAction;
import com.adventnet.sym.adsm.common.webclient.api.ADSSPAPIErrorHandler;
import com.adventnet.sym.adsm.common.webclient.api.ADSSPAPIUtil;
import java.util.Date;
import java.util.Properties;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONArray;
import org.json.JSONObject;

public class WFPasswordReset implements WFConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static JSONObject createPasswordResetRequest(DynaValidatorForm bean, HttpServletRequest request) throws Exception {
      JSONObject requestDetails = new JSONObject();
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      String actionName = "RESET_PASSWORD";
      requestDetails.put("WF_ACTION", actionName);
      requestDetails.put("SUBJECT", "Reset Password Request");
      requestDetails.put("DESCRIPTION", "Workflow API - 'Reset Password Request' action is triggered.");
      return createApprovalRequest(bean, request, requestDetails);
   }

   public static JSONObject createUnlockAccountRequest(DynaValidatorForm bean, HttpServletRequest request) throws Exception {
      JSONObject requestDetails = new JSONObject();
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      String actionName = "UNLOCK_ACCOUNT";
      requestDetails.put("WF_ACTION", actionName);
      requestDetails.put("SUBJECT", "Unlock Account Request");
      requestDetails.put("DESCRIPTION", "Workflow API - 'Unlock Account Request' action is triggered.");
      return createApprovalRequest(bean, request, requestDetails);
   }

   public static JSONObject createApprovalRequest(DynaValidatorForm bean, HttpServletRequest request, JSONObject requestDetails) throws Exception {
      JSONObject requestStatus = new JSONObject();
      JSONObject wfRequest = new JSONObject();
      new JSONObject();
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         Long policyId = (Long)bean.get("POLICY_ID");
         String userName = (String)bean.get("USERNAME");
         String domainName = (String)bean.get("DOMAIN_NAME");
         String actionName = requestDetails.optString("WF_ACTION", null);
         requestDetails.put("userName", userName);
         requestDetails.put("domainName", domainName);
         requestDetails.put("PRIORITY", "adssp.workflow.request_priority.normal");
         requestDetails.put("ASSIGNED_TO", "-");
         JSONObject inputDetails = getInputDetails(request);
         JSONObject workflowConfiguration = getWorkflowConfiguration(policyId);
         String providerClass = workflowConfiguration.getJSONArray("configurations").getJSONObject(0).optString("providerActionClass", null);
         Long providerActionId = workflowConfiguration.getJSONArray("configurations").getJSONObject(0).getLong("providerActionId");
         WFProviderAction resetUnlockProvider = (WFProviderAction)Class.forName(providerClass).newInstance();

         try {
            wfRequest.put("REQUEST_DETAILS", requestDetails);
            wfRequest.put("INPUT_DETAILS", inputDetails);
            JSONObject result = resetUnlockProvider.createRequest(wfRequest);
            if (result != null && result.has("REQUEST_ID")) {
               requestDetails.put("REQUEST_ID", result.optString("REQUEST_ID", null));
               requestStatus.put("REQUEST_ID", result.optString("REQUEST_ID", null));
               requestStatus.put("STATUS", "SUCCESS");
            } else if (result.has("ERROR_CODE")) {
               requestStatus.put("STATUS", "ERROR");
               Properties errorProperties = new ADSSPAPIErrorHandler().getErrorProperties(result.optString("ERROR_CODE", null));
               String statusMsg = errorProperties.getProperty("STATUS_MESSAGE");
               String errorCode = result.optString("ERROR_CODE", null);
               if (errorCode.equalsIgnoreCase("00001005")) {
                  statusMsg = "adssp.domain_user.workflow.request." + actionName.toLowerCase() + ".request_creation_error";
               } else if (errorCode.equalsIgnoreCase("00000010")) {
                  statusMsg = "adssp.domain_user.workflow.error.domain_not_found";
               } else if (errorCode.equalsIgnoreCase("00000006")) {
                  statusMsg = "adssp.domain_user.workflow.request.api_not_found.request_creation_error";
               }

               requestStatus.put("STATUS_MESSAGE", statusMsg);
               request.setAttribute("status", "error");
            } else if (result.length() <= 0) {
               requestStatus.put("STATUS", "ERROR");
               requestStatus.put("STATUS_MESSAGE", "adssp.domain_user.workflow.error.reset_password.input_details_not_found");
               request.setAttribute("status", "error");
            }
         } catch (Exception var19) {
            var19.printStackTrace();
            requestStatus.put("REQUEST_ID", 0);
            requestStatus.put("STATUS", "SUCCESS");
         }

         if (requestStatus.optString("STATUS", null).equals("SUCCESS")) {
            requestDetails.put("WF_PROVIDER_ACTION_ID", providerActionId);
            Long loginId = ADMPUserHandler.getLoginId(userName, domainName);
            if (loginId == null) {
               loginId = ADMPUserHandler.addDomainUser(userName, domainName);
            }

            requestDetails.put("LOGIN_ID", loginId);
            requestDetails.put("WORKFLOW_STATUS", "adssp.workflow.workflow_status.created");
            requestDetails.put("REQUEST_STATUS", "adssp.workflow.request_status.open");
            requestDetails.put("UPDATED_TIME", new Date().getTime());
            WFRequestHandler.saveRequest(wfRequest);
            requestStatus.put("UNIQUE_ID", requestDetails.optString("UNIQUE_ID", null));
            requestStatus.put("STATUS_MESSAGE", "adssp.domain_user.workflow.request." + actionName.toLowerCase() + ".request_creation_success");
            request.setAttribute("status", "success");
         }
      } catch (Exception var20) {
         var20.printStackTrace();
         requestStatus.put("STATUS", "ERROR");
         requestStatus.put("STATUS_MESSAGE", var20.getMessage());
         request.setAttribute("status", "error");
      }

      return ADSSPAPIUtil.getStatusObject(
         requestStatus.optString("STATUS_MESSAGE", null), "SEVERITY_HIGH", requestStatus.optString("STATUS", null), "ACTIVE DIRECTORY"
      );
   }

   private static JSONObject getInputDetails(HttpServletRequest request) throws Exception {
      JSONObject inputDetails = new JSONObject();

      try {
         JSONArray allQuestions = ADQuestionsHandler.getWorkFlowADQuestions();

         for (int i = 0; i < allQuestions.length(); i++) {
            JSONObject question = allQuestions.getJSONObject(i);
            if ((Boolean)question.get("IS_SELECTED")) {
               String ldapName = (String)question.get("ATTRIB_LDAP_NAME");
               String ldapValue = request.getParameter(ldapName);
               if (ldapValue == null) {
                  throw new Exception("adssp.domain_user.workflow.error.reset_password.input_details_not_found");
               }

               inputDetails.put(ldapName, ldapValue);
            }
         }

         return inputDetails;
      } catch (Exception var7) {
         throw var7;
      }
   }

   private static JSONObject getWorkflowConfiguration(Long policyId) {
      JSONObject workflowConfiguration = WorkflowConfigHandler.getWorkflowConfiguration(
         policyId, "adssp.config.admin_tools.helpdesk.action_reset_pwd_unlock_account"
      );
      return workflowConfiguration != null && workflowConfiguration.length() > 0 && workflowConfiguration.has("configurations") ? workflowConfiguration : null;
   }
}
