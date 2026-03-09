package com.manageengine.adssp.server.api.idmf;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPADAuthenticator;
import com.manageengine.ads.fw.iamapps.handler.IAMAttributeHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.nativeapi.SelfServiceActionExecutor;
import com.manageengine.adssp.server.selfservice.passwordsync.PasswordSyncUtil;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.IDMConstants;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAttributeHandler;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.IDMBasePasswordSyncAppImpl;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.adlds.ADLDSException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class MultiADPasswordSyncHandler extends IDMBasePasswordSyncAppImpl {
   private static Logger logger = Logger.getLogger(MultiADPasswordSyncHandler.class.getName());
   private JSONObject host = null;
   private JSONObject status = new JSONObject();
   private JSONArray statusArray = new JSONArray();

   public boolean authenticate(JSONObject details) throws Exception {
      JSONObject hash = DomainHandler.getDomainDetails(details.optString("DOMAIN_NAME", null));
      return hash.length() != 0;
   }

   public void changePassword(JSONObject details) throws Exception {
      details.put("operation", "change");
      this.resetPassword(details);
   }

   public Boolean isUserFound(JSONObject userDetails) throws Exception {
      try {
         String searchUserValue = userDetails.optString("END_USER_NAME", null);
         String hostName = userDetails.optString("DOMAIN_NAME", null);
         String isAutoLinked = (String)userDetails.get("IS_AUTO_LINKING_ENABLED");
         Long appConfigId = Long.parseLong(userDetails.optString("APP_CONFIG_ID", null));
         Long appId = Long.parseLong(userDetails.optString("APP_ID", null));
         String appAttribName = "";
         if (isAutoLinked.equalsIgnoreCase("true")) {
            IDMAPIFactory.getInstance();
            Long dirTypeId = IDMAPIFactory.getIdmApplicationsImpl().getDefaultDirectoryTypeId();
            JSONObject accMappingData = IDMAttributeHandler.getAccountMappingData(appConfigId, dirTypeId, appId, IDMAppHandler.PWD_SYNC_MODULE_FLAG);
            appAttribName = accMappingData.optString("TARGET_ATTRIBUTE_NAME", null);
         } else {
            appAttribName = IAMAttributeHandler.getDefaultAppAttribute(appId);
         }

         logger.log(Level.INFO, "Mapped attribute in the synced AD is " + appAttribName);
         Properties userPro = UserUtil.getUserObjectDetails(
            searchUserValue,
            hostName,
            new String[]{"distinguishedName", "memberOf", "primaryGroupID", "objectSID", "objectGUID", "samAccountName"},
            true,
            appAttribName
         );
         if (userPro == null || userPro.isEmpty()) {
            logger.log(Level.INFO, "User not found");
            return false;
         }

         if (userPro.containsKey("ERR_MSG")) {
            logger.log(Level.INFO, userPro.getProperty("ERR_MSG"));
            return false;
         }

         Boolean isMultipleAccountsMatched = (Boolean)userPro.get("multipleAccountsMatched");
         if (isMultipleAccountsMatched != null && isMultipleAccountsMatched) {
            logger.log(Level.INFO, "Multiple Accounts matched for the user");
            return false;
         }

         String targetUserName = searchUserValue;
         List targetUserNameList = (ArrayList)userPro.get("samAccountName");
         if (targetUserNameList != null) {
            targetUserName = (String)targetUserNameList.get(0);
         }

         userDetails.put("TARGET_USER_NAME", targetUserName);
      } catch (Exception var12) {
         logger.log(Level.INFO, "Message:::" + var12.getMessage());
         return false;
      }

      return true;
   }

   public ArrayList getTargetUserDetails(JSONObject details) throws Exception {
      ArrayList userDetailsList = new ArrayList();
      String targetName = details.optString("END_USER_NAME", null);
      String targetDomainName = details.optString("DOMAIN_NAME", null);
      String appAttribName = details.optString("MAPPED_APP_ATTRIBUTE", null);
      logger.log(Level.INFO, "Mapped attribute in the synced AD is " + appAttribName);
      ArrayList userlist = UserUtil.getUserObjectList(
         targetName,
         targetDomainName,
         new ArrayList<>(Arrays.asList("distinguishedName", "memberOf", "primaryGroupID", "objectSID", "objectGUID", "samAccountName")),
         true,
         appAttribName,
         true
      );
      Long appConfigId = details.optLong("APP_CONFIG_ID");
      Boolean SSPSForMultiUser = Boolean.valueOf(IDMAppHandler.getAppConfigParams(appConfigId, "ALLOW_PS_FOR_MULTI_MATCHED_USER_ACC"));
      String multipleUserLimit = IDMAppHandler.getAppConfigParams(appConfigId, "MULTI_MATCHED_USER_ACC_LIMIT");
      Long multipleUserLimitForSSPS = multipleUserLimit != null ? Long.valueOf(multipleUserLimit) : IDMConstants.DEFAULT_MULTI_MATCHED_USER_ACC_LIMIT;
      if (userlist.size() > 1 && !SSPSForMultiUser) {
         throw new Exception("adssp.reset_unlock.accounts.multiple_acc_matched");
      } else if (userlist.size() > multipleUserLimitForSSPS) {
         throw new Exception("adssp.reset_unlock.accounts.multi_mached_user_acc_limit_exceeded");
      } else {
         for (int i = 0; i < userlist.size(); i++) {
            Properties userPro = (Properties)userlist.get(i);
            if (userPro.containsKey("ERR_MSG")) {
               throw new Exception((String)userPro.get("ERR_MSG"));
            }

            ArrayList<String> userNameList = (ArrayList<String>)userPro.get("samAccountName");
            targetName = userNameList.get(0);
            Hashtable userDetails = new Hashtable();
            userDetails.put("USER_NAME", targetName);
            ArrayList userDNList = (ArrayList)userPro.get("distinguishedName");
            String userDN = "";
            if (userDNList != null) {
               userDN = ((String)userDNList.get(0)).toLowerCase();
            }

            userDetails.put("USER_DN", userDN);
            userDetails.put("USER_SID", ((ArrayList)userPro.get("objectSID")).get(0));
            userDetails.put("DOMAIN_NAME", targetDomainName);
            Long loginId = UserUtil.getLoginId(targetName, targetDomainName);
            Long policyId = loginId != null ? PolicyHandler.getPolicyId(loginId) : null;
            if (loginId != null && policyId != null) {
               userDetails.put("POLICY_ID", policyId);
            }

            userDetailsList.add(userDetails);
         }

         return userDetailsList;
      }
   }

   public void resetPassword(JSONObject details) throws Exception {
      Hashtable userDetails = new Hashtable();
      if (!details.getBoolean("IS_AUTO_LINKING_ENABLED")) {
         details.put("END_USER_NAME", getlinkedAccountName(details.optString("END_USER_NAME", null), details.optString("DOMAIN_NAME", null)));
      }

      ArrayList userDetailsList;
      try {
         userDetailsList = this.getTargetUserDetails(details);
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception occurred while getting target user details", (Throwable)var12);
         String errorMessage = var12.getMessage();
         if (errorMessage.equalsIgnoreCase("adssp.native.err.old_pwd_wrong_or_domainsettings_wrong")) {
            errorMessage = "adssp.custom.error.text_service_acc_expired";
         } else if (errorMessage.equalsIgnoreCase("adssp.reset_unlock.accounts.multiple_acc_matched")) {
            errorMessage = "adssp.reset_unlock.accounts.multiple_acc_matched";
         } else if (errorMessage.equalsIgnoreCase("adssp.reset_unlock.accounts.multi_mached_user_acc_limit_exceeded")) {
            errorMessage = "adssp.reset_unlock.accounts.multi_mached_user_acc_limit_exceeded";
         } else {
            errorMessage = "adssp.nonad.pwdsync.activedirectory.password_reset_failure";
            if (details.has("operation") && details.optString("operation", null).equals("change")) {
               errorMessage = "adssp.nonad.pwdsync.activedirectory.password_change_failure";
            }
         }

         this.status.put("eSTATUS", errorMessage);
         this.status.put("DISPLAY_MESSAGE", errorMessage + "_message");
         this.statusArray.put(this.status);
         return;
      }

      for (int i = 0; i < userDetailsList.size(); i++) {
         String statusMessage = "adssp.reset_unlock.accounts.reset_result.reset_pwd_success";
         String errorStatus = "success";
         boolean isSkipped = false;

         try {
            String password = details.optString("NEW_PASSWORD", null);
            userDetails = (Hashtable)userDetailsList.get(i);
            userDetails.put("PASSWORD", password);
            String updateInAllDCs = "true";
            if (userDetails.get("POLICY_ID") != null) {
               updateInAllDCs = MFAUtil.getRequiredPCValue((Long)userDetails.get("POLICY_ID"), "UPDATE_ALL_DC", "SSPPolicyGeneral");
            }

            String domainName = details.optString("DOMAIN_NAME");
            Long targetLoginId = 0L;
            if (Boolean.parseBoolean(ADSSPPersUtil.getSyMParameter("COMPARE_PASSWORD_LAST_SET_ON_SYNC"))
               && !PasswordSyncUtil.comparePwdLastSet(
                  (String)userDetails.get("USER_NAME"), domainName, PasswordSyncUtil.getMaxPwdLastSet(userDetails, updateInAllDCs), password, false, true
               )) {
               isSkipped = true;
            } else {
               SelfServiceActionExecutor.resetPassword(1L, userDetails, updateInAllDCs, targetLoginId);
               logger.log(Level.INFO, "multi-domain sync reset done successfully");
            }
         } catch (Exception var13) {
            logger.log(Level.SEVERE, "Exception occurred in resetPassword", (Throwable)var13);
            statusMessage = var13.getMessage();
            if (statusMessage == null) {
               statusMessage = "adssp.nonad.pwdsync.activedirectory.password_reset_failure";
               if (details.has("operation") && details.optString("operation", null).equals("change")) {
                  statusMessage = "adssp.nonad.pwdsync.activedirectory.password_change_failure";
               }
            } else if (statusMessage.equalsIgnoreCase("adssp.native.err.old_pwd_wrong_or_domainsettings_wrong")) {
               statusMessage = "adssp.custom.error.text_service_acc_expired";
            }

            errorStatus = "error";
         }

         JSONObject status = new JSONObject();
         if (!errorStatus.equalsIgnoreCase("success")) {
            status.put("eSTATUS", statusMessage);
            status.put("DISPLAY_MESSAGE", statusMessage + "_message");
         } else if (!isSkipped) {
            logger.log(
               Level.INFO,
               "Password Reset in Active Directory Server for the user: "
                  + (String)details.get("END_USER_NAME")
                  + "("
                  + userDetails.get("USER_NAME")
                  + ") is done"
            );
            status.put("sSTATUS", "adssp.nonad.pwdsync.activedirectory.password_reset_success");
            if (details.has("operation") && details.optString("operation", null).equals("change")) {
               status.put("sSTATUS", "adssp.nonad.pwdsync.activedirectory.password_change_success");
            }

            status.put("DISPLAY_MESSAGE", status.optString("sSTATUS") + "_message");
         } else {
            logger.log(
               Level.INFO, "Skipping multi-domain sync reset for domain {0} as the same password was set within 6 minutes", details.optString("DOMAIN_NAME")
            );
            status.put("sSTATUS", "adssp.reset_unlock.accounts.reset_result.skipped");
            status.put("DISPLAY_MESSAGE", status.optString("sSTATUS") + "_message");
         }

         status.put("ACTUAL_USER_NAME", userDetails.get("USER_NAME"));
         this.statusArray.put(status);
      }
   }

   public void unlockUser(JSONObject details) throws Exception {
      Hashtable userDetails = new Hashtable();
      if (!details.getBoolean("IS_AUTO_LINKING_ENABLED")) {
         details.put("END_USER_NAME", getlinkedAccountName(details.optString("END_USER_NAME", null), details.optString("DOMAIN_NAME", null)));
      }

      ArrayList userDetailsList;
      try {
         userDetailsList = this.getTargetUserDetails(details);
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception occurred while getting target user details", (Throwable)var8);
         String errorMessage = var8.getMessage();
         if (errorMessage.equalsIgnoreCase("adssp.native.err.old_pwd_wrong_or_domainsettings_wrong")) {
            errorMessage = "adssp.custom.error.text_service_acc_expired";
         } else if (errorMessage.equalsIgnoreCase("adssp.reset_unlock.accounts.multiple_acc_matched")) {
            errorMessage = "adssp.reset_unlock.accounts.multiple_acc_matched";
         } else if (errorMessage.equalsIgnoreCase("adssp.reset_unlock.accounts.multi_mached_user_acc_limit_exceeded")) {
            errorMessage = "adssp.reset_unlock.accounts.multi_mached_user_acc_limit_exceeded";
         } else {
            errorMessage = "adssp.nonad.pwdsync.activedirectory.password_reset_failure";
            if (details.has("operation") && details.optString("operation", null).equals("change")) {
               errorMessage = "adssp.nonad.pwdsync.activedirectory.password_change_failure";
            }
         }

         this.status.put("eSTATUS", errorMessage);
         this.status.put("DISPLAY_MESSAGE", errorMessage + "_message");
         this.statusArray.put(this.status);
         return;
      }

      for (int i = 0; i < userDetailsList.size(); i++) {
         String statusMessage = "adssp.nonad.pwdsync.activedirectory.account_unlock_success";
         String errorStatus = "success";

         try {
            userDetails = (Hashtable)userDetailsList.get(i);
            String updateInAllDCs = "true";
            SelfServiceActionExecutor.unlockUser(1L, updateInAllDCs, userDetails);
            logger.log(Level.INFO, "Account Unlock for the user: " + (String)details.get("END_USER_NAME") + " is done");
         } catch (Exception var9) {
            logger.log(Level.SEVERE, "Exception occurred in unlockUser", (Throwable)var9);
            statusMessage = var9.getMessage();
            if (statusMessage == null) {
               statusMessage = "adssp.nonad.pwdsync.activedirectory.account_unlock_failure";
            } else if (statusMessage.equalsIgnoreCase("adssp.native.err.old_pwd_wrong_or_domainsettings_wrong")) {
               statusMessage = "adssp.custom.error.text_service_acc_expired";
            }

            errorStatus = "error";
         }

         JSONObject status = new JSONObject();
         if (!errorStatus.equalsIgnoreCase("success")) {
            status.put("eSTATUS", statusMessage);
            status.put("DISPLAY_MESSAGE", statusMessage + "_message");
         } else {
            status.put("sSTATUS", "adssp.nonad.pwdsync.activedirectory.account_unlock_success");
            status.put("DISPLAY_MESSAGE", status.optString("sSTATUS") + "_message");
         }

         status.put("ACTUAL_USER_NAME", userDetails.get("USER_NAME"));
         this.statusArray.put(status);
      }
   }

   public Object getStatus() {
      return this.statusArray;
   }

   public boolean connectAccount(JSONObject details) throws Exception {
      String username = (String)details.get("USER_NAME");
      String password = (String)details.get("PASSWORD");
      String domainName = (String)details.get("DOMAIN_NAME");
      String isSSLEnabled = ADSSPPersUtil.checkLDAPSSL();
      username = getlinkedAccountName(username, domainName);
      Properties statusProp = ADHandler.DomainUserADAuth(null, domainName, username, password, isSSLEnabled);
      String auth = statusProp.getProperty("IsAuthenticated");
      String status = statusProp.getProperty("Status");
      if (status == null) {
         status = statusProp.getProperty("Bind_Error");
      }

      boolean result = auth != null && !auth.equalsIgnoreCase("false");
      if (!result) {
         String statusMessage = status == null ? "adssp.login.common.error.invalid_username" : ADMPADAuthenticator.getLoginStatusMsg(status);
         if (statusMessage.equalsIgnoreCase("adssp.login.common.error.invalid_login")) {
            statusMessage = "adssp.login.common.error.invalid_username";
         }

         throw new ADLDSException(statusMessage);
      } else {
         return true;
      }
   }

   public static String getlinkedAccountName(String userName, String domainName) {
      String logonName = (String)UserUtil.getLogonNameFromUPN(userName, domainName).get("userName");
      return logonName != "" ? logonName : userName;
   }

   public JSONObject getUserDetails(JSONObject details) throws Exception {
      return null;
   }
}
