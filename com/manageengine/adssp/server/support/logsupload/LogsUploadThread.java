package com.manageengine.adssp.server.support.logsupload;

import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class LogsUploadThread extends Thread {
   JSONObject outputJSONObject;
   JSONObject inputJSONObject;
   private static final Logger LOGGER = Logger.getLogger(LogsUploadThread.class.getName());

   LogsUploadThread(JSONObject inputJSONObject) {
      this.inputJSONObject = inputJSONObject;
   }

   @Override
   public void run() {
      LOGGER.log(Level.INFO, "LogsUpload Process started at " + System.currentTimeMillis());

      try {
         this.outputJSONObject = LogsUploadHandler.compressAndUploadLogs(this.inputJSONObject, true);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception in LogsUploadThread.run :: " + var2.getMessage(), (Throwable)var2);
         this.clear();
         this.stopThread();
      }

      LOGGER.log(Level.INFO, "LogsUpload Process ends at " + System.currentTimeMillis());
   }

   public void clear() {
      this.outputJSONObject = null;
   }

   public void stopThread() {
      try {
         this.interrupt();
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception while interrupting LogsUploadThread " + var2.getMessage(), (Throwable)var2);
      }
   }
}
