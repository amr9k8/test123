package com.manageengine.ads.fw.mobile.mpns;

import com.google.auth.oauth2.GoogleCredentials;
import com.manageengine.ads.fw.ssl.ADSURLConnection;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLHandshakeException;
import org.json.JSONArray;
import org.json.JSONObject;

class NotifyThread implements Callable<JSONObject>, PNConstants {
   JSONArray deviceToken;
   String title;
   String notificationAction;
   String providerKey;
   String projectID;
   JSONObject message;
   static int ThreadCount;
   private static Logger logger = Logger.getLogger("ADSLogger");
   private List<String> androidTargets = new ArrayList<>();
   int start;
   int end;
   Boolean singleCall;

   public NotifyThread(JSONArray deviceToken, JSONObject message, int start, int end, String providerKey, String projectID) {
      this.deviceToken = deviceToken;
      this.projectID = projectID;
      this.message = message;
      this.singleCall = false;
      this.start = start;
      this.end = end;
      ThreadCount++;
      this.providerKey = providerKey;
   }

   public NotifyThread(String deviceToken, JSONObject message, String providerKey, String projectID) {
      this.androidTargets.add(deviceToken);
      this.projectID = projectID;
      this.message = message;
      this.singleCall = true;
      this.providerKey = providerKey;
   }

   public JSONObject call() throws Exception {
      JSONObject result = null;
      if (!this.singleCall) {
         result = this.sendNotification();
      } else {
         result = this.notifying(this.androidTargets);
      }

      ThreadCount--;
      return result;
   }

   public JSONObject sendNotification() throws Exception {
      new JSONObject();
      int index = 0;

      for (int i = this.start; i <= this.end; i++) {
         this.androidTargets.add(this.deviceToken.get(i).toString());
         logger.log(Level.FINEST, "i=" + index + "androidTargets.length=" + this.androidTargets.size() + " token=" + this.androidTargets.get(index));
      }

      return this.notifying(this.androidTargets);
   }

   public JSONObject notifying(List<String> androidTargets) throws Exception {
      JSONObject response = new JSONObject();
      DataOutputStream wData = null;
      String resultString = "";
      JSONObject priority = new JSONObject();
      JSONArray results = new JSONArray();
      JSONObject resultObject = new JSONObject();
      String accessToken = this.getServiceAccountAccessToken();

      for (String token : androidTargets) {
         try {
            JSONObject requestBody = new JSONObject();
            JSONObject messageObj = new JSONObject();
            messageObj.put("token", token);
            priority.put("priority", "high");
            messageObj.put("data", new JSONObject().put("MESSAGE", this.message.toString()));
            messageObj.put("android", priority);
            requestBody.put("message", messageObj);
            HttpsURLConnection urlconnect = (HttpsURLConnection)ADSURLConnection.openADSURLConnection(
               "https://fcm.googleapis.com/v1/projects/" + this.projectID + "/messages:send"
            );
            urlconnect.setRequestProperty("Content-Type", "application/json; UTF-8");
            urlconnect.setRequestProperty("Authorization", "Bearer " + accessToken);
            wData = new DataOutputStream(urlconnect.getOutputStream());
            wData.write(requestBody.toString().getBytes(StandardCharsets.UTF_8));
            wData.flush();
            BufferedReader responseReader = new BufferedReader(new InputStreamReader(urlconnect.getInputStream()));

            String line;
            while ((line = responseReader.readLine()) != null) {
               resultString = resultString + line;
            }

            responseReader.close();
            JSONObject jsonObject = new JSONObject(resultString);
            String name = jsonObject.getString("name");
            String[] parts = name.split("/");
            String messageId = parts[parts.length - 1];
            resultObject.put("message_id", messageId);
         } catch (SSLHandshakeException var26) {
            response.put("eSTATUS", "eSTATUS:" + var26.getMessage());
            response.putOpt("targets", androidTargets);
         } catch (SocketTimeoutException var27) {
            response.put("eSTATUS", "eSTATUS:" + var27.getMessage());
            response.putOpt("targets", androidTargets);
         } catch (ConnectException var28) {
            response.put("eSTATUS", "eSTATUS:" + var28.getMessage());
            response.putOpt("targets", androidTargets);
         } catch (Exception var29) {
            resultObject.put("error", "InvalidRegistration");
            var29.printStackTrace();
         } finally {
            if (wData != null) {
               wData.close();
            }
         }

         response.put("results", results);
         results.put(resultObject);
      }

      return response;
   }

   private String getServiceAccountAccessToken() {
      try {
         InputStream inputStream = new ByteArrayInputStream(this.providerKey.getBytes());
         GoogleCredentials googleCredentials = GoogleCredentials.fromStream(inputStream)
            .createScoped(Arrays.asList("https://www.googleapis.com/auth/firebase.messaging"));
         googleCredentials.refresh();
         return googleCredentials.getAccessToken().getTokenValue();
      } catch (IOException var3) {
         logger.log(Level.SEVERE, var3.getMessage());
         return "";
      }
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object call() throws Exception {
      return this.call();
   }
}
