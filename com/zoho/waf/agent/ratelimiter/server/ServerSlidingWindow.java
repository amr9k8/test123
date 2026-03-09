package com.zoho.waf.agent.ratelimiter.server;

import com.zoho.waf.agent.ratelimiter.SlidingWindowRateLimitLockInfo;
import com.zoho.waf.api.protection.RateLimitProtectionRule;
import com.zoho.waf.api.protection.rateLimitRule.RateLimitRule;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ServerSlidingWindow extends ServerScopeWindow {
   public ServerSlidingWindow(String requestRateLimitKey, RateLimitProtectionRule rateLimitProtectionRule) {
      super(requestRateLimitKey, rateLimitProtectionRule);
   }

   @Override
   public boolean preRequest(int throttleCreditScore, long currentAccessTimeInMillis) throws Exception {
      return super.preRequest(throttleCreditScore, currentAccessTimeInMillis);
   }

   @Override
   protected Map<String, String> fetchInfoFromRedis(boolean validateAndLock, int rateLimitCreditScore, long currentAccessTimeInMillis) throws Exception {
      Object info = RedisCacheAPI.evalSHA(
         RedisLuaScript.SLIDING_WINDOW_VALIDATION_SCRIPT_PATH,
         this.constructAndGetKeys(),
         this.constructAndGetArgs(currentAccessTimeInMillis, validateAndLock, rateLimitCreditScore)
      );
      return this.listToMapConversion((List<Object>)info);
   }

   private List<String> constructAndGetKeys() {
      List<String> keys = new ArrayList<>();

      for (RateLimitRule rateLimitRule : this.rateLimitProtectionRule.getRateLimitRuleMap().values()) {
         keys.add(this.constructThrottleUniqueKey(this.requestWindowKey, rateLimitRule));
      }

      return keys;
   }

   private String constructThrottleUniqueKey(String requestWindowKey, RateLimitRule rateLimitRule) {
      return requestWindowKey + "_" + rateLimitRule.getDuration();
   }

   private List<String> constructAndGetArgs(long currentAccessTimeInMillis, boolean validateAndLock, int rateLimitCreditScore) {
      List<String> args = new ArrayList<>();
      this.addVarArgsAsStringsInList(args, currentAccessTimeInMillis, rateLimitCreditScore, validateAndLock ? 1 : 0);
      args.addAll(this.rateLimitProtectionRule.getServiceScopeRateLimitRulesAsList());

      for (RateLimitRule rateLimitRule : this.rateLimitProtectionRule.getRateLimitRuleMap().values()) {
         long windowDuration = rateLimitRule.getDuration();
         long floorTime = currentAccessTimeInMillis - currentAccessTimeInMillis % windowDuration;
         long windowEndTime = floorTime + windowDuration;
         long expireUnixTime = floorTime + 2L * windowDuration;
         this.addVarArgsAsStringsInList(args, floorTime, windowEndTime, expireUnixTime);
      }

      return args;
   }

   @Override
   protected void setLockInfo(Map<String, String> info, boolean isLockedNow) {
      ServerSlidingWindow.LockInfo lockInfo = new ServerSlidingWindow.LockInfo(info);
      RateLimitRule violatedThrottleRule = this.rateLimitProtectionRule.getThrottleRule(lockInfo.violatedThrottleDuration);
      TimeFrame violatedTimeFrame = new TimeFrame(
         lockInfo.violatedTimeframeEndTime - lockInfo.violatedThrottleDuration, lockInfo.violatedTimeframeEndTime, lockInfo.violatedTimeframeAccessCount
      );
      this.lock = new SlidingWindowRateLimitLockInfo(
         lockInfo.violatedTime,
         violatedThrottleRule.getThreshold(),
         violatedThrottleRule.getDuration(),
         violatedTimeFrame,
         lockInfo.accessCountTakenFromPreviousTimeFrame
      );
      this.rateLimitRuleDurationVsAccessCount
         .put(violatedThrottleRule.getDuration(), Integer.valueOf(info.get(String.valueOf(lockInfo.violatedThrottleDuration))));
   }

   private class LockInfo {
      private final int violatedThrottleDuration;
      private final long violatedTime;
      private final long violatedTimeframeEndTime;
      private final int violatedTimeframeAccessCount;
      private final int accessCountTakenFromPreviousTimeFrame;

      private LockInfo(Map<String, String> info) {
         this.violatedThrottleDuration = Integer.parseInt(info.get("vtd"));
         this.violatedTime = Long.parseLong(info.get("vt"));
         this.violatedTimeframeEndTime = Long.parseLong(info.get("vtfet"));
         this.violatedTimeframeAccessCount = Integer.parseInt(info.get("vtfac"));
         this.accessCountTakenFromPreviousTimeFrame = Integer.parseInt(info.get("acfptf"));
      }
   }
}
