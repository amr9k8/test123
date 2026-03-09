package com.zoho.waf.api.protection.rateLimitRule;

import com.zoho.waf.agent.ratelimiter.TimeUtil;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.api.protection.RateLimitProtectionRule;
import com.zoho.waf.util.format.DataFormat;
import java.util.List;
import java.util.logging.Logger;

public abstract class RateLimitRule {
   protected static final Logger LOGGER = Logger.getLogger(RateLimitRule.class.getName());
   protected final int duration;
   protected final int threshold;

   protected RateLimitRule(DataFormat dataFormat) {
      this(
         TimeUtil.getTimeInMillis(dataFormat.getString("duration")),
         dataFormat.getString("threshold") != null ? Integer.parseInt(dataFormat.getString("threshold")) : -1
      );
   }

   protected RateLimitRule(int duration, int threshold) {
      this.duration = duration;
      this.threshold = threshold;
   }

   protected RateLimitRule(int threshold) {
      this.duration = 0;
      this.threshold = threshold;
   }

   protected abstract void validateConfiguration() throws APIException;

   public abstract RateLimitProtectionRule.WindowType getWindow();

   public int getDuration() {
      return this.duration;
   }

   public int getThreshold() {
      return this.threshold;
   }

   public abstract RateLimitRule.LockType getLockType();

   public static RateLimitRule createThrottleRule(DataFormat rateLimitEle, RateLimitProtectionRule.WindowType throttlesWindow) throws APIException {
      switch (throttlesWindow) {
         case ROLLING:
            return new RollingWindowRateLimitRule(rateLimitEle);
         case FIXED:
            return new FixedWindowRateLimitRule(rateLimitEle);
         case SLIDING:
            return new SlidingWindowRateLimitRule(rateLimitEle);
         case LIVE:
            return new LiveWindowRateLimitRule(rateLimitEle);
         default:
            return null;
      }
   }

   public List<String> getRuleAsList() {
      return null;
   }

   public static enum LockType {
      TIME,
      HIP,
      REJECT;

      // $VF: synthetic method
      private static RateLimitRule.LockType[] $values() {
         return new RateLimitRule.LockType[]{TIME, HIP, REJECT};
      }
   }
}
