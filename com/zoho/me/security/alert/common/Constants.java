package com.zoho.me.security.alert.common;

import org.json.JSONObject;

public class Constants {
   private static final String TESTURL = "http://192.168.115.156:8080";
   private static final String LIVEURL = "https://securitycontact.manageengine.com";
   public static final String[] DEFAULTKEYS = new String[]{
      "development.mode",
      "init_time",
      "email_verification_max_period",
      "data_collection_interval_days",
      "update_required",
      "data_handler",
      "notification_handler"
   };
   public static final String PRODUCTKEY = "Name";
   public static final String FILTERBYNAME = "Filter_by_field";
   public static final String FILTERBYVALUE = "Filter_by_value";

   public static String getAppUrl() {
      String env = Config.getInstance().getConfig().getProperty("development.mode", "false");
      return !env.equalsIgnoreCase("true") && !Config.getInstance().isDevMode() ? "https://securitycontact.manageengine.com" : "http://192.168.115.156:8080";
   }

   public static boolean isTestENV() {
      return Config.getInstance().getConfig().getProperty("development.mode", "false").equals("true");
   }

   public static JSONObject getErrorMessage(String reason, int code) {
      JSONObject error = new JSONObject();
      error.put("msg", "error");
      error.put("reason", reason);
      error.put("error_code", code);
      return error;
   }

   public static enum Notificaitons {
      Html_notification,
      Json_notification,
      All_notifications;
   }
}
