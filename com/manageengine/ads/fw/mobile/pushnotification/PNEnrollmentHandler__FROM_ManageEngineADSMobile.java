package com.manageengine.ads.fw.mobile.pushnotification;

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
import com.manageengine.ads.fw.util.CommonUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class PNEnrollmentHandler implements PushNotificationConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static Boolean enrollDevice(
      Long loginId, String oldAppToken, String newAppToken, String platform, String deviceUniqueId, String deviceModel, String osVersion, String appBundleId
   ) {
      Boolean mDeviceEnrolled = false;

      try {
         Criteria appTokenMatchCrit = new Criteria(Column.getColumn("ADSMobileRegistration", "MAPP_TOKEN"), oldAppToken, 0);
         DataObject appRegdataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMobileRegistration", appTokenMatchCrit);
         Iterator appRegistrationIterator = appRegdataObject.getRows("ADSMobileRegistration");
         if (appRegistrationIterator.hasNext()) {
            Row oldAppRegRow = (Row)appRegistrationIterator.next();
            oldAppRegRow.set("LOGIN_ID", loginId);
            oldAppRegRow.set("MAPP_TOKEN", newAppToken);
            oldAppRegRow.set("MAPP_ID", oldAppRegRow.get("MAPP_ID"));
            oldAppRegRow.set("DEVICE_INSTALLATION_ID", deviceUniqueId);
            oldAppRegRow.set("MREG_TIME", System.currentTimeMillis());
            oldAppRegRow.set("DEVICE_MODEL", deviceModel);
            oldAppRegRow.set("DEVICE_OS_VERSION", osVersion);
            oldAppRegRow.set("MAPP_STATUS", "ads.push_notification.push_device_status.active");
            appRegdataObject.updateRow(oldAppRegRow);
            CommonUtil.getPersistence(new boolean[0]).update(appRegdataObject);
            mDeviceEnrolled = true;
         } else {
            Criteria platformCrit = new Criteria(Column.getColumn("ADSMobileApplications", "MAPP_PLATFORM"), platform, 0);
            Criteria bundleIdCrit = new Criteria(Column.getColumn("ADSMobileApplications", "MAPP_BUNDLE_ID"), appBundleId, 0);
            platformCrit = platformCrit.and(bundleIdCrit);
            DataObject mobAppDataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMobileApplications", platformCrit);
            Row appDetRow = mobAppDataObject.getFirstRow("ADSMobileApplications");
            logger.log(Level.INFO, "TABLE New entry");
            DataObject appRegistrationObject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
            Row newAppRegRow = new Row("ADSMobileRegistration");
            newAppRegRow.set("LOGIN_ID", loginId);
            newAppRegRow.set("MAPP_ID", appDetRow.get("MAPP_ID"));
            newAppRegRow.set("MAPP_TOKEN", newAppToken);
            newAppRegRow.set("DEVICE_INSTALLATION_ID", deviceUniqueId);
            newAppRegRow.set("MREG_TIME", System.currentTimeMillis());
            newAppRegRow.set("DEVICE_MODEL", deviceModel);
            newAppRegRow.set("DEVICE_OS_VERSION", osVersion);
            newAppRegRow.set("MAPP_STATUS", "ads.push_notification.push_device_status.active");
            appRegistrationObject.addRow(newAppRegRow);
            CommonUtil.getPersistence(new boolean[0]).add(appRegistrationObject);
            mDeviceEnrolled = true;
         }
      } catch (Exception var18) {
         logger.log(Level.INFO, " ", (Throwable)var18);
         logger.log(Level.INFO, "TABLE exception throws");
      }

      return mDeviceEnrolled;
   }

   public static Boolean isPushConfigured(String oldAppToken, String newAppToken) {
      Long loginId = null;
      Boolean isPushConfiguredFlag = true;

      try {
         if (newAppToken == null || newAppToken.equals("")) {
            return true;
         }

         Criteria appTokenMatchCrit = new Criteria(Column.getColumn("ADSMobileRegistration", "MAPP_TOKEN"), oldAppToken, 0);
         DataObject appRegdataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMobileRegistration", appTokenMatchCrit);
         if (appRegdataObject.isEmpty()) {
            isPushConfiguredFlag = false;
         } else {
            Iterator regDetIterator = appRegdataObject.getRows("ADSMobileRegistration");
            if (regDetIterator.hasNext()) {
               Row appRegistrationRow = (Row)regDetIterator.next();
               String status = appRegistrationRow.get("MAPP_STATUS").toString();
               if (!oldAppToken.equals(newAppToken) || status.equals("ads.push_notification.push_device_status.inactive")) {
                  appRegistrationRow.set("MAPP_STATUS", "ads.push_notification.push_device_status.active");
                  appRegistrationRow.set("MAPP_TOKEN", newAppToken);
                  appRegdataObject.updateRow(appRegistrationRow);
                  CommonUtil.getPersistence(new boolean[0]).update(appRegdataObject);
               }
            }
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, " ", (Throwable)var9);
      }

      logger.log(Level.INFO, "PushNotification isPushConfigured:" + isPushConfiguredFlag);
      return isPushConfiguredFlag;
   }

   public static void removeOldTokenEntry(String deviceUniqueId) {
      try {
         if (isDeviceRegistered(deviceUniqueId)) {
            DataObject appRegdataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMobileRegistration", (Criteria)null);
            Criteria removeCriteria = new Criteria(new Column("ADSMobileRegistration", "DEVICE_INSTALLATION_ID"), deviceUniqueId, 0);
            appRegdataObject.deleteRows("ADSMobileRegistration", removeCriteria);
            CommonUtil.getPersistence(new boolean[0]).update(appRegdataObject);
            logger.log(Level.INFO, " Entry Deleted for IMEI=" + deviceUniqueId);
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
         logger.log(Level.INFO, "TABLE exception throws in Deleting row");
      }
   }

   public static boolean isUserConfigPN(Long loginID) {
      boolean userConfigPN = false;

      try {
         Criteria loginIdMatchCrit = new Criteria(new Column("ADSMobileRegistration", "LOGIN_ID"), loginID, 0);
         DataObject appRegdataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMobileRegistration", loginIdMatchCrit);
         if (!appRegdataObject.isEmpty()) {
            userConfigPN = true;
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }

      return userConfigPN;
   }

   public static boolean isDeviceRegistered(String deviceUniqueId) {
      boolean deviceExistence = false;

      try {
         Criteria deviceIdMatchCrit = new Criteria(new Column("ADSMobileRegistration", "DEVICE_INSTALLATION_ID"), deviceUniqueId, 0);
         DataObject appRegdataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMobileRegistration", deviceIdMatchCrit);
         if (!appRegdataObject.isEmpty()) {
            deviceExistence = true;
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }

      return deviceExistence;
   }

   public static boolean updatePushConfigure(Long currentLoginID, String appToken) {
      Long loginID = null;
      boolean newUser = false;

      try {
         Criteria appTokenMatchCrit = new Criteria(new Column("ADSMobileRegistration", "MAPP_TOKEN"), appToken, 0);
         DataObject appRegdataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMobileRegistration", appTokenMatchCrit);
         Iterator appRegIterator = appRegdataObject.getRows("ADSMobileRegistration");
         if (appRegIterator.hasNext()) {
            Row appRegistrationRow = (Row)appRegIterator.next();
            loginID = (Long)appRegistrationRow.get("LOGIN_ID");
            if (loginID.compareTo(currentLoginID) != 0) {
               newUser = true;
               appRegistrationRow.set("LOGIN_ID", currentLoginID);
            }

            appRegdataObject.updateRow(appRegistrationRow);
         }

         CommonUtil.getPersistence(new boolean[0]).update(appRegdataObject);
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception: updatePushConfigure -" + var8.getMessage());
         logger.log(Level.INFO, " ", (Throwable)var8);
      }

      return newUser;
   }

   public static JSONArray getAppData(Long loginId) {
      Criteria loginIdMatchCrit = new Criteria(Column.getColumn("ADSMobileRegistration", "LOGIN_ID"), loginId, 0);
      Criteria activeDeviceOnly = new Criteria(Column.getColumn("ADSMobileRegistration", "MAPP_STATUS"), "ads.push_notification.push_device_status.active", 0);
      loginIdMatchCrit = loginIdMatchCrit.and(activeDeviceOnly);
      return getPushConfigMobileData(loginIdMatchCrit);
   }

   public static JSONArray getAppData(Long[] loginIds) {
      Criteria loginIdsMatchCrit = new Criteria(Column.getColumn("ADSMobileRegistration", "LOGIN_ID"), loginIds, 8);
      Criteria activeDeviceOnly = new Criteria(Column.getColumn("ADSMobileRegistration", "MAPP_STATUS"), "ads.push_notification.push_device_status.active", 0);
      loginIdsMatchCrit = loginIdsMatchCrit.and(activeDeviceOnly);
      return getPushConfigMobileData(loginIdsMatchCrit);
   }

   public static JSONArray getAppData(ArrayList mobUserList) {
      Long[] loginId = mobUserList.toArray(new Long[mobUserList.size()]);
      Criteria loginIdsMatchCrit = new Criteria(Column.getColumn("ADSMobileRegistration", "LOGIN_ID"), loginId, 8);
      Criteria activeDeviceOnly = new Criteria(Column.getColumn("ADSMobileRegistration", "MAPP_STATUS"), "ads.push_notification.push_device_status.active", 0);
      loginIdsMatchCrit = loginIdsMatchCrit.and(activeDeviceOnly);
      new Criteria(Column.getColumn("ADSMobileRegistration", "MAPP_TOKEN"), "", 1);
      return getPushConfigMobileData(loginIdsMatchCrit);
   }

   public static JSONArray getAppDataForDevice(ArrayList deviceList) {
      String[] deviceInstallationId = deviceList.toArray(new String[deviceList.size()]);
      Criteria deviceIdsMatchCri = new Criteria(Column.getColumn("ADSMobileRegistration", "DEVICE_INSTALLATION_ID"), deviceInstallationId, 8);
      Criteria activeDeviceOnly = new Criteria(Column.getColumn("ADSMobileRegistration", "MAPP_STATUS"), "ads.push_notification.push_device_status.active", 0);
      deviceIdsMatchCri = deviceIdsMatchCri.and(activeDeviceOnly);
      return getPushConfigMobileData(deviceIdsMatchCri);
   }

   public static JSONArray getPushConfigMobileData(Criteria retrievCrit) {
      JSONArray finalData = null;
      JSONObject fetchMobileDataObject = null;
      ArrayList tablesList = new ArrayList();
      tablesList.add("ADSMobileRegistration");
      tablesList.add("ADSMobileApplications");

      try {
         DataObject combinedTableObject = CommonUtil.getPersistence(new boolean[0]).get(tablesList, retrievCrit);
         if (!combinedTableObject.isEmpty()) {
            finalData = new JSONArray();
            Iterator regDetIterator = combinedTableObject.getRows("ADSMobileRegistration");

            while (regDetIterator.hasNext()) {
               Row appRegistrationRow = (Row)regDetIterator.next();
               fetchMobileDataObject = new JSONObject();
               fetchMobileDataObject.put("LOGIN_ID", appRegistrationRow.get("LOGIN_ID"));
               fetchMobileDataObject.put("MAPP_TOKEN", appRegistrationRow.get("MAPP_TOKEN"));
               Criteria appIdMatchCrit = new Criteria(Column.getColumn("ADSMobileApplications", "MAPP_ID"), appRegistrationRow.get("MAPP_ID"), 0);
               Row appDetRow = combinedTableObject.getRow("ADSMobileApplications", appIdMatchCrit);
               fetchMobileDataObject.put("MAPP_BUNDLE_ID", appDetRow.get("MAPP_BUNDLE_ID") + "-" + appDetRow.get("MAPP_PLATFORM"));
               finalData.put(fetchMobileDataObject);
            }

            logger.log(Level.INFO, "Mobile handler token length=" + finalData.length());
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, " ", (Throwable)var9);
      }

      if (finalData == null) {
         logger.log(Level.INFO, "No data found for Push notification");
      }

      return finalData;
   }

   public static PNServiceProviderInterface getServiceProviderInstance() throws Exception {
      String providerInterfaceClass = "";

      try {
         DataObject serviceProviderDataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSPNServiceProvider", (Criteria)null);
         if (!serviceProviderDataObject.isEmpty()) {
            Iterator providerIterator = serviceProviderDataObject.getRows("ADSPNServiceProvider");

            while (providerIterator.hasNext()) {
               Row providerDetRow = (Row)providerIterator.next();
               Boolean enabledService = (Boolean)providerDetRow.get("IS_ENABLED");
               if (enabledService) {
                  providerInterfaceClass = (String)providerDetRow.get("PN_IMPL_CLASS");
                  break;
               }
            }
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return (PNServiceProviderInterface)Class.forName(providerInterfaceClass).getConstructor(null).newInstance(null);
   }

   public static int getUniqueLoginIdCount(JSONArray mobileData) {
      ArrayList<Long> uniqueUserList = new ArrayList<>();

      for (int i = 0; i < mobileData.length(); i++) {
         Long loginId = null;

         try {
            JSONObject mobileDeviceDataObject = mobileData.getJSONObject(i);
            if (mobileDeviceDataObject != null) {
               loginId = mobileDeviceDataObject.getLong("LOGIN_ID");
            }
         } catch (Exception var6) {
            logger.log(Level.INFO, " ", (Throwable)var6);
         }

         int flag = 0;

         for (int j = 0; j < uniqueUserList.size() && !loginId.equals(uniqueUserList.get(j)); j++) {
            flag++;
         }

         if (flag == uniqueUserList.size()) {
            uniqueUserList.add(loginId);
         }
      }

      return uniqueUserList.size();
   }

   public static void deactivateUninstalledDevices(List<String> mUninstalledDevices) {
      String[] appTokens = mUninstalledDevices.toArray(new String[mUninstalledDevices.size()]);

      try {
         Criteria appTokensMatchCrit = new Criteria(new Column("ADSMobileRegistration", "MAPP_TOKEN"), appTokens, 8);
         UpdateQuery updateDeactivateDeviceQuery = new UpdateQueryImpl("ADSMobileRegistration");
         updateDeactivateDeviceQuery.setCriteria(appTokensMatchCrit);
         updateDeactivateDeviceQuery.setUpdateColumn("MAPP_STATUS", "ads.push_notification.push_device_status.inactive");
         CommonUtil.getPersistence(new boolean[0]).update(updateDeactivateDeviceQuery);
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
         logger.log(Level.INFO, "Exception throws at removing uninstalled devices entry");
      }
   }

   public static int getPushRegisteredDeviceCount(String criteriavalue) {
      DataSet dataset = null;
      Connection connection = null;

      int var9;
      try {
         Table table = new Table("ADSMobileRegistration");
         Criteria criteria = null;
         if (!criteriavalue.equals("")) {
            criteria = new Criteria(new Column("ADSMobileApplications", "MAPP_PLATFORM"), criteriavalue, 0);
         }

         SelectQuery sq = new SelectQueryImpl(table);
         sq.addJoin(
            new Join(Table.getTable("ADSMobileRegistration"), Table.getTable("ADSMobileApplications"), new String[]{"MAPP_ID"}, new String[]{"MAPP_ID"}, 2)
         );
         Column countColumn = Column.getColumn(null, "*");
         sq.addSelectColumn(countColumn.count());
         sq.setCriteria(criteria);
         RelationalAPI relational = RelationalAPI.getInstance();
         connection = relational.getConnection();
         dataset = relational.executeQuery(sq, connection);
         if (!dataset.next()) {
            return 0;
         }

         int count = Integer.parseInt(dataset.getValue(1) + "");
         var9 = count;
      } catch (Exception var20) {
         logger.log(Level.INFO, " ", (Throwable)var20);
         return 0;
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }

            if (dataset != null) {
               dataset.close();
            }
         } catch (Exception var19) {
            logger.log(Level.INFO, " ", (Throwable)var19);
         }
      }

      return var9;
   }

   public static void updateCanonicalIds(List<String> expiredDeviceTokens, JSONObject expiredDevices) {
      int length = expiredDeviceTokens.size();

      for (int index = 0; index < length; index++) {
         try {
            String oldToken = expiredDeviceTokens.get(index).toString();
            String newToken = expiredDevices.optString(oldToken, null);
            Criteria oldTokenMatchCrit = new Criteria(new Column("ADSMobileRegistration", "MAPP_TOKEN"), oldToken, 0);
            DataObject appRegdataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMobileRegistration", oldTokenMatchCrit);
            Iterator regDetIterator = appRegdataObject.getRows("ADSMobileRegistration");
            if (regDetIterator.hasNext()) {
               Row appRegistrationRow = (Row)regDetIterator.next();
               appRegistrationRow.set("MAPP_TOKEN", newToken);
               appRegdataObject.updateRow(appRegistrationRow);
            }

            CommonUtil.getPersistence(new boolean[0]).update(appRegdataObject);
         } catch (Exception var10) {
            logger.log(Level.INFO, "Error at canonical ID updation ");
            var10.printStackTrace();
         }
      }
   }

   public static JSONArray getUserList(List<String> tokenList) {
      JSONArray userList = new JSONArray();

      try {
         int size = tokenList.size();
         String[] deviceTokens = tokenList.toArray(new String[size]);
         Criteria deviceTokensMatchCrit = new Criteria(Column.getColumn("ADSMobileRegistration", "MAPP_TOKEN"), deviceTokens, 8);
         DataObject pushConfigDataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMobileRegistration", deviceTokensMatchCrit);
         Iterator mobileRegTableIterator = pushConfigDataObj.getRows("ADSMobileRegistration");

         while (mobileRegTableIterator.hasNext()) {
            Row mobileRegRow = (Row)mobileRegTableIterator.next();
            Long loginId = (Long)mobileRegRow.get("LOGIN_ID");
            String model = (String)mobileRegRow.get("DEVICE_MODEL");
            Criteria loginIdMatchCrit = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), loginId, 0);
            DataObject aaaLoginDataObj = CommonUtil.getPersistence(new boolean[0]).get("AaaLogin", loginIdMatchCrit);
            Iterator aaaLoginTableIterator = aaaLoginDataObj.getRows("AaaLogin");

            while (aaaLoginTableIterator.hasNext()) {
               JSONObject userProp = new JSONObject();
               Row aaaLoginRow = (Row)aaaLoginTableIterator.next();
               userProp.put("NAME", (String)aaaLoginRow.get("NAME"));
               userProp.put("DOMAIN_NAME", (String)aaaLoginRow.get("DOMAINNAME"));
               userProp.put("DEVICE_MODEL", model);
               userList.put(userProp);
            }
         }
      } catch (Exception var15) {
         logger.log(Level.INFO, "TABLE getlogin EXCEPTION .." + var15);
      }

      return userList;
   }

   public static List<String> filterProviderBasedDevices(ArrayList mobUserList, String providerKey) {
      return filterProviderBasedDevices(mobUserList, providerKey, "LOGIN_ID");
   }

   public static List<String> filterProviderBasedDevices(ArrayList mobUserList, String providerKey, String columnName) {
      List<String> deviceTokens = null;

      try {
         String[] keys = providerKey.split("-");
         String platformName = keys[1];
         Criteria platformCrit = new Criteria(Column.getColumn("ADSMobileApplications", "MAPP_PLATFORM"), platformName, 0);
         DataObject applicationDataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMobileApplications", platformCrit);
         if (!applicationDataObj.isEmpty()) {
            Row firstAppDet = applicationDataObj.getFirstRow("ADSMobileApplications");
            int platformid = Integer.parseInt(String.valueOf(firstAppDet.get("MAPP_ID")));
            Long[] loginIds = mobUserList.toArray(new Long[mobUserList.size()]);
            Criteria loginIdsMatchCrit = new Criteria(Column.getColumn("ADSMobileRegistration", columnName), loginIds, 8);
            Criteria appIdCrit = new Criteria(Column.getColumn("ADSMobileRegistration", "MAPP_ID"), platformid, 0);
            loginIdsMatchCrit = loginIdsMatchCrit.and(appIdCrit);
            DataObject pushConfigDataObj = CommonUtil.getPersistenceLite().get("ADSMobileRegistration", loginIdsMatchCrit);
            if (!pushConfigDataObj.isEmpty()) {
               deviceTokens = new ArrayList<>();
               Iterator regDetIterator = pushConfigDataObj.getRows("ADSMobileRegistration");

               while (regDetIterator.hasNext()) {
                  Row appRegistrationRow = (Row)regDetIterator.next();
                  deviceTokens.add(appRegistrationRow.get("MAPP_TOKEN").toString());
               }
            }
         }
      } catch (Exception var16) {
         logger.log(Level.INFO, " ", (Throwable)var16);
      }

      return deviceTokens;
   }

   public static String getAuthenticationFailureMsg(String providerKey, String errorCode) {
      JSONObject failureStatusMsg = null;
      String status = "";

      try {
         failureStatusMsg = new JSONObject(
            "{\"ANDROID\":{\"ERROR_CODE:70050A\":\"ads.push_notification.android_authentication_failure\",\"ERROR_CODE:70050CF\":\"ads.push_notification.android_push_certificate_failed\",\"ERROR_CODE:70050PF\":\"ads.push_notification.android_server_communication_failure\"},\"IOS\":{\"ERROR_CODE:70050A\":\"ads.push_notification.ios_authentication_failure\",\"ERROR_CODE:70050CF\":\"ads.push_notification.ios_push_certificate_failed\",\"ERROR_CODE:70050PF\":\"ads.push_notification.ios_server_communication_failure\"}  }"
         );
         String[] keys = providerKey.split("-");
         String platformName = keys[1];
         return failureStatusMsg.getJSONObject(platformName).optString(errorCode, null);
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
         return status;
      }
   }

   public static JSONObject getMessageBody(String title, String message, JSONObject customAttribs) throws Exception {
      int messageLen = message.getBytes().length;
      int titleLen = title.getBytes().length;
      JSONObject messageBody = new JSONObject();
      String truncatedMsg = truncateMsgAsCriteria(message, title, customAttribs);
      messageBody.put("MESSAGE", truncatedMsg);
      if (messageLen < titleLen) {
         messageBody.put("TITLE", truncateMsgAsCriteria(title, truncatedMsg, customAttribs));
      } else {
         messageBody.put("TITLE", title);
      }

      messageBody.put("CUSTOM_ATTRIBUTES", customAttribs);
      return messageBody;
   }

   public static String truncateMsgAsCriteria(String message, String title, JSONObject customAttribs) throws Exception {
      JSONObject payLoad = new JSONObject();
      JSONObject alert = new JSONObject();
      alert.put("body", message);
      alert.put("title", title);
      Iterator it = customAttribs.keys();

      while (it.hasNext()) {
         String key = (String)it.next();
         alert.put(key, customAttribs.optString(key, null));
      }

      payLoad.put("aps", new JSONObject().put("alert", alert));
      return truncatePayloadMsg(payLoad);
   }

   public static String truncatePayloadMsg(JSONObject payload) throws Exception {
      JSONObject aps = payload.getJSONObject("aps");
      int occupiedLen = payload.toString().getBytes().length;
      JSONObject alert = aps.getJSONObject("alert");
      String message = alert.optString("body", null);
      alert.remove("body");
      alert.put("body", "");
      aps.put("alert", alert);
      payload.put("aps", aps);
      byte[] originalMsgArr = message.getBytes();
      int len = originalMsgArr.length;
      int trimLen = occupiedLen - 256;
      String truncatedMsg;
      if (trimLen > 0) {
         len -= trimLen;
         if (len <= 0) {
            len = 20;
         }

         byte[] truncatedMsgArr = new byte[len];
         System.arraycopy(originalMsgArr, 0, truncatedMsgArr, 0, len);
         truncatedMsg = new String(truncatedMsgArr);
      } else {
         truncatedMsg = message;
      }

      return truncatedMsg;
   }

   public static String getNotificationStatusFailureMsg(String errorCode) {
      try {
         JSONObject notificationFailureMsg = new JSONObject(
            "{\"ERROR_CODE:70050A\":\"ads.common.push_notification_failed\",\"ERROR_CODE:70050CF\":\"ads.push_notification.push_certificate_failed\",\"ERROR_CODE:70050PF\":\"ads.push_notification.push_communication_failed\"  }"
         );
         return notificationFailureMsg.optString(errorCode, null);
      } catch (Exception var2) {
         logger.log(Level.INFO, " ", (Throwable)var2);
         return null;
      }
   }

   public static int getUniqueLoginIdCount(ArrayList mobUserList) {
      HashSet<Long> uniqueUsersArray = new HashSet<>();
      uniqueUsersArray.addAll(mobUserList);
      return uniqueUsersArray.size();
   }

   public static String getDeviceTokenFromDeviceId(String deviceToken) {
      try {
         JSONArray deviceTokens = getDeviceTokensFromDeviceIds(new String[]{deviceToken});
         if (deviceTokens != null) {
            return (String)deviceTokens.get(0);
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, " ", (Throwable)var2);
      }

      return null;
   }

   public static JSONArray getDeviceTokensFromDeviceIds(String[] deviceTokens) {
      try {
         if (deviceTokens == null || deviceTokens.length <= 0) {
            return null;
         }

         Criteria deviceTokensMatch = new Criteria(Column.getColumn("ADSMobileRegistration", "DEVICE_INSTALLATION_ID"), deviceTokens, 8);
         DataObject appRegdataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMobileRegistration", deviceTokensMatch);
         if (!appRegdataObject.isEmpty()) {
            JSONArray deviceTokensList = new JSONArray();
            Iterator regDetIterator = appRegdataObject.getRows("ADSMobileRegistration");

            while (regDetIterator.hasNext()) {
               Row appRegistrationRow = (Row)regDetIterator.next();
               deviceTokensList.put(appRegistrationRow.get("MAPP_TOKEN").toString());
            }

            return deviceTokensList;
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
      }

      return null;
   }

   public static void removeRegisteredToken(String token) {
      try {
         DataObject appRegdataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMobileRegistration", (Criteria)null);
         Criteria removeCriteria = new Criteria(new Column("ADSMobileRegistration", "MAPP_TOKEN"), token, 0);
         appRegdataObject.deleteRows("ADSMobileRegistration", removeCriteria);
         CommonUtil.getPersistence(new boolean[0]).update(appRegdataObject);
         logger.log(Level.INFO, " Entry Deleted for token=" + token);
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
         logger.log(Level.INFO, "TABLE exception throws in Deleting row");
      }
   }
}
