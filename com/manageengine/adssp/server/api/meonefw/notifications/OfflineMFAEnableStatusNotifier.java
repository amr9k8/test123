package com.manageengine.adssp.server.api.meonefw.notifications;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.manageengine.ads.fw.common.notifications.NotificationConstants;
import com.manageengine.ads.fw.common.notifications.NotificationInterface;
import com.manageengine.ads.fw.common.notifications.NotificationConstants.Icon;
import com.manageengine.ads.fw.notifications.NotificationHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class OfflineMFAEnableStatusNotifier implements NotificationInterface, NotificationConstants {
   private static String notificationName = "OFFLINE_MFA_ENABLE_STATUS_NOTIFIER";
   private static final String NOTIFICATION_ID = "0";
   private static JSONObject notifications = new JSONObject();
   private static Logger logger = Logger.getLogger(OfflineMFAEnableStatusNotifier.class.getName());

   public OfflineMFAEnableStatusNotifier() {
      try {
         notifications.put("0", new JSONObject());
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "::Exception in the OfflineMFAEnableStatusNotifier::" + var2.getMessage());
      }
   }

   public Boolean isNotificationAvailable(Long userId) throws Exception {
      Boolean isNotificationAvailable = false;

      try {
         Boolean isNotificationEnabled = (Boolean)DBUtil.getColumnValue(
            "ADSNotificationCenter", "IS_ENABLED", new Criteria(Column.getColumn("ADSNotificationCenter", "NOTIFICATION_NAME"), notificationName, 0)
         );
         if (isNotificationEnabled) {
            JSONObject notifDetails = new JSONObject();
            if (ADSSPRoleHandler.isAdminUser(userId)) {
               String[] policyIDs = ADSSPRoleHandler.isDomainUserTechnician(userId)
                  ? CommonUtil.getArrayFromJSONArray(PolicyHandler.getDomainPolicyIDs(DomainHandler.getDomainName(userId)))
                  : new String[0];
               Criteria criteria = new Criteria(Column.getColumn("AgentComputerDetails", "OS_TYPE_ID"), 1L, 0)
                  .or(new Criteria(Column.getColumn("AgentComputerDetails", "OS_TYPE_ID"), 2L, 0));
               Boolean isWindowsAgentInstalled = DBUtil.isRowExist("AgentComputerDetails", criteria);
               if (isWindowsAgentInstalled && MFAConfigurationHandler.isMFAEnabledForPolicy("LOGON", "MACHINE", policyIDs)) {
                  Boolean isOfflineMFAEnabledForAnyPolicy = MFAConfigurationHandler.isMFAEnabledForPolicy("OFFLINE_LOGIN", "MACHINE", policyIDs);
                  if (!isOfflineMFAEnabledForAnyPolicy) {
                     notifDetails.put("ICON", Icon.NORMAL);
                     notifDetails.put("MESSAGE", "adssp.notification_center.offline_mfa_enable_notification.message");
                     notifDetails.put("NOTIFICATION_NAME", notificationName);
                     notifDetails.put("ICON_ID", NotificationHandler.getNotificationIconId(String.valueOf(Icon.NORMAL)));
                     notifDetails.put("0", Integer.parseInt("0"));
                     notifDetails.put("IS_ENABLED", true);
                     notifDetails.put("IS_DISMISSABLE", true);
                     notifications.put("0", notifDetails);
                     isNotificationAvailable = true;
                  } else {
                     com.manageengine.ads.fw.common.db.DBUtil.updateColumn(
                        "ADSNotificationCenter",
                        new Criteria(new Column("ADSNotificationCenter", "NOTIFICATION_NAME"), notificationName, 0),
                        "IS_ENABLED",
                        false
                     );
                  }
               }
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "::Exception in the isNotificationAvailable::" + var9.getMessage());
      }

      return isNotificationAvailable;
   }

   public JSONArray getNotification(Long aLong) throws Exception {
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
      return false;
   }

   public JSONObject notificationAction(JSONObject jsonObject) throws Exception {
      return new JSONObject();
   }
}
