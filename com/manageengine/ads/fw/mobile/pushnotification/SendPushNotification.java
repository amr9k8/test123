package com.manageengine.ads.fw.mobile.pushnotification;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class SendPushNotification implements PushNotificationConstants {
   private static final String[] MESSAGE_ATTRIBUTES = new String[]{"TITLE", "MESSAGE", "CUSTOM_ATTRIBUTES"};
   private static SendPushNotification handle;
   private static Logger logger = Logger.getLogger("ADSLogger");
   private int uniqueActivePNDeviceCount = 0;

   public static SendPushNotification getInstance() {
      if (handle == null) {
         handle = new SendPushNotification();
      }

      return handle;
   }

   public JSONObject sendBulkNotification(String subject, String pushText, JSONObject customAttribs, ArrayList mobUserList, String machineDomainNames) {
      JSONObject response = null;

      try {
         Long sentTime = System.currentTimeMillis();
         String serverResponse = this.sendBulkNotificationToPushServer(subject, pushText, customAttribs, mobUserList, machineDomainNames);
         response = handleResponse(serverResponse, sentTime, mobUserList);
         response.put("PN_SENT_DEVICE_COUNT", this.uniqueActivePNDeviceCount);
      } catch (Exception var9) {
         logger.log(Level.INFO, " ", (Throwable)var9);
      }

      return response;
   }

   public JSONObject sendBulkNotificationToDevices(
      String subject, String pushText, JSONObject customAttribs, ArrayList deviceIdsList, String machineDomainNames
   ) {
      JSONObject response = null;

      try {
         Long sentTime = System.currentTimeMillis();
         String serverResponse = this.sendBulkNotificationToPushServer(subject, pushText, customAttribs, deviceIdsList, machineDomainNames, true);
         response = handleResponse(serverResponse, sentTime, deviceIdsList);
         response.put("PN_SENT_DEVICE_COUNT", this.uniqueActivePNDeviceCount);
      } catch (Exception var9) {
         logger.log(Level.INFO, " ", (Throwable)var9);
      }

      return response;
   }

   public JSONObject sendNotification(Long[] loginIds, JSONObject pnUserProps, ArrayList mobUserList, String machineDomainNames) {
      JSONObject response = null;

      try {
         Long sentTime = System.currentTimeMillis();
         String serverResponse = this.sendNotificationToPushServer(loginIds, pnUserProps, mobUserList, machineDomainNames);
         response = handleResponse(serverResponse, sentTime, mobUserList);
         response.put("PN_SENT_DEVICE_COUNT", this.uniqueActivePNDeviceCount);
      } catch (Exception var8) {
         logger.log(Level.INFO, " ", (Throwable)var8);
      }

      return response;
   }

   public static JSONObject handleResponse(String returnValue, Long sentTime, ArrayList mobUserList) {
      return handleResponse(returnValue, sentTime, mobUserList, false);
   }

   public static JSONObject handleResponse(String returnValue, Long sentTime, ArrayList mobUserList, boolean pnSentToDevices) {
      JSONArray notifiedUserList = new JSONArray();
      JSONObject notificationResponse = null;

      try {
         notificationResponse = new JSONObject();
         if (returnValue.equalsIgnoreCase("ERROR_CODE:80030NO")) {
            returnValue = "ads.push_notification.failure||ads.push_notification_failure.empty_pn_userlist";
         } else if (returnValue.equalsIgnoreCase("ERROR_CODE:80050NPN")) {
            returnValue = "ads.push_notification.failure||ads.push_notification_failure.empty_active_pn_userlist";
         } else if (returnValue.equalsIgnoreCase("ERROR_CODE:70040R") || returnValue.equalsIgnoreCase("ERROR_CODE:71143L")) {
            returnValue = "ads.push_notification.failure||ads.push_notification.server_internal_error";
         } else if (returnValue.equalsIgnoreCase("ERROR_CODE:70070NW")) {
            returnValue = "ads.push_notification.failure||ads.push_notification.url_error";
         } else if (returnValue.equalsIgnoreCase("SERVER_REACHING_ERROR")) {
            returnValue = "ads.push_notification.mpns_reaching_error";
         } else {
            Long deliveredTime = System.currentTimeMillis();
            JSONObject responseBody = new JSONObject(returnValue);
            logger.log(Level.FINEST, "Response Body =" + responseBody);
            JSONObject notificationStatus = new JSONObject(responseBody.get("STATUS_BLOCK") + "");
            String status = (String)notificationStatus.get("STATUS");
            notificationStatus.remove("STATUS");
            responseBody.remove("STATUS_BLOCK");
            if (status.equals("SUCCESS") || status.equals("ERROR_CODE:70050A")) {
               boolean bothFailed = true;
               Iterator keys = notificationStatus.keys();

               while (keys.hasNext()) {
                  String responsekey = (String)keys.next();
                  String providerName = getProviderName(responsekey + "");
                  if ((notificationStatus.get(responsekey) + "").equalsIgnoreCase("SUCCESS")) {
                     bothFailed = false;
                     JSONObject devicesDeliveryStatus = (JSONObject)responseBody.get(responsekey);
                     parseDeliveryCategories(devicesDeliveryStatus, sentTime, deliveredTime, providerName, notifiedUserList);
                  } else {
                     notificationResponse.put(
                        responsekey + "_AUTHENTICATION_FAILURE",
                        PNEnrollmentHandler.getAuthenticationFailureMsg(responsekey + "", notificationStatus.get(responsekey) + "")
                     );
                     if (mobUserList != null && mobUserList.size() != 0) {
                        List<String> filteredMobUserList = null;
                        if (pnSentToDevices) {
                           filteredMobUserList = PNEnrollmentHandler.filterProviderBasedDevices(mobUserList, responsekey, "DEVICE_INSTALLATION_ID");
                        } else {
                           filteredMobUserList = PNEnrollmentHandler.filterProviderBasedDevices(mobUserList, responsekey);
                        }

                        if (filteredMobUserList != null) {
                           generateDeliveryReport(
                              filteredMobUserList,
                              PNEnrollmentHandler.getNotificationStatusFailureMsg(notificationStatus.get(responsekey) + ""),
                              null,
                              sentTime,
                              deliveredTime,
                              providerName,
                              notifiedUserList
                           );
                        }
                     }
                  }
               }

               returnValue = "success";
               int len = notificationStatus.length();
               if (bothFailed) {
                  returnValue = "ads.push_notification.failure||ads.push_notification.authentication_failure||ads.push_notification.verify_proxy";
               }

               notificationResponse.put("DELIVERY_DETAILS", notifiedUserList);
            } else if (status.equals("ERROR_CODE:70080BL")) {
               returnValue = "ads.push_notification.failure||ads.push_notification.failure_block";
            } else if (status.equals("ERROR_CODE:70030P")) {
               returnValue = "ads.push_notification.failure||ads.push_notification.profile_mismatch";
            } else if (status.equals("WAITING")) {
               returnValue = "ads.push_notification.push_enable.request_being_waiting";
            } else if (status.equals("INACTIVE")) {
               returnValue = "ads.push_notification.push_enable.inactive_mode";
            } else if (status.equals("ERROR_CODE:70010U")) {
               returnValue = "ads.push_notification.failure||ads.push_notification.request_expired";
            } else if (status.equals("ERROR_CODE:7000T")) {
               returnValue = "ads.push_notification.failure||ads.push_notification.limit_exceed";
            } else if (status.equals("ERROR_CODE:70020I")) {
               returnValue = "ads.push_notification.failure||ads.push_notification.invalid_user";
            }

            if (status.equalsIgnoreCase("ERROR_CODE:70040R")) {
               returnValue = "ads.push_notification.failure||ads.push_notification.server_internal_error";
            }
         }

         notificationResponse.put("STATUS", returnValue);
      } catch (JSONException var15) {
         logger.log(Level.INFO, " ", (Throwable)var15);
      } catch (Exception var16) {
         logger.log(Level.INFO, " ", (Throwable)var16);
      }

      return notificationResponse;
   }

   private static void parseDeliveryCategories(JSONObject deviceReport, Long sentTime, Long deliveredTime, String providerName, JSONArray notifiedUserList) {
      try {
         JSONArray successfulDevices = deviceReport.getJSONArray("SUCCESSFUL_DEVICES");
         if (successfulDevices.length() > 0) {
            List<String> androidTargets = convertJSONArray2List(successfulDevices);
            generateDeliveryReport(androidTargets, "ads.push_notification.pn_sent_success_txt", null, sentTime, deliveredTime, providerName, notifiedUserList);
         }

         JSONObject failureDevices = (JSONObject)deviceReport.get("FAILURE_DEVICES");
         if (failureDevices.length() > 0) {
            String[] failureDevicesKeys = getJSONKeys(failureDevices);
            List<String> failureTokens = convertJSONObject2List(failureDevices);
            if (failureTokens != null) {
               generateDeliveryReport(failureTokens, "", failureDevices, sentTime, deliveredTime, providerName, notifiedUserList);
               List<String> invalidDevices = filterInvalidDevices(failureDevices);
               PNEnrollmentHandler.deactivateUninstalledDevices(invalidDevices);
            }
         }

         JSONObject expiredDevices = (JSONObject)deviceReport.get("EXPIRED_DEVICES");
         if (expiredDevices.length() > 0) {
            List<String> expiredDeviceTokens = convertJSONObject2List(expiredDevices);
            if (expiredDeviceTokens != null) {
               PNEnrollmentHandler.updateCanonicalIds(expiredDeviceTokens, expiredDevices);
            }
         }
      } catch (Exception var10) {
         logger.log(Level.INFO, " ", (Throwable)var10);
      }
   }

   private static List<String> filterInvalidDevices(JSONObject failureDevicesTokens) throws Exception {
      List<String> invalidDevices = new ArrayList<>();
      Iterator it = failureDevicesTokens.keys();

      while (it.hasNext()) {
         String token = (String)it.next();
         if (failureDevicesTokens.optString(token).equals("InvalidRegistration")
            || failureDevicesTokens.optString(token).equals("NotRegistered")
            || failureDevicesTokens.optString(token).contains("eSTATUS")) {
            invalidDevices.add(token);
         }
      }

      return invalidDevices;
   }

   private static void generateDeliveryReport(
      List<String> appTokens, String status, JSONObject failureTokens, Long sentTime, Long deliveredTime, String providerName, JSONArray notifiedUserList
   ) throws Exception {
      JSONArray userProps = PNEnrollmentHandler.getUserList(appTokens);
      int length = appTokens.size();

      for (int i = 0; i < length; i++) {
         String mDeviceToken = appTokens.get(i) + "";
         JSONObject p = (JSONObject)userProps.get(i);
         if (failureTokens != null) {
            if (failureTokens.optString(mDeviceToken).equals("InvalidRegistration")) {
               status = "ads.push_notification.push_invalid_device_token";
            } else if (failureTokens.optString(mDeviceToken).equals("NotRegistered")) {
               status = "ads.push_notification.push_not_registered_device";
            } else if (failureTokens.optString(mDeviceToken).contains("eSTATUS")) {
               status = "ads.push_notification.failure";
            }
         }

         p.put("DEVICE_TOKEN", mDeviceToken);
         p.put("STATUS", status);
         p.put("SENT_TIME", sentTime);
         p.put("DELIVERED_TIME", deliveredTime);
         p.put("PROVIDER_NAME", providerName);
         notifiedUserList.put(p);
      }
   }

   private static List<String> convertJSONArray2List(JSONArray inputArray) throws Exception {
      List<String> outputList = new ArrayList<>();
      int length = inputArray.length();

      for (int i = 0; i < length; i++) {
         outputList.add(inputArray.optString(i).toString());
      }

      return outputList;
   }

   private static List<String> convertJSONObject2List(JSONObject failureTokens) throws Exception {
      String[] failureTokensKeys = getJSONKeys(failureTokens);
      return failureTokensKeys == null ? null : Arrays.asList(failureTokensKeys);
   }

   public static String getProviderName(String providerKey) {
      String providerName = "";

      try {
         String[] keys = providerKey.split("-");
         providerName = keys[1];
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }

      return providerName;
   }

   public static String[] getJSONKeys(JSONObject dataObj) {
      try {
         if (dataObj != null) {
            JSONArray keyNames = dataObj.names();
            int len = keyNames.length();
            String[] keys = new String[len];

            for (int i = 0; i < len; i++) {
               keys[i] = (String)keyNames.get(i);
            }

            return keys;
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return null;
   }

   public static Boolean isCorrectMsgFormat(JSONObject messageBody) {
      try {
         int length = MESSAGE_ATTRIBUTES.length - 1;

         for (int i = 0; i < length; i++) {
            if (!messageBody.has(MESSAGE_ATTRIBUTES[i])) {
               return false;
            }
         }

         JSONArray attributes = messageBody.names();
         int attLen = attributes.length();
         if (attLen > length + 1) {
            return false;
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }

      return true;
   }

   public String sendBulkNotificationToPushServer(String subject, String pushText, JSONObject customAttribs, ArrayList mobUserList, String machineDomainNames) {
      return this.sendBulkNotificationToPushServer(subject, pushText, customAttribs, mobUserList, machineDomainNames, false);
   }

   public String sendBulkNotificationToPushServer(
      String subject, String pushText, JSONObject customAttribs, ArrayList mobUserList, String machineDomainNames, boolean sendPNToDevices
   ) {
      String response = null;
      JSONObject platformBasedDataObject = null;
      platformBasedDataObject = new JSONObject();
      JSONArray providerBasedDeviceToken = null;

      try {
         JSONArray mobileData = null;
         if (!sendPNToDevices) {
            mobileData = PNEnrollmentHandler.getAppData(mobUserList);
         } else {
            mobileData = PNEnrollmentHandler.getAppDataForDevice(mobUserList);
         }

         if (mobileData == null) {
            return "ERROR_CODE:80050NPN";
         }

         this.uniqueActivePNDeviceCount = PNEnrollmentHandler.getUniqueLoginIdCount(mobileData);
         int deviceCount = mobileData.length();
         JSONObject messageBody = PNEnrollmentHandler.getMessageBody(subject, pushText, customAttribs);
         if (messageBody == null) {
            return "INCORRECT_MSG_FORMAT";
         }

         for (int i = 0; i < mobileData.length(); i++) {
            try {
               JSONObject mobileDeviceDataObject = mobileData.getJSONObject(i);
               if (mobileDeviceDataObject != null) {
                  String appToken = null;
                  String bundleId = null;
                  appToken = mobileDeviceDataObject.optString("MAPP_TOKEN", null);
                  bundleId = mobileDeviceDataObject.optString("MAPP_BUNDLE_ID", null);
                  if (!platformBasedDataObject.has(bundleId)) {
                     providerBasedDeviceToken = new JSONArray();
                  } else {
                     providerBasedDeviceToken = (JSONArray)platformBasedDataObject.get(bundleId);
                  }

                  providerBasedDeviceToken.put(appToken);
                  platformBasedDataObject.put(bundleId, providerBasedDeviceToken);
               }
            } catch (Exception var17) {
               logger.log(Level.INFO, " ", (Throwable)var17);
            }
         }

         if (isCorrectMsgFormat(messageBody)) {
            PNServiceProviderInterface notificationObj = PNEnrollmentHandler.getServiceProviderInstance();
            response = notificationObj.sendSingleMsgNotification(platformBasedDataObject, messageBody, deviceCount, machineDomainNames);
         } else {
            response = "INCORRECT_MSG_FORMAT";
         }
      } catch (Exception var18) {
         logger.log(Level.INFO, " ", (Throwable)var18);
      }

      return response;
   }

   public String sendNotificationToPushServer(Long[] loginIds, JSONObject pnUserProps, ArrayList mobUserList, String machineDomainNames) {
      String response = null;
      JSONObject platformBasedDataObject = null;
      platformBasedDataObject = new JSONObject();
      JSONArray providerBasedDeviceToken = null;
      JSONArray mobileData = PNEnrollmentHandler.getAppData(loginIds);
      if (mobileData == null) {
         return "ERROR_CODE:80050NPN";
      } else {
         this.uniqueActivePNDeviceCount = PNEnrollmentHandler.getUniqueLoginIdCount(mobileData);
         int deviceCount = mobileData.length();

         for (int i = 0; i < mobileData.length(); i++) {
            try {
               JSONObject mobileDeviceDataObject = mobileData.getJSONObject(i);
               if (mobileDeviceDataObject != null) {
                  String appToken = null;
                  String bundleId = null;
                  String loginId = null;
                  appToken = mobileDeviceDataObject.optString("MAPP_TOKEN", null);
                  bundleId = mobileDeviceDataObject.optString("MAPP_BUNDLE_ID", null);
                  loginId = mobileDeviceDataObject.optString("LOGIN_ID", null);
                  JSONObject messageBody = pnUserProps.getJSONObject(loginId);
                  if (messageBody.has("EXEMPTED_DEVICE_TOKEN")) {
                     String exemptedDeviceTokens = messageBody.getJSONArray("EXEMPTED_DEVICE_TOKEN").toString();
                     if (exemptedDeviceTokens.contains(appToken)) {
                        continue;
                     }
                  }

                  if (!platformBasedDataObject.has(bundleId)) {
                     providerBasedDeviceToken = new JSONArray();
                  } else {
                     providerBasedDeviceToken = (JSONArray)platformBasedDataObject.get(bundleId);
                  }

                  JSONObject perUserPayload = new JSONObject();
                  perUserPayload.put("MAPP_TOKEN", appToken);
                  perUserPayload.put("MESSAGE_BODY", messageBody);
                  providerBasedDeviceToken.put(perUserPayload);
                  platformBasedDataObject.put(bundleId, providerBasedDeviceToken);
               }
            } catch (Exception var18) {
               logger.log(Level.INFO, " ", (Throwable)var18);
            }
         }

         try {
            PNServiceProviderInterface notificationObj = PNEnrollmentHandler.getServiceProviderInstance();
            response = notificationObj.sendPerDeviceMsgNotification(platformBasedDataObject, deviceCount, machineDomainNames);
         } catch (Exception var17) {
            logger.log(Level.INFO, " ", (Throwable)var17);
         }

         return response;
      }
   }
}
