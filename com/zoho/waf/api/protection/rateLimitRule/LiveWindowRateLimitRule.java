package com.zoho.waf.api.protection.rateLimitRule;

import com.zoho.waf.api.error.APIException;
import com.zoho.waf.api.protection.RateLimitProtectionRule;
import com.zoho.waf.util.format.DataFormat;

public class LiveWindowRateLimitRule extends RateLimitRule {
   LiveWindowRateLimitRule(DataFormat dataFormat) throws APIException {
      super(dataFormat.getString("threshold") != null ? Integer.parseInt(dataFormat.getString("threshold")) : -1);
      this.validateConfiguration();
   }

   public LiveWindowRateLimitRule(int threshold) throws APIException {
      super(threshold);
      this.validateConfiguration();
   }

   @Override
   protected void validateConfiguration() throws APIException {
   }

   @Override
   public RateLimitProtectionRule.WindowType getWindow() {
      return RateLimitProtectionRule.WindowType.LIVE;
   }

   @Override
   public RateLimitRule.LockType getLockType() {
      return RateLimitRule.LockType.REJECT;
   }

   @Override
   public String toString() {
      StringBuilder toString = new StringBuilder();
      toString.append("LiveWindowThrottleRule:: ");
      toString.append("Threshold: ");
      toString.append(this.threshold);
      return toString.append(".").toString();
   }
}
