package com.adventnet.taskengine.util;

import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import java.io.File;
import java.net.URL;
import java.net.URLDecoder;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ScheduleUtil {
   private static String className = ScheduleUtil.class.getName();
   private static Logger out = Logger.getLogger(className);
   private static int intersectionIter = 0;
   private static List<String> allowedRepFreqs = new ArrayList<>();
   private static List<String> allowedUnitTime = new ArrayList<>();
   private static boolean usePrevExec = "true".equalsIgnoreCase(PersistenceInitializer.getConfigurationValue("CalcNextTimeBasedOnPrevExec"));

   public static Long calculateNextScheduleTime(DataObject sch, Long previousExecTime, boolean isReschedule) {
      return calculateNextScheduleTime(sch, previousExecTime, isReschedule, 5);
   }

   public static Long calculateNextScheduleTime(DataObject sch, Long previousExecTime, boolean isReschedule, int taskScheduleType) {
      long retVal = -1L;
      long previousExecutionTime = previousExecTime;

      try {
         if (sch.containsTable("Periodic")) {
            Row perSchRow = sch.getFirstRow("Periodic");
            retVal = calculateNextPeriodicSchedule(perSchRow, previousExecutionTime, isReschedule, taskScheduleType);
         } else if (sch.containsTable("Calendar_Periodicity") && sch.containsTable("Calendar")) {
            Row calRow = sch.getFirstRow("Calendar");
            Row calPeriodicityRow = sch.getFirstRow("Calendar_Periodicity");
            retVal = calculateNextCalendarPeriodicitySchedule(calRow, calPeriodicityRow, previousExecutionTime);
         } else if (sch.containsTable("Calendar") && !sch.containsTable("Calendar_Periodicity")) {
            retVal = calculateNextCalendarSchedule(new CalendarRowConfig(sch.getFirstRow("Calendar")), previousExecutionTime, taskScheduleType, isReschedule);
         } else if (sch.containsTable("Composite")) {
            intersectionIter = 0;
            Row compSchRow = sch.getFirstRow("Composite");
            retVal = calculateNextCompositeSchedule(compSchRow, previousExecutionTime, isReschedule);
         }
      } catch (DataAccessException var10) {
         out.log(Level.FINE, "Exception when Calculating Schedule ", (Throwable)var10);
      }

      return new Long(retVal);
   }

   private static long calculateNextPeriodicSchedule(Row perRow, long previousExecutionTime, boolean isReschedule) {
      return calculateNextPeriodicSchedule(perRow, previousExecutionTime, isReschedule, 5);
   }

   private static long calculateNextPeriodicSchedule(Row perRow, long previousExecutionTime, boolean isReschedule, int taskScheduleType) {
      long startDate = -1L;
      long endDate = -1L;
      long timePeriod = -1L;
      String unitOfTime = null;
      boolean executeNow = false;
      if (perRow != null) {
         if (perRow.get("START_DATE") != null) {
            startDate = ((Timestamp)perRow.get("START_DATE")).getTime();
         }

         if (perRow.get("END_DATE") != null) {
            endDate = ((Timestamp)perRow.get("END_DATE")).getTime();
         }

         timePeriod = (Long)perRow.get("TIME_PERIOD");
         unitOfTime = (String)perRow.get("UNIT_OF_TIME");
         executeNow = (Boolean)perRow.get("EXECUTE_IMMEDIATELY");
      }

      if (!allowedUnitTime.contains(unitOfTime.toUpperCase())) {
         out.log(
            Level.SEVERE,
            "A wrong value has been specified for UNIT_OF_TIME :: [{0}] since the allowed values for this column is {1}, hence stopping the schedule",
            new Object[]{unitOfTime, allowedUnitTime}
         );
         return -1L;
      } else {
         long currTime = Long.valueOf(System.currentTimeMillis());
         if (startDate == -1L) {
            startDate = System.currentTimeMillis();
         }

         if (isReschedule) {
            out.log(Level.FINE, "Within Reschedule");
            if (previousExecutionTime == -1L) {
               previousExecutionTime = startDate;
            }
         } else {
            if (executeNow) {
               return currTime;
            }

            previousExecutionTime = startDate;
            out.log(Level.FINE, "UT:9.Previous exec. time set as current time {0}:", startDate);
         }

         if (taskScheduleType != 6 && previousExecutionTime > System.currentTimeMillis()) {
            return previousExecutionTime;
         } else if (endDate != -1L && currTime > endDate) {
            return -1L;
         } else {
            long currentExecutionTime = 0L;
            long addTime = 0L;
            if (unitOfTime.equalsIgnoreCase("Seconds")) {
               addTime = timePeriod * 1000L;
            } else if (unitOfTime.equalsIgnoreCase("Minutes")) {
               addTime = timePeriod * 60L * 1000L;
            } else if (unitOfTime.equalsIgnoreCase("Hours")) {
               addTime = timePeriod * 60L * 60L * 1000L;
            }

            out.log(Level.FINE, "UT:10.Add Time : {0}", addTime);
            if (addTime > 0L && previousExecutionTime + addTime < currTime) {
               long missedCount = (System.currentTimeMillis() - previousExecutionTime) / addTime;
               out.log(Level.FINE, "Missed Count {0}:", missedCount);
               if (missedCount <= 0L) {
                  previousExecutionTime = System.currentTimeMillis() - previousExecutionTime;
               } else {
                  long addSleepTime = missedCount * addTime;
                  previousExecutionTime += addSleepTime;
               }
            }

            currentExecutionTime = previousExecutionTime + addTime;
            if (endDate != -1L && currentExecutionTime > endDate) {
               return -1L;
            } else {
               out.log(
                  Level.FINE,
                  "The Execution Time in Periodic Schedule is {0}  in millis {1}.   The Previous Execution Time is {2}. The Additional Time is  {3}",
                  new Object[]{new Date(currentExecutionTime), new Long(currentExecutionTime), new Long(previousExecutionTime), new Long(addTime)}
               );
               return currentExecutionTime;
            }
         }
      }
   }

   private static int getAdjustedExecTime(int curTime, int workStart, int workEnd, int period, int timeOfDay) {
      int timeToSet = timeOfDay == 0 ? workStart : timeOfDay;
      if (curTime > workEnd) {
         return -1;
      } else {
         int maxTime = curTime > workStart ? curTime : workStart;

         while (timeToSet <= maxTime) {
            timeToSet += period;
         }

         return timeToSet < workEnd ? timeToSet : -1;
      }
   }

   private static long calculateNextCalendarPeriodicitySchedule(Row calRow, Row calPeriodicityRow, long previousExecTime) {
      Row workingHoursRow = null;

      try {
         workingHoursRow = PersistenceUtil.getWorkingHoursByID((Long)calPeriodicityRow.get(2));
      } catch (Exception var17) {
         throw new RuntimeException(var17);
      }

      int startTime = getTimeOfDayInSecs((Long)workingHoursRow.get(3), (String)workingHoursRow.get(4));
      int endTime = getTimeOfDayInSecs((Long)workingHoursRow.get(5), (String)workingHoursRow.get(6));
      int period = getTimeOfDayInSecs((Long)calPeriodicityRow.get(3), (String)calPeriodicityRow.get(4));
      CalendarRowConfig calRowConf = new CalendarRowConfig(calRow);
      CalendarRowConfig.Time1 tod = calRowConf.getExecutionTime();
      int timeOfDay = tod.hours() * 3600 + tod.minutes() * 60 + tod.seconds();
      if (timeOfDay == 0 || timeOfDay >= startTime && timeOfDay <= endTime) {
         Calendar curr = calRowConf.createCalendarObj();
         curr.setMinimalDaysInFirstWeek(1);
         curr.setFirstDayOfWeek(1);
         Calendar next = calRowConf.createCalendarObj();
         next.setMinimalDaysInFirstWeek(1);
         next.setFirstDayOfWeek(1);
         int curTime = getTimeOfDayInSecs(curr);
         Calendar prev = null;
         int execTime = -1;
         if (previousExecTime <= 0L) {
            calRowConf.setExecutionTime(23, 59, 59);
            next.setTimeInMillis(calculateNextCalendarSchedule(calRowConf, previousExecTime));
         } else {
            next.setTimeInMillis(previousExecTime);
         }

         if (isSameDay(curr, next)) {
            if (previousExecTime > 0L) {
               int prevTime = getTimeOfDayInSecs(next);
               execTime = getAdjustedExecTime(curTime, prevTime, endTime, period, prevTime);
            } else {
               execTime = getAdjustedExecTime(curTime, startTime, endTime, period, timeOfDay);
            }

            if (execTime > 1) {
               setTime(next, new CalendarRowConfig.Time1(execTime, "seconds"));
               return next.getTimeInMillis();
            }
         }

         execTime = timeOfDay == 0 ? startTime : timeOfDay;
         CalendarRowConfig.Time1 t = new CalendarRowConfig.Time1(execTime, "seconds");
         calRowConf.setExecutionTime(t.hours(), t.minutes(), t.seconds());
         next.setTimeInMillis(calculateNextCalendarSchedule(calRowConf, previousExecTime));
         return next.getTimeInMillis();
      } else {
         throw new RuntimeException("Calendar TIME_OF_DAY entry should be within WORKING_HOURS boundary");
      }
   }

   private static long calculateNextCompositeSchedule(Row compRow, long previousExecutionTime, boolean isReschedule) throws DataAccessException {
      try {
         Long scheduleid1 = null;
         Long scheduleid2 = null;
         String operator = null;
         scheduleid1 = (Long)compRow.get("SUB_SCHEDULE_ID1");
         scheduleid2 = (Long)compRow.get("SUB_SCHEDULE_ID2");
         operator = (String)compRow.get("OPERATOR");
         long scheduleTime1 = -1L;
         long scheduleTime2 = -1L;
         DataObject sch1 = null;
         DataObject sch2 = null;

         try {
            sch1 = PersistenceUtil.getSchedule(scheduleid1);
            sch2 = PersistenceUtil.getSchedule(scheduleid2);
         } catch (DataAccessException var25) {
            return -1L;
         }

         Row schedule1 = null;
         Row schedule2 = null;
         schedule1 = sch1.getFirstRow("Schedule");
         schedule2 = sch2.getFirstRow("Schedule");
         List<String> per = new ArrayList<>();
         per.add("Periodic");
         List<String> cal = new ArrayList<>();
         cal.add("Calendar");
         List<String> comp = new ArrayList<>();
         comp.add("Composite");
         DataObject subPeriodicSchedule1 = PersistenceUtil.getCachedPersistence().get(per, schedule1);
         if (subPeriodicSchedule1 != null && subPeriodicSchedule1.containsTable("Periodic")) {
            Row subPeriodicSchedule1Row = subPeriodicSchedule1.getFirstRow("Periodic");
            scheduleTime1 = calculateNextPeriodicSchedule(subPeriodicSchedule1Row, previousExecutionTime, isReschedule);
         }

         DataObject subCalendarSchedule1 = PersistenceUtil.getCachedPersistence().get(cal, schedule1);
         if (subCalendarSchedule1 != null && subCalendarSchedule1.containsTable("Calendar")) {
            out.log(Level.FINE, "The Calendar Schedule 1 is {0}", subCalendarSchedule1);
            Row calRow = subCalendarSchedule1.getFirstRow("Calendar");
            CalendarRowConfig calRowConf = new CalendarRowConfig(calRow);
            if (calRowConf.getSkipFrequency() > 0) {
               calRowConf.setSkipFrequency(0);
               out.log(
                  Level.WARNING,
                  "SkipFrequency reset to 0. SkipFrequency NOT supported for Calendar Schedule [{0}] - which is part of a Composite schedule.",
                  calRow.get(1)
               );
            }

            scheduleTime1 = calculateNextCalendarSchedule(calRowConf, previousExecutionTime);
            out.log(Level.FINE, "The Calendar Schedule 1 time is {0}", new Date(scheduleTime1));
         }

         DataObject subCompositeSchedule1 = PersistenceUtil.getCachedPersistence().get(comp, schedule1);
         if (subCompositeSchedule1 != null && subCompositeSchedule1.containsTable("Composite")) {
            Row subCompositeSchedule1Row = subCompositeSchedule1.getFirstRow("Composite");
            scheduleTime1 = calculateNextCompositeSchedule(subCompositeSchedule1Row, previousExecutionTime, isReschedule);
         }

         DataObject subPeriodicSchedule2 = PersistenceUtil.getCachedPersistence().get(per, schedule2);
         if (subPeriodicSchedule2 != null && subPeriodicSchedule2.containsTable("Periodic")) {
            Row subPeriodicSchedule2Row = subPeriodicSchedule2.getFirstRow("Periodic");
            scheduleTime2 = calculateNextPeriodicSchedule(subPeriodicSchedule2Row, previousExecutionTime, isReschedule);
         }

         DataObject subCalendarSchedule2 = PersistenceUtil.getCachedPersistence().get(cal, schedule2);
         if (subCalendarSchedule2 != null && subCalendarSchedule2.containsTable("Calendar")) {
            out.log(Level.FINE, "The Calendar Schedule 2 is {0}", subCalendarSchedule2);
            Row calRow = subCalendarSchedule2.getFirstRow("Calendar");
            CalendarRowConfig calRowConf = new CalendarRowConfig(calRow);
            if (calRowConf.getSkipFrequency() > 0) {
               calRowConf.setSkipFrequency(0);
               out.log(
                  Level.WARNING,
                  "SkipFrequency reset to 0. SkipFrequency NOT supported for Calendar Schedule [{0}] - which is part of a Composite schedule.",
                  calRow.get(1)
               );
            }

            scheduleTime2 = calculateNextCalendarSchedule(calRowConf, previousExecutionTime);
            out.log(Level.FINE, "The Calendar Schedule 2 time is {0}", new Date(scheduleTime2));
         }

         DataObject subCompositeSchedule2 = PersistenceUtil.getCachedPersistence().get(comp, schedule2);
         if (subCompositeSchedule2 != null && subCompositeSchedule2.containsTable("Composite")) {
            Row subCompositeSchedule2Row = subCompositeSchedule2.getFirstRow("Composite");
            scheduleTime2 = calculateNextCompositeSchedule(subCompositeSchedule2Row, previousExecutionTime, isReschedule);
         }

         out.log(
            Level.FINE,
            "The Composite Schedule values are {0}   {1}   {2}",
            new Object[]{new Date(scheduleTime1), new Date(scheduleTime2), new Date(System.currentTimeMillis())}
         );
         if (operator.equalsIgnoreCase("Union")) {
            if (scheduleTime1 < scheduleTime2) {
               if (scheduleTime1 < System.currentTimeMillis()) {
                  return scheduleTime2 < System.currentTimeMillis() ? -1L : scheduleTime2;
               } else {
                  return scheduleTime1 > System.currentTimeMillis() ? scheduleTime1 : -1L;
               }
            } else {
               return scheduleTime2 > System.currentTimeMillis() ? scheduleTime2 : -1L;
            }
         } else if (operator.equalsIgnoreCase("Difference")) {
            out.log(
               Level.FINE,
               "The Composite Schedule values for Difference are {0}   {1}   {2}",
               new Object[]{new Date(scheduleTime1), new Date(scheduleTime2), new Date(System.currentTimeMillis())}
            );
            if (scheduleTime2 > System.currentTimeMillis() && scheduleTime1 / 1000L == scheduleTime2 / 1000L) {
               return calculateNextCompositeSchedule(compRow, scheduleTime1, isReschedule);
            } else {
               return scheduleTime1 > System.currentTimeMillis() ? scheduleTime1 : -1L;
            }
         } else if (operator.equalsIgnoreCase("Intersection")) {
            out.log(
               Level.FINE,
               "The Composite Schedule values for Intersection are {0}   {1}   {2}",
               new Object[]{new Date(scheduleTime1), new Date(scheduleTime2), new Date(System.currentTimeMillis())}
            );
            if (intersectionIter > 100) {
               throw new DataAccessException("schedules doesn't get intersected in 100 iterations");
            } else if (scheduleTime1 / 1000L == scheduleTime2 / 1000L) {
               return scheduleTime1;
            } else if (scheduleTime1 > scheduleTime2) {
               intersectionIter++;
               return calculateNextCompositeSchedule(compRow, scheduleTime2, isReschedule);
            } else if (scheduleTime2 > scheduleTime1) {
               intersectionIter++;
               return calculateNextCompositeSchedule(compRow, scheduleTime1, isReschedule);
            } else {
               return -1L;
            }
         } else {
            return -1L;
         }
      } catch (DataAccessException var26) {
         out.log(Level.FINE, "", (Throwable)var26);
         return -1L;
      }
   }

   public static long calculateNextCalendarSchedule(CalendarRowConfig calRowConf, long previousExecTime) {
      return calculateNextCalendarSchedule(calRowConf, previousExecTime, 5, true);
   }

   private static long calculateNextCalendarSchedule(CalendarRowConfig calRowConf, long previousExecTime, int taskScheduleType, boolean isReschedule) {
      out.log(
         Level.FINE,
         "Entered calculateNextCalendarSchedule :: CalendarRowConfig :: [{0}], previousExecTime :: [{1}]",
         new Object[]{calRowConf, new Date(previousExecTime)}
      );
      if (calRowConf.getReviseTime() <= 14400 && calRowConf.getReviseTime() >= -14400) {
         Calendar prev = null;
         if (previousExecTime != -1L) {
            prev = calRowConf.createCalendarObj();
            prev.setMinimalDaysInFirstWeek(1);
            prev.setFirstDayOfWeek(1);
            prev.setTimeInMillis(previousExecTime);
         }

         Calendar curr = calRowConf.createCalendarObj();
         curr.setMinimalDaysInFirstWeek(1);
         curr.setFirstDayOfWeek(1);
         Calendar next = null;
         if (calRowConf.getScheduleType() == CalendarRowConfig.ScheduleType.NONE) {
            next = prev == null ? findNextScheduleForNone(curr, calRowConf) : null;
         } else {
            if (taskScheduleType == 6 && previousExecTime > System.currentTimeMillis()) {
               curr.setTimeInMillis(previousExecTime);
            }

            next = findNextCalendarScheduleInternal(curr, prev, calRowConf.getExecutionTime(), calRowConf, isReschedule);
            if (calRowConf.getEndDate() != null) {
               long endDateValue = calRowConf.getEndDate().getTime();
               if (next.getTimeInMillis() > endDateValue) {
                  return -1L;
               }
            }
         }

         return next != null ? next.getTimeInMillis() : -1L;
      } else {
         out.log(Level.SEVERE, "Max allowed revise time is 10days. So, this schedule will not work");
         return -1L;
      }
   }

   public static Calendar findNextScheduleForNone(Calendar curr, CalendarRowConfig calRowConf) {
      out.log(Level.FINE, "findNextScheduleForNone :: curr :: [{0}] calRowConf :: [{1}]", new Object[]{curr, calRowConf});
      Calendar start = calRowConf.createCalendarObjForStartDate();
      Calendar next = start != null ? start : (Calendar)curr.clone();
      next.setMinimalDaysInFirstWeek(1);
      next.setFirstDayOfWeek(1);
      out.log(Level.FINE, "findNextScheduleForNone :: start :: [{0}] next :: [{1}]", new Object[]{start, next});
      setTime(next, calRowConf.getExecutionTime());
      if (calRowConf.getReviseTime() != 0) {
         next.add(12, calRowConf.getReviseTime());
      }

      return next.after(curr) ? next : null;
   }

   public static Calendar findNextCalendarScheduleInternal(Calendar curr, Calendar prev, CalendarRowConfig.Time1 execTime, CalendarRowConfig calRowConf) {
      return findNextCalendarScheduleInternal(curr, prev, execTime, calRowConf, true);
   }

   public static Calendar findNextCalendarScheduleInternal(
      Calendar curr, Calendar prev, CalendarRowConfig.Time1 execTime, CalendarRowConfig calRowConf, boolean isReschedule
   ) {
      if (execTime == null) {
         throw new IllegalArgumentException("Execution Time not set for Calendar Schedule {" + calRowConf + "}");
      } else {
         if (prev == null) {
            Calendar start = calRowConf.createCalendarObjForStartDate();
            if (start != null && start.after(curr)) {
               start.setMinimalDaysInFirstWeek(1);
               start.setFirstDayOfWeek(1);
               curr = start;
            }
         }

         switch (calRowConf.getScheduleType()) {
            case DAILY:
               return findNextDailySchedule(curr, prev, execTime, calRowConf.getSkipFrequency(), isReschedule, calRowConf.getReviseTime());
            case WEEKLY:
               if (!isSet(calRowConf.getDaysOfWeek())) {
                  throw new IllegalArgumentException("InCorrect Weekly Schedule. 'daysOfWeek' array is EMPTY");
               }

               return findNextWeeklySchedule(
                  curr, prev, execTime, calRowConf.getSkipFrequency(), calRowConf.getDaysOfWeek(), isReschedule, calRowConf.getReviseTime()
               );
            case MONTHLY:
               if (isSet(calRowConf.getDates())) {
                  return findNextMonthlySchedule1(
                     curr,
                     prev,
                     execTime,
                     calRowConf.getSkipFrequency(),
                     calRowConf.getDates(),
                     calRowConf.isDatesInReverseOrder(),
                     isReschedule,
                     calRowConf.getReviseTime()
                  );
               } else {
                  if (isSet(calRowConf.getWeeksOfMonth()) && isSet(calRowConf.getDaysOfWeek())) {
                     return findNextMonthlySchedule2(
                        curr,
                        prev,
                        execTime,
                        calRowConf.getSkipFrequency(),
                        calRowConf.getWeeksOfMonth(),
                        calRowConf.getDaysOfWeek(),
                        isReschedule,
                        calRowConf.getReviseTime()
                     );
                  }

                  throw new IllegalArgumentException("InCorrect Monthly Schedule. Either set {dates} OR{weeksOfMonth,daysOfweek}");
               }
            case YEARLY:
               if (isSet(calRowConf.getMonths())) {
                  if (isSet(calRowConf.getDates())) {
                     Calendar currCalBeforeCalculation = calRowConf.createCalendarObj();
                     currCalBeforeCalculation.setMinimalDaysInFirstWeek(1);
                     currCalBeforeCalculation.setFirstDayOfWeek(1);
                     currCalBeforeCalculation.setTimeInMillis(curr.getTime().getTime());

                     try {
                        return findNextYearlySchedule1(
                           curr,
                           prev,
                           execTime,
                           calRowConf.getSkipFrequency(),
                           calRowConf.getMonths(),
                           calRowConf.getDates(),
                           calRowConf.isDatesInReverseOrder(),
                           isReschedule,
                           calRowConf.getReviseTime()
                        );
                     } catch (Exception var7) {
                        throw new IllegalArgumentException(
                           "Invalid yearly Calendar Configuration :: "
                              + calRowConf
                              + " previousCalendar :: ["
                              + (prev == null ? prev : prev.getTime())
                              + "] currCalBeforeCalculation :: ["
                              + currCalBeforeCalculation.getTime()
                              + "]",
                           var7
                        );
                     }
                  }

                  if (isSet(calRowConf.getWeeksOfMonth()) && isSet(calRowConf.getDaysOfWeek())) {
                     return findNextYearlySchedule2(
                        curr,
                        prev,
                        execTime,
                        calRowConf.getSkipFrequency(),
                        calRowConf.getMonths(),
                        calRowConf.getWeeksOfMonth(),
                        calRowConf.getDaysOfWeek(),
                        isReschedule,
                        calRowConf.getReviseTime()
                     );
                  }
               } else if (isSet(calRowConf.getWeeksOfYear()) && isSet(calRowConf.getDaysOfWeek())) {
                  return findNextYearlySchedule3(
                     curr,
                     prev,
                     execTime,
                     calRowConf.getSkipFrequency(),
                     calRowConf.getWeeksOfYear(),
                     calRowConf.getDaysOfWeek(),
                     isReschedule,
                     calRowConf.getReviseTime()
                  );
               }

               throw new IllegalArgumentException(
                  "InCorrect Yearly Schedule. Set {months,dates} OR{months,weeksOfMonth,daysOfweek} OR {weeksOfYear, daysOfWeek}"
               );
            default:
               return null;
         }
      }
   }

   private static boolean isSet(int[] arr) {
      return arr != null && arr.length > 0;
   }

   public static Calendar findNextDailySchedule(Calendar curr, Calendar prev, CalendarRowConfig.Time1 execTime, int skipFrequency) {
      return findNextDailySchedule(curr, prev, execTime, skipFrequency, true, 0);
   }

   private static Calendar findNextDailySchedule(
      Calendar curr, Calendar prev, CalendarRowConfig.Time1 execTime, int skipFrequency, boolean isReschedule, int reviseTime
   ) {
      Calendar next = (Calendar)(usePrevExec ? prev : curr).clone();
      if (reviseTime != 0) {
         adjustCalendarWithReviseTime(next, CalendarRowConfig.ScheduleType.DAILY, isReschedule, skipFrequency, reviseTime);
      }

      setTime(next, execTime);
      int freq = skipFrequency + 1;
      if (!usePrevExec && freq > 1 && prev != null && reviseTime == 0) {
         int mod = (int)(getTimeDiffInDays(next, prev) % freq);
         if (mod > 0) {
            next.add(5, freq - mod);
         }
      }

      if (reviseTime > 0) {
         while (true) {
            next.add(12, reviseTime);
            if (next.after(usePrevExec ? prev : curr)) {
               return next;
            }

            next.add(12, -reviseTime);
            next.add(5, freq);
         }
      } else if (reviseTime < 0) {
         while (true) {
            if (next.after(usePrevExec ? prev : curr)) {
               next.add(12, reviseTime);
               if (next.after(usePrevExec ? prev : curr)) {
                  return next;
               }

               next.add(12, -reviseTime);
            }

            next.add(5, freq);
         }
      } else {
         if (next.equals(usePrevExec ? prev : curr) || !next.after(usePrevExec ? prev : curr)) {
            next.add(5, freq);
         }

         return next;
      }
   }

   public static Calendar findNextWeeklySchedule(Calendar curr, Calendar prev, CalendarRowConfig.Time1 execTime, int skipFrequency, int[] daysOfWeek) {
      return findNextWeeklySchedule(curr, prev, execTime, skipFrequency, daysOfWeek, true, 0);
   }

   private static Calendar findNextWeeklySchedule(
      Calendar curr, Calendar prev, CalendarRowConfig.Time1 execTime, int skipFrequency, int[] daysOfWeek, boolean isReschedule, int reviseTime
   ) {
      Calendar next = (Calendar)(usePrevExec ? prev : curr).clone();
      if (reviseTime != 0) {
         adjustCalendarWithReviseTime(next, CalendarRowConfig.ScheduleType.WEEKLY, isReschedule, skipFrequency, reviseTime);
      }

      setTime(next, execTime);
      int freq = skipFrequency + 1;
      if (!usePrevExec && freq > 1 && prev != null && reviseTime == 0) {
         int mod = (int)(getTimeDiffInWeeks(next, prev) % freq);
         if (mod > 0) {
            next.add(3, freq - mod);
         }
      }

      while (true) {
         for (int i = 0; i < daysOfWeek.length; i++) {
            next.set(7, daysOfWeek[i]);
            if (reviseTime != 0) {
               if (isRevisedTimeAfterCurrent(next, reviseTime, prev, curr)) {
                  return next;
               }
            } else if (next.after(usePrevExec ? prev : curr)) {
               return next;
            }
         }

         next.add(3, freq);
      }
   }

   public static Calendar findNextMonthlySchedule1(
      Calendar curr, Calendar prev, CalendarRowConfig.Time1 execTime, int skipFrequency, int[] dates, boolean isDateInReverseOrder
   ) {
      return findNextMonthlySchedule1(curr, prev, execTime, skipFrequency, dates, isDateInReverseOrder, true, 0);
   }

   private static Calendar findNextMonthlySchedule1(
      Calendar curr,
      Calendar prev,
      CalendarRowConfig.Time1 execTime,
      int skipFrequency,
      int[] dates,
      boolean isDateInReverseOrder,
      boolean isReschedule,
      int reviseTime
   ) {
      Calendar next = (Calendar)(usePrevExec ? prev : curr).clone();
      if (reviseTime != 0) {
         adjustCalendarWithReviseTime(next, CalendarRowConfig.ScheduleType.MONTHLY, isReschedule, skipFrequency, reviseTime);
      }

      setTime(next, execTime);
      int freq = skipFrequency + 1;
      if (!usePrevExec && freq > 1 && prev != null && reviseTime == 0) {
         int mod = (int)(getTimeDiffInMonths(next, prev) % freq);
         if (mod > 0) {
            next.add(2, freq - mod);
         }
      }

      while (true) {
         int[] adjustedDates = isDateInReverseOrder ? getActualDates(next, dates) : dates;
         int maxDate = next.getActualMaximum(5);

         for (int i = 0; i < adjustedDates.length; i++) {
            if (adjustedDates[i] > maxDate) {
               if (adjustedDates[i] > 31) {
                  throw new IllegalArgumentException("InCorrect Date value [" + adjustedDates[i] + "].");
               }

               out.log(
                  Level.WARNING,
                  "findNextMonthlySchedule1 :: dates :: {0}, adjustedDates :: {1}, maxDate for the Calendar :: [{2}] is [{3}]. InCorrect date value :: [{4}] for the month [{5}]. Hence skipping this date.",
                  new Object[]{print(dates), print(adjustedDates), next.getTime(), maxDate, adjustedDates[i], next.get(2)}
               );
            } else {
               next.set(5, adjustedDates[i]);
               if (reviseTime != 0) {
                  if (isRevisedTimeAfterCurrent(next, reviseTime, prev, curr)) {
                     return next;
                  }
               } else if (next.after(usePrevExec ? prev : curr)) {
                  return next;
               }
            }
         }

         next.add(2, freq);
      }
   }

   public static Calendar findNextMonthlySchedule2(
      Calendar curr, Calendar prev, CalendarRowConfig.Time1 execTime, int skipFrequency, int[] weeksOfMonth, int[] daysOfWeek
   ) {
      return findNextMonthlySchedule2(curr, prev, execTime, skipFrequency, weeksOfMonth, daysOfWeek, true, 0);
   }

   private static Calendar findNextMonthlySchedule2(
      Calendar curr,
      Calendar prev,
      CalendarRowConfig.Time1 execTime,
      int skipFrequency,
      int[] weeksOfMonth,
      int[] daysOfWeek,
      boolean isReschedule,
      int reviseTime
   ) {
      Calendar next = (Calendar)(usePrevExec ? prev : curr).clone();
      if (reviseTime != 0) {
         adjustCalendarWithReviseTime(next, CalendarRowConfig.ScheduleType.MONTHLY, isReschedule, skipFrequency, reviseTime);
      }

      setTime(next, execTime);
      int freq = skipFrequency + 1;
      if (!usePrevExec && freq > 1 && prev != null && reviseTime == 0) {
         int mod = (int)(getTimeDiffInMonths(next, prev) % freq);
         if (mod > 0) {
            next.add(2, freq - mod);
         }
      }

      while (true) {
         if (daysOfWeek.length > 1) {
            int firstDay = getFirstDayOfMonth(next);
            daysOfWeek = CalendarRowConfig.rotateDaysArr(daysOfWeek, firstDay);
         }

         for (int i = 0; i < weeksOfMonth.length; i++) {
            for (int j = 0; j < daysOfWeek.length; j++) {
               setDate1(next, weeksOfMonth[i], daysOfWeek[j]);
               if (reviseTime != 0) {
                  if (isRevisedTimeAfterCurrent(next, reviseTime, prev, curr)) {
                     return next;
                  }
               } else if (next.after(usePrevExec ? prev : curr)) {
                  return next;
               }
            }
         }

         next.add(2, freq);
         if (daysOfWeek.length > 1) {
            Arrays.sort(daysOfWeek);
         }
      }
   }

   public static Calendar findNextYearlySchedule1(
      Calendar curr, Calendar prev, CalendarRowConfig.Time1 execTime, int skipFrequency, int[] months, int[] dates, boolean isDatesInReverseOrder
   ) {
      return findNextYearlySchedule1(curr, prev, execTime, skipFrequency, months, dates, isDatesInReverseOrder, true, 0);
   }

   private static Calendar findNextYearlySchedule1(
      Calendar curr,
      Calendar prev,
      CalendarRowConfig.Time1 execTime,
      int skipFrequency,
      int[] months,
      int[] dates,
      boolean isDatesInReverseOrder,
      boolean isReschedule,
      int reviseTime
   ) {
      Calendar next = (Calendar)(usePrevExec ? prev : curr).clone();
      if (reviseTime != 0) {
         adjustCalendarWithReviseTime(next, CalendarRowConfig.ScheduleType.YEARLY, isReschedule, skipFrequency, reviseTime);
      }

      setTime(next, execTime);
      int freq = skipFrequency + 1;
      if (!usePrevExec && freq > 1 && prev != null && reviseTime == 0) {
         int mod = getTimeDiffInYears(next, prev) % freq;
         if (mod > 0) {
            next.add(1, freq - mod);
         }
      }

      int yearOfInitialWrongDate = -1;

      while (true) {
         for (int i = 0; i < months.length; i++) {
            next.set(5, 1);
            next.set(2, months[i]);
            int[] adjustedDates = isDatesInReverseOrder ? getActualDates(next, dates) : dates;
            int maxDate = next.getActualMaximum(5);

            for (int j = 0; j < adjustedDates.length; j++) {
               if (adjustedDates[j] > maxDate) {
                  out.log(
                     Level.WARNING,
                     "findNextYearlySchedule1 :: months :: {0}, dates :: {1}, adjustedDates :: {2}, maxDate for the Calendar :: [{3}] is [{4}]. InCorrect date value :: [{5}] for the month [{6}]. Hence skipping this date.",
                     new Object[]{print(months), print(dates), print(adjustedDates), next.getTime(), maxDate, adjustedDates[j], months[i]}
                  );
                  yearOfInitialWrongDate = yearOfInitialWrongDate == -1 ? next.get(1) : yearOfInitialWrongDate;
                  if (next.get(1) >= yearOfInitialWrongDate + 5) {
                     throw new IllegalArgumentException("Invalid Yearly Calendar Configuration");
                  }
               } else {
                  next.set(5, adjustedDates[j]);
                  if (reviseTime != 0) {
                     if (isRevisedTimeAfterCurrent(next, reviseTime, prev, curr)) {
                        return next;
                     }
                  } else if (next.after(usePrevExec ? prev : curr)) {
                     return next;
                  }
               }
            }
         }

         next.add(1, freq);
      }
   }

   private static String print(int[] i) {
      StringBuilder sb = new StringBuilder();
      sb.append("[");

      for (int k = 0; k < i.length; k++) {
         sb.append(i[k]);
         if (k < i.length - 1) {
            sb.append(", ");
         }
      }

      sb.append("]");
      return sb.toString();
   }

   public static Calendar findNextYearlySchedule2(
      Calendar curr, Calendar prev, CalendarRowConfig.Time1 execTime, int skipFrequency, int[] months, int[] weeksOfMonth, int[] daysOfWeek
   ) {
      return findNextYearlySchedule2(curr, prev, execTime, skipFrequency, months, weeksOfMonth, daysOfWeek, true, 0);
   }

   private static Calendar findNextYearlySchedule2(
      Calendar curr,
      Calendar prev,
      CalendarRowConfig.Time1 execTime,
      int skipFrequency,
      int[] months,
      int[] weeksOfMonth,
      int[] daysOfWeek,
      boolean isReschedule,
      int reviseTime
   ) {
      Calendar next = (Calendar)(usePrevExec ? prev : curr).clone();
      if (reviseTime != 0) {
         adjustCalendarWithReviseTime(next, CalendarRowConfig.ScheduleType.YEARLY, isReschedule, skipFrequency, reviseTime);
      }

      setTime(next, execTime);
      int freq = skipFrequency + 1;
      if (!usePrevExec && freq > 1 && prev != null && reviseTime == 0) {
         int mod = getTimeDiffInYears(next, prev) % freq;
         if (mod > 0) {
            next.add(1, freq - mod);
         }
      }

      while (true) {
         for (int i = 0; i < months.length; i++) {
            next.set(5, 1);
            next.set(2, months[i]);
            if (daysOfWeek.length > 1) {
               int firstDay = getFirstDayOfMonth(next);
               daysOfWeek = CalendarRowConfig.rotateDaysArr(daysOfWeek, firstDay);
            }

            for (int j = 0; j < weeksOfMonth.length; j++) {
               for (int k = 0; k < daysOfWeek.length; k++) {
                  setDate1(next, weeksOfMonth[j], daysOfWeek[k]);
                  if (reviseTime != 0) {
                     if (isRevisedTimeAfterCurrent(next, reviseTime, prev, curr)) {
                        return next;
                     }
                  } else if (next.after(usePrevExec ? prev : curr)) {
                     return next;
                  }
               }
            }

            if (daysOfWeek.length > 1) {
               Arrays.sort(daysOfWeek);
            }
         }

         next.add(1, freq);
      }
   }

   public static Calendar findNextYearlySchedule3(
      Calendar curr, Calendar prev, CalendarRowConfig.Time1 execTime, int skipFrequency, int[] weeksOfYear, int[] daysOfWeek
   ) {
      return findNextYearlySchedule3(curr, prev, execTime, skipFrequency, weeksOfYear, daysOfWeek, true, 0);
   }

   private static Calendar findNextYearlySchedule3(
      Calendar curr,
      Calendar prev,
      CalendarRowConfig.Time1 execTime,
      int skipFrequency,
      int[] weeksOfYear,
      int[] daysOfWeek,
      boolean isReschedule,
      int reviseTime
   ) {
      Calendar next = (Calendar)(usePrevExec ? prev : curr).clone();
      if (reviseTime != 0) {
         adjustCalendarWithReviseTime(next, CalendarRowConfig.ScheduleType.YEARLY, isReschedule, skipFrequency, reviseTime);
      }

      setTime(next, execTime);
      int freq = skipFrequency + 1;
      if (!usePrevExec && freq > 1 && prev != null && reviseTime == 0) {
         int mod = getTimeDiffInYears(next, prev) % freq;
         if (mod > 0) {
            next.add(1, freq - mod);
         }
      }

      while (true) {
         if (daysOfWeek.length > 1) {
            int firstDay = getFirstDayOfYear(next);
            daysOfWeek = CalendarRowConfig.rotateDaysArr(daysOfWeek, firstDay);
         }

         for (int i = 0; i < weeksOfYear.length; i++) {
            for (int j = 0; j < daysOfWeek.length; j++) {
               setDate2(next, weeksOfYear[i], daysOfWeek[j]);
               if (reviseTime != 0) {
                  if (isRevisedTimeAfterCurrent(next, reviseTime, prev, curr)) {
                     return next;
                  }
               } else if (next.after(usePrevExec ? prev : curr)) {
                  return next;
               }
            }
         }

         next.add(1, freq);
         if (daysOfWeek.length > 1) {
            Arrays.sort(daysOfWeek);
         }
      }
   }

   private static boolean isSameDay(Calendar curr, Calendar prev) {
      return curr.get(1) == prev.get(1) && curr.get(6) == prev.get(6);
   }

   private static int getTimeOfDayInSecs(long value, String unit) {
      int hours = 0;
      int minutes = 0;
      int seconds = 0;
      if ("Hours".equalsIgnoreCase(unit)) {
         hours = (int)value;
      } else if ("Minutes".equalsIgnoreCase(unit)) {
         hours = (int)value / 60;
         minutes = (int)value % 60;
      } else if ("Seconds".equalsIgnoreCase(unit)) {
         hours = (int)value / 3600;
         int reminder = (int)value % 3600;
         minutes = reminder / 60;
         seconds = reminder % 60;
      }

      return hours * 3600 + minutes * 60 + seconds;
   }

   private static int getTimeOfDayInSecs(Calendar cal) {
      return cal.get(11) * 3600 + cal.get(12) * 60 + cal.get(13);
   }

   private static void setDate1(Calendar cal, int weekOfMonth, int dayOfWeek) {
      int curr_month = cal.get(2);
      cal.set(4, 1);
      cal.set(7, dayOfWeek);
      if (cal.get(2) != curr_month) {
         cal.add(4, 1);
      }

      if (weekOfMonth != 1) {
         cal.add(4, weekOfMonth - 1);
         if (cal.get(2) != curr_month) {
            cal.add(4, -1);
         }
      }
   }

   private static void setDate2(Calendar cal, int weekOfYear, int dayOfWeek) {
      int curr_year = cal.get(1);
      cal.set(3, 1);
      cal.set(7, dayOfWeek);
      if (cal.get(1) != curr_year) {
         cal.add(3, 1);
      }

      if (weekOfYear != 1) {
         cal.add(3, weekOfYear - 1);
         if (cal.get(1) != curr_year) {
            cal.add(3, -1);
         }
      }
   }

   private static void setTime(Calendar cal, CalendarRowConfig.Time1 time1) {
      cal.set(11, time1.hours());
      cal.set(12, time1.minutes());
      cal.set(13, time1.seconds());
   }

   public static int[] getActualDates(Calendar cal, int[] reverseDates) {
      int[] dates = new int[reverseDates.length];
      int maxDate = cal.getActualMaximum(5);

      for (int i = 0; i < reverseDates.length; i++) {
         dates[i] = maxDate - reverseDates[i] + 1;
      }

      return dates;
   }

   public static long getTimeDiffInDays(Calendar t1, Calendar t2) {
      int days = 0;
      int year1 = t1.get(1);
      int year2 = t1.get(1);

      for (int year = year2; year < year1; year++) {
         days += isLeapYear(year) ? 366 : 365;
      }

      return days + t1.get(6) - t2.get(6);
   }

   private static boolean isLeapYear(int year) {
      return year % 100 == 0 ? year % 400 == 0 : year % 4 == 0;
   }

   public static long getTimeDiffInWeeks(Calendar t1, Calendar t2) {
      int year1 = t1.get(1);
      int year2 = t2.get(1);
      int week1 = t1.get(3);
      int week2 = t2.get(3);
      if (week1 == 1 && t1.get(2) == 11) {
         year1++;
      }

      if (week2 == 1 && t2.get(2) == 11) {
         year2++;
      }

      return (year1 - year2) * 52 + week1 - week2;
   }

   public static long getTimeDiffInMonths(Calendar t1, Calendar t2) {
      return (t1.get(1) - t2.get(1)) * 12 + t1.get(2) - t2.get(2);
   }

   public static int getTimeDiffInYears(Calendar t1, Calendar t2) {
      return t1.get(1) - t2.get(1);
   }

   private static int getFirstDayOfMonth(Calendar cal) {
      Calendar temp = (Calendar)cal.clone();
      temp.set(5, 1);
      return temp.get(7);
   }

   private static int getFirstDayOfYear(Calendar cal) {
      Calendar temp = (Calendar)cal.clone();
      temp.set(2, 0);
      temp.set(5, 1);
      return temp.get(7);
   }

   private static void adjustCalendarWithReviseTime(
      Calendar next, CalendarRowConfig.ScheduleType schType, boolean isReschedule, int skipFrequency, int reviseTime
   ) {
      Calendar cal = (Calendar)next.clone();
      if (schType == CalendarRowConfig.ScheduleType.DAILY) {
         if (isReschedule) {
            int date = next.get(5);
            cal.add(12, -reviseTime);
            if (cal.get(5) != date) {
               next.add(12, -reviseTime);
            }
         }
      } else if (schType == CalendarRowConfig.ScheduleType.WEEKLY) {
         if (isReschedule) {
            int week = next.get(3);
            cal.add(12, -reviseTime);
            if (cal.get(3) != week) {
               next.add(12, -reviseTime);
            }
         }
      } else if (schType == CalendarRowConfig.ScheduleType.MONTHLY && isReschedule && skipFrequency > 0) {
         int month = next.get(2);
         cal.add(12, -reviseTime);
         if (cal.get(2) != month) {
            next.add(12, -reviseTime);
         }
      }

      if (schType == CalendarRowConfig.ScheduleType.YEARLY && isReschedule && skipFrequency > 0) {
         int year = next.get(1);
         cal.add(12, -reviseTime);
         if (cal.get(1) != year) {
            next.add(12, -reviseTime);
         }
      }
   }

   private static boolean isRevisedTimeAfterCurrent(Calendar next, int reviseTime, Calendar prev, Calendar curr) {
      if (reviseTime > 0) {
         next.add(12, reviseTime);
         if (next.after(usePrevExec ? prev : curr)) {
            return true;
         }

         next.add(12, -reviseTime);
      } else if (reviseTime < 0 && next.after(usePrevExec ? prev : curr)) {
         next.add(12, reviseTime);
         if (next.after(usePrevExec ? prev : curr)) {
            return true;
         }

         next.add(12, -reviseTime);
      }

      return false;
   }

   public static LinkedList<Long> getNextExecutionsOfASchedule(CalendarRowConfig calRowConf, int n, boolean isScheduleStarted) {
      boolean originalValue = usePrevExec;
      LinkedList<Long> executionTimes = new LinkedList<>();
      long next = System.currentTimeMillis();
      usePrevExec = false;
      if (!isScheduleStarted) {
         next = calculateNextCalendarSchedule(calRowConf, -1L, 5, false);
         executionTimes.add(next);
         n--;
      }

      usePrevExec = true;

      for (int i = 0; i < n; i++) {
         next = calculateNextCalendarSchedule(calRowConf, next, 5, true);
         executionTimes.add(next);
      }

      usePrevExec = originalValue;
      return executionTimes;
   }

   public static void main(String[] args) throws Exception {
      DataDictionary dd = com.adventnet.persistence.PersistenceUtil.getDataDictionary(
         new URL(
            URLDecoder.decode(
               new File("/advent/vinod/test/m5_19/AdventNet/MickeyLite/conf/TaskEngine/data-dictionary.xml").toURI().toURL().toExternalForm(), "UTF-8"
            )
         )
      );
      MetaDataUtil.addDataDictionaryConfiguration(dd);
   }

   static {
      allowedRepFreqs.add("DAILY");
      allowedRepFreqs.add("WEEKLY");
      allowedRepFreqs.add("MONTHLY");
      allowedRepFreqs.add("YEARLY");
      allowedRepFreqs.add("NONE");
      allowedUnitTime.add("SECONDS");
      allowedUnitTime.add("MINUTES");
      allowedUnitTime.add("HOURS");
   }
}
