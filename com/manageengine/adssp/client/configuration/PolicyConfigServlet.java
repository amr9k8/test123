package com.manageengine.adssp.client.configuration;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.sym.adsm.common.server.admin.LayoutHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.admin.AgentSchedulerHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.configuration.layout.SULayoutHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.authenticators.SQAAuthenticator;
import com.manageengine.adssp.server.util.StringUtil;
import java.text.MessageFormat;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class PolicyConfigServlet {
   private static Logger logger = Logger.getLogger(PolicyConfigServlet.class.getName());
   private static volatile PolicyConfigServlet instance = null;

   public static PolicyConfigServlet getInstance() {
      if (instance == null) {
         synchronized (PolicyConfigServlet.class) {
            if (instance == null) {
               instance = new PolicyConfigServlet();
            }
         }
      }

      return instance;
   }

   public void getPolicyConfigDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject responseObj = new JSONObject();
         Boolean isPolicyUpdated = PolicyHandler.isPolicyUpdated();
         responseObj.put("IS_POLICY_UPDATED", isPolicyUpdated);
         Long policyId = PolicyHandler.getDefaultDomainPolicyID();
         setResponse(request, responseObj, isPolicyUpdated, policyId);
         CommonUtil.setResponseJSON(response, responseObj.toString());
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getPolicyConfigDetails", (Throwable)var6);
      }
   }

   public void getClonedPolicyDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         Long policyId = Long.parseLong(request.getParameter("OLD_POLICY_ID"));
         if (!PrivilegeAuthorizer.isAuthorizedForPolicy(policyId)) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         responseObj.put("IS_POLICY_UPDATED", false);
         setResponse(request, responseObj, false, policyId);
         responseObj.put("ALL_POLICY_DETAILS", PolicyHandler.getPolicyDetails(null, null, rb));
         CommonUtil.setResponseJSON(response, responseObj.toString());
      } catch (ADSSPException var6) {
         logger.log(Level.SEVERE, "::Exception message::" + var6.getMessage());
         responseObj.put("eSTATUS", var6.getMessage());
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "::Exception in getClonedPolicyDetails::" + var7.getMessage());
         responseObj.put("eSTATUS", rb.getString("adssp.common.text.unexpected_error"));
         responseObj.put("RELOAD", true);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void editPolicy(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         Long policyId = Long.parseLong(request.getParameter("POLICY_ID"));
         if (!PrivilegeAuthorizer.isAuthorizedForPolicy(policyId)) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         responseObj.put("IS_POLICY_UPDATED", false);
         if (!PolicyHandler.isPolicyPresent(policyId)) {
            responseObj.put("eSTATUS", "adssp.common.text.unexpected_error");
         } else {
            setResponse(request, responseObj, false, policyId);
         }
      } catch (ADSSPException var6) {
         logger.log(Level.SEVERE, "::Exception message::" + var6.getMessage());
         responseObj.put("eSTATUS", var6.getMessage());
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "::Exception in editPolicy::" + var7.getMessage());
         responseObj.put("eSTATUS", rb.getString("adssp.common.text.unexpected_error"));
         responseObj.put("RELOAD", true);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void updatePolicy(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         String method = request.getParameter("METHOD");
         JSONObject policyGen = new JSONObject(request.getParameter("POLICY_PROPS"));
         if (policyGen.optString("POLICY_NAME").equalsIgnoreCase("SystemPolicy")) {
            responseObj.put("eSTATUS", "adssp.configuration.policy_configuration.reserved_policy_name");
         } else {
            String domainName = request.getParameter("DOMAIN_NAME");
            Long loginId = AuthUtil.getUserCredential().getLoginId();
            if (!PrivilegeAuthorizer.isAuthorizedDomain(domainName)
               || method.equalsIgnoreCase("update") && !PrivilegeAuthorizer.isAuthorizedForPolicies(domainName, policyGen.optLong("POLICY_ID"))) {
               throw new ADSSPException("adssp.login.permission_denied_contact_admin");
            }

            if (PolicyHandler.isAlreadyExists(policyGen.optString("POLICY_NAME"), policyGen.optLong("POLICY_ID"))) {
               throw new ADSSPException("adssp.admin.policy_alert.name_already_use");
            }

            JSONObject domainDetails = DomainHandler.getDomainDetails(domainName);
            if (!domainDetails.has("DOMAIN_NAME")) {
               responseObj.put("eSTATUS", rb.getString("adssp.config.admin_tools.helpdesk.update_failed"));
            }

            domainName = domainDetails.optString("DOMAIN_NAME", null);
            policyGen.put("DOMAIN_NAME", domainName);
            String dontInherit = Boolean.parseBoolean(request.getParameter("DONT_INHERIT_OUS")) ? "1" : "0";
            String[] ouGuids = request.getParameter("SELECTED_OU_LIST") != null
               ? com.manageengine.adssp.server.util.CommonUtil.getArrayFromJSONArray(new JSONArray(request.getParameter("SELECTED_OU_LIST")))
               : null;
            String[] groupGuids = request.getParameter("SELECTED_GROUP_LIST") != null
               ? com.manageengine.adssp.server.util.CommonUtil.getArrayFromJSONArray(new JSONArray(request.getParameter("SELECTED_GROUP_LIST")))
               : null;
            String statusMessage = MessageFormat.format(
               rb.getString("adssp.admin.policies.policy_config.policy_success_added"), StringUtil.encodeURIComponent(policyGen.optString("POLICY_NAME", null))
            );
            Long policyId;
            if (method.equalsIgnoreCase("add")) {
               if (PolicyHandler.isAlreadyExists(policyGen.getString("POLICY_NAME"), 0L)) {
                  throw new ADSSPException("adssp.admin.policy_alert.name_already_use");
               }

               policyGen.put("PRIORITY", PolicyHandler.getNewPolicyPriority(domainName));
               policyId = PolicyHandler.addPolicyConfig(policyGen, true);
               PolicyHandler.addOrUpdatePolicyCri(policyId, method, domainName, groupGuids, ouGuids, loginId, dontInherit);
               if (policyGen.getBoolean("RESET_PASSWORD") || policyGen.getBoolean("UNLOCK_ACCOUNT")) {
                  JSONObject requestObject = new JSONObject();
                  com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
                  SQAAuthenticator.queAnsPolicy(requestObject, policyId, "add");
               }

               if (policyGen.getBoolean("SELF_UPDATE")) {
                  SULayoutHandler.customizeLayout(request, policyId);
               }

               AdvancedPolicyHandler.addAPCRows(policyId);
               MFAConfigurationHandler.addAuthenticatorRows(policyId);
               MFAConfigurationHandler.assignUnMappedPolicies();
               setResponse(request, responseObj, true, 0L);
            } else {
               policyId = policyGen.getLong("POLICY_ID");
               HttpSession session = request.getSession();
               Hashtable aaaDetails = null;
               if (ADSSPRoleHandler.isDomainUserTechnician(loginId)) {
                  aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
               }

               Long loggedInUserPolicyId = (Long)session.getAttribute("POLICY_ID");
               PolicyHandler.updatePolicyConfig(policyId, policyGen, loggedInUserPolicyId, aaaDetails);
               if (ouGuids != null && groupGuids != null) {
                  PolicyHandler.addOrUpdatePolicyCri(policyId, method, domainName, groupGuids, ouGuids, loginId, dontInherit);
               }

               if (policyGen.getBoolean("SELF_UPDATE")) {
                  SULayoutHandler.customizeLayout(request, policyId);
                  if (ADSSPRoleHandler.isDomainUserTechnician(loginId) && policyId.equals(loggedInUserPolicyId)) {
                     String loggedInUserDomainName = (String)session.getAttribute("DOMAIN_NAME");
                     ADSSPRoleHandler.setSUProps(loginId, loggedInUserPolicyId, loggedInUserDomainName, aaaDetails, session, rb);
                  }
               } else {
                  PolicyHandler.delThisOpt("update", policyId);
               }

               setResponse(request, responseObj, PolicyHandler.isPolicyUpdated(), PolicyHandler.getDefaultDomainPolicyID());
               statusMessage = MessageFormat.format(
                  rb.getString("adssp.admin.policies.policy_config.policy_success_updated"),
                  StringUtil.encodeURIComponent(policyGen.optString("POLICY_NAME", null))
               );
            }

            JSONObject policyProps = new JSONObject();
            policyProps.put("DONT_INHERIT_OUS", dontInherit);
            MFAUtil.setRequestedPCValues(policyId, "SSPPolicyGeneral", policyProps);
            if (policyGen.getBoolean("SELF_UPDATE")) {
               SULayoutHandler.customizeLayout(request, policyId);
            }

            responseObj.put("IS_POLICY_UPDATED", true);
            statusMessage = statusMessage
               + "<br>"
               + rb.getString("adssp.config.selfservice.policy_config.status.configure_multi_fact_details").replace("{0}", policyId.toString());
            responseObj.put("sSTATUS", statusMessage);
         }
      } catch (ADSSPException var19) {
         logger.log(Level.SEVERE, "::Exception message::" + var19.getMessage());
         responseObj.put("eSTATUS", var19.getMessage());
      } catch (Exception var20) {
         logger.log(Level.SEVERE, "::Exception in updatePolicy::" + var20.getMessage());
         responseObj.put("eSTATUS", rb.getString("adssp.common.text.unexpected_error"));
         responseObj.put("RELOAD", true);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void clonePolicy(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         Long oldPolId = Long.parseLong(request.getParameter("OLD_POLICY_ID"));
         String oldPolicyDomainName = com.manageengine.adssp.server.util.CommonUtil.getDomainName(oldPolId);
         String oldPolName = request.getParameter("OLD_POLICY_NAME");
         JSONObject policyGen = new JSONObject(request.getParameter("POLICY_PROPS"));
         String newPolName = policyGen.optString("POLICY_NAME", null).trim();
         String domainName = request.getParameter("DOMAIN_NAME");
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         if (!PrivilegeAuthorizer.isAuthorizedForPolicies(domainName, oldPolId)) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         JSONObject domainDetails = DomainHandler.getDomainDetails(domainName);
         if (!domainDetails.has("DOMAIN_NAME")) {
            responseObj.put("eSTATUS", rb.getString("adssp.config.admin_tools.helpdesk.update_failed"));
         }

         domainName = domainDetails.optString("DOMAIN_NAME", null);
         policyGen.put("DOMAIN_NAME", domainName);
         policyGen.put("PRIORITY", PolicyHandler.getNewPolicyPriority(domainName));
         if (!PolicyHandler.isPolicyPresent(oldPolId)) {
            responseObj.put("eSTATUS", rb.getString("adssp.common.text.unexpected_error"));
            responseObj.put("RELOAD", true);
         } else if (PolicyHandler.isAlreadyExists(newPolName, 0L)) {
            setResponse(request, responseObj, true, new Long(0L));
            String statusMessage = MessageFormat.format(
               rb.getString("adssp.admin.policies.policy_config.policy_name_already_exists"), StringUtil.encodeURIComponent(newPolName)
            );
            responseObj.put("eSTATUS", statusMessage);
         } else {
            String[] ouGuids = null;
            String[] groupGuids = null;
            if ((request.getParameter("SELECTED_OU_LIST") == null || request.getParameter("SELECTED_GROUP_LIST") == null)
               && request.getParameter("SELECTED_OU_LIST") == null
               && request.getParameter("SELECTED_GROUP_LIST") == null) {
               if (!oldPolicyDomainName.equals(domainName)
                  || request.getParameter("SELECTED_OU_LIST") != null
                  || request.getParameter("SELECTED_GROUP_LIST") != null) {
                  throw new ADSSPException("adssp.common.invalid_request_param");
               }

               JSONObject policyProps = new JSONObject();
               PolicyHandler.getDomainPolicyProps(oldPolId, policyProps, "OBJECT_GUID", "OBJECT_GUID", rb);
               ouGuids = com.manageengine.adssp.server.util.CommonUtil.getArrayFromJSONArray(policyProps.getJSONArray("OU_LIST"));
               groupGuids = com.manageengine.adssp.server.util.CommonUtil.getArrayFromJSONArray(policyProps.getJSONArray("GROUP_LIST"));
            } else {
               ouGuids = com.manageengine.adssp.server.util.CommonUtil.getArrayFromJSONArray(new JSONArray(request.getParameter("SELECTED_OU_LIST")));
               groupGuids = com.manageengine.adssp.server.util.CommonUtil.getArrayFromJSONArray(new JSONArray(request.getParameter("SELECTED_GROUP_LIST")));
            }

            Long policyId = PolicyHandler.addPolicyConfig(policyGen, false);
            if (policyGen.getBoolean("SELF_UPDATE")) {
               SULayoutHandler.customizeLayout(request, policyId);
            }

            String dontInherit = Boolean.parseBoolean(request.getParameter("DONT_INHERIT_OUS")) ? "1" : "0";
            JSONObject polDetails = new JSONObject();
            polDetails.put("NEW_POLICY_NAME", newPolName);
            polDetails.put("OLD_POLICY_NAME", oldPolName);
            polDetails.put("NEW_DOMAIN_NAME", domainName);
            polDetails.put("NEW_POLICY_ID", policyId);
            polDetails.put("OLD_POLICY_ID", oldPolId);
            polDetails.put("DONT_INHERIT_OUS", dontInherit);
            polDetails.put("OLD_POLICY_DOMAIN_NAME", oldPolicyDomainName);
            PolicyHandler.clonePolicy(polDetails);
            setResponse(request, responseObj, true, new Long(0L));
            responseObj.put("IS_POLICY_UPDATED", true);
            String statusMessage = MessageFormat.format(
               rb.getString("adssp.admin.policies.policy_config.policy_success_copied"),
               StringUtil.encodeURIComponent(newPolName),
               StringUtil.encodeURIComponent(oldPolName)
            );
            statusMessage = statusMessage
               + "<br>"
               + rb.getString("adssp.config.selfservice.policy_config.status.configure_multi_fact_details").replace("{0}", policyId.toString());
            responseObj.put("sSTATUS", statusMessage);
            PolicyHandler.copyPolicyScheduler(policyId, oldPolId);
            PolicyHandler.addOrUpdatePolicyCri(policyId, "add", domainName, groupGuids, ouGuids, loginId, dontInherit);
            PolicyHandler.copyDictionary(policyId, oldPolId);
         }
      } catch (ADSSPException var19) {
         logger.log(Level.SEVERE, "::Exception message::" + var19.getMessage());
         responseObj.put("eSTATUS", var19.getMessage());
      } catch (Exception var20) {
         logger.log(Level.SEVERE, "::Exception in clonePolicy::" + var20.getMessage());
         responseObj.put("eSTATUS", rb.getString("adssp.common.text.unexpected_error"));
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public boolean canDeletePolicy(Long policyId, String domainName, JSONObject responseObj) {
      try {
         Boolean canDeletePolicy = PolicyHandler.checkDeletePolicy(policyId, domainName);
         Long enrolledUserCount = MFAUtil.getSQAAndCustomTOTPEnrollmentCount(policyId);
         Boolean containsEnrolledUsers = enrolledUserCount > 0L;
         responseObj.put("CONTAINS_ENROLLED_USERS", containsEnrolledUsers);
         return canDeletePolicy && !containsEnrolledUsers;
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in canDeletePolicy ::" + var7.getMessage(), (Throwable)var7);
         return false;
      }
   }

   public void checkDeletePolicy(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         Long policyId = Long.parseLong(request.getParameter("POLICY_ID"));
         String domainName = request.getParameter("DOMAIN_NAME");
         if (!PrivilegeAuthorizer.isAuthorizedForPolicies(domainName, policyId) || policyId.equals(PolicyHandler.getTechnicianPolicyID())) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         responseObj.put("CAN_DELETE_POLICY", this.canDeletePolicy(policyId, domainName, responseObj));
      } catch (ADSSPException var7) {
         logger.log(Level.SEVERE, "::Exception message::" + var7.getMessage());
         responseObj.put("eSTATUS", var7.getMessage());
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "::Exception in checkDeletePolicy::" + var8.getMessage());
         responseObj.put("eSTATUS", rb.getString("adssp.common.text.unexpected_error"));
         responseObj.put("RELOAD", true);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void deletePolicy(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         Long policyId = Long.parseLong(request.getParameter("POLICY_ID"));
         String domainName = request.getParameter("DOMAIN_NAME");
         String policyName = new String(request.getParameter("POLICY_NAME").getBytes("UTF-8"), "UTF-8");
         if (!PrivilegeAuthorizer.isAuthorizedForPolicies(domainName, policyId)
            || policyId.equals(PolicyHandler.getTechnicianPolicyID())
            || !this.canDeletePolicy(policyId, domainName, new JSONObject())) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         if (!PolicyHandler.checkDeletePolicy(policyId, domainName)) {
            throw new ADSSPException("adssp.admin.policies.policy_config.status_unable.message");
         }

         responseObj = PolicyHandler.deletePolicy(policyId, policyName, domainName, rb);
         Boolean isPolicyUpdated = PolicyHandler.isPolicyUpdated();
         responseObj.put("IS_POLICY_UPDATED", isPolicyUpdated);
         AgentSchedulerHandler.setCustomPropValue("OFFLINE_MFA", MFAConfigurationHandler.isMFAEnabledForAnyPolicy("OFFLINE_LOGIN", "MACHINE", null));
         AgentSchedulerHandler.setCustomPropValue("WINDOWS_LOGON_TFA", MFAConfigurationHandler.isMFAEnabledForAnyPolicy("LOGON", "MACHINE", null));
         setResponse(request, responseObj, isPolicyUpdated, PolicyHandler.getDefaultDomainPolicyID());
      } catch (ADSSPException var9) {
         logger.log(Level.SEVERE, "::Exception message::" + var9.getMessage());
         responseObj.put("eSTATUS", var9.getMessage());
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "::Exception in deletePolicy::" + var10.getMessage());
         responseObj.put("eSTATUS", rb.getString("adssp.common.text.unexpected_error"));
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void getAllPolicyDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject responseObj = new JSONObject();
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         responseObj.put("ALL_POLICY_DETAILS", PolicyHandler.getPolicyDetails(null, null, rb));
         responseObj.put("CONFIGURED_DOMAINS", DomainHandler.getDomainListObject());
         CommonUtil.setResponseJSON(response, responseObj.toString());
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in getAllPolicyDetails", (Throwable)var5);
      }
   }

   public void setPolicyPriority(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         JSONObject policyPriorityMap = new JSONObject(request.getParameter("POLICY_PRIORITY_MAP"));
         if (!PrivilegeAuthorizer.isAuthorizedForPolicy(StringUtil.stringSetToLongArray(policyPriorityMap.keySet()))) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         PolicyHandler.setPolicyPriority(policyPriorityMap);
         Boolean isPolicyUpdated = PolicyHandler.isPolicyUpdated();
         responseObj.put("IS_POLICY_UPDATED", isPolicyUpdated);
         setResponse(request, responseObj, isPolicyUpdated, PolicyHandler.getDefaultDomainPolicyID());
         responseObj.put("sSTATUS", rb.getString("adssp.configuration.policy_config.pol_priority_save_success"));
      } catch (ADSSPException var7) {
         logger.log(Level.SEVERE, "::Exception message::" + var7.getMessage());
         responseObj.put("eSTATUS", var7.getMessage());
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "::Exception in setPolicyPriority::" + var8.getMessage());
         responseObj.put("eSTATUS", rb.getString("adssp.common.text.unexpected_error"));
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void getAPCDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         Long policyId;
         if (request.getParameter("ALL_POLICIES") != null && Boolean.parseBoolean(request.getParameter("ALL_POLICIES"))) {
            JSONArray allPolicies = PolicyHandler.getPolicyProps(rb);
            responseObj.put("ALL_POLICIES", allPolicies);
            policyId = PolicyHandler.getDefaultDomainPolicyID();
         } else {
            policyId = Long.parseLong(request.getParameter("POLICY_ID"));
            if (!PrivilegeAuthorizer.isAuthorizedForPolicy(policyId)) {
               throw new ADSSPException("adssp.login.permission_denied_contact_admin");
            }
         }

         setClientData(AdvancedPolicyHandler.getAPCDetails(policyId, rb), responseObj);
      } catch (ADSSPException var7) {
         logger.log(Level.SEVERE, "::Exception message::" + var7.getMessage());
         responseObj.put("eSTATUS", var7.getMessage());
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "::Exception in getAPCDetails::" + var8.getMessage());
         responseObj.put("eSTATUS", rb.getString("adssp.common.text.unexpected_error"));
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void setAPCDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         JSONObject requestObj = new JSONObject(request.getParameter("APC_SETTINGS_DETAILS"));
         if (!PrivilegeAuthorizer.isAuthorizedForPolicy(requestObj.getLong("POLICY_ID"))) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         requestObj.put("POLICY_NAME", request.getParameter("POLICY_NAME"));
         setRequestData(requestObj);
         validateAdminMacros(requestObj);
         responseObj = AdvancedPolicyHandler.setAPCDetails(requestObj, rb);
      } catch (ADSSPException var6) {
         logger.log(Level.SEVERE, "::Exception message::" + var6.getMessage());
         responseObj.put("eSTATUS", var6.getMessage());
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "::Exception in setAPCDetails::" + var7.getMessage());
         responseObj.put("eSTATUS", rb.getString("adssp.common.text.unexpected_error"));
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   private static void validateAdminMacros(JSONObject requestObject) {
      JSONObject notificationDetails = requestObject.getJSONObject("NOTIFICATION_DETAILS");
      String[] adminNotifications = new String[]{"MAIL_CONTENT_9", "SUBJECT_9", "MAIL_CONTENT_21", "SUBJECT_21", "MAIL_CONTENT_33", "SUBJECT_33"};

      for (String notification : adminNotifications) {
         if (notificationDetails.optString(notification).toLowerCase().contains("%password%")) {
            throw new ADSSPException("adssp.common.error.inavlid_request");
         }
      }
   }

   private static void setResponse(HttpServletRequest request, JSONObject responseObj, Boolean isPolicyUpdated, Long policyId) {
      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         responseObj.put("CONFIGURED_DOMAINS", DomainHandler.getDomainListObject());
         JSONObject navigationDetails = com.manageengine.adssp.server.util.CommonUtil.getDefaultNavigationDetails();
         if (request.getParameter("NAVIGATION_DETAILS") != null) {
            navigationDetails = new JSONObject(request.getParameter("NAVIGATION_DETAILS"));
         }

         JSONObject searchDetails = new JSONObject();
         if (request.getParameter("SEARCH_DETAILS") != null) {
            searchDetails = new JSONObject(request.getParameter("SEARCH_DETAILS"));
         }

         responseObj.put("POLICY_DETAILS", PolicyHandler.getPolicyDetails(navigationDetails, searchDetails, rb));
         Boolean sortAllowed = PolicyHandler.isSortAllowed();
         responseObj.put("IS_SORT_ALLOWED", sortAllowed);
         responseObj.put("NAVIGATION_DETAILS", navigationDetails);
         responseObj.put("SEL_DOMAIN_DATA", new JSONObject("{\"DOMAIN_NAME \":'',\"OBJECT_GUID\":'',\"DONT_INHERIT_OUS\":false}"));
         HashMap suLayouts = LayoutHandler.getLayouts();
         JSONObject suLayoutObj = new JSONObject();
         Long defaultLayoutId = 0L;

         for (Entry mapElement : suLayouts.entrySet()) {
            JSONObject obj = (JSONObject)mapElement.getValue();
            suLayoutObj.put(obj.optString("LAYOUT_ID", null), obj.optString("LAYOUT_NAME", null));
            if (defaultLayoutId == 0L) {
               defaultLayoutId = obj.getLong("LAYOUT_ID");
            }
         }

         responseObj.put("SU_LAYOUTS", suLayoutObj);
         if (!isPolicyUpdated) {
            responseObj.put("POLICY_ID", policyId);
            PolicyHandler.getDomainPolicyProps(policyId, responseObj, "DISTINGUISHED_NAME", "OBJECT_GUID", rb);
            Long layoutID = LayoutHandler.getLayoutID(policyId);
            responseObj.put("POLICY_SU_LAYOUT_ID", layoutID == 0L ? defaultLayoutId : layoutID);
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Exception in setResponse", (Throwable)var14);
      }
   }

   private static void setClientData(JSONObject serverDataObj, JSONObject responseObj) {
      JSONObject clientVsDBColName = getClientVsDBColName();

      try {
         Iterator<String> keys = serverDataObj.keys();

         while (keys.hasNext()) {
            String key = keys.next();
            responseObj.put(clientVsDBColName.optString(key, key), serverDataObj.get(key));
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in setClientData", (Throwable)var5);
      }
   }

   private static void setRequestData(JSONObject requestObj) {
      JSONObject clientVsDBColName = getClientVsDBColName();

      try {
         Iterator<String> keys = clientVsDBColName.keys();

         while (keys.hasNext()) {
            String key = keys.next();
            requestObj.put(key, requestObj.get(clientVsDBColName.optString(key, null)));
            requestObj.remove(clientVsDBColName.optString(key, null));
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in setRequestData", (Throwable)var4);
      }
   }

   private static JSONObject getClientVsDBColName() {
      JSONObject clientVsDBColName = new JSONObject();

      try {
         clientVsDBColName.put("UNBLOCK_MODE", "UM");
         clientVsDBColName.put("MAX_ATTEMPTS", "MBA");
         clientVsDBColName.put("RESET_ATTEMPTS", "RBA");
         clientVsDBColName.put("BLOCKING_DURATION", "BD");
         clientVsDBColName.put("PREVENT_RU", "PRU");
         clientVsDBColName.put("PREVENT_RP_LIMIT", "PRP_LIMIT");
         clientVsDBColName.put("PREVENT_RP_DAYS", "PRP_DAYS");
         clientVsDBColName.put("PREVENT_UA_LIMIT", "PUA_LIMIT");
         clientVsDBColName.put("PREVENT_UA_DAYS", "PUA_DAYS");
         clientVsDBColName.put("UA_WHILE_RP", "UA_DURING_RP");
         clientVsDBColName.put("CHANGE_PWD_NEXT_LOGON", "CPNL");
         clientVsDBColName.put("SEND_AUTO_GEN_PWD", "SEND_AGP");
         clientVsDBColName.put("PREVENT_COPY_PASTE", "PREVENT_CP");
         clientVsDBColName.put("ENABLE_RETRY", "RETRY_RESET");
         clientVsDBColName.put("SHOW_DOMAIN_INFO", "SHOW_DOMAIN_INFO_CP");
         clientVsDBColName.put("PASSWORD_STRENGTH", "ENABLE_PSA");
         clientVsDBColName.put("ENFORCE_PWD_HIS", "ENABLE_PASS_HIS");
         clientVsDBColName.put("ONLY_PWD_EXPIRED", "ONLY_PASS_EXP");
         clientVsDBColName.put("HIDE_OLD_PWD", "HIDE_OLD_PASS");
         clientVsDBColName.put("HIDE_PERSONALIZE", "HIDE_PERSONALIZE_LINK");
         clientVsDBColName.put("HIDE_LINK_ACCOUNTS", "ENABLE_FORCE_SYNC");
         clientVsDBColName.put("MAKE_AD_OPTIONAL", "SET_AD_AS_OPTIONAL");
         clientVsDBColName.put("DESELECT_PWD_SYNC_BY_DEFAULT", "SET_DESELECT_PWD_SYNC");
         clientVsDBColName.put("PWD_SYNC_ON_SUCCESS", "SYNC_PWD_ON_AD_SUCC");
         clientVsDBColName.put("UNLOCK_SYNC_ON_SUCCESS", "SYNC_UNLOCK_ON_AD_SUCC");
         clientVsDBColName.put("UNLOCK_LINKED_ACC_ON_PWD_RESET", "SYNC_UNLOCK_LINKED_ACC_ON_PWD_RESET");
         clientVsDBColName.put("HIDE_APPLICATION_TAB", "HIDE_APP_TAB_FOR_EU");
         clientVsDBColName.put("CHANGE_PWD_AFTER_ARP", "ENABLE_CHNE_PWD_ARP");
         clientVsDBColName.put("ENABLE_SSO_AUTO_LAUNCH", "SSO_APP_AUTO_LAUNCH_OPT");
         clientVsDBColName.put("SSO_AUTO_LAUNCH_ORIGIN", "SSO_APP_AUTO_LAUNCH_ORIGIN");
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in getClientVsDBColName", (Throwable)var2);
      }

      return clientVsDBColName;
   }
}
