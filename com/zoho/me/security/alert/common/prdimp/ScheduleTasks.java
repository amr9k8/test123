package com.zoho.me.security.alert.common.prdimp;

import com.zoho.me.security.alert.bean.PullNotificationHandler;
import com.zoho.me.security.alert.common.Config;
import com.zoho.me.security.alert.common.Connector;
import com.zoho.me.security.alert.common.Constants;
import com.zoho.me.security.alert.common.Notification;
import com.zoho.me.security.alert.common.Util;
import java.net.URLEncoder;
import java.util.Iterator;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ScheduleTasks {
   private static final Logger LOGGER = Logger.getLogger(ScheduleTasks.class.getName());

   public void fetchEmailVerificationStatus() {
      try {
         LOGGER.info("Schedule started --- > ");
         Config config = Config.getInstance();
         Connector connect = new Connector();
         StringBuilder urlBuff = new StringBuilder();
         urlBuff.append(Constants.getAppUrl());
         urlBuff.append("/v2/statuscheck?ins=");
         urlBuff.append(config.getInstallationID());
         urlBuff.append("&country=");
         urlBuff.append(URLEncoder.encode(config.getCountry(), "UTF-8"));
         if (config.getDC() != null) {
            urlBuff.append("&dc=").append(config.getDC());
         }

         String resp = connect.secureConnect(urlBuff.toString(), null, "GET", null, Util.getECProxy()).trim();
         JSONObject statusJson = new JSONObject(resp);
         config.updateStatusJson(statusJson);
         boolean b = this.removeSchedule(statusJson, config);
         if (b) {
            Config.getInstance().getEmailVerfierStatusClass().stopEmailVerificationSchedule();
            LOGGER.info("Schedule removed --- > ");
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   private boolean removeSchedule(JSONObject statusJson, Config config) {
      Iterator<String> keys = statusJson.keys();

      while (keys.hasNext()) {
         JSONObject meta = statusJson.getJSONObject(keys.next());
         String status = meta.getString("Status").trim();
         if (!status.equals("Opt-in") && !status.equals("Opt-out") && this.dateDiff(config) < config.getMaxInterval()) {
            return false;
         }
      }

      return true;
   }

   private long dateDiff(Config config) {
      return TimeUnit.DAYS.convert(System.currentTimeMillis() - config.modifiedTime(), TimeUnit.MILLISECONDS);
   }

   public void invokeNotificationHandler() {
      try {
         LOGGER.info("Notification Schedule started --- > ");
         PullNotificationHandler pnh = null;

         try {
            Properties secProp = Config.getInstance().getConfig();
            pnh = (PullNotificationHandler)Class.forName(secProp.getProperty("notification_handler")).newInstance();
            Notification notify = new Notification();
            JSONObject notificationObj = null;
            if (pnh.getFilterByField() != null) {
               notificationObj = notify.getNotification(pnh.getProductName(), pnh.getFilterByField(), pnh.getFilterByFieldValue(), pnh.getNotificationType());
            } else {
               notificationObj = notify.getAllNotification(pnh.getProductName(), pnh.getNotificationType());
            }

            pnh.pushNotificationData(notificationObj);
         } catch (Exception var5) {
            var5.printStackTrace();
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }
}
