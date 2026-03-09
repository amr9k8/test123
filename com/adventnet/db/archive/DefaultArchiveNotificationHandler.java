package com.adventnet.db.archive;

import com.adventnet.ds.query.ArchiveTable;
import com.adventnet.persistence.DataObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class DefaultArchiveNotificationHandler implements ArchiveNotificationHandler {
   private ArchivePolicyInfo currentPolicy;
   private List<String> unprocessedTableNames;
   private List<String> processedTableNames = new ArrayList<>();
   private Map<String, ArchiveTable> archiveMap;
   private boolean startedArchiving = false;
   private boolean completedArchiving = false;
   private String currentTable = null;
   private int statusCode = -1;

   @Override
   public void currentRunningPolicy(ArchivePolicyInfo policy) {
      this.currentPolicy = policy;
   }

   public ArchivePolicyInfo getCurrentRunningPolicy() {
      return this.currentPolicy;
   }

   @Override
   public void tableNamesToBeArchived(List<String> tableNameList) {
      this.unprocessedTableNames = tableNameList;
   }

   public List<String> getTableNamesToBeArchived() {
      return this.unprocessedTableNames;
   }

   @Override
   public void archiveMap(Map<String, ArchiveTable> archiveMap) {
      this.archiveMap = archiveMap;
   }

   public Map<String, ArchiveTable> getArchiveMap() {
      return this.archiveMap;
   }

   @Override
   public void startedArchiving(boolean start) {
      this.startedArchiving = start;
   }

   @Override
   public void processTable(String tableName) {
      this.currentTable = tableName;
   }

   @Override
   public void finishedTable(String tableName) {
      this.processedTableNames.add(tableName);
   }

   public boolean isStartedArchiving() {
      return this.startedArchiving;
   }

   public boolean isCompletedArchiving() {
      return this.completedArchiving;
   }

   @Override
   public void completedArchiving(boolean completed, int statusCode, DataObject archiveTableDetails) {
      this.completedArchiving = completed;
      this.statusCode = statusCode;
   }

   public String getCurrentTable() {
      return this.currentTable;
   }

   public List<String> getCompletedList() {
      return this.processedTableNames;
   }

   public int getCompletedStatusCode() {
      return this.statusCode;
   }
}
