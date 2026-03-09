package com.manageengine.adssp.server.api.meonefw.notifications;

import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPRoleHandler;
import com.manageengine.ads.fw.common.notifications.NotificationConstants;
import com.manageengine.ads.fw.common.notifications.NotificationInterface;
import com.manageengine.ads.fw.common.notifications.NotificationConstants.Icon;
import com.manageengine.ads.fw.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.i18n.I18N;
import com.manageengine.ads.fw.notifications.NotificationHandler;
import com.manageengine.adssp.server.configuration.securitycenter.SecurityCenterHandler;
import java.text.MessageFormat;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSProductSecurityNotifier implements NotificationInterface, NotificationConstants {
   public static final Logger LOGGER = Logger.getLogger(ADSProductSecurityNotifier.class.getName());
   private static String notificationName = "PRODUCT_SECURITY";
   private static final String PRODUCT_SECURITY = "0";
   private static String notificationMessage = "adssp.notification_center.sc.product_security.message";
   private static String notificationAction = "onClickProductSecurityNotification";
   private static JSONObject notifications = new JSONObject();

   public ADSProductSecurityNotifier() {
      try {
         notifications.put("0", new JSONObject());
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, ":: Exception in the ADSProductSecurityNotifier ::" + var2.getMessage(), (Throwable)var2);
      }
   }

   public Boolean isNotificationAvailable(Long userId) throws Exception {
      Boolean isNotificationAvailable = false;

      try {
         if (ADMPRoleHandler.isAdminUser(userId)) {
            ADSResourceBundle rb = I18N.getInstance().getBundle(userId);
            JSONObject notificationDetails = new JSONObject();
            JSONObject recommendedSettingsInfo = SecurityCenterHandler.getRecommendedSettingsData(userId, "PRODUCT_SECURITY");
            if (recommendedSettingsInfo.optLong("UNCONFIGURED_SETTINGS_COUNT", 0L) > 0L) {
               notificationDetails.put("ICON", Icon.CRITICAL);
               notificationDetails.put(
                  "MESSAGE", MessageFormat.format(rb.getString(notificationMessage), recommendedSettingsInfo.getLong("UNCONFIGURED_SETTINGS_COUNT"))
               );
               notificationDetails.put("ACTION_TEXT", "adssp.layout.component.config.now");
               notificationDetails.put("ACTION", notificationAction);
               notificationDetails.put("NOTIFICATION_NAME", notificationName);
               notificationDetails.put("DISABLE_MSG_ENCODE", true);
               notificationDetails.put("ICON_ID", NotificationHandler.getNotificationIconId(String.valueOf(Icon.CRITICAL)));
               notificationDetails.put("NOTIFICATION_ID", Integer.parseInt("0"));
               notificationDetails.put("IS_ENABLED", true);
               notificationDetails.put("IS_DISMISSABLE", true);
               notifications.put("0", notificationDetails);
               isNotificationAvailable = true;
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, ":: Exception in the isNotificationAvailable ::" + var6.getMessage(), (Throwable)var6);
      }

      return isNotificationAvailable;
   }

   public JSONArray getNotification(Long userId) throws Exception {
      JSONArray notifArray = new JSONArray();
      Iterator it = notifications.keys();

      while (it.hasNext()) {
         JSONObject notificationDetails = notifications.getJSONObject((String)it.next());
         if (notificationDetails.optBoolean("IS_ENABLED")) {
            notifArray.put(notificationDetails);
         }
      }

      return notifArray;
   }

   public Boolean setNotification(JSONObject obj) throws Exception {
      return false;
   }

   public JSONObject notificationAction(JSONObject obj) throws Exception {
      return new JSONObject();
   }
}
