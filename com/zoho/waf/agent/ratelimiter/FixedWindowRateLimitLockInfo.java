package com.zoho.waf.agent.ratelimiter;

import com.zoho.waf.agent.ratelimiter.server.TimeFrame;
import com.zoho.waf.util.date.DateFormat;
import java.util.logging.Level;

public class FixedWindowRateLimitLockInfo extends RateLimitLockInfo {
   private final TimeFrame violatedTimeFrame;
   private final long lockPeriod;

   public FixedWindowRateLimitLockInfo(long violatedTimeInMillis, int threshold, int duration, TimeFrame violatedTimeFrame) {
      super(violatedTimeInMillis, threshold, duration);
      this.violatedTimeFrame = violatedTimeFrame;
      this.lockPeriod = violatedTimeFrame.getEndTime() - violatedTimeInMillis;
   }

   public TimeFrame getViolatedTimeFrame() {
      return this.violatedTimeFrame;
   }

   public long getLockPeriodInMillis() {
      return this.lockPeriod;
   }

   public long getRemainingLockPeriodInMillis() {
      return this.violatedTimeFrame.getEndTime() - System.currentTimeMillis();
   }

   public long getRemainingLockPeriodInMillis(long accessTimeInMillis) {
      return this.violatedTimeFrame.getEndTime() - accessTimeInMillis;
   }

   @Override
   public void logError(long currentAccessTime, String rateLimitProtectionRuleInfo) {
      DateFormat format = DateFormat.HH_colon_mm_colon_ss_colon_SSS;
      String currentRequestArrivalTime = format.format(currentAccessTime);
      String violatedTime = format.format(this.violatedTimeInMillis);
      int violatedAccessCount = this.getViolatedTimeFrame().getAccessCount();
      long lockPeriod = this.violatedTimeFrame.getEndTime() - this.violatedTimeInMillis;
      long remainingLockPeriod = this.getRemainingLockPeriodInMillis(currentAccessTime);
      String lockReleaseTime = format.format(this.violatedTimeFrame.getEndTime());
      String timeFrameStartTime = format.format(this.violatedTimeFrame.getStartTime());
      String timeFrameEndTime = format.format(this.violatedTimeFrame.getEndTime());
      LOGGER.log(
         Level.SEVERE,
         "The request is locked for throttle violation. CurrentRequestArrivalTime (H:M:S:MS): {0}, ViolatedTime (H:M:S:MS): {1}, ViolatedAccessCount: {2}, RemainingLockPeriod (ms) / TotalLockPeriod (ms) : {3} / {4}, LockReleaseAt: {5}, ViolatedTimePeriod (H:M:S:MS): [{6} - {7}], RateLimitProtectionRule: {8}, ViolatedRateLimitRule:: Threshold: {9}, Duration: {10}",
         new Object[]{
            currentRequestArrivalTime,
            violatedTime,
            violatedAccessCount,
            remainingLockPeriod,
            lockPeriod,
            lockReleaseTime,
            timeFrameStartTime,
            timeFrameEndTime,
            rateLimitProtectionRuleInfo,
            this.getViolatedThrottleThreshold(),
            this.getViolatedThrottleDuration()
         }
      );
   }
}
