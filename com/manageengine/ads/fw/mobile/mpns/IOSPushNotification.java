package com.manageengine.ads.fw.mobile.mpns;

import com.eatthepath.pushy.apns.ApnsClient;
import com.eatthepath.pushy.apns.PushNotificationResponse;
import com.eatthepath.pushy.apns.util.SimpleApnsPushNotification;
import com.eatthepath.pushy.apns.util.TokenUtil;
import com.eatthepath.pushy.apns.util.concurrent.PushNotificationFuture;
import java.io.File;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IOSPushNotification implements PNInterface, PNConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public JSONObject sendNotification(JSONArray deviceTokenArray, JSONObject message, JSONObject configData) throws ApnsClientProvider.CommunicationException, ApnsClientProvider.KeystoreException, JSONException {
      JSONObject notificationResponse = new JSONObject();
      JSONArray successfulDevices = new JSONArray();
      JSONObject failureDevices = new JSONObject();
      JSONObject expiredDevices = new JSONObject();
      int notificationsToSend = deviceTokenArray.length();

      try {
         String certPath = System.getProperty("server.home") + File.separator + configData.getString("MAPP_CERTIFICATE_DIR");
         String certPassword = configData.getString("MAPP_SECURITY_KEY");
         String bundleId = configData.getString("MAPP_BUNDLE_ID");
         ApnsClientProvider apnsClientProvider = ApnsClientProvider.getInstance(certPath, certPassword);
         ApnsClient apnsClient = apnsClientProvider.getClient();
         int maxThreadCount = configData.getInt("THREAD_POOL_SIZE");
         int deviceTokensLimit = configData.getInt("DEVICE_TOKEN_LIMIT");
         new ArrayList();
         ArrayList pushedNotificationFutures;
         if (deviceTokensLimit != 1) {
            List<String> deviceTokenList = PNHandler.convertJSONArray2List(deviceTokenArray);
            pushedNotificationFutures = this.pushNotificationToDevices(apnsClient, message, bundleId, deviceTokenList);
         } else {
            pushedNotificationFutures = this.pushPerDeviceNotificationToDevices(apnsClient, bundleId, deviceTokenArray);
         }

         AtomicInteger notificationsAttemptedToSend = new AtomicInteger();
         AtomicBoolean isCommunicationFailure = new AtomicBoolean(false);
         AtomicReference<ApnsClientProvider.CommunicationException> exceptionFromFuture = new AtomicReference<>();

         for (PushNotificationFuture<SimpleApnsPushNotification, PushNotificationResponse<SimpleApnsPushNotification>> pushedNotificationFuture : pushedNotificationFutures) {
            pushedNotificationFuture.whenComplete((response, cause) -> {
               try {
                  if (response == null) {
                     SimpleApnsPushNotification notification = (SimpleApnsPushNotification)pushedNotificationFuture.getPushNotification();
                     failureDevices.put(notification.getToken(), "Server Error");
                     throw new Exception(cause);
                  }

                  SimpleApnsPushNotification notification = (SimpleApnsPushNotification)response.getPushNotification();
                  String deviceToken = notification.getToken();
                  if (response.isAccepted()) {
                     successfulDevices.put(deviceToken);
                  } else {
                     String rejectedReason = response.getRejectionReason();
                     new Exception(rejectedReason).printStackTrace();
                     if (rejectedReason.equalsIgnoreCase("BadDeviceToken")) {
                        failureDevices.put(deviceToken, "InvalidRegistration");
                     } else if (rejectedReason.equalsIgnoreCase("PayloadTooLarge")) {
                        failureDevices.put(deviceToken, "MessageSizeExceeded");
                     } else if (rejectedReason.equalsIgnoreCase("Unregistered") && response.getTokenInvalidationTimestamp().isPresent()) {
                        String expirationTimestamp = String.valueOf(response.getTokenInvalidationTimestamp());
                        expiredDevices.put(deviceToken, "NotRegistered");
                     } else {
                        failureDevices.put(deviceToken, rejectedReason);
                     }
                  }

                  notificationsAttemptedToSend.getAndIncrement();
               } catch (Exception var13x) {
                  if (isCommunicationFailure != null && !isCommunicationFailure.get()) {
                     exceptionFromFuture.set(new ApnsClientProvider.CommunicationException(var13x));
                     isCommunicationFailure.set(true);
                  }
               }
            });
         }

         while (notificationsAttemptedToSend.get() < notificationsToSend && !isCommunicationFailure.get()) {
         }

         apnsClientProvider.initiateClientShutDown();
         if (isCommunicationFailure.get()) {
            throw (ApnsClientProvider.CommunicationException)exceptionFromFuture.get();
         } else {
            notificationResponse.put("EXPIRED_DEVICES", expiredDevices);
            notificationResponse.put("SUCCESSFUL_DEVICES", successfulDevices);
            notificationResponse.put("FAILURE_DEVICES", failureDevices);
            return notificationResponse;
         }
      } catch (JSONException var22) {
         throw var22;
      }
   }

   private ArrayList<PushNotificationFuture<SimpleApnsPushNotification, PushNotificationResponse<SimpleApnsPushNotification>>> pushNotificationToDevices(
      ApnsClient apnsClient, JSONObject message, String bundleId, List<String> deviceTokenList
   ) throws JSONException {
      ArrayList<PushNotificationFuture<SimpleApnsPushNotification, PushNotificationResponse<SimpleApnsPushNotification>>> notificationFutures = new ArrayList<>();
      JSONObject payload = this.constructJSONPayload(message);

      for (String deviceToken : deviceTokenList) {
         String token = TokenUtil.sanitizeTokenString(deviceToken);
         SimpleApnsPushNotification pushNotification = new SimpleApnsPushNotification(token, bundleId, payload.toString());
         PushNotificationFuture<SimpleApnsPushNotification, PushNotificationResponse<SimpleApnsPushNotification>> notificationFuture = apnsClient.sendNotification(
            pushNotification
         );
         notificationFutures.add(notificationFuture);
      }

      return notificationFutures;
   }

   private ArrayList<PushNotificationFuture<SimpleApnsPushNotification, PushNotificationResponse<SimpleApnsPushNotification>>> pushPerDeviceNotificationToDevices(
      ApnsClient apnsClient, String bundleId, JSONArray deviceTokenArray
   ) throws JSONException {
      ArrayList<PushNotificationFuture<SimpleApnsPushNotification, PushNotificationResponse<SimpleApnsPushNotification>>> notificationFutures = new ArrayList<>();

      for (int i = 0; i < deviceTokenArray.length(); i++) {
         JSONObject deviceObj = deviceTokenArray.getJSONObject(i);
         String deviceToken = deviceObj.getString("MAPP_TOKEN");
         JSONObject payload = this.constructJSONPayload(deviceObj.getJSONObject("MESSAGE_BODY"));
         String token = TokenUtil.sanitizeTokenString(deviceToken);
         SimpleApnsPushNotification pushNotification = new SimpleApnsPushNotification(token, bundleId, payload.toString());
         PushNotificationFuture<SimpleApnsPushNotification, PushNotificationResponse<SimpleApnsPushNotification>> notificationFuture = apnsClient.sendNotification(
            pushNotification
         );
         notificationFutures.add(notificationFuture);
      }

      return notificationFutures;
   }

   private JSONObject constructJSONPayload(JSONObject message) throws JSONException {
      JSONObject alert = new JSONObject();
      if (message.has("NOTIFICATION_DEFINED_KEYS")) {
         JSONObject notificationDefined = message.getJSONObject("NOTIFICATION_DEFINED_KEYS");
         Iterator notifDefKeys = notificationDefined.keys();

         while (notifDefKeys.hasNext()) {
            String key = (String)notifDefKeys.next();
            alert.put(key, notificationDefined.get(key));
         }

         message.remove("NOTIFICATION_DEFINED_KEYS");
      }

      JSONObject customAttrib = message.getJSONObject("CUSTOM_ATTRIBUTES");
      alert.put(
         "alert",
         new JSONObject()
            .put("title", message.optString("TITLE").trim())
            .put("body", message.optString("MESSAGE").trim())
            .put("NA", customAttrib.optString("NA").trim())
            .put("CUSTOM_ATTRIBUTES", customAttrib)
      );
      JSONObject payload = new JSONObject();
      payload.put("aps", alert);
      return truncatePayload(payload);
   }

   public static JSONObject truncatePayload(JSONObject payload) throws JSONException {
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
         byte[] truncatedMsgArr = new byte[len];
         System.arraycopy(originalMsgArr, 0, truncatedMsgArr, 0, len);
         truncatedMsg = new String(truncatedMsgArr);
      } else {
         truncatedMsg = message;
      }

      alert.put("body", truncatedMsg);
      aps.put("alert", alert);
      payload.put("aps", aps);
      return payload;
   }
}
