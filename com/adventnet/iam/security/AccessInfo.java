package com.adventnet.iam.security;

import com.zoho.security.cache.CacheConfiguration;
import com.zoho.security.cache.RedisCacheAPI;
import com.zoho.security.util.HashUtil;
import java.util.HashMap;
import java.util.Map;

public abstract class AccessInfo {
   public static final String DELIMITER = "_";
   protected final String throttlesKey;
   protected String actualThrottlesKey;
   protected ThrottlesRule throttlesRule;
   protected Map<Long, Integer> throttleDurationVsAccessCount = new HashMap<>();
   protected int throttleCreditScore = 1;
   protected AccessInfoLock lock;
   protected static CacheConfiguration hip_redis_cache = null;

   protected AccessInfo(String throttlesKey, ThrottlesRule throttlesRule) {
      this.throttlesKey = throttlesKey;
      this.actualThrottlesKey = throttlesKey;
      this.throttlesRule = throttlesRule;
   }

   public static void setRedisCacheConfigurationOfHip(CacheConfiguration cacheConfiguration) {
      hip_redis_cache = cacheConfiguration;
   }

   public static <T extends InMemCacheAccessInfo> AccessInfo getAppServerScopeInstance(String throttlesKey, ThrottlesRule throttlesRule) {
      String lookUpThrottlesKey = throttlesKey + "_" + throttlesRule.getWindow().ordinal();
      InMemCacheAccessInfo info = InMemCacheAccessInfo.ACCESSINFO_CACHE.get(lookUpThrottlesKey);
      if (info != null) {
         info.setThrottlesRule(throttlesRule);
         return info;
      } else {
         Object var5;
         switch (throttlesRule.getWindow()) {
            case ROLLING:
               var5 = new RollingAccessInfo(throttlesKey, throttlesRule);
               break;
            case FIXED:
               var5 = new FixedAccessInfo(throttlesKey, throttlesRule);
               break;
            case SLIDING:
               var5 = new SlidingAccessInfo(throttlesKey, throttlesRule);
               break;
            default:
               throw new RuntimeException("AccessInfo instance should not be created for LIVE window");
         }

         Object infoObj = InMemCacheAccessInfo.ACCESSINFO_CACHE.putIfAbsent(lookUpThrottlesKey, (InMemCacheAccessInfo)var5);
         return (AccessInfo)(infoObj == null ? var5 : (AccessInfo)infoObj);
      }
   }

   public static <T extends DbCacheAccessInfo> AccessInfo getServiceScopeInstance(
      String throttlesKey, ThrottlesRule throttlesRule, CacheConfiguration cacheConfiguration
   ) {
      String lookUpThrottlesKey = throttlesKey + "_" + throttlesRule.getWindow().ordinal();
      DbCacheFixedAccessInfo info = DbCacheFixedAccessInfo.ACCESSINFO_CACHE.get(lookUpThrottlesKey);
      if (info != null) {
         info.setThrottlesRule(throttlesRule);
         return info;
      } else {
         switch (throttlesRule.getWindow()) {
            case ROLLING:
               return new DbCacheRollingAccessInfo(throttlesKey, throttlesRule, cacheConfiguration);
            case FIXED:
               info = new DbCacheFixedAccessInfo(throttlesKey, throttlesRule, cacheConfiguration);
               Object infoObj = DbCacheFixedAccessInfo.ACCESSINFO_CACHE.putIfAbsent(lookUpThrottlesKey, info);
               return (AccessInfo)(infoObj == null ? info : (AccessInfo)infoObj);
            case SLIDING:
               return new DbCacheSlidingAccessInfo(throttlesKey, throttlesRule, cacheConfiguration);
            default:
               throw new RuntimeException("AccessInfo instance should not be created for LIVE window");
         }
      }
   }

   public static <T extends InMemCacheAccessInfo> AccessInfo getAppServerScopeLiveWindowInstance(String throttlesKey, ThrottlesRule throttlesRule) {
      if (throttlesRule.getWindow() != ThrottlesRule.Windows.LIVE) {
         throw new RuntimeException("Invalid Window");
      } else {
         return new LiveAccessInfo(throttlesKey, throttlesRule);
      }
   }

   public static <T extends DbCacheAccessInfo> AccessInfo getServiceScopeLiveWindowInstance(
      String serviceID, String appServerID, String throttlesKey, ThrottlesRule throttlesRule, CacheConfiguration cacheConfiguration
   ) {
      if (throttlesRule.getWindow() != ThrottlesRule.Windows.LIVE) {
         throw new RuntimeException("Invalid Window");
      } else {
         return new DbCacheLiveAccessInfo(serviceID, appServerID, throttlesKey, throttlesRule, cacheConfiguration);
      }
   }

