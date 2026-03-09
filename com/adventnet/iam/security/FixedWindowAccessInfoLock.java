package com.adventnet.iam.security;

import com.zoho.security.dos.TimeFrame;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.logging.Level;

public class FixedWindowAccessInfoLock extends AccessInfoLock {
   private final TimeFrame violatedTimeFrame;
   private final long lockPeriod;

   public FixedWindowAccessInfoLock(ThrottlesRule violatedThrottlesRule, ThrottleRule violatedThrottle, long violatedTimeInMillis, TimeFrame violatedTimeFrame) {
      super(violatedThrottlesRule, violatedThrottle, violatedTimeInMillis);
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
   public void logError(long currentAccessTime) {
      SimpleDateFormat format = new SimpleDateFormat("H:m:s:S");
      String currentRequestArrivalTime = format.format(new Date(currentAccessTime));
      String violatedTime = format.format(new Date(this.violatedTimeInMillis));
      int violatedAccessCount = this.getViolatedTimeFrame().getAccessCount();
      long approximateConsumedDuration = this.violatedTimeInMillis - this.violatedTimeFrame.getStartTime();
      long remainingLockPeriod = this.getRemainingLockPeriodInMillis(currentAccessTime);
      String lockReleaseTime = format.format(new Date(this.violatedTimeFrame.getEndTime()));
      String timeFrameStartTime = format.format(new Date(this.violatedTimeFrame.getStartTime()));
      String timeFrameEndTime = format.format(new Date(this.violatedTimeFrame.getEndTime()));
      LOGGER.log(
         Level.SEVERE,
         "The request is locked for throttle violation. CurrentRequestArrivalTime (H:M:S:MS): {0}, ViolatedTime (H:M:S:MS): {1}, ViolatedAccessCount: {2}, ConsumedDuration (ms) ≈ {3}, RemainingLockPeriod (ms) / TotalLockPeriod (ms) : {4} / {5}, LockReleaseAt: {6}, ViolatedTimePeriod (H:M:S:MS): [{7} - {8}], ViolatedThrottleRule: {9}, ViolatedThrottlesRule: {10}",
         new Object[]{
            currentRequestArrivalTime,
            violatedTime,
            violatedAccessCount,
            approximateConsumedDuration,
            remainingLockPeriod,
            this.lockPeriod,
            lockReleaseTime,
            timeFrameStartTime,
            timeFrameEndTime,
            this.violatedThrottlesRule,
            this.violatedThrottle
         }
      );
   }
}
