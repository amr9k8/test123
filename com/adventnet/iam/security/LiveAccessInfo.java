package com.adventnet.iam.security;

import java.util.concurrent.atomic.AtomicInteger;

public class LiveAccessInfo extends InMemCacheAccessInfo {
   private LiveWindowThrottleRule liveWindowThrottleRule;

   protected LiveAccessInfo(String throttlesKey, ThrottlesRule throttlesRule) {
      super(throttlesKey, throttlesRule);
      this.liveWindowThrottleRule = (LiveWindowThrottleRule)throttlesRule.getThrottleRuleMap().get(0L);
   }

   @Override
   public AccessInfoLock tryLock(int throttleCreditScore) {
      this.throttleCreditScore = throttleCreditScore;
      LIVE_WINDOW_CACHE.putIfAbsent(this.throttlesKey, new AtomicInteger(0));
      int liveAccessCount = LIVE_WINDOW_CACHE.get(this.throttlesKey).addAndGet(throttleCreditScore);
      if (liveAccessCount > this.liveWindowThrottleRule.getThreshold()) {
         this.lock = new LiveWindowAccessInfoLock(this.throttlesRule, this.liveWindowThrottleRule, System.currentTimeMillis());
      }

      this.throttleDurationVsAccessCount.put(this.liveWindowThrottleRule.getDuration(), liveAccessCount);
      return this.lock;
   }

   @Override
   public void accessExit() {
      LIVE_WINDOW_CACHE.get(this.throttlesKey).addAndGet(-this.throttleCreditScore);
      long duration = this.liveWindowThrottleRule.getDuration();
      int liveCount = this.throttleDurationVsAccessCount.get(duration) - this.throttleCreditScore;
      if (liveCount < 0) {
         liveCount = 0;
      }

      this.throttleDurationVsAccessCount.put(duration, liveCount);
   }

   public LiveWindowThrottleRule getThrottleRule() {
      return this.liveWindowThrottleRule;
   }

   @Override
   protected boolean isLockReleasedNow(long currentAccessTimeInMillis) {
      return false;
   }

   @Override
   protected AccessInfoLock lockAccessWhenViolatesThreshold(long currentAccessTimeInMillis) {
      return null;
   }

   @Override
   protected void updateAccess(long currentAccessTimeInMillis) {
   }

   @Override
   protected void setAccessInfoExpireTime(long currentAccessTimeInMillis) {
   }

   @Override
   public long getWeight() {
      return 0L;
   }
}
