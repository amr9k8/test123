package com.manageengine.adssp.server.selfservice.pss;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.security.PasswordGenerator;
import com.adventnet.sym.adsm.common.webclient.api.authentication.AuthTokenHandler;
import com.adventnet.sym.adsm.common.webclient.util.CustomScript;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.nativeapi.SelfServiceActionExecutor;
import com.manageengine.adssp.server.notifications.PolicyNotifications;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.security.SecurityHandler;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.passwordsync.SSPSelfServiceQueueHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.NonADHandler;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class PasswordSelfServiceResult {
   private static Logger logger = Logger.getLogger(PasswordSelfServiceResult.class.getName());

   public static void doAction(JSONObject requestObject, JSONObject result, JSONObject pssProps) throws Exception {
      String operation = "";
      String statusMessage = "";
      JSONObject statusMsg = new JSONObject();

      try {
         if (CommonUtil.isDemo()) {
            throw new ADSSPException("Demo mode write access", "DEMO_RESTRICTION");
         }

         operation = pssProps.optString("OPERATION");
         String password = SecurityHandler.decryptPassword(requestObject, requestObject.optString("NEW_PASSWORD"));
         String userName = pssProps.optString("DOMAIN_USER_NAME", null);
         String domainName = pssProps.optString("DOMAIN_NAME", null);
         String sid = pssProps.optString("OBJECT_SID", null);
         String objectGuid = pssProps.optString("OBJECT_GUID", null);
         String userDN = pssProps.optString("USER_DN", null);
         Long loginId = pssProps.getLong("LOGIN_ID");
         String action = "audit.action.reset_pwd";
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
               if (operation.equalsIgnoreCase("reset")) {
                  if (password == null) {
                     statusMessage = "Invalid Password";
                  }

                  statusMsg = resetPassword(pssProps, requestObject, result, password);
               } else if (operation.equalsIgnoreCase("unlock")) {
                  action = "audit.action.unlocked";

                  try {
                     statusMsg = unlockAccount(pssProps, requestObject, result);
                  } catch (Exception var15) {
                     statusMessage = var15.getMessage();
                     result.put("status", "error");
                     logger.log(Level.SEVERE, "Exception in doAction :: " + var15.getMessage(), (Throwable)var15);
                     SelfServiceUtil.addAudit(requestObject, loginId, action, new Integer(0), statusMessage);
                  }
               }
            } catch (ADSSPException var16) {
               statusMessage = var16.getMessage();
               result.put("status", "error");
            } catch (Exception var17) {
               logger.log(Level.SEVERE, "Exception in doAction :: " + var17.getMessage(), (Throwable)var17);
               result.put("status", "error");
            }
         } else {
            statusMessage = "adssp.reset_unlock.accounts.reset_result.user_not_found";
         }
      } catch (ADSSPException var18) {
         throw var18;
      } catch (Exception var19) {
         statusMessage = MessageFormat.format("adssp.reset_unlock.accounts.reset_result.error_in_action", var19.getMessage());
         result.put("status", "error");
         logger.log(Level.SEVERE, "Exception in doAction :: " + var19.getMessage(), (Throwable)var19);
      }

      result.put("statusMessage", statusMessage);
      result.put("STATUS", statusMsg);
   }

   public static JSONObject resetPassword(JSONObject pssProps, JSONObject requestObject, JSONObject result, String password) throws Exception {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle((Locale)requestObject.opt("LOCALE"));
      JSONObject notifyStatus = new JSONObject();
      JSONObject status = new JSONObject();
      Long policyId = pssProps.getLong("POLICY_ID");
      Long loginId = pssProps.getLong("LOGIN_ID");
      String reqStatus = "success";
      String userName = pssProps.optString("DOMAIN_USER_NAME", null);
      String domainName = pssProps.optString("DOMAIN_NAME", null);
      String resetSuccessHosts = "";
      String resetFailureHosts = "";
      JSONObject pwdCheckResult = PPEHandler.validatePasswordPolicy(password, "", policyId, userName);
      boolean isValidPassword = pwdCheckResult.optBoolean("pwdCheckResult");
      Hashtable keyPairValue = null;
      if (isValidPassword && PPEHandler.isPHSatisfied(policyId, loginId, password)) {
         if (isADEnable(requestObject)) {
            new JSONObject();
            JSONObject var26 = ADResetPassword(pssProps, requestObject, result, password);
            status.append("STATUS", var26);
            if (result.optString("status", null).equalsIgnoreCase("error")) {
               reqStatus = "error";
            } else {
               HttpSession session = (HttpSession)requestObject.get("SESSION");
               String agent = requestObject.optString("USER_AGENT", null);
               if (agent.contains("NAPP") && loginId != null) {
                  AuthTokenHandler.expireAndGenerateAuthToken(loginId, session, requestObject, status, false);
               }
            }

            String adName = rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory");
            if (var26.has(adName)) {
               JSONObject resetADPswdStatus = var26.getJSONObject(adName);
               resetSuccessHosts = resetSuccessHosts + (resetADPswdStatus.has("sSTATUS") ? adName : "");
               resetFailureHosts = resetFailureHosts + (resetADPswdStatus.has("eSTATUS") ? adName : "");
            }
         }

         result.put("adStatus", reqStatus);
         String isPSOnSuccessEnabled = MFAUtil.getRequiredPCValue(policyId, "PWD_SYNC_ON_SUCCESS", "SSPPolicyGeneral");
         if (reqStatus.equalsIgnoreCase("success") || isPSOnSuccessEnabled.equals("0")) {
            JSONObject nonADStatus = nonAdResetPassword(pssProps, requestObject, result, password);
            status.append("STATUS", nonADStatus);
            if (nonADStatus != null && nonADStatus.length() > 0) {
               JSONArray successHostList = new JSONArray();
               Iterator it = nonADStatus.keys();

               while (it.hasNext()) {
                  String cId = it.next().toString();
                  JSONObject pwdSyncStatus = nonADStatus.getJSONObject(cId);
                  String hostName = pwdSyncStatus.optString("HOST_NAME");
                  String configId = pwdSyncStatus.optString("APP_CONFIG_ID");
                  if (pwdSyncStatus.has("sSTATUS")) {
                     resetSuccessHosts = resetSuccessHosts + (StringUtil.isEmpty(resetSuccessHosts) ? hostName : "," + hostName);
                     successHostList.put(configId);
                  }

                  resetFailureHosts = resetFailureHosts
                     + (pwdSyncStatus.has("eSTATUS") ? (StringUtil.isEmpty(resetFailureHosts) ? hostName : "," + hostName) : "");
               }

               Long unlockLinkedAccOnRP = new Long(AdvancedPolicyHandler.getRequiredPCValue(policyId, "UNLOCK_LINKED_ACC_ON_PWD_RESET", "SSPPolicyGeneral"));
               if (unlockLinkedAccOnRP == 1L) {
                  JSONObject reqObject = new JSONObject(requestObject.toString());
                  reqObject.put("hostlist", StringUtil.encodeURIComponent(successHostList.toString()));
                  nonAdUnlockAccount(pssProps, reqObject, result);
               }
            }
         }

         if (!resetSuccessHosts.equals("") || !resetFailureHosts.equals("")) {
            keyPairValue = new Hashtable();
            keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(requestObject, loginId));
            keyPairValue.put("adminDateTime", TimeZoneUtil.getPresentDateTime(requestObject, 1L));
            String ipAddress = requestObject.optString("IP_ADDRESS", null);
            Map resultMap = com.adventnet.sym.adsm.common.server.util.CommonUtil.getHostDetails(ipAddress);
            keyPairValue.put("hostName", resultMap.get("host"));
            keyPairValue.put("ipAddress", resultMap.get("ip"));
            if (pssProps.has("VERIFIED_MAIL")) {
               keyPairValue.put("emailAddress", pssProps.optString("VERIFIED_MAIL"));
               keyPairValue.put("sendVia", "emailAddress");
            } else if (pssProps.has("VERIFIED_MOBILE")) {
               keyPairValue.put("mobileNumber", pssProps.optString("VERIFIED_MOBILE"));
               keyPairValue.put("sendVia", "mobileNumber");
            }

            if (result.optLong("uAWhileRP") == 1L) {
               keyPairValue.put("unlockStatus", rb.getString("adssp.common.text.unlock") + " - " + (pssProps.optBoolean("UA_status") ? "Success" : "Failure"));
            }

            if (requestObject.optBoolean("IS_NATIVE_APP") && requestObject.has("DEVICE_ID")) {
               keyPairValue.put("EXEMPTED_DEVICE", requestObject.optString("DEVICE_ID", null));
            }

            if (!resetSuccessHosts.equals("")) {
               keyPairValue.put("password", password);
               keyPairValue.put("accounts", resetSuccessHosts);
               notifyStatus = PolicyNotifications.sendPassword(domainName, userName, policyId, keyPairValue);
            }

            if (!resetFailureHosts.equals("")) {
               keyPairValue.put("accounts", resetFailureHosts);
               keyPairValue.put("actionPhrase", rb.getString("adssp.notification.actio.reset_pwd_fail_admin"));
               keyPairValue.put("action", rb.getString("adssp.common.text.reset_pwd"));
               String adminDateTime = (String)keyPairValue.get("adminDateTime");
               if (adminDateTime != null && !"".equals(adminDateTime)) {
                  keyPairValue.put("dateTime", adminDateTime);
               }

               PolicyNotifications.sendMailToAdmin(domainName, userName, policyId, keyPairValue, "RESET_PASSWORD", false);
            }
         }
      } else {
         JSONObject statusObj = new JSONObject();
         String action = "audit.action.reset_pwd";
         String displayMsg = !PPEHandler.isPHSatisfied(policyId, loginId, password)
            ? "adssp.error.reset.password_policy_history"
            : pwdCheckResult.optString("statusMsg", null);
         result.put("status", "error");
         JSONObject statusMsg = new JSONObject();
         statusMsg.put("eSTATUS", "error");
         statusMsg.put("pwdCheckResult", true);
         statusMsg.put("DISPLAY_MESSAGE", displayMsg);
         statusObj.put(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"), statusMsg);
         SelfServiceUtil.addAudit(requestObject, loginId, action, new Integer(0), displayMsg);
         status.append("STATUS", statusObj);
      }

      status.put("notifyStatus", notifyStatus);
      if (result.optString("status", null).equalsIgnoreCase("error")) {
         reqStatus = "error";
      }

      result.put("status", reqStatus);
      if (!"error".equalsIgnoreCase(reqStatus) || ADSSPPersUtil.getSymParamInBool("EXECUTE_SCRIPT_IF_RESET_UNLOCK_FAILS")) {
         JSONObject customScriptValues = AdvancedPolicyHandler.getCustomScriptValues(policyId, 1L);
         if ("1".equals(customScriptValues.get("isEnabled"))) {
            logger.log(Level.INFO, "Custom script started");
            Hashtable keyPair = new Hashtable();
            keyPair.put("userName", userName);
            keyPair.put("password", password);
            CustomScript.runCustomScript((String)customScriptValues.get("scriptCommand"), keyPair);
            logger.log(Level.INFO, "Custom script finished");
         }
      }

      return status;
   }

   private static boolean isADEnable(JSONObject requestObject) throws Exception {
      return requestObject.has("AD") && requestObject.optString("AD", null).equals("enable");
   }

   public static JSONObject ADResetPassword(JSONObject props, JSONObject requestObject, JSONObject result, String password) throws Exception {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
      String statusMessage = "adssp.reset_unlock.accounts.reset_result.reset_pwd_success";
      String status = "success";
      String action = "audit.action.reset_pwd";
      Long loginId = props.getLong("LOGIN_ID");
      JSONObject adMsg = new JSONObject();
      JSONObject adStatus = new JSONObject();

      try {
         String sid = props.optString("OBJECT_SID", null);
         String objectGuid = props.getString("OBJECT_GUID");
         Long adminId = 1L;
         Long policyId = props.getLong("POLICY_ID");
         String userName = props.optString("DOMAIN_USER_NAME", null);
         String domainName = props.optString("DOMAIN_NAME", null);
         JSONObject pwdProps = SelfServiceUtil.getPasswordProperties(userName, domainName, policyId, requestObject);
         String hideLinkAccounts = MFAUtil.getRequiredPCValue(policyId, "HIDE_LINK_ACCOUNTS", "SSPPolicyGeneral");
         String isADOptional = MFAUtil.getRequiredPCValue(policyId, "MAKE_AD_OPTIONAL", "SSPPolicyGeneral");
         adMsg.put("DOMAIN_NAME", domainName);
         adMsg.put("DOMAIN_USER_NAME", userName);
         if (isADEnable(requestObject) || hideLinkAccounts.equalsIgnoreCase("1") || !isADOptional.equalsIgnoreCase("0")) {
            JSONArray colNames = new JSONArray();
            colNames.put("CHANGE_PWD_NEXT_LOGON");
            colNames.put("ENFORCE_PWD_HIS");
            colNames.put("ONLY_PWD_EXPIRED");
            colNames.put("UA_WHILE_RP");
            Boolean isUserPwdExp = pwdProps.optBoolean("USER_PWD_EXPIRED", false);
            Boolean isUserCantCP = pwdProps.optBoolean("USER_CANT_CP", true);
            Boolean isPwdNevExp = pwdProps.optBoolean("PWD_NEVER_EXPIRED", true);
            Long minPwdAge = pwdProps.optLong("MIN_PWD_AGE", 0L);
            Hashtable userDetails = new Hashtable();
            userDetails.put("LOGIN_ID", loginId);
            userDetails.put("USER_DN", props.get("USER_DN"));
            userDetails.put("OBJECT_GUID", props.get("OBJECT_GUID"));
            userDetails.put("USER_NAME", userName);
            userDetails.put("USER_SID", sid);
            userDetails.put("DOMAIN_NAME", domainName);
            userDetails.put("PASSWORD", password);
            userDetails.put("POLICY_ID", policyId);
            result.put("DOMAIN_USER_NAME", userName);
            result.put("NEW_PASSWORD", password);
            result.put("DOMAIN_NAME", domainName);
            result.put("STATUS", "SUCCESS");
            JSONObject colValues = MFAUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
            String cPANLogon = (String)colValues.get("CHANGE_PWD_NEXT_LOGON");
            String enPwdHis = (String)colValues.get("ENFORCE_PWD_HIS");
            String onlyPwdExp = (String)colValues.get("ONLY_PWD_EXPIRED");
            String updateInAllDCs = MFAUtil.getRequiredPCValue(policyId, "UPDATE_ALL_DC", "SSPPolicyGeneral");
            userDetails.put("ENFORCE_PWD_HIS", enPwdHis);
            userDetails.put("ONLY_PWD_EXPIRED", onlyPwdExp);
            userDetails.put("IS_USER_PWD_EXPIRED", isUserPwdExp);
            Long uAWhileRP = new Long((String)colValues.get("UA_WHILE_RP"));
            result.put("uAWhileRP", uAWhileRP);
            result.put("UNLOCK_STATUS", "false");
            boolean alreadyUnlocked = false;
            if ((!isPwdNevExp || minPwdAge <= 0L) && !"0".equals(enPwdHis) && (!"1".equals(onlyPwdExp) || isUserPwdExp) && !isUserCantCP) {
               try {
                  boolean shdAddAudit = false;
                  if (uAWhileRP == 1L) {
                     shdAddAudit = true;
                  }

                  unlockAccount(props, requestObject, result, shdAddAudit);
                  alreadyUnlocked = true;
               } catch (Exception var35) {
                  logger.log(Level.SEVERE, "Exception in unlocking account(UA While RP) :: " + var35.getMessage(), (Throwable)var35);
               }

               enforcePwdHistory(adminId, cPANLogon, updateInAllDCs, userDetails, requestObject, result, isUserCantCP);
            } else {
               SelfServiceActionExecutor.resetPassword(adminId, userDetails, updateInAllDCs, loginId);
               if (cPANLogon.equals("1")) {
                  SelfServiceActionExecutor.changePwdAtNextLogon(domainName, adminId, userName, sid, updateInAllDCs);
               }
            }

            if (uAWhileRP == 1L && !alreadyUnlocked) {
               try {
                  unlockAccount(props, requestObject, result, true);
               } catch (Exception var34) {
                  logger.log(Level.SEVERE, "Exception in unlocking account(UA While RP) :: " + var34.getMessage(), (Throwable)var34);
               }
            }

            result.put("status", "success");
            adMsg.put("sSTATUS", "success");
            SelfServiceUtil.addAudit(requestObject, loginId, action, new Integer(1), "adssp.common.text.success");
         }
      } catch (ADSSPException var36) {
         statusMessage = var36.getMessage();
         status = "error";
         adMsg.put("eSTATUS", "error");
         SelfServiceUtil.addAudit(requestObject, loginId, action, new Integer(0), statusMessage);
      } catch (Exception var37) {
         logger.log(Level.SEVERE, "Exception in unlocking account(UA While RP) :: " + var37.getMessage(), (Throwable)var37);
      }

      result.put("status", status);
      adMsg.put("DISPLAY_MESSAGE", statusMessage);
      adStatus.put(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"), adMsg);
      return adStatus;
   }

   public static JSONObject nonAdResetPassword(JSONObject pssProps, JSONObject requestObject, JSONObject result, String password) throws Exception {
      JSONObject nonADStatus = new JSONObject();

      try {
         String action = "audit.action.reset_pwd";
         Long loginId = pssProps.getLong("LOGIN_ID");
         Long policyId = pssProps.getLong("POLICY_ID");
         String userName = pssProps.optString("DOMAIN_USER_NAME", null);
         String domainName = pssProps.optString("DOMAIN_NAME", null);
         IDMAPIFactory.getInstance();
         Long dirTypeId = IDMAPIFactory.getIdmApplicationsImpl().getDefaultDirectoryTypeId();
         String hideLinkAccounts = MFAUtil.getRequiredPCValue(policyId, "HIDE_LINK_ACCOUNTS", "SSPPolicyGeneral");
         JSONArray list = new JSONArray();
         String adStatus = result.optString("adStatus", null);
         if (!requestObject.has("hostlist")) {
            if (requestObject.has("OtherPlatforms") && !hideLinkAccounts.equals("1")) {
               nonADStatus = NonADHandler.resetPassword(userName, password, list, loginId, dirTypeId);
            } else {
               nonADStatus = NonADHandler.resetPassword(userName, policyId, password, loginId, dirTypeId);
            }
         } else {
            JSONArray hostlist = new JSONArray(StringUtil.decodeURIComponent(requestObject.optString("hostlist", null)));
            HttpSession session = (HttpSession)requestObject.get("SESSION");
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
                  list.put(hostlist.getLong(listcount));
               }
            }

            if (list.length() != 0) {
               nonADStatus = NonADHandler.resetPassword(userName, password, list, loginId, dirTypeId);
            }
         }

         SelfServiceUtil.addPwdSyncAudit(loginId, UserUtil.getUserId(userName, domainName), action, nonADStatus, requestObject);
      } catch (Exception var22) {
         logger.log(Level.SEVERE, "Exception in nonAdResetPassword :: " + var22.getMessage(), (Throwable)var22);
      }

      if (nonADStatus.toString().contains("eSTATUS")) {
         result.put("status", "error");
      } else {
         result.put("status", "success");
      }

      return nonADStatus;
   }

   public static JSONObject unlockAccount(JSONObject pssProps, JSONObject request, JSONObject result, boolean shdAddAudit) throws Exception {
      JSONObject status = new JSONObject();
      Long loginId = pssProps.getLong("LOGIN_ID");
      String reqStatus = "";
      String userName = pssProps.optString("DOMAIN_USER_NAME", null);
      String domainName = pssProps.optString("DOMAIN_NAME", null);
      String operation = pssProps.optString("OPERATION", null);
      String unlockSuccessHosts = "";
      String unlockFailureHosts = "";
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      if (isADEnable(request)) {
         JSONObject adStatus = ADUnlockAccount(pssProps, request, result, shdAddAudit);
         status.append("STATUS", adStatus);
         if (result.optString("status", null).equalsIgnoreCase("error")) {
            reqStatus = "error";
         }

         String adName = rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory");
         if (adStatus.has(adName)) {
            JSONObject unlockADStatus = adStatus.getJSONObject(adName);
            unlockSuccessHosts = unlockSuccessHosts + (unlockADStatus.has("sSTATUS") ? adName : "");
            unlockFailureHosts = unlockFailureHosts + (unlockADStatus.has("eSTATUS") ? adName : "");
         }
      }

      request.put("adStatus", reqStatus);
      Long policyId = pssProps.getLong("POLICY_ID");
      String isULSOnSuccessEnabled = AdvancedPolicyHandler.getRequiredPCValue(policyId, "UNLOCK_SYNC_ON_SUCCESS", "SSPPolicyGeneral");
      if (shdAddAudit && operation.equalsIgnoreCase("unlock") && (reqStatus.equalsIgnoreCase("") || isULSOnSuccessEnabled.equals("0"))) {
         JSONObject nonADStatus = nonAdUnlockAccount(pssProps, request, result);
         status.append("STATUS", nonADStatus);
         Iterator it = nonADStatus.keys();

         while (it.hasNext()) {
            String cId = it.next().toString();
            JSONObject unlockSyncStatus = nonADStatus.getJSONObject(cId);
            String hostName = unlockSyncStatus.optString("HOST_NAME");
            unlockSuccessHosts = unlockSuccessHosts + (unlockSyncStatus.has("sSTATUS") ? ("".equals(unlockSuccessHosts) ? hostName : "," + hostName) : "");
            unlockFailureHosts = unlockFailureHosts + (unlockSyncStatus.has("eSTATUS") ? ("".equals(unlockFailureHosts) ? hostName : "," + hostName) : "");
         }
      }

      if (!unlockSuccessHosts.equals("") || !unlockFailureHosts.equals("")) {
         Hashtable keyPairValue = new Hashtable();
         keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(request, loginId));
         String ipAddress = request.optString("IP_ADDRESS", null);
         Map resultMap = com.adventnet.sym.adsm.common.server.util.CommonUtil.getHostDetails(ipAddress);
         keyPairValue.put("hostName", resultMap.get("host"));
         keyPairValue.put("ipAddress", resultMap.get("ip"));
         if (!unlockSuccessHosts.equals("")) {
            keyPairValue.put("accounts", unlockSuccessHosts);
            ArrayList nIds = new ArrayList();
            nIds.add(new Long(2L));
            nIds.add(new Long(7L));
            nIds.add(new Long(11L));
            if (!operation.equalsIgnoreCase("reset")) {
               if (request.optBoolean("IS_NATIVE_APP") && request.has("DEVICE_ID")) {
                  keyPairValue.put("EXEMPTED_DEVICE", request.optString("DEVICE_ID", null));
               }

               PolicyNotifications.sendNotification(domainName, userName, policyId, nIds, keyPairValue);
               ADSSPResourceBundle adminRb = ResourceBundleMgr.getInstance().getBundle();
               keyPairValue.put("action", adminRb.getString("adssp.common.text.unlock"));
               keyPairValue.put("actionPhrase", adminRb.getString("adssp.notification.actio.unlock_acc_admin"));
               keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(request, 1L));
               PolicyNotifications.sendMailToAdmin(domainName, userName, policyId, keyPairValue, "UNLOCK_ACCOUNT", true);
            } else {
               pssProps.put("UA_status", true);
            }
         }

         if (!unlockFailureHosts.equals("")) {
            if (!pssProps.getString("OPERATION").equals("reset")) {
               ADSSPResourceBundle adminRb = ResourceBundleMgr.getInstance().getBundle();
               keyPairValue.put("accounts", unlockFailureHosts);
               keyPairValue.put("action", adminRb.getString("adssp.common.text.unlock"));
               keyPairValue.put("actionPhrase", adminRb.getString("adssp.notification.actio.unlock_acc_fail_admin"));
               keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(request, 1L));
               PolicyNotifications.sendMailToAdmin(domainName, userName, policyId, keyPairValue, "UNLOCK_ACCOUNT", false);
            } else {
               pssProps.put("UA_status", false);
            }
         }
      }

      if (operation.equalsIgnoreCase("unlock")
         && (!"error".equalsIgnoreCase(reqStatus) || ADSSPPersUtil.getSymParamInBool("EXECUTE_SCRIPT_IF_RESET_UNLOCK_FAILS"))) {
         JSONObject customScriptValues = AdvancedPolicyHandler.getCustomScriptValues(policyId, 2L);
         if (customScriptValues.length() > 0 && "1".equals(customScriptValues.get("isEnabled"))) {
            logger.log(Level.INFO, "Custom script started");
            Hashtable keyPair = new Hashtable();
            keyPair.put("userName", userName);
            CustomScript.runCustomScript((String)customScriptValues.get("scriptCommand"), keyPair);
            logger.log(Level.INFO, "Custom script finished");
         }
      }

      return status;
   }

   public static JSONObject unlockAccount(JSONObject pssProps, JSONObject request, JSONObject result) throws Exception {
      return unlockAccount(pssProps, request, result, true);
   }

   public static JSONObject ADUnlockAccount(JSONObject pssProps, JSONObject request, JSONObject result, boolean shdAddAudit) throws Exception {
      Long loginId = pssProps.getLong("LOGIN_ID");
      String statusMessage = "adssp.reset_unlock.accounts.reset_result.unlock_acc_success";
      String status = "success";
      String action = "audit.action.unlocked";
      JSONObject adMsg = new JSONObject();
      JSONObject adStatus = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         Long adminId = 1L;
         Long policyId = pssProps.getLong("POLICY_ID");
         String sid = pssProps.optString("OBJECT_SID", null);
         String userName = pssProps.optString("DOMAIN_USER_NAME", null);
         String domainName = pssProps.optString("DOMAIN_NAME", null);
         Hashtable userDetails = new Hashtable();
         userDetails.put("USER_DN", pssProps.get("USER_DN"));
         userDetails.put("USER_NAME", userName);
         userDetails.put("USER_SID", sid);
         userDetails.put("DOMAIN_NAME", domainName);
         userDetails.put("POLICY_ID", policyId);
         String updateInAllDCs = MFAUtil.getRequiredPCValue(policyId, "UPDATE_ALL_DC", "SSPPolicyGeneral");
         String hideLinkAccounts = MFAUtil.getRequiredPCValue(policyId, "HIDE_LINK_ACCOUNTS", "SSPPolicyGeneral");
         String isADOptional = MFAUtil.getRequiredPCValue(policyId, "MAKE_AD_OPTIONAL", "SSPPolicyGeneral");
         if (isADEnable(request) || hideLinkAccounts.equalsIgnoreCase("1") || isADOptional.equalsIgnoreCase("0")) {
            SelfServiceActionExecutor.unlockUser(adminId, updateInAllDCs, userDetails);
         }

         adMsg.put("sSTATUS", "success");
         if (shdAddAudit) {
            SelfServiceUtil.addAudit(request, loginId, action, new Integer(1), "adssp.common.text.success");
         }
      } catch (NativeException | ADSSPException var20) {
         logger.log(Level.SEVERE, "Exception in ADUnlockAccount :: " + var20.getMessage(), (Throwable)var20);
         statusMessage = var20.getMessage();
         status = "error";
         adMsg.put("eSTATUS", "error");
         if (shdAddAudit) {
            SelfServiceUtil.addAudit(request, loginId, action, new Integer(0), statusMessage);
         }
      } catch (Exception var21) {
         logger.log(Level.SEVERE, "Exception in ADUnlockAccount :: " + var21.getMessage(), (Throwable)var21);
      }

      result.put("status", status);
      adMsg.put("DISPLAY_MESSAGE", statusMessage);
      adStatus.put(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"), adMsg);
      return adStatus;
   }

   public static JSONObject ADUnlockAccount(JSONObject pssProps, JSONObject request, JSONObject result) throws Exception {
      return ADUnlockAccount(pssProps, request, result, true);
   }

   public static JSONObject nonAdUnlockAccount(JSONObject pssProps, JSONObject request, JSONObject result) throws Exception {
      Long policyId = pssProps.getLong("POLICY_ID");
      Long loginId = pssProps.getLong("LOGIN_ID");
      IDMAPIFactory.getInstance();
      Long dirTypeId = IDMAPIFactory.getIdmApplicationsImpl().getDefaultDirectoryTypeId();
      String userName = pssProps.optString("DOMAIN_USER_NAME", null);
      String domainName = pssProps.optString("DOMAIN_NAME", null);
      String action = "audit.action.unlocked";
      String hideLinkAccounts = MFAUtil.getRequiredPCValue(policyId, "HIDE_LINK_ACCOUNTS", "SSPPolicyGeneral");
      String adStatus = request.optString("adStatus", null);
      JSONArray list = new JSONArray();
      JSONObject nonADStatus = new JSONObject();

      try {
         if (!request.has("hostlist")) {
            if (request.has("OtherPlatforms") && !hideLinkAccounts.equals("1")) {
               nonADStatus = NonADHandler.unlockUser(userName, list, loginId, dirTypeId);
            } else {
               nonADStatus = NonADHandler.unlockUser(userName, policyId, loginId, dirTypeId);
            }
         } else {
            JSONArray hostlist = new JSONArray(StringUtil.decodeURIComponent(request.optString("hostlist", null)));

            for (int listcount = 0; listcount < hostlist.length(); listcount++) {
               list.put(hostlist.optLong(listcount));
            }

            nonADStatus = NonADHandler.unlockUser(userName, list, loginId, dirTypeId);
         }

         SelfServiceUtil.addPwdSyncAudit(loginId, UserUtil.getUserId(userName, domainName), action, nonADStatus, request);
         if (request.has("UNLOCK_STATUS")) {
            request.put("NONAD_STATUS", nonADStatus);
         }
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception in nonAdUnlockAccount :: " + var15.getMessage(), (Throwable)var15);
      }

      if (nonADStatus.toString().contains("eSTATUS")) {
         result.put("status", "error");
      } else {
         result.put("status", "success");
      }

      return nonADStatus;
   }

   private static void enforcePwdHistory(
      Long adminId, String cPANLogon, String updateInAllDCs, Hashtable userDetails, JSONObject requestObject, JSONObject result, Boolean isUserCantCP
   ) throws Exception {
      String oldPassword = "";
      if (requestObject.optBoolean("IS_NATIVE_APP")) {
         oldPassword = SecurityHandler.getDecryptedPassword(
            Boolean.parseBoolean(requestObject.optString("IS_ENCRYPTED")), requestObject.optString("OLD_PASSWORD"), requestObject
         );
      } else {
         oldPassword = ClientEncryptionHandler.getPlainText(requestObject.optString("OLD_PASSWORD"));
      }

      String tempPassword = oldPassword.trim();
      String userName = (String)userDetails.get("USER_NAME");
      String password = (String)userDetails.get("PASSWORD");
      String sid = (String)userDetails.get("USER_SID");
      String domainName = (String)userDetails.get("DOMAIN_NAME");
      String objectGuid = (String)userDetails.get("OBJECT_GUID");
      String[] attrList = new String[]{"pwdLastSet"};
      Long policyId = (Long)userDetails.get("POLICY_ID");
      Long userLoginId = ADSSPUserHandler.getLoginId(userName, (String)userDetails.get("DOMAIN_NAME"));
      JSONObject pwdProps = SelfServiceUtil.getPasswordProperties(userName, domainName, policyId, requestObject);
      Long minPwdAge = pwdProps.get("MIN_PWD_AGE") != null ? (Long)pwdProps.get("MIN_PWD_AGE") : 0L;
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
               if (!pwdLastSetAD.equals("0") && pwdLastSetAD.equals(pwdLastSetDB)) {
                  resetWitTempPwd = false;
               }
            }

            logger.log(Level.INFO, "Reset with tempPwd is " + resetWitTempPwd + "isUserCantCP " + isUserCantCP);
            if (resetWitTempPwd && !isUserCantCP) {
               tempPassword = PasswordGenerator.generatePassword(policyId, userName, domainName) + System.currentTimeMillis();
               userDetails.put("PASSWORD", tempPassword);
               userDetails.put("RESET_WITH_TEMP_PWD", resetWitTempPwd);
               SelfServiceActionExecutor.resetPassword(adminId, userDetails, updateInAllDCs, userLoginId);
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
               SelfServiceActionExecutor.changePwdAtNextLogon(domainName, adminId, userName, sid, updateInAllDCs);
            }

            ADHandler.userMustChangePassword(adminId, updateInAllDCs, userDetails);
            PPEHandler.updatePasswordHistory((Long)userDetails.get("LOGIN_ID"), (String)userDetails.get("NEW_PASSWORD"), (Long)userDetails.get("POLICY_ID"));
         } catch (NativeException var31) {
            if (minPwdAge > 0L) {
               SelfServiceActionExecutor.updateCPANLogon(domainName, adminId, userName, sid, updateInAllDCs, -1);
               updateUserData = true;
            }

            throw new ADSSPException(var31.getExceptionMsg());
         } catch (Exception var32) {
            throw new Exception(var32.getMessage());
         }

         updateUserData = false;
         if (cPANLogon.equals("1")) {
            SelfServiceActionExecutor.changePwdAtNextLogon(domainName, adminId, userName, sid, updateInAllDCs);
            if (oldPassword.equals("")) {
               updateUserData = true;
            }
         }
      } catch (ADSSPException var33) {
         throw new ADSSPException(var33.getMessage());
      } finally {
         if (updateUserData) {
            Properties p = UserUtil.getUserObjectDetails(userName, domainName, attrList, false, "samAccountName", true);
            UserUtil.setUserTempPwd(p.getProperty("pwdLastSet"), tempPassword, userLoginId, objectGuid);
         }

         SSPSelfServiceQueueHandler.deleteFromSelfServiceQueue((String)userDetails.get("USER_NAME"), (String)userDetails.get("DOMAIN_NAME"), "enforceHistory");
      }
   }
}
