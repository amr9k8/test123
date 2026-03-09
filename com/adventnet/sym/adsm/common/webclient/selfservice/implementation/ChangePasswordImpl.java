package com.adventnet.sym.adsm.common.webclient.selfservice.implementation;

import com.adventnet.sym.adsm.common.server.ADSSPException;
import com.adventnet.sym.adsm.common.server.admin.AdminHandler;
import com.adventnet.sym.adsm.common.server.admin.SelfServiceHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.tfa.MobileOneAuthHandler;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.adventnet.sym.adsm.common.server.util.TimeZoneUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.adventnet.sym.adsm.common.server.util.licensing.LicenseManager;
import com.adventnet.sym.adsm.common.webclient.LoginUtil;
import com.adventnet.sym.adsm.common.webclient.accounts.ValidationUtil;
import com.adventnet.sym.adsm.common.webclient.api.ADSSPAPIUtil;
import com.adventnet.sym.adsm.common.webclient.api.passwordselfservice.PSSUtil;
import com.adventnet.sym.adsm.common.webclient.api.selfservice.changepassword.ChangePasswordConstants;
import com.adventnet.sym.adsm.common.webclient.api.selfservice.changepassword.ChangePasswordUtil;
import com.adventnet.sym.adsm.common.webclient.selfservice.interfaces.ChangePassword;
import com.adventnet.sym.adsm.common.webclient.util.ClientUtil;
import com.adventnet.sym.adsm.common.webclient.util.CustomScript;
import com.adventnet.sym.adsm.common.webclient.util.CustomUtil;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.configuration.util.CustomPolicyUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.notifications.PolicyNotifications;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.security.SecurityHandler;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.changepassword.ChangePasswordHandler;
import com.manageengine.adssp.server.selfservice.pss.PasswordSelfServiceConstants;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.NonADHandler;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ChangePasswordImpl implements ChangePassword, ChangePasswordConstants {
   private static Logger logger = Logger.getLogger(ChangePasswordImpl.class.getName());

   @Override
   public JSONObject excute(HttpServletRequest request, HttpServletResponse response) throws Exception {
      boolean isPwdStrengthForced = false;
      JSONArray pwdPolValStat = new JSONArray();
      JSONObject jObject = new JSONObject();
      JSONObject pwdStrengthnerObj = new JSONObject();
      JSONObject status = new JSONObject();
      JSONObject pwdCheckResult = new JSONObject();
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();
      JSONObject cpStatus = new JSONObject();
      JSONArray captchaStatus = new JSONArray();
      String domainName = "";
      String loginName = "";
      String forwardPage = "page";
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      String userdN = (String)session.getAttribute("USER_DN");
      ArrayList userGroups = (ArrayList)session.getAttribute("userGroups");
      Boolean isDUAsTech = ADMPUserHandler.isDomainUserTechnician(loginId);
      Boolean captchaValid = false;
      Long captchaBitValueForCP = 0L;
      if (!LicenseManager.getInstance().isModuleLicensed("DirectoryUpdate") || !LicenseUtil.isUserLicensedForSSPR(loginId)) {
         forwardPage = isDUAsTech ? "AdminLicenseError" : "DULicenseError";
      } else if (isDUAsTech) {
         forwardPage = "adminChangePwd";
      }

      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      Boolean isFailed = false;
      Long policyId = 0L;

      try {
         CommonUtil.parseRequest(request, requestObject);
         Properties prop = ADAuthHandler.getLoginUserDetails(loginId);
         domainName = (String)prop.get("LOGIN_DOMAIN_NAME");
         loginName = (String)prop.get("LOGIN_NAME");
         policyId = (Long)session.getAttribute("POLICY_ID");
         ArrayList cols = new ArrayList();
         cols.add("HIDE_LINK_ACCOUNTS");
         cols.add("MAKE_AD_OPTIONAL");
         cols.add("DESELECT_PWD_SYNC_BY_DEFAULT");
         Hashtable vals = APCUtil.getRequiredPCValues(policyId, cols, "SSPPolicyGeneral");
         cols = new ArrayList();
         cols.add("SHOW_DOMAIN_INFO");
         cols.add("HIDE_CAPTCHA_SELFSERVICE");
         Hashtable showDomainInfoValue = APCUtil.getRequiredPCValues(policyId, cols, "SSPSecurity");
         String isADOptional = (String)vals.get("MAKE_AD_OPTIONAL");
         String domainDisplayName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DISPLAY_NAME");
         if (MobileUtil.isNativeApp(request) && !MobileUtil.isThisFeatureSupported(request, 158L, 155L)) {
            isADOptional = isADOptional.equals("1") ? "0" : "1";
         } else {
            isADOptional = isADOptional.equals("1") ? "1" : "0";
         }

         String hideLinkAccounts = (String)vals.get("HIDE_LINK_ACCOUNTS");
         request.setAttribute("policyId", policyId);
         request.setAttribute("loginName", loginName);
         request.setAttribute("domainName", domainName);
         jObject.put("POLICY_ID", policyId);
         jObject.put("SHOW_DOMAIN_INFO", showDomainInfoValue.get("SHOW_DOMAIN_INFO").equals("1"));
         jObject.put("HIDE_CAPTCHA_SELFSERVICE", showDomainInfoValue.get("HIDE_CAPTCHA_SELFSERVICE"));
         jObject.put("DOMAIN_NAME", domainName);
         jObject.put("DOMAIN_DISPLAY_NAME", domainDisplayName);
         jObject.put("LOGIN_NAME", loginName);
         jObject.put("HIDE_LINK_ACCOUNTS", hideLinkAccounts);
         jObject.put("MAKE_AD_OPTIONAL", isADOptional);
         jObject.put("DESELECT_PWD_SYNC_BY_DEFAULT", vals.get("DESELECT_PWD_SYNC_BY_DEFAULT"));
         String pwd = "";
         String oldPwd = "";
         pwdStrengthnerObj = ChangePasswordUtil.getPasswordProperties(request);
         if (!MobileUtil.isNativeApp(request)) {
            captchaBitValueForCP = PasswordSelfServiceConstants.CHANGE_PASSWORD_PAGE_CAPTCHA_VALUE;
            Boolean captcha = (jObject.optLong("HIDE_CAPTCHA_SELFSERVICE") & captchaBitValueForCP) == 0L;
            request.setAttribute("CAPTCHA", captcha);
            if (request.getParameter("OK") != null && (jObject.optLong("HIDE_CAPTCHA_SELFSERVICE") & captchaBitValueForCP) == 0L) {
               captchaValid = SelfServiceUtil.validateCaptcha(requestObject, responseObject);
            }
         }

         if (request.getParameter("OK") != null
            && (MobileUtil.isNativeApp(request) || (jObject.optLong("HIDE_CAPTCHA_SELFSERVICE") & captchaBitValueForCP) != 0L || captchaValid)) {
            pwd = SecurityHandler.decryptPassword(request, request.getParameter("newPassword"));
            oldPwd = SecurityHandler.decryptPassword(request, request.getParameter("oldPassword"));
            if (MobileUtil.isNativeApp(request) && !MobileUtil.isThisFeatureSupported(request, 146L, 143L)) {
               pwdCheckResult = PPEHandler.validatePasswordPolicy(loginName, pwd, oldPwd, policyId);
            } else {
               pwdCheckResult = PPEHandler.validatePasswordPolicy(pwd, oldPwd, policyId, loginName);
            }

            isPwdStrengthForced = pwdCheckResult.optBoolean("pwdCheckResult");
         }

         if (request.getParameter("OK") != null && isPwdStrengthForced) {
            boolean isActiveDirectoryOptional = false;
            if (MobileUtil.isNativeApp(request) && !MobileUtil.isThisFeatureSupported(request, 158L, 155L)) {
               isActiveDirectoryOptional = !isADOptional.equalsIgnoreCase("0");
            } else {
               isActiveDirectoryOptional = isADOptional.equalsIgnoreCase("0");
            }

            if (request.getParameter("AD") != null && request.getParameter("AD").equals("enable")
               || hideLinkAccounts.equalsIgnoreCase("1")
               || isActiveDirectoryOptional) {
               SelfServiceHandler.changePassword(request);
               request.setAttribute("statusMsg", "adssp.domain_user.change_pwd.status_msg_success_changed");
               ValidationUtil.addAudit(request, loginId, "audit.action.change_pwd", new Integer(1), "adssp.common.text.success");
            }

            forwardPage = isDUAsTech ? "adminChangePwdResult" : "userChangePwdResult";
         }

         String fE = (String)session.getAttribute("forceEnroll");
         if (fE != null && fE.equals("1")) {
            request.setAttribute("ALLOW_TO_REGISTER", "false");
         }

         if (request.getParameter("OK") != null && !MobileUtil.isNativeApp(request) && responseObject.has("eSTATUS")) {
            request.setAttribute("captchaStatus", responseObject.optString("eSTATUS"));
            cpStatus.put("DISPLAY_MESSAGE", request.getAttribute("captchaStatus"));
            cpStatus.put("TYPE", "ERROR");
            captchaStatus.put(cpStatus);
         }
      } catch (ADSSPException var36) {
         String statusMessage = var36.getMessage();
         request.setAttribute("statusMessage", CustomUtil.getCustomizedError(statusMessage));
         String auditMsg = "specified_network_password_not_correct".equals(var36.getMessage())
            ? "adssp.custom.error.text.old_pwd_is_incorrect"
            : var36.getMessage();
         ValidationUtil.addAudit(request, loginId, "audit.action.change_pwd", new Integer(0), auditMsg);
         isFailed = true;
      } catch (Exception var37) {
         String statusMessagex = var37.getMessage();
         request.setAttribute("statusMessage", statusMessagex);
         isFailed = true;
         ValidationUtil.addAudit(request, loginId, "audit.action.change_pwd", new Integer(0), statusMessagex);
      }

      String isPSOnSuccessEnabled = AdvancedPolicyHandler.getRequiredPCValue(policyId, "PWD_SYNC_ON_SUCCESS", "SSPPolicyGeneral");
      if ((isPSOnSuccessEnabled.equals("0") || !isFailed) && request.getParameter("OK") != null && isPwdStrengthForced) {
         request.setAttribute("isADChangePwdFailed", isFailed);
         postAction(request, policyId, domainName, loginName);
         session.setAttribute("changeSuccess", rb.getString("adssp.domain_user.change_pwd.status_msg_success_changed"));
         JSONObject nonADStatus = (JSONObject)request.getAttribute("NONAD_STATUS");
         SelfServiceUtil.addPwdSyncAudit(
            loginId,
            SelfServiceHandler.getUserId(loginName, domainName),
            "audit.action.change_pwd",
            "",
            com.adventnet.sym.adsm.common.server.util.CommonUtil.getIPAddress(request),
            "",
            nonADStatus
         );
      }

      if (isFailed) {
         JSONObject adMsg = new JSONObject();
         JSONObject adStatus = new JSONObject();
         adMsg.put("eSTATUS", "failure");
         adMsg.put("DISPLAY_MESSAGE", request.getAttribute("statusMessage"));
         adStatus.put(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"), adMsg);
         status.append("STATUS", adStatus);
         if (request.getAttribute("NONAD_STATUS") != null) {
            status.append("STATUS", (JSONObject)request.getAttribute("NONAD_STATUS"));
         }

         request.setAttribute("STATUS", status);
      }

      if (status.has("STATUS")) {
         ChangePasswordHandler.sendFailureMail(requestObject, status, domainName, loginName, policyId, rb);
      }

      if (!isPwdStrengthForced && request.getParameter("OK") != null) {
         JSONObject serverSidePwdValidation = new JSONObject();
         serverSidePwdValidation.put("SOURCE", "ChangePasswordImpl-validatePasswordPolicy");
         serverSidePwdValidation.put("SEVERITY", "SEVERITY_HIGH");
         serverSidePwdValidation.put("DISPLAY_MESSAGE", pwdCheckResult.optString("statusMsg", null));
         serverSidePwdValidation.put("TYPE", "ERROR");
         pwdPolValStat.put(serverSidePwdValidation);
         ValidationUtil.addAudit(request, loginId, "audit.action.change_pwd", new Integer(0), pwdCheckResult.optString("statusMsg", null));
      }

      if (forwardPage.equalsIgnoreCase("page") || forwardPage.equalsIgnoreCase("adminChangePwd") || forwardPage.contains("ChangePwdResult")) {
         jObject.put("HOST_LIST", ChangePasswordUtil.linkedAccountsList(request));
         jObject.put("PASSWORD_PROPERTIES", pwdStrengthnerObj);
         if (com.manageengine.adssp.server.mobile.MobileUtil.isNativeApp(request) && !MobileUtil.isThisFeatureSupported(request, 173L, 167L)) {
            JSONObject fields = pwdStrengthnerObj.optJSONObject("PASSWORD_STRENGTHENER");

            for (int l = 0; l < PPEHandler.ruleNames.length; l++) {
               String ppeRule = PPEHandler.ruleNames[l] + "_Custom";
               if (!fields.optString(ppeRule).equals("0") && !fields.optString(ppeRule).isEmpty()) {
                  jObject.put("PASSWORD_POLICY", PSSUtil.getPasswordPolicy(domainName, loginId, loginName, request));
                  break;
               }
            }
         }

         if (pwdStrengthnerObj.getJSONObject("PASSWORD_STRENGTHENER").optInt("SHOW_POLICY_REQUIREMENTS_Custom") != 1) {
            jObject.put("PASSWORD_POLICY", PSSUtil.getPasswordPolicy(domainName, loginId, loginName, request));
         }

         jObject.put("ENCRYPT_PASSWORD", Boolean.valueOf(ADSSPPersUtil.getSyMParameter("ENCRYPT_PASSWORD")));
         if (jObject.optBoolean("ENCRYPT_PASSWORD")) {
            SecurityHandler.setEncryptionKeyDetails(session, jObject);
         }
      }

      if (MobileUtil.isNativeApp(request)) {
         MobileOneAuthHandler.setMobileOneAuthDetails(request, jObject);
      }

      jObject.put("LOGIN_ID", (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID"));
      jObject.put("FORWARD", forwardPage);
      if (isPwdStrengthForced) {
         jObject.put("STATUS", this.getCustomizedStatus((JSONObject)request.getAttribute("STATUS"), request));
      } else {
         jObject.put("STATUS", pwdPolValStat);
      }

      if (request.getAttribute("captchaStatus") != null && !captchaValid) {
         jObject.put("STATUS", captchaStatus);
         session.setAttribute("STATUS", captchaStatus);
      }

      return jObject;
   }

   public JSONArray getCustomizedStatus(JSONObject status) throws JSONException {
      return this.getCustomizedStatus(status, null);
   }

   public JSONArray getCustomizedStatus(JSONObject status, HttpServletRequest request) throws JSONException {
      String type = "SUCCESS";
      JSONArray statusGroup = new JSONArray();
      com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr rbm = com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr.getInstance();
      if (status != null && status.has("STATUS")) {
         JSONArray statusArray = (JSONArray)status.get("STATUS");
         String msg = "";

         for (int i = 0; i < statusArray.length(); i++) {
            JSONObject Status = statusArray.getJSONObject(i);
            if (Status != null && Status.length() > 0) {
               Iterator it = Status.keys();

               while (it.hasNext()) {
                  type = "SUCCESS";
                  String cId = it.next().toString();
                  JSONObject message = Status.getJSONObject(cId);
                  if (message.has("DISPLAY_MESSAGE")) {
                     msg = (String)message.get("DISPLAY_MESSAGE");
                  }

                  if (message.has("eSTATUS")) {
                     type = "ERROR";
                  }

                  String hostName = "";
                  HttpSession session = request.getSession();
                  Long policyId = (Long)session.getAttribute("POLICY_ID");
                  String isShowDomainInfo = MFAUtil.getRequiredPCValue(policyId, "SHOW_DOMAIN_INFO", "SSPSecurity");
                  if (message.optString("HOST_NAME", null) != null) {
                     hostName = message.optString("HOST_NAME");
                  } else if (isShowDomainInfo.equals("1")) {
                     hostName = cId;
                  }

                  if (msg.contains(".dir389") && request != null && MobileUtil.isNativeApp(request) && !MobileUtil.isThisFeatureSupported(request, 140L, 137L)) {
                     msg = rbm.getBundle(rbm.getLocale(rbm.getLocaleId("en_US"))).getString(msg);
                  }

                  if (msg.contains("idm.") && request != null && MobileUtil.isNativeApp(request) && !MobileUtil.isThisFeatureSupported(request, 146L, 143L)) {
                     if (MobileUtil.isProviderAndroid(request)) {
                        msg = "\n" + hostName + "-" + rbm.getBundle(request).getString(msg);
                     } else {
                        msg = rbm.getBundle(request).getString(msg);
                     }
                  }

                  statusGroup.put(ADSSPAPIUtil.getStatusObject(msg, "SEVERITY_HIGH", type, hostName));
               }
            }
         }
      }

      return statusGroup;
   }

   public static void postAction(HttpServletRequest request, Long policyId, String domainName, String loginName) throws Exception {
      HttpSession session = request.getSession();
      JSONObject status = new JSONObject();
      Boolean isFailed = (Boolean)request.getAttribute("isADChangePwdFailed");
      AdventNetResourceBundle rb = com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr.getInstance().getBundle(request);
      String changeSuccessHosts = "";
      if (request.getParameter("AD") != null && request.getParameter("AD").equals("enable") && !isFailed) {
         JSONObject adStatus = ADChangePassword(request, policyId, domainName, loginName);
         String adName = rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory");
         if (!isFailed) {
            JSONObject changeADPswdStatus = adStatus.getJSONObject(adName);
            changeSuccessHosts = changeSuccessHosts + (changeADPswdStatus.has("sSTATUS") ? adName : "");
            String domainDisplayName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DISPLAY_NAME");
            status.append("STATUS", new JSONObject().put(domainDisplayName, changeADPswdStatus));
         } else {
            status.append("STATUS", adStatus);
         }
      }

      JSONObject nonADStatus = nonAdChangePassword(request, policyId, domainName, loginName);
      status.append("STATUS", nonADStatus);
      if (nonADStatus != null && nonADStatus.length() > 0) {
         Iterator it = nonADStatus.keys();

         while (it.hasNext()) {
            String cId = it.next().toString();
            JSONObject pwdSyncStatus = nonADStatus.getJSONObject(cId);
            String hostName = (String)pwdSyncStatus.get("HOST_NAME");
            changeSuccessHosts = changeSuccessHosts + (pwdSyncStatus.has("sSTATUS") ? ("".equals(changeSuccessHosts) ? hostName : "," + hostName) : "");
         }
      }

      if (!StringUtil.isEmpty(changeSuccessHosts)) {
         Hashtable keyPairValue = new Hashtable();
         String password = SecurityHandler.getDecryptedPassword(
            Boolean.parseBoolean(request.getParameter("IS_ENCRYPTED")), request.getParameter("newPassword"), request
         );
         keyPairValue.put("password", password);
         keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(request, null));
         String ipAddress = com.adventnet.sym.adsm.common.server.util.CommonUtil.getIPAddress(request);
         Map result = (HashMap)com.adventnet.sym.adsm.common.server.util.CommonUtil.getHostDetails(ipAddress);
         keyPairValue.put("hostName", (String)result.get("host"));
         keyPairValue.put("ipAddress", (String)result.get("ip"));
         keyPairValue.put("accounts", changeSuccessHosts);
         keyPairValue.put("accessURL", AdminHandler.getAccessURL());
         if (MobileUtil.isNativeApp(request) && request.getParameterMap().containsKey("DEVICE_ID")) {
            String deviceId = com.manageengine.adssp.server.mobile.MobileUtil.getDeviceID(request);
            keyPairValue.put("EXEMPTED_DEVICE", deviceId);
         }

         ArrayList nIds = new ArrayList();
         nIds.add(new Long(3L));
         nIds.add(new Long(8L));
         nIds.add(new Long(12L));
         PolicyNotifications.sendNotification(domainName, loginName, policyId, nIds, keyPairValue);
         AdventNetResourceBundle adminRb = com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr.getInstance().getBundle();
         keyPairValue.put("action", adminRb.getString("adssp.domain_user.change_pwd.title"));
         keyPairValue.put("actionPhrase", adminRb.getString("adssp.notification.actio.change_pwd_admin"));
         keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(request, 1L));
         PolicyNotifications.sendMailToAdmin(domainName, loginName, policyId, keyPairValue, "CHANGE_PASSWORD", true);
      }

      request.setAttribute("STATUS", status);
   }

   public static JSONObject ADChangePassword(HttpServletRequest request, Long policyId, String domainName, String loginName) throws Exception {
      JSONObject adMsg = new JSONObject();
      JSONObject adStatus = new JSONObject();
      AdventNetResourceBundle rb = com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr.getInstance().getBundle(request);
      String domainDisplayName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DISPLAY_NAME");

      try {
         String newPassword = SecurityHandler.getDecryptedPassword(
            Boolean.parseBoolean(request.getParameter("IS_ENCRYPTED")), request.getParameter("newPassword"), request
         );
         JSONObject customScriptValues = AdvancedPolicyHandler.getCustomScriptValues(policyId, 1L);
         if ("1".equals(customScriptValues.get("isEnabled"))) {
            Hashtable keyPairValue = new Hashtable();
            keyPairValue.put("userName", loginName);
            keyPairValue.put("password", newPassword);
            CustomScript.runCustomScript((String)customScriptValues.get("scriptCommand"), keyPairValue);
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Error occurred :: " + var11.getMessage(), (Throwable)var11);
      }

      adMsg.put("sSTATUS", "success");
      adMsg.put("DISPLAY_MESSAGE", request.getAttribute("statusMsg"));
      adStatus.put(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"), adMsg);
      return adStatus;
   }

   public static JSONObject nonAdChangePassword(HttpServletRequest request, Long policyId, String domainName, String loginName) throws Exception {
      JSONArray list = new JSONArray();
      long loginId = 0L;
      IDMAPIFactory.getInstance();
      Long dirTypeId = IDMAPIFactory.getIdmApplicationsImpl().getDefaultDirectoryTypeId();
      String newPassword = "";
      if (MobileUtil.isNativeApp(request)) {
         newPassword = SecurityHandler.getDecryptedPassword(
            Boolean.parseBoolean(request.getParameter("IS_ENCRYPTED")), request.getParameter("newPassword"), request
         );
      } else {
         newPassword = ClientEncryptionHandler.getPlainText(request.getParameter("newPassword"));
      }

      String hideLinkAccounts = AdvancedPolicyHandler.getRequiredPCValue(policyId, "HIDE_LINK_ACCOUNTS", "SSPPolicyGeneral");
      HttpSession session = request.getSession();
      JSONObject nonADStatus = new JSONObject();
      if (request.getParameter("umcp") != null) {
         loginId = Long.parseLong(request.getParameter("loginId"));
         if (request.getParameter("hostlist") != null) {
            String[] hostList = new String[0];
            if (MobileUtil.isNativeApp(request)) {
               hostList = request.getParameterValues("hostlist");
            } else {
               String host = request.getParameter("hostlist");
               hostList = host.split(",");
            }

            for (int listcount = 0; listcount < hostList.length; listcount++) {
               list.put(Long.parseLong(hostList[listcount]));
            }

            nonADStatus = NonADHandler.changePassword(loginName, newPassword, list, loginId, dirTypeId);
         } else if (hideLinkAccounts.equals("1")) {
            nonADStatus = NonADHandler.changePassword(policyId, loginName, newPassword, loginId, dirTypeId);
         }
      } else if (request.getParameterValues("hostlist") != null) {
         loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         String[] hostlist = request.getParameterValues("hostlist");

         for (int listcount = 0; listcount < hostlist.length; listcount++) {
            list.put(Long.parseLong(hostlist[listcount]));
         }

         nonADStatus = NonADHandler.changePassword(loginName, newPassword, list, loginId, dirTypeId);
      } else if (hideLinkAccounts.equals("1")) {
         loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         nonADStatus = NonADHandler.changePassword(policyId, loginName, newPassword, loginId, dirTypeId);
      }

      request.setAttribute("NONAD_STATUS", nonADStatus);
      session.setAttribute("NONAD_STATUS", nonADStatus);
      return nonADStatus;
   }

   public static Long getPolicyId(Long loginId, HttpServletResponse response, String userdN, ArrayList userGroups) {
      Long policyId = null;

      try {
         JSONObject permit = LoginUtil.getUserPermissions(loginId, userdN, userGroups, true);
         if (permit == null || !permit.getBoolean("CHANGE_PASSWORD")) {
            response.sendRedirect("errorPage.do");
         }

         policyId = (Long)permit.get("POLICY_ID");
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Error occurred while getPolicyId :: " + var6.getMessage(), (Throwable)var6);
      }

      return policyId;
   }

   public static String getPwdPolicy(HttpServletRequest request, String loginName, String domainName) {
      String psoString = ClientUtil.outWriter(
         request, "", com.adventnet.sym.adsm.common.server.util.CommonUtil.getDomainTableName(domainName) + "_PasswordPolicy.html"
      );

      try {
         boolean editPwdPolicy = Boolean.parseBoolean(ADSSPPersUtil.getSyMParameter("editPwdPolicy"));
         String pso = UserUtil.getReqUserAttribute(loginName, domainName, "PSO_RESULTANT");
         if (!editPwdPolicy && !StrUtil.isEmpty(pso) && !pso.equals("-")) {
            psoString = CustomPolicyUtil.getPwdPolicy(domainName, pso);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Error occurred while getPwdPolicy :: " + var6.getMessage(), (Throwable)var6);
      }

      return psoString;
   }
}
