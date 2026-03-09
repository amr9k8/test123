package com.manageengine.ads.fw.common.notifications;

import org.json.JSONArray;
import org.json.JSONObject;

public interface NotificationInterface {
   Boolean isNotificationAvailable(Long var1) throws Exception;

   JSONArray getNotification(Long var1) throws Exception;

   Boolean setNotification(JSONObject var1) throws Exception;

   JSONObject notificationAction(JSONObject var1) throws Exception;
}
