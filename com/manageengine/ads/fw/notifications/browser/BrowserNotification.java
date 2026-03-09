package com.manageengine.ads.fw.notifications.browser;

import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.db.DBHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public abstract class BrowserNotification implements BrowserNotificationConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public final void notify(JSONObject params) throws Exception {
      if (params.has("NOTIFICATION_CENTER_ID") && BrowserNotificationUtil.isNotificationEnabled(params.getLong("NOTIFICATION_CENTER_ID"))) {
         insertBrowserNotification(params);
      }
   }

   public abstract JSONObject onWebClientMessage(JSONObject var1) throws Exception;

   private static void insertBrowserNotification(JSONObject notificationData) {
      try {
         WritableDataObject dO = new WritableDataObject();
         Row row = new Row("ADSBrowserNotification");
         row.set("NOTIFICATION_TITLE", notificationData.optString("NOTIFICATION_TITLE"));
         row.set("NOTIFICATION_CONTENT", notificationData.optString("NOTIFICATION_CONTENT"));
         if (notificationData.has("USER_ID")) {
            row.set("USER_ID", notificationData.getLong("USER_ID"));
         } else if (notificationData.has("USER_ROLE")) {
            row.set("USER_ROLE", notificationData.optString("USER_ROLE"));
         }

         long notificationTypeId = BrowserNotificationUtil.getNotificationTypeId(notificationData.optString("NOTIFICATION_TYPE", null));
         row.set("TYPE_ID", notificationTypeId);
         if (notificationData.has("EXPIRY_DATE") && !notificationData.optString("EXPIRY_DATE").isEmpty()) {
            row.set("EXPIRY_DATE", notificationData.optString("EXPIRY_DATE"));
         } else {
            row.set("EXPIRY_DATE", -1L);
         }

         row.set("ICON_ID", notificationData.getLong("ICON_ID"));
         if (notificationData.has("ONCLICK_URL") && !notificationData.optString("ONCLICK_URL").isEmpty()) {
            row.set("ONCLICK_URL", notificationData.optString("ONCLICK_URL"));
         }

         if (notificationData.has("EXTRA_PARAMS")) {
            row.set("EXTRA_PARAMS", notificationData.optString("EXTRA_PARAMS"));
         }

         row.set("NOTIFICATION_CENTER_ID", notificationData.getLong("NOTIFICATION_CENTER_ID"));
         dO.addRow(row);
         DBHandler.getPersistenceObject().update(dO);
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in insertBrowserNotification ", (Throwable)var5);
      }
   }
}
