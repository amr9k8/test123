package com.adventnet.iam.security;

import com.zoho.security.dos.Util;
import java.util.List;
import java.util.logging.Logger;
import org.w3c.dom.Element;

public abstract class ThrottleRule {
   protected static final Logger LOGGER = Logger.getLogger(ThrottleRule.class.getName());
   protected final long duration;
   protected final int threshold;

   protected ThrottleRule(Element throttleEle) {
      this(throttleEle.getAttribute("duration"), throttleEle.getAttribute("threshold") != null ? Integer.parseInt(throttleEle.getAttribute("threshold")) : -1);
   }

   protected ThrottleRule(String duration, int threshold) {
      this.duration = Util.getTimeInMillis(duration);
      this.threshold = threshold;
   }

   protected ThrottleRule(int threshold) {
      this.duration = 0L;
      this.threshold = threshold;
   }

   protected abstract void validateConfiguration() throws RuntimeException;

   public abstract ThrottlesRule.Windows getWindow();

   public long getDuration() {
      return this.duration;
   }

   public int getThreshold() {
      return this.threshold;
   }

   public abstract ThrottleRule.LockType getLockType();

   public static ThrottleRule createThrottleRule(Element throttleEle, ThrottlesRule.Windows throttlesWindow) throws RuntimeException {
      switch (throttlesWindow) {
         case ROLLING:
            return new RollingWindowThrottleRule(throttleEle);
         case FIXED:
            return new FixedWindowThrottleRule(throttleEle);
         case SLIDING:
            return new SlidingWindowThrottleRule(throttleEle);
         case LIVE:
            return new LiveWindowThrottleRule(throttleEle);
         default:
            return null;
      }
   }

   List<String> getRuleAsList() {
      return null;
   }

   public static enum LockType {
      TIME,
      HIP,
      REJECT;
   }
}
