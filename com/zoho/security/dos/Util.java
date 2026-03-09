package com.zoho.security.dos;

import com.adventnet.iam.security.SecurityUtil;
import com.zoho.waf.util.StringUtil;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;

public class Util {
   public static Date getFloorSeconds(Calendar calendar) {
      calendar.set(14, 0);
      return calendar.getTime();
   }

   public static Date getFloorMinutes(Calendar calendar) {
      calendar.set(13, 0);
      calendar.set(14, 0);
      return calendar.getTime();
   }

   public static Date getFloorHours(Calendar calendar) {
      calendar.set(12, 0);
      calendar.set(13, 0);
      calendar.set(14, 0);
      return calendar.getTime();
   }

   public static Date getFloorDay(Calendar calendar) {
      calendar.set(11, 0);
      calendar.set(12, 0);
      calendar.set(13, 0);
      calendar.set(14, 0);
      return calendar.getTime();
   }

   public static long getTimeInMillis(String timeStr) {
      if (!SecurityUtil.isValid(timeStr)) {
         return -1L;
      } else {
         long timeInMillis = 0L;
         String[] times = timeStr.split(":");

         for (int i = 0; i < times.length; i++) {
            long time = convertTimeStringToMillis(times[i]);
            if (time == -1L) {
               return -1L;
            }

            timeInMillis += time;
         }

         return timeInMillis;
      }
   }

   private static long convertTimeStringToMillis(String timeStr) {
      Util.TIME_UNIT unit = Util.TIME_UNIT.M;
      int val = 0;
      Matcher matcher = SecurityUtil.SINGLE_TIME_PATTERN.matcher(timeStr);
      if (matcher.matches()) {
         val = Integer.parseInt(matcher.group(1));
         TimeUnit tu = TimeUnit.MILLISECONDS;
         switch (matcher.group(2) != null ? Util.TIME_UNIT.valueOf(StringUtil.toUpperCase(matcher.group(2))) : unit) {
            case MS:
               return val;
            case S:
               return tu.convert(val, TimeUnit.SECONDS);
            case M:
               return tu.convert(val, TimeUnit.MINUTES);
            case H:
               return tu.convert(val, TimeUnit.HOURS);
            case D:
               return tu.convert(val, TimeUnit.DAYS);
         }
      }

      return -1L;
   }

   public static long getFloorTimeInMillis(long throttleDuration, Calendar currentCalendar) {
      if (throttleDuration >= Util.TimeUnitInMillis.ONE_DAY.getTime()) {
         return getFloorDay(currentCalendar).getTime();
      } else if (throttleDuration >= Util.TimeUnitInMillis.ONE_HOUR.getTime()) {
         return getFloorHours(currentCalendar).getTime();
      } else {
         return throttleDuration >= Util.TimeUnitInMillis.ONE_MINUTE.getTime()
            ? getFloorMinutes(currentCalendar).getTime()
            : getFloorSeconds(currentCalendar).getTime();
      }
   }

   public static String listJoiner(List<Object> list, String joiner) {
      if (list.size() <= 1) {
         return String.valueOf(list.get(0));
      } else {
         StringBuilder builder = new StringBuilder();

         for (int i = 0; i < list.size() - 1; i++) {
            builder.append(list.get(i));
            builder.append(joiner);
         }

         return builder.append(list.get(list.size() - 1)).toString();
      }
   }

   public static boolean isValidString(String string) {
      return string != null && !"".equals(string);
   }

   public static enum TIME_UNIT {
      D,
      H,
      M,
      S,
      MS;
   }

   public static enum TimeUnitInMillis {
      ONE_SECOND(1000L),
      ONE_MINUTE(60L * ONE_SECOND.getTime()),
      ONE_HOUR(60L * ONE_MINUTE.getTime()),
      ONE_DAY(24L * ONE_HOUR.getTime());

      private long time = -1L;

      private TimeUnitInMillis(long time) {
         this.time = time;
      }

      public long getTime() {
         return this.time;
      }
   }
}
