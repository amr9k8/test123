package com.manageengine.ads.fw.notifications.impl;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.notifications.NotificationConstants;
import com.manageengine.ads.fw.common.notifications.NotificationInterface;
import com.manageengine.ads.fw.mail.MailHandler;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class MailServerNotifier implements NotificationInterface, NotificationConstants {
   private static final String NOT_CONFIGURED = "0";
   private static String notificationName = "MAIL_SERVER_NOTIFIER";
   private static JSONObject notifications = new JSONObject();
   private static Logger logger = Logger.getLogger("ADSLogger");

   public MailServerNotifier() {
      try {
         notifications.put("0", new JSONObject());
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception in instantiating class: MailServerNotifier " + var2.getMessage());
      }
   }

   @Override
   public Boolean isNotificationAvailable(Long userId) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      Boolean isNotificationAvailable = false;
      JSONObject obj = new JSONObject();

      try {
         if (!MailHandler.isMailConfigured()) {
            obj.put("ICON", NotificationConstants.Icon.WARNING);
            obj.put("MESSAGE", "ads.notification_center.mail_server_configure");
            obj.put("ACTION_TEXT", "ads.notification_center.configure_now");
            obj.put("ACTION", "configureMail");
            obj.put("NOTIFICATION_NAME", notificationName);
            obj.put("NOTIFICATION_ID", Integer.parseInt("0"));
            obj.put("IS_ENABLED", true);
            obj.put("IS_DISMISSABLE", true);
            isNotificationAvailable = true;
            notifications.put("0", obj);
         } else if (MailHandler.hasMailDeliveryFailed()) {
            obj.put("ICON", NotificationConstants.Icon.WARNING);
            obj.put("MESSAGE", "ads.notification_center.mail_server_failed");
            obj.put("ACTION_TEXT", "ads.notification_center.configure_now");
            obj.put("ACTION", "configureMail");
            obj.put("NOTIFICATION_NAME", notificationName);
            obj.put("NOTIFICATION_ID", Integer.parseInt("0"));
            obj.put("IS_ENABLED", true);
            obj.put("IS_DISMISSABLE", true);
            isNotificationAvailable = true;
            notifications.put("0", obj);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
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
