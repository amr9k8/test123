package com.adventnet.db.migration.report;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

public final class DBMigrationStatusSummary {
   String tabName = null;
   DBMigrationStatusSummary.OperationSummary task = null;
   List<DBMigrationStatusSummary.OperationSummary> executedDurations = new ArrayList<>();
   DBMigrationStatusSummary.OperationSummary tableCreation = new DBMigrationStatusSummary.OperationSummary();
   DBMigrationStatusSummary.OperationSummary dataPopulation = new DBMigrationStatusSummary.OperationSummary();
   Map<String, DBMigrationStatusSummary.OperationSummary> consCreationMap = new ConcurrentHashMap<>();
   long executedIntervalTime = 0L;
   private static final String HEADER_BORDER = new String(new char[140]).replace("\u0000", "=");
   private static final String FOOTER_BORDER = new String(new char[140]).replace("\u0000", "-");

   public DBMigrationStatusSummary(String tableName) {
      this.tabName = tableName;
   }

   protected void setTaskStartTime() {
      if (this.task == null) {
         this.task = new DBMigrationStatusSummary.OperationSummary();
      } else {
         this.executedDurations.add(this.task);
         this.task = new DBMigrationStatusSummary.OperationSummary();
      }

      this.task.startTime = System.currentTimeMillis();
   }

   protected void setTaskEndTime() {
      this.task.endTime = System.currentTimeMillis();
      this.executedIntervalTime = this.executedIntervalTime + (this.task.endTime - this.task.startTime);
   }

   protected void setDataPopulationStartTime() {
      this.dataPopulation.startTime = System.currentTimeMillis();
   }

   protected void setDataPopulationEndTime() {
      this.dataPopulation.endTime = System.currentTimeMillis();
   }

   protected void setTableCreationStartTime() {
      this.tableCreation.startTime = System.currentTimeMillis();
   }

   protected void setTableCreationEndTime() {
      this.tableCreation.endTime = System.currentTimeMillis();
   }

   protected void markStartTimeForCreateConstraint(String constraintName, boolean isTrigger) {
      DBMigrationStatusSummary.OperationSummary opr = this.getOperation(constraintName);
      opr.startTime = System.currentTimeMillis();
      opr.isTrigger = isTrigger;
      this.consCreationMap.put(constraintName, opr);
   }

   protected void markEndTimeForCreateConstraint(String constraintName) {
      DBMigrationStatusSummary.OperationSummary opr = this.getOperation(constraintName);
      opr.endTime = System.currentTimeMillis();
      this.consCreationMap.put(constraintName, opr);
   }

   private DBMigrationStatusSummary.OperationSummary getOperation(String constraintName) {
      DBMigrationStatusSummary.OperationSummary opr = this.consCreationMap.get(constraintName);
      if (opr == null) {
         opr = new DBMigrationStatusSummary.OperationSummary(constraintName);
      }

      return opr;
   }

   @Override
   public String toString() {
      StringBuilder buff = new StringBuilder();
      String nl = System.getProperty("line.separator");
      String format = "%-40s %-30s %-30s %-35s";
      buff.append(nl);
      buff.append(HEADER_BORDER).append(nl);
      buff.append("\t\t\t\tTable name :: ").append(this.tabName).append(nl);
      buff.append(HEADER_BORDER).append(nl);
      buff.append(FOOTER_BORDER).append(nl);
      buff.append("Table creation process summary ").append(nl);
      buff.append(FOOTER_BORDER).append(nl);
      buff.append(String.format(format, "Operation", "Start time", "End time", "Total executed time")).append(nl);
      buff.append(
            String.format(
               format,
               "Table creation ",
               this.getDateTime(this.tableCreation.startTime),
               this.getDateTime(this.tableCreation.endTime),
               this.getExecutedTime(this.tableCreation.startTime, this.tableCreation.endTime)
            )
         )
         .append(nl);
      buff.append(FOOTER_BORDER).append(nl);
      buff.append("Data population process summary ").append(nl);
      buff.append(FOOTER_BORDER).append(nl);
      buff.append(String.format(format, "Operation", "Start time", "End time", "Total executed time")).append(nl);
      buff.append(
            String.format(
               format,
               "Data population ",
               this.getDateTime(this.dataPopulation.startTime),
               this.getDateTime(this.dataPopulation.endTime),
               this.getExecutedTime(this.dataPopulation.startTime, this.dataPopulation.endTime)
            )
         )
         .append(nl);
      buff.append(FOOTER_BORDER).append(nl);
      buff.append("Constraint creation process summary ").append(nl);
      buff.append(FOOTER_BORDER).append(nl);
      buff.append(String.format(format, "Constraint name", "Start time", "End time", "Total executed time")).append(nl);

      for (String consName : this.consCreationMap.keySet()) {
         DBMigrationStatusSummary.OperationSummary opr = this.consCreationMap.get(consName);
         buff.append(
               String.format(
                  format,
                  consName + (opr.isTrigger ? "[TR]" : ""),
                  this.getDateTime(opr.startTime),
                  this.getDateTime(opr.endTime),
                  this.getExecutedTime(opr.startTime, opr.endTime)
               )
            )
            .append(nl);
      }

      buff.append(nl);
      buff.append(FOOTER_BORDER).append(nl);
      buff.append("Task execution summary ").append(nl);
      buff.append(FOOTER_BORDER).append(nl);
      int i = 1;

      for (DBMigrationStatusSummary.OperationSummary opr : this.executedDurations) {
         buff.append(String.format(format, "Execution time of LEVEL" + i++, this.getDateTime(opr.startTime), this.getDateTime(opr.endTime), "")).append(nl);
      }

      buff.append(String.format(format, "Execution time of LEVEL" + i++, this.getDateTime(this.task.startTime), this.getDateTime(this.task.endTime), ""))
         .append(nl);
      buff.append("Total time elapsed to migrate table :::::: ").append(this.getExecutedTime(this.executedIntervalTime)).append(nl);
      buff.append(HEADER_BORDER).append(nl).append(nl).append(nl);
      return buff.toString();
   }

   private String getExecutedTime(long startTime, long endTime) {
      return startTime != 0L && endTime != 0L ? this.getExecutedTime(endTime - startTime) : "Execution incomplete (or) skipped";
   }

   private String getExecutedTime(long executedTime) {
      long totalExecutedSeconds = TimeUnit.MILLISECONDS.toSeconds(executedTime);
      long min = totalExecutedSeconds / 60L;
      long sec = totalExecutedSeconds - min * 60L;
      long msec = TimeUnit.MILLISECONDS.toMillis(executedTime - (TimeUnit.SECONDS.toMillis(sec) + TimeUnit.SECONDS.toMillis(min * 60L)));
      return String.format("%d Min: %d Sec : %d milliSec", min, sec, msec);
   }

   private String getDateTime(long millis) {
      if (millis != 0L) {
         SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS");
         return sdf.format(new Date(millis));
      } else {
         return "Time value not initialized";
      }
   }

   protected class OperationSummary {
      protected boolean isTrigger = false;
      protected String constraintName = null;
      protected long startTime = 0L;
      protected long endTime = 0L;

      protected OperationSummary() {
      }

      protected OperationSummary(String constName) {
         this.constraintName = constName;
      }
   }
}
