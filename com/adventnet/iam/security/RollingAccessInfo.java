package com.adventnet.iam.security;

import com.zoho.security.dos.TimeFrame;
import com.zoho.security.util.HashUtil;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.Map;
import java.util.Map.Entry;

public class RollingAccessInfo extends InMemCacheAccessInfo {
   protected LinkedList<TimeFrame> throttleTimeFrames = new LinkedList<>();
   protected Map<Long, LinkedList<Long>> throttleDurationVsViolatedTimes = null;
   protected Map<Long, TimeFrame> throttleDurationVsLastViolatedTimeFrame = null;

   protected RollingAccessInfo(String throttlesKey, ThrottlesRule throttlesRule) {
      super(throttlesKey, throttlesRule);
   }

   @Override
   public synchronized AccessInfoLock tryLock(long currentAccessTimeInMillis) {
      return super.tryLock(currentAccessTimeInMillis);
   }

   @Override
   protected boolean isLockReleasedNow(long currentAccessTimeInMillis) {
      return this.lock.getLockType() != ThrottleRule.LockType.HIP && this.isLockPeriodExpired(currentAccessTimeInMillis, this.lock);
   }

   @Override
   protected AccessInfoLock lockAccessWhenViolatesThreshold(long currentAccessTimeInMillis) throws IAMSecurityException {
      AccessInfoLock lock = null;

      for (ThrottleRule throttleRule : this.throttlesRule.getThrottleRuleMap().values()) {
         Object[] accessInfo = new Object[2];
         int throttleAccessCount = this.calculateAccessCount(currentAccessTimeInMillis, throttleRule, accessInfo);
         if (!this.isLocked() && throttleAccessCount + this.throttleCreditScore > throttleRule.getThreshold()) {
            throttleAccessCount += this.throttleCreditScore;
            lock = this.lock(
               (RollingWindowThrottleRule)throttleRule,
               currentAccessTimeInMillis,
               (TimeFrame)accessInfo[0],
               this.throttleTimeFrames.getLast(),
               (Integer)accessInfo[1]
            );
         }

         this.throttleDurationVsAccessCount.put(throttleRule.getDuration(), throttleAccessCount);
      }

      return lock;
   }

   private int calculateAccessCount(long currentAccessTimeInMillis, ThrottleRule throttleRule, Object[] accessInfo) {
      TimeFrame throttleStartTimeFrame = null;
      int throttleAccessCount = 0;
      int accessCountTakenFromOutOfDurationTimeFrame = 0;
      Iterator<TimeFrame> timeFramesItr = this.throttleTimeFrames.descendingIterator();
      TimeFrame violatedThrottleTimeFrame = this.getViolatedTimeFrame(throttleRule.getDuration());

      while (timeFramesItr.hasNext()) {
         TimeFrame timeFrame = timeFramesItr.next();
         long timeFrameStartTime = timeFrame.getStartTime();
         int timeFrameAccessCount = timeFrame.getAccessCount();
         if (currentAccessTimeInMillis - timeFrameStartTime > throttleRule.getDuration()) {
            long throttleWindowStartTimeInMillis = currentAccessTimeInMillis - throttleRule.getDuration();
            if (timeFrame.isTimeInRange(throttleWindowStartTimeInMillis)) {
               timeFrameAccessCount = violatedThrottleTimeFrame != null && violatedThrottleTimeFrame.getStartTime() == timeFrameStartTime
                  ? timeFrameAccessCount - violatedThrottleTimeFrame.getAccessCount()
                  : timeFrameAccessCount;
               throttleStartTimeFrame = timeFrame;
               accessCountTakenFromOutOfDurationTimeFrame = (int)(
                  timeFrameAccessCount * timeFrame.calculateRemainingTimePeriodInPercentage(throttleWindowStartTimeInMillis)
               );
            }
            break;
         }

         if (violatedThrottleTimeFrame != null && violatedThrottleTimeFrame.getStartTime() == timeFrameStartTime) {
            throttleStartTimeFrame = timeFrame;
            accessCountTakenFromOutOfDurationTimeFrame = timeFrameAccessCount - violatedThrottleTimeFrame.getAccessCount();
            break;
         }

         throttleStartTimeFrame = timeFrame;
         throttleAccessCount += timeFrameAccessCount;
      }

      accessInfo[0] = throttleStartTimeFrame;
      accessInfo[1] = accessCountTakenFromOutOfDurationTimeFrame;
      return throttleAccessCount;
   }

