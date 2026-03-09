package com.manageengine.ads.fw.notifications;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.notifications.NotificationConstants;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class NotificationHandler implements NotificationConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static JSONArray getAllNotifications(Long userId) {
      return com.manageengine.ads.fw.common.notifications.NotificationHandler.getAllNotifications(userId);
   }

   public static Long getNotificationIconId(String iconType) {
      String tableName = "ADSNotificationIconInfo";
      Long iconId = null;

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "ICON_TYPE"), iconType, 0);
         Row row = DBUtil.getFirstRow(tableName, c);
         if (row != null) {
            iconId = (Long)row.get("ICON_ID");
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in getNotificationIconId() ", (Throwable)var5);
      }

      return iconId;
   }

   public static String getNotificationIconURL(Long iconId) {
      String tableName = "ADSNotificationIconInfo";
      String iconURL = null;

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "ICON_ID"), iconId, 0);
         Row row = DBUtil.getFirstRow(tableName, c);
         if (row != null) {
            iconURL = (String)row.get("ICON_URL");
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in getNotificationIconUrl() ", (Throwable)var5);
      }

      return iconURL;
   }

   public static String getNotificationIconURL(String iconType) {
      String tableName = "ADSNotificationIconInfo";
      String iconURL = null;

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "ICON_TYPE"), iconType, 0);
         Row row = DBUtil.getFirstRow(tableName, c);
         if (row != null) {
            iconURL = (String)row.get("ICON_URL");
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in getNotificationIconUrl() ", (Throwable)var5);
      }

      return iconURL;
   }

   public static JSONArray getCriticalNotifications(Long userId) {
      long[] id = getAuthorizedNotifications(userId);
      if (id.length == 0) {
         return new JSONArray();
      } else {
         Criteria c = new Criteria(Column.getColumn("ADSNotificationCenter", "NOTIFICATION_ID"), id, 8);
         c = c.and(new Criteria(Column.getColumn("ADSNotificationCenter", "IS_CRITICAL"), true, 0));
         return getNotification(c, userId);
      }
   }

   public static JSONArray getNotification(String notificationName, Long userId) {
      long[] id = getAuthorizedNotifications(userId);
      if (id.length == 0) {
         return new JSONArray();
      } else {
         Criteria c = new Criteria(Column.getColumn("ADSNotificationCenter", "NOTIFICATION_NAME"), notificationName, 0);
         c = c.and(new Criteria(Column.getColumn("ADSNotificationCenter", "IS_ENABLED"), true, 0));
         c = c.and(new Criteria(Column.getColumn("ADSNotificationCenter", "NOTIFICATION_ID"), id, 8));
         return getNotification(c, userId);
      }
   }

   public static JSONArray getNotification(Long notificationId, Long userId) {
      long[] id = getAuthorizedNotifications(userId);
      if (id.length == 0) {
         return new JSONArray();
      } else {
         Criteria c = new Criteria(Column.getColumn("ADSNotificationCenter", "IS_ENABLED"), true, 0);
         c = c.and(new Criteria(Column.getColumn("ADSNotificationCenter", "NOTIFICATION_ID"), notificationId, 0));
         return getNotification(c, userId);
      }
   }

   public static long[] getAuthorizedNotifications(Long userId) {
      return com.manageengine.ads.fw.common.notifications.NotificationHandler.getAuthorizedNotifications(userId);
   }

   private static JSONArray getNotification(Criteria c, Long userId) {
      return com.manageengine.ads.fw.common.notifications.NotificationHandler.getNotification(c, userId);
   }

   public static Boolean isNotificationAvailable(Long notifId, Long userId) {
      return com.manageengine.ads.fw.common.notifications.NotificationHandler.isNotificationAvailable(notifId, userId);
   }

   public static JSONObject executeAction(JSONObject params) {
      return com.manageengine.ads.fw.common.notifications.NotificationHandler.executeAction(params);
   }

   public static JSONObject remoteNotification(Long destProdId, String notificationName, String params) {
      JSONObject status = new JSONObject();

      try {
         if (!destProdId.equals(CommonUtil.getProductId())) {
            Properties props = new Properties();
            props.put("NOTIFICATION_PARAMS", params);
            props.put("NOTIFICATION_NAME", notificationName);
            if (RestAPIUtil.checkApiExists(destProdId, "NOTIFICATION_CENTER")) {
               RestAPI api = new RestAPI();
               api.execute(destProdId, "NOTIFICATION_CENTER", props);
               if (api.isResponseAvailable()) {
                  status = api.getResponseJSON();
               }
            } else {
               logger.log(Level.INFO, "NOTIFICATION_CENTER Api NOT Found.");
            }
         } else {
            status = executeAction(new JSONObject(params).put("NOTIFICATION_NAME", notificationName));
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }

      return status;
   }

   public static Boolean setNotification(String name, JSONObject obj) {
      Boolean status = false;

      try {
         Long notificationId = getNotificationId(name);
         Object returnObj = executeMethod(getClassName(notificationId), "setNotification", obj);
         if (returnObj != null) {
            status = (Boolean)returnObj;
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Error setting notification", (Throwable)var5);
      }

      return status;
   }

   public static Object executeMethod(Class<?> implClass, String mTCall, Object params) {
      return com.manageengine.ads.fw.common.notifications.NotificationHandler.executeMethod(implClass, mTCall, params);
   }

   public static Boolean setNotificationStatus(String notificationName, Boolean notificationStatus) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSNotificationCenter", "NOTIFICATION_NAME"), notificationName, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSNotificationCenter", c);
         if (!dataObject.isEmpty()) {
            Row r = dataObject.getFirstRow("ADSNotificationCenter");
            r.set("IS_ENABLED", notificationStatus);
            dataObject.updateRow(r);
            CommonUtil.getPersistence().update(dataObject);
            return true;
         } else {
            return false;
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
         return false;
      }
   }

   public static Long getNotificationId(String notificationName) {
      return com.manageengine.ads.fw.common.notifications.NotificationHandler.getNotificationId(notificationName);
   }

   public static String getNotificationName(Long notificationId) {
      String notificationName = null;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSNotificationCenter", "NOTIFICATION_ID"), notificationId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSNotificationCenter", c);
         if (!dataObject.isEmpty()) {
            Row r = dataObject.getFirstRow("ADSNotificationCenter");
            notificationName = (String)r.get("NOTIFICATION_NAME");
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return notificationName;
   }

   public static Class<?> getClassName(Long notificationId) {
      return com.manageengine.ads.fw.common.notifications.NotificationHandler.getClassName(notificationId);
   }
}
