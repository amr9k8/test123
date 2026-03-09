package com.adventnet.sym.adsm.common.webclient.selfservice.implementation;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADSSPException;
import com.adventnet.sym.adsm.common.server.admin.SelfServiceHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.webclient.accounts.ValidationUtil;
import com.adventnet.sym.adsm.common.webclient.api.ADSSPAPIUtil;
import com.adventnet.sym.adsm.common.webclient.api.passwordselfservice.PSSUtil;
import com.adventnet.sym.adsm.common.webclient.api.selfservice.changepassword.ChangePasswordConstants;
import com.adventnet.sym.adsm.common.webclient.api.selfservice.changepassword.ChangePasswordUtil;
import com.adventnet.sym.adsm.common.webclient.selfservice.SelfChangePasswordAction;
import com.adventnet.sym.adsm.common.webclient.selfservice.interfaces.UMCP;
import com.adventnet.sym.adsm.common.webclient.util.ClientUtil;
import com.adventnet.sym.adsm.common.webclient.util.CustomUtil;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.db.PersistenceFactory.SSPPersistenceBean;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.security.SecurityHandler;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.changepassword.ChangePasswordHandler;
import com.manageengine.adssp.server.selfservice.pss.PasswordSelfServiceConstants;
import com.manageengine.adssp.server.util.CommonUtil;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class UserMustChangePwdImpl implements UMCP, ChangePasswordConstants {
   private static Logger logger = Logger.getLogger(UserMustChangePwdImpl.class.getName());

   @Override
   public JSONObject changePassword(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      new JSONObject();
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();
      JSONObject status = new JSONObject();
      boolean isPwdStrengthForced = false;
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      String statusMessage = rb.getString("adssp.domain_user.change_pwd.status_msg_success_changed");
      String isSuccess = "true";
      String type = "SUCCESS";
      String key = "adssp.domain_user.change_pwd.status_msg_success_changed";
      boolean isADSuccess = false;
      String domainName = "";
      String loginName = "";
      Long policyId = 0L;
      Long loginId = 0L;
      String pwd = "";
      String oldPwd = "";
      Boolean captchaValid = false;
      Long captchaBitValueForCP = 0L;
      Long captchaBitValueInDB = 0L;
      List statusKey = new ArrayList();

      try {
         CommonUtil.parseRequest(request, requestObject);
         responseObj.put("isSuccess", isSuccess);
         this.fillRequest(request, responseObj);
         policyId = (Long)request.getAttribute("policyId");
         domainName = (String)request.getAttribute("domainName");
         loginName = (String)request.getAttribute("loginName");
         responseObj.put("loginName", loginName);
         responseObj.put("domainName", domainName);
         loginId = (Long)responseObj.get("LOGIN_ID");
         if (!MobileUtil.isNativeApp(request)) {
            Criteria c = new Criteria(new Column("SSPSecurity", "POLICY_ID"), policyId, 0);
            captchaBitValueInDB = (Long)DBUtil.getColumnValue("SSPSecurity", "HIDE_CAPTCHA_SELFSERVICE", c, new SSPPersistenceBean[0]);
            captchaBitValueForCP = PasswordSelfServiceConstants.CHANGE_PASSWORD_PAGE_CAPTCHA_VALUE;
            if ((captchaBitValueInDB & captchaBitValueForCP) == 0L) {
               captchaValid = SelfServiceUtil.validateCaptcha(requestObject, responseObject);
            }
         }

         if (MobileUtil.isNativeApp(request) || (captchaBitValueInDB & captchaBitValueForCP) != 0L || captchaValid) {
            pwd = SecurityHandler.decryptPassword(request, request.getParameter("newPassword"));
            oldPwd = SecurityHandler.decryptPassword(request, request.getParameter("oldPassword"));
            JSONObject pwdCheckResult;
            if (MobileUtil.isNativeApp(request) && !MobileUtil.isThisFeatureSupported(request, 146L, 143L)) {
               pwdCheckResult = PPEHandler.validatePasswordPolicy(loginName, pwd, oldPwd, policyId);
            } else {
               pwdCheckResult = PPEHandler.validatePasswordPolicy(pwd, oldPwd, policyId, loginName);
            }

            isPwdStrengthForced = pwdCheckResult.optBoolean("pwdCheckResult");
            HttpSession session = request.getSession();
            if (isPwdStrengthForced) {
               SelfServiceHandler.userMustChangePassword(request);
               isADSuccess = true;
               request.setAttribute("isADChangePwdFailed", !isADSuccess);
               SelfChangePasswordAction.postAction(request, policyId, domainName, loginName);
               session.removeAttribute("IS_UMCP_REQUEST");
               if (loginId != null && loginId != 0L) {
                  JSONObject nonAdStatus = (JSONObject)request.getAttribute("NONAD_STATUS");
                  if (nonAdStatus != null && nonAdStatus.length() != 0) {
                     Long userId = SelfServiceHandler.getUserId(loginName, domainName);
                     SelfServiceUtil.addPwdSyncAudit(
                        loginId,
                        userId,
                        "adssp.audit.change_pwd.umcp",
                        "",
                        com.adventnet.sym.adsm.common.server.util.CommonUtil.getIPAddress(request),
                        "",
                        nonAdStatus
                     );
                  }

                  ValidationUtil.addAudit(request, loginId, "adssp.audit.change_pwd.umcp", new Integer(1), "adssp.common.text.success");
               } else {
                  session.setAttribute("isUMCPYetToBeAudited", "true");
               }
            } else {
               request.setAttribute("isADChangePwdFailed", !isADSuccess);
               isSuccess = "false";
               type = "ERROR";
               key = pwdCheckResult.optString("statusMsg", null);
               statusMessage = rb.getString(key);
               ValidationUtil.addAudit(request, loginId, "adssp.audit.change_pwd.umcp", new Integer(0), key);
            }
         }

         if (!MobileUtil.isNativeApp(request) && responseObject.has("eSTATUS")) {
            isSuccess = "false";
            type = "ERROR";
            key = "adssp.reset_unlock.accounts.captcha.enter_img_text";
            statusMessage = rb.getString(key);
            request.setAttribute("captchaStatus", responseObject.optString("eSTATUS"));
         }
      } catch (ADSSPException var31) {
         if (var31.getMessage().equalsIgnoreCase("NOT_AUTHORIZED")) {
            throw var31;
         }

         String isPSOnSuccessEnabled = AdvancedPolicyHandler.getRequiredPCValue(policyId, "PWD_SYNC_ON_SUCCESS", "SSPPolicyGeneral");
         request.setAttribute("isADChangePwdFailed", !isADSuccess);
         if (!isADSuccess && isPSOnSuccessEnabled.equals("0")) {
            SelfChangePasswordAction.postAction(request, policyId, domainName, loginName);
         }

         isSuccess = "false";
         type = "ERROR";
         key = CustomUtil.getCustomizedError(var31.getMessage());
         statusMessage = rb.getString(key);
         JSONObject adMsg = new JSONObject();
         JSONObject adStatus = new JSONObject();
         adMsg.put("eSTATUS", "failure");
         adMsg.put("DISPLAY_MESSAGE", statusMessage);
         adStatus.put(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"), adMsg);
         status.append("STATUS", adStatus);
         if (request.getAttribute("NONAD_STATUS") != null) {
            status.append("STATUS", (JSONObject)request.getAttribute("NONAD_STATUS"));
         }

         request.setAttribute("STATUS", status);
         if (status.has("STATUS")) {
            ChangePasswordHandler.sendFailureMail(requestObject, status, domainName, loginName, policyId, rb);
         }

         if (loginId != 0L) {
            JSONObject nonAdStatus = (JSONObject)request.getAttribute("NONAD_STATUS");
            if (nonAdStatus != null && nonAdStatus.length() != 0) {
               SelfServiceUtil.addPwdSyncAudit(
                  loginId,
                  SelfServiceHandler.getUserId(loginName, domainName),
                  "adssp.audit.change_pwd.umcp",
                  "",
                  com.adventnet.sym.adsm.common.server.util.CommonUtil.getIPAddress(request),
                  "",
                  nonAdStatus
               );
            }

            String auditMsg = "specified_network_password_not_correct".equals(var31.getMessage())
               ? "adssp.custom.error.text.old_pwd_is_incorrect"
               : var31.getMessage();
            ValidationUtil.addAudit(request, loginId, "adssp.audit.change_pwd.umcp", new Integer(0), auditMsg);
         }
      } catch (Exception var32) {
         logger.log(Level.SEVERE, "Error occurred while UserMustChangePassword api :: " + var32.getMessage(), (Throwable)var32);
      }

      if (request.getAttribute("captchaStatus") != null) {
         if (!captchaValid) {
            statusKey.add(key);
            responseObj.put("isSuccess", isSuccess);
            JSONArray captchaStatus = construtUMCPStatus(request, rb, statusMessage, isSuccess, statusKey);
            captchaStatus.getJSONObject(0).put("SOURCE", "");
            responseObj.put("STATUS", captchaStatus);
         }
      } else {
         statusKey.add(key);
         responseObj.put("isSuccess", isSuccess);
         JSONArray statusArray = construtUMCPStatus(request, rb, statusMessage, isSuccess, statusKey);
         responseObj.put("STATUS", statusArray);
      }

      responseObj.put("STATUS_KEY", statusKey);
      if (!MobileUtil.isNativeApp(request)) {
         ClientUtil.setJSONElement(response, responseObj);
      }

      return responseObj;
   }

   @Override
   public void fillRequest(HttpServletRequest request, JSONObject responseObj) throws Exception {
      Long captchaBitValueForCP = 0L;

      try {
         HttpSession session = request.getSession();
         Boolean isUMCPRequest = session.getAttribute("IS_UMCP_REQUEST") != null ? (Boolean)session.getAttribute("IS_UMCP_REQUEST") : false;
         String domainName = (String)session.getAttribute("DOMAIN_NAME");
         String loginName = (String)session.getAttribute("LOGIN_NAME");
         if (domainName != null && loginName != null && isUMCPRequest) {
            String domainDisplayName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DISPLAY_NAME");
            request.setAttribute("loginName", loginName);
            request.setAttribute("domainName", domainName);
            responseObj.put("LOGIN_NAME", loginName);
            responseObj.put("DOMAIN_NAME", domainName);
            responseObj.put("DOMAIN_DISPLAY_NAME", domainDisplayName);
            JSONObject hash = PolicyHandler.checkPermission(domainName, loginName);
            Long policyId = 0L;
            if (hash != null && hash.get("status") != null && (Boolean)hash.get("status")) {
               policyId = (Long)hash.get("policyId");
            }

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
            if (MobileUtil.isNativeApp(request) && isADOptional.equalsIgnoreCase("1") && MobileUtil.isThisFeatureSupported(request, 158L, 155L)) {
               isADOptional = "0";
            } else {
               isADOptional = isADOptional.equals("1") ? "1" : "0";
            }

            request.setAttribute("policyId", policyId);
            responseObj.put("POLICY_ID", policyId);
            responseObj.put("HIDE_CAPTCHA_SELFSERVICE", showDomainInfoValue.get("HIDE_CAPTCHA_SELFSERVICE"));
            responseObj.put("SHOW_DOMAIN_INFO", showDomainInfoValue.get("SHOW_DOMAIN_INFO").equals("1"));
            responseObj.put("HIDE_LINK_ACCOUNTS", vals.get("HIDE_LINK_ACCOUNTS"));
            responseObj.put("MAKE_AD_OPTIONAL", isADOptional);
            responseObj.put("DESELECT_PWD_SYNC_BY_DEFAULT", vals.get("DESELECT_PWD_SYNC_BY_DEFAULT"));
            if (!MobileUtil.isNativeApp(request)) {
               captchaBitValueForCP = PasswordSelfServiceConstants.CHANGE_PASSWORD_PAGE_CAPTCHA_VALUE;
               Boolean captcha = (responseObj.optLong("HIDE_CAPTCHA_SELFSERVICE") & captchaBitValueForCP) == 0L;
               request.setAttribute("CAPTCHA", captcha);
            }

            Long loginId = 0L;
            DataObject accountDO = ADAuthHandler.getAccountDO(loginName, domainName, "System");
            if (accountDO != null && !accountDO.isEmpty()) {
               Row row = accountDO.getRow("AaaLogin");
               loginId = (Long)row.get("LOGIN_ID");
            }

            com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr.getInstance().setLocale(loginId, request, null);
            responseObj.put("LOCALE", session.getAttribute("USER_LOCALE"));
            responseObj.put("LOGIN_ID", loginId);
            responseObj.put("STATUS", getCustomizedStatus(ADSSPAPIUtil.getStatusObject(null, "SEVERITY_HIGH", "ERROR", "ACTIVE DIRECTORY")));
            request.setAttribute("MOBILE_API_ACCESS", true);
            if (responseObj.optString("isSuccess", "false").equalsIgnoreCase("false") || MobileUtil.isNativeApp(request) && MobileUtil.isLowerVersion(request)) {
               responseObj.put("HOST_LIST", ChangePasswordUtil.linkedAccountsList(request, loginId));
               JSONObject passwordProperties = ChangePasswordUtil.getPasswordProperties(request);
               responseObj.put("PASSWORD_PROPERTIES", passwordProperties);
               if (com.manageengine.adssp.server.mobile.MobileUtil.isNativeApp(request) && !MobileUtil.isThisFeatureSupported(request, 173L, 167L)) {
                  JSONObject fields = passwordProperties.optJSONObject("PASSWORD_STRENGTHENER");

                  for (int l = 0; l < PPEHandler.ruleNames.length; l++) {
                     String ppeRule = PPEHandler.ruleNames[l] + "_Custom";
                     if (!fields.optString(ppeRule).equals("0") && !fields.optString(ppeRule).isEmpty()) {
                        responseObj.put("PASSWORD_POLICY", PSSUtil.getPasswordPolicy(domainName, loginId, loginName, request));
                        break;
                     }
                  }
               }

               if (passwordProperties.getJSONObject("PASSWORD_STRENGTHENER").optInt("SHOW_POLICY_REQUIREMENTS_Custom") != 1) {
                  responseObj.put("PASSWORD_POLICY", PSSUtil.getPasswordPolicy(domainName, loginId, loginName, request));
               }
            }
         } else {
            throw new ADSSPException("NOT_AUTHORIZED");
         }
      } catch (ADSSPException var21) {
         throw var21;
      } catch (Exception var22) {
         logger.log(Level.SEVERE, "Error occurred :: " + var22.getMessage(), (Throwable)var22);
         throw var22;
      }
   }

   public static JSONArray getCustomizedStatus(JSONObject status) {
      JSONArray statusGroup = new JSONArray();
      statusGroup.put(status);
      return statusGroup;
   }

   public static JSONArray construtUMCPStatus(HttpServletRequest request, ADSSPResourceBundle rb, String statusMsg, String isAdSuccess, List statusKey) throws JSONException {
      JSONArray statusArray = new JSONArray();
      String type = "SUCCESS";
      String msg = null;
      String domainName = (String)request.getAttribute("domainName");
      String loginName = (String)request.getSession().getAttribute("LOGIN_NAME");
      String domainDisplayName = "";
      HttpSession session = request.getSession();
      Long policyId = 0L;
      JSONObject hash = PolicyHandler.checkPermission(domainName, loginName);
      if (hash != null && hash.get("status") != null && (Boolean)hash.get("status")) {
         policyId = (Long)hash.get("policyId");
      }

      String isShowDomainInfo = MFAUtil.getRequiredPCValue(policyId, "SHOW_DOMAIN_INFO", "SSPSecurity");
      if (isShowDomainInfo.equals("1")) {
         domainDisplayName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DISPLAY_NAME");
      }

      statusArray.put(ADSSPAPIUtil.getStatusObject(statusMsg, "SEVERITY_HIGH", "true".equalsIgnoreCase(isAdSuccess) ? "SUCCESS" : "ERROR", domainDisplayName));
      if (request.getAttribute("NONAD_STATUS") != null) {
         JSONObject nonADStatus = (JSONObject)request.getAttribute("NONAD_STATUS");
         Iterator it = nonADStatus.keys();

         while (it.hasNext()) {
            type = "SUCCESS";
            String cId = it.next().toString();
            JSONObject message = nonADStatus.getJSONObject(cId);
            String hostName = message.optString("HOST_NAME", cId);
            if (message.has("DISPLAY_MESSAGE")) {
               msg = (String)message.get("DISPLAY_MESSAGE");
               if (msg.contains(".dir389") && request != null && MobileUtil.isNativeApp(request) && !MobileUtil.isThisFeatureSupported(request, 140L, 137L)) {
                  Locale locale = new Locale("en_US");
                  AdventNetResourceBundle rb_en_US = com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr.getInstance().getBundle(locale);
                  msg = rb_en_US.getString(msg);
               }

               if (msg.contains("idm.") && request != null && MobileUtil.isNativeApp(request) && !MobileUtil.isThisFeatureSupported(request, 146L, 143L)) {
                  rb = ResourceBundleMgr.getInstance().getBundle(request);
                  if (MobileUtil.isProviderAndroid(request)) {
                     msg = "\n" + hostName + "-" + rb.getString(msg);
                  } else {
                     msg = rb.getString(msg);
                  }
               }

               statusKey.add(msg);
            }

            if (message.has("eSTATUS")) {
               type = "ERROR";
            }

            statusArray.put(ADSSPAPIUtil.getStatusObject(rb.getString(msg), "SEVERITY_HIGH", type, hostName));
         }
      }

      return statusArray;
   }
}
