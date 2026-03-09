package com.manageengine.adssp.server.selfservice.passwordsync;

import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPADAuthenticator;
import com.adventnet.sym.adsm.common.webclient.util.CustomScript;
import com.manageengine.ads.fw.agent.passwordmanager.PMHandler;
import com.manageengine.ads.fw.agent.passwordmanager.PasswordManager;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.nativeapi.SelfServiceActionExecutor;
import com.manageengine.adssp.server.notifications.PolicyNotifications;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.NonADHandler;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class SSPPasswordSyncManager implements PasswordManager {
   private static Logger logger = Logger.getLogger(SSPPasswordSyncManager.class.getName());
   private static List<String> operationsList = Arrays.asList("ChangePassword", "ResetPassword", "enforceHistory");
   private static String resetAction = "audit.action.reset_pwd";
   private static String unlockAction = "audit.action.unlocked";
   private Long policyId;
   private Long loginId;
   private String pwdLastSetinAD;
   private String action;
   private static final Object LICENSE_CHECK_OBJ = new Object();

   public Boolean isValidUser(String userName, String domainName, JSONObject remoteAddr) {
      try {
         String machineName = remoteAddr.getString("HOST_NAME");
         logger.log(
            Level.INFO,
            "PasswordManager was called for the User - "
               + StringUtil.getPartialUserName(userName)
               + " belonging to the Domain - "
               + domainName
               + " from machine - "
               + machineName
         );
         boolean isPSSPurchased = LicenseUtil.isPSSModulePurchased();
         if (!isPSSPurchased) {
            logger.log(Level.INFO, "PS components license not purchased");
            return false;
         } else {
            long resetTime = remoteAddr.optLong("RESET_TIME");
            long systemTime = System.currentTimeMillis();
            Long previousDay = TimeZoneUtil.getDateInMillis(new Date(systemTime), -1);
            if (resetTime < previousDay) {
               logger.log(Level.INFO, "Password Sync agent data received to the product are older than a day,hence this data is neglected");
               return false;
            } else {
               String userDomainName = (String)DomainHandler.getDomainDetails(domainName).get("DOMAIN_NAME");
               Hashtable permissions = ADMPADAuthenticator.isValidDomainUser(userName, userDomainName);
               this.policyId = (Long)permissions.get("policyId");
               this.action = remoteAddr.optString("action", null);
               String resetPassword = AdvancedPolicyHandler.getRequiredPCValue(this.policyId, "RESET_PASSWORD", "PolicyConfiguration");
               if (!Boolean.parseBoolean(resetPassword)) {
                  logger.log(Level.INFO, "User validation returned False");
                  return false;
               } else {
                  for (int attempts = 0; SSPSelfServiceQueueHandler.isOperationExistForUser(userName, domainName, operationsList) && attempts < 100; attempts++) {
                     logger.log(
                        Level.INFO,
                        "Another Self service operation exist in the Queue for the user -: "
                           + StringUtil.getPartialUserName(userName)
                           + "   belonging to the Domain -:"
                           + domainName
                     );
                     Thread.sleep(500L);
                  }

                  synchronized (LICENSE_CHECK_OBJ) {
                     this.loginId = ADSSPUserHandler.getLoginId(userName, userDomainName);
                     if (this.loginId == null) {
                        if (!PMHandler.isNewUserAllowed()) {
                           logger.log(Level.INFO, "Login ID not created as this is a new user created from ADUC");
                           return false;
                        } else {
                           LicenseUtil.isSSPRUserCountExceeded();
                           this.loginId = ADSSPUserHandler.addDomainUser(userName, userDomainName);
                           return true;
                        }
                     } else {
                        LicenseUtil.consumeSSPRLicenseIfNot(this.loginId);
                        return true;
                     }
                  }
               }
            }
         }
      } catch (Exception var18) {
         logger.log(Level.SEVERE, "Exception occurred during User validation", (Throwable)var18);
         return false;
      }
   }

   public void passwordReset(String userName, String password, String domainName, JSONObject remoteAddr) {
      try {
         String userDomainName = (String)DomainHandler.getDomainDetails(domainName).get("DOMAIN_NAME");
         String machineName = remoteAddr.getString("HOST_NAME");
         boolean tempPasswordCompare = MFAUtil.getRequiredPCValue(this.policyId, "CHANGE_PWD_NEXT_LOGON", "SSPSecurity").equals("1")
            && PasswordSyncUtil.isSameTempPassword(this.loginId, password);
         if (tempPasswordCompare) {
            return;
         }

         this.pwdLastSetinAD = PasswordSyncUtil.getPwdLastSet(userName, userDomainName, PasswordSyncUtil.getDomainControllerName(machineName, userDomainName));
         boolean pwdCompare = PasswordSyncUtil.comparePwdLastSet(userName, userDomainName, this.pwdLastSetinAD, password);
         if (!pwdCompare) {
            if ("0".equalsIgnoreCase(this.pwdLastSetinAD)) {
               this.addADAudit(remoteAddr, false);
            }

            return;
         }

         this.addADAudit(remoteAddr, true);
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         String resetSuccessHosts = rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory");
         Long dirTypeId = IDMAPIFactory.getIdmApplicationsImpl().getDefaultDirectoryTypeId();
         JSONObject customScriptValues = AdvancedPolicyHandler.getCustomScriptValues(this.policyId, 1L);
         if ("1".equals(customScriptValues.get("isEnabled"))) {
            Hashtable keyPairValue = new Hashtable();
            keyPairValue.put("userName", userName);
            keyPairValue.put("password", password);
            CustomScript.runCustomScript((String)customScriptValues.get("scriptCommand"), keyPairValue);
         }

         logger.log(Level.INFO, "Custom script finished");
         PPEHandler.updatePasswordHistory(this.loginId, password, this.policyId);
         String statusMessage = "adssp.reset_unlock.accounts.reset_result.unlock_acc_success";
         int status = 1;

         try {
            Long uAWhileRP = new Long(MFAUtil.getRequiredPCValue(this.policyId, "UA_WHILE_RP", "SSPSecurity"));
            String updateInAllDCs = MFAUtil.getRequiredPCValue(this.policyId, "UPDATE_ALL_DC", "SSPPolicyGeneral");
            Properties userPro = UserUtil.getUserObjectDetails(userName, userDomainName, new String[]{"distinguishedName", "objectSID"}, true);
            String userDN = userPro.get("distinguishedName") != null ? ((String)((ArrayList)userPro.get("distinguishedName")).get(0)).toLowerCase() : null;
            String userSid = userPro.get("objectSID") != null ? (String)((ArrayList)userPro.get("objectSID")).get(0) : null;
            Hashtable userDetails = new Hashtable();
            userDetails.put("LOGIN_ID", this.loginId);
            userDetails.put("USER_NAME", userName);
            userDetails.put("DOMAIN_NAME", userDomainName);
            userDetails.put("USER_DN", userDN);
            userDetails.put("USER_SID", userSid);
            userDetails.put("POLICY_ID", this.policyId);
            if (uAWhileRP == 1L) {
               SelfServiceActionExecutor.unlockUser(1L, updateInAllDCs, userDetails);
            }
         } catch (NativeException | ADSSPException var21) {
            logger.log(Level.SEVERE, "Exception in UnlockAccount :: " + var21.getMessage(), (Throwable)var21);
            statusMessage = var21.getMessage();
            status = 0;
         }

         AuditAPI.getInstance()
            .addAuditLog(
               this.loginId,
               UserUtil.getUserId(this.loginId),
               unlockAction,
               System.currentTimeMillis(),
               remoteAddr.optString("HOST_NAME", null),
               remoteAddr.optString("HOST_IP", null),
               new Hashtable(),
               status,
               statusMessage,
               "SyncAgent"
            );
         JSONObject resetPasswordResult = NonADHandler.resetPassword(userName, this.policyId, password, this.loginId, dirTypeId);
         if (resetPasswordResult != null && resetPasswordResult.length() > 0) {
            Iterator it = resetPasswordResult.keys();

            while (it.hasNext()) {
               String cId = it.next().toString();
               JSONObject pwdSyncStatus = resetPasswordResult.getJSONObject(cId);
               String hostName = pwdSyncStatus.optString("HOST_NAME");
               resetSuccessHosts = resetSuccessHosts + (pwdSyncStatus.has("sSTATUS") ? ("".equals(resetSuccessHosts) ? hostName : "," + hostName) : "");
            }

            Long unlockLinkedAccOnRP = new Long(AdvancedPolicyHandler.getRequiredPCValue(this.policyId, "UNLOCK_LINKED_ACC_ON_PWD_RESET", "SSPPolicyGeneral"));
            if (unlockLinkedAccOnRP == 1L) {
               JSONObject unlockAccountResult = NonADHandler.unlockUser(userName, this.policyId, this.loginId, dirTypeId);
               SelfServiceUtil.addPwdSyncAudit(
                  this.loginId,
                  UserUtil.getUserId(userName, userDomainName),
                  unlockAction,
                  remoteAddr.optString("HOST_NAME", null),
                  remoteAddr.optString("HOST_IP", null),
                  null,
                  unlockAccountResult
               );
            }
         }

         logger.log(Level.INFO, "Result from resetPassword" + resetPasswordResult.toString());
         this.sendNotification(userName, password, userDomainName, remoteAddr.optString("HOST_IP", null), resetSuccessHosts);
         SelfServiceUtil.addPwdSyncAudit(
            this.loginId,
            UserUtil.getUserId(userName, userDomainName),
            resetAction,
            remoteAddr.optString("HOST_NAME", null),
            remoteAddr.optString("HOST_IP", null),
            null,
            resetPasswordResult
         );
      } catch (Exception var22) {
         logger.log(Level.SEVERE, "Exception occurred while password sync passwordReset Operation :-", (Throwable)var22);
      }
   }

   public boolean isPwdPolicyEnabled(String domainName) {
      return PPEHandler.isPwdPolicyEnabled(domainName);
   }

   public boolean isHIBPEnabled() {
      return PPEHandler.isHIBPEnabled();
   }

   private void sendNotification(String userName, String password, String domainName, String ipAddr, String accounts) {
      try {
         Hashtable keyPairValue = new Hashtable();
         keyPairValue.put(
            "dateTime",
            TimeZoneUtil.getTimeInCustomFormat(
               System.currentTimeMillis(), TimeZoneUtil.getCustomDateFormat(this.loginId), ResourceBundleMgr.getInstance().getBundle()
            )
         );
         keyPairValue.put("hostName", domainName);
         keyPairValue.put("password", password);
         keyPairValue.put("ipAddress", ipAddr);
         keyPairValue.put("accounts", accounts);
         keyPairValue.put("accessURL", AccessURLHandler.getAccessURL());
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         ArrayList nIds = new ArrayList();
         nIds.add(1L);
         nIds.add(6L);
         nIds.add(10L);
         String status = PolicyNotifications.sendNotification(domainName, userName, this.policyId, nIds, keyPairValue);
         logger.log(Level.INFO, "Password reset notification " + status);
         keyPairValue.put("action", rb.getString("adssp.notification.actio.reset_pwd_admin"));
         keyPairValue.put("actionPhrase", rb.getString("adssp.notification.actio.reset_pwd_admin"));
         PolicyNotifications.sendMailToAdmin(domainName, userName, this.policyId, keyPairValue, "RESET_PASSWORD", true);
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception occurred while sendNotification :-", (Throwable)var10);
      }
   }

   private void addADAudit(JSONObject remoteAddr, boolean isAddToReports) {
      try {
         Long userId = UserUtil.getUserId(this.loginId);
         long resetTime = remoteAddr.optLong("RESET_TIME");
         if (resetTime <= 0L) {
            resetTime = System.currentTimeMillis();
         }

         if (isAddToReports) {
            AuditAPI.getInstance()
               .addAuditLog(
                  this.loginId,
                  userId,
                  resetAction,
                  resetTime,
                  remoteAddr.optString("HOST_NAME", null),
                  remoteAddr.optString("HOST_IP", null),
                  new Hashtable(),
                  1,
                  "adssp.common.text.success",
                  "SyncAgent"
               );
         } else {
            Properties loginProp = CommonUtil.getLoginProperties(userId, "USER_ID");
            String statusMessage = "adssp.reset_unlock.accounts.reset_result.skipped_by_product";
            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
            JSONObject statusResult = AuditAPI.getInstance()
               .setAuditProps(
                  loginProp.getProperty("NAME"),
                  loginProp.getProperty("DOMAINNAME"),
                  resetTime,
                  this.action,
                  remoteAddr.optString("HOST_IP", null),
                  remoteAddr.optString("HOST_NAME", null),
                  "SyncAgent",
                  rb.getString(StringUtil.scriptEscape(statusMessage))
               );
            logger.log(Level.INFO, "calling logForwarder : " + statusResult.toString());
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception occurred while addADAudit :-", (Throwable)var10);
      }
   }
}
