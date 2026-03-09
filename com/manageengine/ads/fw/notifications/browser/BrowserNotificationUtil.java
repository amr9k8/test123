package com.manageengine.ads.fw.notifications.browser;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class BrowserNotificationUtil implements BrowserNotificationConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static Long getNotificationTypeId(long notificaitonId) {
      Long notificationTypeId = null;
      String tableName = "ADSBrowserNotification";

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "NOTIFICATION_ID"), notificaitonId, 0);
         notificationTypeId = (Long)DBUtil.getColumnValue(tableName, "TYPE_ID", c);
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in getNotificationTypeId() ", (Throwable)var5);
      }

      return notificationTypeId;
   }

   public static Long getNotificationTypeId(String notificationType) {
      Long notificationTypeId = null;
      String tableName = "ADSBrowserNotificationTypes";

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "NOTIFICATION_TYPE"), notificationType, 0);
         notificationTypeId = (Long)DBUtil.getColumnValue(tableName, "TYPE_ID", c);
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in getNotificationTypeId() ", (Throwable)var4);
      }

      return notificationTypeId;
   }

   public static boolean isAuditAvailable(long userId, long notificationId) {
      String tableName = "ADSBrowserNotificationAudit";

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "USER_ID"), userId, 0);
         c = c.and(new Criteria(Column.getColumn(tableName, "NOTIFICATION_ID"), notificationId, 0));
         DataObject dO = CommonUtil.getPersistence().get(tableName, c);
         if (!dO.isEmpty()) {
            return true;
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in isAuditAvailable() ", (Throwable)var7);
      }

      return false;
   }

   public static void updateBrowserNotificationAudit(long notificationId, long userId, String columnName, String value) {
      String tableName = "ADSBrowserNotificationAudit";

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "NOTIFICATION_ID"), notificationId, 0);
         c = c.and(new Criteria(Column.getColumn(tableName, "USER_ID"), userId, 0));
         DBUtil.updateColumn(tableName, c, columnName, value);
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception in updateBrowserNotificationAudit ", (Throwable)var8);
      }
   }

   public static void updateBrowserNotification(long notificationId, String columnName, String value) {
      String tableName = "ADSBrowserNotification";

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "NOTIFICATION_ID"), notificationId, 0);
         DBUtil.updateColumn(tableName, c, columnName, value);
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception in updateBrowserNotification() ", (Throwable)var6);
      }
   }

   public static JSONObject getBrowserNotificationTypeDetails(long typeId) {
      JSONObject browserNotificationTypeDetails = new JSONObject();
      String tableName = "ADSBrowserNotificationTypes";

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "TYPE_ID"), typeId, 0);
         Row row = DBUtil.getFirstRow(tableName, c);
         if (row != null) {
            for (String col : row.getColumns()) {
               browserNotificationTypeDetails.put(col, row.get(col));
            }
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "Exception in getBrowserNotificationTypeDetails()", (Throwable)var9);
      }

      return browserNotificationTypeDetails;
   }

   public static Long getNextAvailableTime(long notificationId, long userId) {
      Long nextAvailableTime = null;
      String tableName = "ADSBrowserNotificationAudit";

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "USER_ID"), userId, 0);
         c = c.and(new Criteria(Column.getColumn(tableName, "NOTIFICATION_ID"), notificationId, 0));
         nextAvailableTime = (Long)DBUtil.getColumnValue(tableName, "AVAILABLE_TIME", c);
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in getNextAvailableTime() ", (Throwable)var7);
      }

      return nextAvailableTime;
   }

   public static boolean isNotificationSilent(Long notificationTypeId) {
      boolean isSilent = false;
      String tableName = "ADSBrowserNotificationTypes";

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "TYPE_ID"), notificationTypeId, 0);
         isSilent = (Boolean)DBUtil.getColumnValue(tableName, "IS_SILENT", c);
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in isNotificationSilent() ", (Throwable)var4);
      }

      return isSilent;
   }

   public static String getBrowserNotificationCenterName(Long notificationTypeId) {
      String notificationCenterName = null;
      String tableName = "ADSBrowserNotificationCenter";

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "NOTIFICATION_ID"), notificationTypeId, 0);
         notificationCenterName = (String)DBUtil.getColumnValue(tableName, "NOTIFICATION_NAME", c);
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in getBrowserNotificationCenterName() ", (Throwable)var4);
      }

      return notificationCenterName;
   }

   public static Long getBrowserNotificationCenterId(String notificationName) {
      Long notificationCenterId = null;
      String tableName = "ADSBrowserNotificationCenter";

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "NOTIFICATION_NAME"), notificationName, 0);
         notificationCenterId = (Long)DBUtil.getColumnValue(tableName, "NOTIFICATION_ID", c);
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in getBrowserNotificationCenterId() ", (Throwable)var4);
      }

      return notificationCenterId;
   }

   public static Long getShownCount(long notificationId, long userId) {
      Long shownCount = null;
      String tableName = "ADSBrowserNotificationAudit";

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "USER_ID"), userId, 0);
         c = c.and(new Criteria(Column.getColumn(tableName, "NOTIFICATION_ID"), notificationId, 0));
         shownCount = (Long)DBUtil.getColumnValue(tableName, "SHOWN_COUNT", c);
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in getShownCount() ", (Throwable)var7);
      }

      return shownCount;
   }

   public static String getNotificationStartTime(Long notificationTypeId) {
      String tableName = "ADSBrowserNotificationTypes";
      String startTime = null;

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "TYPE_ID"), notificationTypeId, 0);
         startTime = (String)DBUtil.getColumnValue(tableName, "NOTIFICATION_START_TIME", c);
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in getNotificationStartTime() ", (Throwable)var4);
      }

      return startTime;
   }

   public static String getNotificationEndTime(Long notificationTypeId) {
      String tableName = "ADSBrowserNotificationTypes";
      String endTime = null;

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "TYPE_ID"), notificationTypeId, 0);
         endTime = (String)DBUtil.getColumnValue(tableName, "NOTIFICATION_END_TIME", c);
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in getNotificationEndTime() ", (Throwable)var4);
      }

      return endTime;
   }

   public static Long getNotificationId(String notificationName) {
      Long notificationId = null;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSBrowserNotificationCenter", "NOTIFICATION_NAME"), notificationName, 0);
         notificationId = (Long)DBUtil.getColumnValue("ADSBrowserNotificationCenter", "NOTIFICATION_ID", c);
      } catch (Exception var3) {
         logger.log(Level.INFO, "Error occurred while getting Notification ID", (Throwable)var3);
      }

      return notificationId;
   }

   public static HashMap<Long, JSONObject> getBrowserNotificationExtraParams() {
      HashMap<Long, JSONObject> extraParams = new HashMap<>();
      String tableName = "ADSBrowserNotification";

      try {
         Iterator it = DBUtil.getRows(tableName, (Criteria)null);

         while (it != null && it.hasNext()) {
            new JSONObject();
            Row row = (Row)it.next();
            String extraParam = (String)row.get("EXTRA_PARAMS");
            if (extraParam != null) {
               extraParams.put((Long)row.get("NOTIFICATION_ID"), new JSONObject(extraParam));
            }
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception in getBrowserNotificationExtraParams()", (Throwable)var6);
      }

      return extraParams;
   }

   public static JSONObject getBrowserNotificationExtraParams(long notificationId) {
      JSONObject extraParams = new JSONObject();
      String tableName = "ADSBrowserNotification";

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "NOTIFICATION_ID"), notificationId, 0);
         String extraParamsStr = (String)DBUtil.getColumnValue(tableName, "EXTRA_PARAMS", c);
         if (extraParamsStr != null) {
            extraParams = new JSONObject(extraParamsStr);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception in getBrowserNotificationExtraParams()", (Throwable)var6);
      }

      return extraParams;
   }

   public static JSONObject getBrowserNotificationDetails(long notificationId) {
      JSONObject params = new JSONObject();
      String tableName = "ADSBrowserNotification";

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "NOTIFICATION_ID"), notificationId, 0);
         Row row = DBUtil.getFirstRow(tableName, c);
         if (row != null) {
            for (String col : row.getColumns()) {
               params.put(col, row.get(col));
            }
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "Exception in getBrowserNotificationDetails()", (Throwable)var9);
      }

      return params;
   }

   public static JSONArray getBrowserNotificationIds(JSONArray roleList, Long userId) {
      JSONArray roleIds = new JSONArray();

      try {
         String tableName = "ADSBrowserNotification";
         Criteria c = null;

         for (int i = 0; i < roleList.length(); i++) {
            String role = (String)roleList.get(i);
            if (c == null) {
               c = new Criteria(Column.getColumn(tableName, "USER_ROLE"), roleList.get(i), 0);
               c = c.or(new Criteria(Column.getColumn(tableName, "USER_ROLE"), "ALL", 0));
               c = c.or(new Criteria(Column.getColumn(tableName, "USER_ID"), userId, 0));
            } else {
               c = c.or(new Criteria(Column.getColumn(tableName, "USER_ROLE"), roleList.get(i), 0));
            }
         }

         Iterator it = DBUtil.getRows(tableName, c);

         while (it != null && it.hasNext()) {
            Row row = (Row)it.next();
            roleIds.put((Long)row.get("NOTIFICATION_ID"));
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in getBrowserNotificationIds()", (Throwable)var7);
      }

      return roleIds;
   }

   public static List getAvailableNotificationIdList(Long userId) {
      List<Long> notificationIds = new ArrayList<>();
      String tableName = "ADSBrowserNotificationAudit";

      try {
         Criteria c1 = new Criteria(Column.getColumn(tableName, "IS_SHOWN"), false, 0);
         c1 = c1.and(new Criteria(Column.getColumn(tableName, "USER_ID"), userId, 0));
         c1 = c1.and(new Criteria(Column.getColumn(tableName, "AVAILABLE_TIME"), TimeUtil.getcurrentTimeInMilliSec(), 6));
         Criteria c2 = new Criteria(Column.getColumn(tableName, "IS_SHOWN"), true, 0);
         c2 = c2.and(new Criteria(Column.getColumn(tableName, "IS_CLICKED"), false, 0));
         c2 = c2.and(new Criteria(Column.getColumn(tableName, "USER_ID"), userId, 0));
         c2 = c2.and(new Criteria(Column.getColumn(tableName, "AVAILABLE_TIME"), TimeUtil.getcurrentTimeInMilliSec(), 6));
         Criteria criteria = DBUtil.orCriteria(c1, c2);
         Iterator it = DBUtil.getRows(tableName, criteria);

         while (it != null && it.hasNext()) {
            Row row = (Row)it.next();
            notificationIds.add((Long)row.get("NOTIFICATION_ID"));
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception in getAvailableNotificationIdList() ", (Throwable)var8);
      }

      return notificationIds;
   }

   public static List getBrowserNotificationIds(String notificationName, Long userId) {
      List<Long> notificationIds = new ArrayList<>();

      try {
         String tableName = "ADSBrowserNotification";
         Criteria c = new Criteria(Column.getColumn(tableName, "NOTIFICATION_CENTER_ID"), getBrowserNotificationCenterId(notificationName), 0);
         c = c.and(new Criteria(Column.getColumn(tableName, "USER_ID"), userId, 0));
         Iterator it = DBUtil.getRows(tableName, c);

         while (it != null && it.hasNext()) {
            Row row = (Row)it.next();
            notificationIds.add((Long)row.get("NOTIFICATION_ID"));
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in getBrowserNotificationIds()", (Throwable)var7);
      }

      return notificationIds;
   }

   public static boolean isRepeatableEnabled(Long notificationTypeId) {
      String tableName = "ADSBrowserNotificationTypes";
      boolean isEnable = false;

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "TYPE_ID"), notificationTypeId, 0);
         isEnable = (Boolean)DBUtil.getColumnValue(tableName, "IS_REPEATABLE", c);
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in isRepeatableEnabled() ", (Throwable)var4);
      }

      return isEnable;
   }

   public static boolean isNotificationEnabled(Long notificationCenterId) {
      String tableName = "ADSBrowserNotificationCenter";
      boolean isEnable = false;

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, "NOTIFICATION_ID"), notificationCenterId, 0);
         isEnable = (Boolean)DBUtil.getColumnValue(tableName, "IS_ENABLED", c);
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in isNotificationEnabled() ", (Throwable)var4);
      }

      return isEnable;
   }
}
