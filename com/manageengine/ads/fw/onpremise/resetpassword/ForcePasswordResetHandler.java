package com.manageengine.ads.fw.onpremise.resetpassword;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.authentication.mickey.ChangePasswordHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.license.LicenseHandler;
import com.manageengine.ads.fw.license.LicenseManager;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.notificationsettings.NotificationSettingsHandler;
import com.manageengine.ads.fw.onpremise.passwordpolicy.PasswordPolicyHandler;
import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class ForcePasswordResetHandler {
   private static boolean isForceLoginChangePasswordEnabled = false;
   private static Logger out = Logger.getLogger("ADSLogger");

   public static boolean isDefaultAdmin(String loginName, String domainName) {
      boolean isDefaultAdmin = false;

      try {
         ADSObjectBuilder adsobject = ADSObjectBuilder.getInstance();
         JSONArray defaultAccounts = adsobject.getProductDataProviderImpl().getAllDefaultAccounts();
         JSONObject userObject = JSONUtil.getJSONObject(defaultAccounts, "USER_NAME", loginName);
         if (userObject != null && domainName.equals(userObject.optString("DOMAIN_NAME", null))) {
            isDefaultAdmin = userObject.optBoolean("IS_DEFAULT_ADMIN", false);
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "Exception in ForcePasswordResetHandler : " + var6);
      }

      return isDefaultAdmin;
   }

   public static boolean isDefaultAdminPasswordChanged() {
      boolean isPasswordChanged = false;

      try {
         ADSObjectBuilder adsobject = ADSObjectBuilder.getInstance();
         JSONArray defaultAccounts = adsobject.getProductDataProviderImpl().getAllDefaultAccounts();
         JSONObject userObject = JSONUtil.getJSONObject(defaultAccounts, "IS_DEFAULT_ADMIN", true);
         isPasswordChanged = isDefaultPasswordChanged(userObject);
      } catch (Exception var4) {
         out.log(Level.INFO, "Exception in ForcePasswordResetHandler : " + var4);
      }

      return isPasswordChanged;
   }

   public static boolean isPasswordMatches(String loginName, String serviceName, String domainName, String givenPassword) {
      boolean isMatches = false;

      try {
         DataObject accountDO = AuthDBUtil.getAccountPasswordDO(loginName, serviceName, domainName);
         Row passRow = accountDO.getFirstRow("currentPass");
         String salt = (String)passRow.get("SALT");
         String algorithm = (String)passRow.get("ALGORITHM");
         String password = (String)passRow.get("PASSWORD");
         String encryptedPassword = AuthUtil.getEncryptedPassword(givenPassword, salt, algorithm);
         isMatches = password.equals(encryptedPassword);
      } catch (Exception var11) {
         out.log(Level.INFO, "Exception in ForcePasswordResetHandler : ", (Throwable)var11);
      }

      return isMatches;
   }

   public static boolean isDefaultPasswordChanged(JSONObject userObject) throws Exception {
      return !userObject.optBoolean("IS_ACTIVE", true)
         || !isPasswordMatches(
            userObject.optString("USER_NAME", null),
            userObject.optString("SERVICE_NAME", null),
            userObject.optString("DOMAIN_NAME", null),
            userObject.optString("DEFAULT_PASSWORD", null)
         );
   }

   public static boolean isAlertAvailable() {
      JSONObject licenseObject = LicenseManager.getLicenseDetails();
      String licensecode = licenseObject.optString("LICENSE_TYPE_CODE", null);
      if (licensecode.equals("T")) {
         Long daysToExpire = (Long)licenseObject.get("DAYS_TO_EXPIRE");
         String expiry = ForcePasswordResetUtil.getResetPasswordParamValue("SHOW_ALERT_DATE", "45");
         Long expiryDate = Long.parseLong(expiry);
         return daysToExpire <= expiryDate;
      } else {
         return true;
      }
   }

   public static JSONObject isDefaultPasswordChanged(HttpServletRequest request) {
      JSONObject responseObject = new JSONObject();

      try {
         Credential credential = AuthUtil.getUserCredential();
         String loginName = credential.getLoginName();
         String domainName = credential.getDomainName();
         ADSObjectBuilder adsobject = ADSObjectBuilder.getInstance();
         JSONArray defaultAccounts = adsobject.getProductDataProviderImpl().getAllDefaultAccounts();
         boolean forceAdminToChangeAllDefaultAccPassword = Boolean.parseBoolean(
            ForcePasswordResetUtil.getResetPasswordParamValue("FORCE_ADMIN_TO_CHANGE_ALL_DEFAULT_ACCOUNT_PASSWORD", "false")
         );
         if (isDefaultAccount(loginName, domainName) && !isDefaultPasswordChanged(JSONUtil.getJSONObject(defaultAccounts, "USER_NAME", loginName))) {
            responseObject.put("CHANGE_PASSWORD_ALERT", "true");
            responseObject.put("LOGIN_NAME", loginName);
            if (UserHandler.isDefaultAdmin()) {
               responseObject.put("APPLY_FOR_ALL", "true");
               responseObject.put("OTHER_USERS", isOtherDefaultUsersPasswordChanged(defaultAccounts, loginName));
            } else {
               responseObject.put("APPLY_FOR_ALL", "false");
            }

            responseObject.put("PASSWORD_POLICY", getPasswordPolicy(request));
         } else if (forceAdminToChangeAllDefaultAccPassword && UserHandler.isDefaultAdmin()) {
            ArrayList<String> users = isOtherDefaultUsersPasswordChanged(defaultAccounts, loginName);
            if (users != null && !users.isEmpty()) {
               responseObject.put("CHANGE_PASSWORD_ALERT", "true");
               responseObject.put("FORCE_ADMIN_TO_CHANGE_ALL_DEFAULT_ACCOUNT_PASSWORD", forceAdminToChangeAllDefaultAccPassword);
               responseObject.put("LOGIN_NAME", loginName);
               responseObject.put("APPLY_FOR_ALL", "true");
               responseObject.put("OTHER_USERS", users);
               responseObject.put("PASSWORD_POLICY", getPasswordPolicy(request));
            } else {
               responseObject.put("CHANGE_PASSWORD_ALERT", "false");
            }
         } else {
            responseObject.put("CHANGE_PASSWORD_ALERT", "false");
         }
      } catch (Exception var9) {
         out.log(Level.INFO, "Exception in ForcePasswordResetHandler : ", (Throwable)var9);
         responseObject.put("CHANGE_PASSWORD_ALERT", "false");
      }

      return responseObject;
   }

   public static ArrayList<String> isOtherDefaultUsersPasswordChanged(JSONArray defaultAccounts, String loginName) {
      ArrayList<String> users = new ArrayList<>();

      try {
         for (int i = 0; i < defaultAccounts.length(); i++) {
            JSONObject userObject = defaultAccounts.getJSONObject(i);
            String userName = userObject.optString("USER_NAME", null);
            if (!loginName.equals(userName) && !isDefaultPasswordChanged(userObject)) {
               users.add(userName);
            }
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "Exception in ForcePasswordResetHandler : ", (Throwable)var6);
      }

      return users;
   }

   public static boolean sendAlertMail(String subject, String content) {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         JSONObject mailSettings = MailHandler.getMailSettings();
         JSONObject settings = new JSONObject();
         String fromAddress = mailSettings.optString("FROM_MAIL_ID", null);
         String toAddress = null;
         String alarmSpecificMailId = NotificationSettingsHandler.getMailIdForNotification("ADSForcePasswordResetNotification", false);
         String licenseAdmin = CommonUtil.getProductParamValue("LICENSE_ADMIN_MAIL");
         if (alarmSpecificMailId != null && alarmSpecificMailId.length() > 0) {
            toAddress = alarmSpecificMailId;
         } else if (licenseAdmin != null) {
            toAddress = licenseAdmin;
         } else if (mailSettings.has("ADMIN_MAIL_ID")) {
            toAddress = mailSettings.optString("ADMIN_MAIL_ID", null);
         } else {
            toAddress = LicenseManager.getLicenseDetails().optString("LICENSE_MAIL_ID", null);
         }

         if (fromAddress != null && toAddress != null) {
            String productName = CommonUtil.getProductName();
            String url = CommonUtil.getProductAccessUrl(true);
            settings.put("SUBJECT", MessageFormat.format(rb.getString(subject), productName, url, fromAddress));
            settings.put("MESSAGE", MessageFormat.format(rb.getString(content), productName, url, fromAddress));
            settings.put("FROM_MAIL_ID", fromAddress);
            settings.put("TO_ADDRESSES", toAddress);
            settings.put("ENABLE_HTML_FORMAT", true);
            MailAction.sendMail(settings);
            return true;
         }
      } catch (Exception var11) {
         out.log(Level.INFO, "Exception in ForcePasswordResetHandler : ", (Throwable)var11);
      }

      return false;
   }

   public static JSONObject changeDefaultPassword(JSONArray userarray, String currentLoginUser, HttpServletRequest request) throws Exception {
      JSONObject pwdStatus = new JSONObject();
      JSONObject policyCheckStatus = new JSONObject();
      ADSObjectBuilder adsobject = ADSObjectBuilder.getInstance();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         boolean forceAdminToChangeAllDefaultAccPassword = Boolean.parseBoolean(
            ForcePasswordResetUtil.getResetPasswordParamValue("FORCE_ADMIN_TO_CHANGE_ALL_DEFAULT_ACCOUNT_PASSWORD", "false")
         );
         boolean isDefaultAdminPasswordChanged = isDefaultAdminPasswordChanged();
         if (UserHandler.isDefaultAdmin() && forceAdminToChangeAllDefaultAccPassword && isDefaultAdminPasswordChanged) {
            JSONObject userObject = JSONUtil.getJSONObject(userarray, "LOGIN_NAME", currentLoginUser);
            String confirmationPassword = userObject.optString("CONFIRM_YOUR_PASSWORD", null);
            Credential credential = AuthUtil.getUserCredential();
            String serviceName = credential.getServiceName();
            String domainName = credential.getDomainName();
            if (!isPasswordMatches(currentLoginUser, serviceName, domainName, confirmationPassword)) {
               throw new Exception("00040000");
            }
         }

         for (int i = 0; i < userarray.length(); i++) {
            String newPassword = userarray.getJSONObject(i).optString("NEW_PASSWORD", null);
            String loginName = userarray.getJSONObject(i).optString("LOGIN_NAME", null);
            String oldPassword = userarray.getJSONObject(i).optString("OLD_PASSWORD", null);
            if (newPassword != null) {
               policyCheckStatus = PasswordPolicyHandler.verifyWithPasswordPolicy(loginName, newPassword, oldPassword);
               if (policyCheckStatus.has("eSTATUS")) {
                  throw new Exception("00010000");
               }
            }
         }

         JSONArray defaultAccounts = adsobject.getProductDataProviderImpl().getAllDefaultAccounts();
         PasswordResetAdapter passwordResetAdapter = (PasswordResetAdapter)ObjectFactory.getInstance().getImpl("PASSWORD_RESET_IMPL_CLASS");

         for (int ix = 0; ix < userarray.length(); ix++) {
            JSONObject userObject = userarray.getJSONObject(ix);
            if (currentLoginUser.equals(userObject.optString("LOGIN_NAME", null))) {
               String oldPassword = userObject.optString("OLD_PASSWORD", null);
               String newPassword = userObject.optString("NEW_PASSWORD", null);
               if (oldPassword != null && newPassword != null) {
                  if (oldPassword.equals(newPassword)) {
                     throw new Exception("00020000");
                  }

                  ChangePasswordHandler.changePassword(oldPassword, newPassword);
               }
            } else {
               String loginName = userObject.optString("LOGIN_NAME", null);
               String newPassword = userObject.optString("NEW_PASSWORD", null);
               String oldPassword = userObject.optString("OLD_PASSWORD", null);
               JSONObject defaultUserAccount = JSONUtil.getJSONObject(defaultAccounts, "USER_NAME", loginName);
               ChangePasswordHandler.resetPasswordForOtherUsers(
                  loginName,
                  defaultUserAccount.optString("SERVICE_NAME", null),
                  defaultUserAccount.optString("DOMAIN_NAME", CommonUtil.getApplicationDomainName()),
                  oldPassword,
                  newPassword
               );
            }

            passwordResetAdapter.postChangePassword(userObject);
         }

         pwdStatus.put("sSTATUS", rb.getString("ads.admin.forcepasswordreset.passwordreset.success"));
      } catch (Exception var17) {
         String message = var17.getMessage();
         pwdStatus.put("eSTATUS", rb.getString(getErrorMessage(message)));
         if (policyCheckStatus != null) {
            pwdStatus.put("policyCheckStatus", policyCheckStatus);
         }

         out.log(Level.INFO, "Exception in ForcePasswordResetHandler : " + var17.getMessage());
      }

      return pwdStatus;
   }

   public static String getErrorMessage(String message) {
      if (message.equalsIgnoreCase("Old password specified does not match")) {
         return "ads.admin.personalize.message.fail.old.password.doesnt.match";
      } else if (message.equals("00010000")) {
         return ADSErrorHandler.getErrorObject(message).optString("STATUS_MESSAGE", null);
      } else if (message.equals("00020000")) {
         return ADSErrorHandler.getErrorObject(message).optString("STATUS_MESSAGE", null);
      } else if (message.equals("00030000")) {
         return ADSErrorHandler.getErrorObject(message).optString("STATUS_MESSAGE", null);
      } else if (message.equals("00040000")) {
         return ADSErrorHandler.getErrorObject(message).optString("STATUS_MESSAGE", null);
      } else {
         return message.equals("00050000")
            ? ADSErrorHandler.getErrorObject(message).optString("STATUS_MESSAGE", null)
            : "ads.admin.forcepasswordreset.message.fail";
      }
   }

   public static JSONObject getPasswordPolicy(HttpServletRequest request) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      return getPasswordPolicy(rb);
   }

   public static JSONObject getPasswordPolicy(ADSResourceBundle rb) throws Exception {
      JSONObject passwordPolicy = new JSONObject();

      try {
         JSONObject policyCriteria = PasswordPolicyHandler.getPasswordPolicyCriteria();
         policyCriteria.remove("EXCLUDE_DICTIONARY_WORDS");
         policyCriteria.remove("PASSWORD_POLICY_NAME");
         policyCriteria.remove("POLICY_ID");
         policyCriteria.remove("PASSWORD_HISTORY_VALUE");
         policyCriteria.remove("PASSWORD_EXPIRY_VALUE");
         JSONArray keys = policyCriteria.names();
         JSONArray policyCriteriaFields = new JSONArray();

         for (int i = 0; i < keys.length(); i++) {
            String key = keys.optString(i);
            if (policyCriteria.get(key) instanceof String) {
               String value = policyCriteria.optString(key, null);
               if (value == null) {
                  policyCriteria.remove(key);
               } else {
                  JSONObject criteriaField = new JSONObject();
                  criteriaField.put("CRITERIA_NAME", key.toLowerCase());
                  if (key.equals("ALLOWED_SPL_CHARS")) {
                     int splCharCount = policyCriteria.optInt("SPL_CHAR_COUNT");
                     if (splCharCount <= 0) {
                        continue;
                     }

                     criteriaField.put(
                        "CRITERIA_CONTENT",
                        MessageFormat.format(rb.getString("ads.admin.forcepasswordreset.pswdstrength." + key.toLowerCase()), splCharCount, value)
                     );
                  } else {
                     criteriaField.put(
                        "CRITERIA_CONTENT", MessageFormat.format(rb.getString("ads.admin.forcepasswordreset.pswdstrength." + key.toLowerCase()), value)
                     );
                  }

                  policyCriteriaFields.put(criteriaField);
               }
            } else {
               int value = policyCriteria.optInt(key, 0);
               if (value == 0) {
                  policyCriteria.remove(key);
               } else {
                  JSONObject criteriaField = new JSONObject();
                  criteriaField.put("CRITERIA_NAME", key.toLowerCase());
                  if (key.equals("START_WITH_ALPHA")) {
                     criteriaField.put("CRITERIA_CONTENT", rb.getString("ads.admin.forcepasswordreset.pswdstrength." + key.toLowerCase() + "_" + value));
                  } else {
                     if (key.equals("SPL_CHAR_COUNT") && policyCriteria.has("ALLOWED_SPL_CHARS")) {
                        continue;
                     }

                     criteriaField.put(
                        "CRITERIA_CONTENT", MessageFormat.format(rb.getString("ads.admin.forcepasswordreset.pswdstrength." + key.toLowerCase()), value)
                     );
                  }

                  policyCriteriaFields.put(criteriaField);
               }
            }
         }

         passwordPolicy.put("POLICY_DISPLAY_FIELDS", policyCriteriaFields);
         passwordPolicy.put("POLICY_CRITERIA_FIELDS", policyCriteria);
      } catch (Exception var10) {
         out.log(Level.INFO, "Exception at ForcePasswordResetHandler.getPasswordPolicy() : ", (Throwable)var10);
      }

      return passwordPolicy;
   }

   public static boolean isDefaultAccount(String loginName, String domainName) {
      try {
         ADSObjectBuilder adsobject = ADSObjectBuilder.getInstance();
         JSONArray defaultAccounts = adsobject.getProductDataProviderImpl().getAllDefaultAccounts();

         for (int i = 0; i < defaultAccounts.length(); i++) {
            if (loginName.equalsIgnoreCase(defaultAccounts.getJSONObject(i).optString("USER_NAME", null))
               && domainName.equals(defaultAccounts.getJSONObject(i).optString("DOMAIN_NAME", null))) {
               return true;
            }
         }
      } catch (Exception var5) {
         out.log(Level.INFO, "Exception at ForcePasswordResetHandler.isDefaultAccount() : ", (Throwable)var5);
      }

      return false;
   }

   public static JSONObject forceChangePassword(JSONObject userObject, HttpServletRequest request) throws Exception {
      JSONObject pwdStatus = new JSONObject();
      JSONObject policyCheckStatus = null;
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         ADSObjectBuilder adsobject = ADSObjectBuilder.getInstance();
         JSONArray defaultAccounts = adsobject.getProductDataProviderImpl().getAllDefaultAccounts();
         JSONObject userDetails = JSONUtil.getJSONObject(defaultAccounts, "USER_NAME", userObject.optString("LOGIN_NAME"));
         if (userDetails != null) {
            userObject.put("SERVICE_NAME", userDetails.optString("SERVICE_NAME"));
            userObject.put("IS_DEFAULT_ADMIN", userDetails.optBoolean("IS_DEFAULT_ADMIN"));
         }

         String loginName = userObject.optString("LOGIN_NAME", null);
         String newPassword = userObject.optString("NEW_PASSWORD", null);
         String oldPassword = userObject.optString("OLD_PASSWORD", null);
         policyCheckStatus = PasswordPolicyHandler.verifyWithPasswordPolicy(loginName, newPassword, oldPassword);
         if (policyCheckStatus.has("eSTATUS")) {
            throw new Exception("00010000");
         }

         ChangePasswordHandler.changePassword(userObject);
         pwdStatus.put("sSTATUS", rb.getString("ads.admin.personalize.passwordreset.success"));
      } catch (Exception var11) {
         String message = var11.getMessage();
         pwdStatus.put("eSTATUS", rb.getString(getErrorMessage(message)));
         if (policyCheckStatus != null) {
            pwdStatus.put("policyCheckStatus", policyCheckStatus);
            policyCheckStatus = null;
         }

         out.log(Level.INFO, "Exception in ForcePasswordResetHandler : " + var11);
      }

      return pwdStatus;
   }

   public static boolean isForceLoginChangePasswordEnabled() throws Exception {
      if (FeatureUtil.isFeatureEnabled("FORCE_DEFAULT_PASSWORD_RESET")) {
         if (isForceLoginChangePasswordEnabled) {
            return isForceLoginChangePasswordEnabled;
         }

         boolean forceLoginChangePassword = Boolean.parseBoolean(ForcePasswordResetUtil.getResetPasswordParamValue("FORCE_LOGIN_CHANGE_PASSWORD", "false"));
         if (forceLoginChangePassword) {
            isForceLoginChangePasswordEnabled = true;
         }
      }

      return isForceLoginChangePasswordEnabled;
   }

   public static boolean forceUsersToChangePassword() {
      try {
         if (isForceLoginChangePasswordEnabled()) {
            return true;
         }

         if (FeatureUtil.isFeatureEnabled("FORCE_DEFAULT_PASSWORD_RESET") && LicenseHandler.isLicensePurchased()) {
            Long productId = CommonUtil.getProductId();
            ForcePasswordResetUtil.setResetPasswordParamValue(productId.toString(), "FORCE_LOGIN_CHANGE_PASSWORD", "true");
            isForceLoginChangePasswordEnabled = true;
            if (!isDefaultAdminPasswordChanged()) {
               ForcePasswordResetUtil.setResetPasswordParamValue(productId.toString(), "ACCESS_TO_PRODUCT_DISABLED", "true");
            }

            return true;
         }
      } catch (Exception var1) {
         out.log(Level.INFO, "Exception in ForcePasswordResetHandler : " + var1);
      }

      return false;
   }
}
