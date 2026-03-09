package com.manageengine.ads.fw.notifications.impl;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.notifications.NotificationConstants;
import com.manageengine.ads.fw.common.notifications.NotificationInterface;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.notifications.NotificationHandler;
import com.manageengine.ads.fw.onpremise.securityhardening.SecurityHardeningHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.text.MessageFormat;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class SecurityHardeningNotifier implements NotificationInterface, NotificationConstants {
   private static final String NOT_CONFIGURED = "0";
   private static String notificationName = "SECURITY_HARDENING_NOTIFIER";
   private static JSONObject notifications = new JSONObject();
   private static Logger logger = Logger.getLogger("ADSLogger");

   public SecurityHardeningNotifier() {
      try {
         notifications.put("0", new JSONObject());
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception in instantiating class: SecurityHardeningNotifier " + var2.getMessage());
      }
   }

   @Override
   public Boolean isNotificationAvailable(Long userId) throws Exception {
      Boolean isNotificationAvailable = false;
      ADSResourceBundle rb = I18N.getInstance().getBundle(I18NUtil.getLocale(I18NUtil.getLocaleId(userId)));
      JSONObject obj = new JSONObject();

      try {
         JSONObject securitySettings = SecurityHardeningHandler.getSecuritySettings();
         int securePercentage = securitySettings.optInt("SECURE_PERCENTAGE");
         if (securePercentage != 100) {
            if (!securitySettings.optBoolean("IS_MANDATORY_SECURITY_SETTINGS_CONFIGURED")) {
               obj.put("ICON", NotificationConstants.Icon.CRITICAL);
            } else {
               obj.put("ICON", NotificationConstants.Icon.NORMAL);
            }

            obj.put(
               "MESSAGE", MessageFormat.format(rb.getString("ads.notification_center.secure_product"), securePercentage, CommonUtil.getProductDisplayName())
            );
            obj.put("ACTION_TEXT", rb.getString("ads.notification_center.configure_now"));
            obj.put("ACTION", "configureSecurityHardening");
            obj.put("NOTIFICATION_NAME", notificationName);
            obj.put("NOTIFICATION_ID", Integer.parseInt("0"));
            obj.put("IS_ENABLED", true);
            obj.put("IS_DISMISSABLE", true);
            obj.put("DISABLE_MSG_ENCODE", true);
            isNotificationAvailable = true;
            notifications.put("0", obj);
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, " ", (Throwable)var7);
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
      this.notifyBrowserNotification(params);
      return new JSONObject();
   }

   private void notifyBrowserNotification(JSONObject params) {
      try {
         if (params.optBoolean("IS_BROWSER_NOTIFICATION_ENABLED", false) && params.has("HTTP_SESSION") && params.has("USER_ID")) {
            Long userId = params.getLong("USER_ID");
            HttpSession httpSession = (HttpSession)params.get("HTTP_SESSION");
            if (UserHandler.isAdmin(userId) && httpSession.getAttribute("BROWSER_SECURITY_ALERT_SHOWN") == null) {
               JSONObject securitySettings = SecurityHardeningHandler.getSecuritySettings();
               if (!securitySettings.optBoolean("IS_MANDATORY_SECURITY_SETTINGS_CONFIGURED") && securitySettings.optBoolean("SHOW_SECURITY_HARDENING_ALERTS")) {
                  JSONObject notificationData = new JSONObject();
                  notificationData.put("USER_ID", userId);
                  notificationData.put("ICON_ID", NotificationHandler.getNotificationIconId(String.valueOf(NotificationConstants.Icon.WARNING)));
                  notificationData.put("SECURE_PERCENTAGE", securitySettings.optInt("SECURE_PERCENTAGE"));
                  com.manageengine.ads.fw.notifications.browser.impl.SecurityHardeningNotifier.notifyMessage(notificationData);
                  httpSession.setAttribute("BROWSER_SECURITY_ALERT_SHOWN", "true");
               }
            }
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }
   }

   public String getNotificationName() {
      return notificationName;
   }
}
