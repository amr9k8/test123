package com.adventnet.db.adapter;

import java.sql.Timestamp;
import org.apache.commons.lang3.exception.ExceptionUtils;

public class RestoreStatus {
   private BackupRestoreConfigurations.BACKUP_MODE backupMode;
   private long restoreStartTime = -1L;
   private long restoreEndTime = -1L;
   private String zipFileName;
   private BackupRestoreConfigurations.RESTORE_STATUS status = null;
   private BackupRestoreException exceptionContext = null;

   public BackupRestoreConfigurations.BACKUP_MODE getBackupMode() {
      return this.backupMode;
   }

   public void setBackupMode(BackupRestoreConfigurations.BACKUP_MODE backupMode) {
      this.backupMode = backupMode;
   }

   public long getRestoreStartTime() {
      return this.restoreStartTime;
   }

   public void setRestoreStartTime(long restoreStartTime) {
      this.restoreStartTime = restoreStartTime;
   }

   public long getRestoreEndTime() {
      return this.restoreEndTime;
   }

   public void setRestoreEndTime(long restoreEndTime) {
      this.restoreEndTime = restoreEndTime;
   }

   public String getZipFileName() {
      return this.zipFileName;
   }

   public void setZipFileName(String zipFileName) {
      this.zipFileName = zipFileName;
   }

   public BackupRestoreConfigurations.RESTORE_STATUS getStatus() {
      return this.status;
   }

   public void setStatus(BackupRestoreConfigurations.RESTORE_STATUS status) {
      this.status = status;
   }

   public void setExceptionContext(BackupRestoreException exceptionContext) {
      this.exceptionContext = exceptionContext;
   }

   public BackupRestoreException getExceptionContext() {
      return this.exceptionContext;
   }

   @Override
   public String toString() {
      StringBuilder sb = new StringBuilder();
      sb.append("<RestoreStatus backupMode=\"");
      if (this.backupMode != null) {
         sb.append(this.backupMode.name());
      } else {
         sb.append("null");
      }

      sb.append("\" backup_zipname=\"");
      sb.append(this.zipFileName);
      sb.append("\" restore_starttime=\"");
      sb.append(new Timestamp(this.restoreStartTime));
      sb.append("\" restore_endtime=\"");
      sb.append(new Timestamp(this.restoreEndTime));
      sb.append("\" restore_status=\"");
      if (this.status != null) {
         sb.append(this.status.name());
      } else {
         sb.append("null");
      }

      sb.append("\" exceptionContext=\"").append(this.exceptionContext == null ? null : ExceptionUtils.getStackTrace(this.exceptionContext));
      sb.append("\"/>");
      return sb.toString();
   }
}
