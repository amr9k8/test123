package com.adventnet.db.adapter;

import java.io.File;
import java.sql.Timestamp;
import java.util.List;
import org.apache.commons.lang3.exception.ExceptionUtils;

public class BackupStatus {
   private long backupID = -1L;
   private BackupRestoreConfigurations.BACKUP_TYPE backupType;
   private long backupStartTime = -1L;
   private long backupEndTime = -1L;
   private String zipFileName;
   private File backupFolder;
   private BackupRestoreConfigurations.BACKUP_STATUS status = null;
   private int dataFileCount = 0;
   private String lastDataFileName = null;
   private long lastDataFileModifiedTime = -1L;
   private List<String> fileNames = null;
   private BackupRestoreException exceptionContext = null;

   public BackupRestoreConfigurations.BACKUP_TYPE getBackupType() {
      return this.backupType;
   }

   public long getBackupStartTime() {
      return this.backupStartTime;
   }

   public long getBackupEndTime() {
      return this.backupEndTime;
   }

   public String getZipFileName() {
      return this.zipFileName;
   }

   public File getBackupFolder() {
      return this.backupFolder;
   }

   public BackupRestoreConfigurations.BACKUP_STATUS getStatus() {
      return this.status;
   }

   public long getBackupID() {
      return this.backupID;
   }

   public int getDataFileCount() {
      return this.dataFileCount;
   }

   public String getLastDataFileName() {
      return this.lastDataFileName;
   }

   public long getLastDataFileModifiedTime() {
      return this.lastDataFileModifiedTime;
   }

   public void setDataFileCount(int dataFileCount) {
      this.dataFileCount = dataFileCount;
   }

   public void setLastDataFileName(String lastDataFileName) {
      this.lastDataFileName = lastDataFileName;
   }

   public List<String> getFileNames() {
      return this.fileNames;
   }

   public void setFileNames(List<String> fileNames) {
      this.fileNames = fileNames;
   }

   public void setLastDataFileModifiedTime(long lastDataFileModifiedTime) {
      this.lastDataFileModifiedTime = lastDataFileModifiedTime;
   }

   public void setStatus(BackupRestoreConfigurations.BACKUP_STATUS status) {
      this.status = status;
   }

   public void setBackupEndTime(long backupEndTime) {
      this.backupEndTime = backupEndTime;
   }

   public void setZipFileName(String zipFileName) {
      this.zipFileName = zipFileName;
   }

   @Override
   public String toString() {
      StringBuilder sb = new StringBuilder();
      sb.append("<BackupStatus backup_id=");
      sb.append(this.backupID);
      sb.append(" backupType=\"");
      if (this.backupType != null) {
         sb.append(this.backupType.name());
      } else {
         sb.append("null");
      }

      sb.append("\" backup_folder=\"");
      sb.append(this.backupFolder);
      sb.append("\" backup_zipname=\"");
      sb.append(this.zipFileName);
      sb.append("\" backup_starttime=\"");
      sb.append(new Timestamp(this.backupStartTime));
      sb.append("\" backup_endtime=\"");
      sb.append(new Timestamp(this.backupEndTime));
      sb.append("\" backup_status=\"");
      if (this.status != null) {
         sb.append(this.status.name());
      } else {
         sb.append("null");
      }

      sb.append("\" dataFileCount=\"");
      sb.append(this.dataFileCount);
      sb.append("\" lastDataFileName=\"");
      sb.append(this.lastDataFileName);
      sb.append("\" lastDataFileModifiedTime=\"");
      sb.append(this.lastDataFileModifiedTime);
      sb.append("\" fileNames=\"");
      sb.append(this.fileNames);
      sb.append("\" exceptionContext=\"").append(this.exceptionContext == null ? null : ExceptionUtils.getStackTrace(this.exceptionContext));
      sb.append("\"/>");
      return sb.toString();
   }

   public void setBackupID(long backupID) {
      this.backupID = backupID;
   }

   public void setBackupType(BackupRestoreConfigurations.BACKUP_TYPE backupType) {
      this.backupType = backupType;
   }

   public void setBackupStartTime(long backupStartTime) {
      this.backupStartTime = backupStartTime;
   }

   public void setBackupFolder(File backupFolder) {
      this.backupFolder = backupFolder;
   }

   public void setExceptionContext(BackupRestoreException exceptionContext) {
      this.exceptionContext = exceptionContext;
   }

   public BackupRestoreException getExceptionContext() {
      return this.exceptionContext;
   }
}
