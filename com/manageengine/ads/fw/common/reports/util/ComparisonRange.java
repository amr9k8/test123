package com.manageengine.ads.fw.common.reports.util;

public enum ComparisonRange {
   AUTO(0),
   PREVIOUS_DAY(1),
   PREVIOUS_WEEK(2),
   PREVIOUS_MONTH(3);

   private int value;

   private ComparisonRange(int value) {
      this.value = value;
   }

   public int getValue() {
      return this.value;
   }

   public static ComparisonRange getComparisonRange(int value) {
      for (ComparisonRange range : ComparisonRange.class.getEnumConstants()) {
         if (range.getValue() == value) {
            return range;
         }
      }

      throw new IllegalArgumentException("No comparison range found for given value.");
   }

   public static ComparisonRange getComparisonRange(String value) {
      for (ComparisonRange range : ComparisonRange.class.getEnumConstants()) {
         if (range.name().equals(value)) {
            return range;
         }
      }

      throw new IllegalArgumentException("No comparison range found for given value.");
   }

   public Long getOffSetInMillis() {
      switch (this) {
         case PREVIOUS_DAY:
            return 86400000L;
         case PREVIOUS_WEEK:
            return 604800000L;
         case PREVIOUS_MONTH:
            return 2592000000L;
         default:
            return 0L;
      }
   }

   public static ComparisonRange getComparisonRange(Long startTime, Long endTime) {
      long difference = endTime - startTime;
      if (difference <= PREVIOUS_DAY.getOffSetInMillis()) {
         return PREVIOUS_DAY;
      } else {
         return difference <= PREVIOUS_WEEK.getOffSetInMillis() ? PREVIOUS_WEEK : PREVIOUS_MONTH;
      }
   }
}
