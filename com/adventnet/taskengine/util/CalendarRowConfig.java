package com.adventnet.taskengine.util;

import com.adventnet.persistence.Row;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;
import java.util.logging.Logger;

public class CalendarRowConfig {
   private CalendarRowConfig.ScheduleType schType;
   private TimeZone timeZone = TimeZone.getDefault();
   private int firstDayOfWeek = -1;
   private CalendarRowConfig.Time1 executionTime = null;
   private int skipFrequency = 0;
   private int[] daysOfWeek = null;
   private int[] weeksOfMonth = null;
   private int[] weeksOfYear = null;
   private int[] dates = null;
   private boolean useDatesInReverseOrder = false;
   private int[] months = null;
   private Timestamp endDate = null;
   private Timestamp startDate = null;
   private int reviseTime = 0;
   private static Logger out = Logger.getLogger(CalendarRowConfig.class.getName());
   private static String[] days_str = new String[]{"-", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
   private static String[] months_str = new String[]{"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};
   private static final int[] BIT_MASK = new int[]{
      0,
      1,
      2,
      4,
      8,
      16,
      32,
      64,
      128,
      256,
      512,
      1024,
      2048,
      4096,
      8192,
      16384,
      32768,
      65536,
      131072,
      262144,
      524288,
      1048576,
      2097152,
      4194304,
      8388608,
      16777216,
      33554432,
      67108864,
      134217728,
      268435456,
      536870912,
      1073741824,
      Integer.MIN_VALUE
   };
   private static final long[] BIT_MASK1 = new long[]{
      2147483648L,
      4294967296L,
      8589934592L,
      17179869184L,
      34359738368L,
      68719476736L,
      137438953472L,
      274877906944L,
      549755813888L,
      1099511627776L,
      2199023255552L,
      4398046511104L,
      8796093022208L,
      17592186044416L,
      35184372088832L,
      70368744177664L,
      140737488355328L,
      281474976710656L,
      562949953421312L,
      1125899906842624L,
      2251799813685248L,
      4503599627370496L,
      9007199254740992L,
      18014398509481984L,
      36028797018963968L,
      72057594037927936L,
      144115188075855872L,
      288230376151711744L,
      576460752303423488L,
      1152921504606846976L,
      2305843009213693952L,
      4611686018427387904L,
      Long.MIN_VALUE
   };

   public CalendarRowConfig() {
   }

   public CalendarRowConfig(Row calRow) {
      String schTypeValue = (String)calRow.get(2);
      this.schType = schTypeValue != null ? CalendarRowConfig.ScheduleType.valueOf(schTypeValue.toUpperCase()) : CalendarRowConfig.ScheduleType.NONE;
      int skipFrequencyValue = (Integer)calRow.get(11);
      if (skipFrequencyValue > 0) {
         this.skipFrequency = skipFrequencyValue;
      }

      String timeZoneId = (String)calRow.get(10);
      if (timeZoneId != null) {
         this.timeZone = TimeZone.getTimeZone(timeZoneId);
      }

      Integer firstDayOfWeekValue = (Integer)calRow.get(13);
      if (firstDayOfWeekValue != null) {
         this.firstDayOfWeek = firstDayOfWeekValue;
      }

      Long timeOfDay = (Long)calRow.get(3);
      if (timeOfDay == null) {
         throw new IllegalArgumentException("Mandatory Column 'TIME_OF_DAY' not set in this Calendar Row[" + calRow + "]");
      } else {
         String unitOfTime = (String)calRow.get(4);
         this.executionTime = new CalendarRowConfig.Time1(timeOfDay.intValue(), unitOfTime != null ? unitOfTime : "Seconds");
         if (calRow.get(15) != null) {
            this.startDate = Timestamp.valueOf(calRow.get(15).toString());
         }

         if (this.schType != CalendarRowConfig.ScheduleType.NONE
            && this.schType != CalendarRowConfig.ScheduleType.DAILY
            && this.schType != CalendarRowConfig.ScheduleType.WEEKLY) {
            if (this.schType == CalendarRowConfig.ScheduleType.MONTHLY) {
               if (this.startDate == null) {
                  int month = (Integer)calRow.get(8);
                  int year = (Integer)calRow.get(9);
                  if (month != -1 && year != -1) {
                     this.setStartDateTimeStamp(1, month, year);
                  }
               }

               this.daysOfWeek = decodeDaysOfWeekMask((Integer)calRow.get(5));
               this.weeksOfMonth = decodeWeeksOfMonthMask(((Long)calRow.get(6)).intValue());
               this.dates = decodeDatesMask((Integer)calRow.get(7));
               this.useDatesInReverseOrder = (Boolean)calRow.get(12);
            } else if (this.schType == CalendarRowConfig.ScheduleType.YEARLY) {
               if (this.startDate == null) {
                  int year = (Integer)calRow.get(9);
                  if (year != -1) {
                     this.setStartDateTimeStamp(1, 0, year);
                  }
               }

               this.months = decodeMonthsMask((Integer)calRow.get(8));
               this.dates = decodeDatesMask((Integer)calRow.get(7));
               this.useDatesInReverseOrder = (Boolean)calRow.get(12);
               this.daysOfWeek = decodeDaysOfWeekMask((Integer)calRow.get(5));
               if (this.months != null) {
                  this.weeksOfMonth = decodeWeeksOfMonthMask(((Long)calRow.get(6)).intValue());
               } else {
                  this.weeksOfYear = decodeWeeksOfYearMask((Long)calRow.get(6));
               }
            }
         } else {
            if (this.schType == CalendarRowConfig.ScheduleType.WEEKLY) {
               this.daysOfWeek = decodeDaysOfWeekMask((Integer)calRow.get(5));
            }

            if (this.startDate == null) {
               int date = (Integer)calRow.get(7);
               int month = (Integer)calRow.get(8);
               int year = (Integer)calRow.get(9);
               if (date != -1 && month != -1 && year != -1) {
                  this.setStartDateTimeStamp(date, month, year);
               }
            }
         }

         if (calRow.get(14) != null) {
            this.endDate = Timestamp.valueOf(calRow.get(14).toString());
         }

         int reviseTime = (Integer)calRow.get(16);
         if (reviseTime != 0) {
            this.reviseTime = reviseTime;
         }
      }
   }

   public Row toCalendarRow() {
      if (this.executionTime == null) {
         throw new IllegalStateException("The field 'ExecutionTime' is NOT yet set");
      } else if (this.schType == null) {
         throw new IllegalStateException("The field 'ScheduleType' is NOT yet set");
      } else {
         Row calRow = new Row("Calendar");
         calRow.set(2, this.schType.name());
         calRow.set(10, this.timeZone.getID());
         if (this.firstDayOfWeek != -1) {
            calRow.set(13, this.firstDayOfWeek);
         }

         calRow.set(11, this.skipFrequency);
         if (this.executionTime.minutes == 0 && this.executionTime.seconds == 0) {
            calRow.set(4, "Hours");
            calRow.set(3, new Long(this.executionTime.hours));
         } else if (this.executionTime.seconds == 0) {
            calRow.set(4, "Minutes");
            calRow.set(3, new Long(this.executionTime.hours * 60 + this.executionTime.minutes));
         } else {
            calRow.set(4, "Seconds");
            calRow.set(3, new Long(this.executionTime.hours * 3600 + this.executionTime.minutes * 60 + this.executionTime.seconds));
         }

         if (this.schType == CalendarRowConfig.ScheduleType.WEEKLY) {
            calRow.set("DAY_OF_WEEK", encodeDaysOfWeek(this.daysOfWeek));
         } else if (this.schType == CalendarRowConfig.ScheduleType.MONTHLY) {
            calRow.set(5, encodeDaysOfWeek(this.daysOfWeek));
            calRow.set(6, new Long(encodeWeeksOfMonth(this.weeksOfMonth)));
            calRow.set(7, encodeDates(this.dates));
            calRow.set(12, this.useDatesInReverseOrder);
         } else if (this.schType == CalendarRowConfig.ScheduleType.YEARLY) {
            if (this.weeksOfMonth != null && this.weeksOfYear != null) {
               throw new IllegalStateException("Both weeksOfMonth and weeksOfYear Field are Set.");
            }

            calRow.set(8, encodeMonths(this.months));
            calRow.set(7, encodeDates(this.dates));
            calRow.set(12, this.useDatesInReverseOrder);
            if (this.months != null) {
               calRow.set(6, new Long(encodeWeeksOfMonth(this.weeksOfMonth)));
            } else {
               calRow.set(6, encodeWeeksOfYear(this.weeksOfYear));
            }

            calRow.set(5, encodeDaysOfWeek(this.daysOfWeek));
         }

         if (this.startDate != null) {
            calRow.set(15, this.startDate);
         }

         if (this.endDate != null) {
            long endDateValue = this.endDate.getTime();
            out.warning("This Schedule will never execute because Current Time is greater than EndDate.");
            if (this.startDate != null && endDateValue < this.startDate.getTime()) {
               throw new IllegalArgumentException("EndDate should be greater than StartDate, else this Schedule will never execute");
            }

            calRow.set(14, this.endDate);
         }

         if (this.reviseTime != 0) {
            calRow.set(16, this.reviseTime);
         }

         return calRow;
      }
   }

   public Calendar createCalendarObj() {
      Calendar cal = Calendar.getInstance(this.timeZone);
      if (this.firstDayOfWeek != -1) {
         cal.setFirstDayOfWeek(this.firstDayOfWeek);
      }

      return cal;
   }

   public Calendar createCalendarObjForStartDate() {
      if (this.startDate == null) {
         return null;
      } else {
         Calendar cal = this.createCalendarObj();
         cal.setTimeInMillis(this.startDate.getTime());
         cal.getTimeInMillis();
         return cal;
      }
   }

   public CalendarRowConfig.ScheduleType getScheduleType() {
      return this.schType;
   }

   public TimeZone getTimeZone() {
      return this.timeZone;
   }

   public int getFirstDayOfWeekValue() {
      return this.firstDayOfWeek;
   }

   public int getSkipFrequency() {
      return this.skipFrequency;
   }

   @Deprecated
   public CalendarRowConfig.Date1 getStartDate() {
      if (this.startDate == null) {
         return null;
      } else {
         Calendar cal = Calendar.getInstance();
         cal.setTimeInMillis(this.startDate.getTime());
         return new CalendarRowConfig.Date1(cal.get(5), cal.get(2), cal.get(1));
      }
   }

   public Timestamp getStartDateTimestamp() {
      return this.startDate;
   }

   public void setReviseTime(int reviseTime) {
      if (reviseTime >= -14400 && reviseTime <= 14400) {
         this.reviseTime = reviseTime;
      } else {
         throw new IllegalArgumentException("Max Allowed Revise Time is 10days before or after the base schedule time");
      }
   }

   public int getReviseTime() {
      return this.reviseTime;
   }

   public Timestamp getEndDate() {
      return this.endDate;
   }

   public CalendarRowConfig.Time1 getExecutionTime() {
      return this.executionTime;
   }

   public int[] getDaysOfWeek() {
      return this.daysOfWeek;
   }

   public int[] getWeeksOfMonth() {
      return this.weeksOfMonth;
   }

   public int[] getWeeksOfYear() {
      return this.weeksOfYear;
   }

   public int[] getDates() {
      return this.dates;
   }

   public boolean isDatesInReverseOrder() {
      return this.useDatesInReverseOrder;
   }

   public int[] getMonths() {
      return this.months;
   }

   public void setTimeZone(String timeZoneId) {
      this.timeZone = TimeZone.getTimeZone(timeZoneId);
   }

   public void setFirstDayOfWeek(int firstDayOfWeek) {
      validateDayOfWeek(firstDayOfWeek);
      this.firstDayOfWeek = firstDayOfWeek;
      if (this.daysOfWeek != null && firstDayOfWeek > 1) {
         this.daysOfWeek = rotateDaysArr(this.daysOfWeek, firstDayOfWeek);
      }
   }

   public static int[] rotateDaysArr(int[] daysArr, int startDay) {
      if (daysArr.length != 1 && startDay != 1) {
         int pos = Arrays.binarySearch(daysArr, startDay);
         if (pos < 0) {
            pos = -pos - 1;
         }

         if (pos != 0 && pos != daysArr.length) {
            int[] toRet = new int[daysArr.length];
            int i = 0;

            for (int j = pos; i < toRet.length; i++) {
               toRet[i] = daysArr[j++];
               if (j == daysArr.length) {
                  j = 0;
               }
            }

            return toRet;
         } else {
            return daysArr;
         }
      } else {
         return daysArr;
      }
   }

   public void setScheduleType(CalendarRowConfig.ScheduleType scheduleType) {
      this.schType = scheduleType;
   }

   public void setScheduleType(String scheduleType) {
      this.schType = CalendarRowConfig.ScheduleType.valueOf(scheduleType.toUpperCase());
   }

   public void setSkipFrequency(int skipFrequency) {
      if (skipFrequency < 0) {
         throw new IllegalArgumentException("Skip-Frequency value should be greater than 0");
      } else {
         this.skipFrequency = skipFrequency;
      }
   }

   public void setExecutionTime(int hours, int mins, int seconds) {
      this.executionTime = new CalendarRowConfig.Time1(hours, mins, seconds);
   }

   @Deprecated
   public void setStartDate(int date, int month, int year) {
      if (this.schType != CalendarRowConfig.ScheduleType.MONTHLY && this.schType != CalendarRowConfig.ScheduleType.YEARLY) {
         if (month == -1 || year == -1) {
            Calendar curr = Calendar.getInstance(this.timeZone);
            month = month == -1 ? curr.get(2) : month;
            year = year == -1 ? curr.get(1) : year;
         }

         this.setStartDateTimeStamp(date, month, year);
      } else {
         throw new UnsupportedOperationException(
            "This method is NOT supported for schedule type [" + this.schType + "].Use the other appropriate setStartDate*() method."
         );
      }
   }

   private void setStartDateTimeStamp(int date, int month, int year) {
      validateDate(date);
      validateMonth(month);
      Calendar cal = Calendar.getInstance();
      cal.set(year, month, date, 0, 0, 0);
      this.startDate = new Timestamp(cal.getTimeInMillis());
   }

   @Deprecated
   public void setStartDateForMonthlySchedule(int month, int year) {
      if (this.schType != CalendarRowConfig.ScheduleType.MONTHLY) {
         throw new UnsupportedOperationException("This method not supported for schedule type [" + this.schType + "]");
      } else {
         if (year == -1) {
            Calendar curr = Calendar.getInstance(this.timeZone);
            year = year == -1 ? curr.get(1) : year;
         }

         this.setStartDateTimeStamp(1, month, year);
      }
   }

   @Deprecated
   public void setStartDateForYearlySchedule(int year) {
      if (this.schType != CalendarRowConfig.ScheduleType.YEARLY) {
         throw new UnsupportedOperationException("This method not supported for schedule type [" + this.schType + "]");
      } else {
         this.setStartDateTimeStamp(1, 0, year);
      }
   }

   public void setEndDate(Timestamp endDateValue) {
      this.endDate = endDateValue;
   }

   public void setStartDate(Timestamp startDateValue) {
      this.startDate = startDateValue;
   }

   public void setDaysOfWeek(int... daysOfWeek) {
      for (int dayOfWeek : daysOfWeek) {
         validateDayOfWeek(dayOfWeek);
      }

      this.daysOfWeek = daysOfWeek;
      Arrays.sort(this.daysOfWeek);
      if (this.firstDayOfWeek > 1) {
         this.daysOfWeek = rotateDaysArr(this.daysOfWeek, this.firstDayOfWeek);
      }
   }

   public void setWeeksOfMonth(int... weeksOfMonth) {
      for (int weekOfMonth : weeksOfMonth) {
         validateWeekOfMonth(weekOfMonth);
      }

      this.weeksOfMonth = weeksOfMonth;
      Arrays.sort(this.weeksOfMonth);
   }

   public void setWeeksOfYear(int... weeksOfYear) {
      for (int weekOfYear : weeksOfYear) {
         validateWeekOfYear(weekOfYear);
      }

      this.weeksOfYear = weeksOfYear;
      Arrays.sort(this.weeksOfYear);
   }

   public void setDates(int... dates) {
      for (int date : dates) {
         validateDate(date);
      }

      this.dates = dates;
      Arrays.sort(dates);
   }

   public void useDatesInReverseOrder() {
      this.useDatesInReverseOrder = true;
   }

   public void setMonths(int... months) {
      for (int month : months) {
         validateMonth(month);
      }

      this.months = months;
      Arrays.sort(months);
   }

   @Override
   public String toString() {
      StringBuilder buff = new StringBuilder();
      buff.append("\nschedule-type  : " + this.schType.name());
      buff.append("\ntime-zone      : " + this.timeZone.getDisplayName());
      if (this.skipFrequency > 0) {
         buff.append("\nskip-frequency : " + this.skipFrequency);
      }

      if (this.startDate != null) {
         buff.append("\nstart-date     : " + this.startDate);
      }

      if (this.executionTime != null) {
         buff.append("\nexecution-time : " + this.executionTime);
      }

      if (this.months != null) {
         buff.append("\nmonths         : " + this.monthsAsString());
      }

      if (this.dates != null) {
         buff.append(this.useDatesInReverseOrder ? "\nreverse-dates  : " : "\ndates          : ").append(Arrays.toString(this.dates));
      }

      if (this.weeksOfMonth != null) {
         buff.append("\nweeks-of-month : " + Arrays.toString(this.weeksOfMonth));
      }

      if (this.weeksOfYear != null) {
         buff.append("\nweeks-of-year  : " + Arrays.toString(this.weeksOfYear));
      }

      if (this.daysOfWeek != null) {
         buff.append("\ndays-of-week   : " + this.daysAsString());
      }

      return buff.toString();
   }

   private String daysAsString() {
      StringBuilder sb = new StringBuilder(days_str[this.daysOfWeek[0]]);

      for (int i = 1; i < this.daysOfWeek.length; i++) {
         sb.append(',' + days_str[this.daysOfWeek[i]]);
      }

      return sb.toString();
   }

   private String monthsAsString() {
      StringBuilder sb = new StringBuilder(months_str[this.months[0]]);

      for (int i = 1; i < this.months.length; i++) {
         sb.append(',' + months_str[this.months[i]]);
      }

      return sb.toString();
   }

   private static void validateHour(int hour) {
      if (hour < 0 || hour > 23) {
         throw new IllegalArgumentException("InCorrect 'Hour' value [" + hour + "]. Value  should be in the range [0-23]");
      }
   }

   private static void validateMinute(int minute) {
      if (minute < 0 || minute > 59) {
         throw new IllegalArgumentException("InCorrect 'Minute' value [" + minute + "]. Value  should be in the range [0-59]");
      }
   }

   private static void validateSecond(int second) {
      if (second < 0 || second > 59) {
         throw new IllegalArgumentException("InCorrect 'Seconds' value [" + second + "]. Value  should be in the range [0-59]");
      }
   }

   private static void validateDate(int date) {
      if (date < 1 || date > 31) {
         throw new IllegalArgumentException("InCorrect 'Date' value [" + date + "]. Value  should be in the range [1-31]");
      }
   }

   private static void validateMonth(int month) {
      if (month < 0 || month > 11) {
         throw new IllegalArgumentException("InCorrect 'Month' value [" + month + "]. Value  should be in the range [0-11]");
      }
   }

   private static void validateDayOfWeek(int dayOfWeek) {
      if (dayOfWeek < 1 || dayOfWeek > 7) {
         throw new IllegalArgumentException("InCorrect 'Day_Of_Week' value [" + dayOfWeek + "]. Value should be in the range [1-7]");
      }
   }

   private static void validateWeekOfMonth(int weekOfMonth) {
      if (weekOfMonth < 1 || weekOfMonth > 5) {
         throw new IllegalArgumentException("InCorrect 'Week_of_Month' value [" + weekOfMonth + "]. Value should be in the range [1-5]");
      }
   }

   private static void validateWeekOfYear(int weekOfYear) {
      if (weekOfYear < 1 || weekOfYear > 53) {
         throw new IllegalArgumentException("InCorrect 'Week_of_Year' value [" + weekOfYear + "]. Value should be in the range [1-53]");
      }
   }

   private static boolean isBitSet(int value, int bitIndex) {
      return (value & BIT_MASK[bitIndex]) != 0;
   }

   private static boolean isBitSet1(long value, int bitIndex) {
      return bitIndex < 32 ? (value & BIT_MASK[bitIndex]) != 0L : (value & BIT_MASK1[bitIndex - 32]) != 0L;
   }

   public static int encodeDaysOfWeek(int... daysOfWeek) {
      if (daysOfWeek != null && daysOfWeek.length != 0) {
         if (daysOfWeek.length == 1) {
            return daysOfWeek[0];
         } else {
            int result = 0;

            for (int i = 0; i < daysOfWeek.length; i++) {
               result |= BIT_MASK[daysOfWeek[i] + 8];
            }

            return result;
         }
      } else {
         return -1;
      }
   }

   public static int encodeWeeksOfMonth(int... weeksOfMonth) {
      if (weeksOfMonth != null && weeksOfMonth.length != 0) {
         if (weeksOfMonth.length == 1) {
            return weeksOfMonth[0];
         } else {
            int result = 0;

            for (int i = 0; i < weeksOfMonth.length; i++) {
               result |= BIT_MASK[weeksOfMonth[i] + 8];
            }

            return result;
         }
      } else {
         return -1;
      }
   }

   public static long encodeWeeksOfYear(int... weeksOfYear) {
      if (weeksOfYear != null && weeksOfYear.length != 0) {
         if (weeksOfYear.length == 1) {
            return weeksOfYear[0];
         } else {
            long result = 0L;

            for (int i = 0; i < weeksOfYear.length; i++) {
               int bitIndex = weeksOfYear[i] + 8;
               result |= bitIndex < 32 ? BIT_MASK[bitIndex] : BIT_MASK1[bitIndex - 32];
            }

            return result;
         }
      } else {
         return -1L;
      }
   }

   public static int encodeDates(int... dates) {
      if (dates != null && dates.length != 0) {
         if (dates.length == 1) {
            return dates[0];
         } else {
            int result = 0;

            for (int i = 0; i < dates.length; i++) {
               result |= BIT_MASK[dates[i]];
            }

            if (result != Integer.MAX_VALUE) {
               result |= BIT_MASK[32];
            }

            return result;
         }
      } else {
         return -1;
      }
   }

   public static int encodeMonths(int... months) {
      if (months != null && months.length != 0) {
         if (months.length == 1) {
            return months[0];
         } else {
            int result = 0;

            for (int i = 0; i < months.length; i++) {
               result |= BIT_MASK[months[i] + 9];
            }

            return result;
         }
      } else {
         return -1;
      }
   }

   public static int[] decodeDaysOfWeekMask(int daysOfWeekMask) {
      if (daysOfWeekMask != -1 && daysOfWeekMask != 0) {
         if (daysOfWeekMask < 8) {
            return singletonArray(daysOfWeekMask);
         } else {
            List<Integer> daysList = new ArrayList<>();

            for (int i = 1; i < 8; i++) {
               if (isBitSet(daysOfWeekMask, i + 8)) {
                  daysList.add(i);
               }
            }

            return toArray(daysList);
         }
      } else {
         return null;
      }
   }

   public static int[] decodeWeeksOfMonthMask(int weeksOfMonthMask) {
      if (weeksOfMonthMask != -1 && weeksOfMonthMask != 0) {
         if (weeksOfMonthMask < 6) {
            return singletonArray(weeksOfMonthMask);
         } else {
            List<Integer> weeksList = new ArrayList<>();

            for (int i = 1; i < 6; i++) {
               if (isBitSet(weeksOfMonthMask, i + 8)) {
                  weeksList.add(i);
               }
            }

            return toArray(weeksList);
         }
      } else {
         return null;
      }
   }

   public static int[] decodeWeeksOfYearMask(long weeksOfYearMask) {
      if (weeksOfYearMask != -1L && weeksOfYearMask != 0L) {
         if (weeksOfYearMask < 54L) {
            return singletonArray((int)weeksOfYearMask);
         } else {
            List<Integer> weeksList = new ArrayList<>();

            for (int i = 1; i < 54; i++) {
               if (isBitSet1(weeksOfYearMask, i + 8)) {
                  weeksList.add(i);
               }
            }

            return toArray(weeksList);
         }
      } else {
         return null;
      }
   }

   public static int[] decodeDatesMask(int datesMask) {
      if (datesMask != -1 && datesMask != 0) {
         if (datesMask == Integer.MAX_VALUE) {
            datesMask = -1;
         }

         if (isBitSet(datesMask, 32)) {
            List<Integer> datesList = new ArrayList<>();

            for (int i = 1; i < 32; i++) {
               if (isBitSet(datesMask, i)) {
                  datesList.add(i);
               }
            }

            return toArray(datesList);
         } else if (datesMask < 32) {
            return singletonArray(datesMask);
         } else {
            throw new IllegalArgumentException("Incorrect Date value [" + datesMask + "]");
         }
      } else {
         return null;
      }
   }

   public static int[] decodeMonthsMask(int monthsMask) {
      if (monthsMask == -1) {
         return null;
      } else if (monthsMask < 12) {
         return singletonArray(monthsMask);
      } else {
         List<Integer> monthsList = new ArrayList<>();

         for (int i = 0; i < 12; i++) {
            if (isBitSet(monthsMask, i + 9)) {
               monthsList.add(i);
            }
         }

         return toArray(monthsList);
      }
   }

   private static int[] singletonArray(int value) {
      return new int[]{value};
   }

   private static int[] toArray(List<Integer> integerList) {
      int[] toRet = new int[integerList.size()];

      for (int i = 0; i < integerList.size(); i++) {
         toRet[i] = integerList.get(i);
      }

      return toRet;
   }

   private static String twoDigitStr(int val) {
      if (val < 0) {
         return "00";
      } else {
         return val < 10 ? "0" + val : String.valueOf(val);
      }
   }

   public static class Date1 {
      private int date;
      private int month;
      private int year;

      public Date1(int date, int month, int year) {
         CalendarRowConfig.validateDate(date);
         CalendarRowConfig.validateMonth(month);
         this.date = date;
         this.month = month;
         this.year = year;
      }

      public int date() {
         return this.date;
      }

      public int month() {
         return this.month;
      }

      public int year() {
         return this.year;
      }

      @Override
      public String toString() {
         StringBuilder sb = new StringBuilder();
         sb.append(CalendarRowConfig.twoDigitStr(this.date) + "/");
         sb.append(CalendarRowConfig.twoDigitStr(this.month + 1) + "/");
         if (this.year > 0) {
            sb.append(String.valueOf(this.year));
         }

         return sb.toString();
      }
   }

   public static enum ScheduleType {
      NONE,
      DAILY,
      WEEKLY,
      MONTHLY,
      YEARLY;
   }

   public static class Time1 {
      private int hours;
      private int minutes;
      private int seconds;

      public Time1(int value, String unit) {
         if ("Hours".equalsIgnoreCase(unit)) {
            this.hours = value;
         } else if ("Minutes".equalsIgnoreCase(unit)) {
            this.hours = value / 60;
            this.minutes = value % 60;
         } else {
            if (!"Seconds".equalsIgnoreCase(unit)) {
               throw new IllegalArgumentException("The value [" + unit + "] specified for 'unit' is incorrect");
            }

            this.hours = value / 3600;
            int reminder = value % 3600;
            this.minutes = reminder / 60;
            this.seconds = reminder % 60;
         }

         CalendarRowConfig.validateHour(this.hours);
         CalendarRowConfig.validateMinute(this.minutes);
         CalendarRowConfig.validateSecond(this.seconds);
      }

      public Time1(int hours, int minutes, int seconds) {
         CalendarRowConfig.validateHour(hours);
         CalendarRowConfig.validateMinute(minutes);
         CalendarRowConfig.validateSecond(seconds);
         this.hours = hours;
         this.minutes = minutes;
         this.seconds = seconds;
      }

      public int hours() {
         return this.hours;
      }

      public int minutes() {
         return this.minutes;
      }

      public int seconds() {
         return this.seconds;
      }

      @Override
      public String toString() {
         return CalendarRowConfig.twoDigitStr(this.hours)
            + ":"
            + CalendarRowConfig.twoDigitStr(this.minutes)
            + ":"
            + CalendarRowConfig.twoDigitStr(this.seconds);
      }
   }
}
