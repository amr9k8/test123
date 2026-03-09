package com.manageengine.adssp.server.admin;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.File;
import java.sql.Connection;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class AgentSchedulerHandler {
   private static Logger logger = CommonUtil.getDefaultLogger();
   private static final List<String> CUSTOM_OPTIONS = Arrays.asList(
      "AGENT_ID",
      "FRAME_TEXT",
      "BUTTON_TEXT",
      "ICON",
      "SHOW_ADSSP_TILE",
      "SHOW_ADSSP_LINK",
      "SHOW_SELECTED_TILE",
      "WINDOWS_LOGON_TFA",
      "OFFLINE_MFA",
      "BYPASS_ADSSPSERVER_UNREACH",
      "RESTRICT_BAD_CERT",
      "INSTALL_WITH",
      "TITLE_ICON",
      "PPE_POPUP",
      "FORCE_REBOOT",
      "VPN_MFA_BYPASS_CONNECTIONERROR",
      "OWA_MFA_BYPASS_CONNECTIONERROR",
      "MACHINE_MFA_USAGE_SCENARIO_MASK"
   );
   private static final Long CUSTOM_TEXT_AGENT_ID = -1L;
   private static final String AGENT_CUSTOMIZATION_TABLE = "SSPASCustomValues";
   private static final String AGENT_ID = "AGENT_ID";
   public static final String LOGON_SCRIPT_TABLE = "SSPEnrollmentLogonScript";

   public static JSONObject getCustomProps() {
      return getCustomProps(CUSTOM_TEXT_AGENT_ID);
   }

   public static JSONObject getCustomProps(Long agentId) {
      JSONObject customProps = new JSONObject();

      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         Criteria crit = new Criteria(Column.getColumn("SSPASCustomValues", "AGENT_ID"), agentId, 0);
         DataObject obj = DBUtil.getPersistenceLite().get("SSPASCustomValues", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("SSPASCustomValues");

            for (String customOpt : CUSTOM_OPTIONS) {
               if (!customOpt.equals("ICON") && !customOpt.equals("TITLE_ICON")) {
                  Object val = r.get(customOpt);
                  if (val != null) {
                     if (customOpt.equalsIgnoreCase("WINDOWS_LOGON_TFA") && String.valueOf(val).equalsIgnoreCase("true") && !ADSSPPersUtil.isSSLEnabled()) {
                        val = "false";
                     }

                     customProps.put(customOpt, val instanceof String ? rb.getString(String.valueOf(val)) : val);
                  }
               } else {
                  String iconName = (String)r.get(customOpt);
                  if (iconName != null) {
                     if (iconName.startsWith("images")) {
                        iconName = FileUtil.WEBAPP_HOME + File.separator + iconName;
                     }

                     customProps.put(customOpt, iconName);
                  }
               }
            }

            customProps.put("SERVER_UNREACH", rb.getString("adssp.configuration.gina.system_mfa.server_unreach"));
            customProps.put("MFA_WINDOW_TITLE", rb.getString("adssp.configuration.gina.system_mfa.verification_window_title"));
            customProps.put("MFA_ENROLLMENT_WINDOW_TITLE", rb.getString("adssp.configuration.gina.system_mfa.enrollment_window_title"));
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception while getting custom property", (Throwable)var9);
      }

      return customProps;
   }

   public static Object getCustomPropValue(String propName) {
      try {
         if (!CUSTOM_OPTIONS.contains(propName)) {
            logger.log(Level.SEVERE, "AgentSchedulerHandler :: getCustomPropValue : Invalid custom property");
            return null;
         }

         Criteria crit = new Criteria(Column.getColumn("SSPASCustomValues", "AGENT_ID"), CUSTOM_TEXT_AGENT_ID, 0);
         DataObject obj = DBUtil.getCachedPersistence().get("SSPASCustomValues", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("SSPASCustomValues");
            return r.get(propName);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception while getting custom property value", (Throwable)var4);
      }

      return null;
   }

   public static Object setCustomPropValue(String propName, Object propValue) {
      try {
         if (!CUSTOM_OPTIONS.contains(propName)) {
            logger.log(Level.SEVERE, "AgentSchedulerHandler :: setCustomPropValue : Invalid custom property");
            return null;
         }

         UpdateQuery updateQuery = new UpdateQueryImpl("SSPASCustomValues");
         updateQuery.setUpdateColumn(propName, propValue);
         DBUtil.getPersistence().update(updateQuery);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception while setting custom property value", (Throwable)var3);
      }

      return null;
   }

   public static boolean setCustomProps(JSONObject props, String path) {
      try {
         Criteria crit = new Criteria(new Column("SSPASCustomValues", "AGENT_ID"), CUSTOM_TEXT_AGENT_ID, 0);
         DataObject obj = DBUtil.getPersistenceLite().get("SSPASCustomValues", crit);
         Row r;
         if (!obj.isEmpty()) {
            r = obj.getFirstRow("SSPASCustomValues");
            if (!props.has("ICON") || props.optString("ICON").isEmpty()) {
               props.put("ICON", r.get("ICON"));
            }
         } else {
            r = new Row("SSPASCustomValues");
         }

         for (String customOption : CUSTOM_OPTIONS) {
            if (props.has(customOption)) {
               r.set(customOption, props.get(customOption));
            }
         }

         if (!obj.isEmpty()) {
            obj.updateRow(r);
         } else {
            obj.addRow(r);
         }

         DBUtil.getPersistence().update(obj);
         return true;
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception while setting custom property", (Throwable)var7);
         return false;
      }
   }

   public static JSONArray getEnrollReminderSchedulerDetails(String domainName) {
      JSONArray scheduleDetails = new JSONArray();
      DataSet dataSet = null;
      Connection connection = null;

      try {
         SelectQuery selQuery = new SelectQueryImpl(Table.getTable("SSPEnrollmentLogonScript"));
         selQuery.addJoin(new Join("SSPEnrollmentLogonScript", "PolicyConfiguration", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 1));
         selQuery.addJoin(new Join("SSPEnrollmentLogonScript", "Schedule", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2));
         if (domainName != null && !CommonUtil.isADSSPDomain(domainName)) {
            selQuery.setCriteria(new Criteria(new Column("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0));
         }

         selQuery.addSelectColumn(new Column("SSPEnrollmentLogonScript", "SCHEDULE_ID"));
         selQuery.addSelectColumn(new Column("PolicyConfiguration", "POLICY_NAME"));
         selQuery.addSelectColumn(new Column("PolicyConfiguration", "POLICY_ID"));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(selQuery, connection);

         while (dataSet.next()) {
            JSONObject scheduleDetail = new JSONObject();
            scheduleDetail.put("SCHEDULE_ID", dataSet.getAsLong("SCHEDULE_ID"));
            scheduleDetail.put("POLICY_ID", dataSet.getAsLong("POLICY_ID"));
            scheduleDetail.put("POLICY_NAME", dataSet.getAsString("POLICY_NAME"));
            SchedulerHandler.getInstance();
            SchedulerHandler.getSchedulerProps(dataSet.getAsLong("SCHEDULE_ID"), scheduleDetail);
            scheduleDetails.put(scheduleDetail);
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception while getting enrollment remainder scheduler details", (Throwable)var10);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return scheduleDetails;
   }

   public static String getPolicies(Long schId) {
      String policies = "...";
      DataSet dataSet = null;
      Connection connection = null;

      try {
         SelectQuery selQuery = new SelectQueryImpl(new Table("SSPEnrollmentLogonScript"));
         Criteria crit = new Criteria(new Column("SSPEnrollmentLogonScript", "SCHEDULE_ID"), schId, 0);
         selQuery.setCriteria(crit);
         Join policyJoin = new Join("SSPEnrollmentLogonScript", "PolicyConfiguration", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 2);
         selQuery.addJoin(policyJoin);
         selQuery.addSelectColumn(new Column("PolicyConfiguration", "POLICY_NAME"));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(selQuery, connection);

         while (dataSet.next()) {
            String policyName = dataSet.getAsString("POLICY_NAME");
            if (policies != null && !policies.equals("...")) {
               policies = policies + ", " + policyName;
            } else {
               policies = policyName;
            }
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception while getting policies", (Throwable)var12);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return policies;
   }

   public static JSONObject fillDetailsForEnrollReminder(Long scheduleId) {
      JSONObject schedulerProps = new JSONObject();

      try {
         SelectQuery selQuery = new SelectQueryImpl(Table.getTable("SSPEnrollmentLogonScript"));
         Join scheduleJoin = new Join("SSPEnrollmentLogonScript", "Schedule", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2);
         selQuery.addJoin(scheduleJoin);
         selQuery.setCriteria(new Criteria(Column.getColumn("SSPEnrollmentLogonScript", "SCHEDULE_ID"), scheduleId, 0));
         selQuery.addSelectColumn(new Column(null, "*"));
         DataObject dObj = DBUtil.getPersistence().get(selQuery);
         if (!dObj.isEmpty()) {
            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
            Row scheduleRow = dObj.getRow("Schedule");
            Row policyRow = dObj.getRow("SSPEnrollmentLogonScript");
            schedulerProps.put("SCHEDULE_NAME", scheduleRow.get("SCHEDULE_NAME"));
            schedulerProps.put("DESCRIPTION", scheduleRow.get("DESCRIPTION"));
            schedulerProps.put("SCHEDULE_ID", policyRow.get("SCHEDULE_ID"));
            schedulerProps.put("POLICY_ID", policyRow.get("POLICY_ID"));
            schedulerProps.put(
               "WINDOW_TITLE",
               policyRow.get("WINDOW_TITLE") == null
                  ? rb.getString("adssp.configurtion.quick_enrollment.enrollment_reminder.window_title")
                  : policyRow.get("WINDOW_TITLE")
            );
            schedulerProps.put("ENROLL_UI_TEXT", policyRow.get("ENROLL_UI_TEXT"));
            schedulerProps.put(
               "ENROLL_BUTTON_TEXT",
               policyRow.get("ENROLL_BUTTON_TEXT") == null
                  ? rb.getString("adssp.configurtion.quick_enrollment.enrollment_reminder.enroll_button_text")
                  : policyRow.get("ENROLL_BUTTON_TEXT")
            );
            schedulerProps.put("ENFORCE", policyRow.get("ENFORCE"));
            schedulerProps.put(
               "CANCEL_BUTTON_TEXT",
               policyRow.get("CANCEL_BUTTON_TEXT") == null
                  ? rb.getString("adssp.configurtion.quick_enrollment.enrollment_reminder.cancel_button_text")
                  : policyRow.get("CANCEL_BUTTON_TEXT")
            );
            schedulerProps.put(
               "CLOSE_BUTTON_TEXT", policyRow.get("CLOSE_BUTTON_TEXT") == null ? rb.getString("ads.common.text.close") : policyRow.get("CLOSE_BUTTON_TEXT")
            );
            schedulerProps.put("LOADING_TEXT", policyRow.get("LOADING_TEXT") == null ? rb.getString("ads.common.text.loading") : policyRow.get("LOADING_TEXT"));
            SchedulerHandler.fillSchedulerDetails(scheduleId, schedulerProps);
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception while filling details for enrollment remainder", (Throwable)var8);
      }

      return schedulerProps;
   }

   public static boolean isPolicyConfiguredForReminder(Long policyId, Long scheduleId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPEnrollmentLogonScript", "POLICY_ID"), policyId, 0, false);
         if (scheduleId > 0L) {
            criteria = criteria.and(new Criteria(Column.getColumn("SSPEnrollmentLogonScript", "SCHEDULE_ID"), scheduleId, 1, false));
         }

         DataObject obj = DBUtil.getPersistenceLite().get("Schedule", criteria);
         return !obj.isEmpty();
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception while checking whether the policy is configured or not for remainder", (Throwable)var4);
         return false;
      }
   }

   public static boolean isUserAllowedToConfigurePolicy(Long loginId, Long policyId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0);
         if (!ADSSPRoleHandler.isADSSPUser(loginId)) {
            String domainName = DomainHandler.getDomainName(loginId);
            crit = crit.and(new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0));
         }

         DataObject dataObject = DBUtil.getPersistenceLite().get("PolicyConfiguration", crit);
         return !dataObject.isEmpty();
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception while checking whether the user is allowed or not to configure policy", (Throwable)var4);
         return false;
      }
   }

   public static JSONObject getEnrollRemainderDetails(Long scheduleId, String... columnsToBeFetched) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPEnrollmentLogonScript", "SCHEDULE_ID"), scheduleId, 0);
         Row row = DBUtil.getFirstRow("SSPEnrollmentLogonScript", criteria);
         if (row != null) {
            return columnsToBeFetched != null && columnsToBeFetched.length != 0
               ? DBUtil.getRowAsJSON(row, Arrays.asList(columnsToBeFetched))
               : DBUtil.getRowAsJSON(row);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception while getting enrollment remainder details", (Throwable)var4);
      }

      return new JSONObject();
   }

   public static void updateEnrollRemainder(Object scheduledId, JSONObject requestObject, JSONObject enrollmentReminderProp) {
      try {
         Long loginId = enrollmentReminderProp.length() == 0 ? AuthUtil.getUserCredential().getLoginId() : enrollmentReminderProp.optLong("LOGIN_ID");
         Long createdTime = enrollmentReminderProp != null && enrollmentReminderProp.length() <= 0
            ? enrollmentReminderProp.optLong("CREATED_TIME")
            : System.currentTimeMillis();
         DataObject obj = DBUtil.getPersistence().constructDataObject();
         Row r = new Row("SSPEnrollmentLogonScript");
         r.set("SCHEDULE_ID", scheduledId);
         r.set("POLICY_ID", requestObject.optLong("POLICY_ID"));
         r.set("WINDOW_TITLE", requestObject.optString("WINDOW_TITLE", null));
         r.set("ENROLL_UI_TEXT", requestObject.optString("ENROLL_UI_TEXT", null));
         r.set("ENROLL_BUTTON_TEXT", requestObject.optString("ENROLL_BUTTON_TEXT", null));
         r.set("ENFORCE", requestObject.optBoolean("ENFORCE"));
         r.set(
            "CANCEL_BUTTON_TEXT",
            requestObject.optString("CANCEL_BUTTON_TEXT").isEmpty()
               ? ResourceBundleMgr.getInstance()
                  .getBundle(requestObject)
                  .getString("adssp.configurtion.quick_enrollment.enrollment_reminder.cancel_button_text")
               : requestObject.optString("CANCEL_BUTTON_TEXT")
         );
         r.set(
            "CLOSE_BUTTON_TEXT",
            requestObject.optString("CLOSE_BUTTON_TEXT").isEmpty()
               ? ResourceBundleMgr.getInstance().getBundle(requestObject).getString("adssp.common.text.close")
               : requestObject.optString("CLOSE_BUTTON_TEXT")
         );
         r.set(
            "LOADING_TEXT",
            requestObject.optString("LOADING_TEXT").isEmpty()
               ? ResourceBundleMgr.getInstance().getBundle(requestObject).getString("ads.common.text.loading")
               : requestObject.optString("LOADING_TEXT")
         );
         r.set("CREATED_TIME", createdTime);
         r.set("MODIFIED_TIME", System.currentTimeMillis());
         r.set("LOGIN_ID", loginId);
         obj.addRow(r);
         DBUtil.getPersistence().add(obj);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception while updating enrollment remainder", (Throwable)var7);
      }
   }

   public static void deleteEnrollmentReminder(Long scheduleId) {
      try {
         DBUtil.delete("SSPEnrollmentLogonScript", "SCHEDULE_ID", scheduleId, 0);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception while deleting enrollment remainder", (Throwable)var2);
      }
   }

   public static void setMachineLogonTFA(Boolean winTFA, Boolean bypass) {
      try {
         Criteria crit = new Criteria(new Column("SSPASCustomValues", "AGENT_ID"), CUSTOM_TEXT_AGENT_ID, 0);
         DataObject obj = DBUtil.getPersistence().get("SSPASCustomValues", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("SSPASCustomValues");
            r.set("WINDOWS_LOGON_TFA", winTFA);
            r.set("BYPASS_ADSSPSERVER_UNREACH", bypass);
            obj.updateRow(r);
         }

         DBUtil.getPersistence().update(obj);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception while setting machine logon TFA", (Throwable)var5);
      }
   }
}
