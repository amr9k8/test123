package com.manageengine.ads.fw.authentication.mickey;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.PasswordException;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.StandAlonePersistence;
import com.adventnet.taskengine.util.PersistenceUtil;
import com.adventnet.tools.prevalent.Wield;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.license.LicenseHandler;
import com.manageengine.ads.fw.onpremise.resetpassword.ForcePasswordResetHandler;
import com.manageengine.ads.fw.onpremise.resetpassword.ForcePasswordResetUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.ProductDataProvider;
import java.io.PrintWriter;
import org.apache.commons.lang3.ArrayUtils;
import org.json.JSONObject;

public class ChangePasswordHandler {
   public static void main(String[] args) throws Exception {
      boolean enableAdminUser = ArrayUtils.contains(args, "enableAdminUser");
      if (args[0] != null && args[0].equals("restorePassword")) {
         restorePassword(enableAdminUser);
      }
   }

   private static void restorePassword(boolean enableAdminUser) throws Exception {
      PrintWriter out = new PrintWriter(System.out, true);
      StandAlonePersistence standAlonePersistence = new StandAlonePersistence();

      try {
         standAlonePersistence.startServer();
         CommonUtil.intializeCacheRepository();
         ProductDataProvider dataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
         JSONObject credData = dataProvider.getDefaultAdminCredentials();
         AuthUtil.changePasswordForUser(
            credData.optString("ADMIN_USER_NAME", null),
            credData.optString("SERVICE_NAME", null),
            null,
            credData.optString("DEFAULT_PASSWORD", null),
            credData.optString("DOMAIN_NAME", null)
         );
         if (FeatureUtil.isFeatureEnabled("FORCE_DEFAULT_PASSWORD_RESET")) {
            Wield wieldObj = Wield.getInstance();
            String homeDir = System.getProperty("server.home");
            wieldObj.validateInvoke("License Agreement", homeDir, false, "lib", false);
            Long productId = CommonUtil.getProductId();
            enableDisablePasswordResetSchedule(true);
            if (LicenseHandler.isLicensePurchased()) {
               ForcePasswordResetUtil.setResetPasswordParamValue(productId.toString(), "FORCE_LOGIN_CHANGE_PASSWORD", "true");
               ForcePasswordResetUtil.setResetPasswordParamValue(productId.toString(), "ACCESS_TO_PRODUCT_DISABLED", "true");
            }
         }

         if (enableAdminUser) {
            Long userId = CommonUtil.getUserId(credData.optString("ADMIN_USER_NAME", null), credData.optString("DOMAIN_NAME", null));
            Criteria userCriteria = new Criteria(Column.getColumn("AaaUserStatus", "USER_ID"), userId, 0);
            UpdateQueryImpl updateQuery = new UpdateQueryImpl("AaaUserStatus");
            updateQuery.setCriteria(userCriteria);
            updateQuery.setUpdateColumn("STATUS", "ACTIVE");
            DataAccess.update(updateQuery);
            out.println("\nAdmin User Enabled Successfully");
         }
      } catch (Exception var15) {
         out.println("Password not Changed." + var15);
         throw new Exception(var15);
      } finally {
         try {
            standAlonePersistence.stopDB();
         } catch (Exception var14) {
            var14.printStackTrace();
         }
      }

      out.println("Password Changed to 'admin'.");
      System.exit(0);
   }

   public static void changePassword(String oldPass, String newPass) throws Exception {
      try {
         Credential credential = AuthUtil.getUserCredential();
         String serviceName = credential.getServiceName();
         String loginName = credential.getLoginName();
         String domainName = credential.getDomainName();
         AuthUtil.changePassword(loginName, serviceName, oldPass, newPass, domainName);
         if (FeatureUtil.isFeatureEnabled("FORCE_DEFAULT_PASSWORD_RESET") && UserHandler.isDefaultAdmin()) {
            Long productId = CommonUtil.getProductId();
            enableDisablePasswordResetSchedule(false);
            ForcePasswordResetUtil.setResetPasswordParamValue(productId.toString(), "ACCESS_TO_PRODUCT_DISABLED", "false");
         }
      } catch (PasswordException var7) {
         if (var7.getMessage().equals("new password matches one of old password")) {
            throw new Exception("00050000");
         } else {
            throw var7;
         }
      } catch (Exception var8) {
         throw new Exception(var8.getMessage());
      }
   }

   public static void resetPasswordForOtherUsers(String loginName, String serviceName, String domainName, String oldPassword, String newpassword) throws Exception {
      try {
         if (!UserHandler.isDefaultAdmin()) {
            throw new Exception("00030000");
         } else {
            AuthUtil.changePasswordForUser(loginName, serviceName, oldPassword, newpassword, domainName);
         }
      } catch (Exception var6) {
         throw new Exception(var6.getMessage());
      }
   }

   public static void changePassword(JSONObject userObject) throws Exception {
      try {
         String loginName = userObject.optString("LOGIN_NAME");
         String serviceName = userObject.optString("SERVICE_NAME");
         String oldPassword = userObject.optString("OLD_PASSWORD");
         String newpassword = userObject.optString("NEW_PASSWORD");
         String domainName = userObject.optString("DOMAIN_NAME");
         AuthUtil.changePassword(loginName, serviceName, oldPassword, newpassword, domainName);
         if (FeatureUtil.isFeatureEnabled("FORCE_DEFAULT_PASSWORD_RESET") && ForcePasswordResetHandler.isDefaultAdmin(loginName, domainName)) {
            Long productId = CommonUtil.getProductId();
            enableDisablePasswordResetSchedule(false);
            ForcePasswordResetUtil.setResetPasswordParamValue(productId.toString(), "ACCESS_TO_PRODUCT_DISABLED", "false");
         }
      } catch (PasswordException var7) {
         if (var7.getMessage().equalsIgnoreCase("new password matches one of old password")) {
            throw new Exception("00050000");
         } else {
            throw new PasswordException(var7.getMessage());
         }
      } catch (Exception var8) {
         throw new Exception(var8.getMessage());
      }
   }

   private static void enableDisablePasswordResetSchedule(boolean status) {
      try {
         Long scheduleId = PersistenceUtil.getIDByNameForSchedule(ForcePasswordResetUtil.getResetPasswordParamValue("SCHEDULER_NAME"));
         CommonUtil.enableDisableScheduler(scheduleId, status);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }
}
