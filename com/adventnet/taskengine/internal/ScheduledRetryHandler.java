package com.adventnet.taskengine.internal;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.ScheduleRetryHandler;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.util.PersistenceUtil;
import com.adventnet.taskengine.util.ScheduleUtil;
import java.util.Date;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ScheduledRetryHandler implements ScheduleRetryHandler {
   private static String className = ScheduledRetryHandler.class.getName();
   private static Logger logger = Logger.getLogger(className);

   @Override
   public long getNextScheduleTime(TaskContext taskContext, long scheduleTime) {
      Row schRow = taskContext.getScheduledTaskRow();
      Long retrySchedule = (Long)schRow.get("RETRY_SCHEDULE_ID");
      DataObject retryScheduleDob = null;

      try {
         retryScheduleDob = PersistenceUtil.getSchedule(retrySchedule, true);
      } catch (Exception var9) {
         var9.printStackTrace();
         logger.log(Level.SEVERE, "Exception occurred while fetching the retryScheduleDO, hence returning -1");
         return -1L;
      }

      logger.log(Level.FINE, "scheduleTime :: [{0}]", new Date(scheduleTime));
      long returnTime = ScheduleUtil.calculateNextScheduleTime(retryScheduleDob, scheduleTime, true, taskContext.getScheduleType());
      logger.log(Level.FINE, "returnTime :: [{0}]", new Date(returnTime));
      return returnTime;
   }
}
