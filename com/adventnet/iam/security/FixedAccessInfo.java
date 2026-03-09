package com.adventnet.iam.security;

import com.zoho.security.dos.TimeFrame;
import java.util.Calendar;
import java.util.Map.Entry;

public class FixedAccessInfo extends InMemCacheAccessInfo {
   protected final TimeFrame[] throttleTimeFrameArray = new TimeFrame[this.throttlesRule.getThrottleRuleMap().size()];
   protected final int weight = 12 + 32 * this.throttleTimeFrameArray.length;

   protected FixedAccessInfo(String throttlesKey, ThrottlesRule throttlesRule) {
      super(throttlesKey, throttlesRule);
   }

   @Override
   public synchronized AccessInfoLock tryLock(long currentAccessTimeInMillis, int throttleCreditScore) {
      return super.tryLock(currentAccessTimeInMillis, throttleCreditScore);
   }

   @Override
   protected boolean isLockReleasedNow(long currentAccessTimeInMillis) {
      return this.isLockPeriodExpired(currentAccessTimeInMillis, this.lock);
   }

   @Override
   protected AccessInfoLock lockAccessWhenViolatesThreshold(long currentAccessTimeInMillis) {
      AccessInfoLock lock = null;
      Calendar currentCalendar = Calendar.getInstance();
      currentCalendar.setTimeInMillis(currentAccessTimeInMillis);
      int throttleTimeFrameIndex = -1;

      for (ThrottleRule throttleRule : this.throttlesRule.getThrottleRuleMap().values()) {
         TimeFrame throttleTimeFrame = this.slideTimeFrame(throttleRule, currentCalendar, ++throttleTimeFrameIndex);
         int accessCount = throttleTimeFrame.getAccessCount();
         if (!this.isLocked() && accessCount + this.throttleCreditScore > throttleRule.getThreshold()) {
            accessCount += this.throttleCreditScore;
            lock = this.lock(
               throttleRule, currentAccessTimeInMillis, new TimeFrame(throttleTimeFrame.getStartTime(), throttleTimeFrame.getEndTime(), accessCount)
            );
         }

         this.throttleDurationVsAccessCount.put(throttleRule.getDuration(), accessCount);
      }

      return lock;
   }

   private TimeFrame slideTimeFrame(ThrottleRule throttleRule, Calendar currentCalendar, int throttleTimeFrameIndex) {
      TimeFrame throttleTimeFrame = this.throttleTimeFrameArray[throttleTimeFrameIndex];
      if (throttleTimeFrame == null || !throttleTimeFrame.isTimeInRange(currentCalendar.getTimeInMillis())) {
         this.throttleTimeFrameArray[throttleTimeFrameIndex] = throttleTimeFrame = this.createTimeFrame(throttleRule, currentCalendar, 0);
      }

      return throttleTimeFrame;
   }

   protected TimeFrame createTimeFrame(ThrottleRule throttleRule, Calendar currentCalendar, int accessCount) {
      long currentAccessTimeInMillis = currentCalendar.getTimeInMillis();
      long floorTimeInMillis = currentAccessTimeInMillis - currentAccessTimeInMillis % throttleRule.getDuration();
      return new TimeFrame(floorTimeInMillis, floorTimeInMillis + throttleRule.getDuration(), accessCount);
   }

   @Override
   protected void setAccessInfoExpireTime(long currentAccessTimeInMillis) {
      for (int i = 0; i < this.throttlesRule.getThrottleRuleMap().size(); i++) {
         long expireTime = this.throttleTimeFrameArray[i].getEndTime();
         if (expireTime > this.expireUnixTimeInMillis) {
            this.expireUnixTimeInMillis = expireTime;
         }
      }
   }

   @Override
   protected void updateAccess(long currentAccessTimeInMillis) {
      int throttleTimeFrameIndex = 0;

      for (Entry<Long, Integer> entry : this.throttleDurationVsAccessCount.entrySet()) {
         int accessCount = this.throttleTimeFrameArray[throttleTimeFrameIndex++].incrementAndGetAccessCount(this.throttleCreditScore);
         this.throttleDurationVsAccessCount.put(entry.getKey(), accessCount);
      }
   }

   private AccessInfoLock lock(ThrottleRule violatedThrottle, long violatedTimeInMillis, TimeFrame violatedTimeFrame) {
      return new FixedWindowAccessInfoLock(this.throttlesRule, violatedThrottle, violatedTimeInMillis, violatedTimeFrame);
   }

   @Override
   protected boolean isLockPeriodExpired(long currentAccessTimeInMillis, AccessInfoLock lock) {
      return !((FixedWindowAccessInfoLock)lock).getViolatedTimeFrame().isTimeInRange(currentAccessTimeInMillis);
   }

   @Override
   public long getWeight() {
      return this.weight;
   }
}
