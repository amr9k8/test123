package com.zoho.waf.agent.ratelimiter;

import com.zoho.waf.agent.ratelimiter.server.TimeFrame;
import com.zoho.waf.api.protection.rateLimitRule.RateLimitRule;
import com.zoho.waf.util.date.DateFormat;
import java.util.logging.Level;

public class RollingWindowRateLimitLockInfo extends RateLimitLockInfo {
   private final TimeFrame currentTimeFrame;
   private final long lockPeriodInMillis;
   private String hipCode;
   private String hipDigest;

   public RollingWindowRateLimitLockInfo(
      long violatedTimeInMillis, int threshold, int duration, TimeFrame currentTimeFrame, long lockPeriodInMillis, String hipCode, String hipDigest
   ) {
      super(violatedTimeInMillis, threshold, duration);
      this.currentTimeFrame = currentTimeFrame;
      this.lockPeriodInMillis = lockPeriodInMillis;
      this.hipCode = hipCode;
      this.hipDigest = hipDigest;
   }

   public RollingWindowRateLimitLockInfo(long violatedTimeInMillis, int threshold, int duration, TimeFrame currentTimeFrame, long lockPeriodInMillis) {
      this(violatedTimeInMillis, threshold, duration, currentTimeFrame, lockPeriodInMillis, null, null);
   }

   public RollingWindowRateLimitLockInfo(long violatedTimeInMillis, int threshold, int duration, TimeFrame currentTimeFrame, String hipCode, String hipDigest) {
      this(violatedTimeInMillis, threshold, duration, currentTimeFrame, -1L, hipCode, hipDigest);
   }

   public void setHipCodeAndDigest(String hipCode, String hipDigest) {
      this.hipCode = hipCode;
      this.hipDigest = hipDigest;
   }

   public TimeFrame getCurrentTimeFrame() {
      return this.currentTimeFrame;
   }

   public long getLockPeriodInMillis() {
      return this.lockPeriodInMillis;
   }

   public long getRemainingLockPeriodInMillis(long currentAccessInMillis) {
      return this.violatedTimeInMillis + this.lockPeriodInMillis - currentAccessInMillis;
   }

   public long getLockReleasedTimeInMillis() {
      return this.violatedTimeInMillis + this.lockPeriodInMillis;
   }

   public String getHipCode() {
      return this.hipCode;
   }

   public String getHipDigest() {
      return this.hipDigest;
   }

   public RateLimitRule.LockType getLockType() {
      return this.hipCode != null ? RateLimitRule.LockType.HIP : RateLimitRule.LockType.TIME;
   }

   @Override
   public void logError(long currentAccessTime, String rateLimitProtectionRuleInfo) {
      DateFormat format = DateFormat.HH_colon_mm_colon_ss_colon_SSS;
      LOGGER.log(
         Level.SEVERE,
         "The request is locked for throttle violation. ViolatedTimePeriod (H:M:S:MS): [{0} - {1}], Violated time (H:M:S:MS): {2}, CurrentRequestArrivalTime (H:M:S:MS): {3}, TimeFrameAccessCount : {4}, ConsumedDuration (ms) â\u0089\u0088 {5}, LockReleaseAt: {6}, RemainingLockPeriod (ms) / TotalLockPeriod (ms) : {7} / {8}, hipCode: {9}, hipDigest: {10}, RateLimitProtectionRule: {11}, ViolatedRateLimitRule:: Threshold: {12}, Duration: {13}",
         new Object[]{
            format.format(this.currentTimeFrame.getStartTime()),
            format.format(this.violatedTimeInMillis),
            format.format(this.violatedTimeInMillis),
            format.format(currentAccessTime),
            this.currentTimeFrame.getAccessCount(),
            this.violatedTimeInMillis - this.currentTimeFrame.getStartTime(),
            format.format(this.getLockReleasedTimeInMillis()),
            this.getRemainingLockPeriodInMillis(currentAccessTime),
            this.lockPeriodInMillis,
            this.hipCode,
            this.hipDigest,
            rateLimitProtectionRuleInfo,
            this.getViolatedThrottleThreshold(),
            this.getViolatedThrottleDuration()
         }
      );
   }
}
