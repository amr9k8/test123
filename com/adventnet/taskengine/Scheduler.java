package com.adventnet.taskengine;

import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.Future;

public interface Scheduler {
   int SCHEDULE_START_TIME = -1;
   int SCHEDULE_TIME = 0;
   int EXECUTION_START_TIME = 1;
   int EXECUTION_FINISH_TIME = 2;
   int ENABLE = 3;
   int DISABLE = 4;
   int NORMAL_SCHEDULED_TASK = 5;
   int PREPONED_SCHEDULED_TASK = 6;

   DataObject scheduleTask(String var1, String var2, DataObject var3) throws Exception;

   DataObject scheduleTask(String var1, String var2, DataObject var3, int var4, int var5) throws Exception;

   DataObject scheduleTask(String var1, String var2, DataObject var3, int var4, int var5, int var6) throws Exception;

   DataObject scheduleTask(String var1, String var2, DataObject var3, int var4, int var5, int var6, String var7) throws Exception;

   void unscheduleTask(String var1, String var2) throws Exception;

   void unscheduleTask(long var1, long var3) throws Exception;

   void setScheduledTaskSkipStatus(String var1, String var2, boolean var3) throws Exception;

   void setScheduledTaskSkipStatus(long var1, long var3, boolean var5) throws Exception;

   boolean getScheduledTaskSkipStatus(String var1, String var2) throws Exception;

   int getScheduledTaskStatus(String var1, String var2, String var3) throws Exception;

   void setScheduledTaskAdminStatus(String var1, String var2, int var3) throws Exception;

   void setScheduledTaskAdminStatus(long var1, long var3, int var5) throws Exception;

   int getScheduledTaskAdminStatus(String var1, String var2) throws Exception;

   int getTaskInputStatus(long var1, String var3) throws Exception;

   void setTaskInputAdminStatus(long var1, int var3) throws Exception;

   int getTaskInputAdminStatus(long var1) throws Exception;

   void unscheduleTaskInput(long var1) throws Exception;

   void unscheduleTaskInput(DataObject var1) throws Exception;

   void updateTaskInput(DataObject var1) throws Exception;

   void setScheduledTaskAuditStatus(String var1, String var2, boolean var3) throws Exception;

   void setScheduledTaskAuditStatus(long var1, long var3, boolean var5) throws Exception;

   boolean getScheduledTaskAuditStatus(String var1, String var2) throws Exception;

   void setRemoveOnExpiryStatus(String var1, String var2, boolean var3) throws Exception;

   void setRemoveOnExpiryStatus(long var1, long var3, boolean var5) throws Exception;

   boolean getRemoveOnExpiryStatus(String var1, String var2) throws Exception;

   long createSchedule(DataObject var1) throws Exception;

   void removeSchedule(long var1) throws Exception;

   void updateSchedule(DataObject var1) throws Exception;

   void stopScheduler() throws Exception;

   List getAllTaskInput(String var1, String var2) throws Exception;

   List getAllTaskInput(Long var1, Long var2) throws Exception;

   DataObject getAllSchedules() throws Exception;

   TaskContext executeTask(TaskContext var1) throws Throwable;

   void reschedule(TaskContext var1, String var2) throws Exception;

   void audit(TaskContext var1, int var2, String var3) throws Exception;

   void updateNextScheduleTime(UpdateQuery var1) throws Exception;

   void setBatchProperties(long var1, long var3) throws Exception;

   void executeAsynchronously(String var1, long var2, Properties var4, Row var5, int var6) throws Exception;

   void executeAsynchronously(String var1, long var2, Properties var4, Row var5, int var6, String var7) throws Exception;

   void executeAsynchronously(String var1, long var2, Properties var4, Row var5, int var6, Object var7) throws Exception;

   void executeAsynchronously(String var1, long var2, Properties var4, Row var5, int var6, Object var7, String var8) throws Exception;

   Future<?> forceExecuteTask(String var1, long var2, Properties var4, Row var5, int var6, Object var7, String var8) throws Exception;

   void preponeTask(Long var1) throws Exception;
}
