package com.manageengine.ads.fw.notifications.browser.impl;

import com.manageengine.ads.fw.notifications.browser.BrowserNotification;
import com.manageengine.ads.fw.notifications.browser.creator.CreatorNotificationHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class CreatorNotifier extends BrowserNotification {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static CreatorNotifier creatorNotifier = null;

   public static void notifyMessage(JSONObject notificationData) {
      try {
         if (creatorNotifier == null) {
            creatorNotifier = new CreatorNotifier();
         }

         creatorNotifier.notify(notificationData);
      } catch (Exception var2) {
         logger.log(Level.INFO, " ", (Throwable)var2);
      }
   }

   @Override
   public JSONObject onWebClientMessage(JSONObject webClientData) throws Exception {
      if (webClientData.has("IS_NOTIFICATION_CLICKED")) {
         CreatorNotificationHandler.updateCreatorNotificationViewCount(webClientData.optString("NOTIFICATION_ID"));
      }

      return null;
   }
}
