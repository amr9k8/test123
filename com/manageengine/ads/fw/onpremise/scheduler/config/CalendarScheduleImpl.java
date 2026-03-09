package com.manageengine.ads.fw.onpremise.scheduler.config;

import com.adventnet.persistence.Row;
import com.adventnet.taskengine.util.CalendarRowConfig;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import java.util.Date;
import org.joda.time.DateTime;

public class CalendarScheduleImpl extends BaseScheduleImpl {
   private CalendarScheduleImpl.RepeatFrequency repeatFrequency = null;
   private int dayOfWeek = -1;
   private int dateOfMonth = -1;
   private int monthOfYear = -1;
   private int yearOfDecade = -1;
   private long timeOfDay = 0L;
   private long week = -1L;
   private boolean useDateInReverse = false;

   public CalendarScheduleImpl(String scheduleName, String className) {
      this(scheduleName, className, "No description");
   }

   public CalendarScheduleImpl(String scheduleName, String className, String scheduleDescription) {
      super(scheduleName, className, scheduleDescription);
   }

   @Override
   public Row getConfigRow() throws BaseStatusCode {
      if (this.validate()) {
         Row row = new Row("Calendar");
         row.set("SCHEDULE_ID", this.scheduleRow.get("SCHEDULE_ID"));
         row.set("REPEAT_FREQUENCY", this.getRepeatFrequency().getFrequency());
         row.set("TIME_OF_DAY", this.getTimeOfDay());
         row.set("UNIT_OF_TIME", this.getUnitsOfTime().getCondnString());
         row.set("DAY_OF_WEEK", this.getDayOfWeek());
         row.set("WEEK", this.getWeek());
         row.set("DATE_OF_MONTH", this.getDateOfMonth());
         row.set("MONTH_OF_YEAR", this.getMonthOfYear());
         row.set("YEAR_OF_DECADE", this.getYearOfDecade());
         row.set("USE_DATE_IN_REVERSE", this.useDateInReverse());
         return row;
      } else {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   public void setRepeatFrequency(CalendarScheduleImpl.RepeatFrequency frequency) {
      this.repeatFrequency = frequency;
   }

   public CalendarScheduleImpl.RepeatFrequency getRepeatFrequency() {
      return this.repeatFrequency;
   }

   public long getTimeOfDay() {
      return this.timeOfDay;
   }

   public void setTimeOfDay(long timeOfDay) {
      this.timeOfDay = timeOfDay;
   }

   public int getDayOfWeek() {
      return this.dayOfWeek;
   }

   public void setDayOfWeek(int dayOfWeek) {
      this.dayOfWeek = dayOfWeek;
   }

   public Long getWeek() {
      return this.week;
   }

   public void setWeek(long week) {
      this.week = week;
   }

   public int getDateOfMonth() {
      return this.dateOfMonth;
   }

   public void setDateOfMonth(int dateOfMonth) {
      if (dateOfMonth >= 29) {
         dateOfMonth = 31 - dateOfMonth;
         this.setUseDateInReverse(true);
      } else {
         this.setUseDateInReverse(false);
      }

      this.dateOfMonth = dateOfMonth;
   }

   public int getMonthOfYear() {
      return this.monthOfYear;
   }

   public void setMonthOfYear(int monthOfYear) {
      this.monthOfYear = monthOfYear;
   }

   public int getYearOfDecade() {
      return this.yearOfDecade;
   }

   public void setYearOfDecade(int yearOfDecade) {
      this.yearOfDecade = yearOfDecade;
   }

   public boolean useDateInReverse() {
      return this.useDateInReverse;
   }

   public void setUseDateInReverse(boolean useDateInReverse) {
      this.useDateInReverse = useDateInReverse;
   }

   @Override
   public Date getInitialScheduleTime() {
      Date currentDate = new Date();
      if (!this.validate()) {
         return currentDate;
      } else {
         Long currentMillis = System.currentTimeMillis();
         DateTime date = new DateTime(currentDate);
         switch (this.getUnitsOfTime()) {
            case HOURS:
               date = date.withMillisOfDay(new Long(this.getTimeOfDay()).intValue() * 3600000);
               break;
            case MINUTES:
               date = date.withMillisOfDay(new Long(this.getTimeOfDay()).intValue() * 60000);
               break;
            case SECONDS:
               date = date.withMillisOfDay(new Long(this.getTimeOfDay()).intValue() * 1000);
         }

         if (this.getDayOfWeek() > 0) {
            if (this.getDayOfWeek() == 1) {
               date = date.withDayOfWeek(7);
            } else if (this.getDayOfWeek() < 8) {
               date = date.withDayOfWeek(this.getDayOfWeek() - 1);
            } else {
               int[] daysOfWeekArray = CalendarRowConfig.decodeDaysOfWeekMask(this.getDayOfWeek());
               int currentDayOfWeek = date.getDayOfWeek();
               if (currentDayOfWeek == 1) {
                  currentDayOfWeek = 7;
               } else {
                  currentDayOfWeek--;
               }

               int i;
               for (i = 0; i < daysOfWeekArray.length; i++) {
                  if (currentDayOfWeek <= daysOfWeekArray[i]) {
                     DateTime datecheck = null;
                     if (daysOfWeekArray[i] + 1 == 8) {
                        datecheck = date.withDayOfWeek(1);
                     } else {
                        datecheck = date.withDayOfWeek(daysOfWeekArray[i] + 1);
                     }

                     if (datecheck.getMillis() >= currentMillis) {
                        date = date.withDayOfWeek(datecheck.getDayOfWeek());
                        break;
                     }
                  }
               }

               if (i == daysOfWeekArray.length) {
                  if (daysOfWeekArray[0] + 1 == 8) {
                     date = date.withDayOfWeek(1);
                  } else {
                     date = date.withDayOfWeek(daysOfWeekArray[0]);
                  }
               }
            }

            if (date.getMillis() < currentMillis) {
               date = date.plusWeeks(1);
            }
         }

         if (this.getWeek() > -1L) {
            date = date.withWeekyear(this.getWeek().intValue());
         }

         if (this.getDateOfMonth() > -1) {
            if (this.useDateInReverse()) {
               date = date.withDayOfMonth(date.getChronology().dayOfMonth().getMaximumValue(date.getMillis()) - (this.getDateOfMonth() - 1));
            } else {
               date = date.withDayOfMonth(this.getDateOfMonth());
            }

            if (date.getMillis() < currentMillis) {
               date = date.plusMonths(1);
            }
         }

         if (this.getMonthOfYear() > -1) {
            date = date.withMonthOfYear(this.getMonthOfYear());
            if (date.getMillis() < currentMillis) {
               date = date.plusYears(1);
            }
         }

         return date.toDate();
      }
   }

   private boolean validate() {
      return this.getRepeatFrequency() != null && this.getUnitsOfTime() != null;
   }

   public static enum RepeatFrequency {
      DAILY("DAILY"),
      WEEKLY("WEEKLY"),
      MONTHLY("MONTHLY");

      String frequency = null;

      private RepeatFrequency(String type) {
         this.frequency = type;
      }

      public String getFrequency() {
         return this.frequency;
      }
   }
}
