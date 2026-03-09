package com.manageengine.ads.fw.mobile.mobilemanager.mdm;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.eatthepath.pushy.apns.ApnsClient;
import com.eatthepath.pushy.apns.DeliveryPriority;
import com.eatthepath.pushy.apns.PushNotificationResponse;
import com.eatthepath.pushy.apns.PushType;
import com.eatthepath.pushy.apns.util.SimpleApnsPayloadBuilder;
import com.eatthepath.pushy.apns.util.SimpleApnsPushNotification;
import com.eatthepath.pushy.apns.util.concurrent.PushNotificationFuture;
import com.manageengine.ads.fw.api.CreatorV2API;
import com.manageengine.ads.fw.mobile.mobilemanager.profile.ios.IOSProfileConfigHandler;
import com.manageengine.ads.fw.mobile.mpns.ApnsClientProvider;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;
import sun.misc.BASE64Decoder;

public class PushManager {
   private static Logger out = Logger.getLogger(PushManager.class.getName());
   protected static final char[] HEXARRAY = "0123456789ABCDEF".toCharArray();

   public static String bytesToHex(byte[] bytes) {
      char[] hexChars = new char[bytes.length * 2];

      for (int j = 0; j < bytes.length; j++) {
         int v = bytes[j] & 255;
         hexChars[j * 2] = HEXARRAY[v >>> 4];
         hexChars[j * 2 + 1] = HEXARRAY[v & 15];
      }

      return new String(hexChars);
   }

   public static JSONObject getFirstApp(String installationID) {
      JSONObject retValues = new JSONObject();

      try {
         String deviceID = DeviceHandler.getDeviceDetails(installationID).optString("DEVICE_ID", null);
         DataObject pendingAppsObj = CommonUtil.getPersistence(new boolean[0])
            .get("ADSMPMPendingTasks", new Criteria(Column.getColumn("ADSMPMPendingTasks", "DEVICE_ID"), deviceID, 0, false));
         retValues.put("HASMORE", pendingAppsObj.size("ADSMPMPendingTasks") >= 2);
         Row r = pendingAppsObj.getFirstRow("ADSMPMPendingTasks");
         if (r != null) {
            String type = r.get("TASK").toString();
            if (!type.equals("SYNC")) {
               String bundleID = (String)r.get("BUNDLE_ID");
               retValues.put("BUNDLE_ID", bundleID);
            }

            String appID = r.get("APP_ID").toString();
            retValues.put("TASK", type);
            retValues.put("APP_ID", appID);
            retValues.put("DEVICE_ID", deviceID);
            out.log(Level.INFO, "Fetched task " + type + " for the device " + deviceID);
            Criteria crit = new Criteria(Column.getColumn("ADSMPMPendingTasks", "DEVICE_ID"), deviceID, 0);
            crit = crit.and(new Criteria(Column.getColumn("ADSMPMPendingTasks", "APP_ID"), appID, 0));
            crit = crit.and(new Criteria(Column.getColumn("ADSMPMPendingTasks", "TASK"), type, 0));
            CommonUtil.getPersistence(new boolean[0]).delete(r);
         }
      } catch (Exception var8) {
         out.log(Level.WARNING, Arrays.toString((Object[])var8.getStackTrace()));
      }

      return retValues;
   }

   public static void addPendingApps(JSONArray selectedApps, String[] selectedUsers, String type) {
      try {
         for (String deviceID : selectedUsers) {
            for (int i = 0; i < selectedApps.length(); i++) {
               JSONObject appDetails = new JSONObject();
               appDetails.put("DEVICE_ID", Long.parseLong(deviceID));
               appDetails.put("APP_ID", selectedApps.optString(i, null));
               appDetails.put("TASK", type);
               addPendingAppsToDB(appDetails);
            }
         }
      } catch (Exception var9) {
         out.log(Level.WARNING, Arrays.toString((Object[])var9.getStackTrace()));
      }
   }

