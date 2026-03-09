package com.manageengine.ads.fw.common.notifications.impl;

import com.manageengine.ads.fw.common.notifications.NotificationConstants;
import com.manageengine.ads.fw.common.notifications.NotificationInterface;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import org.json.JSONArray;
import org.json.JSONObject;

public class LicenseExpiryNotifier implements NotificationInterface, NotificationConstants {
   private static final String NOTIFIER_NAME = "LICENSE_EXPIRY_NOTIFIER";
   private static final String NOTIFIER_ACTION_NAME = "purchaseNow";
   private static final String NOTIFIER_MESSAGE_KEY = "ads.notification_center.license_expired";
   private static final String NOTIFIER_ACTION_TEXT_KEY = "ads.notification_center.purchase_now";

   @Override
   public Boolean isNotificationAvailable(Long userId) throws Exception {
      return ObjectFactory.getInstance().getLicenseAdapter().isLicenseExpired(userId);
   }

   @Override
   public JSONArray getNotification(Long userId) throws Exception {
      JSONArray arr = new JSONArray();
      if (this.isNotificationAvailable(userId)) {
         JSONObject obj = new JSONObject();
         obj.put("ICON", NotificationConstants.Icon.CRITICAL);
         obj.put("MESSAGE", "ads.notification_center.license_expired");
         obj.put("ACTION_TEXT", "ads.notification_center.purchase_now");
         obj.put("ACTION", "purchaseNow");
         obj.put("NOTIFICATION_NAME", "LICENSE_EXPIRY_NOTIFIER");
         obj.put("NOTIFICATION_ID", 0);
         obj.put("IS_ENABLED", true);
         obj.put("IS_DISMISSABLE", true);
         obj.put("IS_CRITICAL", true);
         arr.put(obj);
      }

      return arr;
   }

   @Override
   public Boolean setNotification(JSONObject obj) throws Exception {
      return null;
   }

   @Override
   public JSONObject notificationAction(JSONObject jsonObject) throws Exception {
      return null;
   }
}
