package com.manageengine.ads.fw.mobile.mobilemanager.mdm;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.mobile.mobilemanager.profile.ios.IOSProfileConfigHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ApplicationHandler {
   private static Logger out = Logger.getLogger(ApplicationHandler.class.getName());
   public static boolean syncFlag = false;

   public static int getAppCount(SelectQuery sqApps) {
      try {
         if (sqApps == null) {
            DataObject deviceDObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMApplications", (Criteria)null);
            return deviceDObj.size("ADSMPMApplications");
         } else {
            DataObject deviceDObj = CommonUtil.getPersistence(new boolean[0]).get(sqApps);
            return deviceDObj.size("ADSMPMApplications");
         }
      } catch (Exception var2) {
         out.log(Level.WARNING, Arrays.toString((Object[])var2.getStackTrace()));
         return -1;
      }
   }

   public static void updateAppStatus(JSONObject apps, String installationID) throws Exception {
      try {
         String appid = "";
         String status = "";
         String deviceid = "";
         Iterator<?> appJSONIterator = apps.keys();

         while (appJSONIterator.hasNext()) {
            String key = (String)appJSONIterator.next();
            status = apps.optString(key, null);
            Criteria c = new Criteria(Column.getColumn("ADSMPMApplications", "BUNDLE_ID"), key, 0);
            DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMApplications", c);
            Iterator<?> appDOIterator = dObj.getRows("ADSMPMApplications", c);
            if (appDOIterator.hasNext()) {
               Row r = (Row)appDOIterator.next();
               appid = r.get("APP_ID").toString();
            }

            c = new Criteria(Column.getColumn("ADSMPMEnrolledDevices", "INSTALLATION_ID"), installationID, 0);
            dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMEnrolledDevices", c);
            appDOIterator = dObj.getRows("ADSMPMEnrolledDevices", c);
            if (appDOIterator.hasNext()) {
               Row r = (Row)appDOIterator.next();
               deviceid = r.get("DEVICE_ID").toString();
            }

            Criteria criteria = new Criteria(Column.getColumn("ADSMPMDeviceVsApp", "APP_ID"), appid, 0);
            criteria = criteria.and(new Criteria(Column.getColumn("ADSMPMDeviceVsApp", "DEVICE_ID"), deviceid, 0));
            dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMDeviceVsApp", criteria);
            appDOIterator = dObj.getRows("ADSMPMDeviceVsApp");
            if (appDOIterator.hasNext()) {
               Row statusRow = (Row)appDOIterator.next();
               String prevStatus = (String)statusRow.get("STATUS");
               String prevInstallationTime = statusRow.get("LAST_MODIFIED_TIME").toString();
               Row r = dObj.getFirstRow("ADSMPMDeviceVsApp");
               r.set("STATUS", status);
               r.set(
                  "LAST_MODIFIED_TIME",
                  status.equals("Managed") && !prevStatus.equals("Managed") ? System.currentTimeMillis() : Long.valueOf(prevInstallationTime)
               );
               r.set("LAST_SYNCED_TIME", System.currentTimeMillis());
               dObj.updateRow(r);
               CommonUtil.getPersistence(new boolean[0]).update(dObj);
            }

            CommonUtil.getPersistence(new boolean[0]).update(dObj);
         }
      } catch (Exception var15) {
         out.log(Level.WARNING, Arrays.toString((Object[])var15.getStackTrace()));
      }
   }

   public static String addAppLink(String apps, String users) throws Exception {
      String pushApp = "true";
      DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMDeviceVsApp", (Criteria)null);
      String[] appsArray = apps.split(",");
      String[] usersArray = users.split(",");

      for (int i = 0; i < appsArray.length; i++) {
         for (int j = 0; j < usersArray.length; j++) {
            Criteria criteria = new Criteria(Column.getColumn("ADSMPMDeviceVsApp", "APP_ID"), appsArray[i], 0);
            criteria = criteria.and(new Criteria(Column.getColumn("ADSMPMDeviceVsApp", "DEVICE_ID"), usersArray[j], 0));
            dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMDeviceVsApp", criteria);
            Iterator<?> it = dObj.getRows("ADSMPMDeviceVsApp");
            if (!it.hasNext()) {
               Row r = new Row("ADSMPMDeviceVsApp");
               r.set("APP_ID", appsArray[i]);
               r.set("DEVICE_ID", usersArray[j]);
               r.set("STATUS", "Queued");
               r.set("LAST_SYNCED_TIME", System.currentTimeMillis());
               r.set("LAST_MODIFIED_TIME", 0L);
               dObj.addRow(r);
            } else {
               Row r = (Row)it.next();
               String status = (String)r.get("STATUS");
               if (status.equals("Managed") || status.equals("AppAlreadyInstalled")) {
                  pushApp = "false";
               }
            }

            CommonUtil.getPersistence(new boolean[0]).update(dObj);
         }
      }

      return pushApp;
   }

   public static void removeAppLink(String appID, String deviceID) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMPMDeviceVsApp", "APP_ID"), appID, 0, false);
         crit.and(new Criteria(Column.getColumn("ADSMPMDeviceVsApp", "DEVICE_ID"), deviceID, 0, false));
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMDeviceVsApp", crit);
         dObj.deleteRow(dObj.getFirstRow("ADSMPMDeviceVsApp"));
         CommonUtil.getPersistence(new boolean[0]).update(dObj);
      } catch (Exception var4) {
         out.log(Level.WARNING, Arrays.toString((Object[])var4.getStackTrace()));
      }
   }

   public static JSONObject getAppDetails(String uniqueID) {
      JSONObject retValues = new JSONObject();

      try {
         Criteria appCrit = new Criteria(Column.getColumn("ADSMPMApplications", "APP_STORE_ID"), Long.parseLong(uniqueID), 0);
         appCrit = appCrit.or(new Criteria(Column.getColumn("ADSMPMApplications", "APP_ID"), Long.parseLong(uniqueID), 0));
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMApplications", appCrit);
         Iterator<?> it = dObj.getRows("ADSMPMApplications");
         if (it.hasNext()) {
            Row r = (Row)it.next();
            retValues.put("APP_ID", ((Long)r.get("APP_ID")).toString());
            retValues.put("APP_NAME", (String)r.get("APP_NAME"));
            retValues.put("APP_STORE_ID", ((Long)r.get("APP_STORE_ID")).toString());
            retValues.put("BUNDLE_ID", (String)r.get("BUNDLE_ID"));
            retValues.put("PLATFORM", (String)r.get("PLATFORM"));
         }
      } catch (Exception var6) {
         out.log(Level.WARNING, Arrays.toString((Object[])var6.getStackTrace()));
      }

      return retValues;
   }

   public static JSONObject syncAll() throws Exception {
      JSONObject status = new JSONObject();
      Connection connection = null;
      DataSet dataSet = null;

      JSONObject response;
      try {
         boolean isExternalMDMServer = IOSProfileConfigHandler.isExternalMDMServerConfigured();
         if (isExternalMDMServer) {
            ArrayList<String> deviceIDList = new ArrayList<>();
            DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMEnrolledDevices", (Criteria)null);
            if (!dataObject.isEmpty()) {
               Iterator it = dataObject.getRows("ADSMPMEnrolledDevices");

               while (it.hasNext()) {
                  deviceIDList.add(((Long)((Row)it.next()).get("DEVICE_ID")).toString());
               }
            }

            String[] deviceIDS = deviceIDList.toArray(new String[deviceIDList.size()]);
            response = PushManager.syncAppStatusExternalMDM(deviceIDS, null);
            if (response.has("sSTATUS")) {
               status.put("sSTATUS", "ads.installation.mdm.pushmanager_settings.app_status_update.success");
            } else {
               status.put("eSTATUS", "ads.installation.mdm.pushmanager_settings.app_status_update.error");
            }

            return status;
         }

         SelectQuery sqDevices = new SelectQueryImpl(Table.getTable("ADSMPMDeviceVsApp"));
         sqDevices.addSelectColumn(Column.getColumn("ADSMPMDeviceVsApp", "DEVICE_ID"));
         sqDevices.setDistinct(true);
         ArrayList<String> deviceIDListx = new ArrayList<>();
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sqDevices, connection);

         while (dataSet.next()) {
            String deviceId = ((Long)dataSet.getValue("DEVICE_ID")).toString();
            deviceIDListx.add(deviceId);
         }

         dataSet.close();
         if (deviceIDListx.size() != 0) {
            String[] deviceIDS = deviceIDListx.toArray(new String[deviceIDListx.size()]);
            PushManager.addPendingApps(new JSONArray().put("1"), deviceIDS, "SYNC");
            status = DeviceHandler.pushApps(deviceIDS);
            return status;
         }

         status.put("wSTATUS", "ads.configuration.mdm.push.no_devices");
         response = status;
      } catch (Exception var11) {
         status.put("eSTATUS", "ads.configuration.mdm.push.uid_error");
         out.log(Level.WARNING, Arrays.toString((Object[])var11.getStackTrace()));
         return status;
      } finally {
         if (dataSet != null) {
            dataSet.close();
         }

         if (connection != null) {
            connection.close();
         }
      }

      return response;
   }

   public static JSONObject syncAppsToDomain(String[] userNames, String domainName) {
      JSONObject status = new JSONObject();

      try {
         boolean isExternalMDMServer = IOSProfileConfigHandler.isExternalMDMServerConfigured();
         String[] deviceIds = DeviceHandler.getDeviceIds(userNames, domainName);
         if (!isExternalMDMServer) {
            PushManager.addPendingApps(new JSONArray().put("1"), deviceIds, "SYNC");
            status = DeviceHandler.pushApps(deviceIds);
         } else {
            String selectedUserTokens = DeviceHandler.getInstallationIDs(deviceIds);
            PushManager.updateExternalInstallationStatus(selectedUserTokens);
         }
      } catch (Exception var6) {
         out.log(Level.WARNING, Arrays.toString((Object[])var6.getStackTrace()));
      }

      return status;
   }

   public static JSONObject getI18NStatus(ADSResourceBundle rb, JSONObject jSTATUS) {
      JSONObject i18nStatus = new JSONObject();

      try {
         Iterator<?> it = jSTATUS.keys();
         if (it.hasNext()) {
            String key = (String)it.next();
            String status = rb.getString(jSTATUS.optString(key, null));
            i18nStatus.put(key, status);
         }
      } catch (Exception var6) {
         out.log(Level.WARNING, Arrays.toString((Object[])var6.getStackTrace()));
      }

      return i18nStatus;
   }

   public static int getAppInstalledCount() {
      try {
         Criteria ct = new Criteria(
            Column.getColumn("ADSMPMDeviceVsApp", "STATUS"),
            new String[]{"Managed", "AppAlreadyInstalled", "PromptingForUpdate", "PromptingForManagement", "Updating"},
            8
         );
         DataObject appDObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMDeviceVsApp", ct);
         return appDObj.size("ADSMPMDeviceVsApp");
      } catch (Exception var2) {
         out.log(Level.WARNING, Arrays.toString((Object[])var2.getStackTrace()));
         return 0;
      }
   }

   public static int getTotalAudits() {
      try {
         DataObject appDObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMTaskAuditing", (Criteria)null);
         return appDObj.size("ADSMPMTaskAuditing");
      } catch (Exception var1) {
         out.log(Level.WARNING, Arrays.toString((Object[])var1.getStackTrace()));
         return 0;
      }
   }
}
