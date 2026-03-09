package com.manageengine.ads.fw.notifications.impl;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.notifications.NotificationConstants;
import com.manageengine.ads.fw.common.notifications.NotificationInterface;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.onpremise.passwordpolicy.PasswordPolicyAdapter;
import com.manageengine.ads.fw.onpremise.passwordpolicy.PasswordPolicyHandler;
import java.text.MessageFormat;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class PasswordExpiryNotifier implements NotificationInterface, NotificationConstants {
   private static final String NOT_CONFIGURED = "0";
   private static String notificationName = "PASSWORD_EXPIRY_NOTIFIER";
   private static JSONObject notifications = new JSONObject();
   private static Logger logger = Logger.getLogger("ADSLogger");

   public PasswordExpiryNotifier() {
      try {
         notifications.put("0", new JSONObject());
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in instantiating class: PasswordExpiryNotifier ", (Throwable)var2);
      }
   }

   @Override
   public Boolean isNotificationAvailable(Long userId) throws Exception {
      Boolean isNotificationAvailable = false;
      PasswordPolicyAdapter passwordPolicyAdapter = (PasswordPolicyAdapter)ObjectFactory.getInstance().getImpl("PASSWORD_POLICY_IMPL_CLASS");
      boolean skipNotifier = passwordPolicyAdapter.skipExpiryNotifier();
      if (PasswordPolicyHandler.isPwdPolicyExpiryPwdEnabled() && !skipNotifier) {
         JSONObject obj = new JSONObject();

         try {
            ADSResourceBundle rb = I18N.getInstance().getBundle(I18NUtil.getLocale(I18NUtil.getLocaleId(userId)));
            JSONObject passwordExpiryObj = PasswordPolicyHandler.getPasswordExpiry(userId);
            isNotificationAvailable = passwordExpiryObj.getBoolean("PASSWORD_EXPIRY_THRESHOLD_REACHED");
            String message = rb.getString("ads.notification_center.password_expiry_notifier")
               .replace(
                  "{0}",
                  Integer.toString(
                     (int)Math.ceil(
                           TimeUnit.DAYS.convert(passwordExpiryObj.getLong("PASSWORD_EXPIRY_MILLIS") - System.currentTimeMillis(), TimeUnit.MILLISECONDS)
                        )
                        + 1
                  )
               );
            obj.put("ICON", NotificationConstants.Icon.WARNING);
            obj.put("MESSAGE", MessageFormat.format(message));
            obj.put("ACTION_TEXT", "ads.admin.personalize.change_pwd.changeNow");
            obj.put("ACTION", "redirectToChangePassword");
            obj.put("NOTIFICATION_NAME", notificationName);
            obj.put("NOTIFICATION_ID", Integer.parseInt("0"));
            obj.put("IS_ENABLED", true);
            notifications.put(Long.toString(userId), obj);
         } catch (Exception var9) {
            logger.log(Level.INFO, " ", (Throwable)var9);
         }
      }

      return isNotificationAvailable;
   }

   @Override
   public JSONArray getNotification(Long userId) throws Exception {
      JSONArray arr = new JSONArray();
      PasswordPolicyAdapter passwordPolicyAdapter = (PasswordPolicyAdapter)ObjectFactory.getInstance().getImpl("PASSWORD_POLICY_IMPL_CLASS");
      boolean skipNotifier = passwordPolicyAdapter.skipExpiryNotifier();
      JSONObject obj = notifications.getJSONObject(Long.toString(userId));
      if (obj.optBoolean("IS_ENABLED") && !skipNotifier) {
         arr.put(obj);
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
      return null;
   }

   public String getNotificationName() {
      return notificationName;
   }
}
