package com.manageengine.ads.fw.notificationsettings;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class NotificationSettingsAPI {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static volatile NotificationSettingsAPI instance = null;

   private NotificationSettingsAPI() {
   }

   public static NotificationSettingsAPI getInstance() {
      if (instance == null) {
         synchronized (NotificationSettingsAPI.class) {
            if (instance == null) {
               instance = new NotificationSettingsAPI();
            }
         }
      }

      return instance;
   }

   public String getNotificationSettings(HttpServletRequest request, HttpServletResponse response) {
      JSONObject settings = new JSONObject();

      try {
         JSONObject notificationSettings = NotificationSettingsHandler.getNotificationSettings();
         notificationSettings.put("IS_ENABLED", String.valueOf(notificationSettings.optBoolean("IS_MAIL_ENABLED")));
         settings.put("NOTIFICATION_SETTINGS", notificationSettings);
         CommonUtil.setResponseText(response, settings.toString());
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return null;
   }

   public String updateNotificationSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONObject status = new JSONObject();

      try {
         JSONObject notificationSettings = new JSONObject();
         if (request.getParameter("IS_ENABLED") != null) {
            notificationSettings.put("IS_MAIL_ENABLED", request.getParameter("IS_ENABLED"));
         }

         if (request.getParameter("IS_MAIL_ENABLED") != null) {
            notificationSettings.put("IS_MAIL_ENABLED", request.getParameter("IS_MAIL_ENABLED"));
         }

         if (request.getParameter("IS_SMS_ENABLED") != null) {
            notificationSettings.put("IS_SMS_ENABLED", request.getParameter("IS_SMS_ENABLED"));
         }

         notificationSettings.put("INSTANT_NOTIFICATION_STATUS", request.getParameter("INSTANT_NOTIFICATION_STATUS"));
         notificationSettings.put("EVENT_NOTIFICATION_STATUS", request.getParameter("EVENT_NOTIFICATION_STATUS"));
         notificationSettings.put("INSTA_NOTIFICATION_TYPES_STATUS", new JSONObject(request.getParameter("INSTA_NOTIFICATION_TYPES_STATUS")));
         notificationSettings.put("ENABLE_LICENSE_EXPIRY", request.getParameter("ENABLE_LICENSE_EXPIRY"));
         NotificationSettingsHandler.updateNotificationSettings(notificationSettings);
         status.put("sSTATUS", rb.getString("ads.admin.server_settings.notification_settings.success"));
      } catch (Exception var6) {
         status.put("eSTATUS", rb.getString("ads.admin.server_settings.notification_settings.fail"));
         var6.printStackTrace();
      }

      CommonUtil.setResponseText(response, status.toString());
      return null;
   }
}
