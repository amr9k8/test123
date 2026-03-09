package com.manageengine.ads.fw.onpremise.export;

import com.adventnet.authentication.Credential;
import org.json.JSONObject;

public class DefaultExportStatusUpdater implements ExportStatusUpdater {
   private String exportName;
   private String type;
   private JSONObject exportParams;
   private String outputFileName;
   private long createdTime;
   private long startedTime;
   private Credential credential;
   private Thread thread;
   private boolean isForceStop;
   private String filePath;
   private String customStatusMessage;
   private String loadingMessage;
   private long exportedEntries = 0L;
   private long totalEntries;
   private long userId;
   private ExportStatusUpdater.EXPORT_STATUS exportStatus;
   private long exportId;

   public DefaultExportStatusUpdater(JSONObject exportDetails) {
      this.setExportName(exportDetails.optString("EXPORT_NAME"));
      this.setType(exportDetails.optString("EXPORT_TYPE"));
      this.setUserId(exportDetails.optLong("USER_ID"));
      this.setExportStatus(ExportStatusUpdater.EXPORT_STATUS.STARTED);
   }

   @Override
   public long getStartedTime() {
      return this.startedTime;
   }

   @Override
   public void setStartedTime(long startedTime) {
      this.startedTime = startedTime;
   }

   @Override
   public long getCreatedTime() {
      return this.createdTime;
   }

   @Override
   public void setCreatedTime(long createdTime) {
      this.createdTime = createdTime;
   }

   @Override
   public String getOutputFileName() {
      return this.outputFileName;
   }

   @Override
   public void setOutputFileName(String outputFileName) {
      this.outputFileName = outputFileName;
   }

   @Override
   public long getExportedEntries() {
      return this.exportedEntries;
   }

   @Override
   public void setExportedEntries(long exportedEntries) {
      this.exportedEntries = exportedEntries;
   }

   @Override
   public long getTotalEntries() {
      return this.totalEntries;
   }

   @Override
   public void setTotalEntries(long totalEntries) {
      this.totalEntries = totalEntries;
   }

   @Override
   public JSONObject getExportParams() {
      return this.exportParams;
   }

   @Override
   public void setExportParams(JSONObject exportParams) {
      this.exportParams = exportParams;
   }

   @Override
   public long getExportId() {
      return this.exportId;
   }

   @Override
   public void setExportId(long exportId) {
      this.exportId = exportId;
   }

   @Override
   public Credential getCredential() {
      return this.credential;
   }

   @Override
   public void setCredential(Credential credential) {
      this.credential = credential;
   }

   @Override
   public Thread getThread() {
      return this.thread;
   }

   @Override
   public void setThread(Thread thread) {
      this.thread = thread;
   }

   @Override
   public boolean isCompleted() {
      return this.getExportedEntries() == this.getTotalEntries() || this.getExportStatus() == ExportStatusUpdater.EXPORT_STATUS.COMPLETED;
   }

   @Override
   public String getExportName() {
      return this.exportName;
   }

   @Override
   public void setExportName(String exportName) {
      this.exportName = exportName;
   }

   @Override
   public long getUserId() {
      return this.userId;
   }

   @Override
   public void setUserId(long userId) {
      this.userId = userId;
   }

   @Override
   public ExportStatusUpdater.EXPORT_STATUS getExportStatus() {
      return this.exportStatus;
   }

   @Override
   public void setExportStatus(ExportStatusUpdater.EXPORT_STATUS exportStatus) {
      this.exportStatus = exportStatus;
   }

   @Override
   public String getType() {
      return this.type;
   }

   @Override
   public void setType(String type) {
      this.type = type;
   }

   @Override
   public boolean isForceStop() {
      return this.isForceStop;
   }

   @Override
   public void setForceStop(boolean isForceStop) {
      this.isForceStop = isForceStop;
   }

   @Override
   public String getFilePath() {
      return this.filePath;
   }

   @Override
   public void setFilePath(String filePath) {
      this.filePath = filePath;
   }

   @Override
   public void setCustomStatusMessage(String message) {
      this.customStatusMessage = message;
   }

   @Override
   public String getCustomStatusMessage() {
      return this.customStatusMessage;
   }

   @Override
   public void setLoadingMessage(String loadingMessage) {
      this.loadingMessage = loadingMessage;
   }

   @Override
   public String getLoadingMessage() {
      return this.loadingMessage;
   }
}