   public static void addPendingAppsToDB(JSONObject appDetails) {
      try {
         DataObject deviceObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMPendingTasks", (Criteria)null);
         Row r = new Row("ADSMPMPendingTasks");
         r.set("DEVICE_ID", appDetails.get("DEVICE_ID"));
         r.set("APP_ID", Long.parseLong((String)appDetails.get("APP_ID")));
         if (appDetails.optString("TASK").equals("uninstall")) {
            r.set("BUNDLE_ID", ApplicationHandler.getAppDetails(appDetails.optString("APP_ID", null)).optString("BUNDLE_ID", null));
         }

         r.set("TASK", appDetails.get("TASK"));
         deviceObj.addRow(r);
         CommonUtil.getPersistence(new boolean[0]).update(deviceObj);
      } catch (Exception var3) {
         out.log(Level.WARNING, var3.getMessage() + " occured while Inserting into ADSMDMPendingTasks");
      }
   }

   public static JSONObject pushApplication(JSONArray uidTokens) throws Exception {
      JSONObject jSTATUS = new JSONObject();
      int notificationsToSend = uidTokens.length();

      try {
         String certPath = MDMConstants.MDM_CERTS_DIR + "PushCert.p12";
         String certPassword = IOSProfileConfigHandler.getUniqueID();
         if (certPassword == null) {
            jSTATUS.put("eSTATUS", "ads.configuration.mdm.push.uid_error");
            return jSTATUS;
         }

         JSONObject mpmApnsInfo = IOSProfileConfigHandler.getAPNSInfo(null);
         String bundleId = mpmApnsInfo.optString("CERTIFICATE_UID", null);
         if (bundleId == null) {
            throw new Exception("Bundle Id cannot be empty");
         }

         ApnsClientProvider mdmPushClientProvider = ApnsClientProvider.getMdmInstance(certPath, certPassword);
         ApnsClient mdmPushClient = mdmPushClientProvider.getClient();
         SimpleApnsPayloadBuilder simpleApnsPayloadBuilder = new SimpleApnsPayloadBuilder();
         ArrayList<PushNotificationFuture<SimpleApnsPushNotification, PushNotificationResponse<SimpleApnsPushNotification>>> pushedNotificationFutures = new ArrayList<>();

         for (int i = 0; i < uidTokens.length(); i++) {
            JSONObject uidToken = uidTokens.getJSONObject(i);
            String pushMagic = uidToken.optString("PUSH_MAGIC", null);
            String token = uidToken.optString("DEVICE_TOKEN", null);
            BASE64Decoder decoder = new BASE64Decoder();
            byte[] decodedBytes = decoder.decodeBuffer(token);
            String deviceToken = bytesToHex(decodedBytes);
            String mdmPayload = simpleApnsPayloadBuilder.buildMdmPayload(pushMagic);
            SimpleApnsPushNotification notification = new SimpleApnsPushNotification(
               deviceToken, bundleId, mdmPayload, null, DeliveryPriority.IMMEDIATE, PushType.MDM
            );
            PushNotificationFuture<SimpleApnsPushNotification, PushNotificationResponse<SimpleApnsPushNotification>> notificationFuture = mdmPushClient.sendNotification(
               notification
            );
            pushedNotificationFutures.add(notificationFuture);
         }

         AtomicInteger notificationsAttemptedToSend = new AtomicInteger();
         AtomicBoolean shouldCancelOtherFutures = new AtomicBoolean(false);
         AtomicReference<ApnsClientProvider.CommunicationException> communicationExceptionFromFuture = new AtomicReference<>();
         AtomicReference<ApnsClientProvider.KeystoreException> keystoreExceptionFromFuture = new AtomicReference<>();
         AtomicReference<Exception> generalExceptionFromFuture = new AtomicReference<>();

         for (PushNotificationFuture<SimpleApnsPushNotification, PushNotificationResponse<SimpleApnsPushNotification>> pushedNotificationFuture : pushedNotificationFutures) {
            if (shouldCancelOtherFutures.get()) {
               pushedNotificationFuture.cancel(false);
            } else {
               pushedNotificationFuture.whenComplete(
                  (response, cause) -> {
                     try {
                        if (response == null) {
                           throw new ApnsClientProvider.CommunicationException(cause);
                        }

                        SimpleApnsPushNotification notificationx = (SimpleApnsPushNotification)response.getPushNotification();
                        String deviceToken = notificationx.getToken();
                        if (!response.isAccepted()) {
                           String rejectedReason = response.getRejectionReason();
                           if (rejectedReason.equalsIgnoreCase("BadCertificate")) {
                              throw new ApnsClientProvider.KeystoreException(rejectedReason + ". The certificate is invalid.");
                           }

                           if (rejectedReason.equalsIgnoreCase("BadCertificate")) {
                              throw new ApnsClientProvider.KeystoreException(rejectedReason + ". The client certificate is for the wrong environment.");
                           }

                           if (rejectedReason.equalsIgnoreCase("BadTopic")) {
                              throw new Exception(rejectedReason + String.format(". The topic '%s' is invalid.", bundleId));
                           }

                           if (rejectedReason.equalsIgnoreCase("BadDeviceToken")) {
                              new Exception(rejectedReason + String.format(". The device token '%s' is invalid.", deviceToken)).printStackTrace();
                           } else if (rejectedReason.equalsIgnoreCase("DeviceTokenNotForTopic")) {
                              new Exception(
                                    rejectedReason + String.format(". The device token '%s' doesn't match the specified topic '%s'.", deviceToken, bundleId)
                                 )
                                 .printStackTrace();
                           } else if (rejectedReason.equalsIgnoreCase("Unregistered") && response.getTokenInvalidationTimestamp().isPresent()) {
                              new Exception(rejectedReason + String.format(". The device token '%s' is inactive for the specified topic.", deviceToken))
                                 .printStackTrace();
                           } else {
                              new Exception(rejectedReason + String.format(". Device token : %s", deviceToken)).printStackTrace();
                           }
                        }

                        notificationsAttemptedToSend.getAndIncrement();
                     } catch (ApnsClientProvider.KeystoreException var11x) {
                        shouldCancelOtherFutures.set(true);
                        keystoreExceptionFromFuture.compareAndSet(null, new ApnsClientProvider.KeystoreException(var11x));
                     } catch (ApnsClientProvider.CommunicationException var12x) {
                        shouldCancelOtherFutures.set(true);
                        communicationExceptionFromFuture.compareAndSet(null, new ApnsClientProvider.CommunicationException(var12x));
                     } catch (Exception var13x) {
                        shouldCancelOtherFutures.set(true);
                        generalExceptionFromFuture.compareAndSet(null, new Exception(var13x));
                     }
                  }
               );
            }
         }

         while (
            notificationsAttemptedToSend.get() < notificationsToSend
               && communicationExceptionFromFuture.get() == null
               && keystoreExceptionFromFuture.get() == null
               && generalExceptionFromFuture.get() == null
         ) {
         }

         mdmPushClientProvider.initiateClientShutDown();
         boolean isCommunicationException = communicationExceptionFromFuture.get() != null;
         boolean isKeystoreException = keystoreExceptionFromFuture.get() != null;
         boolean isGeneralException = generalExceptionFromFuture.get() != null;
         if (isCommunicationException) {
            throw communicationExceptionFromFuture.get();
         }

         if (isKeystoreException) {
            throw keystoreExceptionFromFuture.get();
         }

         if (isGeneralException) {
            throw generalExceptionFromFuture.get();
         }

         jSTATUS.put("sSTATUS", "ads.configuration.mdm.push.suc");
      } catch (ApnsClientProvider.CommunicationException var21) {
         out.log(Level.INFO, "A critical communication error occurred while trying to contact Apple servers.", (Throwable)var21);
         jSTATUS.put("eSTATUS", "ads.configuration.mdm.push.error");
      } catch (ApnsClientProvider.KeystoreException var22) {
         out.log(Level.INFO, "Invalid SSL configuration detected. Please contact the Administrator.", (Throwable)var22);
         jSTATUS.put("eSTATUS", "ads.configuration.mdm.push.error");
      } catch (Exception var23) {
         out.log(Level.WARNING, Arrays.toString((Object[])var23.getStackTrace()));
         jSTATUS.put("eSTATUS", "ads.configuration.mdm.push.error");
      }

      return jSTATUS;
   }

