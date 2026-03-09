package com.zoho.me.security.alert.bean;

import com.zoho.me.security.alert.common.Constants;
import org.json.JSONObject;

public interface PullNotificationHandler {
   void pushNotificationData(JSONObject var1);

   String getProductName();

   String getFilterByField();

   String getFilterByFieldValue();

   Constants.Notificaitons getNotificationType();
}
