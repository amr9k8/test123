package com.manageengine.adssp.server.selfservice.changepassword;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.webclient.util.CustomScript;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.admin.PersonalizeHandler;
import com.manageengine.adssp.server.authentication.ADAuthHandler;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.layout.SULayoutHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.notifications.PolicyNotifications;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.layout.SelfUpdateHandler;
import com.manageengine.adssp.server.selfservice.passwordsync.SSPSelfServiceQueueHandler;
import com.manageengine.adssp.server.selfservice.pss.PasswordSelfServiceConstants;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMEntityMappedAppsHandler;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.NonADHandler;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class ChangePasswordHandler {
   private static String changePassword = "ChangePassword";

   public static void getPasswordConstraints(JSONObject requestObject, JSONObject responseObject) throws Exception {
      try {
         HttpSession session = (HttpSession)requestObject.opt("SESSION");
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         String userName = "";
         String domainName = "";
         Long policyId = 0L;
         String pssOperation = (String)session.getAttribute("PSS_OPERATION");
         boolean isUMCP = pssOperation != null && pssOperation.equalsIgnoreCase("umcp");
         Boolean isAdminForceChangePassword = Boolean.TRUE.equals(session.getAttribute("FORCE_LOGIN_CHANGE_PASSWORD"));
         Boolean isPolicyPresent = false;
         if (!LicenseManager.getInstance().isModuleLicensed(LicenseManager.TOTAL_COMPONENTS.get(2)) && !isAdminForceChangePassword) {
            responseObject.put("IS_LICENSE_ERROR", true);
            responseObject.put("SHOW_PASSWORD_POLICY", false);
         } else {
            if (isUMCP) {
               userName = (String)session.getAttribute("LOGIN_NAME");
               domainName = (String)session.getAttribute("DOMAIN_NAME");
               if (userName == null || domainName == null) {
                  return;
               }

               loginId = UserUtil.getLoginId(userName, domainName);
               if (loginId != null) {
                  responseObject.put("IS_UMCP", true);
                  if ("ADSelfService Plus Authentication".equalsIgnoreCase(domainName)) {
                     policyId = PolicyHandler.getTechnicianPolicyID();
                     isPolicyPresent = policyId != null;
                     if (isAdminForceChangePassword) {
                        responseObject.put("PHOTO_PATH", requestObject.optString("CONTEXT_PATH") + "/webclient/images/default-user-photo.png");
                        responseObject.put("IS_PHOTO_EXISTS", false);
                        responseObject.put("IS_DEFAULT_ADMIN", loginId == TechnicianUtil.getDefaultAdminLoginId());
                        responseObject.put("DOMAIN_NAME", domainName);
                        responseObject.put("WELCOME_NAME", userName);
                        responseObject.put("FLAT_UI_THEME", "darkgray");
                     }
                  } else {
                     JSONObject personalizeSettings = PersonalizeHandler.getUserPersonalizedSettings(loginId);
                     responseObject.put("WELCOME_NAME", personalizeSettings.optString("WELCOME_NAME"));
                     responseObject.put("FLAT_UI_THEME", personalizeSettings.optString("FLAT_UI_THEME"));
                     responseObject.put("IS_DEFAULT_ADMIN", false);
                     policyId = CommonUtil.getPolicyId(domainName, userName);
                     isPolicyPresent = policyId != null;
                     String[] attribs = new String[]{"objectGUID", "distinguishedName"};
                     Properties userProps = UserUtil.getUserObjectDetails(userName, domainName, attribs);
                     Long layoutId = SULayoutHandler.getLayoutID(policyId);
                     if (layoutId > 0L) {
                        JSONObject layoutProps = new JSONObject();
                        layoutProps.put("LAYOUT_ID", layoutId);
                        layoutProps.put("ADMIN_VIEW", false);
                        layoutProps.put("DOMAIN_NAME", domainName);
                        layoutProps.put("LOGIN_ID", loginId);
                        JSONObject layoutDetails = SULayoutHandler.getLayoutDetails(layoutProps, ResourceBundleMgr.getInstance().getBundle(requestObject));
                        JSONObject json = layoutDetails.getJSONObject("nonCustomFields");
                        String jpegPhotoAttrib = Integer.toString(1957);
                        boolean isJPEGPhoto = json.has(jpegPhotoAttrib);
                        String photoAttrib = isJPEGPhoto && json.optString(jpegPhotoAttrib, null).equals("1") ? "jpegPhoto" : "thumbnailPhoto";
                        if (userProps.containsKey(attribs[0]) && userProps.containsKey(attribs[1])) {
                           SelfUpdateHandler.setPhotoPathInResponse(
                              requestObject, responseObject, userProps.getProperty(attribs[0]), userProps.getProperty(attribs[1]), domainName, photoAttrib
                           );
                        }
                     }
                  }
               }
            } else if (!ADSSPRoleHandler.isTechnician(loginId) && !LicenseUtil.isUserLicensedForSSPR(loginId)) {
               responseObject.put("IS_LICENSE_ERROR", true);
               responseObject.put("SHOW_PASSWORD_POLICY", false);
            } else {
               Properties prop = ADAuthHandler.getLoginUserDetails(loginId);
               userName = (String)prop.get("LOGIN_NAME");
               domainName = (String)prop.get("LOGIN_DOMAIN_NAME");
               policyId = (Long)session.getAttribute("POLICY_ID");
               isPolicyPresent = policyId != null;
            }

            String isRedirectionEnabled = ADSSPPersUtil.getSyMParameter("REDIRECT_TO_DEFAULT_TAB");
            responseObject.put("REDIRECT_TO_DEFAULT_TAB", StringUtil.isEmpty(isRedirectionEnabled) ? true : Boolean.parseBoolean(isRedirectionEnabled));
            responseObject.put("DOMAIN_USER_NAME", userName);
            responseObject.put("DOMAIN_NAME", domainName);
            if (LicenseManager.getInstance().isModuleLicensed(LicenseManager.TOTAL_COMPONENTS.get(2))) {
               setCommonProps(requestObject, userName, domainName, loginId, policyId, responseObject, "changePassword");
            }

            responseObject.put("SHOW_PASSWORD_POLICY", isPolicyPresent || !responseObject.optString("DOMAIN_PASSWORD_POLICY").isEmpty());
         }
      } catch (Exception var21) {
         responseObject.put("eSTATUS", var21.getMessage());
         var21.printStackTrace();
      }
   }

   public static void failureNotification(JSONObject requestObject, String changeFailureHosts, String domainName, String userName, Long policyId) throws Exception {
      Hashtable keyPairValue = new Hashtable();
      ADSSPResourceBundle adminRb = ResourceBundleMgr.getInstance().getBundle();
      keyPairValueData(requestObject, keyPairValue);
      keyPairValue.put("accounts", changeFailureHosts);
      keyPairValue.put("action", adminRb.getString("adssp.domain_user.change_pwd.title"));
      keyPairValue.put("actionPhrase", adminRb.getString("adssp.notification.actio.change_pwd_fail_admin"));
      keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(requestObject, 1L));
      PolicyNotifications.sendMailToAdmin(domainName, userName, policyId, keyPairValue, "CHANGE_PASSWORD", false);
   }

   public static void changePassword(HttpServletRequest request, JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      boolean isFailed = false;
      boolean isValidPassword = false;
      Properties prop = ADAuthHandler.getLoginUserDetails(loginId);
      String userName = (String)prop.get("LOGIN_NAME");
      String domainName = (String)prop.get("LOGIN_DOMAIN_NAME");
      JSONObject status = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      Long captchaBitValueForCPP = PasswordSelfServiceConstants.CHANGE_PASSWORD_PAGE_CAPTCHA_VALUE;
      Long policyId = (Long)session.getAttribute("POLICY_ID");
      String isPSOnSuccessEnabled = MFAUtil.getRequiredPCValue(policyId, "PWD_SYNC_ON_SUCCESS", "SSPPolicyGeneral");
      requestObject.put("SHOW_DOMAIN_INFO", (String)session.getAttribute("SHOW_DOMAIN_INFO"));
      JSONObject pwdCheckResult = new JSONObject();
      Criteria c = new Criteria(new Column("SSPSecurity", "POLICY_ID"), policyId, 0);
      Long captchaBitValueInDB = (Long)DBUtil.getColumnValue("SSPSecurity", "HIDE_CAPTCHA_SELFSERVICE", c);
      if ((captchaBitValueInDB & captchaBitValueForCPP) != 0L || SelfServiceUtil.validateCaptcha(requestObject, responseObject)) {
         try {
            Boolean isUserLicensed = LicenseUtil.isUserLicensedForSSPR(loginId);
            if (LicenseManager.getInstance().isModuleLicensed(LicenseManager.TOTAL_COMPONENTS.get(2)) && isUserLicensed) {
               String newPassword = requestObject.optString("NEW_PASSWORD", null);
               String oldPassword = requestObject.optString("OLD_PASSWORD", null);
               pwdCheckResult = PPEHandler.validatePasswordPolicy(
                  requestObject.optString("NEW_PASSWORD", null), requestObject.optString("OLD_PASSWORD", null), policyId, userName
               );
               if (pwdCheckResult.optBoolean("pwdCheckResult")) {
                  isValidPassword = true;
                  JSONArray cols = new JSONArray();
                  cols.put("HIDE_LINK_ACCOUNTS");
                  cols.put("MAKE_AD_OPTIONAL");
                  JSONObject vals = MFAUtil.getRequiredPCValues(policyId, cols, "SSPPolicyGeneral");
                  if (requestObject.optString("AD").equals("enable")
                     || vals.optString("HIDE_LINK_ACCOUNTS").equals("1")
                     || !vals.optString("MAKE_AD_OPTIONAL").equals("1")) {
                     changePassword(session, userName, domainName, oldPassword, newPassword, false);
                     requestObject.put("statusMsg", "adssp.domain_user.change_pwd.status_msg_success_changed");
                     SelfServiceUtil.addAudit(requestObject, loginId, "audit.action.change_pwd", new Integer(1), "adssp.common.text.success");
                  }
               }
            } else {
               responseObject.put("IS_LICENSE_ERROR", true);
            }
         } catch (Exception var23) {
            responseObject.put("eSTATUS", SelfServiceUtil.getCustomizedError(var23.getMessage()));
            String auditMsg = "specified_network_password_not_correct".equals(var23.getMessage())
               ? "adssp.custom.error.text.old_pwd_is_incorrect"
               : var23.getMessage();
            SelfServiceUtil.addAudit(requestObject, loginId, "audit.action.change_pwd", new Integer(0), auditMsg);
            isFailed = true;
         }

         if ((isPSOnSuccessEnabled.equals("0") || !isFailed) && isValidPassword) {
            requestObject.put("isADChangePwdFailed", isFailed);
            postAction(requestObject, policyId, domainName, userName);
            session.setAttribute("changeSuccess", rb.getString("adssp.domain_user.change_pwd.status_msg_success_changed"));
            JSONObject nonADStatus = requestObject.optJSONObject("NONAD_STATUS");
            SelfServiceUtil.addPwdSyncAudit(loginId, UserUtil.getUserId(userName, domainName), "audit.action.change_pwd", nonADStatus, requestObject);
         }

         if (isFailed) {
            JSONObject adMsg = new JSONObject();
            JSONObject adStatus = new JSONObject();
            adMsg.put("eSTATUS", "failure");
            adMsg.put("DISPLAY_MESSAGE", responseObject.optString("eSTATUS"));
            adStatus.put(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"), adMsg);
            status.append("STATUS", adStatus);
            if (requestObject.has("NONAD_STATUS")) {
               status.append("STATUS", requestObject.getJSONObject("NONAD_STATUS"));
            }

            requestObject.put("STATUS", status);
         }

         if (requestObject.has("STATUS")) {
            JSONObject statusObj = requestObject.getJSONObject("STATUS");
            if (statusObj.has("STATUS")) {
               sendFailureMail(requestObject, statusObj, domainName, userName, policyId, rb);
            }
         }

         if (!isValidPassword) {
            responseObject.put("eSTATUS", pwdCheckResult.optString("statusMsg", null));
            SelfServiceUtil.addAudit(requestObject, loginId, "audit.action.change_pwd", 0, pwdCheckResult.optString("statusMsg", null));
         }

         if (isValidPassword) {
            setResultPageResponse(userName, domainName, requestObject, responseObject);
         }
      }
   }

   private static void setCaptchaProps(Long policyId, JSONObject responseObject) {
      Long captchaBitValueForCPP = null;
      if (policyId != PolicyHandler.getTechnicianPolicyID()) {
         captchaBitValueForCPP = PasswordSelfServiceConstants.CHANGE_PASSWORD_PAGE_CAPTCHA_VALUE;
      } else {
         captchaBitValueForCPP = PasswordSelfServiceConstants.CHANGE_PASSWORD_PAGE_CAPTCHA_VALUE;
      }

      Criteria c = new Criteria(new Column("SSPSecurity", "POLICY_ID"), policyId, 0);
      Long captchaBitValueInDB = (Long)DBUtil.getColumnValue("SSPSecurity", "HIDE_CAPTCHA_SELFSERVICE", c);
      String showAudCap = ADSSPPersUtil.getSyMParameter("audioCaptcha");
      responseObject.put("CAPTCHA", captchaBitValueInDB != null ? (captchaBitValueInDB & captchaBitValueForCPP) == 0L : false);
      responseObject.put("ENABLE_AUDIO_CAPTCHA", showAudCap != null && showAudCap.equalsIgnoreCase("true"));
   }

   public static void setCommonProps(
      JSONObject requestObject, String userName, String domainName, Long loginId, Long policyId, JSONObject responseObject, String operation
   ) throws Exception {
      JSONArray cols = new JSONArray();
      cols.put("HIDE_LINK_ACCOUNTS");
      cols.put("MAKE_AD_OPTIONAL");
      cols.put("DESELECT_PWD_SYNC_BY_DEFAULT");
      setCaptchaProps(policyId, responseObject);
      String isShowDomainInfo = MFAUtil.getRequiredPCValue(policyId, "SHOW_DOMAIN_INFO", "SSPSecurity");
      JSONObject vals = MFAUtil.getRequiredPCValues(policyId, cols, "SSPPolicyGeneral");
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      boolean isUMCP = session.getAttribute("PSS_OPERATION") != null && ((String)session.getAttribute("PSS_OPERATION")).equalsIgnoreCase("umcp");
      String isADOptional = "0";
      if (!isUMCP) {
         isADOptional = vals.optString("MAKE_AD_OPTIONAL", isADOptional);
      }

      if (ADSSPRoleHandler.isADSSPUser(loginId)) {
         JSONObject passSyncAccountsLists = new JSONObject().put("ACCOUNTS_LIST", new JSONArray());
         session.setAttribute("ACCOUNTS_LIST", passSyncAccountsLists);
      } else {
         responseObject.put(
            "ACCOUNTS_LIST",
            SelfServiceUtil.getMatchedAccountsList(
               IDMEntityMappedAppsHandler.getMappedUserAccounts(policyId, ADSSPUserHandler.getLogonUserDetails(loginId), operation),
               ResourceBundleMgr.getInstance().getBundle(requestObject)
            )
         );
         JSONObject passSyncAccountsLists = new JSONObject().put("ACCOUNTS_LIST", responseObject.get("ACCOUNTS_LIST"));
         session.setAttribute("ACCOUNTS_LIST", passSyncAccountsLists);
      }

      responseObject.put("HIDE_LINK_ACCOUNTS", vals.optString("HIDE_LINK_ACCOUNTS", "0"));
      responseObject.put("MAKE_AD_OPTIONAL", isADOptional);
      responseObject.put("DESELECT_PWD_SYNC_BY_DEFAULT", vals.optString("DESELECT_PWD_SYNC_BY_DEFAULT", "0"));
      responseObject.put("POLICY_ID", policyId);
      responseObject.put("DOMAIN_USER_NAME", userName);
      responseObject.put("DOMAIN_NAME", domainName);
      session.setAttribute("SHOW_DOMAIN_INFO", isShowDomainInfo);
      if (isShowDomainInfo.equals("1")) {
         String domainDisplayName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DISPLAY_NAME");
         responseObject.put("DOMAIN_DISPLAY_NAME", domainDisplayName);
      }

      if (ADSSPRoleHandler.isDomainUserTechnician(loginId) && policyId == null) {
         responseObject.put("DOMAIN_PASSWORD_POLICY", SelfServiceUtil.getPwdPolicy(requestObject, userName, domainName));
      } else {
         JSONObject passwordProperties = SelfServiceUtil.getPasswordProperties(userName, domainName, policyId, requestObject, true);
         responseObject.put("PASSWORD_PROPS", passwordProperties);
         if (!passwordProperties.getJSONObject("PASSWORD_STRENGTHENER").optString("SHOW_POLICY_REQUIREMENTS_Custom", null).equals("1")) {
            responseObject.put("DOMAIN_PASSWORD_POLICY", SelfServiceUtil.getPwdPolicy(requestObject, userName, domainName));
         }
      }
   }

   public static void changePassword(HttpSession session, String userName, String domainName, String oldPassword, String newPassword, boolean isUMCP) throws Exception {
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      Long policyId = (Long)session.getAttribute("POLICY_ID");

      try {
         if (isUMCP) {
            loginId = UserUtil.getLoginId(userName, domainName);
         }

         String sid = UserUtil.getSID(domainName, userName);
         if (sid == null) {
            String errMsg = !ADHandler.CheckServerStatus(domainName, new Long(1L))
               ? "adssp.error.native.domainutil.servers_not_operational"
               : "adssp.reset_unlock.accounts.rp_ua.error_incomplete_data";
            throw new ADSSPException(errMsg);
         }

         SSPSelfServiceQueueHandler.addOperationToQueue(userName, domainName, changePassword);
         Hashtable userDetails = new Hashtable();
         String userDN = (String)session.getAttribute("USER_DN");
         if (userDN == null) {
            userDN = UserUtil.getUserDNFrmDB(domainName, userName);
         }

         userDetails.put("USER_NAME", userName);
         userDetails.put("USER_DN", userDN);
         userDetails.put("USER_SID", sid);
         userDetails.put("OLD_PASSWORD", oldPassword);
         userDetails.put("NEW_PASSWORD", newPassword);
         userDetails.put("DOMAIN_NAME", domainName);
         if (policyId != null) {
            userDetails.put("POLICY_ID", policyId);
         }

         JSONArray colNames = new JSONArray();
         colNames.put("UPDATE_ALL_DC");
         JSONObject colValues = MFAUtil.getRequiredPCValues(policyId, colNames, "SSPPolicyGeneral");
         String updateInAllDCs = colValues.optString("UPDATE_ALL_DC");
         if (isUMCP) {
            ADHandler.userMustChangePassword(loginId, updateInAllDCs, userDetails);
         } else {
            ADHandler.changePassword(loginId, updateInAllDCs, userDetails);
         }

         Hashtable<String, String> pwdDetails = new Hashtable<>();
         pwdDetails.put("TEMP_PWD", "-");
         UserUtil.setUserPersonal(loginId, pwdDetails);
         PPEHandler.updatePasswordHistory(loginId, (String)userDetails.get("NEW_PASSWORD"), policyId);
         if (isUMCP && session.getAttribute("IS_UMCP_REQUEST") != null) {
            session.removeAttribute("IS_UMCP_REQUEST");
         }
      } catch (NativeException var19) {
         throw new Exception(var19.getExceptionMsg());
      } catch (Exception var20) {
         throw new Exception(var20.getMessage());
      } finally {
         SSPSelfServiceQueueHandler.deleteFromSelfServiceQueue(userName, domainName, changePassword);
      }
   }

   public static void keyPairValueData(JSONObject requestObject, Hashtable keyPairValue) throws Exception {
      keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(requestObject, null));
      String ipAddress = requestObject.optString("IP_ADDRESS", null);
      JSONObject result = CommonUtil.getHostDetails(requestObject, ipAddress);
      keyPairValue.put("hostName", result.get("host"));
      keyPairValue.put("ipAddress", result.get("ip"));
      keyPairValue.put("accessURL", AccessURLHandler.getAccessURL());
      if (requestObject.optBoolean("IS_NATIVE_APP") && requestObject.has("DEVICE_ID")) {
         keyPairValue.put("EXEMPTED_DEVICE", requestObject.optString("DEVICE_ID", null));
      }
   }

   public static void postAction(JSONObject requestObject, Long policyId, String domainName, String loginName) throws Exception {
      Boolean isFailed = requestObject.optBoolean("isADChangePwdFailed", false);
      JSONObject status = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
      String changeSuccessHosts = "";
      if (requestObject.optString("AD").equals("enable") && !isFailed) {
         JSONObject adStatus = ADChangePassword(requestObject, policyId, loginName);
         status.append("STATUS", adStatus);
         String adName = rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory");
         if (adStatus.has(adName)) {
            JSONObject changeADPswdStatus = adStatus.getJSONObject(adName);
            changeSuccessHosts = changeSuccessHosts + (changeADPswdStatus.has("sSTATUS") ? adName : "");
         }
      }

      JSONObject nonADStatus = nonAdChangePassword(requestObject, policyId, loginName);
      status.append("STATUS", nonADStatus);
      if (nonADStatus != null && nonADStatus.length() > 0) {
         Iterator it = nonADStatus.keys();

         while (it.hasNext()) {
            String cId = it.next().toString();
            JSONObject pwdSyncStatus = nonADStatus.getJSONObject(cId);
            String hostName = pwdSyncStatus.optString("HOST_NAME", null);
            changeSuccessHosts = changeSuccessHosts + (pwdSyncStatus.has("sSTATUS") ? ("".equals(changeSuccessHosts) ? hostName : "," + hostName) : "");
         }
      }

      if (!changeSuccessHosts.equals("")) {
         Hashtable keyPairValue = new Hashtable();
         keyPairValueData(requestObject, keyPairValue);
         String password = requestObject.optString("NEW_PASSWORD", null);
         keyPairValue.put("password", password);
         keyPairValue.put("accounts", changeSuccessHosts);
         keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(requestObject, null));
         String ipAddress = requestObject.optString("IP_ADDRESS", "");
         JSONObject result = CommonUtil.getHostDetails(requestObject, ipAddress);
         keyPairValue.put("hostName", result.optString("host"));
         keyPairValue.put("ipAddress", result.optString("ip"));
         keyPairValue.put("accounts", changeSuccessHosts);
         keyPairValue.put("accessURL", AccessURLHandler.getAccessURL());
         if (requestObject.optBoolean("IS_NATIVE_APP") && requestObject.has("DEVICE_ID")) {
            keyPairValue.put("EXEMPTED_DEVICE", requestObject.optString("DEVICE_ID", null));
         }

         ArrayList nIds = new ArrayList();
         nIds.add(3L);
         nIds.add(8L);
         nIds.add(12L);
         PolicyNotifications.sendNotification(domainName, loginName, policyId, nIds, keyPairValue);
         ADSSPResourceBundle adminRb = ResourceBundleMgr.getInstance().getBundle();
         keyPairValue.put("action", adminRb.getString("adssp.domain_user.change_pwd.title"));
         keyPairValue.put("actionPhrase", adminRb.getString("adssp.notification.actio.change_pwd_admin"));
         keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(requestObject, 1L));
         PolicyNotifications.sendMailToAdmin(domainName, loginName, policyId, keyPairValue, "CHANGE_PASSWORD", true);
      }

      requestObject.put("STATUS", status);
   }

   public static JSONObject nonAdChangePassword(JSONObject requestObject, Long policyId, String loginName) throws Exception {
      JSONArray list = new JSONArray();
      long loginId = 0L;
      IDMAPIFactory.getInstance();
      Long dirTypeId = IDMAPIFactory.getIdmApplicationsImpl().getDefaultDirectoryTypeId();
      String newPassword = requestObject.optString("NEW_PASSWORD", null);
      String oldPassword = requestObject.optString("OLD_PASSWORD", null);
      String hideLinkAccounts = MFAUtil.getRequiredPCValue(policyId, "HIDE_LINK_ACCOUNTS", "SSPPolicyGeneral");
      HttpSession session = (HttpSession)requestObject.get("SESSION");
      JSONObject nonADStatus = new JSONObject();
      if (requestObject.has("umcp")) {
         loginId = requestObject.getLong("LOGIN_ID");
      } else {
         loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      }

      if (requestObject.has("hostlist")) {
         JSONArray hostlist = new JSONArray(requestObject.optString("hostlist", null));
         JSONObject accountListData = (JSONObject)session.getAttribute("ACCOUNTS_LIST");
         JSONArray hostListData = accountListData.getJSONArray("ACCOUNTS_LIST");
         List hostIdsForPolicy = new ArrayList();

         for (int i = 0; i < hostListData.length(); i++) {
            JSONObject hostIds = hostListData.getJSONObject(i);
            hostIdsForPolicy.add(hostIds.getLong("SERVER_VALUE"));
         }

         for (int listcount = 0; listcount < hostlist.length(); listcount++) {
            long hostId = hostlist.getLong(listcount);
            if (hostIdsForPolicy.contains(hostId)) {
               list.put(hostId);
            }
         }

         if (list.length() != 0) {
            nonADStatus = NonADHandler.changePassword(loginName, newPassword, list, loginId, dirTypeId);
         }
      } else if (hideLinkAccounts.equals("1")) {
         nonADStatus = NonADHandler.changePassword(policyId, loginName, newPassword, loginId, dirTypeId);
      }

      requestObject.put("NONAD_STATUS", nonADStatus);
      return nonADStatus;
   }

   public static void setResultPageResponse(String userName, String domainName, JSONObject requestObject, JSONObject responseObject) throws Exception {
      JSONObject result = requestObject.getJSONObject("STATUS");
      JSONArray rpStatus = result.optJSONArray("STATUS");
      JSONArray succeededAccounts = new JSONArray();
      JSONArray failedAccounts = new JSONArray();
      String isShowDomainInfo = requestObject.optString("SHOW_DOMAIN_INFO");
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
      if (rpStatus != null) {
         for (int i = 0; i < rpStatus.length(); i++) {
            JSONObject statusDetail = rpStatus.getJSONObject(i);
            Iterator it = statusDetail.keys();

            while (it.hasNext()) {
               String provider = (String)it.next();
               JSONObject providerDetails = statusDetail.getJSONObject(provider);
               JSONObject tmp = new JSONObject();
               if (providerDetails.has("HOST_NAME")) {
                  tmp.put("DOMAIN_DISPLAY_NAME", providerDetails.optString("HOST_NAME", null));
               } else if (isShowDomainInfo.equals("1")) {
                  String domainDisplayName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DISPLAY_NAME");
                  tmp.put("DOMAIN_DISPLAY_NAME", domainDisplayName);
               }

               tmp.put("DOMAIN_USER_NAME", providerDetails.optString("DOMAIN_USER_NAME", userName));
               tmp.put("DISPLAY_MESSAGE", providerDetails.optString("DISPLAY_MESSAGE"));
               tmp.put("PROVIDER_NAME", provider);
               if (providerDetails.has("eSTATUS")) {
                  failedAccounts.put(tmp);
                  if (provider.equalsIgnoreCase(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"))
                     && tmp.optString("DISPLAY_MESSAGE").equalsIgnoreCase("adssp.error.native.reset.password_policy")) {
                     tmp.put("DOMAIN_PASSWORD_POLICY", SelfServiceUtil.getPwdPolicy(requestObject, userName, domainName));
                  }
               } else {
                  succeededAccounts.put(tmp);
               }
            }
         }
      }

      responseObject.put("SUCCEEDED_ACCOUNTS", succeededAccounts);
      responseObject.put("FAILED_ACCOUNTS", failedAccounts);
   }

   public static JSONObject ADChangePassword(JSONObject requestObject, Long policyId, String loginName) throws Exception {
      JSONObject adMsg = new JSONObject();
      JSONObject adStatus = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);

      try {
         String newPassword = requestObject.optString("NEW_PASSWORD", null);
         JSONObject customScriptValues = AdvancedPolicyHandler.getCustomScriptValues(policyId, 1L);
         if ("1".equals(customScriptValues.get("isEnabled"))) {
            Hashtable keyPairValue = new Hashtable();
            keyPairValue.put("userName", loginName);
            keyPairValue.put("password", newPassword);
            CustomScript.runCustomScript((String)customScriptValues.get("scriptCommand"), keyPairValue);
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      adMsg.put("sSTATUS", "success");
      adMsg.put("DISPLAY_MESSAGE", requestObject.optString("statusMsg"));
      adStatus.put(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"), adMsg);
      return adStatus;
   }

   public static void userMustChangePassword(HttpServletRequest request, JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = request.getSession();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      boolean isFailed = false;
      boolean isValidPassword = false;
      String isPSOnSuccessEnabled = "0";
      String domainName = (String)session.getAttribute("DOMAIN_NAME");
      String loginName = (String)session.getAttribute("LOGIN_NAME");
      JSONObject status = new JSONObject();
      JSONObject pwdCheckResult = new JSONObject();
      Long policyId = CommonUtil.getPolicyId(domainName, loginName);
      Long loginId = UserUtil.getLoginId(loginName, domainName);
      Boolean isTechnicianWithoutPol = policyId == null && ADSSPRoleHandler.isTechnician(loginId);
      requestObject.put("SHOW_DOMAIN_INFO", (String)session.getAttribute("SHOW_DOMAIN_INFO"));
      Long captchaBitValueForCPP = PasswordSelfServiceConstants.CHANGE_PASSWORD_PAGE_CAPTCHA_VALUE;
      Criteria c = new Criteria(new Column("SSPSecurity", "POLICY_ID"), policyId, 0);
      Long captchaBitValueInDB = (Long)DBUtil.getColumnValue("SSPSecurity", "HIDE_CAPTCHA_SELFSERVICE", c);
      if ((isTechnicianWithoutPol || (captchaBitValueInDB & captchaBitValueForCPP) != 0L || SelfServiceUtil.validateCaptcha(requestObject, responseObject))
         && domainName != null
         && loginName != null
         && (policyId != null || isTechnicianWithoutPol)
         && loginId != null) {
         requestObject.put("umcp", true);
         requestObject.put("LOGIN_ID", loginId);

         try {
            String newPassword = requestObject.optString("NEW_PASSWORD", null);
            String oldPassword = requestObject.optString("OLD_PASSWORD", null);
            if (policyId != null) {
               isPSOnSuccessEnabled = MFAUtil.getRequiredPCValue(policyId, "PWD_SYNC_ON_SUCCESS", "SSPPolicyGeneral");
               pwdCheckResult = PPEHandler.validatePasswordPolicy(newPassword, oldPassword, policyId, loginName);
            }

            if (pwdCheckResult.optBoolean("pwdCheckResult") || isTechnicianWithoutPol) {
               isValidPassword = true;
               changePassword(session, loginName, domainName, oldPassword, newPassword, true);
               if (loginId != 0L) {
                  SelfServiceUtil.addAudit(requestObject, loginId, "adssp.audit.change_pwd.umcp", 1, "adssp.common.text.success");
               } else {
                  session.setAttribute("isUMCPYetToBeAudited", "true");
               }
            }
         } catch (Exception var20) {
            var20.printStackTrace();
            responseObject.put("eSTATUS", SelfServiceUtil.getCustomizedError(var20.getMessage()));
            String auditMsg = "specified_network_password_not_correct".equals(var20.getMessage())
               ? "adssp.custom.error.text.old_pwd_is_incorrect"
               : var20.getMessage();
            SelfServiceUtil.addAudit(requestObject, loginId, "adssp.audit.change_pwd.umcp", 0, auditMsg);
            isFailed = true;
         }

         if ((isPSOnSuccessEnabled.equals("0") || !isFailed) && isValidPassword && policyId != null) {
            requestObject.put("isADChangePwdFailed", isFailed);
            postAction(requestObject, policyId, domainName, loginName);
            session.setAttribute("changeSuccess", rb.getString("adssp.domain_user.change_pwd.status_msg_success_changed"));
            JSONObject nonADStatus = requestObject.optJSONObject("NONAD_STATUS");
            SelfServiceUtil.addPwdSyncAudit(loginId, UserUtil.getUserId(loginName, domainName), "adssp.audit.change_pwd.umcp", nonADStatus, requestObject);
         } else if (!isFailed && isValidPassword && isTechnicianWithoutPol) {
            JSONObject adMsg = new JSONObject();
            JSONObject adStatus = new JSONObject();
            adMsg.put("sSTATUS", "success");
            adMsg.put("DISPLAY_MESSAGE", requestObject.optString("statusMsg"));
            adStatus.put(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"), adMsg);
            status.append("STATUS", adStatus);
            requestObject.put("STATUS", status);
         }

         if (isFailed) {
            JSONObject adMsg = new JSONObject();
            JSONObject adStatus = new JSONObject();
            adMsg.put("eSTATUS", "failure");
            adMsg.put("DISPLAY_MESSAGE", responseObject.optString("eSTATUS"));
            adStatus.put(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"), adMsg);
            status.append("STATUS", adStatus);
            if (requestObject.has("NONAD_STATUS")) {
               status.append("STATUS", requestObject.getJSONObject("NONAD_STATUS"));
            }

            requestObject.put("STATUS", status);
         }

         if (requestObject.has("STATUS")) {
            JSONObject statusObj = requestObject.getJSONObject("STATUS");
            if (statusObj.has("STATUS")) {
               sendFailureMail(requestObject, statusObj, domainName, loginName, policyId, rb);
            }
         }

         if (!isValidPassword) {
            responseObject.put("eSTATUS", pwdCheckResult.optString("statusMsg", null));
            SelfServiceUtil.addAudit(requestObject, loginId, "adssp.audit.change_pwd.umcp", 0, pwdCheckResult.optString("statusMsg", null));
         }

         if (isValidPassword) {
            setResultPageResponse(loginName, domainName, requestObject, responseObject);
         }
      }
   }

   public static void sendFailureMail(
      JSONObject requestObject, JSONObject statusObj, String domainName, String loginName, Long policyId, ADSSPResourceBundle rb
   ) throws Exception {
      StringBuilder result = new StringBuilder();
      JSONArray statusDetails = statusObj.getJSONArray("STATUS");

      for (int i = 0; i < statusDetails.length(); i++) {
         JSONObject obj = statusDetails.getJSONObject(i);
         if (obj.has(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"))) {
            JSONObject adStatus = obj.getJSONObject(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"));
            if (adStatus.has("eSTATUS")) {
               result.append(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"));
            }
         } else {
            Iterator it = obj.keys();

            while (it.hasNext()) {
               String cId = it.next().toString();
               JSONObject pwdSyncStatus = obj.getJSONObject(cId);
               String hostName = pwdSyncStatus.optString("HOST_NAME", null);
               if (pwdSyncStatus.has("eSTATUS")) {
                  if (result.length() == 0) {
                     result.append(hostName);
                  } else {
                     result.append(",").append(hostName);
                  }
               }
            }
         }
      }

      String changeFailureHosts = result.toString();
      if (!StringUtil.isEmpty(changeFailureHosts)) {
         failureNotification(requestObject, changeFailureHosts, domainName, loginName, policyId);
      }
   }
}
