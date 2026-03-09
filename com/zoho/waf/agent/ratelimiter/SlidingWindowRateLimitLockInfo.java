package com.zoho.waf.agent.ratelimiter;

import com.zoho.waf.agent.ratelimiter.server.TimeFrame;
import com.zoho.waf.util.date.DateFormat;
import java.util.logging.Level;

public class SlidingWindowRateLimitLockInfo extends RateLimitLockInfo {
   public static final String PREV_TIMEFRAME_ACCESSCOUNT = "ptfac";
   public static final String ACCESSCOUNT_FROM_PREV_TIMEFRAME = "acfptf";
   private final TimeFrame violatedTimeFrame;
   private int accessCountTakenFromPreviousTimeFrame = 0;

   public SlidingWindowRateLimitLockInfo(
      long violatedTimeInMillis, int threshold, int duration, TimeFrame violatedTimeFrame, int accessCountTakenFromPreviousTimeFrame
   ) {
      super(violatedTimeInMillis, threshold, duration);
      this.violatedTimeFrame = violatedTimeFrame;
      this.accessCountTakenFromPreviousTimeFrame = accessCountTakenFromPreviousTimeFrame;
   }

   public TimeFrame getViolatedTimeFrame() {
      return this.violatedTimeFrame;
   }

   public int getAccessCountTakenFromPreviousTimeFrame() {
      return this.accessCountTakenFromPreviousTimeFrame;
   }

   @Override
   public void logError(long currentAccessTime, String rateLimitProtectionRuleInfo) {
      DateFormat format = DateFormat.HH_colon_mm_colon_ss_colon_SSS;
      int totalAccessCount = this.violatedTimeFrame.getAccessCount() + this.accessCountTakenFromPreviousTimeFrame;
      LOGGER.log(
         Level.SEVERE,
         "The request is blocked for throttle violation. ViolatedTimePeriod (H:M:S:MS): [{0} - {1}], CurrentViolationTime (H:M:S:MS): {2}, Total Access Count: {3}, CurrentTimeFrameAccessCount: {4}, AccessCountTakenFromPreviousTimeFrame : {5}, RateLimitProtectionRule: {6}, ViolatedRateLimitRule:: Threshold: {7}, Duration: {8}",
         new Object[]{
            format.format(this.violatedTimeFrame.getStartTime()),
            format.format(this.violatedTimeFrame.getEndTime()),
            format.format(currentAccessTime),
            totalAccessCount,
            this.violatedTimeFrame.getAccessCount(),
            this.accessCountTakenFromPreviousTimeFrame,
            rateLimitProtectionRuleInfo,
            this.getViolatedThrottleThreshold(),
            this.getViolatedThrottleDuration()
         }
      );
   }
}
