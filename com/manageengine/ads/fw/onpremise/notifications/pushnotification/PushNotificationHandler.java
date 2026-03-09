package com.manageengine.ads.fw.onpremise.notifications.pushnotification;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.CreatorAPIHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.CreatorCriteriaUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class PushNotificationHandler {
   private static Logger out = Logger.getLogger("ADSLogger");

   public static JSONObject getPushNotification(Long userId, String userLocale) {
      JSONObject notificationDetails = new JSONObject();

      try {
         String criteria = getCriteria(userId);
         JSONArray creatorList = CreatorAPIHandler.getAllData("PUSH_NOTIFICATION", "All_Push_Notifications", criteria);
         if (creatorList != null && creatorList.length() > 0) {
            JSONObject latestPushNotification = chooseLatestNotification(creatorList);
            if (latestPushNotification != null && latestPushNotification.length() > 0) {
               notificationDetails = getPushNotificationDetails(latestPushNotification, userLocale);
            }
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "Exception in PushNotificationHandler.getPushNotification():", (Throwable)var6);
      }

      return notificationDetails;
   }

   private static JSONObject chooseLatestNotification(JSONArray creatorList) {
      JSONObject latestNotificationDetails = null;

      try {
         JSONObject latestImportantSeverityNotification = null;
         JSONObject latestOtherSeverityNotification = null;
         ADSObjectBuilder adsobject = ADSObjectBuilder.getInstance();

         for (int i = 0; i < creatorList.length(); i++) {
            JSONObject notificationObject = creatorList.getJSONObject(i);
            if (isNotificationCountAvailable(notificationObject)) {
               String notificationSeverity = notificationObject.optString("SEVERITY");
               if (notificationSeverity.equals("IMPORTANT")) {
                  latestImportantSeverityNotification = notificationObject;
               } else {
                  latestOtherSeverityNotification = notificationObject;
               }
            }
         }

         latestNotificationDetails = latestImportantSeverityNotification != null ? latestImportantSeverityNotification : latestOtherSeverityNotification;
      } catch (Exception var8) {
         out.log(Level.INFO, "Exception in PushNotificationHandler.chooseLatestNotification():", (Throwable)var8);
      }

      return latestNotificationDetails;
   }

   private static boolean isNotificationCountAvailable(JSONObject notificationObject) {
      try {
         boolean isLicensedUser = CreatorCriteriaUtil.isLicensedUser();
         if (isLicensedUser) {
            Long customerLimit = notificationObject.optLong("CUSTOMER_NOTIFY_LIMIT");
            Long customerCount = notificationObject.optLong("CUSTOMERS_VIEW_COUNT");
            return customerLimit == 0L || customerLimit > customerCount;
         } else {
            Long leadLimit = notificationObject.optLong("LEAD_NOTIFY_LIMIT");
            Long leadCount = notificationObject.optLong("LEADS_VIEW_COUNT");
            return leadLimit == 0L || leadLimit > leadCount;
         }
      } catch (Exception var4) {
         out.log(Level.INFO, "Exception in PushNotificationHandler.isNotificationCountAvailable():", (Throwable)var4);
         return false;
      }
   }

   private static JSONObject getPushNotificationDetails(JSONObject latestPushNotification, String userLocale) {
      JSONObject notificationDetails = new JSONObject();

      try {
         JSONArray creatorContent = latestPushNotification.getJSONArray("NOTIFICATION_CONTENT_SUBFORM");
         String notificationContent = latestPushNotification.optString("NOTIFICATION_CONTENT");
         String notificationURL = latestPushNotification.optString("REDIRECT_URL");

         for (int i = 0; i < creatorContent.length(); i++) {
            JSONObject contentObj = creatorContent.getJSONObject(i);
            String[] subFormDetails = contentObj.getString("display_value").split("::::");
            String locale = subFormDetails[0];
            String content = subFormDetails[1];
            String redirectLink = subFormDetails[2];
            if (locale.equalsIgnoreCase(userLocale)) {
               notificationContent = content;
               notificationURL = redirectLink;
               break;
            }
         }

         notificationDetails.put("NOTIFICATION_CONTENT", notificationContent);
         notificationDetails.put("REDIRECT_URL", notificationURL);
         notificationDetails.put("NOTIFICATION_ID", latestPushNotification.optLong("NOTIFICATION_ID"));
         notificationDetails.put("SEVERITY", latestPushNotification.optString("SEVERITY"));
      } catch (Exception var12) {
         out.log(Level.INFO, "Exception in PushNotificationHandler.chooseContent():", (Throwable)var12);
      }

      return notificationDetails;
   }

   public static void addNotifierAudit(Long userId, Long statusFlag, Long notificationId, String severity) {
      try {
         if (!isNotificationAuditAdded(notificationId, userId)) {
            JSONObject rowDataAsJSON = new JSONObject();
            rowDataAsJSON.put("USER_ID", userId);
            rowDataAsJSON.put("STATUS_FLAG", statusFlag);
            rowDataAsJSON.put("NOTIFICATION_ID", notificationId);
            rowDataAsJSON.put("SEVERITY", severity);
            DBUtil.addRow("ADSPushNotificationAudit", rowDataAsJSON);
         } else if (severity.equals("IMPORTANT") && statusFlag.equals(PushNotificationConstants.STATUS_CLOSED)) {
            Criteria criteria = new Criteria(Column.getColumn("ADSPushNotificationAudit", "USER_ID"), userId, 0);
            criteria = criteria.and(new Criteria(Column.getColumn("ADSPushNotificationAudit", "NOTIFICATION_ID"), notificationId, 0));
            JSONObject rowDataAsJSON = new JSONObject();
            rowDataAsJSON.put("STATUS_FLAG", statusFlag);
            DBUtil.updateRow("ADSPushNotificationAudit", criteria, rowDataAsJSON);
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "Exception in PushNotificationHandler.addNotifierAudit(): ", (Throwable)var6);
      }
   }

   public static void updateViewCount(Long notificationId, Long userId) {
      try {
         if (!isNotificationViewed(notificationId, userId)) {
            String criteria = CreatorCriteriaUtil.equalsIdCriteria("NOTIFICATION_ID", notificationId);
            boolean isLicensedUser = CreatorCriteriaUtil.isLicensedUser();
            String columnName = isLicensedUser ? "CUSTOMERS_VIEW_COUNT" : "LEADS_VIEW_COUNT";
            JSONObject params = new JSONObject();
            params.put(columnName, "-1");
            CreatorAPIHandler.updateData("PUSH_NOTIFICATION", "All_Push_Notifications", params, criteria);
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "Exception in PushNotificationHandler.updateViewCount(): ", (Throwable)var6);
      }
   }

   public static boolean isNotificationViewed(Long notificationId, Long userId) {
      boolean isNotificationViewed = false;

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSPushNotificationAudit", "USER_ID"), userId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSPushNotificationAudit", "NOTIFICATION_ID"), notificationId, 0));
         criteria = criteria.and(new Criteria(Column.getColumn("ADSPushNotificationAudit", "STATUS_FLAG"), PushNotificationConstants.STATUS_VIEWED, 0));
         Row row = DBUtil.getFirstRow("ADSPushNotificationAudit", criteria);
         if (row != null) {
            isNotificationViewed = true;
         }
      } catch (Exception var5) {
         out.log(Level.INFO, "Exception in PushNotificationHandler.isNotificationViewed(): ", (Throwable)var5);
      }

      return isNotificationViewed;
   }

   public static boolean isNotificationAuditAdded(Long notificationId, Long userId) {
      boolean isAuditAdded = false;

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSPushNotificationAudit", "USER_ID"), userId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSPushNotificationAudit", "NOTIFICATION_ID"), notificationId, 0));
         Row row = DBUtil.getFirstRow("ADSPushNotificationAudit", criteria);
         if (row != null) {
            isAuditAdded = true;
         }
      } catch (Exception var5) {
         out.log(Level.INFO, "Exception in PushNotificationHandler.isNotificationAuditAdded(): ", (Throwable)var5);
      }

      return isAuditAdded;
   }

   private static Long getLastNotificationId(Long userID) {
      Long notificationId = 0L;

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSPushNotificationAudit", "USER_ID"), userID, 0);
         Row row = DBUtil.getFirstRow("ADSPushNotificationAudit", "NOTIFICATION_ID", criteria, false);
         if (row != null) {
            notificationId = (Long)row.get("NOTIFICATION_ID");
            String severity = (String)row.get("SEVERITY");
            Long statusFlag = (Long)row.get("STATUS_FLAG");
            if (severity.equals("IMPORTANT") && statusFlag.equals(PushNotificationConstants.STATUS_VIEWED)) {
               notificationId = notificationId - 1L;
            }
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "Exception in PushNotificationHandler.getNotificationId(): ", (Throwable)var6);
      }

      return notificationId;
   }

   private static String getCriteria(Long userId) {
      String criteria = null;

      try {
         String productCriteria = CreatorCriteriaUtil.getProductNameCriteria(CommonUtil.getProductName());
         String existingBuildNumber = CommonUtil.getBuildNumber();
         String buildNumberCriteria = CreatorCriteriaUtil.getBuildNumberCriteria(existingBuildNumber);
         Long lastNotificationId = getLastNotificationId(userId);
         String notificationIdCriteria = CreatorCriteriaUtil.greaterThanIdCriteria("NOTIFICATION_ID", lastNotificationId);
         String subscriberCriteria = CreatorCriteriaUtil.getRegisterUserCriteria("ENABLED_FOR", false);
         String countriesCriteria = CreatorCriteriaUtil.getCountriesCriteria("INCLUDED_COUNTRIES", "EXCLUDED_COUNTRIES");
         criteria = "("
            + productCriteria
            + " && "
            + buildNumberCriteria
            + " && "
            + notificationIdCriteria
            + " && "
            + subscriberCriteria
            + " && "
            + countriesCriteria
            + ")";
      } catch (Exception var9) {
         out.log(Level.INFO, "Exception in PushNotificationHandler.getCriteria(): ", (Throwable)var9);
      }

      return criteria;
   }

   public static String getMETrackAudit() {
      String meTrackData = "";

      try {
         Iterator iteratorObject = DBUtil.getRows("ADSPushNotificationAudit", "USER_ID", true);
         JSONObject statusViewedObject = new JSONObject();
         JSONObject statusClosedObject = new JSONObject();
         ArrayList<String> userIds = new ArrayList<>();
         JSONObject meTrackObject = new JSONObject();

         while (iteratorObject != null && iteratorObject.hasNext()) {
            Row row = (Row)iteratorObject.next();
            Long userId = (Long)row.get("USER_ID");
            Long statusFlag = (Long)row.get("STATUS_FLAG");
            if (!userIds.contains(userId.toString())) {
               userIds.add(userId.toString());
            }

            if (statusFlag.equals(PushNotificationConstants.STATUS_VIEWED)) {
               statusViewedObject.append(userId.toString(), (Long)row.get("NOTIFICATION_ID"));
            } else if (statusFlag.equals(PushNotificationConstants.STATUS_CLOSED)) {
               statusClosedObject.append(userId.toString(), (Long)row.get("NOTIFICATION_ID"));
            }
         }

         for (String userIdx : userIds) {
            JSONObject userData = new JSONObject();
            userData.put("STATUS_VIEWED", statusViewedObject.opt(userIdx));
            userData.put("STATUS_CLOSED", statusClosedObject.opt(userIdx));
            meTrackObject.put(userIdx, userData);
         }

         meTrackData = meTrackObject != null ? meTrackObject.toString() : "";
      } catch (Exception var9) {
         out.log(Level.INFO, "Exception in PushNotificationHandler.getCriteria(): ", (Throwable)var9);
      }

      return meTrackData;
   }
}
