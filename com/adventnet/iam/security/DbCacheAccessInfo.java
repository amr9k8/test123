package com.adventnet.iam.security;

import com.zoho.security.cache.CacheConfiguration;
import com.zoho.security.cache.RedisCacheAPI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public abstract class DbCacheAccessInfo extends AccessInfo {
   protected final CacheConfiguration cacheConfiguration;
   protected final String throttlesLockKey = this.throttlesKey + "_" + "l";
   protected Exception cacheException;

   protected DbCacheAccessInfo(String throttlesKey, ThrottlesRule throttlesRule, CacheConfiguration cacheConfiguration) {
      super(throttlesKey + "_" + throttlesRule.getWindow().ordinal(), throttlesRule);
      this.actualThrottlesKey = throttlesKey;
      this.cacheConfiguration = cacheConfiguration;
   }

   @Override
   public AccessInfoLock tryLock(long currentAccessTimeInMillis, int throttleCreditScore) {
      this.throttleCreditScore = throttleCreditScore;
      if (this.getLock() != null) {
         return this.lock;
      } else {
         Map<String, String> info = this.fetchInfoFromRedis(currentAccessTimeInMillis, true);
         this.setAccessCountsInfo(info);
         if (this.isLocked(info)) {
            this.setLockInfo(info, true);
         }

         return this.lock;
      }
   }

   protected abstract Map<String, String> fetchInfoFromRedis(long var1, boolean var3);

   private void setAccessCountsInfo(Map<String, String> info) {
      this.throttleDurationVsAccessCount = (new DbCacheAccessInfo.AccessCountsInfo(info)).throttleAccessCountMap;
   }

   protected abstract void setLockInfo(Map<String, String> var1, boolean var2);

   private boolean isLocked(Map<String, String> info) {
      return info.containsKey("vtd");
   }

   protected void addVarArgsAsStringsInList(List<String> list, Object... objects) {
      for (int i = 0; i < objects.length; i++) {
         list.add(String.valueOf(objects[i]));
      }
   }

   @Override
   public AccessInfoLock getLock() {
      if (this.lock != null) {
         return this.lock;
      } else {
         Map<String, String> info = RedisCacheAPI.getDataMap(this.throttlesLockKey, this.cacheConfiguration);
         if (this.isLocked(info)) {
            this.setAccessCountsInfo(info);
            this.setLockInfo(info, false);
         }

         return this.lock;
      }
   }

   @Override
   public int getAccessCount(long throttleDuration) {
      Integer accessCount = this.throttleDurationVsAccessCount.get(throttleDuration);
      if (accessCount != null) {
         return accessCount;
      } else {
         AccessInfoLock lock = this.getLock();
         if (lock == null) {
            this.setAccessCountsInfo(this.fetchInfoFromRedis(System.currentTimeMillis(), false));
         }

         Integer count = this.throttleDurationVsAccessCount.get(throttleDuration);
         return count != null ? count : 0;
      }
   }

   public CacheConfiguration getCacheConfiguration() {
      return this.cacheConfiguration;
   }

   public void setCacheException(Exception cacheException) {
      this.cacheException = cacheException;
   }

   public Exception getCacheException() {
      return this.cacheException;
   }

   protected Map<String, String> listToMapConversion(List<Object> list) {
      Map<String, String> map = new HashMap<>();

      for (int i = 0; i < list.size(); i++) {
         map.put(String.valueOf(list.get(i++)), String.valueOf(list.get(i)));
      }

      return map;
   }

   protected String constructThrottleUniqueKey(ThrottleRule throttleRule) {
      return this.constructThrottleUniqueKey(throttleRule.getDuration());
   }

   protected String constructThrottleUniqueKey(long throttleDuration) {
      return this.throttlesKey + "_" + throttleDuration;
   }

   protected class AccessCountsInfo {
      protected final Map<Long, Integer> throttleAccessCountMap = new HashMap<>();

      protected AccessCountsInfo(Map<String, String> info) {
         for (Long duration : DbCacheAccessInfo.this.throttlesRule.getThrottleRuleMap().keySet()) {
            this.throttleAccessCountMap.put(duration, Integer.valueOf(info.get(String.valueOf(duration))));
         }
      }
   }
}
