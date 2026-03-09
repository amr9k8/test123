package com.manageengine.adssp.server.api.meonefw.notifications;

import com.manageengine.ads.fw.common.notifications.NotificationConstants;
import com.manageengine.ads.fw.common.notifications.NotificationInterface;
import com.manageengine.ads.fw.common.notifications.NotificationConstants.Icon;
import com.manageengine.ads.fw.notifications.NotificationHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.security.SecurityAlertDataHandlerImpl;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class CustomerContactCollectionNotifier implements NotificationInterface, NotificationConstants {
   private static String notificationName = "CUSTOMER_CONTACT_COLLECTION";
   private static final String CUSTOMER_CONTACT_COLLECTION = "0";
   private static String notificationMessage = "adssp.configuration.sc.product_security.customer_contact_collection.reverify_notification";
   private static String notificationAction = "openContactCollectionPopup";
   private static String notificationActionText = "adssp.layout.component.verify.now";
   private static JSONObject notifications = new JSONObject();
   private static final Logger LOGGER = Logger.getLogger(CustomerContactCollectionNotifier.class.getName());

   public CustomerContactCollectionNotifier() {
      try {
         notifications.put("0", new JSONObject());
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "::Exception in the CustomerContactCollectionNotifier::" + var2.getMessage());
      }
   }

   public Boolean isNotificationAvailable(Long userId) throws Exception {
      Boolean isNotificationAvailable = false;

      try {
         if (ADSSPRoleHandler.isAdminUser(userId)) {
            JSONObject notificationDetails = new JSONObject();
            SecurityAlertDataHandlerImpl SecurityAlertDataHandlerImpl = new SecurityAlertDataHandlerImpl();
            JSONObject mailVerificationStatus = SecurityAlertDataHandlerImpl.getCustomerMailVerificationStatus();
            Boolean showExpiredNotification = mailVerificationStatus.optInt("EXPIRED_MAIL_COUNT") > 0;
            if (showExpiredNotification) {
               notificationDetails.put("ICON", Icon.WARNING);
               notificationDetails.put("MESSAGE", notificationMessage);
               notificationDetails.put("ACTION_TEXT", notificationActionText);
               notificationDetails.put("ACTION", notificationAction);
               notificationDetails.put("NOTIFICATION_NAME", notificationName);
               notificationDetails.put("ICON_ID", NotificationHandler.getNotificationIconId(String.valueOf(Icon.WARNING)));
               notificationDetails.put("NOTIFICATION_ID", Integer.parseInt("0"));
               notificationDetails.put("IS_ENABLED", true);
               notificationDetails.put("IS_DISMISSABLE", true);
               notifications.put("0", notificationDetails);
               isNotificationAvailable = true;
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "::Exception in the isNotificationAvailable::" + var7.getMessage());
      }

      return isNotificationAvailable;
   }

   public JSONArray getNotification(Long userId) throws Exception {
      JSONArray notifArray = new JSONArray();
      Iterator it = notifications.keys();

      while (it.hasNext()) {
         JSONObject notifDetails = notifications.getJSONObject((String)it.next());
         if (notifDetails.optBoolean("IS_ENABLED")) {
            notifArray.put(notifDetails);
         }
      }

      return notifArray;
   }

   public Boolean setNotification(JSONObject obj) throws Exception {
      return false;
   }

   public JSONObject notificationAction(JSONObject obj) throws Exception {
      return new JSONObject();
   }
}
