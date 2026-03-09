package com.adventnet.taskengine.internal;

import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.ScheduleRetryHandler;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.util.PersistenceUtil;
import java.io.File;
import java.net.URL;
import java.net.URLDecoder;
import java.util.Calendar;
import java.util.Date;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DefaultScheduleRetryHandler implements ScheduleRetryHandler {
   private static String className = DefaultScheduleRetryHandler.class.getName();
   private static Logger logger = Logger.getLogger(className);

   @Override
   public long getNextScheduleTime(TaskContext taskContext, long scheduleTime) {
      try {
         Long taskID = taskContext.getTaskID();
         Long scheduleID = taskContext.getScheduleID();
         Row retryRow = PersistenceUtil.getScheduledTask_RetryRow(scheduleID, taskID);
         int retryAttempt = taskContext.getRetryAttempt();
         return calculateNextRetryScheduleTime(retryRow, System.currentTimeMillis(), retryAttempt);
      } catch (Exception var8) {
         var8.printStackTrace();
         throw new RuntimeException(var8);
      }
   }

   private static long getIntervalForNthAttempt(long retry_time_period, int retry_factor, int nthFailureAttempt) {
      return retry_time_period + (nthFailureAttempt - 1) * retry_factor;
   }

   private static long calculateNextRetryScheduleTime(Row retryRow, long previousExecutionTime, int nthFailureAttempt) {
      logger.log(
         Level.FINE,
         "retryRow :: [{0}], previousExecutionTime :: [{1}], nthFailureAttempt :: [{2}]",
         new Object[]{retryRow, new Date(previousExecutionTime), nthFailureAttempt}
      );
      int rety_count = (Integer)retryRow.get(3);
      if (nthFailureAttempt <= rety_count) {
         long retry_time_period = (Long)retryRow.get(4);
         String retry_unit_of_time = (String)retryRow.get(5);
         int retry_factor = (Integer)retryRow.get(6);
         long interval = getIntervalForNthAttempt(retry_time_period, retry_factor, nthFailureAttempt);
         logger.log(Level.FINE, "getIntervalForNthAttempt :: [{0}]", interval);
         Calendar nextExecCal = Calendar.getInstance();
         nextExecCal.setTime(new Date(previousExecutionTime));
         if (retry_unit_of_time.equalsIgnoreCase("minutes")) {
            nextExecCal.setTime(new Date(previousExecutionTime + interval * 60L * 1000L));
         } else if (retry_unit_of_time.equalsIgnoreCase("hours")) {
            nextExecCal.setTime(new Date(previousExecutionTime + interval * 60L * 60L * 1000L));
         } else if (retry_unit_of_time.equalsIgnoreCase("seconds")) {
            nextExecCal.setTime(new Date(previousExecutionTime + interval * 1000L));
         }

         long currTime = System.currentTimeMillis();
         if (nextExecCal.getTime().getTime() < currTime) {
            logger.log(Level.WARNING, "RETRY time [{0}] is less than the current time [{1}]", new Object[]{nextExecCal.getTime(), new Date(currTime)});
            return -1L;
         } else {
            logger.log(Level.FINE, "Returning :: [{0}]", nextExecCal.getTime());
            return nextExecCal.getTime().getTime();
         }
      } else {
         logger.log(Level.FINE, "RETRY attempts has been exhausted hence returning -1");
         return -1L;
      }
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
      Row retryRow = new Row("ScheduledTask_Retry");
      retryRow.set(3, new Integer(5));
      retryRow.set(4, new Long(10L));
      retryRow.set(5, "Seconds");
      retryRow.set(6, new Integer(args[0]));
      long previousExecutionTime = System.currentTimeMillis();
      System.out.println("retryRow :: " + retryRow);
      System.out.println("previousExecutionTime :: " + new Date(previousExecutionTime));

      for (int i = 1; i <= 10; i++) {
         calculateNextRetryScheduleTime(retryRow, previousExecutionTime, i);
         System.out.println("");
      }
   }
}
