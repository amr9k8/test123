package com.zoho.waf.util;

import java.util.concurrent.TimeUnit;

public enum TIME_UNIT {
   MILLI_SECONDS(5, TimeUnit.MILLISECONDS),
   SECONDS(6, TimeUnit.SECONDS),
   MINUTES(11, TimeUnit.MINUTES),
   HOURS(12, TimeUnit.HOURS),
   DAYS(21, TimeUnit.DAYS),
   WEEKS(31, 7, TimeUnit.DAYS),
   MONTHS(36, 30, TimeUnit.DAYS);

   private int unit = -1;
   private int multiple = -1;
   private TimeUnit timeUnitObject = null;

   private TIME_UNIT(int unit, TimeUnit object) {
      this.unit = unit;
      this.timeUnitObject = object;
   }

   private TIME_UNIT(int unit, int multiple, TimeUnit object) {
      this.unit = unit;
      this.multiple = multiple;
      this.timeUnitObject = object;
   }

   public int getUnitValue() {
      return this.unit;
   }

   public TimeUnit getTimeUnitObject() {
      return this.timeUnitObject;
   }

   public long convert(long sourceDuration, TIME_UNIT unit) {
      long value = this.getTimeUnitObject().convert(sourceDuration, unit.getTimeUnitObject());
      if (this.multiple != -1) {
         value *= this.multiple;
      }

      return value;
   }

   public static TIME_UNIT valueOf(int index) {
      switch (index) {
         case 5:
            return MILLI_SECONDS;
         case 6:
            return SECONDS;
         case 11:
            return MINUTES;
         case 12:
            return HOURS;
         case 21:
            return DAYS;
         case 31:
            return WEEKS;
         case 36:
            return MONTHS;
         default:
            return null;
      }
   }

   // $VF: synthetic method
   private static TIME_UNIT[] $values() {
      return new TIME_UNIT[]{MILLI_SECONDS, SECONDS, MINUTES, HOURS, DAYS, WEEKS, MONTHS};
   }
}
