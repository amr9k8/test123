package com.manageengine.adssp.server.workflow;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.adssp.server.api.ADSSPAPIErrorHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.configuration.mfa.ADQuestionsHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.directorysearch.DirectorySearchHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.mfa.authenticators.ADQuestionsAuthenticator;
import com.manageengine.adssp.server.selfservice.GroupSubscriptionHandler;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class WorkflowConfigHandler implements WFConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static boolean isWorkflowConfigured(Long policyId) {
      Criteria wfConfigMatch = new Criteria(Column.getColumn("SSPWFConfiguration", "POLICY_ID"), policyId, 0);
      return DBUtil.isRowExist("SSPWFConfiguration", wfConfigMatch);
   }

   public static boolean isWorkflowConfigured(Long policyId, String requestActionName) {
      try {
         JSONObject workflowConfiguration = getWorkflowConfiguration(policyId, requestActionName);
         if (policyId == null) {
            Iterator polIt = workflowConfiguration.keys();

            while (polIt.hasNext()) {
               String polId = (String)polIt.next();
               JSONObject wfPolConfig = workflowConfiguration.getJSONObject(polId);
               if (wfPolConfig != null && wfPolConfig.length() > 0 && wfPolConfig.has("configurations")) {
                  return true;
               }
            }
         } else if (workflowConfiguration != null && workflowConfiguration.length() > 0 && workflowConfiguration.has("configurations")) {
            return true;
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return false;
   }

   public static boolean isRPUAWorkflowEnabled(Long policyId) {
      return isWorkflowConfigured(policyId, "adssp.config.admin_tools.helpdesk.action_reset_pwd_unlock_account");
   }

   public static boolean isSUWorkflowEnabled(Long policyId) {
      return isWorkflowConfigured(policyId, "adssp.config.admin_tools.helpdesk.action_self_update");
   }

   public static JSONObject getProviderActionDetails(String providerActionId) {
      JSONObject providerActionDetail = null;

      try {
         Criteria c = new Criteria(Column.getColumn("SSPWFProviderVsActions", "WF_PROVIDER_ACTION_ID"), providerActionId, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("SSPWFProviderVsActions", c);
         if (!dO.isEmpty()) {
            providerActionDetail = new JSONObject();
            Row productRow = dO.getRow("SSPWFProviderVsActions");

            for (String column : productRow.getColumns()) {
               providerActionDetail.put(column, productRow.get(column));
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "", (Throwable)var8);
      }

      return providerActionDetail;
   }

   public static JSONObject getWorkflowConfiguration(Long policyId) {
      JSONObject workflowConfiguration = getWorkflowConfiguration(policyId, null);
      return workflowConfiguration != null && workflowConfiguration.length() > 0 && workflowConfiguration.has("configurations") ? workflowConfiguration : null;
   }

   public static JSONObject getWorkflowConfiguration() {
      JSONObject workflowConfig = new JSONObject();

      try {
         workflowConfig = getAllWorkflowConfiguration(null, null);
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return workflowConfig;
   }

   public static JSONObject getWorkflowConfiguration(Long policyId, String actionName) {
      JSONObject workflowConfig = new JSONObject();

      try {
         if (policyId != null) {
            workflowConfig = getAllWorkflowConfiguration(policyId, actionName).getJSONObject(policyId.toString());
         } else {
            workflowConfig = getAllWorkflowConfiguration(policyId, actionName);
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return workflowConfig;
   }

   private static JSONObject getAllWorkflowConfiguration(Long policyId, String actionName) {
      JSONObject workflowConfig = new JSONObject();

      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("PolicyConfiguration");
         tableList.add("SSPWFProviders");
         tableList.add("SSPWFProviderVsActions");
         tableList.add("SSPWFRequestActions");
         tableList.add("SSPWFConfiguration");
         List<String> optionalTableList = new ArrayList<>();
         optionalTableList.add("SSPWFProviders");
         optionalTableList.add("SSPWFProviderVsActions");
         optionalTableList.add("SSPWFRequestActions");
         optionalTableList.add("SSPWFConfiguration");
         Criteria domainCriteria = null;
         domainCriteria = PolicyHandler.getExcludedPoliciesCriteria();
         Credential cred = AuthUtil.getUserCredential();
         if (cred != null) {
            Long loggedOnLoginId = cred.getLoginId();
            if (!ADSSPRoleHandler.isADSSPUser(loggedOnLoginId)) {
               String domainName = DomainHandler.getDomainName(loggedOnLoginId);
               domainCriteria = new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0, false);
            }
         }

         ArrayList GSEnabledDomainList = GroupSubscriptionHandler.getEnabledSubscriptionDomain();
         Criteria checkCr = policyId == null ? domainCriteria : new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get(tableList, optionalTableList, checkCr);
         Iterator<Row> it = dO.getRows("PolicyConfiguration");

         while (it.hasNext()) {
            JSONObject providers = new JSONObject();
            Row row = it.next();
            providers.put("policyId", row.get("POLICY_ID"));
            providers.put("policyName", row.get("POLICY_NAME"));
            String domainName = (String)row.get("DOMAIN_NAME");
            JSONObject policyPermission = new JSONObject();
            policyPermission.put("RESET_PASSWORD", Boolean.valueOf((String)row.get("RESET_PASSWORD")));
            policyPermission.put("UNLOCK_ACCOUNT", Boolean.valueOf((String)row.get("UNLOCK_ACCOUNT")));
            policyPermission.put("SELF_UPDATE", Boolean.valueOf((String)row.get("SELF_UPDATE")));
            policyPermission.put("CHANGE_PASSWORD", Boolean.valueOf((String)row.get("CHANGE_PASSWORD")));
            policyPermission.put("MAIL_GROUP_SUBSCRIPTION", GSEnabledDomainList.contains(domainName));
            providers.put("policyPermission", policyPermission);
            providers.put("domainName", domainName);
            Criteria policyCr = new Criteria(Column.getColumn("SSPWFConfiguration", "POLICY_ID"), row.get("POLICY_ID"), 0);
            Iterator<Row> policyIt = dO.getRows("SSPWFConfiguration", policyCr);

            while (policyIt.hasNext()) {
               JSONArray configs = new JSONArray();
               if (providers.has("configurations")) {
                  configs = providers.getJSONArray("configurations");
               }

               Row policyRow = policyIt.next();
               Criteria providerActionCr = new Criteria(
                  Column.getColumn("SSPWFProviderVsActions", "WF_PROVIDER_ACTION_ID"), policyRow.get("WF_PROVIDER_ACTION_ID"), 0
               );
               Row providerActionRow = null;
               Row actionRow = null;
               if ((providerActionRow = dO.getRow("SSPWFProviderVsActions", providerActionCr)) != null) {
                  Criteria actionCr = new Criteria(Column.getColumn("SSPWFRequestActions", "WF_ACTION_ID"), providerActionRow.get("WF_ACTION_ID"), 0);
                  if (actionName != null) {
                     actionCr = actionCr.and(new Criteria(Column.getColumn("SSPWFRequestActions", "WF_ACTION_NAME"), actionName, 0));
                  }

                  if ((actionRow = dO.getRow("SSPWFRequestActions", actionCr)) != null) {
                     Criteria providerCr = new Criteria(Column.getColumn("SSPWFProviders", "WF_PROVIDER_ID"), providerActionRow.get("WF_PROVIDER_ID"), 0);
                     Row providerRow = dO.getRow("SSPWFProviders", providerCr);
                     JSONObject prov = new JSONObject();
                     prov.put("providerId", providerRow.get("WF_PROVIDER_ID"));
                     prov.put("providerName", providerRow.get("WF_PROVIDER_NAME"));
                     prov.put("providerClass", providerRow.get("WF_PROVIDER_CLASS"));
                     prov.put("providerActionId", providerActionRow.get("WF_PROVIDER_ACTION_ID"));
                     prov.put("providerActionClass", providerActionRow.get("WF_PROVIDER_ACTION_CLASS"));
                     prov.put("actionId", actionRow.get("WF_ACTION_ID"));
                     prov.put("priority", actionRow.get("PRIORITY"));
                     prov.put("action", actionRow.get("WF_ACTION"));
                     prov.put("actionName", actionRow.get("WF_ACTION_NAME"));
                     prov.put("iconStyle", actionRow.get("ICON_STYLE"));
                     prov.put("description", actionRow.get("DESCRIPTION"));
                     prov.put("config_url", actionRow.get("CONFIG_URL"));
                     prov.put("criteria", actionRow.get("CRITERIA"));
                     configs.put(prov);
                     providers.put("configurations", configs);
                  }
               }
            }

            workflowConfig.put(row.get("POLICY_ID").toString(), providers);
         }
      } catch (Exception var26) {
         var26.printStackTrace();
      }

      return workflowConfig;
   }

   public static Long getProviderActionId(Long providerId, String requestActionName) {
      Long result = null;

      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("SSPWFProviderVsActions");
         tableList.add("SSPWFRequestActions");
         tableList.add("SSPWFProviders");
         Criteria c = new Criteria(Column.getColumn("SSPWFProviders", "WF_PROVIDER_ID"), providerId, 0);
         c = c.and(Column.getColumn("SSPWFRequestActions", "WF_ACTION_NAME"), requestActionName, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get(tableList, c);
         if (!dO.isEmpty()) {
            result = (Long)dO.getFirstValue("SSPWFProviderVsActions", "WF_PROVIDER_ACTION_ID");
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
      }

      return result;
   }

   public static JSONObject getProviderDetail(String providerActionId) {
      JSONObject productDetail = null;

      try {
         Criteria c = new Criteria(Column.getColumn("SSPWFProviderVsActions", "WF_PROVIDER_ACTION_ID"), providerActionId, 0);
         List<String> tableList = new ArrayList<>();
         tableList.add("SSPWFProviders");
         tableList.add("SSPWFProviderVsActions");
         tableList.add("SSPWFRequestActions");
         tableList.add("ADSProducts");
         tableList.add("ADSProductDetails");
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get(tableList, c);
         if (!dO.isEmpty()) {
            productDetail = new JSONObject();
            Row productRow = dO.getRow("ADSProductDetails");

            for (String column : productRow.getColumns()) {
               productDetail.put(column, productRow.get(column));
            }
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "", (Throwable)var9);
      }

      return productDetail;
   }

   public static JSONObject getAllProviderActions() {
      JSONObject providerActions = new JSONObject();

      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("SSPWFProviders");
         tableList.add("SSPWFProviderVsActions");
         tableList.add("SSPWFRequestActions");
         tableList.add("ADSProducts");
         tableList.add("ADSProductDetails");
         List<String> optionalTableList = new ArrayList<>();
         optionalTableList.add("ADSProductDetails");
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get(tableList, optionalTableList, (Criteria)null);
         if (!dataObj.isEmpty()) {
            Iterator<Row> providerActionIt = dataObj.getRows("SSPWFProviderVsActions");

            while (providerActionIt.hasNext()) {
               Row providerActionRow = providerActionIt.next();
               Iterator<Row> providerIt = dataObj.getRows("SSPWFProviders");

               while (providerIt.hasNext()) {
                  Row providerRow = providerIt.next();
                  Iterator<Row> actionIt = dataObj.getRows("SSPWFRequestActions");

                  while (actionIt.hasNext()) {
                     Row actionRow = actionIt.next();
                     if (actionRow.get("WF_ACTION_ID").equals(providerActionRow.get("WF_ACTION_ID"))
                        && providerActionRow.get("WF_PROVIDER_ID").equals(providerRow.get("WF_PROVIDER_ID"))) {
                        boolean isIntegrated = false;
                        JSONObject providers = new JSONObject();
                        JSONArray actions = new JSONArray();
                        if (providerActions.has(providerRow.get("WF_PROVIDER_ID").toString())) {
                           providers = providerActions.getJSONObject(providerRow.get("WF_PROVIDER_ID").toString());
                           if (providers.has("actions")) {
                              actions = providers.getJSONArray("actions");
                           }
                        } else {
                           providers.put("providerId", providerRow.get("WF_PROVIDER_ID"));
                           providers.put("providerClass", providerRow.get("WF_PROVIDER_CLASS"));
                           if (dataObj.containsTable("ADSProductDetails")) {
                              isIntegrated = true;
                           }

                           providers.put("isIntegrated", isIntegrated);
                           providers.put("providerName", providerRow.get("WF_PROVIDER_NAME"));
                        }

                        JSONObject reqActions = new JSONObject();
                        reqActions.put("actionId", actionRow.get("WF_ACTION_ID"));
                        reqActions.put("priority", actionRow.get("PRIORITY"));
                        reqActions.put("action", actionRow.get("WF_ACTION"));
                        reqActions.put("actionName", actionRow.get("WF_ACTION_NAME"));
                        reqActions.put("iconStyle", actionRow.get("ICON_STYLE"));
                        reqActions.put("description", actionRow.get("DESCRIPTION"));
                        reqActions.put("config_url", actionRow.get("CONFIG_URL"));
                        reqActions.put("criteria", actionRow.get("CRITERIA"));
                        reqActions.put("providerActionId", providerActionRow.get("WF_PROVIDER_ACTION_ID"));
                        reqActions.put("providerActionClass", providerActionRow.get("WF_PROVIDER_ACTION_CLASS"));
                        actions.put(reqActions);
                        providers.put("actions", actions);
                        providerActions.put(providerActionRow.get("WF_PROVIDER_ID").toString(), providers);
                     }
                  }
               }
            }
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      }

      return providerActions;
   }

   public static void updateWorkflowConfiguration(JSONObject configuration) throws Exception {
      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("SSPWFProviderVsActions");
         tableList.add("SSPWFRequestActions");
         tableList.add("SSPWFConfiguration");
         tableList.add("SSPWFProviders");
         List<String> optionalTableList = new ArrayList<>();
         optionalTableList.add("SSPWFConfiguration");
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get(tableList, optionalTableList, (Criteria)null);
         Iterator it = configuration.keys();

         while (it.hasNext()) {
            String providerId = (String)it.next();
            JSONObject providerObj = configuration.getJSONObject(providerId);
            JSONArray providerArray = providerObj.getJSONArray("policies");

            for (int policyItem = 0; policyItem < providerArray.length(); policyItem++) {
               JSONObject policies = providerArray.getJSONObject(policyItem);
               Long policyId = policies.getLong("policyId");
               JSONArray polConfiguration = policies.getJSONArray("configurations");
               Criteria policyCr = new Criteria(Column.getColumn("SSPWFConfiguration", "POLICY_ID"), policyId, 0);
               Criteria providerActionCr = new Criteria(Column.getColumn("SSPWFProviderVsActions", "WF_PROVIDER_ID"), Long.parseLong(providerId), 0);
               Iterator<Row> providerActionIt = dataObj.getRows("SSPWFProviderVsActions", providerActionCr);

               while (providerActionIt.hasNext()) {
                  Row providerActionRow = providerActionIt.next();
                  Criteria actionCr = new Criteria(Column.getColumn("SSPWFProviderVsActions", "WF_ACTION_ID"), providerActionRow.get("WF_ACTION_ID"), 0);
                  if (polConfiguration.length() > 0) {
                     Iterator<Row> actionIt = dataObj.getRows("SSPWFProviderVsActions", actionCr);

                     while (actionIt.hasNext()) {
                        Row actionRow = actionIt.next();
                        Criteria actionPolCr = policyCr.and(
                           new Criteria(Column.getColumn("SSPWFConfiguration", "WF_PROVIDER_ACTION_ID"), actionRow.get("WF_PROVIDER_ACTION_ID"), 0)
                        );
                        dataObj.deleteRows("SSPWFConfiguration", actionPolCr);
                     }
                  }

                  Criteria providerCr = policyCr.and(
                     new Criteria(Column.getColumn("SSPWFConfiguration", "WF_PROVIDER_ACTION_ID"), providerActionRow.get("WF_PROVIDER_ACTION_ID"), 0)
                  );
                  dataObj.deleteRows("SSPWFConfiguration", providerCr);
               }

               List policiesForWF = new ArrayList();

               for (int configItem = 0; configItem < polConfiguration.length(); configItem++) {
                  Long providerActionId = polConfiguration.getLong(configItem);
                  Row row = new Row("SSPWFConfiguration");
                  row.set("POLICY_ID", policyId);
                  policiesForWF.add(policyId);
                  row.set("WF_PROVIDER_ACTION_ID", providerActionId);
                  dataObj.addRow(row);
               }

               CommonUtil.getPersistence(new boolean[0]).update(dataObj);
               PrivilegeAuthorizer.Handler.setPrivilegeAccess(PrivilegeAuthorizer.PERMISSION.WORKFLOW_REQUEST, policyId, policiesForWF.size() > 0);
            }
         }
      } catch (Exception var20) {
         var20.printStackTrace();
         throw new Exception(var20.getMessage());
      }
   }

   public static JSONObject getAllRequestActionPermissions() {
      JSONObject permissions = new JSONObject();

      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("SSPWFRequestActions", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPWFRequestActions");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               permissions.put(row.get("WF_ACTION_ID").toString(), row.get("WF_ACTION"));
            }
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return permissions;
   }

   public static JSONObject getResetUnlockConfigurationDetails() {
      JSONObject details = new JSONObject();

      try {
         Hashtable allAttributes = DirectorySearchHandler.getInstance().getAllAttributes(new String[]{"user"});
         ArrayList<Properties> userAttributes = (ArrayList<Properties>)allAttributes.get("user");
         JSONObject attributes = new JSONObject();

         for (Properties attribute : userAttributes) {
            Integer aId = (Integer)attribute.get("ATTRIB_ID");
            String disName = (String)attribute.get("ATTRIB_DISP_NAME");
            String ldapName = (String)attribute.get("ATTRIB_LDAP_NAME");
            if (!attributes.has(ldapName)) {
               attributes.put(ldapName, new Object[]{aId, disName});
            }
         }

         details.put("ALL_USER_LDAP_ATTRIBUTES", attributes);
         details.put("ALL_QUESTIONS", ADQuestionsHandler.getWorkFlowADQuestions());
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return details;
   }

   public static void removeWorkflowConfigurations() {
      try {
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("SSPWFConfiguration", (Criteria)null);
         dataObj.deleteRows("SSPWFConfiguration", (Criteria)null);
         CommonUtil.getPersistence(new boolean[0]).update(dataObj);
      } catch (Exception var1) {
         var1.printStackTrace();
      }
   }

   public static JSONObject getAllUserLDAPAttribute() {
      JSONObject attributes = new JSONObject();

      try {
         Hashtable allAttributes = DirectorySearchHandler.getInstance().getAllAttributes(new String[]{"user"});
         ArrayList<JSONObject> userAttributes = (ArrayList<JSONObject>)allAttributes.get("user");
         ArrayList<String> attrList = new ArrayList<>();

         for (JSONObject attribute : userAttributes) {
            Integer aId = (Integer)attribute.get("ATTRIB_ID");
            String disName = (String)attribute.get("ATTRIB_DISP_NAME");
            String ldapName = (String)attribute.get("ATTRIB_LDAP_NAME");
            if (!attrList.contains(ldapName.toLowerCase())) {
               attrList.add(ldapName.toLowerCase());
               JSONObject attrObj = new JSONObject();
               attrObj.put("ATTRIB_ID", aId);
               attrObj.put("ATTRIB_DISPLAY_NAME", disName);
               attributes.put(ldapName, attrObj);
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return attributes;
   }

   public static boolean saveWFQuestionConfig(JSONArray deletedQIds, JSONArray modifiedQList) {
      try {
         boolean isADSSPAdmin = ADSSPRoleHandler.isADSSPUser(AuthUtil.getUserCredential().getLoginId());
         if (!ADQuestionsAuthenticator.validateADSecurityQuestions(modifiedQList, null)) {
            return false;
         } else {
            for (int i = 0; i < modifiedQList.length(); i++) {
               JSONObject obj = modifiedQList.getJSONObject(i);
               String qId = obj.optString("QID", null);
               String qText = obj.has("QTEXT") ? StrUtil.encodeURIComponent(obj.optString("QTEXT", null)) : null;
               String ldapName = obj.optString("ATTRIB_LDAP_NAME", null);
               boolean isEnabled = obj.optBoolean("IS_ENABLED");
               if (isADSSPAdmin && (qText != null || ldapName != null)) {
                  JSONObject qDetails = ADQuestionsHandler.updateADQuestion(qId, qText, ldapName);
                  qId = qDetails.optString("QUESTION_ID", null);
               }

               updateWFADQuestion(qId, isEnabled);
            }

            if (isADSSPAdmin) {
               ADQuestionsHandler.deleteADQuestion(deletedQIds.toList());
            }

            return true;
         }
      } catch (Exception var10) {
         var10.printStackTrace();
         return false;
      }
   }

   public static void updateWFADQuestion(String qId, Boolean status) throws Exception {
      Criteria c = new Criteria(Column.getColumn("SSPWorkFlowADQuestionsMap", "QUESTION_ID"), Long.parseLong(qId), 0);
      DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("SSPWorkFlowADQuestionsMap", c);
      if (status && dataObject.isEmpty()) {
         Row r = new Row("SSPWorkFlowADQuestionsMap");
         r.set("QUESTION_ID", Long.parseLong(qId));
         r.set("IS_SELECTED", true);
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         dObj.addRow(r);
         CommonUtil.getPersistence(new boolean[0]).add(dObj);
      } else if (!status) {
         CommonUtil.getPersistence(new boolean[0]).delete(c);
      }
   }

   public static String errorHandler(String errorCode) {
      ADSSPAPIErrorHandler errorHandlerObj = new ADSSPAPIErrorHandler();
      Properties errorProps = errorHandlerObj.getErrorProperties(errorCode);
      if (errorProps != null) {
         if (errorProps.get("STATUS_MESSAGE") == "ads.restapi.error.domain_not_found") {
            return "adssp.config.admin_tools.helpdesk.domain_not_found";
         } else {
            return errorProps.get("STATUS_MESSAGE") == "ads.restapi.error.api_not_found"
               ? "adssp.config.admin_tools.helpdesk.api_not_found"
               : errorProps.get("STATUS_MESSAGE").toString();
         }
      } else {
         return "adssp.config.admin_tools.helpdesk.update_failed";
      }
   }
}
