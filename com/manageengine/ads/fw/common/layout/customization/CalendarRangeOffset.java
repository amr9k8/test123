package com.manageengine.ads.fw.common.layout.customization;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.TimeZone;

public enum CalendarRangeOffset {
   TODAY(1L, "ads.common.text.today"),
   YESTERDAY(2L, "ads.common.text.yesterday"),
   THIS_WEEK(3L, "ads.common.text.this_week"),
   THIS_MONTH(4L, "ads.common.text.this_month"),
   THIS_YEAR(5L, "ads.common.text.this_year");

   private long value;
   private String key;

   private CalendarRangeOffset(long value, String key) {
      this.value = value;
      this.key = key;
   }

   public static CalendarRangeOffset getCalendarRangeOffset(long value) {
      for (CalendarRangeOffset offset : CalendarRangeOffset.class.getEnumConstants()) {
         if (offset.getValue() == value) {
            return offset;
         }
      }

      return null;
   }

   public String getKey() {
      return this.key;
   }

   public long getValue() {
      return this.value;
   }

   public CalendarRangeOffset.DateRange getDateRange() {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeZone(TimeZone.getDefault());
      calendar.set(11, 23);
      calendar.set(12, 59);
      calendar.set(13, 59);
      calendar.set(14, 999);
      Long endTime = calendar.getTimeInMillis();
      switch (this) {
         case TODAY:
            calendar = Calendar.getInstance();
            calendar.set(11, 0);
            calendar.set(12, 0);
            calendar.set(13, 0);
            calendar.set(14, 0);
            return new CalendarRangeOffset.DateRange(calendar.getTimeInMillis(), endTime);
         case YESTERDAY:
            calendar = Calendar.getInstance();
            calendar.set(11, 23);
            calendar.set(12, 59);
            calendar.set(13, 59);
            calendar.set(14, 999);
            endTime = calendar.getTimeInMillis();
            calendar.set(6, calendar.get(6) - 1);
            Long startTime = calendar.getTimeInMillis();
            return new CalendarRangeOffset.DateRange(startTime, endTime);
         case THIS_WEEK:
            calendar = Calendar.getInstance();
            calendar.set(7, calendar.getFirstDayOfWeek());
            return new CalendarRangeOffset.DateRange(calendar.getTimeInMillis(), endTime);
         case THIS_MONTH:
            calendar = Calendar.getInstance();
            calendar.set(5, 1);
            return new CalendarRangeOffset.DateRange(calendar.getTimeInMillis(), endTime);
         case THIS_YEAR:
            calendar.set(6, 1);
            return new CalendarRangeOffset.DateRange(calendar.getTimeInMillis(), endTime);
         default:
            throw new IllegalArgumentException("Invalid calendar Range");
      }
   }

   public static ArrayList<Long> getAllOffsetValues() {
      ArrayList<Long> availableDurations = new ArrayList<>();

      for (CalendarRangeOffset offset : CalendarRangeOffset.class.getEnumConstants()) {
         availableDurations.add(offset.getValue());
      }

      return availableDurations;
   }

   public class DateRange {
      private Long startTime;
      private Long endTime;

      DateRange(Long startTime, Long endTime) {
         this.startTime = startTime;
         this.endTime = endTime;
      }

      public Long getStartTime() {
         return this.startTime;
      }

      public Long getEndTime() {
         return this.endTime;
      }
   }
}
