package com.zoho.waf.agent.ratelimiter.server;

public class TimeFrame implements Cloneable {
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

   @Override
   public Object clone() throws CloneNotSupportedException {
      return super.clone();
   }
}
