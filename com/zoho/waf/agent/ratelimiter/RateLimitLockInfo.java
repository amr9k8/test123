package com.zoho.waf.agent.ratelimiter;

import java.util.logging.Logger;

public abstract class RateLimitLockInfo {
   public static final String VIOLATED_THROTTLE_DURATION = "vtd";
   public static final String VIOLATED_TIME = "vt";
   public static final String VIOLATED_THROTTLE_START_ACCESS_TIMEFRAME_TIME = "vtsatft";
   public static final String VIOLATED_THROTTLE_START_ACCESS_TIMEFRAME_ACCESSCOUNT = "vtsatfac";
   public static final String LOCK_PERIOD = "lp";
   public static final String HIP_CODE = "hc";
   public static final String HIP_DIGEST = "hd";
   public static final String VIOLATED_TIME_FRAME_END_TIME = "vtfet";
   public static final String VIOLATED_TIME_FRAME_ACCESSCOUNT = "vtfac";
   protected static final Logger LOGGER = Logger.getLogger(RateLimitLockInfo.class.getName());
   protected final long violatedTimeInMillis;
   protected final int threshold;
   protected final int duration;

   public RateLimitLockInfo(long violatedTimeInMillis, int threshold, int duration) {
      this.violatedTimeInMillis = violatedTimeInMillis;
      this.threshold = threshold;
      this.duration = duration;
   }

   public long getViolatedTimeInMillis() {
      return this.violatedTimeInMillis;
   }

   public int getViolatedThrottleThreshold() {
      return this.threshold;
   }

   public int getViolatedThrottleDuration() {
      return this.duration;
   }

   public abstract void logError(long var1, String var3);
}
