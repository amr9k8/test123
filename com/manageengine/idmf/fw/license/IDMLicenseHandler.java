package com.manageengine.idmf.fw.license;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.api.jsonapi.JSONAPIUtil;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.api.json.IDMResources;
import com.manageengine.idmf.fw.license.manage.IDMManageLicenseInterface;
import com.manageengine.idmf.fw.scheduler.IDMSchedulerHandler;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IDMLicenseHandler {
   private static Logger logger = Logger.getLogger(IDMLicenseHandler.class.getName());
   public static final String LICENSE_EXPIRATION_ALERT_SCHEDULER_CLASS = "com.manageengine.idmf.fw.license.alert.IDMLicenseAlertSchedule";
   public static final String LICENSE_EXPIRATION_ALERT_SCHEDULER_NAME = "License Expiration Alert Scheduler";
   private static final IDMManageLicenseInterface MANAGE_LICENSE_DB_ADAPTER;

   public static JSONObject getDirectoriesLicenseDetails() {
      JSONObject response = null;

      try {
         response = MANAGE_LICENSE_DB_ADAPTER.getDirectoriesLicenseDetails();
      } catch (Exception var2) {
         logger.log(Level.SEVERE, var2.getMessage(), (Throwable)var2);
      }

      return response;
   }

   public static JSONObject getManagedUsers(JSONObject request) {
      JSONObject response = null;

      try {
         response = MANAGE_LICENSE_DB_ADAPTER.getManagedUsers(request);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }

      return response;
   }

   public static JSONObject unassignLicenseToAllUsers(Long directoryID) {
      JSONObject response = null;

      try {
         response = MANAGE_LICENSE_DB_ADAPTER.unassignLicenseToAllUsers(directoryID);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }

      return response;
   }

   public static JSONObject unassignLicenseToUsers(JSONArray userIDs) {
      JSONObject response = null;

      try {
         response = MANAGE_LICENSE_DB_ADAPTER.unassignLicenseToUsers(userIDs);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }

      return response;
   }

   public static JSONObject updateDirectoryLicenseConfig(JSONObject request) {
      JSONObject response = null;

      try {
         response = MANAGE_LICENSE_DB_ADAPTER.updateDirectoryLicenseConfig(request);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }

      return response;
   }

   public static Integer getManagedUsersCountForDirectory(Long directoryID) {
      return (int)DBUtilHandler.getTotalCount("IDMFUsers", new Criteria(Column.getColumn("IDMFUsers", "DIRECTORY_ID"), directoryID, 0));
   }

   public static JSONObject getLicenseSchedulerConfig(Long directoryID) {
      JSONObject licenseSchedulerConfig = null;

      try {
         Criteria licenseSchedulerCri = new Criteria(Column.getColumn("IDMFLicenseSchedulerConfig", "DIRECTORY_ID"), directoryID, 0);
         SelectQuery licenseSchedulerQuery = DBUtil.getJoinQuery(
            "IDMFSchedulerConfig", "IDMFLicenseSchedulerConfig", "SCHEDULER_CONFIG_ID", "SCHEDULE_ID", 2, licenseSchedulerCri
         );
         licenseSchedulerQuery.addSelectColumn(Column.getColumn("IDMFSchedulerConfig", "*"));
         licenseSchedulerQuery.addSelectColumn(Column.getColumn("IDMFLicenseSchedulerConfig", "*"));
         DataObject licenseSchedulerDataObject = CommonUtil.getPersistence(new boolean[0]).get(licenseSchedulerQuery);
         if (licenseSchedulerDataObject.containsTable("IDMFSchedulerConfig") && licenseSchedulerDataObject.containsTable("IDMFLicenseSchedulerConfig")) {
            Row schedulerConfigRow = licenseSchedulerDataObject.getFirstRow("IDMFSchedulerConfig");
            licenseSchedulerConfig = com.manageengine.ads.fw.db.util.DBUtil.getRowAsJSON(schedulerConfigRow);
            Row licenseSchedulerRow = licenseSchedulerDataObject.getFirstRow("IDMFLicenseSchedulerConfig");
            com.manageengine.ads.fw.db.util.DBUtil.getRowAsJSON(licenseSchedulerRow, licenseSchedulerConfig);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, " Exception :: ", (Throwable)var7);
      }

      return licenseSchedulerConfig;
   }

   public static boolean isLicenseExpirationAlertConfigured() {
      try {
         DataObject alertDetailsDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFLicenseExpirationAlertDetails", (Criteria)null);
         return alertDetailsDO.containsTable("IDMFLicenseExpirationAlertDetails");
      } catch (Exception var1) {
         logger.log(Level.SEVERE, var1.getMessage(), (Throwable)var1);
         return false;
      }
   }

   public static JSONObject getLicenseExpirationAlertDetails() {
      String TYPE = IDMResources.ResourceType.LICENSE_ALERT_DETAIL.getResType();
      JSONObject resp = new JSONObject();

      try {
         JSONObject data = new JSONObject();
         data.put("id", "current");
         data.put("type", TYPE);
         data.put("attributes", IDMAPIFactory.getLicenseImpl().getLicenseExpirationAlertDetails());
         resp.put("data", data);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }

      return resp;
   }

   public static JSONObject updateLicenseExpirationAlertDetails(JSONObject data) {
      String TYPE = IDMResources.ResourceType.LICENSE_ALERT_DETAIL.getResType();
      JSONObject resp = new JSONObject();
      JSONArray errorsArray = new JSONArray();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         JSONObject attributes = data.getJSONObject("attributes");
         if (attributes.has("DAYS_TO_EXPIRE") && attributes.getJSONArray("DAYS_TO_EXPIRE").length() < 1) {
            errorsArray.put(JSONAPIUtil.getBaseErrorObject(rb.getString("idmf.admin.manage_license.license_alert_config.status_msg.days_to_expire_mandatory")));
            resp.put("errors", errorsArray);
            return resp;
         }

         if (attributes.has("LICENSE_COUNTS") && attributes.getJSONArray("LICENSE_COUNTS").length() < 1) {
            errorsArray.put(JSONAPIUtil.getBaseErrorObject(rb.getString("idmf.admin.manage_license.license_alert_config.status_msg.license_count_mandatory")));
            resp.put("errors", errorsArray);
            return resp;
         }

         if (attributes.has("ADMIN_EMAILS")) {
            String emails = attributes.getString("ADMIN_EMAILS");
            emails = emails.replaceAll("\\s+", "");
            if (emails.equals("")) {
               errorsArray.put(JSONAPIUtil.getBaseErrorObject(rb.getString("idmf.admin.manage_license.license_alert_config.status_msg.email_mandatory")));
               resp.put("errors", errorsArray);
               return resp;
            }

            emails = Stream.of(emails.split(",")).distinct().collect(Collectors.joining(","));
            String[] emailIds = emails.split(",");

            for (String emailId : emailIds) {
               if (!StringUtil.isValidEmail(emailId, new String[0])) {
                  errorsArray.put(JSONAPIUtil.getBaseErrorObject(rb.getString("idmf.admin.manage_license.license_alert_config.status_msg.invalid_email")));
                  resp.put("errors", errorsArray);
                  return resp;
               }
            }

            attributes.put("ADMIN_EMAILS", emails);
         }

         JSONObject respData = new JSONObject();
         respData.put("id", "current");
         respData.put("type", TYPE);
         respData.put("attributes", IDMAPIFactory.getLicenseImpl().updateLicenseExpirationAlertDetails(data));
         resp.put("data", respData);
      } catch (Exception var12) {
         logger.log(Level.SEVERE, var12.getMessage(), (Throwable)var12);
      }

      return resp;
   }

   public static JSONObject createLicenseExpirationAlertScheduler() throws DataAccessException, JSONException {
      JSONObject schedulerConfig = new JSONObject();
      schedulerConfig.put("SCHEDULER_NAME", "License Expiration Alert Scheduler");
      schedulerConfig.put("SCHEDULER_CLASS_NAME", "com.manageengine.idmf.fw.license.alert.IDMLicenseAlertSchedule");
      schedulerConfig.put("SCHEDULER_TYPE", IDMSchedulerHandler.SCHEDULER_TYPE.DAILY.getSchedulerTypeId());
      schedulerConfig.put("HOURS", 0);
      schedulerConfig.put("MINUTES", 0);
      schedulerConfig.put("SCHEDULE_FREQUENCY", "DAILY");
      schedulerConfig.put("START_INSTANTLY", false);
      Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
      DataObject schedulerDO = persistence.constructDataObject();
      Row schedulerConfigRow = new Row("IDMFSchedulerConfig");
      schedulerConfigRow.set("SCHEDULER_NAME", schedulerConfig.getString("SCHEDULER_NAME"));
      schedulerConfigRow.set("SCHEDULER_CLASS_NAME", schedulerConfig.getString("SCHEDULER_CLASS_NAME"));
      schedulerConfigRow.set("SCHEDULER_TYPE", schedulerConfig.getLong("SCHEDULER_TYPE"));
      schedulerDO.addRow(schedulerConfigRow);
      persistence.add(schedulerDO);
      schedulerConfig.put("SCHEDULER_CONFIG_ID", schedulerConfigRow.get("SCHEDULER_CONFIG_ID"));
      IDMSchedulerHandler.createCalendarScheduler(schedulerConfig);
      return com.manageengine.ads.fw.db.util.DBUtil.getRowAsJSON(schedulerConfigRow);
   }

   public static void updateAlertScheduler(Row expirationAlertRow) throws DataAccessException {
      boolean isCountAlertEnabled = expirationAlertRow.get("IS_COUNT_ALERT_ENABLED") != null && (Boolean)expirationAlertRow.get("IS_COUNT_ALERT_ENABLED");
      boolean isExpirationAlertEnabled = expirationAlertRow.get("IS_EXPIRATION_ALERT_ENABLED") != null
         && (Boolean)expirationAlertRow.get("IS_EXPIRATION_ALERT_ENABLED");
      Row scheduleRow = (Row)DBUtil.getRowFromTable("IDMFSchedulerConfig", "SCHEDULER_NAME", "License Expiration Alert Scheduler");
      IDMSchedulerHandler.enableDisableScheduler((Long)scheduleRow.get("SCHEDULER_CONFIG_ID"), isCountAlertEnabled || isExpirationAlertEnabled);
   }

   public static void jsonToRow(Row alertDetailsRow, JSONObject alertDetailsAttrs) {
      try {
         Iterator keys = alertDetailsAttrs.keys();

         while (keys.hasNext()) {
            String key = (String)keys.next();
            alertDetailsRow.set(key, alertDetailsAttrs.get(key));
            if (key.equals("DAYS_TO_EXPIRE") || key.equals("LICENSE_COUNTS")) {
               alertDetailsRow.set(key, String.valueOf(alertDetailsAttrs.get(key)));
            }
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }
   }

   static {
      IDMManageLicenseInterface manageLicenseDBAdapter = null;

      try {
         manageLicenseDBAdapter = (IDMManageLicenseInterface)ObjectFactory.getInstance().getImpl("IDM_MANAGE_LICENSE_IMPL", new boolean[0]);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Error while creating object for IDMManageLicenseInterface :: ", (Throwable)var2);
      }

      MANAGE_LICENSE_DB_ADAPTER = manageLicenseDBAdapter;
   }
}
