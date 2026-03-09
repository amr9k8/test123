package com.adventnet.iam.security;

import com.zoho.security.cache.CacheConfiguration;
import com.zoho.security.cache.RedisCacheAPI;
import com.zoho.security.cache.RedisLuaScript;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.Timer.Sample;
import java.util.Map;
import java.util.logging.Logger;

public class DbCacheLiveAccessInfo extends DbCacheAccessInfo {
   private static final Logger LOGGER = Logger.getLogger(DbCacheLiveAccessInfo.class.getName());
   private String serviceID;
   private String appServerID;
   private String serviceLWMapName;
   private String appServerLWMapName;
   private LiveWindowThrottleRule liveWindowThrottleRule;

   DbCacheLiveAccessInfo(String serviceID, String appServerID, String throttlesKey, ThrottlesRule throttlesRule, CacheConfiguration cacheConfiguration) {
      super(throttlesKey, throttlesRule, cacheConfiguration);
      this.serviceID = serviceID;
      this.appServerID = appServerID;
      this.liveWindowThrottleRule = (LiveWindowThrottleRule)throttlesRule.getThrottleRuleMap().get(0L);
      this.serviceLWMapName = "LW_SM_" + serviceID;
      this.appServerLWMapName = "LW_SAM_" + serviceID + "_" + appServerID;
   }

   @Override
   public AccessInfoLock tryLock(int throttleCreditScore) {
      this.throttleCreditScore = throttleCreditScore;
      Sample sample = Timer.start();
      long liveAccessCount = (Long)RedisCacheAPI.evalSHA(
         RedisLuaScript.LIVE_WINDOW_ACCESS_ENTER_HANDLER_SCRIPT,
         4,
         new String[]{this.serviceLWMapName, this.appServerLWMapName, this.throttlesKey, String.valueOf(throttleCreditScore)},
         this.cacheConfiguration
      );
      sample.stop(DbCacheTimerMetrics.DB_CACHE_LIVE_ENTRY_TIMER.getTimer());
      if (liveAccessCount > this.liveWindowThrottleRule.getThreshold()) {
         this.lock = new LiveWindowAccessInfoLock(this.throttlesRule, this.liveWindowThrottleRule, System.currentTimeMillis());
      }

      this.throttleDurationVsAccessCount.put(this.liveWindowThrottleRule.getDuration(), (int)liveAccessCount);
      return this.lock;
   }

   @Override
   public void accessExit() {
      Sample sample = Timer.start();
      RedisCacheAPI.evalSHA(
         RedisLuaScript.LIVE_WINDOW_ACCESS_EXIT_HANDLER_SCRIPT,
         4,
         new String[]{this.serviceLWMapName, this.appServerLWMapName, this.throttlesKey, String.valueOf("-" + this.throttleCreditScore)},
         this.cacheConfiguration
      );
      sample.stop(DbCacheTimerMetrics.DB_CACHE_LIVE_EXIT_TIMER.getTimer());
      long duration = this.liveWindowThrottleRule.getDuration();
      int liveCount = this.throttleDurationVsAccessCount.get(duration) - this.throttleCreditScore;
      if (liveCount < 0) {
         liveCount = 0;
      }

      this.throttleDurationVsAccessCount.put(duration, liveCount);
   }

   @Override
   protected Map<String, String> fetchInfoFromRedis(long currentAccessTimeInMillis, boolean validateAndLock) {
      return null;
   }

   @Override
   protected void setLockInfo(Map<String, String> info, boolean isLockedNow) {
   }
}
