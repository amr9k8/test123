package com.manageengine.adssp.server.support.logsupload;

import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class LogsUploadListener {
   private static LogsUploadThread logsUploadThread;
   private static final Logger LOGGER = Logger.getLogger(LogsUploadListener.class.getName());

   public static boolean isRunning() {
      return logsUploadThread != null && logsUploadThread.isAlive();
   }

   public static void initiateUpload(JSONObject requestJSONObject) {
      if (logsUploadThread != null) {
         logsUploadThread.clear();
      }

      logsUploadThread = new LogsUploadThread(requestJSONObject);
      logsUploadThread.start();
   }

   public static void getPreviousUploadFailureStatus(JSONObject responseJSONObject) {
      getLastUploadStatus(responseJSONObject);
      if (!isRunning() && logsUploadThread != null) {
         logsUploadThread.clear();
         logsUploadThread = null;
      }
   }

   public static void getLastUploadStatus(JSONObject responseJSONObject) {
      JSONObject status = new JSONObject();

      try {
         if (logsUploadThread != null) {
            responseJSONObject.put("LOGS_UPLOAD_STATUS", status);
            if (isRunning()) {
               status.put("IS_RUNNING", true);
               status.put("wSTATUS", "adssp.support.upload_process_initiated_already");
            }

            if (!status.optBoolean("IS_RUNNING")) {
               boolean isUploaded = logsUploadThread.outputJSONObject.has("sSTATUS");
               if (isUploaded) {
                  status.put("sSTATUS", logsUploadThread.outputJSONObject.getString("sSTATUS"));
                  logsUploadThread.clear();
                  logsUploadThread = null;
               } else {
                  status.put("eSTATUS", logsUploadThread.outputJSONObject.getString("eSTATUS"));
               }
            }
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while executing LogsUploadListener.getLastUploadStatus " + var3.getMessage(), (Throwable)var3);
      }
   }
}
