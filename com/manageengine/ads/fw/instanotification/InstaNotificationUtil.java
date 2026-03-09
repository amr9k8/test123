package com.manageengine.ads.fw.instanotification;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.CreatorAPIHandler;
import com.manageengine.ads.fw.iamapps.util.CountryUtil;
import com.manageengine.ads.fw.onpremise.scheduler.util.SchedulerUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.CreatorCriteriaUtil;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class InstaNotificationUtil {
   private static Logger logger = Logger.getLogger("ADSLogger");
   public static final String NOTIFY_DETAILS_TABLE = "ADSNotificationDetails";
   private static final String NOTIFY_TYPES_TABLE = "ADSNotificationTypes";
   public static final String ADS_PRODUCT_TABLE = "ADSProducts";
   public static final String ADS_PRODUCT_NAME = "PRODUCT_NAME";
   public static final String EVENT_NOTIFICATION = "EVENT_NOTIFICATION";
   public static final String INSTANT_NOTIFICATION = "INSTANT_NOTIFICATION";
   public static final String CREATOR_EVENT_NOTIFICATION = "Event Notification";
   public static final String CREATOR_INSTANT_NOTIFICATION = "Instant Notification";
   private static final String DEFAULT_LANGUAGE = "English";
   private static final String DEFAULT_ALL_PRODUCTS = "All";
   private static final String DEFAULT_ALL_COUNTRIES = "ALL";
   public static final String SCHEDULE_NAME = "InstaNotification";
   public static final String DISABLE_INSTA_NOTIFY_TYPE = "DISABLE_INSTA_NOTIFY_TYPE";

   private static String getNotificationCriteria(String countryCode) {
      String eventCriteria = "";
      String instantCriteria = "";

      try {
         JSONArray allNotifyTypes = InstaNotificationHandler.getAllNotificationTypes();

         for (int i = 0; i < allNotifyTypes.length(); i++) {
            JSONObject notifyObj = allNotifyTypes.getJSONObject(i);
            if (notifyObj.has("NOTIFICATION_PARENT_NAME") && notifyObj.getBoolean("IS_ENABLED")) {
               String typeName = notifyObj.optString("NOTIFICATION_NAME", null);
               String parentNotification = notifyObj.optString("NOTIFICATION_PARENT_NAME", null);
               if ("Instant Notification".equalsIgnoreCase(parentNotification)) {
                  if ("".equals(instantCriteria)) {
                     instantCriteria = instantCriteria
                        + "((NOTIFICATION_NAME.NOTIFICATION_TYPE ==\""
                        + "Instant Notification"
                        + "\") && ((NOTIFICATION_NAME.NOTIFICATION_SUB_TYPE == \""
                        + typeName
                        + "\")";
                  } else {
                     instantCriteria = instantCriteria + "|| (NOTIFICATION_NAME.NOTIFICATION_SUB_TYPE == \"" + typeName + "\")";
                  }
               } else if ("".equals(eventCriteria)) {
                  eventCriteria = eventCriteria
                     + "((NOTIFICATION_NAME.NOTIFICATION_TYPE ==\""
                     + "Event Notification"
                     + "\") && ((NOTIFICATION_NAME.NOTIFICATION_SUB_TYPE == \""
                     + typeName
                     + "\")";
               } else {
                  eventCriteria = eventCriteria + "|| (NOTIFICATION_NAME.NOTIFICATION_SUB_TYPE == \"" + typeName + "\")";
               }
            }
         }

         String countryCriteria = CreatorCriteriaUtil.getCountriesCriteria("NOTIFICATION_NAME.INCLUDED_COUNTRIES", "NOTIFICATION_NAME.EXCLUDED_COUNTRIES");
         if (!"".equals(eventCriteria)) {
            SimpleDateFormat dateFormat = new SimpleDateFormat("dd-MMM-yyyy");
            String currentDate = dateFormat.format(new Date());
            String dateCrit = "(NOTIFICATION_NAME.NOTIFICATION_START_DATE <=\""
               + currentDate
               + "\" && NOTIFICATION_NAME.NOTIFICATION_END_DATE>=\""
               + currentDate
               + "\" && NOTIFICATION_NAME.EVENT_DATE>=\""
               + currentDate
               + "\" )";
            String locationCrit = "(NOTIFICATION_NAME.REGIONAL_COUNTRY_VALUES==\"ALL\" "
               + ("".equals(countryCode) ? ")" : "||NOTIFICATION_NAME.REGIONAL_COUNTRY_VALUES.contains(\"" + countryCode + "\"))");
            eventCriteria = eventCriteria + ") && " + dateCrit + " && " + locationCrit + " )";
            instantCriteria = instantCriteria.length() > 0
               ? "( " + instantCriteria + " && " + countryCriteria + ")) || " + eventCriteria + " )"
               : eventCriteria;
         } else if (!"".equals(instantCriteria)) {
            instantCriteria = instantCriteria + " && " + countryCriteria + ") )";
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "Exception in getNotificationCriteria ", (Throwable)var9);
      }

      return instantCriteria;
   }

   public static String getCriteria(JSONObject productDetails, JSONObject locationDetails) {
      String criteria = null;

      try {
         SimpleDateFormat dateFormat = new SimpleDateFormat("dd-MMM-yyyy");
         String currentDate = dateFormat.format(new Date());
         String countryCode = locationDetails.optString("countryCode", "");
         String productCrit = "( NOTIFICATION_NAME.PRODUCT_NAME==\""
            + productDetails.optString("productName", null)
            + "\" || NOTIFICATION_NAME.PRODUCT_NAME==\""
            + "All"
            + "\" )";
         String langCrit = "(LANGUAGE==\"" + productDetails.optString("language", null) + "\" || LANGUAGE==\"" + "English" + "\")";
         String notifyCriteria = getNotificationCriteria(countryCode);
         String userCriteria = CreatorCriteriaUtil.getRegisterUserCriteria("NOTIFICATION_NAME.REGISTERED_USERS", true);
         criteria = "(" + productCrit + " && " + notifyCriteria + " && " + langCrit + " && " + userCriteria + " )";
         logger.log(Level.FINE, "Notification Criteria :" + criteria);
      } catch (Exception var10) {
         logger.log(Level.INFO, "Exception in InstaNotificationUtil.getCriteria() ", (Throwable)var10);
      }

      return criteria;
   }

   public static JSONObject notificationSegregation(String productName, String language, JSONArray availableList, JSONObject eventNoificationMap) {
      JSONObject finalNotification = new JSONObject();

      try {
         Date nearestEventDate = null;
         long highestPriority = 0L;
         String priorityNotifyNme = null;
         DataObject dob = CommonUtil.getPersistence()
            .get(Arrays.asList("ADSNotificationDetails", "ADSProducts"), new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0));
         Iterator iterator = dob.getRows("ADSNotificationDetails");
         ArrayList<String> notifiedEventList = new ArrayList<>();
         ArrayList<String> notifiedInstantList = new ArrayList<>();

         while (iterator.hasNext()) {
            Row notifyRow = (Row)iterator.next();
            String notifyType = (String)notifyRow.get("NOTIFICATION_TYPE");
            if ("INSTANT_NOTIFICATION".equalsIgnoreCase(notifyType)) {
               notifiedInstantList.add((String)notifyRow.get("NOTIFICATION_INDEX"));
            } else {
               notifiedEventList.add((String)notifyRow.get("NOTIFICATION_INDEX"));
            }
         }

         JSONObject eventNotificationList = new JSONObject();
         JSONObject instantNotificationList = new JSONObject();

         for (int i = 0; i < availableList.length(); i++) {
            JSONObject notifyObject = availableList.getJSONObject(i);
            String notifyName = notifyObject.optString("NOTIFICATION_NAME", null);
            String notifyType = notifyObject.optString("NOTIFICATION_NAME.NOTIFICATION_TYPE", null);
            Long indexNumber = notifyObject.getLong("NOTIFICATION_NAME.INDEX_NUMBER");
            String indexStr = indexNumber.toString();
            boolean notifyCountAvail = true;
            if (CreatorCriteriaUtil.isLicensedUser()) {
               long customerLimit = notifyObject.getLong("NOTIFICATION_NAME.CUSTOMER_NOTIFY_LIMIT");
               long customerCount = notifyObject.getLong("NOTIFICATION_NAME.CUSTOMER_NOTIFY_COUNT");
               notifyCountAvail = customerLimit == 0L || customerLimit > customerCount;
            } else {
               long leadLimit = notifyObject.getLong("NOTIFICATION_NAME.LEAD_NOTIFY_LIMIT");
               long leadCount = notifyObject.getLong("NOTIFICATION_NAME.LEAD_NOTIFY_COUNT");
               notifyCountAvail = leadLimit == 0L || leadLimit > leadCount;
            }

            if (notifyCountAvail) {
               if ("Event Notification".equalsIgnoreCase(notifyType) && !notifiedEventList.contains(indexStr)) {
                  String eventName = notifyObject.optString("NOTIFICATION_NAME.EVENT_NAME", null);
                  if (eventNotificationList.has(notifyName)) {
                     JSONObject obj = eventNotificationList.getJSONObject(notifyName);
                     if ("English".equals(obj.optString("LANGUAGE", null))) {
                        eventNotificationList.put(notifyName, notifyObject);
                     }
                  } else {
                     eventNotificationList.put(notifyName, notifyObject);
                  }

                  JSONObject eventNotifyList;
                  if (eventNoificationMap.has(eventName)) {
                     eventNotifyList = eventNoificationMap.getJSONObject(eventName);
                  } else {
                     eventNotifyList = new JSONObject();
                  }

                  JSONObject eventNotify = new JSONObject();
                  eventNotify.put("notifyName", notifyName);
                  eventNotify.put("eventName", eventName);
                  eventNotify.put("EventDate", notifyObject.optString("NOTIFICATION_NAME.EVENT_DATE", null));
                  eventNotifyList.put(indexStr, eventNotify);
                  eventNoificationMap.put(eventName, eventNotifyList);
                  long priority = notifyObject.getLong("NOTIFICATION_NAME.EVENT_PRIORITY");
                  SimpleDateFormat dateFormat = new SimpleDateFormat("dd-MMM-yyyy");
                  Date eventDate = dateFormat.parse(notifyObject.optString("NOTIFICATION_NAME.EVENT_DATE", null));
                  if (priorityNotifyNme == null || highestPriority < priority || highestPriority == priority && eventDate.compareTo(nearestEventDate) < 0) {
                     highestPriority = priority;
                     nearestEventDate = eventDate;
                     priorityNotifyNme = notifyName;
                  }
               } else if ("Instant Notification".equalsIgnoreCase(notifyType) && !notifiedInstantList.contains(indexStr)) {
                  if (instantNotificationList.has(notifyName)) {
                     JSONObject obj = instantNotificationList.getJSONObject(notifyName);
                     if ("English".equals(obj.optString("LANGUAGE", null))) {
                        instantNotificationList.put(notifyName, notifyObject);
                     }
                  } else {
                     instantNotificationList.put(notifyName, notifyObject);
                  }
               }
            }
         }

         if (priorityNotifyNme != null) {
            finalNotification.put("EVENT_NOTIFICATION", eventNotificationList.getJSONObject(priorityNotifyNme));
         }

         if (instantNotificationList.length() > 0) {
            finalNotification.put("INSTANT_NOTIFICATION", instantNotificationList);
         }
      } catch (Exception var29) {
         logger.log(Level.INFO, "Exception in notificationSegregation  ", (Throwable)var29);
      }

      return finalNotification;
   }

   public static void updateNotifyDetails(String productName, JSONObject notifiedEvents, JSONArray instantIndexes) {
      try {
         DataObject dob = CommonUtil.getPersistence()
            .get(Arrays.asList("ADSNotificationDetails", "ADSProducts"), new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0));
         new Criteria(Column.getColumn("ADSNotificationDetails", "NOTIFICATION_TYPE"), "INSTANT_NOTIFICATION", 0);
         Criteria eventCrit = new Criteria(Column.getColumn("ADSNotificationDetails", "NOTIFICATION_TYPE"), "EVENT_NOTIFICATION", 0);
         long productId = CommonUtil.getProductId();
         ArrayList expiredEvents = new ArrayList();
         Iterator evNy = dob.getRows("ADSNotificationDetails", eventCrit);

         while (evNy.hasNext()) {
            Row eventNotify = (Row)evNy.next();
            SimpleDateFormat dateFormat = new SimpleDateFormat("dd-MMM-yyyy");
            Date eventExpiryDate = dateFormat.parse((String)eventNotify.get("EVENT_DATE"));
            Date currentDate = dateFormat.parse(dateFormat.format(new Date()));
            if (eventExpiryDate.compareTo(currentDate) < 0) {
               expiredEvents.add(eventNotify);
            }
         }

         for (int i = 0; i < expiredEvents.size(); i++) {
            dob.deleteRow((Row)expiredEvents.get(i));
         }

         if (notifiedEvents != null) {
            evNy = notifiedEvents.keys();

            while (evNy.hasNext()) {
               String indexNumber = (String)evNy.next();
               JSONObject notifyObj = notifiedEvents.getJSONObject(indexNumber);
               Row r = new Row("ADSNotificationDetails");
               r.set("PRODUCT_ID", productId);
               r.set("NOTIFICATION_INDEX", indexNumber);
               r.set("NOTIFICATION_TYPE", "EVENT_NOTIFICATION");
               r.set("EVENT_DATE", notifyObj.optString("EventDate", null));
               dob.addRow(r);
            }
         }

         if (instantIndexes.length() > 0) {
            for (int i = 0; i < instantIndexes.length(); i++) {
               String instantIndex = instantIndexes.optString(i, null);
               Row r = new Row("ADSNotificationDetails");
               r.set("PRODUCT_ID", productId);
               r.set("NOTIFICATION_INDEX", instantIndex);
               r.set("NOTIFICATION_TYPE", "INSTANT_NOTIFICATION");
               dob.addRow(r);
            }
         }

         CommonUtil.getPersistence().update(dob);
      } catch (Exception var14) {
         logger.log(Level.INFO, "Exception in updateNotifyDetails ", (Throwable)var14);
      }
   }

   public static void updateNotifyCount(String productName, JSONArray notifyIDs) {
      try {
         String criteria = "(";

         for (int i = 0; i < notifyIDs.length(); i++) {
            if (i != 0) {
               criteria = criteria + "||";
            }

            criteria = criteria + "INDEX_NUMBER==\"" + notifyIDs.optString(i, null) + "\"";
         }

         criteria = criteria + ")";
         JSONObject params = new JSONObject();
         if (CreatorCriteriaUtil.isLicensedUser()) {
            params.put("CUSTOMER_NOTIFY_COUNT", -1);
         } else {
            params.put("LEAD_NOTIFY_COUNT", -1);
         }

         CreatorAPIHandler.updateData("INSTA_NOTIFICATION_CREATE_NOTIFICATION_FORM", "Notification_Report", params, criteria);
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in updateNotifyCount ", (Throwable)var4);
      }
   }

   public static void disableNotifications(String type) {
      try {
         JSONArray allNotifyTypes = InstaNotificationHandler.getAllNotificationTypes();
         JSONObject disabledStatus = new JSONObject();

         for (int i = 0; i < allNotifyTypes.length(); i++) {
            JSONObject notifyObj = allNotifyTypes.getJSONObject(i);
            if (notifyObj.has("NOTIFICATION_PARENT_NAME") && (type == null || notifyObj.optString("NOTIFICATION_PARENT_NAME").equalsIgnoreCase(type))) {
               disabledStatus.put(notifyObj.optString("ID"), Boolean.FALSE);
            }
         }

         InstaNotificationHandler.updateNotificationTypeDetails(disabledStatus);
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception while disabling insta notifications", (Throwable)var5);
      }
   }

   public static void setNotficationScheduleState() {
      try {
         if (CountryUtil.isExcludedCountry()) {
            String scheduleName = CommonUtil.getProductParamValue("INSTA_NOTIFICATION_SCHEDULER_NAME");
            scheduleName = scheduleName != null ? scheduleName : "InstaNotification";
            logger.log(Level.INFO, "Disabling Event and Product Notifications");
            String definedState = CommonUtil.getProductParamValue("DISABLE_INSTA_NOTIFY_TYPE");
            if (definedState == null) {
               SchedulerUtil.setTaskInputAdminStatus(scheduleName, 4);
            } else if (definedState.equalsIgnoreCase("EVENT")) {
               disableNotifications("Event Notification");
            } else if (definedState.equalsIgnoreCase("INSTANT")) {
               disableNotifications("Instant Notification");
            }
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception while modifying instanotification scheduler: ", (Throwable)var2);
      }
   }
}
