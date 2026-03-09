package com.manageengine.ads.fw.notifications.browser.impl;

import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.notifications.browser.BrowserNotification;
import com.manageengine.ads.fw.notifications.browser.BrowserNotificationConstants;
import com.manageengine.ads.fw.notifications.browser.BrowserNotificationUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ProductDownTimeNotifier extends BrowserNotification implements BrowserNotificationConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static ProductDownTimeNotifier productDownTimeNotifier = null;

   public static void notifyMessage(JSONObject notificationData) {
      try {
         notificationData = convertBrowserNotification(notificationData.getLong("USER_ID"), notificationData);
         if (productDownTimeNotifier == null) {
            productDownTimeNotifier = new ProductDownTimeNotifier();
         }

         productDownTimeNotifier.notify(notificationData);
      } catch (Exception var2) {
         logger.log(Level.INFO, " ", (Throwable)var2);
      }
   }

   @Override
   public JSONObject onWebClientMessage(JSONObject webClientData) throws Exception {
      return null;
   }

   private static JSONObject convertBrowserNotification(Long userId, JSONObject notificationData) {
      JSONObject browserNotification = new JSONObject();

      try {
         browserNotification.put("NOTIFICATION_TITLE", notificationData.optString("NOTIFICATION_HEADER"));
         String notficationMsg = notificationData.optString("MESSAGE");
         notficationMsg = notficationMsg.replaceAll("&nbsp;", " ");
         notficationMsg = notficationMsg.replaceAll("&#44;", ",");
         browserNotification.put("NOTIFICATION_CONTENT", notficationMsg);
         browserNotification.put("USER_ID", userId);
         browserNotification.put("ICON_ID", notificationData.optString("ICON_ID"));
         browserNotification.put("NOTIFICATION_NAME", "PRODUCT_DOWN_NOTIFIER");
         browserNotification.put("NOTIFICATION_CENTER_ID", BrowserNotificationUtil.getBrowserNotificationCenterId("PRODUCT_DOWN_NOTIFIER"));
         browserNotification.put("NOTIFICATION_TYPE", "DOWNTIME_NOTIFIER");
         browserNotification.put("EXPIRY_DATE", TimeUtil.getcurrentTimeInMilliSec() + 10000L);
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }

      return browserNotification;
   }
}
