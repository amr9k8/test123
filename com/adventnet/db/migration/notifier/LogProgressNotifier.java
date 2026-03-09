package com.adventnet.db.migration.notifier;

import java.util.List;
import java.util.logging.Logger;

public class LogProgressNotifier implements ProgressNotifier {
   private static final Logger LOGGER = Logger.getLogger(LogProgressNotifier.class.getName());

   @Override
   public void initialize(List<String> tableNames, int maxOperations) {
   }

   @Override
   public void migrationStarted() {
      this.printMessage("DBMigration process started");
   }

   @Override
   public void startedProcessingTable(String tableName) {
   }

   @Override
   public void startedLevel1(String tableName) {
   }

   @Override
   public void startedLevel2(String tableName) {
   }

   @Override
   public void completedPercentageOfLevel1(String tableName, int percentage) {
   }

   @Override
   public void completedPercentageOfLevel2(String tableName, int percentage) {
   }

   @Override
   public void migratedRows(String tableName, long totalNoOfRows, long migratedRows) {
   }

   @Override
   public void completedLevel1(String tableName) {
   }

   @Override
   public void completedLevel2(String tableName) {
   }

   @Override
   public void completedProcessingTable(String tableName) {
   }

   @Override
   public void isFailed(String tableName) {
      this.printMessage("Exception occured while migrating table [" + tableName + "].");
   }

   @Override
   public void migrationStopped() {
      this.printMessage("Migration process interrupted.");
   }

   @Override
   public void startedLevel1Process() {
      this.printMessage("Creating tables and migrating data.");
   }

   @Override
   public void startedLevel2Process() {
      this.printMessage("Creating table relations.");
   }

   @Override
   public void completedLevel1Process() {
      this.printMessage("Completed creating and migrating tables");
   }

   @Override
   public void completedLevel2Process() {
      this.printMessage("Completed creating fk constraints");
   }

   @Override
   public void printMessage(String message) {
      LOGGER.info(message);
   }
}
