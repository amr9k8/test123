package com.manageengine.adssp.server.api.meonefw.notifications;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.manageengine.ads.fw.common.notifications.NotificationConstants;
import com.manageengine.ads.fw.common.notifications.NotificationInterface;
import com.manageengine.ads.fw.notifications.NotificationHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.configuration.logonagent.util.LogonAgentUtils;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class AgentUpdateNotifier implements NotificationInterface, NotificationConstants {
   private static String notificationName = "LOGON_AGENT_UPDATE_NOTIFIER";
   private static final String LOGON_AGENT_UPDATE_NOTIFIER = "0";
   private static JSONObject notifications = new JSONObject();
   private static Logger logger = Logger.getLogger(AgentUpdateNotifier.class.getName());

   public AgentUpdateNotifier() {
      try {
         notifications.put("0", new JSONObject());
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "::Exception in the AgentUpdateNotifier::" + var2.getMessage());
      }
   }

   public Boolean isNotificationAvailable(Long userId) throws Exception {
      Boolean isNotificationAvailable = false;
      Boolean isDeprecatedVersionInstalled = false;

      try {
         if (ADSSPRoleHandler.isAdminUser(userId)) {
            JSONObject packageDetails = LogonAgentUtils.getAgentPackageDetails();
            Criteria crit = LogonAgentInstallationHandler.getComputersCriteria("INSTALLED");
            String[] osTypes = new String[]{"windows", "linux", "mac"};
            int[] mandatoryAgentVer = new int[]{
               LogonAgentUtils.getAgentVersionNumber(packageDetails.optString("MANDATORY_WINDOWS_AGENT_VERSION")),
               LogonAgentUtils.getAgentVersionNumber(packageDetails.optString("MANDATORY_LINUX_AGENT_VERSION")),
               LogonAgentUtils.getAgentVersionNumber(packageDetails.optString("MANDATORY_MAC_AGENT_VERSION"))
            };
            Criteria orCrit = null;

            for (int i = 0; i < osTypes.length; i++) {
               Criteria andCrit = new Criteria(Column.getColumn("AgentComputerDetails", "OS_TYPE_ID"), LogonAgentUtils.getOsType(osTypes[i]), 0);
               andCrit = andCrit.and(new Criteria(Column.getColumn("AgentComputerDetails", "AGENT_VERSION_NUMBER"), mandatoryAgentVer[i], 7));
               orCrit = orCrit == null ? andCrit : orCrit.or(andCrit);
            }

            crit = crit.and(orCrit);
            if (ADSSPRoleHandler.isDomainUserTechnician(userId)) {
               crit = crit.and(new Criteria(Column.getColumn("AgentComputerDetails", "DOMAIN_NAME"), DomainHandler.getDomainName(userId), 0));
            }

            SelectQuery computersQuery = new SelectQueryImpl(new Table("AgentComputerDetails"));
            computersQuery.setCriteria(crit);
            isDeprecatedVersionInstalled = DBUtil.getCount(computersQuery) > 0;
            JSONObject notifDetails = new JSONObject();
            if (isDeprecatedVersionInstalled) {
               notifDetails.put("ICON", packageDetails.optString("AGENT_UPDATE_NOTIFICATION_TYPE"));
               notifDetails.put("MESSAGE", "adssp.notification_center.update_agent.logon_agent_message");
               notifDetails.put("ACTION_TEXT", "adssp.common.button.update");
               notifDetails.put("ACTION", "updateLogonAgent");
               notifDetails.put("NOTIFICATION_NAME", notificationName);
               notifDetails.put(
                  "ICON_ID", NotificationHandler.getNotificationIconId(String.valueOf(packageDetails.optString("AGENT_UPDATE_NOTIFICATION_TYPE")))
               );
               notifDetails.put("NOTIFICATION_ID", Integer.parseInt("0"));
               notifDetails.put("IS_ENABLED", true);
               notifDetails.put("IS_DISMISSABLE", false);
               notifications.put("0", notifDetails);
               isNotificationAvailable = true;
            }
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "::Exception in the isNotificationAvailable::" + var11.getMessage());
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
