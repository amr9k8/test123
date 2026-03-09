package com.manageengine.adssp.server.api.meonefw.notifications.agent;

import com.manageengine.ads.fw.common.notifications.NotificationConstants;
import com.manageengine.ads.fw.common.notifications.NotificationInterface;
import com.manageengine.ads.fw.common.notifications.NotificationConstants.Icon;
import com.manageengine.ads.fw.notifications.NotificationHandler;
import com.manageengine.adssp.server.admin.AgentSchedulerHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class EnforceRestrictBadCertificateNotifier implements NotificationInterface, NotificationConstants {
   private static final String NOTIFIER_NAME = "RESTRICT_BAD_CERTIFICATE_NOTIFIER";
   private static final String RESTRICT_BAD_CERTIFICATE_NOTIFIER = "0";
   private static JSONObject notifications = new JSONObject();
   private static final Logger LOGGER = Logger.getLogger(EnforceRestrictBadCertificateNotifier.class.getName());
   private static final Long SUPER_ADMIN_ROLE_ID = 1L;
   private static final Long OPERATOR_ROLE_ID = 2L;
   private static final Long GINA_ACTION_ID = 84L;

   public EnforceRestrictBadCertificateNotifier() {
      try {
         notifications.put("0", new JSONObject());
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "::Exception in the EnforceRestrictBadCertificateNotifier::" + var2.getMessage());
      }
   }

   public Boolean isNotificationAvailable(Long userId) throws Exception {
      Boolean isNotificationAvailable = false;

      try {
         boolean isDefaultAdmin = ADSSPRoleHandler.isDefaultAdmin(userId);
         Long roleId = SUPER_ADMIN_ROLE_ID;
         if (!isDefaultAdmin && !ADSSPRoleHandler.isAdminUser(userId)) {
            roleId = OPERATOR_ROLE_ID;
         }

         if ((isDefaultAdmin || ADSSPRoleHandler.isActionIdPresentForRole(roleId, GINA_ACTION_ID))
            && !(Boolean)AgentSchedulerHandler.getCustomPropValue("RESTRICT_BAD_CERT")) {
            JSONObject notifcationDetails = new JSONObject();
            notifcationDetails.put("ICON", Icon.CRITICAL);
            if (isDefaultAdmin) {
               notifcationDetails.put("MESSAGE", "adssp.notification_center.gina_customization.restrict_bad_cert.default_admin_message");
               notifcationDetails.put("ACTION_TEXT", "adssp.notification_center.enforce_https.action_text");
               notifcationDetails.put("ACTION", "navigateToAgentCustomization");
            } else {
               notifcationDetails.put("MESSAGE", "adssp.notification_center.gina_customization.restrict_bad_cert.non_default_admin_message");
            }

            notifcationDetails.put("NOTIFICATION_NAME", "RESTRICT_BAD_CERTIFICATE_NOTIFIER");
            notifcationDetails.put("ICON_ID", NotificationHandler.getNotificationIconId(String.valueOf(Icon.CRITICAL)));
            notifcationDetails.put("NOTIFICATION_ID", Integer.parseInt("0"));
            notifcationDetails.put("IS_ENABLED", true);
            notifcationDetails.put("IS_DISMISSABLE", false);
            notifications.put("0", notifcationDetails);
            isNotificationAvailable = true;
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "::Exception in the isNotificationAvailable::" + var6.getMessage());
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
