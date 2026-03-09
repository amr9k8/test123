package com.adventnet.db.adapter;

import java.io.File;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class BackupResult {
   private String backupFile;
   private String backupFolder;
   private BackupRestoreConfigurations.BACKUP_STATUS backupStatus;
   private long backupStartTime;
   private long backupEndTime;
   private long duration;
   private List<String> tables = new ArrayList<>();
   private BackupRestoreConfigurations.BACKUP_MODE backupMode;
   private List<String> filesToBeCleaned = new ArrayList<>();
   private BackupRestoreConfigurations.BACKUP_TYPE backupType;
   private File dataDirectory;
   private BackupRestoreConfigurations.BACKUP_CONTENT_TYPE backupContentType;
   private long backupSize;
   private String archivePassword;
   private String archiveEncAlgo;

   public BackupResult() {
   }

   public BackupResult(String backupFile) {
      this.backupFile = backupFile;
   }

   public BackupResult(String backupFile, String backupFolder) {
      this(backupFile);
      this.backupFolder = backupFolder;
   }

   public String getBackupFile() {
      return this.backupFile;
   }

   public void setBackupFile(String backupFile) {
      this.backupFile = backupFile;
   }

   public String getBackupFolder() {
      return this.backupFolder;
   }

   public void setBackupFolder(String backupFolder) {
      this.backupFolder = backupFolder;
   }

   public BackupRestoreConfigurations.BACKUP_STATUS getBackupStatus() {
      return this.backupStatus;
   }

   public void setBackupStatus(BackupRestoreConfigurations.BACKUP_STATUS backupStatus) {
      this.backupStatus = backupStatus;
   }

   public long getStartTime() {
      return this.backupStartTime;
   }

   public void setStartTime(long backupStartTime) {
      this.backupStartTime = backupStartTime;
   }

   public long getEndTime() {
      return this.backupEndTime;
   }

   public void setEndTime(long backupEndTime) {
      this.backupEndTime = backupEndTime;
   }

   public long getDuration() {
      return this.duration;
   }

   public void calculateDuration() {
      this.duration = this.backupEndTime - this.backupStartTime;
   }

   public List<String> getTables() {
      return this.tables;
   }

   public void setTables(List<String> tables) {
      this.tables = tables;
   }

   public void addTable(String tableName) {
      this.tables.add(tableName);
   }

   public BackupRestoreConfigurations.BACKUP_MODE getBackupMode() {
      return this.backupMode;
   }

   public void setBackupMode(BackupRestoreConfigurations.BACKUP_MODE backupMode) {
      this.backupMode = backupMode;
   }

   public List<String> getFilesToBeCleaned() {
      return this.filesToBeCleaned;
   }

   public void setFilesToBeCleaned(List<String> filesToBeCleaned) {
      this.filesToBeCleaned = filesToBeCleaned;
   }

   public void addFileToBeCleaned(String fileToBeCleaned) {
      this.filesToBeCleaned.add(fileToBeCleaned);
   }

   public void setBackupType(BackupRestoreConfigurations.BACKUP_TYPE backupType) {
      this.backupType = backupType;
   }

   public BackupRestoreConfigurations.BACKUP_TYPE getBackupType() {
      return this.backupType;
   }

   public File getDataDirectory() {
      return this.dataDirectory;
   }

   public void setDataDirectory(File dataDirectory) {
      this.dataDirectory = dataDirectory;
   }

   public BackupRestoreConfigurations.BACKUP_CONTENT_TYPE getBackupContentType() {
      return this.backupContentType;
   }

   public void setBackupContentType(BackupRestoreConfigurations.BACKUP_CONTENT_TYPE backupContentType) {
      this.backupContentType = backupContentType;
   }

   public long getBackupSize() {
      return this.backupSize;
   }

   public void setBackupSize(long backupSize) {
      this.backupSize = backupSize;
   }

   public void setArchivePassword(String archivePassword) {
      this.archivePassword = archivePassword;
   }

   public String getArchivePassword() {
      return this.archivePassword;
   }

   public void setArchiveEncAlgo(String archiveEncAlgo) {
      this.archiveEncAlgo = archiveEncAlgo;
   }

   public String getArchiveEncAlgo() {
      return this.archiveEncAlgo;
   }

   @Override
   public String toString() {
      StringBuilder sb = new StringBuilder();
      sb.append("<BackupRestoreResult backupFile=\"");
      sb.append(this.backupFile);
      sb.append("\" backupFolder=\"");
      sb.append(this.backupFolder);
      sb.append("\" backupStatus=\"");
      sb.append(this.backupStatus.name());
      sb.append("\" backupStartTime=\"");
      sb.append(new Timestamp(this.backupStartTime));
      sb.append("\" backupEndTime=\"");
      sb.append(new Timestamp(this.backupEndTime));
      sb.append("\" duration=\"");
      sb.append(this.duration);
      sb.append("\" tables=\"");
      sb.append(this.tables);
      sb.append("\" backupMode=\"");
      if (this.backupMode != null) {
         sb.append(this.backupMode.name());
      } else {
         sb.append("null");
      }

      sb.append("\" filesToBeCleaned=\"");
      sb.append(this.filesToBeCleaned);
      sb.append("\" backupType=\"");
      if (this.backupType != null) {
         sb.append(this.backupType.name());
      } else {
         sb.append("null");
      }

      sb.append("\" backupContentType=\"");
      if (this.backupContentType != null) {
         sb.append(this.backupContentType.name());
      } else {
         sb.append("null");
      }

      sb.append("\" dataDirectory=\"");
      sb.append(this.dataDirectory);
      sb.append("\" backupSize \"");
      sb.append(this.backupSize);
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
