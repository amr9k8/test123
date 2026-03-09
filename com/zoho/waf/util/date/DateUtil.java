package com.zoho.waf.util.date;

import com.zoho.waf.util.TIME_UNIT;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.zone.ZoneRules;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

public class DateUtil {
   public static String[][] compactStr = new String[][]{{"d", "H", "M", "s", "ms"}, {" days ", " hours ", " mins ", " secs ", " msecs "}};

   public static long getTimeInMillis(int year, int month, int day) {
      return getTimeInMillis(year, month, day, 0, 0);
   }

   public static long getTimeInMillis(int year, int month, int day, int hour) {
      return getTimeInMillis(year, month, day, hour, 0);
   }

   public static long getTimeInMillis(int year, int month, int day, int hour, int minute) {
      return getTimeInMillis(year, month, day, hour, minute, 0, 0);
   }

   public static long getTimeInMillis(int year, int month, int day, int hour, int minute, int seconds, TimeZone timezone) {
      return getCalendarInstance(year, month, day, hour, minute, seconds, 0, timezone).getTimeInMillis();
   }

   public static long getTimeInMillis(int year, int month, int day, int hour, int minute, int seconds, int millisecond) {
      return getCalendarInstance(year, month, day, hour, minute, seconds, millisecond).getTimeInMillis();
   }

   @Deprecated
   public static Calendar getCalendarInstance(int year, int month, int day, int hour, int minute, int seconds, int millisecond) {
      Calendar calendar = Calendar.getInstance();
      calendar.set(1, year);
      calendar.set(2, month - 1);
      calendar.set(5, day);
      calendar.set(11, hour);
      calendar.set(12, minute);
      calendar.set(13, seconds);
      calendar.set(14, millisecond);
      return calendar;
   }

