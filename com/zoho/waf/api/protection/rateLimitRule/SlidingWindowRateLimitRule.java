package com.zoho.waf.api.protection.rateLimitRule;

import com.zoho.waf.api.error.APIErrorCode;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.api.protection.RateLimitProtectionRule;
import com.zoho.waf.util.format.DataFormat;
import java.util.logging.Level;

public class SlidingWindowRateLimitRule extends FixedWindowRateLimitRule {
   SlidingWindowRateLimitRule(DataFormat dataFormat) throws APIException {
      super(dataFormat);
   }

   public SlidingWindowRateLimitRule(int duration, int threshold) throws APIException {
      super(duration, threshold);
   }

   @Override
   protected void validateConfiguration() throws APIException {
      if (this.threshold < 1) {
         LOGGER.log(Level.SEVERE, "The configuration 'threshold' is mandatory and the value is must be > 0 for SLIDING window throttle.");
         throw new APIException(APIErrorCode.ERROR_RATE_LIMIT_RULE_MISCONFIGURATION);
      }
   }

   @Override
   public RateLimitProtectionRule.WindowType getWindow() {
      return RateLimitProtectionRule.WindowType.SLIDING;
   }

   @Override
   public RateLimitRule.LockType getLockType() {
      return RateLimitRule.LockType.REJECT;
   }
}
