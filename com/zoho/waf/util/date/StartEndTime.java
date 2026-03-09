package com.zoho.waf.util.date;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Calendar;
import java.util.Date;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

public class StartEndTime {
   public static long getDayStartTime() {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(System.currentTimeMillis());
      return getDayStartTime(calendar);
   }

   public static long getDayStartTimeGivenDaysBefore(int daysBefore) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(System.currentTimeMillis());
      calendar.set(14, 0);
      calendar.set(13, 0);
      calendar.set(12, 0);
      calendar.set(11, 0);
      calendar.add(5, -daysBefore);
      return calendar.getTimeInMillis();
   }

   public static long getDayEndTimeGivenDaysBefore(int daysBefore) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(System.currentTimeMillis());
      calendar.set(14, 999);
      calendar.set(13, 59);
      calendar.set(12, 59);
      calendar.set(11, 23);
      calendar.add(5, -daysBefore);
      return calendar.getTimeInMillis();
   }

   public static long getDayStartTimeGivenDaysAfter(int daysAfter) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(System.currentTimeMillis());
      calendar.set(14, 0);
      calendar.set(13, 0);
      calendar.set(12, 0);
      calendar.set(11, 0);
      calendar.add(5, daysAfter);
      return calendar.getTimeInMillis();
   }

   public static long getDayEndTimeGivenDaysAfter(int daysAfter) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(System.currentTimeMillis());
      calendar.set(14, 999);
      calendar.set(13, 59);
      calendar.set(12, 59);
      calendar.set(11, 23);
      calendar.add(5, daysAfter);
      return calendar.getTimeInMillis();
   }

   public static long getDayStartTimeGivenDaysBefore(int daysBefore, long time) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(time);
      calendar.set(14, 0);
      calendar.set(13, 0);
      calendar.set(12, 0);
      calendar.set(11, 0);
      calendar.add(5, -daysBefore);
      return calendar.getTimeInMillis();
   }

   public static long getDayEndTimeGivenDaysBefore(int daysBefore, long time) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(time);
      calendar.set(14, 999);
      calendar.set(13, 59);
      calendar.set(12, 59);
      calendar.set(11, 23);
      calendar.add(5, -daysBefore);
      return calendar.getTimeInMillis();
   }

   public static long getDayStartTimeGivenDaysAfter(int daysAfter, long time) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(time);
      calendar.set(14, 0);
      calendar.set(13, 0);
      calendar.set(12, 0);
      calendar.set(11, 0);
      calendar.add(5, daysAfter);
      return calendar.getTimeInMillis();
   }

   public static long getDayEndTimeGivenDaysAfter(int daysAfter, long time) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(time);
      calendar.set(14, 999);
      calendar.set(13, 59);
      calendar.set(12, 59);
      calendar.set(11, 23);
      calendar.add(5, daysAfter);
      return calendar.getTimeInMillis();
   }

   public static long getDayStartTime(TimeZone timezone) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeZone(timezone);
      calendar.setTimeInMillis(System.currentTimeMillis());
      return getDayStartTime(calendar);
   }

   public static long getDayEndTime() {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(System.currentTimeMillis());
      return getDayEndTime(calendar);
   }

   public static long getDayEndTime(TimeZone timezone) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeZone(timezone);
      calendar.setTimeInMillis(System.currentTimeMillis());
      return getDayEndTime(calendar);
   }

   public static long getDayStartTime(long time) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(time);
      return getDayStartTime(calendar);
   }

   public static long getDayStartTime(long time, TimeZone timezone) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeZone(timezone);
      calendar.setTimeInMillis(time);
      return getDayStartTime(calendar);
   }

   public static long getDayStartTime(Calendar calendar) {
      calendar.set(14, 0);
      calendar.set(13, 0);
      calendar.set(12, 0);
      calendar.set(11, 0);
      return calendar.getTimeInMillis();
   }

   public static long getDayEndTime(Calendar calendar) {
      calendar.set(14, 999);
      calendar.set(13, 59);
      calendar.set(12, 59);
      calendar.set(11, 23);
      return calendar.getTimeInMillis();
   }

   public static long getStartTimeForGivenDaysAgo(int days) {
      Calendar calendar = Calendar.getInstance();
      calendar.setLenient(true);
      calendar.add(5, -days);
      return getDayStartTime(calendar);
   }

   public static long getStartTimeForGivenDaysAgo(int days, TimeZone timezone) {
      Calendar calendar = Calendar.getInstance();
      calendar.setLenient(true);
      calendar.setTimeZone(timezone);
      calendar.add(5, -days);
      return getDayStartTime(calendar);
   }

   public static long getEndTimeForGivenDaysAgo(int days) {
      Calendar calendar = Calendar.getInstance();
      calendar.setLenient(true);
      calendar.add(5, -days);
      return getDayEndTime(calendar);
   }

   public static long getStartTimeForGivenDays(int days) {
      Calendar calendar = Calendar.getInstance();
      calendar.setLenient(true);
      calendar.add(5, days);
      return getDayStartTime(calendar);
   }

   public static long getEndTimeForGivenDays(int days) {
      Calendar calendar = Calendar.getInstance();
      calendar.setLenient(true);
      calendar.add(5, days);
      return getDayEndTime(calendar);
   }

   public static long getDayEndTime(long time) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(time);
      calendar.set(14, 999);
      calendar.set(13, 59);
      calendar.set(12, 59);
      calendar.set(11, 23);
      return calendar.getTimeInMillis();
   }

   public static long getDayEndTime(long time, TimeZone timezone) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeZone(timezone);
      calendar.setTimeInMillis(time);
      calendar.set(14, 999);
      calendar.set(13, 59);
      calendar.set(12, 59);
      calendar.set(11, 23);
      return calendar.getTimeInMillis();
   }

   public static long getNextDayStartTime() {
      return getNextDayStartTime(System.currentTimeMillis());
   }

   public static long getNextDayStartTime(long timeInMillis) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(timeInMillis);
      calendar.add(5, 1);
      return getDayStartTime(calendar);
   }

   public static long getNextDayStartTime(long timeInMillis, TimeZone timezone) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeZone(timezone);
      calendar.setTimeInMillis(timeInMillis);
      calendar.add(5, 1);
      return getDayStartTime(calendar);
   }

   public static long getNextIntervalTime(long timeInMillis, int intervalType, int intervalValue) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(timeInMillis);
      calendar.add(intervalType, intervalValue);
      return calendar.getTimeInMillis();
   }

   public static long getHourStartTime(long time) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(time);
      return getHourStartTime(calendar);
   }

   public static long getHourStartTime(Calendar calendar) {
      calendar.set(14, 0);
      calendar.set(13, 0);
      calendar.set(12, 0);
      return calendar.getTimeInMillis();
   }

   public static long getHourStartTime(long time, TimeZone timezone) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeZone(timezone);
      calendar.setTimeInMillis(time);
      calendar.set(14, 0);
      calendar.set(13, 0);
      calendar.set(12, 0);
      return calendar.getTimeInMillis();
   }

   public static long getHourEndTime(long time) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(time);
      calendar.set(14, 999);
      calendar.set(13, 59);
      calendar.set(12, 59);
      return calendar.getTimeInMillis();
   }

   public static long getCurrentHourStartTime() {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(System.currentTimeMillis());
      calendar.set(14, 0);
      calendar.set(13, 0);
      calendar.set(12, 0);
      return calendar.getTimeInMillis();
   }

   public static int getCurrentDay() {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(System.currentTimeMillis());
      return calendar.get(7);
   }

   public static int getDay(long time) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(time);
      return calendar.get(7);
   }

   public static long getCurrentHourEndTime() {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(System.currentTimeMillis());
      calendar.set(14, 999);
      calendar.set(13, 59);
      calendar.set(12, 59);
      return calendar.getTimeInMillis();
   }

   public static long getLastHourEndTime() {
      return getCurrentHourEndTime() - 3600000L;
   }

   public static long getLastHourStartTime() {
      return getCurrentHourStartTime() - 3600000L;
   }

   public static long getNextHourStartTime() {
      return getCurrentHourStartTime() + 3600000L;
   }

   public static long getNextHourStartTime(long time) {
      return getHourStartTime(time) + 3600000L;
   }

   public static long getLastHourStartTimeForDay(long timeInMillis, TimeZone timezone) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeZone(timezone);
      calendar.setTimeInMillis(timeInMillis);
      calendar.set(10, 23);
      calendar.set(14, 0);
      calendar.set(13, 0);
      calendar.set(12, 0);
      return calendar.getTimeInMillis();
   }

   public static long getLastHourEndTime(long time) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(time);
      calendar.set(14, 999);
      calendar.set(13, 59);
      calendar.set(12, 59);
      return calendar.getTimeInMillis() - 3600000L;
   }

   public static long getCalculatedHourStartTime(long time, int interval) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(time);
      calendar.add(11, -interval);
      calendar.set(14, 0);
      calendar.set(13, 0);
      calendar.set(12, 0);
      return calendar.getTimeInMillis();
   }

   public static long getHourStartTimeInMillisUTC(long time) {
      return time - time % 3600000L;
   }

   public static long getHourEndTimeInMillisUTC(long time) {
      time -= time % 3600000L;
      return time + 3599999L;
   }

   public static long getMinuteStartTimeInMillisUTC(long time) {
      return time - time % 60000L;
   }

   public static long getSecondsStartTimeInMillisUTC(long time) {
      return time - time % 1000L;
   }

   public static long getSecondsInMillis(long time) {
      return time % 60000L;
   }

   public static long getMilliSecondsFromTime(long time) {
      return time % 1000L;
   }

   public static long getMinuteStartTime(Calendar calendar) {
      calendar.set(14, 0);
      calendar.set(13, 0);
      return calendar.getTimeInMillis();
   }

   public static long getMinuteStartTime(long time, TimeZone timezone) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeZone(timezone);
      calendar.setTimeInMillis(time);
      return getMinuteStartTime(calendar);
   }

   public static long getMinuteStartTime(long time) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(time);
      return getMinuteStartTime(calendar);
   }

   public static long getMinuteEndTime(Calendar calendar) {
      calendar.set(14, 999);
      calendar.set(13, 59);
      return calendar.getTimeInMillis();
   }

   public static long getMinuteEndTime(long time) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(time);
      return getMinuteEndTime(calendar);
   }

   public static long getMinuteEndTime(long time, TimeZone timezone) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeZone(timezone);
      calendar.setTimeInMillis(time);
      return getMinuteEndTime(calendar);
   }

   public static long getSecondStartTime(Calendar calendar) {
      calendar.set(14, 0);
      return calendar.getTimeInMillis();
   }

   public static long getSecondStartTime(long time, TimeZone timezone) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeZone(timezone);
      calendar.setTimeInMillis(time);
      return getSecondStartTime(calendar);
   }

   public static long getSecondStartTime(long time) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(time);
      return getSecondStartTime(calendar);
   }

   public static long getCurrentMinuteStartTime() {
      return getMinuteStartTime(System.currentTimeMillis());
   }

   public static long getCurrentMinuteEndTime() {
      return getMinuteEndTime(System.currentTimeMillis());
   }

   public static long getLastMinuteStartTime() {
      return getCurrentMinuteStartTime() - 60000L;
   }

   public static long getLastMinuteEndTime() {
      return getCurrentMinuteEndTime() - 60000L;
   }

   public static long getLastMinuteStartTime(long time) {
      return getMinuteStartTime(time) - 60000L;
   }

   public static long getLastMinuteEndTime(long time) {
      return getMinuteEndTime(time) - 60000L;
   }

   public static long getNextMinuteStartTime(long time) {
      return getMinuteStartTime(time) + 60000L;
   }

   public static long getNextMinuteEndTime(long time) {
      return getMinuteEndTime(time) + 60000L;
   }

   public static long getCurrentTimeTillMinuteInMillis() {
      long time = System.currentTimeMillis();
      return getTimeTillMinuteInMillis(time);
   }

   public static long getTimeTillMinuteInMillis(long time) {
      time /= 10000L;
      return time - time % 6L;
   }

   public static long getMillisTillCurrentMinuteEnd() {
      long time = System.currentTimeMillis();
      return getMinuteEndTime(time) - time;
   }

   public static long getStartTime(long time, int value, TimeUnit unit) {
      return time - time % unit.toMillis(value);
   }

   public static long getStartTime(int value, TimeUnit unit) {
      return getStartTime(System.currentTimeMillis(), value, unit);
   }

   public static Long getNextDay(Long currentTime, int dayOfWeek) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(currentTime);
      int diff = dayOfWeek - calendar.get(7);
      if (diff <= 0) {
         diff += 7;
      }

      calendar.add(5, diff);
      calendar.set(14, 0);
      calendar.set(13, 0);
      calendar.set(12, 0);
      calendar.set(11, 0);
      return calendar.getTimeInMillis();
   }

   public static long getWeekStartTime() {
      return getWeekStartTime(System.currentTimeMillis());
   }

   public static long getWeekStartTime(long time) {
      Calendar cal = Calendar.getInstance();
      cal.setTimeInMillis(time);
      return getWeekStartTime(cal);
   }

   public static long getWeekStartTime(long time, TimeZone timeZone) {
      Calendar cal = Calendar.getInstance();
      cal.setTimeInMillis(time);
      cal.setTimeZone(timeZone);
      return getWeekStartTime(cal);
   }

   public static long getWeekStartTime(Calendar calendar) {
      calendar.set(11, 0);
      calendar.clear(12);
      calendar.clear(13);
      calendar.clear(14);
      calendar.set(7, calendar.getFirstDayOfWeek());
      return calendar.getTimeInMillis();
   }

   public static long getWeekEndTime() {
      return getWeekEndTime(System.currentTimeMillis());
   }

   public static long getWeekEndTime(Calendar calendar) {
      return getWeekEndTime(calendar.getTimeInMillis());
   }

   public static long getWeekEndTime(long time) {
      return getWeekStartTime(time) + 604800000L - 1L;
   }

   public static long getWeekDayStartTime(long time) {
      return getWeekStartTime(time) + 86400000L;
   }

   public static long getWeekDayEndTime(long time) {
      return getWeekStartTime(time) + 518400000L - 1L;
   }

   public static long getWeekEndStartTime(long time) {
      return getWeekStartTime(time) + 518400000L;
   }

   public static long getWeekEndEndTime(long time) {
      return getWeekEndTime(time) + 86400000L;
   }

   public static long getMonthStartTime(long time) {
      Calendar cal = Calendar.getInstance();
      cal.setTimeInMillis(time);
      cal.set(5, cal.getActualMinimum(5));
      return getDayStartTime(cal);
   }

   public static long getMonthStartTime(long time, TimeZone timeZone) {
      Calendar cal = Calendar.getInstance();
      cal.setTimeZone(timeZone);
      cal.setTimeInMillis(time);
      cal.set(5, cal.getActualMinimum(5));
      return getDayStartTime(cal);
   }

   public static long getMonthStartTime(int month, int year) {
      Calendar cal = Calendar.getInstance();
      cal.set(2, month - 1);
      cal.set(1, year);
      cal.set(5, cal.getActualMinimum(5));
      return getDayStartTime(cal);
   }

   public static long getMonthStartTime(int month, int year, TimeZone timezone) {
      Calendar cal = Calendar.getInstance();
      cal.setTimeZone(timezone);
      cal.set(2, month - 1);
      cal.set(1, year);
      cal.set(5, cal.getActualMinimum(5));
      return getDayStartTime(cal);
   }

   public static long getMonthEndTime(long time) {
      Calendar cal = Calendar.getInstance();
      cal.setTimeInMillis(time);
      cal.set(5, cal.getActualMaximum(5));
      return getDayEndTime(cal);
   }

   public static long getMonthEndTime(int month, int year) {
      Calendar cal = Calendar.getInstance();
      cal.set(2, month - 1);
      cal.set(1, year);
      cal.set(5, cal.getActualMaximum(5));
      return getDayEndTime(cal);
   }

   public static long getMonthEndTime(int month, int year, TimeZone timezone) {
      Calendar cal = Calendar.getInstance();
      cal.setTimeZone(timezone);
      cal.set(2, month - 1);
      cal.set(1, year);
      cal.set(5, cal.getActualMaximum(5));
      return getDayEndTime(cal);
   }

   public static long getNextMonthStartTime(long timeInMillis) {
      int year = DateUtil.getYearOnly(timeInMillis);
      int month = DateUtil.getMonthOnly(timeInMillis);
      year = month == 12 ? year + 1 : year;
      month = month == 12 ? 1 : month + 1;
      return getMonthStartTime(month, year);
   }

   public static long getMonthStartTime() {
      return getMonthStartTime(System.currentTimeMillis());
   }

   public static long getMonthEndTime() {
      return getMonthEndTime(System.currentTimeMillis());
   }

   public static long getLastMonthStartTime() {
      Calendar cal = Calendar.getInstance();
      cal.setTimeInMillis(getMonthStartTime());
      cal.add(2, -1);
      return cal.getTimeInMillis();
   }

   public static long getLastMonthEndTime() {
      return getMonthEndTime(getLastMonthStartTime());
   }

   public static long getNextQuarterStartTime(long timeInMillis) {
      return getNextDayStartTime(getQuarterEndTime(timeInMillis));
   }

   public static long getQuarterEndTime(long timeInMillis) {
      int currentQuarter = DateUtil.getQuarterOfYear(timeInMillis);
      Calendar calendar = Calendar.getInstance();
      calendar.set(1, DateUtil.getYearOnly(timeInMillis));
      return getQuarterEndTime(calendar, currentQuarter);
   }

   public static long getQuarterEndTime(int year, int quarter) {
      Calendar calendar = Calendar.getInstance();
      calendar.set(1, year);
      return getQuarterEndTime(calendar, quarter);
   }

   public static long getQuarterEndTime(Calendar calendar, int quarter) {
      switch (quarter) {
         case 1:
            calendar.set(5, 31);
            calendar.set(2, 2);
            break;
         case 2:
            calendar.set(5, 30);
            calendar.set(2, 5);
            break;
         case 3:
            calendar.set(5, 30);
            calendar.set(2, 8);
            break;
         case 4:
            calendar.set(5, 31);
            calendar.set(2, 11);
      }

      calendar.set(14, 999);
      calendar.set(13, 59);
      calendar.set(12, 59);
      calendar.set(11, 23);
      return calendar.getTimeInMillis();
   }

   public static long getQuarterStartTime(long timeInMillis) {
      int currentQuarter = DateUtil.getQuarterOfYear(timeInMillis);
      Calendar calendar = Calendar.getInstance();
      calendar.set(1, DateUtil.getYearOnly(timeInMillis));
      return getQuarterStartTime(calendar, currentQuarter);
   }

   public static long getQuarterStartTime(int year, int quarter) {
      Calendar calendar = Calendar.getInstance();
      calendar.set(1, year);
      return getQuarterStartTime(calendar, quarter);
   }

   public static long getQuarterStartTime(Calendar calendar, int quarter) {
      switch (quarter) {
         case 1:
            calendar.set(5, 1);
            calendar.set(2, 0);
            break;
         case 2:
            calendar.set(5, 1);
            calendar.set(2, 3);
            break;
         case 3:
            calendar.set(5, 1);
            calendar.set(2, 6);
            break;
         case 4:
            calendar.set(5, 1);
            calendar.set(2, 9);
      }

      calendar.set(14, 0);
      calendar.set(13, 0);
      calendar.set(12, 0);
      calendar.set(11, 0);
      return calendar.getTimeInMillis();
   }

   public static long getYearStartTime(long time) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(time);
      return getYearStartTime(calendar);
   }

   public static long getYearStartTime(Calendar calendar) {
      calendar.set(2, calendar.getActualMinimum(2));
      calendar.set(5, calendar.getActualMinimum(5));
      calendar.set(14, 0);
      calendar.set(13, 0);
      calendar.set(12, 0);
      calendar.set(11, 0);
      return calendar.getTimeInMillis();
   }

   public static long getYearEndTime(long time) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(time);
      return getYearEndTime(calendar);
   }

   public static long getYearEndTime(Calendar calendar) {
      calendar.set(2, 11);
      calendar.set(5, 31);
      calendar.set(11, 23);
      calendar.set(12, 59);
      calendar.set(13, 59);
      calendar.set(14, 999);
      return calendar.getTimeInMillis();
   }

   public static long getNextYearStartTime(long timeInMillis) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(timeInMillis);
      calendar.add(1, 1);
      return getYearStartTime(calendar);
   }

   public static long getNextYearEndTime(long timeInMillis) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(timeInMillis);
      calendar.add(1, 1);
      return getYearEndTime(calendar);
   }

   public static long getStartTimeForUnit(long millis, TimeZone timeZone, char type) {
      switch (type) {
         case 'M':
            return getMonthStartTime(millis, timeZone);
         case 'd':
            return getDayStartTime(millis, timeZone);
         case 'h':
            return getHourStartTime(millis, timeZone);
         case 'm':
            return getMinuteStartTime(millis, timeZone);
         case 's':
            return getSecondStartTime(millis, timeZone);
         case 'w':
            return getWeekStartTime(millis, timeZone);
         default:
            return millis;
      }
   }

   public static long getStartTimeInMillis(long timeFrame, long time) {
      long value = time / timeFrame;
      return value * timeFrame;
   }

   public static long getStartTimeInMillis(long timeFrame) {
      long currentTime = System.currentTimeMillis();
      long value = currentTime / timeFrame;
      return value * timeFrame;
   }

   public static long getDaysBetweenTwoDate(Date fromDate, Date toDate) {
      LocalDate fLDate = fromDate.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
      LocalDate tLDate = toDate.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
      return ChronoUnit.DAYS.between(fLDate, tLDate);
   }

   public static long getHoursBetweenTwoTime(LocalDateTime fromDateTime, LocalDateTime toDateTime) {
      return ChronoUnit.HOURS.between(fromDateTime, toDateTime);
   }

   public static long getDaysBetweenTwoTime(LocalDateTime fromDateTime, LocalDateTime toDateTime) {
      return ChronoUnit.DAYS.between(fromDateTime, toDateTime);
   }
}
