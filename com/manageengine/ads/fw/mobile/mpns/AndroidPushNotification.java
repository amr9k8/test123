package com.manageengine.ads.fw.mobile.mpns;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class AndroidPushNotification implements PNConstants, PNInterface {
   private static Logger logger = Logger.getLogger(AndroidPushNotification.class.getName());

   @Override
   public JSONObject sendNotification(JSONArray deviceTokenArray, JSONObject message, JSONObject configData) throws Exception {
      JSONObject response = null;
      String projectID = configData.getString("MAPP_PROJECT_ID");
      int deviceTokensLimit = configData.getInt("DEVICE_TOKEN_LIMIT");
      int maxThreadCount = configData.getInt("THREAD_POOL_SIZE");
      String serverKey = configData.get("MAPP_SECURITY_KEY") + "";
      int deviceLimitForThreadBatch = maxThreadCount * deviceTokensLimit;
      int deviceTokenLen = deviceTokenArray.length();
      int totalThreadBatchCount = (int)Math.ceil((double)deviceTokenLen / deviceLimitForThreadBatch);
      List<Future<JSONObject>> list = new ArrayList<>();

      for (int threadBatchCount = 1; threadBatchCount <= totalThreadBatchCount; threadBatchCount++) {
         int maxDeviceTokensSize = threadBatchCount * deviceLimitForThreadBatch;
         this.pushToThread(deviceTokenArray, projectID, message, maxDeviceTokensSize, serverKey, maxThreadCount, deviceTokensLimit, list);
      }

      response = this.responseDispatcher(list, deviceTokenArray, deviceTokensLimit);
      logger.log(Level.INFO, "Finished all threads");
      return response;
   }

   private void pushToThread(
      JSONArray deviceTokenArray,
      String projectID,
      JSONObject message,
      int maxDeviceTokensSize,
      String serverKey,
      int maxThreadCount,
      int deviceTokensLimit,
      List<Future<JSONObject>> list
   ) throws Exception {
      int maxSize = deviceTokensLimit - 1;
      int size = maxDeviceTokensSize;
      ExecutorService executor = Executors.newFixedThreadPool(maxThreadCount);
      if (maxDeviceTokensSize > deviceTokenArray.length()) {
         size = deviceTokenArray.length();
      }

      if (deviceTokensLimit == 1) {
         for (int start = maxDeviceTokensSize - maxThreadCount * deviceTokensLimit; start < size; start++) {
            JSONObject payLoad = deviceTokenArray.getJSONObject(start);
            String deviceToken = payLoad.optString("MAPP_TOKEN", null);
            message = payLoad.getJSONObject("MESSAGE_BODY");
            NotifyThread notifyObj = new NotifyThread(deviceToken, message, serverKey, projectID);
            Future<JSONObject> future = executor.submit(notifyObj);
            list.add(future);
         }
      } else {
         for (int start = maxDeviceTokensSize - maxThreadCount * deviceTokensLimit; start < size; start += maxSize + 1) {
            int end = start + maxSize < size ? start + maxSize : size - 1;
            logger.log(Level.INFO, " thread created from " + start + "to" + end + "thread count=" + Thread.activeCount());
            Long mSentTime = System.currentTimeMillis();
            NotifyThread notifyObj = new NotifyThread(deviceTokenArray, message, start, end, serverKey, projectID);
            Future<JSONObject> future = executor.submit(notifyObj);
            list.add(future);
         }
      }

      executor.shutdown();

      while (!executor.isTerminated()) {
      }
   }

   public JSONObject responseDispatcher(List<Future<JSONObject>> list, JSONArray deviceToken, int deviceTokensLimit) throws Exception {
      JSONObject notificationResponse = null;
      int index = 0;
      JSONArray successfulDevices = new JSONArray();
      JSONObject failureDevices = new JSONObject();
      JSONObject expiredDevices = new JSONObject();

      for (Future<JSONObject> future : list) {
         JSONObject result = future.get();
         if (result != null && result.has("results")) {
            JSONArray results = result.getJSONArray("results");
            int size = results.length();

            for (int i = 0; i < size; i++) {
               String mDeviceToken = "";
               if (deviceTokensLimit != 1) {
                  mDeviceToken = deviceToken.get(index++).toString();
               } else {
                  mDeviceToken = deviceToken.getJSONObject(index++).optString("MAPP_TOKEN", null);
               }

               JSONObject rObj = results.getJSONObject(i);
               String status = rObj.optString("error", "message_id");
               if (status.equals("message_id")) {
                  successfulDevices.put(mDeviceToken);
                  String msgid = rObj.optString("message_id", null);
                  if (msgid != null && !msgid.equals("")) {
                     String newToken = rObj.optString("canonical_id");
                     if (newToken != null && !newToken.equals("")) {
                        expiredDevices.put(mDeviceToken, newToken);
                     }
                  }
               } else if (status.equals("NotRegistered") || status.equals("InvalidRegistration")) {
                  failureDevices.put(mDeviceToken, status);
               }
            }
         } else if (result != null && result.has("eSTATUS")) {
            List<String> targets = (List<String>)result.get("target");
            int size = targets.size();

            for (int i = 0; i < size; i++) {
               String mDeviceTokenx = "";
               if (deviceTokensLimit != 1) {
                  mDeviceTokenx = deviceToken.get(index++).toString();
               } else {
                  mDeviceTokenx = deviceToken.getJSONObject(index++).optString("MAPP_TOKEN", null);
               }

               failureDevices.put(mDeviceTokenx, result.optString("eSTATUS", null));
            }
         }
      }

      notificationResponse = new JSONObject();
      notificationResponse.put("EXPIRED_DEVICES", expiredDevices);
      notificationResponse.put("SUCCESSFUL_DEVICES", successfulDevices);
      notificationResponse.put("FAILURE_DEVICES", failureDevices);
      return notificationResponse;
   }
}
