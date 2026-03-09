package com.zoho.waf.agent.ratelimiter;

import com.zoho.waf.util.date.DateFormat;
import java.util.logging.Level;

public class LiveWindowRateLimitLockInfo extends RateLimitLockInfo {
   private final int liveAccessCount;

   public LiveWindowRateLimitLockInfo(long violatedTimeInMillis, int threshold, int liveAccessCount) {
      super(violatedTimeInMillis, threshold, -1);
      this.liveAccessCount = liveAccessCount;
   }

   public int getLiveAccessCount() {
      return this.liveAccessCount;
   }

   @Override
   public void logError(long currentAccessTime, String rateLimitProtectionRuleInfo) {
      DateFormat format = DateFormat.HH_colon_mm_colon_ss_colon_SSS;
      String currentRequestArrivalTime = format.format(currentAccessTime);
      String violatedTime = format.format(this.violatedTimeInMillis);
      LOGGER.log(
         Level.SEVERE,
         "The request is locked for throttle violation. CurrentRequestArrivalTime (H:M:S:MS): {0}, ViolatedTime (H:M:S:MS): {1}, ViolatedAccessCount: {2}, RateLimitProtectionRule: {3}, ViolatedRateLimitRule:: Threshold: {4}",
         new Object[]{currentRequestArrivalTime, violatedTime, this.liveAccessCount, rateLimitProtectionRuleInfo, this.getViolatedThrottleThreshold()}
      );
   }
}