   @Deprecated
   public static Calendar getCalendarInstance(int year, int month, int day, int hour, int minute, int seconds, int millisecond, TimeZone timezone) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeZone(timezone);
      calendar.set(1, year);
      calendar.set(2, month - 1);
      calendar.set(5, day);
      calendar.set(11, hour);
      calendar.set(12, minute);
      calendar.set(13, seconds);
      calendar.set(14, millisecond);
      return calendar;
   }

   public static long getSecondInMillis(long timestamp) {
      Calendar calendar = getCalendarInstance(timestamp);
      calendar.set(14, 0);
      return calendar.getTimeInMillis();
   }

   public static int getMinuteOnly(long timestamp) {
      return getCalendarInstance(timestamp).get(12);
   }

   public static int getCurrentMinuteOnly() {
      return getMinuteOnly(System.currentTimeMillis());
   }

   public static int getCurrentHourOnly() {
      return getCalendarInstance(System.currentTimeMillis()).get(11);
   }

   public static int getHourOnly(long time) {
      return getCalendarInstance(time).get(11);
   }

   public static long getPreviousDateInMillis() {
      Calendar calendar = Calendar.getInstance();
      calendar.add(5, -1);
      return calendar.getTimeInMillis();
   }

   public static long getPreviousMonthInMillis(long time) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(time);
      calendar.add(2, -1);
      return calendar.getTimeInMillis();
   }

   public static long getPreviousYearInMillis(long time) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(time);
      calendar.add(1, -1);
      return calendar.getTimeInMillis();
   }

   public static long getTimeDiff(long time, TimeUnit unit) {
      long diff = System.currentTimeMillis() - time;
      return unit.convert(diff, TimeUnit.MILLISECONDS);
   }

   public static boolean isCurrentHour(long time) {
      return System.currentTimeMillis() - time <= 3600000L && getCurrentHourOnly() == getHourOnly(time);
   }

   public static long convertMillisToSeconds(long millis) {
      return TimeUnit.MILLISECONDS.toSeconds(millis);
   }

   public static boolean isTimeReached(long lastAddedMillis, int minsToCheck) {
      return System.currentTimeMillis() - lastAddedMillis > minsToCheck * 60000L;
   }

   public static boolean isTimeReached(long lastAddedMillis, long duration, TimeUnit timeUnit) {
      return System.currentTimeMillis() - lastAddedMillis > timeUnit.toMillis(duration);
   }

   public static boolean isTimeNotReached(long lastAddedMillis, long duration, TimeUnit timeUnit) {
      return !isTimeReached(lastAddedMillis, duration, timeUnit);
   }

   public static int getDayType(long time) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(time);
      int currentDay = calendar.get(7);
      return currentDay >= 2 && currentDay <= 6 ? 1 : 2;
   }

   public static int getDaysForNextWeekEndDay(long time) {
      if (getDayType(time) == 2) {
         return 0;
      } else {
         Calendar calendar = Calendar.getInstance();
         calendar.setTimeInMillis(time);
         return 7 - calendar.get(7);
      }
   }

   public static int getDaysForNextWeekDay(long time) {
      if (getDayType(time) == 1) {
         return 0;
      } else {
         Calendar calendar = Calendar.getInstance();
         calendar.setTimeInMillis(time);
         return calendar.get(7) == 1 ? 1 : 2;
      }
   }

   public static long getCurrentTimeMillisRoundedToSecs() {
      return getTimeInMillisRoundedToSecs(System.currentTimeMillis());
   }

   public static long getTimeInMillisRoundedToSecs(long timeStamp) {
      return timeStamp / 1000L * 1000L;
   }

   public static String getMillisInReadableFormat(long millis) {
      if (millis < 1000L) {
         return millis + " millis";
      } else if (millis < 60000L) {
         return (int)(millis / 1000L) + " secs";
      } else if (millis < 3600000L) {
         return (int)(millis / 60000L) + " mins";
      } else if (millis < 86400000L) {
         return (int)(millis / 3600000L) + " hours";
      } else {
         return millis < 604800000L ? (int)(millis / 86400000L) + " days" : (int)(millis / 604800000L) + " weeks";
      }
   }

   public static Calendar getCalendarInstance(long millis) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(millis);
      return calendar;
   }

   public static int getMonthOnly(long timeInMillis) {
      return getCalendarInstance(timeInMillis).get(2) + 1;
   }

   public static int getYearOnly(long timeInMillis) {
      return getCalendarInstance(timeInMillis).get(1);
   }

   public static boolean isTimeRangeFallsWithInPersistDays(long startTime, long endTime, int persistDays) {
      long startTimeGivenDaysBefore = StartEndTime.getDayStartTimeGivenDaysBefore(persistDays);
      return startTimeGivenDaysBefore >= startTime && startTimeGivenDaysBefore >= endTime;
   }

   public static boolean isWithInGivenDaysOfWeek(int dayRange, long time) {
      Calendar cal = Calendar.getInstance();
      cal.setTimeInMillis(time);
      int dayOfWeek = cal.get(7);
      return dayOfWeek >= 1 && dayOfWeek <= dayRange;
   }

   public static boolean isWithInGivenDaysOfWeek(int dayRange) {
      return isWithInGivenDaysOfWeek(dayRange, System.currentTimeMillis());
   }

   public static boolean isWithInGivenDaysOfMonth(int dayRange, long time) {
      Calendar cal = Calendar.getInstance();
      cal.setTimeInMillis(time);
      int dayOfMonth = cal.get(5);
      return dayOfMonth >= 1 && dayOfMonth <= dayRange;
   }

   public static List<int[]> getYearsAndMonthsBetweenMillis(long startTimeInMillis, long endTimeinMillis) {
      Calendar start = Calendar.getInstance();
      long fromMonthStartTime = StartEndTime.getMonthStartTime(startTimeInMillis);
      long toMonthStartTime = StartEndTime.getMonthStartTime(endTimeinMillis);
      start.setTimeInMillis(fromMonthStartTime);
      Calendar end = Calendar.getInstance();
      end.setTimeInMillis(toMonthStartTime);
      List<int[]> yearsVsMonths = new ArrayList<>();

      while (start.getTimeInMillis() <= toMonthStartTime) {
         int year = getYearOnly(start.getTimeInMillis());
         int month = getMonthOnly(start.getTimeInMillis());
         int[] yearMonth = new int[]{year, month};
         start.add(2, 1);
         yearsVsMonths.add(yearMonth);
      }

      return yearsVsMonths;
   }

   public static Set<Integer> getYearsBetweenMillis(long startTimeInMillis, long endTimeinMillis) {
      Calendar start = Calendar.getInstance();
      long fromMonthStartTime = StartEndTime.getMonthStartTime(startTimeInMillis);
      long toMonthStartTime = StartEndTime.getMonthStartTime(endTimeinMillis);
      start.setTimeInMillis(fromMonthStartTime);
      Calendar end = Calendar.getInstance();
      end.setTimeInMillis(toMonthStartTime);
      Set<Integer> years = new HashSet<>();

      while (start.getTimeInMillis() <= toMonthStartTime) {
         int year = getYearOnly(start.getTimeInMillis());
         start.add(2, 1);
         years.add(year);
      }

      return years;
   }

   public static boolean isWithInGivenDaysOfMonth(int dayRange) {
      return isWithInGivenDaysOfMonth(dayRange, System.currentTimeMillis());
   }

   public static boolean isTimeDuringDst(Long[] timeWithDifferentTZNames, TimeZone timeZone) {
      return DateFormat.dd_hyphen_MM_hyphen_yyyy_space_HH_colon_mm_colon_ss_colon_SSS
         .format(timeWithDifferentTZNames[0], timeZone)
         .matches(DateFormat.dd_hyphen_MM_hyphen_yyyy_space_HH_colon_mm_colon_ss_colon_SSS.format(timeWithDifferentTZNames[1], timeZone));
   }

   public static int getQuarterOfYear(long timeInMillis) {
      int month = getMonthOnly(timeInMillis);
      return month % 3 == 0 ? month / 3 : month / 3 + 1;
   }

   public static long getDaysBetween(long fromTimeInMills, long toTimeInMillis) {
      long dateDiff = toTimeInMillis - fromTimeInMills;
      return TimeUnit.DAYS.convert(dateDiff, TimeUnit.MILLISECONDS);
   }

   public static Long getTimeInMillisForDays(int noOfDays) {
      return noOfDays * 86400000L;
   }

   public static String getReadableDuration(Duration duration) {
      return getReadableDuration(duration, false);
   }

   public static String getReadableDuration(Duration duration, boolean compact) {
      String[] compactString = compact ? compactStr[0] : compactStr[1];
      long daysPart = duration.toDays();
      long hoursPart = duration.toHours() % 24L;
      long minutesPart = duration.toMinutes() % 60L;
      long secondsPart = duration.getSeconds() % 60L;
      long millisPart = duration.toMillis() % 1000L;
      StringBuilder sb = new StringBuilder();
      if (daysPart != 0L) {
         sb.append(daysPart).append(compactString[0]);
      }

      if (hoursPart != 0L) {
         sb.append(hoursPart).append(compactString[1]);
      }

      if (minutesPart != 0L) {
         sb.append(minutesPart).append(compactString[2]);
      }

      if (secondsPart != 0L) {
         sb.append(secondsPart).append(compactString[3]);
      }

      if (millisPart != 0L) {
         sb.append(millisPart).append(compactString[4]);
      }

      return sb.toString();
   }

   public static List<Long> getTimeInterval(int timeUnit, int timeInterval, long fromTime, long toTime) {
      List<Long> timeIntervalList = new ArrayList<>();
      long timeIntervalInMilliSeconds = 0L;
      ZoneRules zoneRules = ZoneId.systemDefault().getRules();
      if (!zoneRules.isDaylightSavings(Instant.ofEpochMilli(fromTime)) || !zoneRules.isDaylightSavings(Instant.ofEpochMilli(toTime))) {
         if (zoneRules.isDaylightSavings(Instant.ofEpochMilli(fromTime))) {
            Duration duration = zoneRules.getDaylightSavings(Instant.ofEpochMilli(fromTime));
            toTime -= duration.getSeconds() * 1000L;
         }

         if (zoneRules.isDaylightSavings(Instant.ofEpochMilli(toTime))) {
            Duration duration = zoneRules.getDaylightSavings(Instant.ofEpochMilli(toTime));
            toTime += duration.getSeconds() * 1000L;
         }
      }

      timeIntervalInMilliSeconds = TIME_UNIT.MILLI_SECONDS.convert(timeInterval, TIME_UNIT.valueOf(timeUnit));
      if ((toTime - fromTime) % timeIntervalInMilliSeconds == 0L) {
         timeIntervalList.add(fromTime);

         while (fromTime < toTime) {
            fromTime += timeIntervalInMilliSeconds;
            timeIntervalList.add(fromTime);
         }
      }

      return timeIntervalList;
   }

   public static Calendar getCalendarInstance() {
      Calendar calendar = new GregorianCalendar();
      calendar.set(11, 0);
      calendar.set(12, 0);
      calendar.set(13, 0);
      return calendar;
   }

   public static LocalDate getLocalDate(String dateString, DateTimeFormatter formatter) {
      return LocalDate.parse(dateString, formatter);
   }

   public static LocalDateTime getLocalDateTime(String dateTimeString, DateTimeFormatter formatter) {
      return LocalDateTime.parse(dateTimeString, formatter);
   }

   public static Timestamp getTimeStamp(Object localDateTimeObject) {
      if (localDateTimeObject instanceof LocalDate) {
         LocalDate localDate = (LocalDate)localDateTimeObject;
         return Timestamp.valueOf(localDate.atStartOfDay());
      } else if (localDateTimeObject instanceof LocalDateTime) {
         LocalDateTime localDateTime = (LocalDateTime)localDateTimeObject;
         return Timestamp.valueOf(localDateTime);
      } else {
         return null;
      }
   }

   public static LocalDateTime getLocalDateTime(long millisecond) {
      return Instant.ofEpochMilli(millisecond).atZone(ZoneId.systemDefault()).toLocalDateTime();
   }

   public static LocalDate getLocalDate(long millisecond) {
      return Instant.ofEpochMilli(millisecond).atZone(ZoneId.systemDefault()).toLocalDate();
   }

   public static long getLocalDateTimeInMills(LocalDateTime localDateTime) {
      return localDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
   }

   public static long getLocalDateInMills(LocalDate localDate) {
      return localDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
   }
}
