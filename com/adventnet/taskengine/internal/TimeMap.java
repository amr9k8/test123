package com.adventnet.taskengine.internal;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.ScheduleRetryHandler;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.adventnet.taskengine.util.PersistenceUtil;
import com.zoho.conf.Configuration;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TimeMap {
   private Object mutex = null;
   TimeMapListener listener = null;
   private static Logger logger = Logger.getLogger(TimeMap.class.getName());
   private List<TaskContext> executingTasks = new ArrayList<>();
   private HashMap<Long, TaskContext> idVsCtx = new HashMap<>();
   private HashMap<Long, ScheduledFuture<?>> idVsSf = new HashMap<>();
   public static int count = 0;
   private String poolName;
   private int instanceId = 0;
   private static HashMap<String, TimeMap> poolNameVsTimeMap = new HashMap<>();

   private TimeMap(String poolName) {
      this.listener = new TimeMapListener();
      count++;
      this.mutex = this;
      this.instanceId = count;
      this.setPoolName(poolName);
   }

   synchronized void removeExecutingTask(TaskContext context) throws Exception {
      this.executingTasks.remove(context);
   }

   synchronized TaskContext getTaskContextFromExecutingTasks(Long taskInputInstanceID) throws Exception {
      for (TaskContext context : this.executingTasks) {
         if (context.getID() == taskInputInstanceID) {
            return context;
         }
      }

      return null;
   }

   public void preponeTask(Long instanceID) throws Exception {
      TaskContext ctx = new TaskContext(instanceID);
      ctx.setCurrentScheduleTime(System.currentTimeMillis());
      ctx.setScheduleType(6);
      Long scheduleTime = ctx.getCurrentScheduleTime();
      if (this.listener.taskAdded(ctx) && !ctx.isExecuting()) {
         synchronized (this.mutex) {
            Long key = ctx.getActualScheduleTime();
            if (key == null) {
               DataObject taskInputDO = DataAccess.get("Task_Input", new Criteria(Column.getColumn("Task_Input", "INSTANCE_ID"), instanceID, 0));
               if (taskInputDO.isEmpty()) {
                  throw new TaskExecutionException("No task has been scheduled with this instanceID [" + instanceID + "], hence it cannot be preponed.");
               }

               Row taskRow = taskInputDO.getRow("Task_Input", (Criteria)null);
               key = ((Timestamp)taskRow.get("SCHEDULE_TIME")).getTime();
            }

            ctx.setActualScheduleTime(key);
            ScheduledThreadPoolExecutor executor = PersistenceUtil.getExecutor(this.poolName);
            Long delay = scheduleTime - System.currentTimeMillis();
            executor.schedule(new ScheduleExecutor(this.poolName, ctx), delay, TimeUnit.MILLISECONDS);
            ctx.setCurrentScheduleTime(scheduleTime);
            this.executingTasks.add(ctx);
         }
      }
   }

   public boolean addToTimeMap(DataObject taskInput) throws Exception {
      Row row = taskInput.getFirstRow("Task_Input");
      Long instanceID = (Long)row.get("INSTANCE_ID");
      Timestamp ts = (Timestamp)row.get("SCHEDULE_TIME");
      Long scheduleID = (Long)row.get("SCHEDULE_ID");
      Long taskID = (Long)row.get("TASK_ID");
      DataObject scheduledTaskDO = PersistenceUtil.getScheduledTaskFromCache(scheduleID, taskID);
      Row scheduledTaskRow = scheduledTaskDO.getFirstRow("Scheduled_Task");
      int remindBefore = (Integer)scheduledTaskRow.get("REMIND_BEFORE");
      if (ts == null) {
         logger.log(Level.WARNING, "Unable to schedule this taskInput since the SCHEDULE_TIME in this taskInputDO is NULL :: [{0}]", taskInput);
         return false;
      } else {
         Long scheduleTime = ts.getTime();
         if ((Integer)scheduledTaskRow.get("MAX_REMINDER_COUNT") > 0 && (Integer)scheduledTaskRow.get("EXECUTE_WITHIN") > 0) {
            logger.log(
               Level.WARNING,
               "Either maximum reminder count or remind with in specific time shoule be set, but not both. Hence ignoring the schedule having instance ID : {0}",
               instanceID
            );
            return false;
         } else {
            if (remindBefore != -1) {
               scheduleTime = scheduleTime - TaskEngineService.getTimeInMillis(remindBefore);
            }

            if (scheduleTime == -1L) {
               logger.log(Level.INFO, "User Thread:Returned false as scheduleTime is -1");
               return false;
            } else if (row.get("ADMIN_STATUS").equals(4)) {
               logger.log(Level.INFO, "NOT ADDEDTO TIME MAP Adminstatus failed");
               return false;
            } else {
               long timeLimit = System.currentTimeMillis() + RefreshController.REFRESH_TIMELIMIT;
               if (scheduleTime > timeLimit) {
                  return false;
               } else {
                  if (remindBefore != -1) {
                     logger.log(
                        Level.INFO,
                        "Adding reminder task to TimeMap with InstanceId: {0} having reminder time : {1} ",
                        new Object[]{instanceID, new Timestamp(scheduleTime)}
                     );
                  }

                  return this.addToTimeMap(instanceID, scheduleTime, taskInput);
               }
            }
         }
      }
   }

   public boolean addToTimeMap(Long instanceID, Long scheduleTime) throws Exception {
      return this.addToTimeMap(instanceID, scheduleTime, null, null);
   }

   public boolean addToTimeMap(Long instanceID, Long scheduleTime, TaskContext context) throws Exception {
      return this.addToTimeMap(instanceID, scheduleTime, null, context);
   }

   public boolean addToTimeMap(Long instanceID, Long scheduleTime, DataObject taskInput) throws Exception {
      return this.addToTimeMap(instanceID, scheduleTime, taskInput, null);
   }

   public boolean addToTimeMap(Long instanceID, Long scheduleTime, DataObject taskInput, TaskContext ctx) throws Exception {
      if (System.getProperty("ignore.scheduler", "false").equalsIgnoreCase("true")) {
         logger.log(Level.INFO, "Schedule is not added to the executor as schedule service is disabled.");
         return false;
      } else {
         if (ctx == null) {
            if (instanceID != null) {
               ctx = new TaskContext(instanceID);
               if (Configuration.getBoolean("save.retry.state", "false") || taskInput == null) {
                  ctx.getTaskInputDO();
               }
            } else {
               ctx = new TaskContext();
            }
         }

         logger.log(Level.FINE, "Original Execution Time : {0} InstanceID : {1} ", new Object[]{scheduleTime, ctx.getID()});
         if (taskInput != null) {
            logger.log(Level.INFO, "Initialising reminder configurations in task context object");
            Row taskInputRow = taskInput.getFirstRow("Task_Input");
            Long scheduleID = (Long)taskInputRow.get("SCHEDULE_ID");
            Long taskID = (Long)taskInputRow.get("TASK_ID");
            DataObject scheduledTaskDO = PersistenceUtil.getScheduledTaskFromCache(scheduleID, taskID);
            Row schTaskRow = scheduledTaskDO.getFirstRow("Scheduled_Task");
            int remindBefore = (Integer)schTaskRow.get("REMIND_BEFORE");
            if (remindBefore > 0) {
               ctx.setRemindBefore(remindBefore);
               ctx.setReminder(true);
               ctx.setAlreadyRemindedCount((Integer)schTaskRow.get("REMINDED_COUNT"));
               ctx.setConfiguredScheduleTime(((Timestamp)taskInputRow.get("ACTUAL_SCHEDULED_TIME")).getTime());
               ctx.setExecuteWithinTime((Integer)schTaskRow.get("EXECUTE_WITHIN"));
               ctx.setMaxReminderLimit((Integer)schTaskRow.get("MAX_REMINDER_COUNT"));
               ctx.setRemindStatus((Integer)taskInputRow.get("LAST_REMINDER_STATUS"));
            }
         }

         if (!ctx.isRemindTask() || ctx.getRemindStatus() != -1 && ctx.getRemindStatus() != 2) {
            ctx.setCurrentScheduleTime(scheduleTime);
         } else {
            ctx.setCurrentScheduleTime(scheduleTime + TaskEngineService.getTimeInMillis(ctx.getRemindBefore()));
         }

         if (!this.listener.taskAdded(ctx)) {
            return false;
         } else {
            synchronized (this.mutex) {
               if (Configuration.getBoolean("save.retry.state", "false")) {
                  long retryScheduleTime = -1L;
                  if (ctx.getRetriedCount() != 0) {
                     Row schRow = ctx.getScheduledTaskRow();
                     String retryHandlerClassName = (String)schRow.get(11);
                     if (retryHandlerClassName != null) {
                        ScheduleRetryHandler retryHandler = (ScheduleRetryHandler)PersistenceUtil.getClass(retryHandlerClassName).newInstance();
                        retryScheduleTime = retryHandler.getNextScheduleTime(ctx, scheduleTime);
                     }
                  }

                  if (retryScheduleTime != -1L) {
                     scheduleTime = retryScheduleTime;
                     logger.log(Level.INFO, "Assigned retryschedule  : {0} as schedule time", new Timestamp(scheduleTime));
                  }
               }

               if (this.executingTasks.contains(ctx)) {
                  logger.log(Level.INFO, "Returning false as timemap/executingTasks contains {0}", instanceID);
                  return false;
               } else {
                  ScheduledThreadPoolExecutor executor = PersistenceUtil.getExecutor(this.poolName);
                  Long delay = scheduleTime - System.currentTimeMillis();
                  ScheduledFuture<?> sf = executor.schedule(new ScheduleExecutor(this.poolName, ctx), delay, TimeUnit.MILLISECONDS);
                  this.idVsCtx.put(instanceID, ctx);
                  this.idVsSf.put(instanceID, sf);
                  if (!ctx.isRemindTask() || ctx.getRemindStatus() != -1 && ctx.getRemindStatus() != 2) {
                     ctx.setCurrentScheduleTime(scheduleTime);
                  } else {
                     ctx.setCurrentScheduleTime(scheduleTime + TaskEngineService.getTimeInMillis(ctx.getRemindBefore()));
                  }

                  this.executingTasks.add(ctx);
                  ctx.setActualScheduleTime(scheduleTime);
                  logger.log(Level.FINE, "Added task to scheduleTimeMap for execution : {0}", ctx);
                  return true;
               }
            }
         }
      }
   }

   public void setTimeMapListener(TimeMapListener listener) {
      this.listener = listener;
   }

   public void view() throws Exception {
      logger.log(Level.INFO, "Executing Tasks:{0}", this.executingTasks.toString());
   }

   public int getSchedulesInQueueCount() throws Exception {
      int queueCount = 0;
      synchronized (this.mutex) {
         for (TaskContext context : this.executingTasks) {
            if (!context.isExecuting()) {
               queueCount++;
            }
         }

         return queueCount;
      }
   }

   public Long removeTaskFromTimeMap(Long instanceID) throws Exception {
      synchronized (this.mutex) {
         TaskContext ctx = this.idVsCtx.get(instanceID);
         if (this.idVsSf.get(instanceID) == null && ctx == null) {
            return null;
         } else {
            logger.log(
               Level.INFO,
               "Trying to remove Task having isntanceID :["
                  + instanceID
                  + "] whose context object is : ["
                  + ctx
                  + "] and ScheduleFuture is : ["
                  + this.idVsSf.get(instanceID)
                  + "]"
            );
            this.executingTasks.remove(ctx);
            this.idVsCtx.remove(instanceID);
            this.idVsSf.get(instanceID).cancel(false);
            this.idVsSf.remove(instanceID);
            return ctx.getActualScheduleTime();
         }
      }
   }

   public String getWaitingSchedules() {
      List<TaskContext> waitingSchedules = new ArrayList<>();
      synchronized (this.mutex) {
         for (TaskContext context : this.executingTasks) {
            if (!context.isExecuting()) {
               waitingSchedules.add(context);
            }
         }
      }

      StringBuilder waitingSchedulesString = new StringBuilder();
      if (waitingSchedules.isEmpty()) {
         return "No waiting schedules.";
      } else {
         for (TaskContext contextx : waitingSchedules) {
            waitingSchedulesString.append(
               "ScheduleExecutor-"
                  + this.poolName
                  + ", id: "
                  + contextx.getID()
                  + ", ScheduledExecutionTime : "
                  + new Timestamp(contextx.getActualScheduleTime()).toString()
                  + "\n"
            );
         }

         return waitingSchedulesString.toString();
      }
   }

   public void setPoolName(String name) {
      this.poolName = name;
   }

   public String getPoolName() {
      return this.poolName;
   }

   @Override
   public String toString() {
      return "TimeMap :: poolname : " + this.poolName + " instance id : " + this.instanceId;
   }

   public static TimeMap getInstance(String poolName) {
      if (poolName == null) {
         poolName = "default";
      }

      TimeMap timeMap = poolNameVsTimeMap.get(poolName);
      if (timeMap == null) {
         timeMap = new TimeMap(poolName);
         poolNameVsTimeMap.put(poolName, timeMap);
         logger.log(Level.FINE, "New TimeMap instance created for the poolName :: [{0}]", poolName);
      }

      return timeMap;
   }
}
