package com.zoho.waf.api.ma;

import com.zoho.waf.api.ma.client.AntiMalwareClient;
import java.io.Serializable;
import org.json.JSONObject;

public class FileScanResult implements Serializable {
   private AntiMalwareClient antiMalwareClient;
   private long totalExecutionTimer;
   private final FileScanResult.Status status;
   private final FileContentDetails fileContentDetails;
   private final MalwareDetails malwareDetails;
   private final MalwareScanFailureInfo scanFailureInfo;

   public FileScanResult(
      FileScanResult.Status status, MalwareDetails malwareDetails, FileContentDetails fileContentDetails, MalwareScanFailureInfo scanFailureInfo
   ) {
      this.status = status;
      this.malwareDetails = malwareDetails;
      this.scanFailureInfo = scanFailureInfo;
      this.fileContentDetails = fileContentDetails;
   }

   public void finalize(AntiMalwareClient antiMalwareClient, long executionTime) {
      this.antiMalwareClient = antiMalwareClient;
      this.totalExecutionTimer = executionTime;
   }

   public FileScanResult.Status status() {
      return this.status;
   }

   public MalwareDetails getMalwareDetails() {
      return this.malwareDetails;
   }

   public MalwareScanFailureInfo getScanFailureInfo() {
      return this.scanFailureInfo;
   }

   public FileContentDetails getContentDetails() {
      return this.fileContentDetails;
   }

   public long getTotalTime() {
      return this.totalExecutionTimer;
   }

   public AntiMalwareClient getScanner() {
      return this.antiMalwareClient;
   }

   public String getScanEngineName() {
      return this.antiMalwareClient == null ? "" : this.antiMalwareClient.getScannerEngineName();
   }

   public static FileScanResult completed() {
      return new FileScanResult(FileScanResult.Status.COMPLETED, null, null, null);
   }

   public static FileScanResult completed(FileContentDetails fileContentDetails) {
      return new FileScanResult(FileScanResult.Status.COMPLETED, null, fileContentDetails, null);
   }

   public static FileScanResult failed(MalwareScanFailureInfo.FailedCause cause, String message) {
      return new FileScanResult(FileScanResult.Status.FAILED, null, null, new MalwareScanFailureInfo(cause, message));
   }

   public static FileScanResult failed(FileContentDetails fileContentDetails, MalwareScanFailureInfo malwareScanFailureInfo) {
      return new FileScanResult(FileScanResult.Status.FAILED, null, fileContentDetails, malwareScanFailureInfo);
   }

   public static FileScanResult virusDetected(MalwareDetails malwareDetails) {
      return new FileScanResult(FileScanResult.Status.MALWARE_DETECTED, malwareDetails, null, null);
   }

   public static FileScanResult virusDetected(MalwareDetails malwareDetails, FileContentDetails fileContentDetails) {
      return new FileScanResult(FileScanResult.Status.MALWARE_DETECTED, malwareDetails, fileContentDetails, null);
   }

   @Override
   public String toString() {
      StringBuilder sb = new StringBuilder();
      sb.append("STATUS: ").append(this.status.name());
      sb.append("\tCONTENT: ").append(this.getContentDetails());
      if (this.status == FileScanResult.Status.MALWARE_DETECTED) {
         sb.append("\tMALWARE: ").append(this.malwareDetails.toString());
      }

      if (this.status == FileScanResult.Status.FAILED) {
         sb.append("\tScan Failure Info: ").append(this.scanFailureInfo.toString());
      }

      sb.append("\tTotal Execution Time: ").append(this.getTotalTime()).append(" ms");
      return sb.toString();
   }

   public JSONObject toJson() {
      JSONObject jsonObj = new JSONObject();
      jsonObj.put(FileScanResult.JsonKeys.STATUS.name(), this.status);
      if (this.status == FileScanResult.Status.MALWARE_DETECTED) {
         jsonObj.put(FileScanResult.JsonKeys.MALWARE.name(), this.malwareDetails.toJson());
      }

      if (this.status == FileScanResult.Status.FAILED && this.scanFailureInfo != null) {
         jsonObj.put(FileScanResult.JsonKeys.SCAN_FAILURE_INFO.name(), this.scanFailureInfo.toJson());
      }

      if (this.fileContentDetails != null) {
         jsonObj.put(FileScanResult.JsonKeys.CONTENT.name(), this.fileContentDetails.toJson());
      }

      return jsonObj;
   }

   public static enum JsonKeys {
      STATUS,
      MALWARE,
      SCAN_FAILURE_INFO,
      CONTENT;

      // $VF: synthetic method
      private static FileScanResult.JsonKeys[] $values() {
         return new FileScanResult.JsonKeys[]{STATUS, MALWARE, SCAN_FAILURE_INFO, CONTENT};
      }
   }

   public static enum Status {
      MALWARE_DETECTED,
      FAILED,
      COMPLETED;

      // $VF: synthetic method
      private static FileScanResult.Status[] $values() {
         return new FileScanResult.Status[]{MALWARE_DETECTED, FAILED, COMPLETED};
      }
   }
}
