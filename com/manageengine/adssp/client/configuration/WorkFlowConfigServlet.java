package com.manageengine.adssp.client.configuration;

import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.server.util.ServerUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.configuration.mfa.ADQuestionsHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.workflow.WFConstants;
import com.manageengine.adssp.server.workflow.WorkflowConfigHandler;
import com.manageengine.adssp.server.workflow.interfaces.WFProviderInterface;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class WorkFlowConfigServlet implements WFConstants {
   private static Logger logger = Logger.getLogger(WorkFlowConfigServlet.class.getName());
   private static volatile WorkFlowConfigServlet instance = null;

   public static WorkFlowConfigServlet getInstance() {
      if (instance == null) {
         synchronized (WorkFlowConfigServlet.class) {
            if (instance == null) {
               instance = new WorkFlowConfigServlet();
            }
         }
      }

      return instance;
   }

   public void getWorkFlowConfig(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      JSONObject workflowProviders = WorkflowConfigHandler.getAllProviderActions();
      JSONObject workflowConfigs = WorkflowConfigHandler.getWorkflowConfiguration();
      responseObj.put("workflowProviders", workflowProviders);
      responseObj.put("workflowConfigs", workflowConfigs);
      String mailServer = ServerUtil.getMailServerSettings().getProperty("MAIL_SERVER");
      responseObj.put("IS_MAIL_SERVER_CONFIGURED", mailServer != null && !"".equals(mailServer));
      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void getWorkFlowQuestions(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      responseObj.put("ALL_USER_LDAP_ATTRIBUTES", WorkflowConfigHandler.getAllUserLDAPAttribute());
      responseObj.put("WF_QUESTION_DETAILS", ADQuestionsHandler.getWorkFlowADQuestions());
      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void updateWorkFlowQuestions(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      String delQId = request.getParameter("DELETED_QID");
      String modQList = request.getParameter("MODIFIED_QLIST");
      JSONArray deletedQIds = new JSONArray(StringUtil.decodeURIComponent(delQId));
      JSONArray modifiedQList = new JSONArray(modQList);
      boolean status = WorkflowConfigHandler.saveWFQuestionConfig(deletedQIds, modifiedQList);
      if (status) {
         responseObj.put("sSTATUS", "adssp.config.workflow.ad_questions.saved_successfully");
      } else {
         responseObj.put("eSTATUS", "adssp.mfa.adsqa_failed_to_save");
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void updateWorkFlowConfig(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      JSONObject requestObject = new JSONObject();
      com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      JSONObject workflowProviders = WorkflowConfigHandler.getAllProviderActions();
      String providerId = null;
      JSONObject providerObject = null;

      try {
         Boolean isAllActionSatisified = Boolean.valueOf(request.getParameter("ALL_ACTION_SATISFIED"));
         Boolean isWorkflowEnabled = Boolean.valueOf(request.getParameter("IS_WORKFLOW_ENABLED"));
         providerObject = new JSONObject(requestObject.optString("PROVIDER_OBJECT"));
         ArrayList<Long> policyIds = new ArrayList<>();

         for (String providerid : providerObject.keySet()) {
            JSONArray policiesArray = providerObject.getJSONObject(providerid).getJSONArray("policies");

            for (int i = 0; i < policiesArray.length(); i++) {
               policyIds.add(policiesArray.getJSONObject(i).optLong("policyId"));
            }
         }

         if (!PrivilegeAuthorizer.isAuthorizedForPolicy(policyIds.toArray(new Long[policyIds.size()]))) {
            throw new Exception("adssp.login.permission_denied_contact_admin");
         }

         Iterator it = providerObject.keys();

         while (it.hasNext()) {
            providerId = (String)it.next();
            JSONObject obj = providerObject.getJSONObject(providerId);
            JSONArray providerArray = obj.getJSONArray("policies");
            JSONObject providerObj = workflowProviders.getJSONObject(providerId);
            String providerClass = providerObj.optString("providerClass", null);
            WFProviderInterface workflowProvider = (WFProviderInterface)Class.forName(providerClass).newInstance();
            JSONArray objectArray = null;
            int totalCount = 0;
            JSONArray exceptionArray = new JSONArray();

            for (int i = 0; i < providerArray.length(); i++) {
               JSONObject policies = providerArray.getJSONObject(i);
               Long policyId = policies.getLong("policyId");
               String policyName = policies.optString("policyName", null);
               JSONArray configs = policies.getJSONArray("configurations");
               if (configs.length() != 0) {
                  totalCount++;
                  if (objectArray == null) {
                     objectArray = workflowProvider.getConfiguredDomains();
                  }

                  JSONObject domainNames = new JSONObject(APCUtil.getDomainName(policyId));
                  Boolean isPresent = false;

                  for (int j = 0; j < objectArray.length(); j++) {
                     if (objectArray.getString(j).equalsIgnoreCase(domainNames.optString("DOMAIN_DNS_NAME", null))
                        || objectArray.getString(j).equalsIgnoreCase(domainNames.optString("DOMAIN_FLAT_NAME", null))) {
                        isPresent = true;
                     }
                  }

                  if (!isPresent) {
                     JSONObject policyObj = providerArray.getJSONObject(i);
                     policyObj.put("configurations", new JSONArray());
                     providerArray.put(i, policyObj);
                     JSONObject exepResult = new JSONObject();
                     exepResult.put("POLICY_ID", policyId);
                     exepResult.put("POLICY_NAME", policyName);
                     String exceptionMsg = MessageFormat.format(
                        rb.getString("adssp.config.admin_tools.helpdesk.domain_not_found_txt"), domainNames.optString("DOMAIN_NAME", null)
                     );
                     exepResult.put("EXCEPTION", exceptionMsg.replaceAll("%27", "'"));
                     exceptionArray.put(exepResult);
                  }
               }
            }

            obj.put("policies", providerArray);
            providerObject.put(providerId, obj);
            WorkflowConfigHandler.updateWorkflowConfiguration(providerObject);
            if (exceptionArray.length() != 0 || isWorkflowEnabled && (!isAllActionSatisified || !isWorkflowEnabled)) {
               if (totalCount == exceptionArray.length()) {
                  responseObj.put("eSTATUS", "adssp.config.admin_tools.helpdesk.update_failed");
                  if (exceptionArray.length() > 0) {
                     responseObj.put("EXCEPTION_STATUS", exceptionArray);
                  }
               } else {
                  responseObj.put("wSTATUS", "adssp.config.admin_tools.helpdesk.partially_updated");
                  if (exceptionArray.length() > 0) {
                     responseObj.put("EXCEPTION_STATUS", exceptionArray);
                  }
               }
            } else {
               responseObj.put("sSTATUS", "adssp.config.admin_tools.helpdesk.successfully_updated");
            }
         }
      } catch (Exception var32) {
         Exception e = var32;

         try {
            JSONObject errObj = new JSONObject(e.getMessage());
            String err = errObj.has("ERROR_CODE") ? errObj.optString("ERROR_CODE", null) : "adssp.config.admin_tools.helpdesk.update_failed";
            JSONObject obj = providerObject.getJSONObject(providerId);
            JSONArray providerArray = obj.getJSONArray("policies");

            for (int ix = 0; ix < providerArray.length(); ix++) {
               JSONObject policyObj = providerArray.getJSONObject(ix);
               Long policyId = policyObj.getLong("policyId");
               policyObj.put("configurations", new JSONArray());
               providerArray.put(ix, policyObj);
            }

            obj.put("policies", providerArray);
            providerObject.put(providerId, obj);
            WorkflowConfigHandler.updateWorkflowConfiguration(providerObject);
            responseObj.put("eSTATUS", WorkflowConfigHandler.errorHandler(err));
         } catch (Exception var31) {
            responseObj.put("eSTATUS", WorkflowConfigHandler.errorHandler(var32.getMessage()));
         }

         var32.printStackTrace();
      }

      JSONObject workflowConfigs = WorkflowConfigHandler.getWorkflowConfiguration();
      responseObj.put("workflowProviders", workflowProviders);
      responseObj.put("workflowConfigs", workflowConfigs);
      String mailServer = ServerUtil.getMailServerSettings().getProperty("MAIL_SERVER");
      responseObj.put("IS_MAIL_SERVER_CONFIGURED", mailServer != null && !"".equals(mailServer));
      CommonUtil.setResponseJSON(response, responseObj.toString());
   }
}