   @Override
   protected void updateAccess(long currentAccessTimeInMillis) {
      TimeFrame lastTimeFrame = this.throttleTimeFrames.size() > 0 ? this.throttleTimeFrames.getLast() : null;
      if (lastTimeFrame != null && lastTimeFrame.isTimeInRange(currentAccessTimeInMillis)) {
         lastTimeFrame.incrementAndGetAccessCount(this.throttleCreditScore);
      } else {
         lastTimeFrame = new TimeFrame(currentAccessTimeInMillis, currentAccessTimeInMillis + this.throttlesRule.getTimeLogInterval(), this.throttleCreditScore);
         this.throttleTimeFrames.add(lastTimeFrame);
      }

      for (Entry<Long, Integer> entry : this.throttleDurationVsAccessCount.entrySet()) {
         this.throttleDurationVsAccessCount.put(entry.getKey(), entry.getValue() + this.throttleCreditScore);
      }
   }

   private AccessInfoLock lock(
      RollingWindowThrottleRule violatedThrottle,
      long violatedTimeInMillis,
      TimeFrame startTimeFrame,
      TimeFrame violatedTimeFrame,
      int accessCountTakenFromOutTimeFrame
   ) {
      AccessInfoLock lock = null;
      RollingWindowAccessInfoLock var10;
      if (violatedThrottle.getLockType() == ThrottleRule.LockType.HIP) {
         String hipCode = SimpleCaptchaUtil.getCaptchaString();
         String hipDigest = HashUtil.SHA512(hipCode + System.currentTimeMillis());
         var10 = new RollingWindowAccessInfoLock(
            this.throttlesRule, violatedThrottle, violatedTimeInMillis, startTimeFrame, accessCountTakenFromOutTimeFrame, hipCode, hipDigest
         );
         this.addHIPToCache(hipDigest, hipCode);
      } else {
         long consolidatedLockPeriodInMillis = violatedThrottle.isProgressiveLockDefined()
            ? this.calculateProgressiveLockPeriod(violatedThrottle, violatedTimeInMillis)
            : violatedThrottle.getLockPeriod();
         var10 = new RollingWindowAccessInfoLock(
            this.throttlesRule, violatedThrottle, violatedTimeInMillis, startTimeFrame, accessCountTakenFromOutTimeFrame, consolidatedLockPeriodInMillis
         );
      }

      this.setViolatedThrottleTimeFrame(violatedThrottle, violatedTimeFrame);
      return var10;
   }

   private void addThrottleViolationTime(RollingWindowThrottleRule violatedThrottle, long violationTime) {
      if (this.throttleDurationVsViolatedTimes == null) {
         this.throttleDurationVsViolatedTimes = new HashMap<>();
      }

      LinkedList<Long> violationTimes = this.throttleDurationVsViolatedTimes.get(violatedThrottle.getDuration());
      if (violationTimes == null) {
         violationTimes = new LinkedList<>();
         this.throttleDurationVsViolatedTimes.put(violatedThrottle.getDuration(), violationTimes);
      }

      violationTimes.add(violationTime);
   }

