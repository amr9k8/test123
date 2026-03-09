package com.manageengine.adssp.server.api.meonefw.notifications;

import com.manageengine.ads.fw.common.notifications.NotificationConstants;
import com.manageengine.ads.fw.common.notifications.NotificationInterface;
import com.manageengine.ads.fw.common.notifications.NotificationConstants.Icon;
import com.manageengine.ads.fw.notifications.NotificationHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class SAMLAcsUrlValEnforceNotifier implements NotificationInterface, NotificationConstants {
   private static Logger logger = Logger.getLogger(ADSEnforceHTTPSImpl.class.getName());
   private static String notificationName = "SAML_ACS_ISSUE";
   private static final String SAML_ACS_ISSUE = "0";
   private static JSONObject notifications = new JSONObject();

   public SAMLAcsUrlValEnforceNotifier() {
      try {
         notifications.put("0", new JSONObject());
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "::Exception in the SAMLAcsUrlValEnforceNotifier::" + var2.getMessage());
      }
   }

   public Boolean isNotificationAvailable(Long aLong) throws Exception {
      Boolean isNotificationAvailable = false;

      try {
         String notAllowedAppConfigIds = ADSSPPersUtil.getSyMParameter("EXCLUDE_APP_FROM_ACS_VALIDATION", true);
         if (!StringUtil.isEmpty(notAllowedAppConfigIds)) {
            JSONObject notifDetails = new JSONObject();
            notifDetails.put("ICON", Icon.CRITICAL);
            notifDetails.put("MESSAGE", "adssp.notification_center.saml_acs_issue.message");
            notifDetails.put("ACTION_TEXT", "adssp.notification_center.saml_acs_issue.action_text");
            notifDetails.put("ACTION", "onClickSSOApplicationTab");
            notifDetails.put("NOTIFICATION_NAME", notificationName);
            notifDetails.put("ICON_ID", NotificationHandler.getNotificationIconId(String.valueOf(Icon.CRITICAL)));
            notifDetails.put("NOTIFICATION_ID", Integer.parseInt("0"));
            notifDetails.put("IS_ENABLED", true);
            notifDetails.put("IS_DISMISSABLE", true);
            notifications.put("0", notifDetails);
            isNotificationAvailable = true;
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Error when checking the notification availability for SAML SSO ACS Issue Notification :: ", var5.getMessage());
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

   public Boolean setNotification(JSONObject jsonObject) throws Exception {
      return null;
   }

   public JSONObject notificationAction(JSONObject jsonObject) throws Exception {
      return null;
   }
}
