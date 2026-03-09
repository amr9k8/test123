package com.manageengine.adssp.server.admin;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.taskengine.util.PersistenceUtil;
import com.manageengine.ads.fw.onpremise.resetpassword.ForcePasswordResetHandler;
import com.manageengine.ads.fw.onpremise.resetpassword.ForcePasswordResetUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.pss.PasswordSelfServiceConstants;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class ChangePasswordHandler {
   private static Logger logger = Logger.getLogger(ChangePasswordHandler.class.getName());

   public static void changePassword(String oldPass, String newPass) throws Exception {
      Credential credential = AuthUtil.getUserCredential();
      String serviceName = credential.getServiceName();
      String loginName = credential.getLoginName();
      String domainName = credential.getDomainName();
      AuthUtil.changePassword(loginName, serviceName, oldPass, newPass, domainName);
   }

   public static void changePassword(String loginName, String serviceName, String oldPassword, String newPassword, String domainName) throws Exception {
      try {
         AuthUtil.changePassword(loginName, serviceName, oldPassword, newPassword, domainName);
      } catch (Exception var6) {
         throw new Exception(var6.getMessage());
      }
   }

   public static void doChangePassword(JSONObject requestObject, JSONObject responseObject) throws Exception {
      JSONObject pwdCheckResult = new JSONObject();
      boolean isValidPassword = false;
      boolean isFreeTool = false;

      try {
         String oldPass = requestObject.optString("OLD_PASSWORD", "");
         String newPass = requestObject.optString("NEW_PASSWORD", "");
         HttpSession session = (HttpSession)requestObject.get("SESSION");
         String loginName = (String)session.getAttribute("LOGIN_NAME");
         String domainName = (String)session.getAttribute("DOMAIN_NAME");
         Boolean isDefaultAdminForceChangePassword = session.getAttribute("FORCE_LOGIN_CHANGE_PASSWORD") != null
            ? (Boolean)session.getAttribute("FORCE_LOGIN_CHANGE_PASSWORD")
            : false;
         Long policyId = (Long)session.getAttribute("POLICY_ID");
         if (loginName == null) {
            Credential credential = AuthUtil.getUserCredential();
            loginName = credential.getLoginName();
         }

         Long loginId = ADSSPUserHandler.getLoginId(loginName, domainName);
         Criteria c = new Criteria(new Column("SSPSecurity", "POLICY_ID"), policyId, 0);
         Long captchaBitValueInDB = (Long)DBUtil.getColumnValue("SSPSecurity", "HIDE_CAPTCHA_SELFSERVICE", c);
         if ((captchaBitValueInDB & PasswordSelfServiceConstants.CHANGE_PASSWORD_PAGE_CAPTCHA_VALUE) != 0L
            || SelfServiceUtil.validateCaptcha(requestObject, responseObject)) {
            if (!newPass.isEmpty() && !oldPass.isEmpty()) {
               if (LicenseManager.getInstance().isModuleLicensed(LicenseManager.TOTAL_COMPONENTS.get(2))) {
                  pwdCheckResult = PPEHandler.validatePasswordPolicy(newPass, oldPass, policyId, loginName);
               } else {
                  isFreeTool = LicenseUtil.isFreeToolModule();
                  if (newPass.length() < 8) {
                     throw new Exception("adssp.admin.personalize.change_password.pwd_length");
                  }
               }

               if (pwdCheckResult.optBoolean("pwdCheckResult") || isFreeTool) {
                  isValidPassword = true;
                  if (newPass.equalsIgnoreCase("admin") && ADSSPRoleHandler.isDefaultAdmin(loginId)) {
                     throw new Exception("adssp.admin.personalize.change_password.default_admin_pwd");
                  }

                  if (isDefaultAdminForceChangePassword) {
                     changePassword(loginName, "System", oldPass, newPass, domainName);
                  } else {
                     changePassword(oldPass, newPass);
                  }

                  if (ADSSPRoleHandler.isDefaultAdmin(loginId)) {
                     Long productId = CommonUtil.getProductId();
                     enableDisablePasswordResetSchedule(false);
                     ForcePasswordResetUtil.setResetPasswordParamValue(productId.toString(), "ACCESS_TO_PRODUCT_DISABLED", "false");
                     ADSSPPersUtil.updateSymDefaultAdminPasswordFlag(true, false);
                  }
               }
            }

            if (!isValidPassword) {
               String message = pwdCheckResult.optString("statusMsg", null);
               throw new Exception(message);
            }
         }
      } catch (Exception var16) {
         String message = var16.getMessage();
         if ("Old password specified does not match".equals(message)) {
            message = "adssp.custom.error.text_old_pwd_incorrect";
         } else if (message.contains("Length of the new password is greater than expected value of")) {
            message = "adssp.admin.personalize.change_pwd_length_exceeded";
         } else if (message.contains("New password cannot be same as old password")) {
            message = "adssp.custom.error.text_new_pwd_same_old_pwd";
         } else if (message.contains("new password matches one of old password")) {
            message = "adssp.custom.error.text_new_pwd_matches_old_pwd";
         }

         throw new Exception(message);
      }
   }

   public static void mandateForceResetPassword() {
      enableDisablePasswordResetSchedule(true);
      if (LicenseUtil.isValidLicenseApplied()) {
         Long productId = CommonUtil.getProductId();
         ForcePasswordResetUtil.setResetPasswordParamValue(productId.toString(), "FORCE_LOGIN_CHANGE_PASSWORD", "true");
         ForcePasswordResetUtil.setResetPasswordParamValue(productId.toString(), "ACCESS_TO_PRODUCT_DISABLED", "true");
      }
   }

   private static void enableDisablePasswordResetSchedule(boolean status) {
      try {
         Long scheduleId = PersistenceUtil.getIDByNameForSchedule(ForcePasswordResetUtil.getResetPasswordParamValue("SCHEDULER_NAME"));
         CommonUtil.enableDisableScheduler(scheduleId, status);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, ":: Exception in enableDisablePasswordResetSchedule ::" + var2.getMessage());
      }
   }

   public static void handleForceResetPassword() {
      if (!ForcePasswordResetHandler.isDefaultAdminPasswordChanged()) {
         mandateForceResetPassword();
      }
   }
}
