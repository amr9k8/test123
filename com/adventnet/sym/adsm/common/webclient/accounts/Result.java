package com.adventnet.sym.adsm.common.webclient.accounts;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.ADSSPException;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.admin.SelfServiceHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.security.PasswordGenerator;
import com.adventnet.sym.adsm.common.server.selfservice.SecureLinkHandler;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.TimeZoneUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.adventnet.sym.adsm.common.server.util.VpnUtil;
import com.adventnet.sym.adsm.common.webclient.api.ADSSPAPIUtil;
import com.adventnet.sym.adsm.common.webclient.api.authentication.AuthTokenHandler;
import com.adventnet.sym.adsm.common.webclient.util.CustomScript;
import com.adventnet.sym.adsm.common.webclient.workflow.WFPasswordReset;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.notifications.PolicyNotifications;
import com.manageengine.adssp.server.security.SecurityHandler;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.passwordsync.SSPSelfServiceQueueHandler;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.NonADHandler;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONArray;
import org.json.JSONObject;

public class Result {
   private static Logger logger = Logger.getLogger(Result.class.getName());

   public static ArrayList doAction(HttpServletRequest request, DynaValidatorForm bean) {
      String forward = "Result";
      String operation = "";
      String statusMessage = "";
      JSONObject statusMsg = new JSONObject();
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      HttpSession session = null;
      ArrayList forwardList = (ArrayList)bean.get("FORWARDLIST");

      try {
         session = request.getSession();
         operation = (String)bean.get("OPERATION");
         Boolean WFResetUnlock = Boolean.valueOf((String)bean.get("IS_WF_ENABLED"));
         String agent = request.getHeader("user-agent");
         if (agent.contains("NAPP")) {
            WFResetUnlock = false;
         }

         Long captcha = new Long((String)bean.get("HIDE_CAPTCHA_RU"));
         if (WFResetUnlock) {
            captcha = new Long((String)bean.get("HIDE_CAPTCHA_QA"));
         }

         String isFailed = bean.get("OPERATION_FAILED") != null ? (String)bean.get("OPERATION_FAILED") : "";
         if (!isFailed.equalsIgnoreCase("true")) {
            if (captcha != 1L && !ValidationUtil.validateCaptcha(request, session)) {
               return forwardList;
            }
         } else {
            bean.set("OPERATION_FAILED", "false");
         }

         String password = SecurityHandler.getDecryptedPassword(
            Boolean.parseBoolean(request.getParameter("IS_ENCRYPTED")), request.getParameter("password"), request
         );
         String userName = (String)bean.get("USERNAME");
         String domainName = (String)bean.get("DOMAIN_NAME");
         String sid = (String)bean.get("OBJECT_SID");
         String objectGuid = (String)bean.get("OBJECT_GUID");
         String userDN = (String)bean.get("USER_DN");
         Long loginId = (Long)bean.get("LOGIN_ID");
         Long policyId = (Long)bean.get("POLICY_ID");
         Long adminId = 1L;
         String action = "audit.action.reset_pwd";
         request.setAttribute("USER_NAME", userName);
         request.setAttribute("DOMAIN_NAME", domainName);
         request.setAttribute("NEW_PASSWORD", password);
         request.setAttribute("IS_VPN_ENABLED", VpnUtil.isVpnEnabled());
         logger.log(
            Level.INFO,
            "userName : "
               + userName
               + ", domainName : "
               + domainName
               + ", sid : "
               + sid
               + ", objectGuid : "
               + objectGuid
               + ", userDN : "
               + userDN
               + ", loginId : "
               + loginId
               + " and isPasswordNull : "
               + (password == null)
         );
         if (sid != null && !sid.equals("")) {
            try {
               request.setAttribute("operation", operation);
               if (operation.equalsIgnoreCase("reset")) {
                  if (WFResetUnlock) {
                     statusMsg = WFPasswordReset.createPasswordResetRequest(bean, request);
                  } else {
                     bean.set("IS_WF_ENABLED", "null");
                     if (password == null) {
                        if (!forwardList.get(0).equals("ResetPassword")) {
                           forwardList.add(0, "ResetPassword");
                        }

                        return forwardList;
                     }

                     statusMsg = resetPassword(bean, request, password);
                  }
               } else if (operation.equalsIgnoreCase("unlock")) {
                  action = "audit.action.unlocked";

                  try {
                     if (WFResetUnlock) {
                        statusMsg = WFPasswordReset.createUnlockAccountRequest(bean, request);
                     } else {
                        bean.set("IS_WF_ENABLED", "null");
                        if (request.getParameter("save") == null) {
                           if (!forwardList.get(0).equals("UnlockAccount")) {
                              forwardList.add(0, "UnlockAccount");
                           }

                           return forwardList;
                        }

                        statusMsg = unlockAccount(bean, request);
                     }
                  } catch (Exception var24) {
                     statusMessage = var24.getMessage();
                     request.setAttribute("status", "error");
                     var24.printStackTrace();
                     ValidationUtil.addAudit(request, loginId, action, new Integer(0), statusMessage);
                  }
               }
            } catch (ADSSPException var25) {
               statusMessage = var25.getMessage();
               request.setAttribute("status", "error");
            } catch (Exception var26) {
               var26.printStackTrace();
               request.setAttribute("status", "error");
            }
         } else {
            statusMessage = "adssp.reset_unlock.accounts.reset_result.user_not_found";
         }
      } catch (Exception var27) {
         statusMessage = MessageFormat.format("adssp.reset_unlock.accounts.reset_result.error_in_action", var27.getMessage());
         request.setAttribute("status", "error");
         var27.printStackTrace();
      }

      request.setAttribute("statusMessage", statusMessage);
      request.setAttribute("STATUS", statusMsg);
      if (forward.equals("Result")
         && request.getAttribute("status").equals("error")
         && operation.equalsIgnoreCase("reset")
         && bean.get("IS_RETRY_ENABLED").equals("1")) {
         bean.set("OPERATION_FAILED", "true");
      }

      if (forward.equals("Result")
         && (!request.getAttribute("status").equals("error") || !operation.equalsIgnoreCase("reset") || !bean.get("IS_RETRY_ENABLED").equals("1"))) {
         ValidationUtil.resetBean(bean, operation);
      }

      if (forward.equals("Result") && !request.getAttribute("status").equals("error")) {
         SecureLinkHandler.clearSecureLink(bean);
      }

      forwardList.remove(0);
      return forwardList;
   }

