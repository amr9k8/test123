package com.adventnet.audit.internal;

public class AuditNotifyCriteriaStatus {
   private String principal;
   private String criteria;
   private long repeatCount;
   private long currentCount = 0L;
   private long lastOccurrenceTime;

   public AuditNotifyCriteriaStatus(String principal, String criteria, long repeatCount, long occurTime) {
      this.principal = principal;
      this.criteria = criteria;
      this.repeatCount = repeatCount;
      this.lastOccurrenceTime = occurTime;
      this.currentCount = 1L;
   }

   public String getPrincipal() {
      return this.principal;
   }

   public String getCriteria() {
      return this.criteria;
   }

   public long getRepeatCount() {
      return this.repeatCount;
   }

   public long getCurrentCount() {
      return this.currentCount;
   }

   public void setLastOccurrenceTime(long lastOccurrenceTime) {
      this.lastOccurrenceTime = lastOccurrenceTime;
   }

   public long getLastOccurrenceTime() {
      return this.lastOccurrenceTime;
   }

   public void incrementCurrentCount(long count, long lastOccurrenceTime) {
      this.currentCount += count;
      this.lastOccurrenceTime = lastOccurrenceTime;
   }

   public void setCurrentCount(long currentCount) {
      this.currentCount = currentCount;
   }
}