   public static JSONObject pushAppExternalMDM(JSONArray selectedApps, String selectedInstallationIds) {
      JSONObject status = new JSONObject();

      try {
         JSONObject creatorParams = new JSONObject();
         creatorParams.put("OrganizationToken", IOSProfileConfigHandler.getOrganizationToken());
         creatorParams.put("UserInstallationIDs", selectedInstallationIds);
         CreatorV2API creatorV2API = new CreatorV2API("MPM_APP_INSTALL");
         JSONObject response = creatorV2API.addRecord("ADSMPMAppInstallation", creatorParams);
         int responseCode = response.getInt("RESPONSE_CODE");
         if (responseCode == 200) {
            String responseStr = (String)response.get("RESPONSE_STR");
            JSONObject creatorResponse = new JSONObject(responseStr);
            String respCode = creatorResponse.optString("code", null);
            if (respCode != null && respCode.equals("3000")) {
               Long recordId = new Long((String)creatorResponse.getJSONObject("data").get("ID"));
               response = creatorV2API.viewRecords("ADSMPMAppInstallation_Report", "ID=" + recordId);
               responseCode = response.getInt("RESPONSE_CODE");
               if (responseCode == 200) {
                  responseStr = (String)response.get("RESPONSE_STR");
                  creatorResponse = new JSONObject(responseStr);
                  String mpmServerResStr = creatorResponse.getJSONArray("data").getJSONObject(0).optString("MPMServerResponse", null);
                  JSONObject mpmServerResponse = new JSONObject(mpmServerResStr);
                  status = (JSONObject)mpmServerResponse.opt("INSTALL_STATUS");
               } else {
                  out.log(Level.WARNING, "Status code from an HTTP response message is not 200:HTTP_OK");
               }
            } else {
               out.log(Level.WARNING, "Creator form Response Code - " + respCode);
            }
         } else {
            out.log(Level.WARNING, "Status code from an HTTP response message is not 200:HTTP_OK");
         }
      } catch (Exception var14) {
         out.log(Level.WARNING, Arrays.toString((Object[])var14.getStackTrace()));

         try {
            status.put("eSTATUS", "ads.installation.mdm.pushmanager_settings.app_installation.error");
         } catch (Exception var13) {
            var13.printStackTrace();
         }
      }

      return status;
   }

