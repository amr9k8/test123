package com.zoho.waf.api.protection.rateLimitRule;

import com.zoho.waf.api.error.APIErrorCode;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.api.protection.RateLimitProtectionRule;
import com.zoho.waf.util.format.DataFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

public class FixedWindowRateLimitRule extends RateLimitRule {
   protected FixedWindowRateLimitRule(DataFormat dataFormat) throws APIException {
      super(dataFormat);
      this.validateConfiguration();
   }

   public FixedWindowRateLimitRule(int duration, int threshold) throws APIException {
      super(duration, threshold);
      this.validateConfiguration();
   }

   @Override
   protected void validateConfiguration() throws APIException {
      if (this.threshold < 1) {
         LOGGER.log(Level.SEVERE, "The configuration 'threshold' is mandatory and the value is must be > 0 for FIXED window throttle.");
         throw new APIException(APIErrorCode.ERROR_RATE_LIMIT_RULE_MISCONFIGURATION);
      }
   }

   @Override
   public RateLimitProtectionRule.WindowType getWindow() {
      return RateLimitProtectionRule.WindowType.FIXED;
   }

   @Override
   public RateLimitRule.LockType getLockType() {
      return RateLimitRule.LockType.TIME;
   }

   @Override
   public List<String> getRuleAsList() {
      List<String> ruleAsList = new ArrayList<>(2);
      ruleAsList.add(String.valueOf(this.duration));
      ruleAsList.add(String.valueOf(this.threshold));
      return ruleAsList;
   }

   @Override
   public String toString() {
      StringBuilder toString = new StringBuilder();
      toString.append("Duration (ms): ");
      toString.append(this.duration);
      toString.append(", Threshold: ");
      toString.append(this.threshold);
      return toString.append(".").toString();
   }
}
