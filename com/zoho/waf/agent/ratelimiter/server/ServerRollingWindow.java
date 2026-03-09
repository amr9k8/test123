package com.zoho.waf.agent.ratelimiter.server;

import com.zoho.waf.agent.ratelimiter.RollingWindowRateLimitLockInfo;
import com.zoho.waf.api.captcha.Captcha;
import com.zoho.waf.api.captcha.CaptchaProvider;
import com.zoho.waf.api.protection.RateLimitProtectionRule;
import com.zoho.waf.api.protection.rateLimitRule.RateLimitRule;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ServerRollingWindow extends ServerScopeWindow {
   public static final Logger LOGGER = Logger.getLogger(ServerRollingWindow.class.getName());
   private Captcha captcha = null;

   public ServerRollingWindow(String requestRateLimitKey, RateLimitProtectionRule rateLimitProtectionRule) {
      super(requestRateLimitKey, rateLimitProtectionRule);
   }

   @Override
   public boolean preRequest(int throttleCreditScore, long currentAccessTimeInMillis) throws Exception {
      return super.preRequest(throttleCreditScore, currentAccessTimeInMillis);
   }

   @Override
   protected Map<String, String> fetchInfoFromRedis(boolean validateAndLock, int rateLimitCreditScore, long currentAccessTimeInMillis) throws Exception {
      this.captcha = this.generateHip();
      String hipCode = this.captcha.getCaptchaString();
      String hipDigest = this.captcha.getCaptchaDigest();
      List<String> keys = new ArrayList<>();
      this.addVarArgsAsStringsInList(keys, this.requestWindowKey, this.rateLimitWindowLockKey);
      List<String> args = new ArrayList<>();
      this.addVarArgsAsStringsInList(
         args,
         currentAccessTimeInMillis,
         hipCode,
         hipDigest,
         this.rateLimitProtectionRule.getTimeLogIntervalDuration(),
         this.rateLimitProtectionRule.getMaxDuration(),
         rateLimitCreditScore,
         validateAndLock ? 1 : 0
      );
      args.addAll(this.rateLimitProtectionRule.getServiceScopeRateLimitRulesAsList());
      Object info = RedisCacheAPI.evalSHA(RedisLuaScript.ROLLING_WINDOW_VALIDATOR_SCRIPT_PATH, keys, args);
      return this.listToMapConversion((List<Object>)info);
   }

   @Override
   protected void setLockInfo(Map<String, String> info, boolean isLockedNow) {
      ServerRollingWindow.LockInfo lockInfo = new ServerRollingWindow.LockInfo(info);
      RateLimitRule violatedThrottleRule = this.rateLimitProtectionRule.getThrottleRule(lockInfo.violatedThrottleDuration);
      TimeFrame startTimeFrame = new TimeFrame(
         lockInfo.startTimeFrameTime,
         lockInfo.startTimeFrameTime + this.rateLimitProtectionRule.getTimeLogIntervalDuration(),
         lockInfo.startTimeFrameAccessCount
      );
      if (violatedThrottleRule.getLockType() == RateLimitRule.LockType.HIP) {
         this.lock = new RollingWindowRateLimitLockInfo(
            lockInfo.violatedTime,
            violatedThrottleRule.getThreshold(),
            violatedThrottleRule.getDuration(),
            startTimeFrame,
            lockInfo.hipCode,
            lockInfo.hipDigest
         );
         if (isLockedNow) {
            try {
               this.addHIPToCache(lockInfo.hipDigest, lockInfo.hipCode);
            } catch (Exception var7) {
               LOGGER.log(
                  Level.SEVERE, "Unable to add hip digest value in Redis cache : {0} for key {1}", new Object[]{lockInfo.hipDigest, this.requestWindowKey}
               );
            }
         }
      } else {
         this.lock = new RollingWindowRateLimitLockInfo(
            lockInfo.violatedTime, violatedThrottleRule.getThreshold(), violatedThrottleRule.getDuration(), startTimeFrame, lockInfo.lockPeriod
         );
      }

      this.rateLimitRuleDurationVsAccessCount
         .put(violatedThrottleRule.getDuration(), Integer.valueOf(info.get(String.valueOf(violatedThrottleRule.getDuration()))));
   }

   private Captcha generateHip() {
      return CaptchaProvider.generateCAPTCHA(CaptchaProvider.CAPTCHA_PROVIDER.JCAPTCHA);
   }

   public boolean verifyHip(String hipDigest, String userHipCode) throws Exception {
      String captchaString = this.getHIPFromCache(hipDigest);
      if (captchaString != null) {
         this.removeHIPFromCache(hipDigest);
         if (this.verifyCaptcha(captchaString, userHipCode)) {
            this.captcha = null;
            this.unLock();
            return true;
         } else {
            RollingWindowRateLimitLockInfo lock = (RollingWindowRateLimitLockInfo)this.getLock();
            this.captcha = this.generateHip();
            lock.setHipCodeAndDigest(this.captcha.getCaptchaString(), this.captcha.getCaptchaDigest());
            this.addHIPToCache(this.captcha.getCaptchaDigest(), this.captcha.getCaptchaString());
            return false;
         }
      } else {
         return true;
      }
   }

   public boolean verifyCaptcha(String captchaString, String userHipCode) {
      return captchaString.equals(userHipCode);
   }

   @Override
   public void unLock() throws Exception {
      RedisCacheAPI.deleteValue(this.rateLimitWindowLockKey);
      super.unLock();
   }

   protected String getHIPFromCache(String hipDigest) {
      try {
         return RedisCacheAPI.getValue(hipDigest);
      } catch (Exception var3) {
         LOGGER.log(
            Level.SEVERE, "Exception occured while getting Hip digest data {0} in Redis Cache for key : {1}", new Object[]{hipDigest, this.requestWindowKey}
         );
         return null;
      }
   }

   protected void addHIPToCache(String hipDigest, String hipCode) {
      try {
         RedisCacheAPI.setValueWithExpireTimeInSeconds(hipDigest, hipCode, 3600L);
      } catch (Exception var4) {
         LOGGER.log(
            Level.SEVERE, "Exception occured while updating Hip digest data {0} in Redis Cache for key : {1}", new Object[]{hipDigest, this.requestWindowKey}
         );
      }
   }

   protected void removeHIPFromCache(String hipDigest) {
      try {
         RedisCacheAPI.deleteValue(hipDigest);
      } catch (Exception var3) {
         LOGGER.log(
            Level.SEVERE,
            "Exception occured while removing old Hip digest data {0} in Redis Cache for key : {1}",
            new Object[]{hipDigest, this.requestWindowKey}
         );
      }
   }

   public String getHipDigest() {
      return this.captcha.getCaptchaDigest();
   }

   private class LockInfo {
      private final int violatedThrottleDuration;
      private final long violatedTime;
      private final int lockPeriod;
      private final String hipCode;
      private final String hipDigest;
      private final long startTimeFrameTime;
      private final int startTimeFrameAccessCount;

      private LockInfo(Map<String, String> info) {
         this.violatedThrottleDuration = Integer.parseInt(info.get("vtd"));
         this.violatedTime = Long.parseLong(info.get("vt"));
         this.lockPeriod = info.get("lp") == null ? -1 : Integer.parseInt(info.get("lp"));
         this.hipCode = info.get("hc") == null ? null : info.get("hc");
         this.hipDigest = info.get("hd") == null ? null : info.get("hd");
         this.startTimeFrameTime = Long.parseLong(info.get("vtsatft"));
         this.startTimeFrameAccessCount = Integer.parseInt(info.get("vtsatfac"));
      }
   }
}