   public static void updateExternalInstallationStatus(String selectedInstallationIds) {
      try {
         String restrictedInstallationIds = DeviceHandler.getRestrictedDevices();
         JSONObject creatorParams = new JSONObject();
         creatorParams.put("OrganizationToken", IOSProfileConfigHandler.getOrganizationToken());
         creatorParams.put("UserInstallationIDs", selectedInstallationIds);
         creatorParams.put("StatusType", "InstallationStatus");
         if (restrictedInstallationIds != null) {
            creatorParams.put("RestrictedUserInstallationIDs", restrictedInstallationIds);
         }

         CreatorV2API creatorV2API = new CreatorV2API("MPM_DEVICE_STATUS_CHECK");
         JSONObject response = creatorV2API.addRecord("ADSMPMStatusCheck", creatorParams);
         int responseCode = response.getInt("RESPONSE_CODE");
         if (responseCode == 200) {
            String responseStr = (String)response.get("RESPONSE_STR");
            JSONObject creatorResponse = new JSONObject(responseStr);
            String respCode = creatorResponse.optString("code", null);
            if (respCode != null && respCode.equals("3000")) {
               Long recordId = new Long((String)creatorResponse.getJSONObject("data").get("ID"));
               response = creatorV2API.viewRecords("ADSMPMStatusCheck_Report", "ID=" + recordId);
               responseCode = response.getInt("RESPONSE_CODE");
               if (responseCode == 200) {
                  responseStr = (String)response.get("RESPONSE_STR");
                  creatorResponse = new JSONObject(responseStr);
                  String mpmServerResStr = creatorResponse.getJSONArray("data").getJSONObject(0).optString("MPMServerResponse", null);
                  JSONObject mpmServerResponse = new JSONObject(mpmServerResStr);
                  DeviceHandler.handleStatusResponse(mpmServerResponse);
               } else {
                  out.log(Level.WARNING, "Status code from an HTTP response message is not 200:HTTP_OK");
               }
            } else {
               out.log(Level.WARNING, "Creator form Response Code - " + respCode);
            }
         } else {
            out.log(Level.WARNING, "Status code from an HTTP response message is not 200:HTTP_OK");
         }
      } catch (Exception var12) {
         out.log(Level.WARNING, Arrays.toString((Object[])var12.getStackTrace()));
      }
   }

