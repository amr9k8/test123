package com.manageengine.adssp.client.helpdesk;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.util.GroupUtil;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.helpdesk.TechnicianHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.pss.PasswordSelfServiceConstants;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.PaginatedList;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class TechnicianConfigServlet {
   private static Logger logger = Logger.getLogger(TechnicianConfigServlet.class.getName());
   private static volatile TechnicianConfigServlet instance = null;

   private TechnicianConfigServlet() {
   }

   public static TechnicianConfigServlet getInstance() {
      if (instance == null) {
         synchronized (TechnicianConfigServlet.class) {
            if (instance == null) {
               instance = new TechnicianConfigServlet();
            }
         }
      }

      return instance;
   }

   public void getTechnicians(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      Long loggedOnLoginId = AuthUtil.getUserCredential().getLoginId();
      String domainName = AuthUtil.getUserCredential().getDomainName();
      JSONObject requestObject = new JSONObject();
      CommonUtil.parseRequest(request, requestObject);
      if (request.getParameter("PAGE_SIZE") == null) {
         setTechnicianDetailsInResponse(request, responseObj);
         responseObj.put("EXTENDED_ACTIONS", TechnicianHandler.getExtendedActions());
         responseObj.put("CONFIGURED_DOMAINS", DomainHandler.getDomainListObject());
         responseObj.put("LOGGED_IN_USER_ID", loggedOnLoginId);
         responseObj.put("LOGGED_IN_USER_DOMAIN", domainName);
         if (!CommonUtil.isADSSPDomain(domainName) && !ADSSPRoleHandler.isTechnician(loggedOnLoginId)) {
            ArrayList groupGUIDList = GroupUtil.getGroupsGUIDListFromDN((ArrayList)request.getSession().getAttribute("userGroups"), domainName);
            responseObj.put("LOGGEDIN_USER_GROUP_GUID_LIST", groupGUIDList);
         } else {
            responseObj.put("LOGGEDIN_USER_GROUP_GUID_LIST", new ArrayList());
         }
      } else {
         String searchString = requestObject.optString("SEARCH_STRING").trim();
         PaginatedList<Hashtable> pgList = (PaginatedList<Hashtable>)request.getSession().getAttribute("TECHNICIAN_PG_PROPS");
         if (!searchString.isEmpty()) {
            JSONObject searchDetails = new JSONObject(searchString);
            Hashtable searchDet = new Hashtable();
            searchDet.put("NAME", searchDetails.get("NAME"));
            searchDet.put("ADMP_ROLE_ID", searchDetails.get("ADMP_ROLE_ID"));
            searchDet.put("DOMAINNAME", searchDetails.optString("DOMAINNAME", null));
            searchDet.put("TECHNICIAN_TYPE", searchDetails.optString("TECHNICIAN_TYPE", null));
            searchDet.put("USER_STATUS", searchDetails.optString("USER_STATUS", null));
            pgList.searchList(searchDet);
         } else {
            pgList.clearSearch();
         }

         PaginatedList.doPaginate(pgList, requestObject);
         responseObj.put("NAVIGATION_PARAMS", PaginatedList.getNavigationParams(pgList));
         responseObj.put("CURRENT_PAGE", pgList.getCurrentPage());
         responseObj.put("TECHNICIAN_DETAIL", pgList.getListForCurrentPage());
      }

      responseObj.put("HAS_WORKGROUP_PERMISSION", ADSSPRoleHandler.isLocalUserPermissionEnabled((ArrayList)request.getSession().getAttribute("ROLES")));
      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void getTechnicianPPESettings(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseObj = new JSONObject();
      Long loggedOnLoginId = AuthUtil.getUserCredential().getLoginId();
      if (ADSSPRoleHandler.isADSSPUser(loggedOnLoginId)) {
         Long policyId = PolicyHandler.getTechnicianPolicyID();
         JSONObject passwordPolicyDetails = new JSONObject();
         PPEHandler.getPasswordPolicyDetails(policyId, passwordPolicyDetails);
         JSONArray colNames = new JSONArray();
         colNames.put("PASSWORD_STRENGTH");
         JSONObject colValues = MFAUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
         responseObj.put("PASSWORD_POLICY_DETAILS", passwordPolicyDetails);
         String passwordStrength = colValues.optString("PASSWORD_STRENGTH", null);
         responseObj.put("DEFAULT_DICTIONARY_NAME", "defaultDictionary.txt");
         passwordPolicyDetails.put("PASSWORD_STRENGTH", passwordStrength);
         responseObj.put("PASSWORD_POLICY_DETAILS", passwordPolicyDetails);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void changeRolePermission(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      Long loginId = AuthUtil.getUserCredential().getLoginId();
      if (ADSSPRoleHandler.isDefaultAdmin(loginId)) {
         JSONArray extendedActions = new JSONArray(request.getParameter("EXTENDED_ACTIONS"));

         for (int i = 0; i < extendedActions.length(); i++) {
            JSONObject roleDetail = extendedActions.getJSONObject(i);
            Long roleId = roleDetail.getLong("ID");
            JSONObject actions = roleDetail.getJSONObject("ACTIONS");
            Iterator<String> moduleKeys = actions.keys();

            while (moduleKeys.hasNext()) {
               String moduleKey = moduleKeys.next();
               JSONArray moduleActions = actions.getJSONArray(moduleKey);
               TechnicianHandler.changeRolePermission(roleId, moduleActions, moduleKey);
            }
         }

         responseObj.put("sSTATUS", "adssp.helpdesk.change_role_permission.successfully_changed_role_permission");
      } else {
         responseObj.put("eSTATUS", "adssp.helpdesk.change_role_permission.cant_changed_role_permission");
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void changeTechnicianRole(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         Long loggedOnLoginId = AuthUtil.getUserCredential().getLoginId();
         String type = request.getParameter("TECHNICIAN_TYPE");
         Long roleId = Long.parseLong(request.getParameter("ROLE_ID"));
         String roleName = request.getParameter("ROLE_NAME");
         String domainName = request.getParameter("DOMAIN_NAME");
         Boolean isWorkgroupEnabled = Boolean.parseBoolean(request.getParameter("IS_WORKGROUP_ENABLED"));
         if (!type.equalsIgnoreCase("TECHNICIAN_USER")) {
            if (!PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
               logger.log(Level.SEVERE, "Attempting to change GROUP_GUID Role in the domainName = " + domainName + " failed");
               throw new Exception("adssp.request.invalid.param.error");
            }

            String groupGUID = request.getParameter("GROUP_GUID");
            TechnicianHandler.changeRoleID(groupGUID, domainName, roleId, isWorkgroupEnabled);
         } else {
            Long technicianLoginId = Long.parseLong(request.getParameter("LOGIN_ID"));
            if ((!CommonUtil.isADSSPDomain(domainName) || !ADSSPRoleHandler.isADSSPUser(technicianLoginId))
               && !PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
               logger.log(Level.SEVERE, "Attempting to change Role for the user in the domainName = " + domainName + " failed");
               throw new Exception("adssp.request.invalid.param.error");
            }

            if (loggedOnLoginId.equals(technicianLoginId)) {
               throw new Exception("adssp.config.tech.error_cannot_change_role_logon_user");
            }

            if (1L == technicianLoginId) {
               throw new Exception("adssp.helpdesk.change_role.default_admin_alert");
            }

            TechnicianHandler.changeRoleID(technicianLoginId, roleId, new String(), isWorkgroupEnabled);
         }

         responseObj.put("sSTATUS", "adssp.helpdesk.change_role.successfully_changed_role");
         PaginatedList<Hashtable> pgList = (PaginatedList<Hashtable>)request.getSession().getAttribute("TECHNICIAN_PG_PROPS");
         List<Hashtable> techList = pgList.getListForCurrentPage();

         for (int i = 0; i < techList.size(); i++) {
            Hashtable technicianDetail = techList.get(i);
            String technicianDetailType = (String)technicianDetail.get("TECHNICIAN_TYPE");
            if (type.equalsIgnoreCase("TECHNICIAN_USER")) {
               if (technicianDetailType.equalsIgnoreCase("TECHNICIAN_USER")) {
                  Long technicianLoginIdx = Long.parseLong(request.getParameter("LOGIN_ID"));
                  Long techLoginId = (Long)technicianDetail.get("LOGIN_ID");
                  if (techLoginId.equals(technicianLoginIdx)) {
                     technicianDetail.put("ADMP_ROLE_ID", roleId);
                     technicianDetail.put("ADMP_ROLE_NAME", roleName);
                     break;
                  }
               }
            } else if (technicianDetailType.equalsIgnoreCase("TECHNICIAN_GROUP")) {
               String groupGUID = request.getParameter("GROUP_GUID");
               String techGroupGUID = (String)technicianDetail.get("OBJECT_GUID");
               String techDetDomainName = (String)technicianDetail.get("DOMAINNAME");
               if (groupGUID.equalsIgnoreCase(techGroupGUID) && domainName.equalsIgnoreCase(techDetDomainName)) {
                  technicianDetail.put("ADMP_ROLE_ID", roleId);
                  technicianDetail.put("ADMP_ROLE_NAME", roleName);
                  break;
               }
            }
         }

         if (com.manageengine.ads.fw.util.CommonUtil.isProductIntegrated()) {
            TechnicianHandler.syncTechnicianDetails();
         }
      } catch (Exception var18) {
         logger.log(Level.SEVERE, ":: Exception in changeTechnicianRole ::" + var18.getMessage());
         responseObj.put("eSTATUS", var18.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void deleteTechnician(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         Long loggedOnLoginId = AuthUtil.getUserCredential().getLoginId();
         String type = request.getParameter("TECHNICIAN_TYPE");
         String domainName = request.getParameter("DOMAIN_NAME");
         if (!type.equalsIgnoreCase("TECHNICIAN_USER")) {
            if (!PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
               logger.log(Level.SEVERE, "Attempting to delete GROUP_GUID in the domainName = " + domainName + " failed");
               throw new Exception("adssp.request.invalid.param.error");
            }

            String groupGUID = request.getParameter("GROUP_GUID");
            TechnicianHandler.deleteTechnicianGroup(groupGUID, domainName);
         } else {
            Long technicianLoginId = Long.parseLong(request.getParameter("LOGIN_ID"));
            if ((!CommonUtil.isADSSPDomain(domainName) || !ADSSPRoleHandler.isADSSPUser(technicianLoginId))
               && !PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
               logger.log(Level.SEVERE, "Attempting to delete Technician in the domainName = " + domainName + " failed");
               throw new Exception("adssp.request.invalid.param.error");
            }

            if (loggedOnLoginId.equals(technicianLoginId)) {
               throw new Exception("adssp.config.tech.error_cannot_delete_logon_user");
            }

            if (1L == technicianLoginId) {
               throw new Exception("adssp.helpdesk.delete_technician.cant_delete_default_admin");
            }

            if (technicianLoginId != null) {
               TechnicianHandler.changeTechnicianSchedulerProps(technicianLoginId);
            }

            String isEnrollUser = "false";
            if (!CommonUtil.isADSSPDomain(domainName)) {
               isEnrollUser = EnrollmentHandler.isEnrolled(technicianLoginId);
            }

            logger.log(Level.INFO, "domainName = " + domainName + " technicianLoginId = " + technicianLoginId + " isEnrollUser : " + isEnrollUser);
            if (isEnrollUser.equals("true")) {
               TechnicianHandler.removeTechnicianRole(technicianLoginId);
               logger.log(Level.INFO, "Changed the role to domain user from technician");
            } else if (!ADSSPUserHandler.deleteADSSPUser(technicianLoginId)) {
               throw new Exception("adssp.exception.java.unable_delete_user");
            }

            if (com.manageengine.ads.fw.util.CommonUtil.isProductIntegrated()) {
               TechnicianHandler.syncTechnicianDetails();
            }
         }

         responseObj.put("sSTATUS", "adssp.enrollment.AD_questions.question_deleted_successfully");
      } catch (Exception var9) {
         logger.log(Level.SEVERE, ":: Exception in deleteTechnician" + var9.getMessage());
         responseObj.put("eSTATUS", var9.getMessage());
      }

      setTechnicianDetailsInResponse(request, responseObj);
      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void addTechnician(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         String domainName = request.getParameter("DOMAIN_NAME");
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         Boolean isWorkgroupEnabled = ADSSPRoleHandler.isLocalUserPermissionEnabled((ArrayList)request.getSession().getAttribute("ROLES"))
            && Boolean.parseBoolean(request.getParameter("IS_WORKGROUP_ENABLED"));
         boolean isADSSPDomain = CommonUtil.isADSSPDomain(domainName);
         if ((!isADSSPDomain || !ADSSPRoleHandler.isADSSPUser(loginId)) && !PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
            logger.log(Level.SEVERE, "Attempting to add user in the domainName = " + domainName + " failed");
            responseObj.put("eSTATUS", "adssp.common.error.internal_error");
         } else {
            Long policyId = PolicyHandler.getTechnicianPolicyID();
            Long roleId = Long.parseLong(request.getParameter("ROLE_ID"));
            if (isADSSPDomain) {
               String loginName = request.getParameter("LOGIN_NAME");
               String password = request.getParameter("PASSWORD");
               password = ClientEncryptionHandler.getPlainText(password);
               JSONObject pwdCheckResult = PPEHandler.validatePasswordPolicy(password, "", policyId, loginName);
               boolean isValidPassword = pwdCheckResult.optBoolean("pwdCheckResult");
               if (isValidPassword) {
                  try {
                     TechnicianHandler.createADSSPTechnician(loginName, password, roleId, isWorkgroupEnabled);
                     responseObj.put("sSTATUS", "adssp.configuration.tech_success_user_created");
                  } catch (Exception var15) {
                     responseObj.put("eSTATUS", var15.getMessage());
                  }
               } else {
                  responseObj.put("eSTATUS", pwdCheckResult.optString("statusMsg", null));
               }
            } else {
               JSONArray selectedGroupGUIDList = new JSONArray(request.getParameter("SELECTED_GROUP_GUID_LIST"));
               JSONArray selectedUserList = new JSONArray(request.getParameter("SELECTED_USER_DN_LIST"));

               try {
                  TechnicianHandler.addDomainTechnician(domainName, selectedUserList, selectedGroupGUIDList, roleId, isWorkgroupEnabled);
                  responseObj.put("sSTATUS", "adssp.configuration.tech_success_user_created");
                  if (com.manageengine.ads.fw.util.CommonUtil.isProductIntegrated()) {
                     TechnicianHandler.syncTechnicianDetails();
                  }
               } catch (Exception var16) {
                  if (var16 instanceof NativeException) {
                     String exceptionMsg = ((NativeException)var16).getExceptionMsg();
                     responseObj.put("eSTATUS", SelfServiceUtil.getCustomizedError(exceptionMsg));
                  } else {
                     responseObj.put("eSTATUS", var16.getMessage());
                  }
               }
            }
         }
      } catch (Exception var17) {
         responseObj.put("eSTATUS", var17.getMessage());
         logger.log(Level.SEVERE, "Exception in addTechnician method. ", (Throwable)var17);
      }

      setTechnicianDetailsInResponse(request, responseObj);
      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void resetPassword(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      Credential credential = AuthUtil.getUserCredential();
      Long currentLoginId = credential.getLoginId();
      String domainName = credential.getDomainName();
      Long technicianLoginId = Long.parseLong(request.getParameter("LOGIN_ID"));
      Long policyId = PolicyHandler.getTechnicianPolicyID();

      try {
         if (!ADSSPRoleHandler.isDefaultAdmin(technicianLoginId) && currentLoginId != technicianLoginId && CommonUtil.isADSSPDomain(domainName)) {
            String password = request.getParameter("NEW_PASSWORD");
            password = ClientEncryptionHandler.getPlainText(password);
            String loginName = (String)AuthDBUtil.getObject("AaaLogin", "NAME", "LOGIN_ID", technicianLoginId);
            JSONObject pwdCheckResult = PPEHandler.validatePasswordPolicy(password, "", policyId, loginName);
            boolean isValidPassword = pwdCheckResult.optBoolean("pwdCheckResult");
            if (isValidPassword) {
               TechnicianHandler.resetPassword(technicianLoginId, password);
               responseObj.put("sSTATUS", "adssp.configuration.tech_success_password_updated");
            } else {
               responseObj.put("eSTATUS", pwdCheckResult.optString("statusMsg", null));
            }
         } else {
            responseObj.put("eSTATUS", "adssp.common.text.unexpected_error");
         }
      } catch (Exception var13) {
         responseObj.put("eSTATUS", var13.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public static void setTechnicianDetailsInResponse(HttpServletRequest request, JSONObject responseObj) throws Exception {
      Long loggedOnLoginId = AuthUtil.getUserCredential().getLoginId();
      JSONObject requestObject = new JSONObject();
      CommonUtil.parseRequest(request, requestObject);
      Hashtable technicianUserGroupDetails = TechnicianHandler.getTechnicianUsersGroups(loggedOnLoginId);
      ArrayList technicianDetail = (ArrayList)technicianUserGroupDetails.get("TECHNICIAN_USER_LIST");
      technicianDetail.addAll((ArrayList)technicianUserGroupDetails.get("TECHNICIAN_GROUP_LIST"));
      int pageSize = requestObject.optInt("PAGE_SIZE", 10);
      PaginatedList<Hashtable> pgList = new PaginatedList(technicianDetail, pageSize);
      String searchString = requestObject.optString("SEARCH_STRING").trim();
      if (!searchString.isEmpty()) {
         JSONObject searchDetails = new JSONObject(searchString);
         Hashtable searchDet = new Hashtable();
         searchDet.put("NAME", searchDetails.get("NAME"));
         searchDet.put("ADMP_ROLE_ID", searchDetails.get("ADMP_ROLE_ID"));
         searchDet.put("DOMAINNAME", searchDetails.optString("DOMAINNAME", null));
         searchDet.put("TECHNICIAN_TYPE", searchDetails.optString("TECHNICIAN_TYPE", null));
         searchDet.put("USER_STATUS", searchDetails.optString("USER_STATUS", null));
         pgList.searchList(searchDet);
      }

      PaginatedList.doPaginate(pgList, requestObject);
      responseObj.put("NAVIGATION_PARAMS", PaginatedList.getNavigationParams(pgList));
      responseObj.put("CURRENT_PAGE", pgList.getCurrentPage());
      responseObj.put("TECHNICIAN_DETAIL", pgList.getListForCurrentPage());
      request.getSession().setAttribute("TECHNICIAN_PG_PROPS", pgList);
      responseObj.put("TECHNICIAN_USER_GUID_MAP", technicianUserGroupDetails.get("TECHNICIAN_USER_GUID_MAP"));
      responseObj.put("TECHNICIAN_GROUP_GUID_MAP", technicianUserGroupDetails.get("TECHNICIAN_GROUP_GUID_MAP"));
   }

   public void getTechnicianGeneralSettings(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      JSONObject responseObject = new JSONObject();

      try {
         if (ADSSPRoleHandler.isADSSPUser(AuthUtil.getUserCredential().getLoginId())) {
            Long policyId = PolicyHandler.getTechnicianPolicyID();
            JSONObject generalSettings = MFAUtil.getRequiredPCValues(
               policyId, new JSONArray().put("HIDE_CAPTCHA_SELFSERVICE").put("PREVENT_COPY_PASTE"), "SSPSecurity"
            );
            generalSettings.put(
               "HIDE_CAPTCHA_SELFSERVICE",
               generalSettings.get("HIDE_CAPTCHA_SELFSERVICE").equals(Long.toString(PasswordSelfServiceConstants.CHANGE_PASSWORD_PAGE_CAPTCHA_VALUE))
                  ? "1"
                  : "0"
            );
            responseObject.put("TECHNICIAN_GENERAL_SETTINGS", generalSettings);
            responseObject.put("BLOCKING_DETAILS", MFAConfigurationHandler.getBlockingSettings(policyId));
         } else {
            responseObject.put("eSTATUS", "adssp.common.error.access_denied");
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "MFAConfigServlet :: getTechnicianGeneralSettings :: Exception  - ", (Throwable)var6);
         responseObject.put("eSTATUS", var6.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void setTechnicianGeneralSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();

      try {
         JSONObject requestObject = new JSONObject();
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         CommonUtil.parseRequest(request, requestObject);
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         Long policyId = PolicyHandler.getTechnicianPolicyID();
         if (ADSSPRoleHandler.isADSSPUser(loginId)) {
            if (requestObject.has("TECHNICIAN_GENERAL_SETTINGS")) {
               JSONObject generalSettings = new JSONObject(requestObject.optString("TECHNICIAN_GENERAL_SETTINGS", null));
               generalSettings.put(
                  "HIDE_CAPTCHA_SELFSERVICE",
                  generalSettings.optString("HIDE_CAPTCHA_SELFSERVICE", "0").equals("1")
                     ? Long.toString(PasswordSelfServiceConstants.CHANGE_PASSWORD_PAGE_CAPTCHA_VALUE)
                     : "0"
               );
               generalSettings.put("PREVENT_COPY_PASTE", generalSettings.optString("PREVENT_COPY_PASTE", "0"));
               MFAUtil.setRequestedPCValues(policyId, "SSPSecurity", generalSettings);
            }

            if (requestObject.has("BLOCKING_DETAILS")) {
               MFAConfigurationHandler.setBlockingSettings(new JSONObject(requestObject.optString("BLOCKING_DETAILS")).put("POLICY_ID", policyId));
            }

            responseObject.put("sSTATUS", rb.getString("ads.admin.logonsettings.message.success"));
         } else {
            responseObject.put("eSTATUS", "adssp.common.error.access_denied");
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "MFAConfigServlet :: setTechnicianGeneralSettings :: Exception  - ", (Throwable)var9);
         responseObject.put("eSTATUS", var9.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }
}
