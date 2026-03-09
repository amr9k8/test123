package com.manageengine.ads.fw.onpremise.export;

import com.adventnet.authentication.Credential;
import org.json.JSONObject;

public interface ExportStatusUpdater {
   long getStartedTime();

   void setStartedTime(long var1);

   long getCreatedTime();

   void setCreatedTime(long var1);

   String getOutputFileName();

   void setOutputFileName(String var1);

   long getExportedEntries();

   void setExportedEntries(long var1);

   long getTotalEntries();

   void setTotalEntries(long var1);

   JSONObject getExportParams();

   void setExportParams(JSONObject var1);

   long getExportId();

   void setExportId(long var1);

   Credential getCredential();

   void setCredential(Credential var1);

   Thread getThread();

   void setThread(Thread var1);

   boolean isCompleted();

   String getExportName();

   void setExportName(String var1);

   long getUserId();

   void setUserId(long var1);

   ExportStatusUpdater.EXPORT_STATUS getExportStatus();

   void setExportStatus(ExportStatusUpdater.EXPORT_STATUS var1);

   String getType();

   void setType(String var1);

   boolean isForceStop();

   void setForceStop(boolean var1);

   String getFilePath();

   void setFilePath(String var1);

   void setCustomStatusMessage(String var1);

   String getCustomStatusMessage();

   void setLoadingMessage(String var1);

   String getLoadingMessage();

   public static enum EXPORT_STATUS {
      STARTED("STARTED", 1),
      COMPLETED("COMPLETED", 3),
      INITIALIZING("INITIALIZING", 1),
      EXPORTING("EXPORTING", 2),
      FAILED("FAILED", 3),
      SCHEDULED("SCHEDULED", 1),
      CANCELLING("CANCELLING", 2),
      STOPPED("STOPPED", 3);

      String value;
      int status;

      private EXPORT_STATUS(String value, int status) {
         this.value = value;
         this.status = status;
      }

      public String getValue() {
         return this.value;
      }

      public int getStatus() {
         return this.status;
      }
   }
}