   public static JSONObject syncAppStatusExternalMDM(String[] userNames, String domainName) {
      JSONObject mpmServerResponse = new JSONObject();

      try {
         String selectedUserIIds = null;
         if (domainName == null) {
            selectedUserIIds = DeviceHandler.getInstallationIDs(userNames);
         } else {
            String[] deviceIDs = DeviceHandler.getDeviceIds(userNames, domainName);
            selectedUserIIds = DeviceHandler.getInstallationIDs(deviceIDs);
         }

         JSONObject creatorParams = new JSONObject();
         creatorParams.put("OrganizationToken", IOSProfileConfigHandler.getOrganizationToken());
         creatorParams.put("UserInstallationIDs", selectedUserIIds);
         creatorParams.put("StatusType", "SyncAppStatus");
         CreatorV2API creatorV2API = new CreatorV2API("MPM_DEVICE_STATUS_CHECK");
         JSONObject response = creatorV2API.addRecord("ADSMPMStatusCheck", creatorParams);
         int responseCode = response.getInt("RESPONSE_CODE");
         if (responseCode == 200) {
            String responseStr = (String)response.get("RESPONSE_STR");
            JSONObject creatorResponse = new JSONObject(responseStr);
            String respCode = creatorResponse.optString("code", null);
            if (respCode != null && respCode.equals("3000")) {
               Long recordId = new Long((String)creatorResponse.getJSONObject("data").get("ID"));
               response = creatorV2API.viewRecords("ADSMPMStatusCheck_Report", "ID=" + recordId);
               responseCode = response.getInt("RESPONSE_CODE");
               if (responseCode == 200) {
                  responseStr = (String)response.get("RESPONSE_STR");
                  creatorResponse = new JSONObject(responseStr);
                  String mpmServerResStr = creatorResponse.getJSONArray("data").getJSONObject(0).optString("MPMServerResponse", null);
                  mpmServerResponse = new JSONObject(mpmServerResStr);
               } else {
                  out.log(Level.WARNING, "Status code from an HTTP response message is not 200:HTTP_OK");
               }
            } else {
               out.log(Level.WARNING, "Creator form Response Code - " + respCode);
            }
         } else {
            out.log(Level.WARNING, "Status code from an HTTP response message is not 200:HTTP_OK");
         }
      } catch (Exception var14) {
         out.log(Level.WARNING, Arrays.toString((Object[])var14.getStackTrace()));

         try {
            mpmServerResponse.put("eSTATUS", "ads.installation.mdm.pushmanager_settings.app_status_update.error");
         } catch (Exception var13) {
            var13.printStackTrace();
         }
      }

      return mpmServerResponse;
   }

   public static String getExternalUserTokens(String[] userNames, String domainName) {
      StringBuilder sb = new StringBuilder();

      try {
         for (String samName : userNames) {
            String mdmUserToken = DeviceHandler.getExternalMDMToken(samName, domainName);
            if (mdmUserToken != null) {
               sb.append(mdmUserToken + ",");
            }
         }
      } catch (Exception var8) {
         out.log(Level.WARNING, Arrays.toString((Object[])var8.getStackTrace()));
      }

      return sb.toString();
   }
}
