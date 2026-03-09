package com.adventnet.db.adapter;

import java.io.File;
import java.sql.Timestamp;

public class BackupDBParams {
   public long backupID = -1L;
   public BackupRestoreConfigurations.BACKUP_TYPE backupType;
   public long backupStartTime = -1L;
   public long backupEndTime = -1L;
   public String zipFileName;
   public File backupFolder = null;
   public String backupLabelFile;
   public boolean incrementalBackupEnabled = true;
   public long lastIncrementalBackupEndTime = -1L;
   public long prevBackupLastDataFileModifiedTime = -1L;
   public long lastFullBackupStartTime = -1L;
   public String fullbackup_zipname = null;
   public String previous_incr_backup_zipnames = null;
   public String lastDataFileName = null;
   public int backupLabelWaitDuration = 10;
   public BackupRestoreConfigurations.BACKUP_MODE backupMode = BackupRestoreConfigurations.BACKUP_MODE.ONLINE_BACKUP;
   public BackupRestoreConfigurations.BACKUP_CONTENT_TYPE backupContentType = BackupRestoreConfigurations.BACKUP_CONTENT_TYPE.BINARY;
   public long databaseSize = -1L;
   public long backupSize = -1L;
   public long expectedBackupSize = -1L;
   public String remoteBackupDir;
   public String archivePassword;
   public String archiveEncAlgo = "AES256";

   @Override
   public String toString() {
      StringBuilder sb = new StringBuilder();
      sb.append("<BackupDBParams backupID=\"");
      sb.append(this.backupID);
      sb.append("\" backupType=\"");
      if (this.backupType != null) {
         sb.append(this.backupType.name());
      } else {
         sb.append("null");
      }

      sb.append("\" backupStartTime=\"");
      sb.append(new Timestamp(this.backupStartTime));
      sb.append("\" backupEndTime=\"");
      sb.append(new Timestamp(this.backupEndTime));
      sb.append("\" zipFileName=\"");
      sb.append(this.zipFileName);
      sb.append("\" backupFolder=\"");
      sb.append(this.backupFolder);
      sb.append("\" backupLabelFile=\"");
      sb.append(this.backupLabelFile);
      sb.append("\" incrementalBackupEnabled=\"");
      sb.append(this.incrementalBackupEnabled);
      sb.append("\" lastIncrementalBackupEndTime=\"");
      sb.append(new Timestamp(this.lastIncrementalBackupEndTime));
      sb.append("\" lastDataFileName=\"");
      sb.append(this.lastDataFileName);
      sb.append("\" prevBackupLastDataFileModifiedTime=\"");
      sb.append(this.prevBackupLastDataFileModifiedTime);
      sb.append("\" lastFullBackupStartTime=\"");
      sb.append(this.lastFullBackupStartTime);
      sb.append("\" fullbackup_zipname=\"");
      sb.append(this.fullbackup_zipname);
      sb.append("\" previous_incr_backup_zipnames=\"");
      sb.append(this.previous_incr_backup_zipnames);
      sb.append("\" backupLabelWaitDuration=\"");
      sb.append(this.backupLabelWaitDuration);
      sb.append("\" remoteBackupDir=\"");
      sb.append(this.remoteBackupDir);
      sb.append("\" backupMode=\"");
      if (this.backupMode != null) {
         sb.append(this.backupMode.name());
      } else {
         sb.append("null");
      }

      sb.append("\" backupContentType=\"");
      if (this.backupContentType != null) {
         sb.append(this.backupContentType.name());
      } else {
         sb.append("null");
      }

      sb.append("\" databaseSize \"");
      sb.append(this.databaseSize);
      sb.append("\" backupSize \"");
      sb.append(this.backupSize);
      sb.append("\" expectedBackupSize \"");
      sb.append(this.expectedBackupSize);
      if (this.archivePassword != null) {
         sb.append("\" archivePassword= \"");
         sb.append("*****");
         sb.append("\" archiveEncAlgo= \"");
         sb.append(this.archiveEncAlgo);
      }

      sb.append("\"/>");
      return sb.toString();
   }
}
