package com.zoho.waf.agent.ratelimiter;

import com.google.common.base.Splitter;
import com.zoho.waf.util.WAFCommonUtil;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TimeUtil {
   private static final Logger LOGGER = Logger.getLogger(TimeUtil.class.getName());

   public static int getTimeInMillis(String timeStr) {
      if (!WAFCommonUtil.isValid(timeStr)) {
         return -1;
      } else {
         int timeInMillis = 0;

         for (String splittedtime : Splitter.on(':').split(timeStr)) {
            int time = (int)convertTimeStringToMillis(splittedtime);
            if (time == -1) {
               return -1;
            }

            timeInMillis += time;
         }

         return timeInMillis;
      }
   }

   private static long convertTimeStringToMillis(String timeStr) {
      String valueStr = timeStr.substring(0, timeStr.length() - 1);
      String unitStr = timeStr.substring(timeStr.length() - 1);
      long value = Long.parseLong(valueStr);
      TimeUtil.SINGLE_PATTERN_TIME_UNIT unit = TimeUtil.SINGLE_PATTERN_TIME_UNIT.M;

      try {
         unit = unitStr != null ? TimeUtil.SINGLE_PATTERN_TIME_UNIT.valueOf(unitStr.toUpperCase()) : unit;
      } catch (IllegalArgumentException var7) {
         LOGGER.log(Level.SEVERE, "Invalid time unit: " + unitStr, (Throwable)var7);
         return -1L;
      }

      return unit.getTimeUnit().toMillis(value);
   }

   public static enum SINGLE_PATTERN_TIME_UNIT {
      D(TimeUnit.DAYS),
      H(TimeUnit.HOURS),
      M(TimeUnit.MINUTES),
      S(TimeUnit.SECONDS),
      MS(TimeUnit.MILLISECONDS);

      private TimeUnit unit;

      private SINGLE_PATTERN_TIME_UNIT(TimeUnit unit) {
         this.unit = unit;
      }

      public TimeUnit getTimeUnit() {
         return this.unit;
      }

      // $VF: synthetic method
      private static TimeUtil.SINGLE_PATTERN_TIME_UNIT[] $values() {
         return new TimeUtil.SINGLE_PATTERN_TIME_UNIT[]{D, H, M, S, MS};
      }
   }
}
