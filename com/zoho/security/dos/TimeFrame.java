package com.zoho.security.dos;

public class TimeFrame implements Cloneable {
   public static final int STATIC_WEIGHT = 32;
   private final long startTime;
   private final long endTime;
   protected int accessCount;

   public TimeFrame(long intervalStartTime, long intervalEndTime, int accessCount) {
      this.startTime = intervalStartTime;
      this.endTime = intervalEndTime;
      this.accessCount = accessCount;
   }

   public int incrementAndGetAccessCount() {
      return ++this.accessCount;
   }

   public int incrementAndGetAccessCount(int throttleCreditScore) {
      return this.accessCount += throttleCreditScore;
   }

   public void setAccessCount(int accessCount) {
      this.accessCount = accessCount;
   }

   public int getAccessCount() {
      return this.accessCount;
   }

   public boolean isTimeInRange(long currentAccessTimeInMillis) {
      return currentAccessTimeInMillis >= this.startTime && currentAccessTimeInMillis < this.endTime;
   }

   public long getStartTime() {
      return this.startTime;
   }

   public long getEndTime() {
      return this.endTime;
   }

   public double calculateRemainingTimePeriodInPercentage(long anyTimeWithinTheTimeFrame) {
      return ((double)this.getEndTime() - anyTimeWithinTheTimeFrame) / (this.getEndTime() - this.getStartTime());
   }

   @Override
   public Object clone() throws CloneNotSupportedException {
      return super.clone();
   }
}
