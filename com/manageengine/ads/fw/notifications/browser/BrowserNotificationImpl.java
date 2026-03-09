package com.manageengine.ads.fw.notifications.browser;

import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.notificationsettings.NotificationSettingsHandler;
import com.manageengine.ads.fw.websocket.WebsocketInterface;
import java.util.logging.Logger;
import javax.websocket.Session;
import org.json.JSONArray;
import org.json.JSONObject;

public class BrowserNotificationImpl implements WebsocketInterface, BrowserNotificationConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public JSONArray getWebSocketData(Long userId, JSONObject userQuery) throws Exception {
      userQuery.put("USER_ID", userId);
      String userTimeZone = userQuery.has("timeZone") ? userQuery.optString("timeZone") : null;
      JSONObject notficationSetting = NotificationSettingsHandler.getNotificationSettings();
      if (userQuery.optBoolean("isBrowserNotificationEnabled", false) && notficationSetting.optBoolean("BROWSER_NOTIFICATION_STATUS", false)) {
         BrowserNotificationHandler.insertBrowserNotificationAudit(userId, 0L, 0L, false, false, TimeUtil.getcurrentTimeInMilliSec());
         JSONArray availableNotifications = BrowserNotificationHandler.getAvailableNotifications(userId, userTimeZone);
         if (availableNotifications != null && availableNotifications.length() > 0) {
            BrowserNotificationHandler.updateBrowserNotificationAuditList(availableNotifications, userId, "STATUS", String.valueOf(1L));
            BrowserNotificationHandler.updateNotificationNextAvailableTime(availableNotifications, userId);
            return availableNotifications;
         }
      }

      return null;
   }

   @Override
   public JSONArray onWebClientMessage(Session session, Long userId, JSONObject messageData) throws Exception {
      JSONArray responseMessages = new JSONArray();
      if (messageData.has("NOTIFICATION_ID")) {
         Long notificationId = Long.valueOf(messageData.optString("NOTIFICATION_ID"));
         if (messageData.has("IS_NOTIFICATION_SHOWN")) {
            BrowserNotificationUtil.updateBrowserNotificationAudit(notificationId, userId, "IS_SHOWN", messageData.optString("IS_NOTIFICATION_SHOWN"));
            BrowserNotificationHandler.updateNotificationShownCount(notificationId, userId);
         }

         if (messageData.has("IS_NOTIFICATION_CLICKED")) {
            BrowserNotificationUtil.updateBrowserNotificationAudit(notificationId, userId, "IS_CLICKED", messageData.optString("IS_NOTIFICATION_CLICKED"));
         }

         if (messageData.has("NOTIFICATION_STATUS")) {
            BrowserNotificationUtil.updateBrowserNotificationAudit(notificationId, userId, "STATUS", messageData.optString("NOTIFICATION_STATUS"));
         }

         if (messageData.has("NOTIFICATION_CENTER_ID")) {
            Long notificationCenterId = Long.valueOf(messageData.optString("NOTIFICATION_CENTER_ID"));
            messageData.put("WEBSOCKET_SESSION", session);
            JSONObject clientMessage = BrowserNotificationHandler.onWebClientMessage(
               BrowserNotificationUtil.getBrowserNotificationCenterName(notificationCenterId), messageData
            );
            if (clientMessage != null) {
               responseMessages.put(clientMessage);
            }
         }
      }

      return responseMessages;
   }
}
