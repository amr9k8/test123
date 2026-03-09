package com.manageengine.ads.fw.common.notifications;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class NotificationHandler implements NotificationConstants {
   private static final Logger LOGGER = Logger.getLogger(NotificationHandler.class.getName());
   private static JSONObject instanceObjects = new JSONObject();

   public static JSONArray getAllNotifications(Long userId) {
      long[] id = getAuthorizedNotifications(userId);
      if (id.length == 0) {
         return new JSONArray();
      } else {
         Criteria c = new Criteria(Column.getColumn("ADSNotificationCenter", "NOTIFICATION_ID"), id, 8);
         return getNotification(c, userId);
      }
   }

   public static long[] getAuthorizedNotifications(Long userId) {
      long[] authorizedNotifications = null;

      try {
         JSONArray role = ObjectFactory.getInstance().getRoleAdapter().getDelegatedRoles(userId);
         Long[] roleId = new Long[role.length()];

         for (int i = 0; i < role.length(); i++) {
            roleId[i] = role.getLong(i);
         }

         ArrayList<Long> enabledNotifications = new ArrayList<>();
         ArrayList<Long> disabledNotifications = new ArrayList<>();
         Persistence persistence = ObjectFactory.getInstance().getDBAdapter().getPersistenceObject();
         if (!persistence.get("ADSRoleVsNotification", (Criteria)null).isEmpty()) {
            Criteria roleMappingCriteria = new Criteria(Column.getColumn("ADSRoleVsNotification", "ROLE_ID"), roleId, 8);
            DataObject roleDO = ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().get("ADSRoleVsNotification", roleMappingCriteria);
            if (!roleDO.isEmpty()) {
               addNotificationToLists(roleDO.getRows("ADSRoleVsNotification"), enabledNotifications, disabledNotifications);
            }
         } else if (!persistence.get("ADSRoles", (Criteria)null).isEmpty()) {
            DataObject actionsDo = persistence.get("ADSRoleVsActions", new Criteria(Column.getColumn("ADSRoleVsActions", "ROLE_ID"), roleId, 8));
            if (!actionsDo.isEmpty()) {
               Iterator<?> actionsItr = actionsDo.getRows("ADSRoleVsActions");
               Set<Long> actions = new HashSet<>();

               while (actionsItr.hasNext()) {
                  Row action = (Row)actionsItr.next();
                  actions.add((Long)action.get("ACTION_ID"));
               }

               DataObject actionMapDo = persistence.get(
                  "ADSActionVsNotification", new Criteria(Column.getColumn("ADSActionVsNotification", "ACTION_ID"), actions.toArray(), 8)
               );
               if (!actionMapDo.isEmpty()) {
                  addNotificationToLists(actionMapDo.getRows("ADSActionVsNotification"), enabledNotifications, disabledNotifications);
               }
            }

            Criteria userRoleMappingCriteria = new Criteria(Column.getColumn("ADSUserRoleVsNotification", "ROLE_ID"), roleId, 8);
            DataObject userRoleDO = persistence.get("ADSUserRoleVsNotification", userRoleMappingCriteria);
            if (!userRoleDO.isEmpty()) {
               addNotificationToLists(userRoleDO.getRows("ADSUserRoleVsNotification"), enabledNotifications, disabledNotifications);
            }
         }

         Criteria userMappingCriteria = new Criteria(Column.getColumn("ADSUserVsNotification", "USER_ID"), userId, 0);
         DataObject userDO = persistence.get("ADSUserVsNotification", userMappingCriteria);
         Criteria globalNotificationCriteria = new Criteria(Column.getColumn("ADSNotificationCenter", "TYPE"), 1, 0);
         DataObject globalNotificationDO = persistence.get("ADSNotificationCenter", globalNotificationCriteria);
         if (!globalNotificationDO.isEmpty()) {
            addNotificationToLists(globalNotificationDO.getRows("ADSNotificationCenter"), enabledNotifications, disabledNotifications);
         }

         if (!userDO.isEmpty()) {
            addNotificationToLists(userDO.getRows("ADSUserVsNotification"), enabledNotifications, disabledNotifications);
         }

         enabledNotifications.removeAll(disabledNotifications);
         authorizedNotifications = new long[enabledNotifications.size()];
         int i = 0;

         for (Long l : enabledNotifications) {
            authorizedNotifications[i++] = l;
         }

         return authorizedNotifications;
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception in getting Notification IDs", (Throwable)var14);
         return authorizedNotifications;
      }
   }

   private static void addNotificationToLists(Iterator it, ArrayList<Long> enabledNotifications, ArrayList<Long> disabledNotifications) {
      while (it.hasNext()) {
         Row row = (Row)it.next();
         Long notificationId = (Long)row.get("NOTIFICATION_ID");
         if ((Boolean)row.get("IS_ENABLED")) {
            if (!enabledNotifications.contains(notificationId)) {
               enabledNotifications.add(notificationId);
            }
         } else if (!disabledNotifications.contains(notificationId)) {
            disabledNotifications.add(notificationId);
         }
      }
   }

   public static JSONArray getNotification(Criteria c, Long userId) {
      JSONArray notificationsList = new JSONArray();
      ArrayList<Object> list = new ArrayList<>();

      try {
         DataObject notificationDO = ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().get("ADSNotificationCenter", c);
         if (notificationDO.isEmpty()) {
            return notificationsList;
         }

         Iterator<?> it = notificationDO.getRows("ADSNotificationCenter");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            Long notifId = (Long)r.get("NOTIFICATION_ID");

            try {
               Class<?> implClass = Class.forName((String)r.get("IMPL_CLASS"));
               if (isNotificationAvailable(notifId, userId)) {
                  Object returnObj = executeMethod(implClass, "getNotification", userId);
                  list.add(returnObj);
               }
            } catch (ClassNotFoundException var12) {
               LOGGER.log(Level.WARNING, "Error getting notification impl class", (Throwable)var12);
            }
         }

         for (Object obj : list) {
            try {
               JSONArray jsonArray = (JSONArray)obj;
               if (jsonArray != null && jsonArray.length() != 0) {
                  for (int i = 0; i < jsonArray.length(); i++) {
                     notificationsList.put(jsonArray.get(i));
                  }
               }
            } catch (Exception var13) {
               LOGGER.log(Level.SEVERE, "Error getting notification", (Throwable)var13);
            }
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Error getting notification", (Throwable)var14);
      }

      return notificationsList;
   }

   public static Boolean isNotificationAvailable(Long notifId, Long userId) {
      Boolean isNotificationAvailable = false;

      try {
         Object returnObj = executeMethod(getClassName(notifId), "isNotificationAvailable", userId);
         if (returnObj != null) {
            isNotificationAvailable = (Boolean)returnObj;
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error checking notification", (Throwable)var4);
      }

      return isNotificationAvailable;
   }

   public static Object executeMethod(Class<?> implClass, String mTCall, Object params) {
      try {
         return ObjectFactory.getInstance().getNotificationAdapter().executeMethod(implClass, mTCall, params);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error executing method", (Throwable)var4);
         return null;
      }
   }

   public static Class<?> getClassName(Long notificationId) {
      Class<?> className = null;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSNotificationCenter", "NOTIFICATION_ID"), notificationId, 0);
         DataObject dataObject = ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().get("ADSNotificationCenter", c);
         if (!dataObject.isEmpty()) {
            Row r = dataObject.getFirstRow("ADSNotificationCenter");
            className = Class.forName((String)r.get("IMPL_CLASS"));
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error getting class name", (Throwable)var5);
      }

      return className;
   }

   public static JSONObject executeAction(JSONObject params) {
      JSONObject status = new JSONObject();

      try {
         Long notificationId = getNotificationId(params.optString("NOTIFICATION_NAME", null));
         return (JSONObject)executeMethod(getClassName(notificationId), "notificationAction", params);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error executing notification action", (Throwable)var3);
         return status;
      }
   }

   public static Long getNotificationId(String notificationName) {
      Long notificationId = null;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSNotificationCenter", "NOTIFICATION_NAME"), notificationName, 0);
         DataObject dataObject = ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().get("ADSNotificationCenter", c);
         if (!dataObject.isEmpty()) {
            Row r = dataObject.getFirstRow("ADSNotificationCenter");
            notificationId = (Long)r.get("NOTIFICATION_ID");
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error occurred while getting notification id", (Throwable)var5);
      }

      return notificationId;
   }
}