   public AccessInfoLock tryLock() {
      return this.tryLock(System.currentTimeMillis(), 1);
   }

   public AccessInfoLock tryLock(long currentAccessTimeInMillis) {
      return this.tryLock(currentAccessTimeInMillis, 1);
   }

   public AccessInfoLock tryLock(int throttleCreditScore) {
      return this.tryLock(System.currentTimeMillis(), throttleCreditScore);
   }

   public AccessInfoLock tryLock(long currentAccessTimeInMillis, int throttleCreditScore) {
      return this.getLock();
   }

   public void accessExit() {
   }

   public int getAccessCount(ThrottleRule throttleRule) {
      return this.getAccessCount(throttleRule.getDuration());
   }

   public int getThrottleCreditScore() {
      return this.throttleCreditScore;
   }

   public int getAccessCount(long throttleDuration) {
      Integer accessCount = this.throttleDurationVsAccessCount.get(throttleDuration);
      return accessCount != null ? accessCount : 0;
   }

   public AccessInfoLock getLock() {
      return this.lock;
   }

   public void unLock() {
      this.lock = null;
   }

   protected boolean isLocked() {
      return this.getLock() != null;
   }

   protected boolean isLockPeriodExpired(long currentAccessTimeInMillis, AccessInfoLock lock) {
      return false;
   }

   public AccessInfoLock verifyHip(String userEnteredHipCode) {
      if (this.isLocked() && this.getThrottlesWindow() == ThrottlesRule.Windows.ROLLING && this.lock.getLockType() == ThrottleRule.LockType.HIP) {
         RollingWindowAccessInfoLock lock = (RollingWindowAccessInfoLock)this.getLock();
         String oldHipDigest = lock.getHipDigest();
         if (userEnteredHipCode != null && lock.getHipCode().equals(userEnteredHipCode)) {
            lock.hipVerificationFailed = false;
            this.unLock();
         } else {
            String newHipCode = SimpleCaptchaUtil.getCaptchaString();
            String newHipDigest = HashUtil.SHA512(newHipCode + System.currentTimeMillis());
            lock.setHipCodeAndDigest(newHipCode, newHipDigest);
            this.addHIPToCache(newHipDigest, newHipCode);
            this.refreshHIPLock(lock);
            if (!lock.isHipVerificationAttempt()) {
               lock.hipVerificationAttempt = true;
            } else {
               lock.hipVerificationFailed = true;
            }
         }

         this.removeHIPFromCache(oldHipDigest);
         return this.lock;
      } else {
         return this.lock;
      }
   }

   public String getHipDigest() {
      return this.lock != null && this.getThrottlesWindow() == ThrottlesRule.Windows.ROLLING ? ((RollingWindowAccessInfoLock)this.lock).getHipDigest() : null;
   }

   public String getHipCode() {
      return this.lock != null && this.getThrottlesWindow() == ThrottlesRule.Windows.ROLLING ? ((RollingWindowAccessInfoLock)this.lock).getHipCode() : null;
   }

   protected void addHIPToCache(String hipDigest, String hipCode) {
      if (hip_redis_cache == null) {
         InMemCacheAccessInfo.HIP_CACHE.put(hipDigest, hipCode);
      } else {
         RedisCacheAPI.setData(hipDigest, hipCode, hip_redis_cache);
      }
   }

   protected void removeHIPFromCache(String hipDigest) {
      if (hip_redis_cache == null) {
         InMemCacheAccessInfo.HIP_CACHE.remove(hipDigest);
      } else {
         RedisCacheAPI.removeData(hipDigest, hip_redis_cache);
      }
   }

   protected void refreshHIPLock(RollingWindowAccessInfoLock rLock) {
   }

   public static String getHipCodeFromCache(String hipDigest) {
      if (hipDigest == null) {
         return null;
      } else {
         String hipCode = InMemCacheAccessInfo.HIP_CACHE.get(hipDigest);
         if (hipCode == null && hip_redis_cache != null) {
            hipCode = RedisCacheAPI.getData(hipDigest, hip_redis_cache);
         }

         return hipCode;
      }
   }

   public String getThrottlesKey() {
      return this.throttlesKey;
   }

   public String getActualThrottlesKey() {
      return this.actualThrottlesKey;
   }

   public ThrottlesRule getThrottlesRule() {
      return this.throttlesRule;
   }

   public ThrottlesRule.Windows getThrottlesWindow() {
      return this.throttlesRule.getWindow();
   }

   public void setThrottlesRule(ThrottlesRule tr) {
      this.throttlesRule = tr;
   }
}
