package com.manageengine.ads.fw.notifications.browser.creator;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.api.CreatorAPIHandler;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.notifications.NotificationHandler;
import com.manageengine.ads.fw.notifications.browser.BrowserNotificationUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.CreatorCriteriaUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class CreatorNotificationHandler implements CreatorNotificationConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static String getNotificationCreatorCriteria() {
      String productName = CommonUtil.getProductName();
      String productCrit = "( PRODUCT_NAME==\"" + productName + "\" || PRODUCT_NAME==\"" + "All" + "\" )";
      return "("
         + productCrit
         + "&&"
         + CreatorCriteriaUtil.getRegisterUserCriteria("REGISTERED_USERS", false)
         + "&&"
         + CreatorCriteriaUtil.getCountriesCriteria("INCLUDED_COUNTRIES", "EXCLUDED_COUNTRIES")
         + ")";
   }

   public static ArrayList getCreatorNotificationIds() {
      ArrayList<Long> notificationIds = new ArrayList<>();
      String tableName = "ADSCreatorNotification";

      try {
         Iterator it = DBUtil.getRows(tableName, (Criteria)null);

         while (it != null && it.hasNext()) {
            new JSONObject();
            Row row = (Row)it.next();
            notificationIds.add((Long)row.get("CREATOR_NOTIFICATION_ID"));
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in getCreatorNotificationIds()", (Throwable)var5);
      }

      return notificationIds;
   }

   public static void deleteRemovedCreatorNotifications(ArrayList<Long> notificationIds, JSONArray creatorDataList) {
      try {
         ArrayList<Long> creatorNotificationIds = new ArrayList<>();
         String tableName = "ADSCreatorNotification";
         Criteria criteria = null;
         DataObject dataObject = CommonUtil.getPersistence().get(tableName, (Criteria)null);

         for (int i = 0; i < creatorDataList.length(); i++) {
            JSONObject notificationData = (JSONObject)creatorDataList.get(i);
            long creatorNotificationId = Long.parseLong(notificationData.optString("NOTIFICATION_ID"));
            creatorNotificationIds.add(creatorNotificationId);
         }

         for (long notificationId : notificationIds) {
            if (!creatorNotificationIds.contains(notificationId)) {
               dataObject.deleteRows(tableName, new Criteria(Column.getColumn(tableName, "CREATOR_NOTIFICATION_ID"), notificationId, 0));
            }
         }

         CommonUtil.getPersistence().update(dataObject);
      } catch (Exception var10) {
         logger.log(Level.INFO, "Exception in deleteRemovedCreatorNotifications ", (Throwable)var10);
      }
   }

   public static void insertCreatorNotifications(JSONArray notificationDataList, String notificationIcon) {
      try {
         for (int i = 0; i < notificationDataList.length(); i++) {
            JSONObject notificationData = (JSONObject)notificationDataList.get(i);
            long notificationId = Long.parseLong(notificationData.optString("NOTIFICATION_ID"));
            if (!isNotificationAvailable(notificationId) && isNotificationCountAvailable(notificationData)) {
               WritableDataObject dO = new WritableDataObject();
               Row row = new Row("ADSCreatorNotification");
               row.set("CREATOR_NOTIFICATION_ID", notificationId);
               row.set("NOTIFICATION_TITLE", notificationData.optString("NOTIFICATION_HEADER"));
               row.set("NOTIFICATION_CONTENT", notificationData.optString("NOTIFICATION_MSG"));
               row.set("USER_ROLE", notificationData.optString("USER_ROLE"));
               if (notificationData.has("NOTIFICATION_EXPIRY_DATE") && !notificationData.optString("NOTIFICATION_EXPIRY_DATE").isEmpty()) {
                  row.set("EXPIRY_DATE", TimeUtil.convertDateAsMillisec(notificationData.optString("NOTIFICATION_EXPIRY_DATE"), "dd-MMM-yyyy") + 86400000L);
               } else {
                  row.set("EXPIRY_DATE", -1L);
               }

               row.set("ICON_ID", NotificationHandler.getNotificationIconId(notificationIcon));
               if (notificationData.has("ONCLICK_URL") && !notificationData.optString("ONCLICK_URL").isEmpty()) {
                  row.set("ONCLICK_URL", notificationData.optString("ONCLICK_URL"));
               }

               dO.addRow(row);
               DBHandler.getPersistenceObject().update(dO);
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception in insertCreatorNotifications ", (Throwable)var8);
      }
   }

   public static JSONArray getAvailableNotifications() {
      JSONArray creatorNotification = new JSONArray();
      String tableName = "ADSCreatorNotification";
      Criteria c1 = new Criteria(Column.getColumn(tableName, "EXPIRY_DATE"), TimeUtil.getcurrentTimeInMilliSec(), 5);
      Criteria c2 = new Criteria(Column.getColumn(tableName, "EXPIRY_DATE"), -1L, 0);
      Criteria c = DBUtil.orCriteria(c1, c2);

      try {
         Iterator it = DBUtil.getRows(tableName, c);

         while (it != null && it.hasNext()) {
            JSONObject params = new JSONObject();
            Row row = (Row)it.next();

            for (String col : row.getColumns()) {
               params.put(col, row.get(col));
            }

            if (!isBrowserNotificationAvailable(params.getLong("CREATOR_NOTIFICATION_ID"))) {
               params.put("NOTIFICATION_TYPE", "CREATOR_NOTIFIER");
               params.put("NOTIFICATION_CENTER_ID", BrowserNotificationUtil.getBrowserNotificationCenterId("CREATOR_NOTIFIER"));
               JSONObject extraParams = new JSONObject();
               extraParams.put("CREATOR_NOTIFICATION_ID", params.getLong("CREATOR_NOTIFICATION_ID"));
               params.put("EXTRA_PARAMS", extraParams.toString());
               creatorNotification.put(params);
            }
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception in getAvailableNotifications()", (Throwable)var11);
      }

      return creatorNotification;
   }

   public static void insertCreatorNotification(JSONObject notificationData) {
      try {
         long creatorNotificationId = Long.parseLong(notificationData.optString("NOTIFICATION_ID"));
         if (!isNotificationAvailable(creatorNotificationId)) {
            WritableDataObject dO = new WritableDataObject();
            Row row = new Row("ADSCreatorNotification");
            row.set("CREATOR_NOTIFICATION_ID", creatorNotificationId);
            row.set("NOTIFICATION_TITLE", notificationData.optString("NOTIFICATION_HEADER"));
            row.set("NOTIFICATION_CONTENT", notificationData.optString("NOTIFICATION_MSG"));
            row.set("USER_ROLE", notificationData.optString("USER_ROLE"));
            if (notificationData.has("NOTIFICATION_EXPIRY_DATE") && !notificationData.optString("NOTIFICATION_EXPIRY_DATE").isEmpty()) {
               row.set("EXPIRY_DATE", TimeUtil.convertDateAsMillisec(notificationData.optString("NOTIFICATION_EXPIRY_DATE"), "dd-MMM-yyyy"));
            } else {
               row.set("EXPIRY_DATE", -1L);
            }

            row.set("ICON_ID", NotificationHandler.getNotificationIconId(notificationData.optString("NOTIFICATION_ICON")));
            if (notificationData.has("ONCLICK_URL") && !notificationData.optString("ONCLICK_URL").isEmpty()) {
               row.set("ONCLICK_URL", notificationData.optString("ONCLICK_URL"));
            }

            dO.addRow(row);
            DBHandler.getPersistenceObject().update(dO);
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in insertCreatorNotification ", (Throwable)var5);
      }
   }

   public static boolean isBrowserNotificationAvailable(long creatorNotificationId) {
      HashMap<Long, JSONObject> extraParams = BrowserNotificationUtil.getBrowserNotificationExtraParams();

      for (JSONObject extraParam : extraParams.values()) {
         try {
            if (extraParam.has("CREATOR_NOTIFICATION_ID") && extraParam.getLong("CREATOR_NOTIFICATION_ID") == creatorNotificationId) {
               return true;
            }
         } catch (Exception var6) {
            logger.log(Level.INFO, "Exception in isBrowserNotificationAvailable ", (Throwable)var6);
         }
      }

      return false;
   }

   public static void updateCreatorNotificationViewCount(String notificationId) {
      try {
         JSONObject extraParams = BrowserNotificationUtil.getBrowserNotificationExtraParams(Long.valueOf(notificationId));
         String criteria = "NOTIFICATION_ID==" + extraParams.getLong("CREATOR_NOTIFICATION_ID");
         Boolean isLicensedUser = CreatorCriteriaUtil.isLicensedUser();
         String columnName = isLicensedUser ? "CUSTOMERS_VIEW_COUNT" : "LEADS_VIEW_COUNT";
         JSONObject params = new JSONObject();
         params.put(columnName, "-1");
         CreatorAPIHandler.updateData("BROWSER_NOTIFICATION", "Browser_Notification_Report", params, criteria);
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception in updateCreatorNotificationViewCount :" + var6.getMessage());
      }
   }

   public static boolean isNotificationAvailable(long creatorNotificationId) {
      boolean isAvailable = false;
      String tableName = "ADSCreatorNotification";

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "CREATOR_NOTIFICATION_ID"), creatorNotificationId, 0);
         DataObject dO = CommonUtil.getPersistence().get(tableName, c);
         if (!dO.isEmpty()) {
            return true;
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception in isNotificationAvailable ", (Throwable)var6);
      }

      return isAvailable;
   }

   public static boolean isNotificationCountAvailable(JSONObject notifyObject) {
      boolean notifyCountAvail = true;

      try {
         if (CreatorCriteriaUtil.isLicensedUser()) {
            long customerLimit = notifyObject.getLong("CUSTOMER_NOTIFY_LIMIT");
            long customerCount = notifyObject.getLong("CUSTOMERS_VIEW_COUNT");
            notifyCountAvail = customerLimit == 0L || customerLimit > customerCount;
         } else {
            long leadLimit = notifyObject.getLong("LEAD_NOTIFY_LIMIT");
            long leadCount = notifyObject.getLong("LEADS_VIEW_COUNT");
            notifyCountAvail = leadLimit == 0L || leadLimit > leadCount;
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception in isNotificationCountAvailable ", (Throwable)var6);
      }

      return notifyCountAvail;
   }
}
