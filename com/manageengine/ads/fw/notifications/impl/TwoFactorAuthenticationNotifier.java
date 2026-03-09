package com.manageengine.ads.fw.notifications.impl;

import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.notifications.NotificationConstants;
import com.manageengine.ads.fw.common.notifications.NotificationInterface;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class TwoFactorAuthenticationNotifier implements NotificationInterface, NotificationConstants {
   private static final String NOT_CONFIGURED = "0";
   private static String notificationName = "TWO_FACTOR_AUTHENTICATION_NOTIFIER";
   private static JSONObject notifications = new JSONObject();
   private static Logger logger = Logger.getLogger("ADSLogger");

   public TwoFactorAuthenticationNotifier() {
      try {
         notifications.put("0", new JSONObject());
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception in instantiating class: TwoFactorAuthenticationNotifier " + var2.getMessage());
      }
   }

   @Override
   public Boolean isNotificationAvailable(Long userId) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      Boolean isNotificationAvailable = false;
      JSONObject obj = new JSONObject();
      Properties prop = CommonUtil.getLoginProperties(userId, "USER_ID");
      String loginName = prop.getProperty("NAME");
      String domainName = prop.getProperty("DOMAINNAME");
      boolean isTFAConfigured = ADSTwoFactorHandler.isTwoFactorAuthEnabled();
      boolean isBVCConfigured = ADSTwoFactorHandler.isBackupVerificationCodeConfigured();
      boolean isUserEnrolledInTFA = ADSTwoFactorHandler.isUserEnrolledInTFA(loginName, domainName);
      if (isTFAConfigured && isBVCConfigured && isUserEnrolledInTFA) {
         boolean isBVCEnrolledUser = ADSTwoFactorHandler.isBackupVerificationCodeConfigured(loginName, domainName);
         boolean isBVCCodesAvailable = ADSTwoFactorHandler.isBackupVerificationCodeAccessible(loginName, domainName);

         try {
            if (!isBVCEnrolledUser) {
               obj.put("ICON", NotificationConstants.Icon.WARNING);
               obj.put("MESSAGE", "ads.notification_center.bvc_enrollment_message");
               obj.put("ACTION_TEXT", "ads.notification_center.generate_now");
               obj.put("ACTION", "configureTFABackupCodes");
               obj.put("NOTIFICATION_NAME", notificationName);
               obj.put("NOTIFICATION_ID", Integer.parseInt("0"));
               obj.put("IS_ENABLED", true);
               obj.put("IS_DISMISSABLE", true);
               isNotificationAvailable = true;
               notifications.put("0", obj);
            } else if (!isBVCCodesAvailable) {
               obj.put("ICON", NotificationConstants.Icon.WARNING);
               obj.put("MESSAGE", "ads.notification_center.bvc_generate_new_code");
               obj.put("ACTION_TEXT", "ads.notification_center.generate_now");
               obj.put("ACTION", "configureTFABackupCodes");
               obj.put("NOTIFICATION_NAME", notificationName);
               obj.put("NOTIFICATION_ID", Integer.parseInt("0"));
               obj.put("IS_ENABLED", true);
               obj.put("IS_DISMISSABLE", true);
               isNotificationAvailable = true;
               notifications.put("0", obj);
            }
         } catch (Exception var14) {
            logger.log(Level.INFO, " ", (Throwable)var14);
         }
      }

      return isNotificationAvailable;
   }

   @Override
   public JSONArray getNotification(Long userId) throws Exception {
      JSONArray arr = new JSONArray();
      Iterator it = notifications.keys();

      while (it.hasNext()) {
         JSONObject obj = notifications.getJSONObject((String)it.next());
         if (obj.optBoolean("IS_ENABLED")) {
            arr.put(obj);
         }
      }

      return arr;
   }

   @Override
   public Boolean setNotification(JSONObject obj) throws Exception {
      notifications.put(obj.optString("NOTIFICATION_ID"), obj);
      return true;
   }

   @Override
   public JSONObject notificationAction(JSONObject params) throws Exception {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   public String getNotificationName() {
      return notificationName;
   }
}
