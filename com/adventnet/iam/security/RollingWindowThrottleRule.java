package com.adventnet.iam.security;

import com.zoho.security.dos.Util;
import java.util.ArrayList;
import java.util.List;
import org.w3c.dom.Element;

public class RollingWindowThrottleRule extends ThrottleRule {
   private long lockPeriod = -1L;
   private boolean hip;
   private long watchTime = -1L;
   private int violationLimit = -1;
   private int lockFactor = -1;

   RollingWindowThrottleRule(Element throttleEle) throws RuntimeException {
      this(
         throttleEle.getAttribute("duration"),
         throttleEle.getAttribute("threshold"),
         throttleEle.getAttribute("lock-period"),
         "true".equals(throttleEle.getAttribute("hip")),
         throttleEle.getAttribute("watch-time"),
         throttleEle.getAttribute("violation-limit"),
         throttleEle.getAttribute("lock-factor")
      );
   }

   RollingWindowThrottleRule(String duration, String threshold, String lockPeriod, boolean hip, String watchTime, String violationLimit, String lockFactor) throws RuntimeException {
      super(duration, Integer.parseInt(threshold));
      this.lockPeriod = Util.getTimeInMillis(lockPeriod);
      this.hip = hip;
      this.watchTime = Util.getTimeInMillis(watchTime);
      if (this.watchTime != -1L) {
         this.violationLimit = violationLimit != null ? Integer.parseInt(violationLimit) : -1;
         this.lockFactor = lockFactor != null ? Integer.parseInt(lockFactor) : -1;
      }

      this.validateConfiguration();
   }

   public RollingWindowThrottleRule(String duration, int threshold, String lockPeriod) throws RuntimeException {
      super(duration, threshold);
      this.lockPeriod = Util.getTimeInMillis(lockPeriod);
      this.validateConfiguration();
   }

   public RollingWindowThrottleRule(String duration, int threshold, boolean hip) {
      super(duration, threshold);
      this.hip = hip;
      this.validateConfiguration();
   }

   public void setProgessiveLock(String watchTime, int violationLimit, int lockFactor) {
      this.watchTime = Util.getTimeInMillis(watchTime);
      this.violationLimit = violationLimit;
      this.lockFactor = lockFactor;
      this.validateProgressiveLockConfiguration();
   }

   @Override
   protected void validateConfiguration() throws RuntimeException {
      if (this.threshold < 1) {
         throw new RuntimeException("The configuration 'threshold' is mandatory and the value is must be > 0 for ROLLING window throttle.");
      } else if ((this.lockPeriod != -1L || this.hip) && (this.lockPeriod == -1L || !this.hip)) {
         if (this.watchTime != -1L) {
            this.validateProgressiveLockConfiguration();
         }
      } else {
         throw new RuntimeException("Either the configuration 'lock-period' or 'hip' is mandatory for ROLLING window throttle.");
      }
   }

   private void validateProgressiveLockConfiguration() {
      if (this.watchTime == -1L) {
         throw new RuntimeException("The configuration 'watch-time' is mandatory and the value must be a valid time format(D:H:M:S:MS).");
      } else if (this.violationLimit < 1) {
         throw new RuntimeException(
            "The configuration 'violation-limit' is mandatory and the value is must be > 0 for ROLLING window throttle if the throttle has the configuration 'watch-time'."
         );
      } else if (this.lockFactor < 2) {
         throw new RuntimeException(
            "The configuration 'lock-factor' is mandatory and the value is must be > 1 for ROLLING window throttle if the throttle has configuration 'watch-time'."
         );
      } else if (this.hip) {
         throw new RuntimeException("Progressive lock is not supported if throttle has 'hip' lock.");
      }
   }

   @Override
   public ThrottlesRule.Windows getWindow() {
      return ThrottlesRule.Windows.ROLLING;
   }

   @Override
   public ThrottleRule.LockType getLockType() {
      return this.hip ? ThrottleRule.LockType.HIP : ThrottleRule.LockType.TIME;
   }

   public long getLockPeriod() {
      return this.lockPeriod;
   }

   public long getWatchTime() {
      return this.watchTime;
   }

   public int getViolationLimit() {
      return this.violationLimit;
   }

   public int getLockFactor() {
      return this.lockFactor;
   }

   public boolean isProgressiveLockDefined() {
      return this.watchTime != -1L;
   }

   @Override
   List<String> getRuleAsList() {
      List<String> ruleAsList = new ArrayList<>(6);
      ruleAsList.add(String.valueOf(this.duration));
      ruleAsList.add(String.valueOf(this.threshold));
      ruleAsList.add(String.valueOf(this.lockPeriod));
      ruleAsList.add(String.valueOf(this.watchTime));
      ruleAsList.add(String.valueOf(this.violationLimit));
      ruleAsList.add(String.valueOf(this.lockFactor));
      return ruleAsList;
   }

   @Override
   public String toString() {
      StringBuilder toString = new StringBuilder();
      toString.append("RollingWindowThrottleRule:: ");
      toString.append("Duration: ");
      toString.append(this.duration);
      toString.append(", Threshold: ");
      toString.append(this.threshold);
      toString.append(", LockPeriod: ");
      toString.append(this.lockPeriod);
      toString.append(", Hip: ");
      toString.append(this.hip);
      toString.append(", WatchTime: ");
      toString.append(this.watchTime);
      toString.append(", ViolationLimit: ");
      toString.append(this.violationLimit);
      toString.append(", LockFactor: ");
      toString.append(this.lockFactor);
      return toString.append(".").toString();
   }
}
