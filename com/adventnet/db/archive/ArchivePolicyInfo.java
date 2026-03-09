package com.adventnet.db.archive;

import java.io.Serializable;
import java.util.logging.Logger;

public class ArchivePolicyInfo implements Serializable, Cloneable {
   private Long archivePolicyID = null;
   private String archivePolicyName = null;
   private String tableName = null;
   private String archiveMode = "PULL";
   private Long threshold = null;
   private Long dataSourceID = null;
   private String criteriaString = "";
   private boolean isBackupEnabled = false;
   private int rotateArchive = -1;
   private String archivePattern = null;
   private ArchiveNotificationHandler notificationHandler = null;
   static final Logger LOGGER = Logger.getLogger(ArchiveTableInfo.class.getName());

   public ArchivePolicyInfo(
      Long archivePolicyID,
      String archivePolicyName,
      String tableName,
      String criteriaString,
      Long threshold,
      String archiveMode,
      Long dataSourceID,
      boolean isBackupEnabled,
      int rotateArchive,
      String archivePattern
   ) {
      this(
         archivePolicyID,
         archivePolicyName,
         tableName,
         criteriaString,
         threshold,
         archiveMode,
         dataSourceID,
         isBackupEnabled,
         rotateArchive,
         archivePattern,
         (ArchiveNotificationHandler)null
      );
   }

   public ArchivePolicyInfo(
      Long archivePolicyID,
      String archivePolicyName,
      String tableName,
      String criteriaString,
      Long threshold,
      String archiveMode,
      Long dataSourceID,
      boolean isBackupEnabled,
      int rotateArchive,
      String archivePattern,
      ArchiveNotificationHandler handler
   ) {
      this.archivePolicyID = archivePolicyID;
      this.archivePolicyName = archivePolicyName;
      this.tableName = tableName;
      this.archiveMode = archiveMode;
      this.threshold = threshold;
      this.dataSourceID = dataSourceID;
      this.criteriaString = criteriaString;
      this.isBackupEnabled = isBackupEnabled;
      this.rotateArchive = rotateArchive;
      this.archivePattern = archivePattern;
      this.notificationHandler = handler;
   }

   public ArchivePolicyInfo() {
   }

   public void setArchivePolicyID(Long policyID) {
      this.archivePolicyID = policyID;
   }

   public Long getArchivePolicyID() {
      return this.archivePolicyID;
   }

   public void setArchivePolicyName(String policyName) {
      this.archivePolicyName = policyName;
   }

   public String getArchivePolicyName() {
      return this.archivePolicyName;
   }

   public void setTableName(String tableName) {
      this.tableName = tableName;
   }

   public String getTableName() {
      return this.tableName;
   }

   public void setArchiveMode(String mode) {
      this.archiveMode = mode;
   }

   public String getArchiveMode() {
      return this.archiveMode;
   }

   public void setThreshold(Long value) {
      this.threshold = value;
   }

   public Long getThreshold() {
      return this.threshold;
   }

   public void setCriteria(String criteria) {
      this.criteriaString = criteria;
   }

   public String getCriteriaString() {
      return this.criteriaString;
   }

   public void setBackupEnabled(boolean status) {
      this.isBackupEnabled = status;
   }

   public Boolean isBackupEnabled() {
      return this.isBackupEnabled;
   }

   public void setRotationCount(int count) {
      this.rotateArchive = count;
   }

   public int getRotationCount() {
      return this.rotateArchive;
   }

   public void setArchivePattern(String pattern) {
      this.archivePattern = pattern;
   }

   public String getArchivePattern() {
      return this.archivePattern;
   }

   public void setDataSourceID(Long sourceID) {
      this.dataSourceID = sourceID;
   }

   public Long getDataSourceID() {
      return this.dataSourceID;
   }

   public void setNotificationHandler(ArchiveNotificationHandler handler) {
      this.notificationHandler = handler;
   }

   public ArchiveNotificationHandler getNotificationHandler() {
      return this.notificationHandler;
   }

   @Override
   public String toString() {
      return "\n=================================\nID : "
         + this.archivePolicyID
         + "\nName : "
         + this.archivePolicyName
         + "\nTable Name : "
         + this.tableName
         + "\nCriteria : "
         + this.criteriaString
         + "\nThreshold : "
         + this.threshold
         + "\nMode : "
         + this.archiveMode
         + "\nData Source ID : "
         + this.dataSourceID
         + "\n=================================";
   }

   @Override
   public Object clone() {
      return new ArchivePolicyInfo(
         this.archivePolicyID,
         this.archivePolicyName,
         this.tableName,
         this.criteriaString,
         this.threshold,
         this.archiveMode,
         this.dataSourceID,
         this.isBackupEnabled,
         this.rotateArchive,
         this.archivePattern
      );
   }

   @Override
   public boolean equals(Object obj) {
      ArchivePolicyInfo archivePolicy = null;
      if (!(obj instanceof ArchivePolicyInfo)) {
         return false;
      } else {
         archivePolicy = (ArchivePolicyInfo)obj;
         if (this.archivePolicyID != null) {
            if (archivePolicy.getArchivePolicyID() == null || !this.archivePolicyID.equals(archivePolicy.getArchivePolicyID())) {
               return false;
            }
         } else if (archivePolicy.getArchivePolicyID() != null) {
            return false;
         }

         if (this.archivePolicyName != null) {
            if (archivePolicy.getArchivePolicyName() == null || !this.archivePolicyName.equals(archivePolicy.getArchivePolicyName())) {
               return false;
            }
         } else if (archivePolicy.getArchivePolicyName() != null) {
            return false;
         }

         if (archivePolicy.getArchiveMode() != null && this.archiveMode.equals(archivePolicy.getArchiveMode())) {
            if (this.archivePattern != null) {
               if (archivePolicy.getArchivePattern() == null || !this.archivePattern.equals(archivePolicy.getArchivePattern())) {
                  return false;
               }
            } else if (archivePolicy.getArchivePattern() != null) {
               return false;
            }

            if (archivePolicy.getCriteriaString() != null && this.criteriaString.equals(archivePolicy.getCriteriaString())) {
               if (this.dataSourceID != null) {
                  if (archivePolicy.getDataSourceID() == null || !this.dataSourceID.equals(archivePolicy.getDataSourceID())) {
                     return false;
                  }
               } else if (archivePolicy.getDataSourceID() != null) {
                  return false;
               }

               if (this.tableName != null) {
                  if (archivePolicy.getTableName() == null || !this.tableName.equals(archivePolicy.getTableName())) {
                     return false;
                  }
               } else if (archivePolicy.getTableName() != null) {
                  return false;
               }

               if (this.threshold != null) {
                  if (archivePolicy.getThreshold() == null || !this.threshold.equals(archivePolicy.getThreshold())) {
                     return false;
                  }
               } else if (archivePolicy.getThreshold() != null) {
                  return false;
               }

               if (this.notificationHandler != null) {
                  if (archivePolicy.getNotificationHandler() == null || !this.notificationHandler.equals(archivePolicy.getNotificationHandler())) {
                     return false;
                  }
               } else if (archivePolicy.getNotificationHandler() != null) {
                  return false;
               }

               return this.rotateArchive == archivePolicy.getRotationCount();
            } else {
               return false;
            }
         } else {
            return false;
         }
      }
   }

   @Override
   public int hashCode() {
      int hash = 7;
      hash = hash * 5 + (this.archivePolicyID != null ? this.archivePolicyID.hashCode() : 0);
      return hash * 13 + (this.archivePolicyName != null ? this.archivePolicyName.hashCode() : 0);
   }
}