   public static JSONObject resetPassword(DynaValidatorForm bean, HttpServletRequest request, String password) throws Exception {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      JSONObject status = new JSONObject();
      new JSONObject();
      String reqStatus = "success";
      Long policyId = (Long)bean.get("POLICY_ID");
      JSONObject notifyStatus = new JSONObject();
      Long loginId = (Long)bean.get("LOGIN_ID");
      String sendVia = (String)bean.get("SEND_VIA");
      String userName = (String)bean.get("USERNAME");
      String domainName = (String)bean.get("DOMAIN_NAME");
      String address = (String)bean.get("RECIPIENT_ADDRESS");
      StringBuffer resetSuccessHosts = new StringBuffer();
      JSONObject pwdCheckResult;
      if (MobileUtil.isNativeApp(request) && !MobileUtil.isThisFeatureSupported(request, 146L, 143L)) {
         pwdCheckResult = PPEHandler.validatePasswordPolicy(userName, password, "", policyId);
      } else {
         pwdCheckResult = PPEHandler.validatePasswordPolicy(password, "", policyId, userName);
      }

      boolean isValidPassword = pwdCheckResult.getBoolean("pwdCheckResult");
      if (isValidPassword && PPEHandler.isPHSatisfied(policyId, loginId, password)) {
         if (com.manageengine.adssp.server.mobile.MobileUtil.isADEnable(request)) {
            new JSONObject();
            JSONObject var21 = ADResetPassword(bean, request, password);
            status.append("STATUS", var21);
            if (((String)request.getAttribute("status")).equalsIgnoreCase("error")) {
               reqStatus = "error";
            } else {
               HttpSession session = request.getSession();
               String agent = request.getHeader("user-agent");
               if (agent.contains("NAPP") && loginId != null) {
                  AuthTokenHandler.expireAndGenerateAuthToken(loginId, session, request, status, true, false);
               }
            }

            String adName = rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory");
            if (var21.has(adName)) {
               JSONObject resetADPswdStatus = var21.getJSONObject(adName);
               if (resetADPswdStatus.has("sSTATUS")) {
                  resetSuccessHosts.append(adName);
               }
            }
         }

         request.setAttribute("adStatus", reqStatus);
         String isPSOnSuccessEnabled = AdvancedPolicyHandler.getRequiredPCValue(policyId, "PWD_SYNC_ON_SUCCESS", "SSPPolicyGeneral");
         if (reqStatus.equalsIgnoreCase("success") || isPSOnSuccessEnabled.equals("0")) {
            JSONObject nonADStatus = nonAdResetPassword(bean, request, password);
            status.append("STATUS", nonADStatus);
            SelfServiceUtil.appendNonADSuccessHosts(nonADStatus, resetSuccessHosts);
         }

         if (resetSuccessHosts.length() > 0) {
            Hashtable keyPairValue = new Hashtable();
            keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(request, loginId));
            keyPairValue.put("adminDateTime", TimeZoneUtil.getPresentDateTime(request, 1L));
            String ipAddress = CommonUtil.getIPAddress(request);
            Map result = (HashMap)CommonUtil.getHostDetails(ipAddress);
            keyPairValue.put("hostName", (String)result.get("host"));
            keyPairValue.put("ipAddress", (String)result.get("ip"));
            keyPairValue.put("password", password);
            keyPairValue.put("accounts", resetSuccessHosts.toString());
            if (sendVia != null) {
               keyPairValue.put(sendVia.equals("MAIL") ? "emailAddress" : "mobileNumber", address);
               keyPairValue.put("sendVia", sendVia);
            }

            if (MobileUtil.isNativeApp(request) && request.getParameterMap().containsKey("DEVICE_ID")) {
               String deviceId = com.manageengine.adssp.server.mobile.MobileUtil.getDeviceID(request);
               keyPairValue.put("EXEMPTED_DEVICE", deviceId);
            }

            notifyStatus = PolicyNotifications.sendPassword(domainName, userName, policyId, keyPairValue);
         }
      } else {
         JSONObject statusObj = new JSONObject();
         String action = "audit.action.reset_pwd";
         String displayMsg = !PPEHandler.isPHSatisfied(policyId, loginId, password)
            ? "adssp.error.reset.password_policy_history"
            : pwdCheckResult.optString("statusMsg", null);
         request.setAttribute("status", "error");
         JSONObject statusMsg = new JSONObject();
         statusMsg.put("eSTATUS", "error");
         statusMsg.put("DISPLAY_MESSAGE", displayMsg);
         statusObj.put("pwdCheckResult", statusMsg);
         ValidationUtil.addAudit(request, loginId, action, new Integer(0), pwdCheckResult.optString("statusMsg", null));
         status.append("STATUS", statusObj);
      }

