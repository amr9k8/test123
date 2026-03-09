package com.adventnet.iam.security;

import com.zoho.security.cache.CacheConfiguration;
import com.zoho.security.cache.RedisCacheAPI;
import com.zoho.security.cache.RedisLuaScript;
import com.zoho.security.dos.TimeFrame;
import com.zoho.security.util.HashUtil;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.Timer.Sample;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DbCacheRollingAccessInfo extends DbCacheAccessInfo {
   DbCacheRollingAccessInfo(String throttlesKey, ThrottlesRule throttlesRule, CacheConfiguration cacheConfiguration) {
      super(throttlesKey, throttlesRule, cacheConfiguration);
   }

   @Override
   public AccessInfoLock tryLock(long currentAccessTimeInMillis) {
      return super.tryLock(currentAccessTimeInMillis);
   }

   @Override
   protected Map<String, String> fetchInfoFromRedis(long currentAccessTimeInMillis, boolean validateAndLock) {
      String hipCode = SimpleCaptchaUtil.getCaptchaString();
      String hipDigest = HashUtil.SHA512(System.currentTimeMillis() + hipCode);
      List<String> keys = new ArrayList<>();
      this.addVarArgsAsStringsInList(keys, this.throttlesKey, this.throttlesLockKey);
      List<String> args = new ArrayList<>();
      this.addVarArgsAsStringsInList(
         args,
         currentAccessTimeInMillis,
         hipCode,
         hipDigest,
         this.throttlesRule.getTimeLogInterval(),
         this.throttlesRule.getMaxDuration(),
         this.throttleCreditScore,
         validateAndLock ? 1 : 0
      );
      args.addAll(this.throttlesRule.getServiceScopeThrottleRulesAsList());
      Sample sample = Timer.start();
      Object info = RedisCacheAPI.evalSHA(RedisLuaScript.ROLLING_WINDOW_VALIDATOR_SCRIPT, keys, args, this.cacheConfiguration);
      sample.stop(DbCacheTimerMetrics.DB_CACHE_ROLLING_TIMER.getTimer());
      return this.listToMapConversion((List<Object>)info);
   }

   @Override
   protected void setLockInfo(Map<String, String> info, boolean isLockedNow) {
      DbCacheRollingAccessInfo.LockInfo lockInfo = new DbCacheRollingAccessInfo.LockInfo(info);
      ThrottleRule violatedThrottleRule = this.throttlesRule.getThrottleRule(lockInfo.violatedThrottleDuration);
      TimeFrame startTimeFrame = new TimeFrame(
         lockInfo.startTimeFrameTime, lockInfo.startTimeFrameTime + this.throttlesRule.getTimeLogInterval(), lockInfo.startTimeFrameAccessCount
      );
      if (violatedThrottleRule.getLockType() == ThrottleRule.LockType.HIP) {
         this.lock = new RollingWindowAccessInfoLock(
            this.throttlesRule,
            violatedThrottleRule,
            lockInfo.violatedTime,
            startTimeFrame,
            lockInfo.accessCountTakenFromStartTimeFrame,
            lockInfo.hipCode,
            lockInfo.hipDigest
         );
         if (isLockedNow) {
            this.addHIPToCache(lockInfo.hipDigest, lockInfo.hipCode);
         } else {
            ((RollingWindowAccessInfoLock)this.lock).hipVerificationAttempt = true;
         }
      } else {
         this.lock = new RollingWindowAccessInfoLock(
            this.throttlesRule, violatedThrottleRule, lockInfo.violatedTime, startTimeFrame, lockInfo.accessCountTakenFromStartTimeFrame, lockInfo.lockPeriod
         );
      }

      this.throttleDurationVsAccessCount.put(violatedThrottleRule.getDuration(), Integer.valueOf(info.get(String.valueOf(violatedThrottleRule.getDuration()))));
   }

   @Override
   protected boolean isLockPeriodExpired(long currentRequestArrivalTimeInMillis, AccessInfoLock lock2) {
      return this.getLock() == null;
   }

   @Override
   public AccessInfoLock verifyHip(String userEnteredHipCode) {
      return super.verifyHip(userEnteredHipCode);
   }

   @Override
   protected void refreshHIPLock(RollingWindowAccessInfoLock lock) {
      Map<String, String> hipInfoMap = new HashMap<>();
      hipInfoMap.put("hc", lock.getHipCode());
      hipInfoMap.put("hd", lock.getHipDigest());
      RedisCacheAPI.putDataIntoMap(this.throttlesLockKey, hipInfoMap, this.cacheConfiguration);
   }

   @Override
   public void unLock() {
      RedisCacheAPI.removeData(this.throttlesLockKey, this.cacheConfiguration);
      super.unLock();
   }

   private class LockInfo {
      private final long violatedThrottleDuration;
      private final long violatedTime;
      private final long lockPeriod;
      private final String hipCode;
      private final String hipDigest;
      private final long startTimeFrameTime;
      private final int startTimeFrameAccessCount;
      private final int accessCountTakenFromStartTimeFrame;

      private LockInfo(Map<String, String> info) {
         this.violatedThrottleDuration = Long.parseLong(info.get("vtd"));
         this.violatedTime = Long.parseLong(info.get("vt"));
         this.lockPeriod = info.get("lp") == null ? -1L : Long.parseLong(info.get("lp"));
         this.hipCode = info.get("hc") == null ? null : info.get("hc");
         this.hipDigest = info.get("hd") == null ? null : info.get("hd");
         this.startTimeFrameTime = Long.parseLong(info.get("vtsatft"));
         this.startTimeFrameAccessCount = Integer.parseInt(info.get("vtsatfac"));
         this.accessCountTakenFromStartTimeFrame = Integer.parseInt(info.get("actfosatf"));
      }
   }
}
