package com.adventnet.iam.security;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public abstract class InMemCacheAccessInfo extends AccessInfo {
   public static final LRUCacheMap<String, InMemCacheAccessInfo> ACCESSINFO_CACHE = new LRUCacheMap<>(1000000, 100000, 1, TimeUnit.HOURS);
   public static final LRUCacheMap<String, String> HIP_CACHE = new LRUCacheMap<>(100000, 10000, 1, TimeUnit.HOURS);
   public static final LRUCacheMap<String, AtomicInteger> LIVE_WINDOW_CACHE = new LRUCacheMap<>(180000, 135000, 3, TimeUnit.MINUTES);
   protected long expireUnixTimeInMillis = -1L;

   protected InMemCacheAccessInfo(String throttlesKey, ThrottlesRule throttlesRule) {
      super(throttlesKey, throttlesRule);
   }

   @Override
   public synchronized AccessInfoLock tryLock(long currentAccessTimeInMillis, int throttleCredisScore) {
      this.throttleCreditScore = throttleCredisScore;
      if (this.isLocked()) {
         if (!this.isLockReleasedNow(currentAccessTimeInMillis)) {
            return this.lock;
         }

         this.unLock();
      }

      AccessInfoLock lock = this.lockAccessWhenViolatesThreshold(currentAccessTimeInMillis);
      if (this.getThrottlesWindow() != ThrottlesRule.Windows.SLIDING) {
         this.lock = lock;
      }

      if (lock == null) {
         this.updateAccess(currentAccessTimeInMillis);
      }

      if (this.throttlesRule.getWindow() == ThrottlesRule.Windows.ROLLING) {
         this.cleanUpRollingWindowOutdatedEntries(currentAccessTimeInMillis);
      }

      this.setAccessInfoExpireTime(currentAccessTimeInMillis);
      return lock;
   }

   protected abstract boolean isLockReleasedNow(long var1);

   protected abstract AccessInfoLock lockAccessWhenViolatesThreshold(long var1);

   protected abstract void updateAccess(long var1);

   protected abstract void setAccessInfoExpireTime(long var1);

   protected void cleanUpRollingWindowOutdatedEntries(long currentAccessTimeInMillis) {
   }

   public boolean isExpired(long accessTimeInSec) {
      return this.expireUnixTimeInMillis != -1L && accessTimeInSec > this.expireUnixTimeInMillis;
   }

   public abstract long getWeight();
}
