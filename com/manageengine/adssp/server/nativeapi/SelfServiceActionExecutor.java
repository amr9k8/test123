package com.manageengine.adssp.server.nativeapi;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.selfservice.passwordsync.SSPSelfServiceQueueHandler;
import com.manageengine.adssp.server.util.UserUtil;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Logger;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class SelfServiceActionExecutor {
   private static Logger logger = Logger.getLogger(SelfServiceActionExecutor.class.getName());
   private static String resetPassword = "ResetPassword";
   private static String changePassword = "ChangePassword";
   private static String unlockAccount = "UnlockAccount";

   public static void resetPassword(Long adminId, Hashtable userDetails, String updateInAllDCs, Long loginId) throws Exception {
      try {
         SSPSelfServiceQueueHandler.addOperationToQueue((String)userDetails.get("USER_NAME"), (String)userDetails.get("DOMAIN_NAME"), resetPassword);
         ADHandler.setPassword(adminId, userDetails, updateInAllDCs);
         Boolean resetWitTempPwd = (Boolean)userDetails.get("RESET_WITH_TEMP_PWD");
         if (resetWitTempPwd != null && resetWitTempPwd) {
            userDetails.put("RESET_WITH_TEMP_PWD", false);
         }

         if (loginId != 0L && (resetWitTempPwd == null || !resetWitTempPwd)) {
            PPEHandler.updatePasswordHistory(loginId, (String)userDetails.get("PASSWORD"), (Long)userDetails.get("POLICY_ID"));
         }
      } catch (NativeException var8) {
         throw new ADSSPException(var8.getExceptionMsg());
      } finally {
         SSPSelfServiceQueueHandler.deleteFromSelfServiceQueue((String)userDetails.get("USER_NAME"), (String)userDetails.get("DOMAIN_NAME"), resetPassword);
      }
   }

   public static void changePwdAtNextLogon(String domainName, Long loginId, String logonName, String sid, String allDC) throws Exception {
      updateCPANLogon(domainName, loginId, logonName, sid, allDC, 0);
   }

   public static void updateCPANLogon(String domainName, Long loginId, String logonName, String sid, String allDC, int pwdLastSetValue) throws Exception {
      Boolean chCantCP = ADHandler.checkCantChangePassword(domainName, loginId, sid);
      Boolean chPwdNevExp = ADHandler.checkPasswordNeverExpires(domainName, loginId, sid);
      if (!chCantCP && !chPwdNevExp) {
         ArrayList setAttributeList = new ArrayList();
         Properties p = new Properties();
         p.put("DATA_HANDLER_TYPE", new Long(10L));
         p.put("ATTRIB_VALUE_COUNT", new Long(1L));
         p.put("ATTRIB_LDAP_NAME", "pwdLastSet");
         p.put("ATTRIB_VALUE", new Long(pwdLastSetValue));
         setAttributeList.add(p);
         ADHandler.modifyUser(domainName, loginId, sid, logonName, setAttributeList, new ArrayList(), null, new ArrayList(), null, allDC);
      }
   }

   public static void changePassword(JSONObject requestObject) throws Exception {
      String domainName = requestObject.optString("domainName", null);
      String userName = requestObject.optString("loginName", null);

      try {
         String sid = UserUtil.getSID(domainName, userName);
         if (sid == null) {
            throw new ADSSPException("adssp.reset_unlock.accounts.rp_ua.error_incomplete_data");
         }

         SSPSelfServiceQueueHandler.addOperationToQueue(userName, domainName, changePassword);
         HttpSession session = (HttpSession)requestObject.get("SESSION");
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Hashtable userDetails = new Hashtable();
         userDetails.put("USER_NAME", userName);
         String userDN = (String)session.getAttribute("USER_DN");
         if (userDN == null) {
            userDN = UserUtil.getUserDNFrmDB(domainName, userName);
         }

         String oldPassword = requestObject.optString("oldPassword", null);
         String newPassword = requestObject.optString("newPassword", null);
         userDetails.put("USER_DN", userDN);
         userDetails.put("USER_SID", sid);
         userDetails.put("OLD_PASSWORD", oldPassword);
         userDetails.put("NEW_PASSWORD", newPassword);
         userDetails.put("DOMAIN_NAME", domainName);
         JSONArray colNames = new JSONArray();
         colNames.put("UPDATE_ALL_DC");
         JSONObject colValues = MFAUtil.getRequiredPCValues(requestObject.getLong("policyId"), colNames, "SSPPolicyGeneral");
         String updateInAllDCs = colValues.optString("UPDATE_ALL_DC", null);
         ADHandler.changePassword(loginId, updateInAllDCs, userDetails);
         Hashtable<String, String> pwdDetails = new Hashtable<>();
         pwdDetails.put("TEMP_PWD", "-");
         UserUtil.setUserPersonal(loginId, pwdDetails);
         PPEHandler.updatePasswordHistory(loginId, (String)userDetails.get("NEW_PASSWORD"), requestObject.getLong("policyId"));
      } catch (NativeException var18) {
         throw new ADSSPException(var18.getExceptionMsg());
      } catch (Exception var19) {
         throw new Exception(var19.getMessage());
      } finally {
         SSPSelfServiceQueueHandler.deleteFromSelfServiceQueue(userName, domainName, changePassword);
      }
   }

   public static void userMustChangePassword(JSONObject requestObject) throws Exception {
      String domainName = requestObject.optString("domainName", null);
      String userName = requestObject.optString("loginName", null);

      try {
         String sid = UserUtil.getSID(domainName, userName);
         if (sid == null) {
            throw new ADSSPException("adssp.reset_unlock.accounts.rp_ua.error_incomplete_data");
         }

         SSPSelfServiceQueueHandler.addOperationToQueue(userName, domainName, changePassword);
         HttpSession session = (HttpSession)requestObject.get("SESSION");
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Hashtable userDetails = new Hashtable();
         userDetails.put("USER_NAME", userName);
         String userDN = (String)session.getAttribute("USER_DN");
         if (userDN == null) {
            userDN = UserUtil.getUserDNFrmDB(domainName, userName);
         }

         userDetails.put("USER_DN", userDN);
         userDetails.put("USER_SID", sid);
         String oldPassword = requestObject.optString("oldPassword", null);
         String newPassword = requestObject.optString("newPassword", null);
         userDetails.put("OLD_PASSWORD", oldPassword);
         userDetails.put("NEW_PASSWORD", newPassword);
         userDetails.put("DOMAIN_NAME", domainName);
         JSONArray colNames = new JSONArray();
         colNames.put("UPDATE_ALL_DC");
         JSONObject colValues = MFAUtil.getRequiredPCValues(requestObject.getLong("policyId"), colNames, "SSPPolicyGeneral");
         String updateInAllDCs = colValues.optString("UPDATE_ALL_DC");
         ADHandler.userMustChangePassword(loginId, updateInAllDCs, userDetails);
         loginId = ADSSPUserHandler.getLoginId(userName, domainName);
         if (loginId != null) {
            Hashtable<String, String> pwdDetails = new Hashtable<>();
            pwdDetails.put("TEMP_PWD", "-");
            UserUtil.setUserPersonal(loginId, pwdDetails);
         }

         PPEHandler.updatePasswordHistory(loginId, (String)userDetails.get("NEW_PASSWORD"), requestObject.getLong("policyId"));
      } catch (NativeException var18) {
         throw new ADSSPException(var18.getExceptionMsg());
      } catch (Exception var19) {
         throw new Exception(var19.getMessage());
      } finally {
         SSPSelfServiceQueueHandler.deleteFromSelfServiceQueue(userName, domainName, changePassword);
      }
   }

   public static void unlockUser(Long loginId, String updateInAllDCs, Hashtable userDetails) throws Exception {
      try {
         SSPSelfServiceQueueHandler.addOperationToQueue((String)userDetails.get("USER_NAME"), (String)userDetails.get("DOMAIN_NAME"), unlockAccount);
         if (!UserUtil.isUserLockedOut((String)userDetails.get("DOMAIN_NAME"), loginId, (String)userDetails.get("USER_DN"))) {
            throw new ADSSPException("adssp.reset_unlock.accounts.unlock_acc.error_not_locked");
         }

         ADHandler.unlockUser(loginId, updateInAllDCs, userDetails);
      } catch (NativeException var7) {
         throw new ADSSPException(var7.getExceptionMsg());
      } finally {
         SSPSelfServiceQueueHandler.deleteFromSelfServiceQueue((String)userDetails.get("USER_NAME"), (String)userDetails.get("DOMAIN_NAME"), unlockAccount);
      }
   }
}
