package com.adventnet.iam.security;

import com.zoho.security.dos.TimeFrame;
import java.util.Calendar;

public class SlidingAccessInfo extends FixedAccessInfo {
   private final int[] previousTimeFrameAccessCounts = new int[this.throttlesRule.getThrottleRuleMap().size()];
   private final long weight = (long)(this.weight + 12 + 4 * this.previousTimeFrameAccessCounts.length);

   protected SlidingAccessInfo(String throttlesKey, ThrottlesRule throttlesRule) {
      super(throttlesKey, throttlesRule);
   }

   @Override
   public synchronized AccessInfoLock tryLock(long currentAccessTimeInMillis) {
      return super.tryLock(currentAccessTimeInMillis);
   }

   @Override
   protected AccessInfoLock lockAccessWhenViolatesThreshold(long currentAccessTimeInMillis) {
      Calendar currentCalendar = Calendar.getInstance();
      currentCalendar.setTimeInMillis(currentAccessTimeInMillis);
      AccessInfoLock lock = null;
      int throttleTimeFrameIndex = -1;

      for (ThrottleRule throttleRule : this.throttlesRule.getThrottleRuleMap().values()) {
         throttleTimeFrameIndex++;
         int accessCount = 0;
         TimeFrame throttleCurrentTimeFrame = this.slideTimeFrame(throttleRule, currentCalendar, currentAccessTimeInMillis, throttleTimeFrameIndex);
         int accessCountTakenFromPreviousTimeFrame = this.previousTimeFrameAccessCounts[throttleTimeFrameIndex] > 0
            ? (int)(
               this.previousTimeFrameAccessCounts[throttleTimeFrameIndex]
                  * throttleCurrentTimeFrame.calculateRemainingTimePeriodInPercentage(currentAccessTimeInMillis)
            )
            : 0;
         accessCount = throttleCurrentTimeFrame.getAccessCount() + accessCountTakenFromPreviousTimeFrame;
         if (lock == null && accessCount + this.throttleCreditScore > throttleRule.getThreshold()) {
            accessCount += this.throttleCreditScore;
            lock = new SlidingWindowAccessInfoLock(
               this.throttlesRule,
               throttleRule,
               currentAccessTimeInMillis,
               throttleCurrentTimeFrame,
               this.previousTimeFrameAccessCounts[throttleTimeFrameIndex],
               accessCountTakenFromPreviousTimeFrame
            );
         }

         this.throttleDurationVsAccessCount.put(throttleRule.getDuration(), accessCount);
      }

      return lock;
   }

   private TimeFrame slideTimeFrame(ThrottleRule throttleRule, Calendar currentCalendar, long currentAccessTimeInMillis, int throttleTimeFrameIndex) {
      TimeFrame throttleTimeFrame = this.throttleTimeFrameArray[throttleTimeFrameIndex];
      if (throttleTimeFrame == null) {
         this.throttleTimeFrameArray[throttleTimeFrameIndex] = throttleTimeFrame = this.createTimeFrame(throttleRule, currentCalendar, 0);
      } else if (!throttleTimeFrame.isTimeInRange(currentAccessTimeInMillis)) {
         this.previousTimeFrameAccessCounts[throttleTimeFrameIndex] = currentAccessTimeInMillis < throttleTimeFrame.getEndTime() + throttleRule.getDuration()
            ? throttleTimeFrame.getAccessCount()
            : 0;
         this.throttleTimeFrameArray[throttleTimeFrameIndex] = throttleTimeFrame = this.createTimeFrame(throttleRule, currentCalendar, 0);
      }

      return throttleTimeFrame;
   }

   @Override
   protected void setAccessInfoExpireTime(long currentAccessTimeInMillis) {
      int i = 0;

      for (Long throttleDuration : this.throttlesRule.getThrottleRuleMap().keySet()) {
         long expireTime = this.throttleTimeFrameArray[i++].getEndTime() + throttleDuration;
         if (expireTime > this.expireUnixTimeInMillis) {
            this.expireUnixTimeInMillis = expireTime;
         }
      }
   }

   @Override
   public long getWeight() {
      return this.weight;
   }
}