   private long calculateProgressiveLockPeriod(RollingWindowThrottleRule violatedThrottle, long violationTime) {
      this.addThrottleViolationTime(violatedThrottle, violationTime);
      LinkedList<Long> violationTimes = this.throttleDurationVsViolatedTimes.get(violatedThrottle.getDuration());
      Iterator<Long> urlThresholdViolationsTimesDecendingIterator = violationTimes.descendingIterator();
      long factor = 1L;

      int violationCount;
      for (violationCount = 0; urlThresholdViolationsTimesDecendingIterator.hasNext(); violationCount++) {
         Long previousViolationTime = urlThresholdViolationsTimesDecendingIterator.next();
         if (violationTime - previousViolationTime > violatedThrottle.getWatchTime()) {
            break;
         }
      }

      if (violationCount > violatedThrottle.getViolationLimit()) {
         factor = DoSController.calculateLockFactor(violationCount, violatedThrottle.getViolationLimit(), violatedThrottle.getLockFactor());
      }

      return violatedThrottle.getLockPeriod() * factor;
   }

   private void setViolatedThrottleTimeFrame(ThrottleRule violatedThrottle, TimeFrame lastTimeFrame) {
      if (this.throttleDurationVsLastViolatedTimeFrame == null) {
         this.throttleDurationVsLastViolatedTimeFrame = new HashMap<>();
      }

      try {
         this.throttleDurationVsLastViolatedTimeFrame.put(violatedThrottle.getDuration(), (TimeFrame)lastTimeFrame.clone());
      } catch (CloneNotSupportedException var4) {
      }
   }

   private TimeFrame getViolatedTimeFrame(long throttleDuration) {
      return this.throttleDurationVsLastViolatedTimeFrame != null ? this.throttleDurationVsLastViolatedTimeFrame.get(throttleDuration) : null;
   }

   @Override
   protected boolean isLockPeriodExpired(long currentAccessTimeInMillis, AccessInfoLock lock) {
      return currentAccessTimeInMillis - lock.getViolatedTimeInMillis() > ((RollingWindowAccessInfoLock)lock).getLockPeriodInMillis();
   }

   @Override
   public AccessInfoLock verifyHip(String userEnteredHipCode) {
      return super.verifyHip(userEnteredHipCode);
   }

   @Override
   protected void refreshHIPLock(RollingWindowAccessInfoLock rLock) {
      this.lock = rLock;
   }

   @Override
   protected void cleanUpRollingWindowOutdatedEntries(long currentAccessTimeInMillis) {
      while (
         this.throttleTimeFrames.size() > 0
            && currentAccessTimeInMillis - this.throttleTimeFrames.getFirst().getStartTime() > this.throttlesRule.getMaxDuration()
      ) {
         this.throttleTimeFrames.remove();
      }

      if (this.throttleDurationVsViolatedTimes != null) {
         for (Long violatedThrottleDuration : this.throttleDurationVsViolatedTimes.keySet()) {
            LinkedList<Long> violatedTimes = this.throttleDurationVsViolatedTimes.get(violatedThrottleDuration);
            long violationWindowStartTime = currentAccessTimeInMillis
               - ((RollingWindowThrottleRule)this.throttlesRule.getThrottleRule(violatedThrottleDuration)).getWatchTime();

            while (violatedTimes.size() > 0 && violatedTimes.getFirst() < violationWindowStartTime) {
               violatedTimes.remove();
            }
         }
      }
   }

   @Override
   public void unLock() {
      super.unLock();
   }

   @Override
   protected void setAccessInfoExpireTime(long currentAccessTimeInMillis) {
      long expireTime;
      if (this.lock == null) {
         expireTime = currentAccessTimeInMillis + this.throttlesRule.getMaxDuration();
      } else {
         expireTime = this.lock.getLockType() == ThrottleRule.LockType.HIP
            ? -1L
            : this.lock.getViolatedTimeInMillis() + ((RollingWindowAccessInfoLock)this.lock).getLockPeriodInMillis();
      }

      if (expireTime == -1L || expireTime > this.expireUnixTimeInMillis) {
         this.expireUnixTimeInMillis = expireTime;
      }
   }

   @Override
   public long getWeight() {
      return 12 + 32 * this.throttleTimeFrames.size();
   }
}
