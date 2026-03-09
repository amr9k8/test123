package com.manageengine.ads.fw.notifications.impl;

import com.manageengine.ads.fw.common.notifications.NotificationConstants;
import com.manageengine.ads.fw.common.notifications.NotificationInterface;
import com.manageengine.ads.fw.util.WrapperUtil;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ServiceNotifier implements NotificationInterface, NotificationConstants {
   private static final String SERVICE_INSTALLATION = "0";
   private static final String SERVICE_CREDENTIAL_ID = "SERVICE_CREDENTIAL_ID";
   private static String notificationName = "SERVICE_NOTIFIER";
   private static JSONObject notification = new JSONObject();
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public Boolean isNotificationAvailable(Long userId) throws Exception {
      JSONObject obj = new JSONObject();
      if (!WrapperUtil.isInstalledAsService()) {
         obj.put("ICON", NotificationConstants.Icon.CRITICAL);
         obj.put("MESSAGE", "ads.notification_center.service_installation");
         obj.put("ACTION_TEXT", "ads.notification_center.install");
         obj.put("ACTION", "ServiceInstallation");
         obj.put("NOTIFICATION_NAME", notificationName);
         obj.put("NOTIFICATION_ID", Integer.parseInt("0"));
         obj.put("IS_ENABLED", true);
         obj.put("IS_DISMISSABLE", true);
         notification.put("0", obj);
         return true;
      } else {
         return false;
      }
   }

   @Override
   public JSONArray getNotification(Long userId) throws Exception {
      JSONArray arr = new JSONArray();
      if (notification.getJSONObject("0").optBoolean("IS_ENABLED")) {
         arr.put(notification.getJSONObject("0"));
      }

      return arr;
   }

   @Override
   public Boolean setNotification(JSONObject obj) throws Exception {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public JSONObject notificationAction(JSONObject params) throws Exception {
      return WrapperUtil.installServiceWithCredentials(params)
         ? new JSONObject().put("sSTATUS", "ads.notification_center.service_intallation_success")
         : new JSONObject().put("eSTATUS", "ads.notification_center.service_installation.failure");
   }

   public String getNotificationName() {
      return notificationName;
   }
}
