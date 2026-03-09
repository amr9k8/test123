package com.manageengine.ads.fw.instanotification;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.CreatorAPIHandler;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.iamapps.util.CountryUtil;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.sql.Connection;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class InstaNotificationHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static final String NOTIFY_TYPES_TABLE = "ADSNotificationTypes";
   JSONObject mailSettings = null;
   JSONArray availableList = new JSONArray();
   String productName = null;
   JSONObject locationDetails = new JSONObject();
   String language = "English";
   Locale locale = new Locale("en", "US");

   public InstaNotificationHandler() {
      try {
         this.mailSettings = MailHandler.getMailSettings();
         this.setProductParams();
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception in InstaNotificationHandler constructor ", (Throwable)var2);
      }
   }

   private void setProductParams() {
      this.productName = CommonUtil.getProductName();

      try {
         this.locale = ADSObjectBuilder.getInstance().getProductDataProviderImpl().getAdminLocale();
         this.language = this.locale.getDisplayLanguage(new Locale("en", "US"));
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in getting default admin Language  ", (Throwable)var4);
      }

      JSONObject retrievedDetail = CountryUtil.getLocationDetails();

      try {
         if (retrievedDetail.has("countryCode")) {
            this.locationDetails.put("countryCode", retrievedDetail.optString("countryCode", null));
         }

         if (retrievedDetail.has("countryName")) {
            this.locationDetails.put("countryName", retrievedDetail.optString("countryName", null));
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception in setProductParams  ", (Throwable)var3);
      }
   }

   public boolean isNotificationAvailable() {
      boolean isNotifyAvail = false;

      try {
         if (this.mailSettings != null && this.mailSettings.has("ADMIN_MAIL_ID")) {
            JSONObject productDetails = new JSONObject();
            productDetails.put("productName", this.productName);
            productDetails.put("language", this.language);
            productDetails.put("adminMail", this.mailSettings.optString("ADMIN_MAIL_ID", null));
            String criteria = InstaNotificationUtil.getCriteria(productDetails, this.locationDetails);
            this.availableList = CreatorAPIHandler.getAllData("INSTA_NOTIFICATION_LANGUAGE_FORM", "Notification_Detailed_Report", criteria);
            if (this.availableList.length() > 0) {
               isNotifyAvail = true;
            }
         } else {
            logger.log(Level.INFO, "Insta Notification failed because Admin Mail is not configured ");
         }
      } catch (Exception var4) {
         isNotifyAvail = false;
         logger.log(Level.INFO, "Exception in isNotificationAvailable ", (Throwable)var4);
      }

      return isNotifyAvail;
   }

   public void sendNotification() {
      String lastNotifyEvent = null;

      try {
         JSONObject eventNoificationMap = new JSONObject();
         JSONObject finalNotification = InstaNotificationUtil.notificationSegregation(this.productName, this.language, this.availableList, eventNoificationMap);
         JSONArray notifiedIndexes = new JSONArray();
         JSONArray instantIndexes = new JSONArray();
         DataObject dO = CommonUtil.getPersistence()
            .get(Arrays.asList("ADSNotificationDetails", "ADSProducts"), new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), this.productName, 0));
         JSONObject notifiedIDs = JSONUtil.getTableDataAsJSON(dO, "ADSNotificationDetails", "NOTIFICATION_INDEX");
         boolean isCombined = false;
         boolean hasInstant = finalNotification.has("INSTANT_NOTIFICATION");
         if (finalNotification.has("EVENT_NOTIFICATION")) {
            JSONObject eventObject = finalNotification.getJSONObject("EVENT_NOTIFICATION");
            isCombined = !eventObject.optString("MAPPING_IDS").equals("");
            String eventSubject = isCombined && !eventObject.optString("COMBINED_SUBJECT").equals("")
               ? eventObject.optString("COMBINED_SUBJECT", null)
               : eventObject.optString("MAIL_SUBJECT", null);
            String eventContent = isCombined ? eventObject.optString("COMBINED_MAIL_CONTENT", null) : eventObject.optString("MAIL_CONTENT", null);
            String notifiedIndex = eventObject.optString("NOTIFICATION_NAME.INDEX_NUMBER", null);
            logger.log(Level.INFO, "Event Notification");
            if ((isCombined || !hasInstant) && this.sendMail(eventSubject, eventContent)) {
               notifiedIndexes.put(notifiedIndex);
               lastNotifyEvent = eventObject.optString("NOTIFICATION_NAME.EVENT_NAME", null);
               if (isCombined) {
                  String[] mappedIDs = eventObject.optString("MAPPING_IDS").split("\\s*,\\s*");

                  for (String instantID : mappedIDs) {
                     if (notifiedIDs == null || !notifiedIDs.has(instantID)) {
                        notifiedIndexes.put(instantID);
                        instantIndexes.put(instantID);
                     }
                  }
               }
            }
         }

         if (hasInstant && !isCombined) {
            JSONObject finalInstantNotify = finalNotification.getJSONObject("INSTANT_NOTIFICATION");
            Iterator nameItr = finalInstantNotify.keys();
            Long latestInstant = 0L;
            String instaSubject = "";

            String instaContent;
            for (instaContent = ""; nameItr.hasNext(); logger.log(Level.INFO, "Instant Notification")) {
               JSONObject instantObject = finalInstantNotify.getJSONObject((String)nameItr.next());
               String instantIndex = instantObject.optString("NOTIFICATION_NAME.INDEX_NUMBER", null);
               if (Long.valueOf(instantIndex) > latestInstant) {
                  latestInstant = Long.valueOf(instantIndex);
                  instaSubject = instantObject.optString("MAIL_SUBJECT", null);
                  instaContent = instantObject.optString("MAIL_CONTENT", null);
               }
            }

            if (this.sendMail(instaSubject, instaContent)) {
               notifiedIndexes.put(latestInstant);
               instantIndexes.put(latestInstant);
            }
         }

         if (notifiedIndexes.length() > 0) {
            InstaNotificationUtil.updateNotifyCount(this.productName, notifiedIndexes);
         } else {
            logger.log(Level.INFO, "Available Notifications are already notified ");
         }

         InstaNotificationUtil.updateNotifyDetails(this.productName, eventNoificationMap.optJSONObject(lastNotifyEvent), instantIndexes);
      } catch (Exception var19) {
         logger.log(Level.INFO, "Exception in sendNotification ", (Throwable)var19);
      }
   }

   private boolean sendMail(String subject, String message) {
      boolean isSend = false;

      try {
         JSONObject settings = new JSONObject();
         settings.put("FROM_MAIL_ID", this.mailSettings.optString("FROM_MAIL_ID", null));
         settings.put("TO_ADDRESSES", this.mailSettings.optString("ADMIN_MAIL_ID", null));
         settings.put("SUBJECT", subject);
         settings.put("MESSAGE", message);
         settings.put("ENABLE_HTML_FORMAT", true);
         MailAction.sendMail(settings);
         isSend = true;
         logger.log(Level.INFO, "Mail sent to " + this.mailSettings.optString("ADMIN_MAIL_ID", null));
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in  sendMail ", (Throwable)var5);
      }

      return isSend;
   }

   public static JSONArray getAllNotificationTypes() {
      JSONArray allNotifyTypes = new JSONArray();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSNotificationTypes", "NOTIFICATION_TYPES_TABLE"));
         query.addJoin(
            new Join(
               Table.getTable("ADSNotificationTypes", "NOTIFICATION_TYPES_TABLE"),
               Table.getTable("ADSNotificationTypes", "NOTIFICATION_PARENT_TABLE"),
               new String[]{"PARENT_ID"},
               new String[]{"NOTIFICATION_ID"},
               1
            )
         );
         query.addSelectColumn(Column.getColumn("NOTIFICATION_TYPES_TABLE", "NOTIFICATION_ID"));
         query.addSelectColumn(Column.getColumn("NOTIFICATION_TYPES_TABLE", "DISPLAY_NAME"));
         query.addSelectColumn(Column.getColumn("NOTIFICATION_TYPES_TABLE", "NOTIFICATION_NAME"));
         query.addSelectColumn(Column.getColumn("NOTIFICATION_TYPES_TABLE", "IS_ENABLED"));
         query.addSelectColumn(Column.getColumn("NOTIFICATION_PARENT_TABLE", "NOTIFICATION_NAME", "NOTIFICATION_PARENT_NAME"));
         query.addSortColumn(new SortColumn(Column.getColumn("NOTIFICATION_TYPES_TABLE", "NOTIFICATION_ID"), true));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            JSONObject notifyObj = new JSONObject();
            Long notifyId = dataSet.getAsLong("NOTIFICATION_ID");
            notifyObj.put("ID", notifyId);
            notifyObj.put("DISPLAY_TEXT", dataSet.getAsString("DISPLAY_NAME"));
            notifyObj.put("NOTIFICATION_NAME", dataSet.getAsString("NOTIFICATION_NAME"));
            notifyObj.put("IS_ENABLED", dataSet.getAsBoolean("IS_ENABLED"));
            String parentNotification = dataSet.getAsString("NOTIFICATION_PARENT_NAME");
            if (parentNotification != null) {
               notifyObj.put("NOTIFICATION_PARENT_NAME", parentNotification);
            }

            allNotifyTypes.put(notifyObj);
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception in getAllNotificationTypes ", (Throwable)var11);
      } finally {
         DBUtil.safeClose(null, dataSet, null, null, connection);
      }

      return allNotifyTypes;
   }

   public static void updateNotificationTypeDetails(JSONObject updatedNotifyValues) {
      try {
         DataObject obj = CommonUtil.getPersistence().get("ADSNotificationTypes", (Criteria)null);
         if (!obj.isEmpty()) {
            Iterator notifyTypeItr = obj.getRows("ADSNotificationTypes");

            while (notifyTypeItr.hasNext()) {
               Row typeRow = (Row)notifyTypeItr.next();
               String notifyId = ((Long)typeRow.get("NOTIFICATION_ID")).toString();
               if (updatedNotifyValues.has(notifyId)) {
                  typeRow.set("IS_ENABLED", updatedNotifyValues.getBoolean(notifyId));
                  obj.updateRow(typeRow);
               }
            }

            CommonUtil.getPersistence().update(obj);
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in updateNotificationTypeDetails ", (Throwable)var5);
      }
   }
}
