package com.zoho.waf.agent.ratelimiter.server;

import com.zoho.waf.agent.ratelimiter.RateLimitLockInfo;
import com.zoho.waf.api.protection.RateLimitProtectionRule;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public abstract class ServerScopeWindow {
   public static final String DELIMITER = "_";
   protected final String requestWindowKey;
   protected final String rateLimitWindowLockKey;
   protected final RateLimitProtectionRule rateLimitProtectionRule;
   protected RateLimitLockInfo lock;
   protected final Map<Integer, Integer> rateLimitRuleDurationVsAccessCount = new HashMap<>();

   public ServerScopeWindow(String requestWindowKey, RateLimitProtectionRule rateLimitProtectionRule) {
      this.rateLimitProtectionRule = rateLimitProtectionRule;
      this.requestWindowKey = requestWindowKey;
      this.rateLimitWindowLockKey = requestWindowKey + "_" + "l";
   }

   public RateLimitProtectionRule getRateLimitProtectionRule() {
      return this.rateLimitProtectionRule;
   }

   public boolean preRequest(int throttleCreditScore, long currentRequestArrivalTimeInMillis) throws Exception {
      this.lock = null;
      if (this.getLock() != null) {
         return true;
      } else {
         Map<String, String> info = this.fetchInfoFromRedis(true, throttleCreditScore, currentRequestArrivalTimeInMillis);
         if (this.isLocked(info)) {
            this.setLockInfo(info, true);
         }

         return this.lock != null;
      }
   }

   public RateLimitLockInfo getLock() {
      if (this.lock != null) {
         return this.lock;
      } else {
         Map<String, String> info = RedisCacheAPI.getDataMap(this.rateLimitWindowLockKey);
         if (this.isLocked(info)) {
            this.setLockInfo(info, false);
         }

         return this.lock;
      }
   }

   public void unLock() throws Exception {
      this.lock = null;
   }

   private boolean isLocked(Map<String, String> info) {
      return info.containsKey("vtd");
   }

   protected abstract Map<String, String> fetchInfoFromRedis(boolean var1, int var2, long var3) throws Exception;

   protected abstract void setLockInfo(Map<String, String> var1, boolean var2);

   public int getAccessCount(long throttleDuration, int rateLimitCreditScore) {
      Integer accessCount = this.rateLimitRuleDurationVsAccessCount.get(throttleDuration);
      if (accessCount != null) {
         return accessCount;
      } else {
         RateLimitLockInfo lock = this.getLock();
         Integer count = this.rateLimitRuleDurationVsAccessCount.get(throttleDuration);
         return count != null ? count : 0;
      }
   }

   protected void addVarArgsAsStringsInList(List<String> list, Object... objects) {
      for (Object object : objects) {
         list.add(String.valueOf(object));
      }
   }

   protected Map<String, String> listToMapConversion(List<Object> list) {
      Map<String, String> map = new HashMap<>();

      for (int i = 0; i < list.size(); i += 2) {
         map.put(String.valueOf(list.get(i)), String.valueOf(list.get(i + 1)));
      }

      return map;
   }
}
