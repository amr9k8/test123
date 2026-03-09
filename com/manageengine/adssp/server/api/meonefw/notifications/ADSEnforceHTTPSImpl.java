package com.manageengine.adssp.server.api.meonefw.notifications;

import com.manageengine.ads.fw.common.notifications.NotificationConstants;
import com.manageengine.ads.fw.common.notifications.NotificationInterface;
import com.manageengine.ads.fw.common.notifications.NotificationConstants.Icon;
import com.manageengine.ads.fw.notifications.NotificationHandler;
import com.manageengine.ads.fw.ssl.SSLHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSEnforceHTTPSImpl implements NotificationInterface, NotificationConstants {
   private static String notificationName = "ENFORCE_HTTPS";
   private static final String ENFORCE_HTTPS = "0";
   private static JSONObject notifications = new JSONObject();
   private static Logger logger = Logger.getLogger(ADSEnforceHTTPSImpl.class.getName());

   public ADSEnforceHTTPSImpl() {
      try {
         notifications.put("0", new JSONObject());
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "::Exception in the ADSEnforceHTTPSImpl::" + var2.getMessage());
      }
   }

   public Boolean isNotificationAvailable(Long userId) throws Exception {
      Boolean isNotificationAvailable = false;

      try {
         if (ADSSPRoleHandler.isAdminUser(userId)) {
            JSONObject notifDetails = new JSONObject();
            Boolean isSSLEnabled = SSLHandler.isSSLEnabled();
            if (!isSSLEnabled) {
               notifDetails.put("ICON", Icon.CRITICAL);
               notifDetails.put("MESSAGE", "adssp.notification_center.enforce_https.message");
               notifDetails.put("ACTION_TEXT", "adssp.notification_center.enforce_https.action_text");
               notifDetails.put("ACTION", "onClickEnforceHTTPSNotification");
               notifDetails.put("NOTIFICATION_NAME", notificationName);
               notifDetails.put("ICON_ID", NotificationHandler.getNotificationIconId(String.valueOf(Icon.CRITICAL)));
               notifDetails.put("NOTIFICATION_ID", Integer.parseInt("0"));
               notifDetails.put("IS_ENABLED", true);
               notifDetails.put("IS_DISMISSABLE", false);
               notifications.put("0", notifDetails);
               isNotificationAvailable = true;
            }
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "::Exception in the isNotificationAvailable::" + var5.getMessage());
      }

      return isNotificationAvailable;
   }

   public JSONArray getNotification(Long userId) throws Exception {
      JSONArray notifArray = new JSONArray();
      Iterator it = notifications.keys();

      while (it.hasNext()) {
         JSONObject notifDetails = notifications.getJSONObject((String)it.next());
         if (notifDetails.optBoolean("IS_ENABLED")) {
            notifArray.put(notifDetails);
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
