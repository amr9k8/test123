package com.manageengine.ads.fw.notifications.browser;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.notifications.NotificationHandler;
import com.manageengine.ads.fw.onpremise.delegation.TechnicianHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.net.URLDecoder;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class BrowserNotificationHandler implements BrowserNotificationConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static JSONObject onWebClientMessage(String name, JSONObject messageData) {
      JSONObject status = new JSONObject();

      try {
         Long notificationId = BrowserNotificationUtil.getNotificationId(name);
         return (JSONObject)executeMethod(getClassName(notificationId), "onWebClientMessage", messageData);
      } catch (Exception var4) {
         logger.log(Level.INFO, "Error executing notification action", (Throwable)var4);
         return status;
      }
   }

   public static Class<?> getClassName(Long notificationId) {
      Class<?> className = null;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSBrowserNotificationCenter", "NOTIFICATION_ID"), notificationId, 0);
         className = Class.forName((String)DBUtil.getColumnValue("ADSBrowserNotificationCenter", "IMPL_CLASS", c));
      } catch (Exception var3) {
         logger.log(Level.INFO, "Error getting class name", (Throwable)var3);
      }

      return className;
   }

   public static Object executeMethod(Class<?> implClass, String mTCall, Object params) {
      try {
         return ObjectFactory.getInstance().getNotificationAdapter().executeMethod(implClass, mTCall, params);
      } catch (Exception var4) {
         logger.log(Level.INFO, "Error executing method", (Throwable)var4);
         return null;
      }
   }

   public static void insertBrowserNotificationAudit(long userId, long status, long shownCount, boolean isShown, boolean isClicked, long availableTime) {
      try {
         JSONObject roleObj = TechnicianHandler.getDelegatedAuthorizedRoles(userId);
         JSONArray notificationIds = BrowserNotificationUtil.getBrowserNotificationIds((JSONArray)roleObj.get("ROLE_NAMES"), userId);
         WritableDataObject dO = new WritableDataObject();

         for (int i = 0; i < notificationIds.length(); i++) {
            long notificationId = notificationIds.getLong(i);
            if (!BrowserNotificationUtil.isAuditAvailable(userId, notificationId)) {
               Row row = new Row("ADSBrowserNotificationAudit");
               row.set("USER_ID", userId);
               row.set("STATUS", status);
               row.set("IS_SHOWN", isShown);
               row.set("IS_CLICKED", isClicked);
               row.set("NOTIFICATION_ID", notificationId);
               row.set("SHOWN_COUNT", shownCount);
               row.set("AVAILABLE_TIME", availableTime);
               dO.addRow(row);
            }
         }

         DBHandler.getPersistenceObject().update(dO);
      } catch (Exception var17) {
         logger.log(Level.INFO, "Exception in insertBrowserNotificationAudit() ", (Throwable)var17);
      }
   }

   public static void updateBrowserNotificationAuditList(JSONArray notificationList, long userId, String columnName, String value) {
      try {
         for (int i = 0; i < notificationList.length(); i++) {
            long notificationId = Long.parseLong(notificationList.getJSONObject(i).optString("NOTIFICATION_ID"));
            BrowserNotificationUtil.updateBrowserNotificationAudit(notificationId, userId, columnName, value);
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception in updateBrowserNotificationAuditList()", (Throwable)var8);
      }
   }

   public static void updateNotificationNextAvailableTime(JSONArray notificationList, long userId) {
      try {
         for (int i = 0; i < notificationList.length(); i++) {
            long notificationId = Long.parseLong(notificationList.getJSONObject(i).optString("NOTIFICATION_ID"));
            updateNotificationNextAvailableTime(notificationId, userId);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception in updateBrowserNotificationAuditList()", (Throwable)var6);
      }
   }

   public static void updateNotificationNextAvailableTime(long notificationId, long userId) {
      try {
         long notificationTypeId = BrowserNotificationUtil.getNotificationTypeId(notificationId);
         JSONObject browserNotificationTypeDetails = BrowserNotificationUtil.getBrowserNotificationTypeDetails(notificationTypeId);
         if ((Boolean)browserNotificationTypeDetails.get("IS_REPEATABLE") && browserNotificationTypeDetails.has("BUFFER_TIME")) {
            long bufferTime = (Long)browserNotificationTypeDetails.get("BUFFER_TIME");
            long currentTime = TimeUtil.getcurrentTimeInMilliSec();
            long nextAvailableTime = currentTime + bufferTime;
            BrowserNotificationUtil.updateBrowserNotificationAudit(notificationId, userId, "AVAILABLE_TIME", String.valueOf(nextAvailableTime));
         }
      } catch (Exception var13) {
         logger.log(Level.INFO, "Exception in updateNotificationNextAvailableTime()", (Throwable)var13);
      }
   }

   public static void updateNotificationShownCount(long notificationId, long userId) {
      Long shownCount = BrowserNotificationUtil.getShownCount(notificationId, userId) + 1L;
      BrowserNotificationUtil.updateBrowserNotificationAudit(notificationId, userId, "SHOWN_COUNT", String.valueOf(shownCount));
   }

   public static void updateBrowserNotification(JSONArray notificationList, String columnName, String value) {
      try {
         for (int i = 0; i < notificationList.length(); i++) {
            long notificationId = Long.parseLong(notificationList.getJSONObject(i).optString("NOTIFICATION_ID"));
            BrowserNotificationUtil.updateBrowserNotification(notificationId, columnName, value);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Browser Notification updateBrowserNotification()", (Throwable)var6);
      }
   }

   public static void removeBrowserNotification(List<Long> notificationIds) {
      try {
         String tableName = "ADSBrowserNotification";

         for (Long Id : notificationIds) {
            Criteria criteria = new Criteria(Column.getColumn(tableName, "NOTIFICATION_ID"), Id, 0);
            Row row = DBUtil.getFirstRow(tableName, criteria);
            CommonUtil.getPersistence().delete(row);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Browser Notification updateBrowserNotification()", (Throwable)var6);
      }
   }

   public static JSONArray getAvailableNotifications(Long userId, String userTimeZone) {
      JSONArray availableNotifications = new JSONArray();

      try {
         List<Long> notificationIds = BrowserNotificationUtil.getAvailableNotificationIdList(userId);
         String tableName = "ADSBrowserNotification";

         for (Long Id : notificationIds) {
            Criteria criteria1 = new Criteria(Column.getColumn(tableName, "NOTIFICATION_ID"), Id, 0);
            Criteria criteria2 = new Criteria(Column.getColumn(tableName, "EXPIRY_DATE"), -1L, 0);
            criteria2 = criteria2.or(new Criteria(Column.getColumn(tableName, "EXPIRY_DATE"), TimeUtil.getcurrentTimeInMilliSec(), 5));
            Criteria c = DBUtil.andCriteria(criteria1, criteria2);
            Row row = DBUtil.getFirstRow(tableName, c);
            if (row != null) {
               JSONObject params = new JSONObject();

               for (String col : row.getColumns()) {
                  if (col.equalsIgnoreCase("ICON_ID")) {
                     String notificationIconURL = NotificationHandler.getNotificationIconURL((Long)row.get(col));
                     params.put("ICON_URL", notificationIconURL);
                  } else {
                     params.put(col, String.valueOf(row.get(col)));
                  }
               }

               Long typeId = Long.valueOf(params.optString("TYPE_ID"));
               String notificationStartTime = BrowserNotificationUtil.getNotificationStartTime(typeId);
               String notificationEndTime = BrowserNotificationUtil.getNotificationEndTime(typeId);
               if ((BrowserNotificationUtil.getShownCount(Id, userId) == 0L || BrowserNotificationUtil.isRepeatableEnabled(typeId))
                  && isNotificationTime(userTimeZone, notificationStartTime, notificationEndTime)) {
                  params.put("IS_SILENT", BrowserNotificationUtil.isNotificationSilent(typeId));
                  availableNotifications.put(params);
               }
            }
         }
      } catch (Exception var16) {
         logger.log(Level.INFO, "Exception in getAvailableNotifications() ", (Throwable)var16);
      }

      return availableNotifications;
   }

   public static boolean isNotificationTime(String userTimeZone, String notificationStartTime, String endnotificationEndTimeTime) {
      try {
         if (notificationStartTime != null && endnotificationEndTimeTime != null && userTimeZone != null) {
            String[] startTimearr = notificationStartTime.split(":");
            String[] endTimearr = endnotificationEndTimeTime.split(":");
            int startTimeHour = Integer.valueOf(!startTimearr[0].isEmpty() ? startTimearr[0] : "0");
            int startTimeMin = Integer.valueOf(startTimearr.length > 1 ? startTimearr[1] : "0");
            int startTimeSecond = Integer.valueOf(startTimearr.length > 2 ? startTimearr[2] : "0");
            int endTimeHour = Integer.valueOf(!endTimearr[0].isEmpty() ? endTimearr[0] : "0");
            int endTimeMin = Integer.valueOf(endTimearr.length > 1 ? endTimearr[1] : "0");
            int endTimeSecond = Integer.valueOf(endTimearr.length > 2 ? endTimearr[2] : "0");
            if (startTimeHour > 24 || startTimeMin > 60 || startTimeSecond > 60) {
               return true;
            } else if (endTimeHour <= 24 && endTimeMin <= 60 && endTimeSecond <= 60) {
               Calendar calendar = new GregorianCalendar();
               TimeZone timeZone = TimeZone.getTimeZone(URLDecoder.decode(userTimeZone, "UTF-8"));
               calendar.setTimeZone(timeZone);
               return TimeUtil.isGreaterThanLocalTime(calendar, startTimeHour, startTimeMin, startTimeMin)
                  && TimeUtil.isLesserThanLocalTime(calendar, endTimeHour, endTimeMin, endTimeSecond);
            } else {
               return true;
            }
         } else {
            return true;
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception occurred in isNotificationTime()", (Throwable)var13);
         return false;
      }
   }
}
