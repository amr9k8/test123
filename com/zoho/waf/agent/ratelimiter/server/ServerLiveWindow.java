package com.zoho.waf.agent.ratelimiter.server;

import com.zoho.waf.agent.ratelimiter.LiveWindowRateLimitLockInfo;
import com.zoho.waf.api.protection.RateLimitProtectionRule;
import com.zoho.waf.api.protection.rateLimitRule.LiveWindowRateLimitRule;
import java.util.Map;

public class ServerLiveWindow extends ServerScopeWindow {
   private final String serviceLWMapName;
   private final String appServerLWMapName;
   private final LiveWindowRateLimitRule liveWindowRateLimitRule;

   public ServerLiveWindow(String serviceID, String appServerID, String requestRateLimitKey, RateLimitProtectionRule rateLimitProtectionRule) {
      super(requestRateLimitKey, rateLimitProtectionRule);
      this.liveWindowRateLimitRule = (LiveWindowRateLimitRule)rateLimitProtectionRule.getRateLimitRuleMap().get(0);
      this.serviceLWMapName = "LW_SM_" + serviceID;
      this.appServerLWMapName = "LW_SAM_" + serviceID + "_" + appServerID;
   }

   @Override
   public boolean preRequest(int throttleCreditScore, long currentAccessTimeInMillis) throws Exception {
      long liveAccessCount = (Long)RedisCacheAPI.evalSHA(
         RedisLuaScript.LIVE_WINDOW_ACCESS_ENTER_HANDLER_SCRIPT_PATH,
         4,
         new String[]{this.serviceLWMapName, this.appServerLWMapName, this.requestWindowKey, String.valueOf(throttleCreditScore)}
      );
      this.rateLimitRuleDurationVsAccessCount.put(this.liveWindowRateLimitRule.getDuration(), (int)liveAccessCount);
      if (liveAccessCount > this.liveWindowRateLimitRule.getThreshold()) {
         this.lock = new LiveWindowRateLimitLockInfo(currentAccessTimeInMillis, this.liveWindowRateLimitRule.getThreshold(), (int)liveAccessCount);
         return true;
      } else {
         return false;
      }
   }

   public void accessExit() throws Exception {
      RedisCacheAPI.evalSHA(
         RedisLuaScript.LIVE_WINDOW_ACCESS_EXIT_HANDLER_SCRIPT_PATH,
         4,
         new String[]{
            this.serviceLWMapName, this.appServerLWMapName, this.requestWindowKey, String.valueOf("-" + this.rateLimitProtectionRule.getRateLimitCreditScore())
         }
      );
      int duration = this.liveWindowRateLimitRule.getDuration();
      int liveCount = this.rateLimitRuleDurationVsAccessCount.get(duration) - this.rateLimitProtectionRule.getRateLimitCreditScore();
      if (liveCount < 0) {
         liveCount = 0;
      }

      this.rateLimitRuleDurationVsAccessCount.put(duration, liveCount);
   }

   @Override
   protected void setLockInfo(Map<String, String> info, boolean isLockedNow) {
   }

   @Override
   protected Map<String, String> fetchInfoFromRedis(boolean validateAndLock, int rateLimitCreditScore, long currentAccessTimeInMillis) {
      return null;
   }
}
