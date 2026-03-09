package com.manageengine.adssp.server.api.meonefw.notifications.agent;

import com.manageengine.ads.fw.common.notifications.NotificationConstants;
import com.manageengine.ads.fw.common.notifications.NotificationInterface;
import com.manageengine.ads.fw.common.notifications.NotificationConstants.Icon;
import com.manageengine.ads.fw.notifications.NotificationHandler;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentSchedulerHandler;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class EnforceHTTPSNotifier implements NotificationInterface, NotificationConstants {
   private static final String NOTIFIER_NAME = "LOGON_AGENT_HTTPS_ENFORCE_NOTIFIER";
   private static final String LOGON_AGENT_HTTPS_ENFORCE_NOTIFIER = "0";
   private static JSONObject notifications = new JSONObject();
   private static final Logger LOGGER = Logger.getLogger(EnforceHTTPSNotifier.class.getName());
   private static final Long OPERATOR_ROLE_ID = 2L;
   private static final Long GINA_ACTION_ID = 84L;

   public EnforceHTTPSNotifier() {
      try {
         notifications.put("0", new JSONObject());
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "::Exception in the EnforceHTTPSNotifier::" + var2.getMessage());
      }
   }

   public Boolean isNotificationAvailable(Long userId) throws Exception {
      Boolean isNotificationAvailable = false;

      try {
         boolean isAdminUser = ADSSPRoleHandler.isAdminUser(userId);
         if ((isAdminUser || ADSSPRoleHandler.isActionIdPresentForRole(OPERATOR_ROLE_ID, GINA_ACTION_ID))
            && !AccessURLHandler.isHttpsEnabled()
            && (LogonAgentInstallationHandler.getComputersCount("INSTALLED") > 0 || LogonAgentSchedulerHandler.isAgentInstallSchedulerEnabled())) {
            JSONObject notifcationDetails = new JSONObject();
            notifcationDetails.put("ICON", Icon.CRITICAL);
            if (isAdminUser) {
               notifcationDetails.put("MESSAGE", "adssp.notification_center.gina_install.enforce_https.admin_user_message");
               notifcationDetails.put("ACTION_TEXT", "adssp.notification_center.enforce_https.action_text");
               notifcationDetails.put("ACTION", "onClickEnforceHTTPSNotification");
            } else {
               notifcationDetails.put("MESSAGE", "adssp.notification_center.gina_install.enforce_https.operator_user_message");
            }

            notifcationDetails.put("NOTIFICATION_NAME", "LOGON_AGENT_HTTPS_ENFORCE_NOTIFIER");
            notifcationDetails.put("ICON_ID", NotificationHandler.getNotificationIconId(String.valueOf(Icon.CRITICAL)));
            notifcationDetails.put("NOTIFICATION_ID", Integer.parseInt("0"));
            notifcationDetails.put("IS_ENABLED", true);
            notifcationDetails.put("IS_DISMISSABLE", false);
            notifications.put("0", notifcationDetails);
            isNotificationAvailable = true;
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "::Exception in the isNotificationAvailable::" + var5.getMessage());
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
