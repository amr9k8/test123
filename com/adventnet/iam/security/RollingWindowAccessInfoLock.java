package com.adventnet.iam.security;

import com.zoho.security.dos.TimeFrame;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.logging.Level;

public class RollingWindowAccessInfoLock extends AccessInfoLock {
   private final TimeFrame startTimeFrame;
   private final int accessCountTakenFromOutTimeFrame;
   private final long lockPeriodInMillis;
   private String hipCode;
   private String hipDigest;
   protected boolean hipVerificationFailed;
   protected boolean hipVerificationAttempt;

   RollingWindowAccessInfoLock(
      ThrottlesRule violatedThrottlesRule,
      ThrottleRule violatedThrottle,
      long violatedTimeInMillis,
      TimeFrame startTimeFrame,
      int accessCountTakenFromOutTimeFrame,
      long lockPeriodInMillis,
      String hipCode,
      String hipDigest
   ) {
      super(violatedThrottlesRule, violatedThrottle, violatedTimeInMillis);
      this.startTimeFrame = startTimeFrame;
      this.accessCountTakenFromOutTimeFrame = accessCountTakenFromOutTimeFrame;
      this.lockPeriodInMillis = lockPeriodInMillis;
      this.hipCode = hipCode;
      this.hipDigest = hipDigest;
   }

   public RollingWindowAccessInfoLock(
      ThrottlesRule violatedThrottlesRule,
      ThrottleRule violatedThrottle,
      long violatedTimeInMillis,
      TimeFrame startTimeFrame,
      int accessCountTakenFromOutTimeFrame,
      long lockPeriodInMillis
   ) {
      this(violatedThrottlesRule, violatedThrottle, violatedTimeInMillis, startTimeFrame, accessCountTakenFromOutTimeFrame, lockPeriodInMillis, null, null);
   }

   public RollingWindowAccessInfoLock(
      ThrottlesRule violatedThrottlesRule,
      ThrottleRule violatedThrottle,
      long violatedTimeInMillis,
      TimeFrame startTimeFrame,
      int accessCountTakenFromOutTimeFrame,
      String hipCode,
      String hipDigest
   ) {
      this(violatedThrottlesRule, violatedThrottle, violatedTimeInMillis, startTimeFrame, accessCountTakenFromOutTimeFrame, -1L, hipCode, hipDigest);
   }

   public void setHipCodeAndDigest(String hipCode, String hipDigest) {
      this.hipCode = hipCode;
      this.hipDigest = hipDigest;
   }

   @Override
   public void logError(long currentAccessTime) {
      SimpleDateFormat format = new SimpleDateFormat("H:m:s:S");
      LOGGER.log(
         Level.SEVERE,
         "The request is locked for throttle violation. ViolatedTimePeriod (H:M:S:MS): [{0} - {1}], Violated time (H:M:S:MS): {2}, CurrentRequestArrivalTime (H:M:S:MS): {3}, AccessCountTakenFromStartTimeFrame / StartTimeFrameAccessCount : {4} / {5}, ConsumedDuration (ms) ≈ {6}, LockReleaseAt: {7}, RemainingLockPeriod (ms) / TotalLockPeriod (ms) : {8} / {9}, hipCode: {10}, hipDigest: {11}, ViolatedThrottleRule: {12}, ViolatedThrottlesRule: {13}",
         new Object[]{
            format.format(new Date(this.startTimeFrame.getStartTime())),
            format.format(new Date(this.violatedTimeInMillis)),
            format.format(new Date(this.violatedTimeInMillis)),
            format.format(new Date(currentAccessTime)),
            this.accessCountTakenFromOutTimeFrame,
            this.startTimeFrame.getAccessCount(),
            this.violatedTimeInMillis - this.startTimeFrame.getStartTime(),
            format.format(new Date(this.getLockReleasedTimeInMillis())),
            this.getRemainingLockPeriodInMillis(currentAccessTime),
            this.lockPeriodInMillis,
            this.hipCode,
            this.hipDigest,
            this.violatedThrottlesRule,
            this.violatedThrottle
         }
      );
   }

   public TimeFrame getStartTimeFrame() {
      return this.startTimeFrame;
   }

   public int getAccessCountTakenFromOutTimeFrame() {
      return this.accessCountTakenFromOutTimeFrame;
   }

   public long getLockPeriodInMillis() {
      return this.lockPeriodInMillis;
   }

   public long getRemainingLockPeriodInMillis(long currentAccessInMillis) {
      return this.getLockType() == ThrottleRule.LockType.TIME ? this.violatedTimeInMillis + this.lockPeriodInMillis - currentAccessInMillis : -1L;
   }

   public long getLockReleasedTimeInMillis() {
      return this.getLockType() == ThrottleRule.LockType.TIME ? this.violatedTimeInMillis + this.lockPeriodInMillis : -1L;
   }

   public String getHipCode() {
      return this.hipCode;
   }

   public String getHipDigest() {
      return this.hipDigest;
   }

   public boolean isHipVerificationFailed() {
      return this.hipVerificationFailed;
   }

   public boolean isHipVerificationAttempt() {
      return this.hipVerificationAttempt;
   }
}
