package com.adventnet.iam.security;

import com.zoho.security.cache.CacheConfiguration;
import com.zoho.security.cache.RedisCacheAPI;
import com.zoho.security.cache.RedisLuaScript;
import com.zoho.security.dos.TimeFrame;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.Timer.Sample;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;

public class DbCacheSlidingAccessInfo extends DbCacheAccessInfo {
   public DbCacheSlidingAccessInfo(String throttlesKey, ThrottlesRule throttlesRule, CacheConfiguration cacheConfiguration) {
      super(throttlesKey, throttlesRule, cacheConfiguration);
   }

   @Override
   public AccessInfoLock tryLock(long currentAccessTimeInMillis) {
      return super.tryLock(currentAccessTimeInMillis);
   }

   @Override
   protected Map<String, String> fetchInfoFromRedis(long currentAccessTimeInMillis, boolean validateAndLock) {
      Calendar currentCalendar = Calendar.getInstance();
      currentCalendar.setTimeInMillis(currentAccessTimeInMillis);
      Sample sample = Timer.start();
      Object info = RedisCacheAPI.evalSHA(
         RedisLuaScript.SLIDING_WINDOW_VALIDATION_SCRIPT,
         this.constrcutAndGetKeys(),
         this.constructAndGetArgs(currentAccessTimeInMillis, currentCalendar, validateAndLock),
         this.cacheConfiguration
      );
      sample.stop(DbCacheTimerMetrics.DB_CACHE_SLIDING_TIMER.getTimer());
      return this.listToMapConversion((List<Object>)info);
   }

   private List<String> constrcutAndGetKeys() {
      List<String> keys = new ArrayList<>();

      for (ThrottleRule throttleRule : this.throttlesRule.getThrottleRuleMap().values()) {
         keys.add(this.constructThrottleUniqueKey(throttleRule));
      }

      return keys;
   }

   private List<String> constructAndGetArgs(long currentAccessTimeInMillis, Calendar currentCalendar, boolean validateAndLock) {
      List<String> args = new ArrayList<>();
      this.addVarArgsAsStringsInList(args, currentAccessTimeInMillis);
      this.addVarArgsAsStringsInList(args, this.throttleCreditScore);
      this.addVarArgsAsStringsInList(args, validateAndLock ? 1 : 0);
      args.addAll(this.throttlesRule.getServiceScopeThrottleRulesAsList());

      for (ThrottleRule throttleRule : this.throttlesRule.getThrottleRuleMap().values()) {
         long floorTime = currentAccessTimeInMillis - currentAccessTimeInMillis % throttleRule.getDuration();
         long windowEndTime = floorTime + throttleRule.getDuration();
         long expireUnixTime = floorTime + 2L * throttleRule.getDuration();
         this.addVarArgsAsStringsInList(args, floorTime, windowEndTime, expireUnixTime);
      }

      return args;
   }

   @Override
   protected void setLockInfo(Map<String, String> info, boolean isLockedNow) {
      DbCacheSlidingAccessInfo.LockInfo lockInfo = new DbCacheSlidingAccessInfo.LockInfo(info);
      ThrottleRule violatedThrottleRule = this.throttlesRule.getThrottleRule(lockInfo.violatedThrottleDuration);
      TimeFrame violatedTimeFrame = new TimeFrame(
         lockInfo.violatedTimeframeEndTime - violatedThrottleRule.getDuration(), lockInfo.violatedTimeframeEndTime, lockInfo.violatedTimeframeAccessCount
      );
      this.lock = new SlidingWindowAccessInfoLock(
         this.throttlesRule,
         violatedThrottleRule,
         lockInfo.violatedTime,
         violatedTimeFrame,
         lockInfo.previousTimeFrameAccessCount,
         lockInfo.accessCountTakenFromPreviousTimeFrame
      );
      this.throttleDurationVsAccessCount.put(violatedThrottleRule.getDuration(), Integer.valueOf(info.get(String.valueOf(lockInfo.violatedThrottleDuration))));
   }

   private class LockInfo {
      private final long violatedThrottleDuration;
      private final long violatedTime;
      private final long violatedTimeframeEndTime;
      private final int violatedTimeframeAccessCount;
      private final int previousTimeFrameAccessCount;
      private final int accessCountTakenFromPreviousTimeFrame;

      private LockInfo(Map<String, String> info) {
         this.violatedThrottleDuration = Long.parseLong(info.get("vtd"));
         this.violatedTime = Long.parseLong(info.get("vt"));
         this.violatedTimeframeEndTime = Long.parseLong(info.get("vtfet"));
         this.violatedTimeframeAccessCount = Integer.parseInt(info.get("vtfac"));
         this.previousTimeFrameAccessCount = Integer.parseInt(info.get("ptfac"));
         this.accessCountTakenFromPreviousTimeFrame = Integer.parseInt(info.get("acfptf"));
      }
   }
}
