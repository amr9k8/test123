package com.zoho.waf.api.protection.rateLimitRule;

import com.zoho.waf.agent.ratelimiter.TimeUtil;
import com.zoho.waf.api.error.APIErrorCode;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.api.protection.RateLimitProtectionRule;
import com.zoho.waf.util.format.DataFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

public class RollingWindowRateLimitRule extends RateLimitRule {
   private int lockPeriod = -1;
   private boolean hip;
   private int watchTime = -1;
   private int violationLimit = -1;
   private int lockFactor = -1;

   RollingWindowRateLimitRule(DataFormat dataFormat) throws APIException {
      this(
         TimeUtil.getTimeInMillis(dataFormat.getString("duration")),
         dataFormat.getString("threshold") != null ? Integer.parseInt(dataFormat.getString("threshold")) : -1,
         TimeUtil.getTimeInMillis(dataFormat.getString("lock-period")),
         "true".equals(dataFormat.getString("hip")),
         TimeUtil.getTimeInMillis(dataFormat.getString("watch-time")),
         dataFormat.getString("violation-limit"),
         dataFormat.getString("lock-factor")
      );
   }

   RollingWindowRateLimitRule(int duration, int threshold, int lockPeriod, boolean hip, int watchTime, String violationLimit, String lockFactor) throws APIException {
      super(duration, threshold);
      this.lockPeriod = lockPeriod;
      this.hip = hip;
      this.watchTime = watchTime;
      if (this.watchTime != -1) {
         this.violationLimit = violationLimit != null ? Integer.parseInt(violationLimit) : -1;
         this.lockFactor = lockFactor != null ? Integer.parseInt(lockFactor) : -1;
      }

      this.validateConfiguration();
   }

   public RollingWindowRateLimitRule(int duration, int threshold, String lockPeriod) throws APIException {
      super(duration, threshold);
      this.lockPeriod = TimeUtil.getTimeInMillis(lockPeriod);
      this.validateConfiguration();
   }

   public RollingWindowRateLimitRule(int duration, int threshold, boolean hip) throws APIException {
      super(duration, threshold);
      this.hip = hip;
      this.validateConfiguration();
   }

   public void setProgessiveLock(String watchTime, int violationLimit, int lockFactor) throws APIException {
      this.watchTime = TimeUtil.getTimeInMillis(watchTime);
      this.violationLimit = violationLimit;
      this.lockFactor = lockFactor;
      this.validateProgressiveLockConfiguration();
   }

   @Override
   protected void validateConfiguration() throws APIException {
      if (this.threshold < 1) {
         LOGGER.log(Level.SEVERE, "The configuration 'threshold' is mandatory and the value is must be > 0 for ROLLING window throttle.");
         throw new APIException(APIErrorCode.ERROR_RATE_LIMIT_RULE_MISCONFIGURATION);
      } else if ((this.lockPeriod != -1 || this.hip) && (this.lockPeriod == -1 || !this.hip)) {
         if (this.watchTime != -1) {
            this.validateProgressiveLockConfiguration();
         }
      } else {
         LOGGER.log(Level.SEVERE, "Either the configuration 'lock-period' or 'hip' is mandatory for ROLLING window throttle.");
         throw new APIException(APIErrorCode.ERROR_RATE_LIMIT_RULE_MISCONFIGURATION);
      }
   }

   private void validateProgressiveLockConfiguration() throws APIException {
      if (this.watchTime == -1) {
         LOGGER.log(Level.SEVERE, "The configuration 'watch-time' is mandatory and the value must be a valid time format(D:H:M:S:MS).");
         throw new APIException(APIErrorCode.ERROR_RATE_LIMIT_RULE_MISCONFIGURATION);
      } else if (this.violationLimit < 1) {
         LOGGER.log(
            Level.SEVERE,
            "The configuration 'violation-limit' is mandatory and the value is must be > 0 for ROLLING window throttle if the throttle has the configuration 'watch-time'."
         );
         throw new APIException(APIErrorCode.ERROR_RATE_LIMIT_RULE_MISCONFIGURATION);
      } else if (this.lockFactor < 2) {
         LOGGER.log(
            Level.SEVERE,
            "The configuration 'lock-factor' is mandatory and the value is must be > 1 for ROLLING window throttle if the throttle has configuration 'watch-time'."
         );
         throw new APIException(APIErrorCode.ERROR_RATE_LIMIT_RULE_MISCONFIGURATION);
      } else if (this.hip) {
         LOGGER.log(Level.SEVERE, "Progressive lock is not supported if throttle has 'hip' lock.");
         throw new APIException(APIErrorCode.ERROR_RATE_LIMIT_RULE_MISCONFIGURATION);
      }
   }

   @Override
   public RateLimitProtectionRule.WindowType getWindow() {
      return RateLimitProtectionRule.WindowType.ROLLING;
   }

   @Override
   public RateLimitRule.LockType getLockType() {
      return this.hip ? RateLimitRule.LockType.HIP : RateLimitRule.LockType.TIME;
   }

   public int getLockPeriod() {
      return this.lockPeriod;
   }

   public int getWatchTime() {
      return this.watchTime;
   }

   public int getViolationLimit() {
      return this.violationLimit;
   }

   public int getLockFactor() {
      return this.lockFactor;
   }

   public boolean isProgressiveLockDefined() {
      return this.watchTime != -1;
   }

   @Override
   public List<String> getRuleAsList() {
      List<String> ruleAsList = new ArrayList<>(6);
      ruleAsList.add(String.valueOf(this.duration));
      ruleAsList.add(String.valueOf(this.threshold));
      ruleAsList.add(String.valueOf(this.lockPeriod));
      ruleAsList.add(String.valueOf(this.watchTime));
      ruleAsList.add(String.valueOf(this.violationLimit));
      ruleAsList.add(String.valueOf(this.lockFactor));
      return ruleAsList;
   }

   @Override
   public String toString() {
      StringBuilder toString = new StringBuilder();
      toString.append("RollingWindowThrottleRule:: ");
      toString.append("Duration: ");
      toString.append(this.duration);
      toString.append(", Threshold: ");
      toString.append(this.threshold);
      toString.append(", LockPeriod: ");
      toString.append(this.lockPeriod);
      toString.append(", Hip: ");
      toString.append(this.hip);
      toString.append(", WatchTime: ");
      toString.append(this.watchTime);
      toString.append(", ViolationLimit: ");
      toString.append(this.violationLimit);
      toString.append(", LockFactor: ");
      toString.append(this.lockFactor);
      return toString.append(".").toString();
   }
}