      status.put("notifyStatus", notifyStatus);
      if (((String)request.getAttribute("status")).equalsIgnoreCase("error")) {
         reqStatus = "error";
      }

      request.setAttribute("status", reqStatus);
      return status;
   }

   public static JSONObject ADResetPassword(DynaValidatorForm bean, HttpServletRequest request, String password) throws Exception {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      String statusMessage = "adssp.reset_unlock.accounts.reset_result.reset_pwd_success";
      String status = "success";
      String action = "audit.action.reset_pwd";
      Long loginId = (Long)bean.get("LOGIN_ID");
      JSONObject adMsg = new JSONObject();
      JSONObject adStatus = new JSONObject();

      try {
         String sid = (String)bean.get("OBJECT_SID");
         String objectGuid = (String)bean.get("OBJECT_GUID");
         Long adminId = 1L;
         Long policyId = (Long)bean.get("POLICY_ID");
         String userName = (String)bean.get("USERNAME");
         String domainName = (String)bean.get("DOMAIN_NAME");
         JSONObject pwdProps = ADSSPAPIUtil.getPasswordProperties(userName, domainName, policyId, request);
         String hideLinkAccounts = AdvancedPolicyHandler.getRequiredPCValue(policyId, "HIDE_LINK_ACCOUNTS", "SSPPolicyGeneral");
         String isADOptional = AdvancedPolicyHandler.getRequiredPCValue(policyId, "MAKE_AD_OPTIONAL", "SSPPolicyGeneral");
         if (com.manageengine.adssp.server.mobile.MobileUtil.isADEnable(request)
            || hideLinkAccounts.equalsIgnoreCase("1")
            || !isADOptional.equalsIgnoreCase("0")) {
            ArrayList colNames = new ArrayList();
            colNames.add("CHANGE_PWD_NEXT_LOGON");
            colNames.add("ENFORCE_PWD_HIS");
            colNames.add("ONLY_PWD_EXPIRED");
            colNames.add("UA_WHILE_RP");
            Boolean isUserPwdExp = (Boolean)pwdProps.get("USER_PWD_EXPIRED") != null ? (Boolean)pwdProps.get("USER_PWD_EXPIRED") : false;
            Boolean isUserCantCP = (Boolean)pwdProps.get("USER_CANT_CP") != null ? (Boolean)pwdProps.get("USER_CANT_CP") : true;
            Boolean isPwdNevExp = (Boolean)pwdProps.get("PWD_NEVER_EXPIRED") != null ? (Boolean)pwdProps.get("PWD_NEVER_EXPIRED") : true;
            Long minPwdAge = (Long)pwdProps.get("MIN_PWD_AGE") != null ? (Long)pwdProps.get("MIN_PWD_AGE") : 0L;
            Hashtable userDetails = new Hashtable();
            userDetails.put("LOGIN_ID", loginId);
            userDetails.put("USER_DN", (String)bean.get("USER_DN"));
            userDetails.put("OBJECT_GUID", (String)bean.get("OBJECT_GUID"));
            userDetails.put("USER_NAME", userName);
            userDetails.put("USER_SID", sid);
            userDetails.put("DOMAIN_NAME", domainName);
            userDetails.put("PASSWORD", password);
            userDetails.put("POLICY_ID", policyId);
            request.setAttribute("USER_NAME", userName);
            request.setAttribute("NEW_PASSWORD", password);
            request.setAttribute("DOMAIN_NAME", domainName);
            request.setAttribute("STATUS", "SUCCESS");
            Hashtable colValues = APCUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
            String cPANLogon = (String)colValues.get("CHANGE_PWD_NEXT_LOGON");
            String enPwdHis = (String)colValues.get("ENFORCE_PWD_HIS");
            String onlyPwdExp = (String)colValues.get("ONLY_PWD_EXPIRED");
            String updateInAllDCs = AdvancedPolicyHandler.getRequiredPCValue(policyId, "UPDATE_ALL_DC", "SSPPolicyGeneral");
            userDetails.put("ENFORCE_PWD_HIS", enPwdHis);
            userDetails.put("ONLY_PWD_EXPIRED", onlyPwdExp);
            userDetails.put("IS_USER_PWD_EXPIRED", isUserPwdExp);
            request.setAttribute("UNLOCK_STATUS", "false");
            boolean alreadyUnlocked = false;
            if ((!isPwdNevExp || minPwdAge <= 0L) && !"0".equals(enPwdHis) && (!"1".equals(onlyPwdExp) || isUserPwdExp) && !isUserCantCP) {
               try {
                  Long uAWhileRP = new Long((String)colValues.get("UA_WHILE_RP"));
                  request.setAttribute("uAWhileRP", uAWhileRP);
                  boolean shdAddAudit = false;
                  if (uAWhileRP == 1L) {
                     shdAddAudit = true;
                  }

                  unlockAccount(bean, request, shdAddAudit);
                  alreadyUnlocked = true;
               } catch (Exception var34) {
                  logger.log(Level.INFO, "Excption in unlocking account(UA While RP)");
               }

               enforcePwdHistory(adminId, cPANLogon, updateInAllDCs, userDetails, request, isUserCantCP);
            } else {
               SelfServiceHandler.resetPassword(adminId, userDetails, updateInAllDCs, loginId);
               if (cPANLogon.equals("1")) {
                  SelfServiceHandler.changePwdAtNextLogon(domainName, adminId, userName, sid, updateInAllDCs);
               }
            }

            Long uAWhileRP = new Long((String)colValues.get("UA_WHILE_RP"));
            request.setAttribute("uAWhileRP", uAWhileRP);
            if (uAWhileRP == 1L && !alreadyUnlocked) {
               try {
                  unlockAccount(bean, request, true);
               } catch (Exception var33) {
                  logger.log(Level.INFO, "Excption in unlocking account(UA While RP)");
               }
            }

            request.setAttribute("status", "success");
            adMsg.put("sSTATUS", "success");
            ValidationUtil.addAudit(request, loginId, action, new Integer(1), "adssp.common.text.success");
         }
      } catch (ADSSPException var35) {
         statusMessage = var35.getMessage();
         status = "error";
         adMsg.put("eSTATUS", "error");
         ValidationUtil.addAudit(request, loginId, action, new Integer(0), statusMessage);
      } catch (Exception var36) {
         var36.printStackTrace();
      }

      request.setAttribute("status", status);
      adMsg.put("DISPLAY_MESSAGE", statusMessage);
      adStatus.put(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"), adMsg);
      return adStatus;
   }

   public static JSONObject nonAdResetPassword(DynaValidatorForm bean, HttpServletRequest request, String password) {
      JSONObject nonADStatus = new JSONObject();

      try {
         String action = "audit.action.reset_pwd";
         Long loginId = (Long)bean.get("LOGIN_ID");
         Long policyId = (Long)bean.get("POLICY_ID");
         String userName = (String)bean.get("USERNAME");
         String domainName = (String)bean.get("DOMAIN_NAME");
         String hideLinkAccounts = AdvancedPolicyHandler.getRequiredPCValue(policyId, "HIDE_LINK_ACCOUNTS", "SSPPolicyGeneral");
         JSONArray list = new JSONArray();
         String adStatus = (String)request.getAttribute("adStatus");
         IDMAPIFactory.getInstance();
         Long dirTypeId = IDMAPIFactory.getIdmApplicationsImpl().getDefaultDirectoryTypeId();
         if (request.getParameterValues("hostlist") == null) {
            if (request.getParameterValues("OtherPlatforms") != null && !hideLinkAccounts.equals("1")) {
               nonADStatus = NonADHandler.resetPassword(userName, password, list, loginId, dirTypeId);
            } else {
               nonADStatus = NonADHandler.resetPassword(userName, policyId, password, loginId, dirTypeId);
            }
         } else {
            String[] hostlist = request.getParameterValues("hostlist");

            for (int listcount = 0; listcount < hostlist.length; listcount++) {
               list.put(Long.parseLong(hostlist[listcount]));
            }

            nonADStatus = NonADHandler.resetPassword(userName, password, list, loginId, dirTypeId);
         }

         logger.log(Level.INFO, "Custom script started");
         if (!"error".equalsIgnoreCase(adStatus)) {
            JSONObject customScriptValues = AdvancedPolicyHandler.getCustomScriptValues(policyId, 1L);
            if ("1".equals(customScriptValues.get("isEnabled"))) {
               Hashtable keyPairValue = new Hashtable();
               keyPairValue.put("userName", userName);
               keyPairValue.put("password", password);
               CustomScript.runCustomScript((String)customScriptValues.get("scriptCommand"), keyPairValue);
            }
         }

         logger.log(Level.INFO, "Custom script finished");
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      if (nonADStatus.toString().contains("eSTATUS")) {
         request.setAttribute("status", "error");
      } else {
         request.setAttribute("status", "success");
      }

      return nonADStatus;
   }

   public static JSONObject unlockAccount(DynaValidatorForm bean, HttpServletRequest request, boolean shdAddAudit) throws Exception {
      JSONObject status = new JSONObject();
      String reqStatus = "";
      Long loginId = (Long)bean.get("LOGIN_ID");
      String sendVia = (String)bean.get("SEND_VIA");
      String userName = (String)bean.get("USERNAME");
      String domainName = (String)bean.get("DOMAIN_NAME");
      String address = (String)bean.get("RECIPIENT_ADDRESS");
      String operation = (String)bean.get("OPERATION");
      StringBuffer unlockSuccessHosts = new StringBuffer();
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      if (com.manageengine.adssp.server.mobile.MobileUtil.isADEnable(request)) {
         JSONObject adStatus = ADUnlockAccount(bean, request, shdAddAudit);
         status.append("STATUS", adStatus);
         if (((String)request.getAttribute("status")).equalsIgnoreCase("error")) {
            reqStatus = "error";
         }

         String adName = rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory");
         if (adStatus.has(adName)) {
            JSONObject unlockADStatus = adStatus.getJSONObject(adName);
            if (unlockADStatus.has("sSTATUS")) {
               unlockSuccessHosts.append(adName);
            }
         }
      }

      request.setAttribute("adStatus", reqStatus);
      Long policyId = (Long)bean.get("POLICY_ID");
      String isULSOnSuccessEnabled = AdvancedPolicyHandler.getRequiredPCValue(policyId, "UNLOCK_SYNC_ON_SUCCESS", "SSPPolicyGeneral");
      Long uAWhileRP = (Long)request.getAttribute("uAWhileRP");
      if (shdAddAudit && uAWhileRP == 0L && (reqStatus.equalsIgnoreCase("") || isULSOnSuccessEnabled.equals("0"))) {
         JSONObject nonADStatus = nonAdUnlockAccount(bean, request);
         status.append("STATUS", nonADStatus);
         SelfServiceUtil.appendNonADSuccessHosts(nonADStatus, unlockSuccessHosts);
      }

      if (unlockSuccessHosts.length() > 0) {
         Hashtable keyPairValue = new Hashtable();
         keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(request, loginId));
         String ipAddress = CommonUtil.getIPAddress(request);
         Map result = (HashMap)CommonUtil.getHostDetails(ipAddress);
         keyPairValue.put("hostName", (String)result.get("host"));
         keyPairValue.put("ipAddress", (String)result.get("ip"));
         keyPairValue.put("accounts", unlockSuccessHosts.toString());
         ArrayList nIds = new ArrayList();
         nIds.add(new Long(2L));
         nIds.add(new Long(7L));
         nIds.add(new Long(11L));
         if (sendVia != null) {
            keyPairValue.put(sendVia.equals("MAIL") ? "emailAddress" : "mobileNumber", address);
            keyPairValue.put("sendVia", sendVia);
         }

         if (!operation.equalsIgnoreCase("reset")) {
            if (MobileUtil.isNativeApp(request) && request.getParameterMap().containsKey("DEVICE_ID")) {
               String deviceId = com.manageengine.adssp.server.mobile.MobileUtil.getDeviceID(request);
               keyPairValue.put("EXEMPTED_DEVICE", deviceId);
            }

            PolicyNotifications.sendNotification(domainName, userName, policyId, nIds, keyPairValue);
            AdventNetResourceBundle adminRb = ResourceBundleMgr.getInstance().getBundle();
            keyPairValue.put("action", adminRb.getString("adssp.common.text.unlock"));
            keyPairValue.put("actionPhrase", adminRb.getString("adssp.notification.actio.unlock_acc_admin"));
            keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(request, 1L));
            PolicyNotifications.sendMailToAdmin(domainName, userName, policyId, keyPairValue, "UNLOCK_ACCOUNT", true);
         }
      }

      return status;
   }

   public static JSONObject unlockAccount(DynaValidatorForm bean, HttpServletRequest request) throws Exception {
      request.setAttribute("uAWhileRP", 0L);
      return unlockAccount(bean, request, true);
   }

   public static JSONObject ADUnlockAccount(DynaValidatorForm bean, HttpServletRequest request, boolean shdAddAudit) throws Exception {
      String statusMessage = "adssp.reset_unlock.accounts.reset_result.unlock_acc_success";
      String status = "success";
      String action = "audit.action.unlocked";
      Long loginId = (Long)bean.get("LOGIN_ID");
      JSONObject adMsg = new JSONObject();
      JSONObject adStatus = new JSONObject();
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         String sid = (String)bean.get("OBJECT_SID");
         Long adminId = 1L;
         Long policyId = (Long)bean.get("POLICY_ID");
         String userName = (String)bean.get("USERNAME");
         String domainName = (String)bean.get("DOMAIN_NAME");
         Hashtable userDetails = new Hashtable();
         userDetails.put("USER_DN", (String)bean.get("USER_DN"));
         userDetails.put("USER_NAME", userName);
         userDetails.put("USER_SID", sid);
         userDetails.put("DOMAIN_NAME", domainName);
         userDetails.put("POLICY_ID", policyId);
         String updateInAllDCs = AdvancedPolicyHandler.getRequiredPCValue(policyId, "UPDATE_ALL_DC", "SSPPolicyGeneral");
         String hideLinkAccounts = AdvancedPolicyHandler.getRequiredPCValue(policyId, "HIDE_LINK_ACCOUNTS", "SSPPolicyGeneral");
         String isADOptional = AdvancedPolicyHandler.getRequiredPCValue(policyId, "MAKE_AD_OPTIONAL", "SSPPolicyGeneral");
         if (com.manageengine.adssp.server.mobile.MobileUtil.isADEnable(request)
            || hideLinkAccounts.equalsIgnoreCase("1")
            || isADOptional.equalsIgnoreCase("0")) {
            SelfServiceHandler.unlockUser(adminId, updateInAllDCs, userDetails);
         }

         adMsg.put("sSTATUS", "success");
         if (shdAddAudit) {
            ValidationUtil.addAudit(request, loginId, action, new Integer(1), "adssp.common.text.success");
         }
      } catch (ADSSPException var19) {
         var19.printStackTrace();
         statusMessage = var19.getMessage();
         status = "error";
         adMsg.put("eSTATUS", "error");
         if (shdAddAudit) {
            ValidationUtil.addAudit(request, loginId, action, new Integer(0), statusMessage);
         }
      } catch (Exception var20) {
         var20.printStackTrace();
      }

      request.setAttribute("status", status);
      adMsg.put("DISPLAY_MESSAGE", statusMessage);
      adStatus.put(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"), adMsg);
      return adStatus;
   }

   public static JSONObject ADUnlockAccount(DynaValidatorForm bean, HttpServletRequest request) throws Exception {
      return ADUnlockAccount(bean, request, true);
   }

   public static JSONObject nonAdUnlockAccount(DynaValidatorForm bean, HttpServletRequest request) throws Exception {
      Long policyId = (Long)bean.get("POLICY_ID");
      String userName = (String)bean.get("USERNAME");
      Long loginId = (Long)bean.get("LOGIN_ID");
      IDMAPIFactory.getInstance();
      Long dirTypeId = IDMAPIFactory.getIdmApplicationsImpl().getDefaultDirectoryTypeId();
      String domainName = (String)bean.get("DOMAIN_NAME");
      String action = "audit.action.unlocked";
      String hideLinkAccounts = AdvancedPolicyHandler.getRequiredPCValue(policyId, "HIDE_LINK_ACCOUNTS", "SSPPolicyGeneral");
      JSONArray list = new JSONArray();
      String adStatus = (String)request.getAttribute("adStatus");
      JSONObject nonADStatus = new JSONObject();

      try {
         if (request.getParameterValues("hostlist") == null) {
            if (request.getParameterValues("OtherPlatforms") != null && !hideLinkAccounts.equals("1")) {
               nonADStatus = NonADHandler.unlockUser(userName, list, loginId, dirTypeId);
            } else {
               nonADStatus = NonADHandler.unlockUser(userName, policyId, loginId, dirTypeId);
            }
         } else {
            String[] hostlist = request.getParameterValues("hostlist");

            for (int listcount = 0; listcount < hostlist.length; listcount++) {
               list.put(Long.parseLong(hostlist[listcount]));
            }

            nonADStatus = NonADHandler.unlockUser(userName, list, loginId, dirTypeId);
         }

         if (request.getAttribute("UNLOCK_STATUS") == null) {
            request.setAttribute("NONAD_STATUS", nonADStatus);
         }

         logger.log(Level.INFO, "Custom script started");
         if (!"error".equalsIgnoreCase(adStatus)) {
            JSONObject customScriptValues = AdvancedPolicyHandler.getCustomScriptValues(policyId, 2L);
            if (customScriptValues.length() != 0 && "1".equals(customScriptValues.get("isEnabled"))) {
               Hashtable keyPairValue = new Hashtable();
               keyPairValue.put("userName", userName);
               CustomScript.runCustomScript((String)customScriptValues.get("scriptCommand"), keyPairValue);
            }
         }

         logger.log(Level.INFO, "Custom script finished");
      } catch (Exception var14) {
         var14.printStackTrace();
      }

      if (nonADStatus.toString().contains("eSTATUS")) {
         request.setAttribute("status", "error");
      } else {
         request.setAttribute("status", "success");
      }

      return nonADStatus;
   }

   private static void enforcePwdHistory(
      Long adminId, String cPANLogon, String updateInAllDCs, Hashtable userDetails, HttpServletRequest request, Boolean isUserCantCP
   ) throws Exception {
      String oldPassword = request.getParameter("oldPassword");
      oldPassword = oldPassword != null
         ? SecurityHandler.getDecryptedPassword(Boolean.parseBoolean(request.getParameter("IS_ENCRYPTED")), request.getParameter("oldPassword"), request)
            .trim()
         : "";
      String tempPassword = oldPassword;
      String minPwdAgeStr = request.getParameter("MIN_PWD_AGE");
      String userName = (String)userDetails.get("USER_NAME");
      String password = (String)userDetails.get("PASSWORD");
      String sid = (String)userDetails.get("USER_SID");
      String domainName = (String)userDetails.get("DOMAIN_NAME");
      String objectGuid = (String)userDetails.get("OBJECT_GUID");
      Long policyId = (Long)userDetails.get("POLICY_ID");
      String[] attrList = new String[]{"pwdLastSet"};
      Long userLoginId = ADMPUserHandler.getLoginId(userName, (String)userDetails.get("DOMAIN_NAME"));
      JSONObject pwdProps = ADSSPAPIUtil.getPasswordProperties(userName, domainName, policyId, request);
      Long minPwdAge = (Long)pwdProps.get("MIN_PWD_AGE_ORG") != null ? (Long)pwdProps.get("MIN_PWD_AGE_ORG") : 0L;
      boolean updateUserData = false;

      try {
         SSPSelfServiceQueueHandler.addOperationToQueue(userName, domainName, "enforceHistory");
         logger.log(Level.INFO, "Enforce Pwd History for " + userName + "(" + objectGuid + ") from " + domainName + " domain. ");
         if (oldPassword.equals("")) {
            Boolean resetWitTempPwd = true;
            Properties userProps = UserUtil.getUserTempPwd(userLoginId);
            tempPassword = userProps.getProperty("TEMP_PWD");
            if (!tempPassword.equals("-")) {
               Properties p = UserUtil.getUserObjectDetails(userName, domainName, attrList);
               String pwdLastSetAD = p.getProperty("pwdLastSet");
               String pwdLastSetDB = userProps.getProperty("PASSWORD_LAST_SET");
               if (pwdLastSetAD.equals(pwdLastSetDB)) {
                  resetWitTempPwd = false;
               }
            }

            logger.log(Level.INFO, "Reset with tempPwd is " + resetWitTempPwd + "isUserCantCP " + isUserCantCP);
            if (resetWitTempPwd && !isUserCantCP) {
               tempPassword = PasswordGenerator.generatePassword(policyId, userName, domainName) + System.currentTimeMillis();
               userDetails.put("PASSWORD", tempPassword);
               userDetails.put("RESET_WITH_TEMP_PWD", resetWitTempPwd);
               SelfServiceHandler.resetPassword(adminId, userDetails, updateInAllDCs, userLoginId);
               updateUserData = true;
               if (minPwdAge == 0L) {
                  Hashtable<String, String> pwdDetails = new Hashtable<>();
                  pwdDetails.put("TEMP_PWD", tempPassword);
                  UserUtil.setUserPersonal(userLoginId, pwdDetails);
               }
            }
         }

         userDetails.put("OLD_PASSWORD", tempPassword);
         userDetails.put("NEW_PASSWORD", password);

         try {
            if (minPwdAge > 0L) {
               SelfServiceHandler.changePwdAtNextLogon(domainName, adminId, userName, sid, updateInAllDCs);
            }

            ADHandler.userMustChangePassword((Long)userDetails.get("LOGIN_ID"), updateInAllDCs, userDetails);
            PPEHandler.updatePasswordHistory((Long)userDetails.get("LOGIN_ID"), (String)userDetails.get("NEW_PASSWORD"), (Long)userDetails.get("POLICY_ID"));
         } catch (NativeException var31) {
            if (minPwdAge > 0L) {
               SelfServiceHandler.updateCPANLogon(domainName, adminId, userName, sid, updateInAllDCs, -1);
               Properties pro = UserUtil.getUserObjectDetails(
                  (String)userDetails.get("USER_NAME"), (String)userDetails.get("DOMAIN_NAME"), new String[]{"pwdLastSet"}, false, "samAccountName", true
               );
               Hashtable<String, String> passDetails = new Hashtable<>();
               passDetails.put("PASSWORD_LAST_SET", pro.getProperty("pwdLastSet"));
               UserUtil.setUserPersonal(userLoginId, passDetails);
               updateUserData = true;
            }

            throw new ADSSPException(var31.getExceptionMsg());
         } catch (Exception var32) {
            throw new Exception(var32.getMessage());
         }

         updateUserData = false;
         if (cPANLogon.equals("1")) {
            SelfServiceHandler.changePwdAtNextLogon(domainName, adminId, userName, sid, updateInAllDCs);
         }
      } catch (ADSSPException var33) {
         throw new ADSSPException(var33.getMessage());
      } finally {
         if (updateUserData) {
            Properties p = UserUtil.getUserObjectDetails(userName, domainName, attrList);
            UserUtil.setUserTempPwd(p.getProperty("pwdLastSet"), tempPassword, userLoginId, objectGuid);
         }

         SSPSelfServiceQueueHandler.deleteFromSelfServiceQueue((String)userDetails.get("USER_NAME"), (String)userDetails.get("DOMAIN_NAME"), "enforceHistory");
      }
   }
}
