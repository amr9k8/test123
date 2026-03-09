package com.zoho.me.security.alert.common;

import java.io.IOException;
import java.net.URLEncoder;
import org.json.JSONException;
import org.json.JSONObject;

public class Notification {
   public JSONObject getAllNotification(String productName, Constants.Notificaitons notificationType) throws JSONException, IOException {
      StringBuffer qParams = new StringBuffer();
      qParams.append("Product=").append(URLEncoder.encode(productName, "UTF-8"));
      qParams.append("&").append("view=").append(notificationType == null ? Constants.Notificaitons.All_notifications.name() : notificationType.name());
      return new JSONObject(this.getData(qParams));
   }

   public JSONObject getNotification(String productName, String filterByField, String filterByFieldValue, Constants.Notificaitons notificationType) throws JSONException, IOException {
      StringBuffer qParams = new StringBuffer();
      qParams.append("Product=").append(URLEncoder.encode(productName, "UTF-8"));
      qParams.append("&").append("Filter_by_field").append("=").append(URLEncoder.encode(filterByField, "UTF-8"));
      qParams.append("&").append("Filter_by_value").append("=").append(URLEncoder.encode(filterByFieldValue, "UTF-8"));
      qParams.append("&").append("view=").append(notificationType == null ? Constants.Notificaitons.All_notifications.name() : notificationType.name());
      return new JSONObject(this.getData(qParams));
   }

   private String getData(StringBuffer queryParams) throws IOException {
      String url = Constants.getAppUrl() + "/notification?" + queryParams.toString();
      return new Connector().secureConnect(url, null, "GET", null, Util.getProxy()).toString();
   }
}
