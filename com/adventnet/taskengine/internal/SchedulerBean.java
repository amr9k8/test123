package com.adventnet.taskengine.internal;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.mfw.service.ServiceUtil;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.taskengine.ScheduleRetryHandler;
import com.adventnet.taskengine.Scheduler;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.util.PersistenceUtil;
import com.adventnet.taskengine.util.ScheduleUtil;
import com.zoho.conf.Configuration;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SchedulerBean implements Scheduler {
   private transient Logger out = Logger.getLogger(this.getClass().getName());
   private static final int AUDIT_START_TIME = 1;
   private static final int AUDIT_END_TIME = 2;

   @Override
   public void preponeTask(Long instanceID) throws Exception {
      DataObject taskInputDO = PersistenceUtil.getTaskInputDO(instanceID);
      Row taskInputRow = taskInputDO.getFirstRow("Task_Input");
      String poolName = this.getPoolNameForTaskInput(taskInputRow);
      TimeMap.getInstance(poolName).removeTaskFromTimeMap(instanceID);
      TimeMap.getInstance(poolName).preponeTask(instanceID);
   }

   @Override
   public void executeAsynchronously(String taskClassName, long delay, Properties taskProps, Row auditRow, int transactionTime, String poolName) throws Exception {
      this.executeAsynchronously(taskClassName, delay, taskProps, auditRow, transactionTime, null, poolName);
   }

   @Override
   public void executeAsynchronously(String taskClassName, long delay, Properties taskProps, Row auditRow, int transactionTime, Object userObj, String poolName) throws Exception {
      long scheduleTime = System.currentTimeMillis() + delay;
      TaskContext context = new TaskContext();
      context.setUserObject(userObj);
      DataObject data = new WritableDataObject();
      if (auditRow != null) {
         data.addRow(auditRow);
         DataAccess.fillGeneratedValues(data);
         context.setAuditRow(auditRow);
      }

      Row row = new Row("TaskEngine_Task");
      row.set(3, taskClassName);
      data.addRow(row);
      Object taskEngID = row.get(1);
      row = new Row("Task_Input");
      row.set("TASK_ID", taskEngID);
      row.set("SCHEDULE_TIME", new Timestamp(scheduleTime));
      row.set("ACTUAL_SCHEDULED_TIME", new Timestamp(scheduleTime));
      Object taskInputID = row.get("INSTANCE_ID");
      data.addRow(row);
      if (taskProps != null && taskProps.size() > 0) {
         for (String key : taskProps.keySet()) {
            String value = taskProps.getProperty(key);
            row = new Row("Default_Task_Input");
            row.set("INSTANCE_ID", taskInputID);
            row.set("VARIABLE_NAME", key);
            row.set("VARIABLE_VALUE", value);
            data.addRow(row);
         }
      }

      context.setAsync(true);
      context.setTaskInputDO(data);
      context.setTransactionTime(transactionTime);
      if (poolName == null) {
         poolName = "asynchThreadPool";
      }

      if (PersistenceUtil.getPoolID(poolName) == null) {
         throw new IllegalArgumentException("No such Thread pool exists : " + poolName);
      } else {
         TimeMap.getInstance(poolName).addToTimeMap(null, scheduleTime, null, context);
      }
   }

   @Override
   public void executeAsynchronously(String taskClassName, long delay, Properties taskProps, Row auditRow, int transactionTime) throws Exception {
      this.executeAsynchronously(taskClassName, delay, taskProps, auditRow, transactionTime, null, null);
   }

   @Override
   public void executeAsynchronously(String taskClassName, long delay, Properties taskProps, Row auditRow, int transactionTime, Object userObj) throws Exception {
      this.executeAsynchronously(taskClassName, delay, taskProps, auditRow, transactionTime, userObj, null);
   }

   @Override
   public Future<?> forceExecuteTask(String taskClassName, long delay, Properties taskProps, Row auditRow, int transactionTime, Object userObj, String poolName) throws Exception {
      long scheduleTime = System.currentTimeMillis() + delay;
      TaskContext context = new TaskContext();
      context.setUserObject(userObj);
      DataObject data = new WritableDataObject();
      if (auditRow != null) {
         data.addRow(auditRow);
         DataAccess.fillGeneratedValues(data);
         context.setAuditRow(auditRow);
      }

      Row row = new Row("TaskEngine_Task");
      row.set(3, taskClassName);
      data.addRow(row);
      Object taskEngID = row.get(1);
      row = new Row("Task_Input");
      row.set("TASK_ID", taskEngID);
      row.set("SCHEDULE_TIME", new Timestamp(scheduleTime));
      row.set("ACTUAL_SCHEDULED_TIME", new Timestamp(scheduleTime));
      Object taskInputID = row.get("INSTANCE_ID");
      data.addRow(row);
      if (taskProps != null && taskProps.size() > 0) {
         for (String key : taskProps.keySet()) {
            String value = taskProps.getProperty(key);
            row = new Row("Default_Task_Input");
            row.set("INSTANCE_ID", taskInputID);
            row.set("VARIABLE_NAME", key);
            row.set("VARIABLE_VALUE", value);
            data.addRow(row);
         }
      }

      context.setAsync(true);
      context.setTaskInputDO(data);
      context.setTransactionTime(transactionTime);
      if (poolName == null) {
         poolName = "asynchThreadPool";
      }

      if (PersistenceUtil.getPoolID(poolName) == null) {
         throw new IllegalArgumentException("No such Thread pool exists : " + poolName);
      } else {
         context.setCurrentScheduleTime(scheduleTime);
         context.setActualScheduleTime(scheduleTime);
         ScheduledThreadPoolExecutor executor = PersistenceUtil.getExecutor(poolName);
         return executor.schedule(new ScheduleExecutor(poolName, context), delay, TimeUnit.MILLISECONDS);
      }
   }

   @Override
   public DataObject scheduleTask(String scheduleName, String taskName, DataObject input) throws Exception {
      DataObject scheduledTaskDO = PersistenceUtil.getScheduledTaskFromCache(scheduleName, taskName);
      Row stRow = scheduledTaskDO.getRow("Scheduled_Task");
      if (stRow != null) {
         int rescheduleMode = (Integer)stRow.get(4);
         int offset = (Integer)stRow.get(3);
         int transactionTime = (Integer)stRow.get(7);
         return this.scheduleTask(scheduleName, taskName, input, rescheduleMode, offset, transactionTime);
      } else {
         return this.scheduleTask(scheduleName, taskName, input, 2, 100, 0);
      }
   }

   @Override
   public DataObject scheduleTask(String scheduleName, String taskName, DataObject taskInput, int rescheduleMode, int offset) throws Exception {
      DataObject scheduledTaskDO = PersistenceUtil.getScheduledTaskFromCache(scheduleName, taskName);
      Row stRow = scheduledTaskDO.getRow("Scheduled_Task");
      if (stRow != null) {
         int transactionTime = (Integer)stRow.get(7);
         return this.scheduleTask(scheduleName, taskName, taskInput, rescheduleMode, offset, transactionTime);
      } else {
         return this.scheduleTask(scheduleName, taskName, taskInput, rescheduleMode, offset, 0);
      }
   }

   @Override
   public DataObject scheduleTask(String scheduleName, String taskName, DataObject taskInput, int rescheduleMode, int offset, int transactionTime) throws Exception {
      return this.scheduleTask(scheduleName, taskName, taskInput, rescheduleMode, offset, transactionTime, null);
   }

   @Override
   public DataObject scheduleTask(
      String scheduleName, String taskName, DataObject taskInput, int rescheduleMode, int offset, int transactionTime, String poolName
   ) throws Exception {
      if (scheduleName == null) {
         throw new Exception("The Schedule Name is null");
      } else if (taskName == null) {
         throw new Exception("The Task Name is null");
      } else if (taskInput == null) {
         throw new Exception("The TaskInput is null");
      } else {
         Long scheduleID = PersistenceUtil.getIDByNameForSchedule(scheduleName);
         Long taskID = PersistenceUtil.getIDByNameForTask(taskName);
         PersistenceUtil.checkAndAddScheduledTask(scheduleID, taskID, rescheduleMode, offset, transactionTime);
         DataObject schedule = PersistenceUtil.getSchedule(scheduleID, true);
         Long time = ScheduleUtil.calculateNextScheduleTime(schedule, -1L, false);
         if (time == -1L) {
            this.out.log(Level.SEVERE, "TaskInput is not scheduled as time is less than currentTime");
            return taskInput;
         } else {
            time = time + PersistenceUtil.getOffsetForScheduledTask(scheduleID, taskID);
            Row taskInputRow = taskInput.getFirstRow("Task_Input");
            taskInputRow.set("SCHEDULE_ID", scheduleID);
            taskInputRow.set("TASK_ID", taskID);
            taskInputRow.set("SCHEDULE_TIME", new Timestamp(time));
            taskInputRow.set("ACTUAL_SCHEDULED_TIME", new Timestamp(time));
            if (taskInputRow.get("POOL_ID") != null && poolName != null) {
               long pool_id = (Long)taskInputRow.get("POOL_ID");
               String pName = PersistenceUtil.getPoolName(pool_id);
               if (!poolName.equalsIgnoreCase(pName)) {
                  throw new IllegalArgumentException("PoolName mismatched for the specified poolID . It's not advisable to mention both poolID and poolName");
               }
            } else if (taskInputRow.get("POOL_ID") != null) {
               long pool_id = (Long)taskInputRow.get("POOL_ID");
               poolName = PersistenceUtil.getPoolName(pool_id);
               if (poolName == null) {
                  throw new Exception(pool_id + " doesn't exist in Threadpools.xml ... ");
               }
            } else {
               if (poolName == null) {
                  poolName = "default";
               }

               if (PersistenceUtil.getPoolID(poolName) == null) {
                  throw new Exception(poolName + " doesn't exist in Threadpools.xml ... ");
               }

               taskInputRow.set("POOL_ID", PersistenceUtil.getPoolID(poolName));
            }

            String threadPoolName = this.getPoolNameForTaskInput(taskInputRow);
            taskInput.updateRow(taskInputRow);
            taskInput = PersistenceUtil.getPersistence().add(taskInput);
            TimeMap.getInstance(threadPoolName).listener.newTaskAdded(taskInput);
            return taskInput;
         }
      }
   }

   @Override
   public void unscheduleTask(String scheduleName, String taskName) throws Exception {
      if (taskName == null) {
         throw new Exception("The Task Name is null");
      } else if (scheduleName == null) {
         throw new Exception("The ScheduleName is null");
      } else {
         Long scheduleID = PersistenceUtil.getIDByNameForSchedule(scheduleName);
         Long taskID = PersistenceUtil.getIDByNameForTask(taskName);
         this.stopTasks(PersistenceUtil.getAllTaskInput(scheduleID, taskID));
         this.unscheduleTask(scheduleID, taskID);
      }
   }

   @Override
   public void unscheduleTask(long scheduleID, long taskID) throws Exception {
      PersistenceUtil.unscheduleTask(scheduleID, taskID);
   }

   @Override
   public void setScheduledTaskSkipStatus(String scheduleName, String taskName, boolean skipStatus) throws Exception {
      long scheduleID = PersistenceUtil.getIDByNameForSchedule(scheduleName);
      long taskID = PersistenceUtil.getIDByNameForTask(taskName);
      this.setScheduledTaskSkipStatus(scheduleID, taskID, skipStatus);
   }

   @Override
   public void setScheduledTaskSkipStatus(long scheduleID, long taskID, boolean skipStatus) throws Exception {
      Boolean newSkipStatus = skipStatus;
      DataObject scheduledTask = PersistenceUtil.getScheduledTask(scheduleID, taskID);
      Row row = scheduledTask.getFirstRow("Scheduled_Task");
      row.set("SKIP_MISSED_SCHEDULE", newSkipStatus);
      scheduledTask.updateRow(row);
      PersistenceUtil.getPersistence().update(scheduledTask);
   }

   @Override
   public boolean getScheduledTaskSkipStatus(String scheduleName, String taskName) throws Exception {
      DataObject scheduledTask = PersistenceUtil.getScheduledTaskFromCache(scheduleName, taskName);
      Row tempRow = scheduledTask.getFirstRow("Scheduled_Task");
      return (Boolean)tempRow.get("SKIP_MISSED_SCHEDULE");
   }

   @Override
   public int getScheduledTaskStatus(String scheduleName, String taskName, String statusName) throws Exception {
      DataObject scheduledTask = PersistenceUtil.getScheduledTaskFromCache(scheduleName, taskName);
      Row tempRow = scheduledTask.getFirstRow("Scheduled_Task");
      return (Integer)tempRow.get(statusName);
   }

   @Override
   public void setScheduledTaskAdminStatus(String scheduleName, String taskName, int adminStatus) throws Exception {
      long scheduleID = PersistenceUtil.getIDByNameForSchedule(scheduleName);
      long taskID = PersistenceUtil.getIDByNameForTask(taskName);
      this.setScheduledTaskAdminStatus(scheduleID, taskID, adminStatus);
   }

   @Override
   public void setScheduledTaskAdminStatus(long scheduleID, long taskID, int adminStatus) throws Exception {
      List tableNames = new ArrayList();
      tableNames.add("Scheduled_Task");
      tableNames.add("Task_Input");
      Criteria criteria = new Criteria(Column.getColumn("Scheduled_Task", "SCHEDULE_ID"), scheduleID, 0);
      criteria = criteria.and(Column.getColumn("Scheduled_Task", "TASK_ID"), taskID, 0);
      DataObject dataObject = PersistenceUtil.getPersistence().get(tableNames, tableNames, criteria);
      if (!dataObject.isEmpty()) {
         Row schTaskRow = dataObject.getRow("Scheduled_Task");
         schTaskRow.set(5, adminStatus);
         dataObject.updateRow(schTaskRow);
         Iterator iterator = dataObject.getRows("Task_Input");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            this.setTaskInputAdminStatus((Long)row.get("INSTANCE_ID"), adminStatus);
         }

         PersistenceUtil.getPersistence().update(dataObject);
      }
   }

   @Override
   public int getScheduledTaskAdminStatus(String scheduleName, String taskName) throws Exception {
      return this.getScheduledTaskStatus(scheduleName, taskName, "ADMIN_STATUS");
   }

   @Override
   public int getTaskInputStatus(long instanceID, String statusName) throws Exception {
      DataObject ti = PersistenceUtil.getTaskInput(instanceID);
      Row tiRow = ti.getFirstRow("Task_Input");
      return (Integer)tiRow.get(statusName);
   }

   private String getPoolNameForTaskInput(Row taskInputRow) throws Exception {
      if (taskInputRow != null && taskInputRow.getTableName().equals("Task_Input")) {
         Long poolID = (Long)taskInputRow.get("POOL_ID");
         return PersistenceUtil.getPoolName(poolID);
      } else {
         throw new IllegalArgumentException("The row object should be of Task_Input table");
      }
   }

   @Override
   public void setTaskInputAdminStatus(long id, int adminStatusInt) throws Exception {
      Long instanceID = id;
      Integer adminStatus = adminStatusInt;
      DataObject taskInputDO = (DataObject)PersistenceUtil.getTaskInputDO(instanceID).clone();
      if (taskInputDO.isEmpty()) {
         this.out.log(Level.SEVERE, "Either there is no such Task_Input row found with the INSTANCE_ID :: [{0}]" + id);
      }

      Row taskInputRow = taskInputDO.getFirstRow("Task_Input");
      Integer oldAdminStatus = (Integer)taskInputRow.get("ADMIN_STATUS");
      if (adminStatus == oldAdminStatus) {
         this.out
            .log(
               Level.INFO,
               "Since the oldAdminStatus and the newAdminStatus are same the setTaskInputAdminStatus has returned without doing any change for the taskInput :: [{0}], newAdminStatus :: [{1}]",
               new Object[]{taskInputRow, adminStatus}
            );
      }

      String poolName = this.getPoolNameForTaskInput(taskInputRow);
      taskInputRow.set("ADMIN_STATUS", adminStatus);
      boolean shouldRunNow = this.isEqual(3, adminStatus);
      boolean wasRunningPreviously = this.isEqual(3, oldAdminStatus);
      if (!wasRunningPreviously && shouldRunNow) {
         long schTime = ScheduleUtil.calculateNextScheduleTime(taskInputDO, -1L, true);
         if (schTime != -1L) {
            taskInputRow.set("SCHEDULE_TIME", new Timestamp(schTime));
            taskInputRow.set("ACTUAL_SCHEDULED_TIME", new Timestamp(schTime));
         }

         taskInputDO.updateRow(taskInputRow);
         PersistenceUtil.getPersistence().update(taskInputDO);
         TimeMap.getInstance(poolName).addToTimeMap(taskInputDO);
      } else if (wasRunningPreviously && !shouldRunNow) {
         TimeMap.getInstance(poolName).removeTaskFromTimeMap(instanceID);
         taskInputDO.updateRow(taskInputRow);
         PersistenceUtil.getPersistence().update(taskInputDO);
      }
   }

   @Override
   public int getTaskInputAdminStatus(long instanceID) throws Exception {
      return this.getTaskInputStatus(instanceID, "ADMIN_STATUS");
   }

   @Override
   public void unscheduleTaskInput(long instanceID) throws Exception {
      DataObject data = PersistenceUtil.getTaskInput(instanceID);
      if (!data.isEmpty()) {
         this.stopTasks(data);
         PersistenceUtil.getPersistence().delete(data.getRow("Task_Input"));
      }
   }

   @Override
   public void unscheduleTaskInput(DataObject taskInputDO) throws Exception {
      if (taskInputDO == null) {
         throw new Exception("The TaskInput is null");
      } else {
         Row tiRow = taskInputDO.getRow("Task_Input");
         if (tiRow != null) {
            this.stopTasks(taskInputDO);
            PersistenceUtil.getPersistence().delete(tiRow);
         }
      }
   }

   @Override
   public void updateTaskInput(DataObject taskInput) throws Exception {
      if (taskInput != null && taskInput.getRow("Task_Input") != null) {
         PersistenceUtil.getPersistence().update(taskInput);
         Row row = taskInput.getRow("Task_Input");
         Long instanceID = (Long)row.get("INSTANCE_ID");
         Integer adminStatus = (Integer)row.get("ADMIN_STATUS");
         this.setTaskInputAdminStatus(instanceID, adminStatus);
      }
   }

   @Override
   public void setScheduledTaskAuditStatus(String scheduleName, String taskName, boolean auditStatus) throws Exception {
      long scheduleID = PersistenceUtil.getIDByNameForSchedule(scheduleName);
      long taskID = PersistenceUtil.getIDByNameForTask(taskName);
      this.setScheduledTaskAuditStatus(scheduleID, taskID, auditStatus);
   }

   @Override
   public void setScheduledTaskAuditStatus(long scheduleID, long taskID, boolean auditStatus) throws Exception {
      Boolean newAuditStatus = auditStatus;
      DataObject scheduledTask = PersistenceUtil.getScheduledTask(scheduleID, taskID);
      Row row = scheduledTask.getFirstRow("Scheduled_Task");
      row.set("AUDIT_FLAG", newAuditStatus);
      scheduledTask.updateRow(row);
      PersistenceUtil.getPersistence().update(scheduledTask);
   }

   @Override
   public boolean getScheduledTaskAuditStatus(String scheduleName, String taskName) throws Exception {
      DataObject scheduledTask = PersistenceUtil.getScheduledTaskFromCache(scheduleName, taskName);
      Row tempRow = scheduledTask.getFirstRow("Scheduled_Task");
      return (Boolean)tempRow.get("AUDIT_FLAG");
   }

   @Override
   public void setRemoveOnExpiryStatus(String scheduleName, String taskName, boolean expiryStatus) throws Exception {
      long scheduleID = PersistenceUtil.getIDByNameForSchedule(scheduleName);
      long taskID = PersistenceUtil.getIDByNameForTask(taskName);
      this.setRemoveOnExpiryStatus(scheduleID, taskID, expiryStatus);
   }

   @Override
   public void setRemoveOnExpiryStatus(long scheduleID, long tskID, boolean expiryStatus) throws Exception {
      Boolean newExpiryStatus = expiryStatus;
      DataObject scheduledTask = PersistenceUtil.getScheduledTask(scheduleID, tskID);
      Row row = scheduledTask.getFirstRow("Scheduled_Task");
      row.set("REMOVE_ON_EXPIRY", newExpiryStatus);
      scheduledTask.updateRow(row);
      PersistenceUtil.getPersistence().update(scheduledTask);
   }

   @Override
   public boolean getRemoveOnExpiryStatus(String scheduleName, String taskName) throws Exception {
      DataObject scheduledTask = PersistenceUtil.getScheduledTaskFromCache(scheduleName, taskName);
      Row tempRow = scheduledTask.getFirstRow("Scheduled_Task");
      return (Boolean)tempRow.get("REMOVE_ON_EXPIRY");
   }

   @Override
   public long createSchedule(DataObject sch) throws Exception {
      return PersistenceUtil.addSchedule(sch);
   }

   private void stopTasks(DataObject taskInputsDO) throws Exception {
      Iterator iterator = taskInputsDO.getRows("Task_Input");

      while (iterator.hasNext()) {
         Row taskInputRow = (Row)iterator.next();
         this.stopTask(taskInputRow);
      }
   }

   private void stopTask(Row taskInputRow) throws Exception {
      Long instanceID = (Long)taskInputRow.get("INSTANCE_ID");
      String poolName = this.getPoolNameForTaskInput(taskInputRow);
      TaskContext context = TimeMap.getInstance(poolName).getTaskContextFromExecutingTasks(instanceID);
      if (context != null) {
         context.setAdminStatus(false);
         context.getTaskInstance().stopTask();
      }

      Long previousScheduledTime = TimeMap.getInstance(poolName).removeTaskFromTimeMap(instanceID);
      if (previousScheduledTime != null) {
         this.out
            .log(
               Level.FINE,
               "removeSchedule :: TaskInput instanceID :: [{0}] has been removed from TimeMap which has been scheduled to execute at [{1}]",
               new Object[]{instanceID, new Date(previousScheduledTime)}
            );
      }
   }

   @Override
   public void removeSchedule(long scheduleID) throws Exception {
      DataObject allTaskInputs = PersistenceUtil.getAllTaskInput(scheduleID);
      this.out.log(Level.FINE, "allTaskInputs :: [{0}]", allTaskInputs);
      this.stopTasks(allTaskInputs);
      PersistenceUtil.removeSchedule(scheduleID);
   }

   @Override
   public void updateSchedule(DataObject schedule) throws Exception {
      DataObject dob = PersistenceUtil.updateSchedule(schedule);
      this.out.log(Level.FINE, "dob :: [{0}]", dob);
      Long scheduleId = (Long)dob.getFirstValue("Schedule", "SCHEDULE_ID");
      Long prevExecTime = -1L;
      Long timeObj = ScheduleUtil.calculateNextScheduleTime(schedule, prevExecTime, true);
      this.out.log(Level.FINE, "timeObj :: [{0}]", new Date(timeObj));
      DataObject taskInput = PersistenceUtil.getAllTaskInput(scheduleId);
      this.out.log(Level.FINE, "taskInput :: [{0}]", taskInput);
      this.updateScheduleTimeInTaskInput(taskInput, timeObj);
   }

   private void updateScheduleTimeInTaskInput(DataObject taskInput, Long scheduleTime) throws Exception {
      Iterator taskInputIter = taskInput.getRows("Task_Input");

      while (taskInputIter.hasNext()) {
         Row taskInputRow = (Row)taskInputIter.next();
         List tableList = taskInput.getTableNames();
         DataObject newTaskInput = (DataObject)taskInput.getDataObject(tableList, taskInputRow).clone();
         String poolName = this.getPoolNameForTaskInput(taskInputRow);
         Row newTaskInputRow = newTaskInput.getRow("Task_Input");
         long time = scheduleTime;
         newTaskInputRow.set("SCHEDULE_TIME", time == -1L ? null : new Timestamp(time));
         newTaskInputRow.set("ACTUAL_SCHEDULED_TIME", time == -1L ? null : new Timestamp(time));
         newTaskInput.updateRow(newTaskInputRow);
         Long previousScheduledTime = TimeMap.getInstance(poolName).removeTaskFromTimeMap((Long)taskInputRow.get("INSTANCE_ID"));
         TimeMap.getInstance(poolName).addToTimeMap(newTaskInput);
         if (previousScheduledTime != null) {
            this.out
               .log(
                  Level.FINE,
                  "Removed the task from the thread pool :: [{0}] scheduled at :: [{1}] and added to execute at :: [{2}]",
                  new Object[]{poolName, new Date(previousScheduledTime), new Date(scheduleTime)}
               );
         }

         if (!System.getProperty("ignore.scheduler", "false").equalsIgnoreCase("true")) {
            TaskEngineService.updateController.batchUpdate();
         }

         PersistenceUtil.getPersistence().update(newTaskInput);
      }
   }

   @Override
   public void stopScheduler() throws Exception {
      TaskEngineService taskEngineService = (TaskEngineService)ServiceUtil.lookup("TaskEngineService");
      taskEngineService.stop();
   }

   @Override
   public List getAllTaskInput(String scheduleName, String taskName) throws Exception {
      if (scheduleName == null) {
         throw new Exception("The Schedule Name is null");
      } else if (taskName == null) {
         throw new Exception("The Task Name is null");
      } else {
         long id = PersistenceUtil.getIDByNameForSchedule(scheduleName);
         long id1 = PersistenceUtil.getIDByNameForTask(taskName);
         return this.getAllTaskInput(id, id1);
      }
   }

   @Override
   public List getAllTaskInput(Long scheduleID, Long taskID) throws Exception {
      if (scheduleID == null) {
         throw new Exception("The Schedule ID is null");
      } else if (taskID == null) {
         throw new Exception("The Task ID is null");
      } else {
         DataObject taskInput = PersistenceUtil.getAllTaskInput(scheduleID, taskID);
         List returnList = new ArrayList();
         Iterator it = taskInput.getRows("Task_Input");

         while (it.hasNext()) {
            Row tempRow = (Row)it.next();
            List s = new ArrayList();
            s.add("Task_Input");
            s.add("Default_Task_Input");
            DataObject newObject = taskInput.getDataObject(s, tempRow);
            newObject.updateRow(tempRow);
            returnList.add(newObject);
         }

         return returnList;
      }
   }

   @Override
   public DataObject getAllSchedules() throws Exception {
      return PersistenceUtil.getAllSchedules();
   }

   @Override
   public void setBatchProperties(long tolerance, long period) throws Exception {
      TaskEngineService.setBatchUpdatePeriod(period);
      TaskEngineService.updateController.setToleranceLevel(tolerance);
   }

   @Override
   public TaskContext executeTask(TaskContext taskContext) throws Throwable {
      Task instance = taskContext.getTaskInstance();
      taskContext.setExecutionStartTime(System.currentTimeMillis());
      boolean auditFlag = taskContext.getAuditRow() != null;
      if (auditFlag) {
         this.audit(taskContext, 1, "PROCESSING");
      }

      MonitoringScheduler monschedule = null;
      String config = PersistenceInitializer.getConfigurationValue("MonitoringConfiguration");

      try {
         if (config != null && config.equals("yes")) {
            String monschedulerbean = "com.zoho.taskengine.internal.MonitoringSchedulerBean";
            monschedule = (MonitoringScheduler)Thread.currentThread().getContextClassLoader().loadClass(monschedulerbean).newInstance();
         } else {
            this.out.log(Level.FINE, "Configuration not set. Hence Monitoring cannot be enabled");
         }
      } catch (UnsupportedClassVersionError var13) {
         this.out.log(Level.INFO, "Monitoring cannot be enable in JDK5");
      }

      if (monschedule != null) {
         monschedule.initializeInstrumentation(taskContext);
      }

      try {
         taskContext.setTaskIsExecuting();
         instance.executeTask(taskContext);
         if (monschedule != null) {
            monschedule.finishInstrumentation(0, null);
         }
      } catch (Throwable var11) {
         if (monschedule != null) {
            monschedule.finishInstrumentation(1, var11);
         }

         throw var11;
      } finally {
         taskContext.setExecutionEndTime(System.currentTimeMillis());
      }

      return taskContext;
   }

   @Override
   public void reschedule(TaskContext context, String execStatus) throws Exception {
      Long instanceID = context.getID();
      Row schRow = context.getScheduledTaskRow();
      Row tiRow = context.getTaskInputRow();
      DataObject schedule = context.getTaskInputDO();
      boolean expiryFlag = (Boolean)schRow.get(10);
      Integer scheduleMode = (Integer)schRow.get(4);
      Long scheduleTime = null;
      if (context.getScheduleType() == 6) {
         scheduleTime = context.getActualScheduleTime();
      } else if (schedule.getRow("Calendar") != null && schedule.getRow("Calendar_Periodicity") == null) {
         scheduleTime = context.getCurrentScheduleTime();
         if (scheduleTime < 1L) {
            System.out.println("scheduleTime is less than 1 hence it is set as -1");
            scheduleTime = -1L;
         }
      } else if (scheduleMode == 1) {
         scheduleTime = context.getExecutionStartTime();
      } else if (scheduleMode == 2) {
         scheduleTime = context.getExecutionEndTime();
      } else if (scheduleMode == -1) {
         Row perRow = schedule.getRow("Periodic");
         if (perRow != null) {
            Object startDate = perRow.get("START_DATE");
            scheduleTime = startDate != null ? ((Timestamp)startDate).getTime() : -1L;
         } else {
            scheduleTime = -1L;
         }
      } else {
         scheduleTime = context.getCurrentScheduleTime();
      }

      Long nextScheduleTime = null;
      long retryScheduleTime = -1L;
      if (execStatus.equalsIgnoreCase("SUCCESS")) {
         if (context.getRetryAttempt() != 0) {
            context.resetRetryAttempt();
            this.resetRetriedCount(context);
            nextScheduleTime = ScheduleUtil.calculateNextScheduleTime(
               schedule, scheduleTime == -1L ? scheduleTime : ((Timestamp)tiRow.get("SCHEDULE_TIME")).getTime(), true, context.getScheduleType()
            );
         } else {
            nextScheduleTime = ScheduleUtil.calculateNextScheduleTime(schedule, scheduleTime, true, context.getScheduleType());
         }

         context.setCurrentScheduleTime(scheduleTime);
         context.setScheduleType(5);
         TimeMap.getInstance(context.getPoolName()).removeExecutingTask(context);
      } else {
         String retryHandlerClassName = (String)schRow.get(11);
         if (retryHandlerClassName != null) {
            context.incrementRetryAttempt();
            ScheduleRetryHandler retryHandler = (ScheduleRetryHandler)PersistenceUtil.getClass(retryHandlerClassName).newInstance();
            retryScheduleTime = retryHandler.getNextScheduleTime(context, scheduleTime);
         }

         if (retryScheduleTime == -1L) {
            context.resetRetryAttempt();
            this.resetRetriedCount(context);
            nextScheduleTime = ScheduleUtil.calculateNextScheduleTime(schedule, scheduleTime, true, context.getScheduleType());
            context.setCurrentScheduleTime(scheduleTime);
            context.setScheduleType(5);
         } else {
            nextScheduleTime = retryScheduleTime;
         }
      }

      this.out.log(Level.FINE, "instanceID :: [{0}] has been rescheduled at [{1}]", new Object[]{instanceID, new Date(nextScheduleTime)});
      if (context.getRetryAttempt() == 0) {
         TaskEngineService.updateController.addToBatch(nextScheduleTime, instanceID);
         this.updateRemindStatus(context);
         this.resetRemindedCount(context);
         if (expiryFlag && nextScheduleTime == -1L) {
            this.out.log(Level.FINE, "Task_Input instance removed as it got expired ", schRow);
            PersistenceUtil.getPersistence().delete(tiRow);
         }
      }

      if (context.isAdminStatusEnabled()
         && nextScheduleTime != -1L
         && (nextScheduleTime < System.currentTimeMillis() + RefreshController.REFRESH_TIMELIMIT || execStatus.equalsIgnoreCase("FAILURE"))) {
         boolean isReminderEnabled = context.getRemindBefore() > 0;
         if (context.getRetryAttempt() > 0) {
            this.out
               .log(
                  Level.INFO,
                  "Task ID :: [{0}], Retry Count :: [{1}], Next Excecution Time :: [{2}] ",
                  new Object[]{context.getTaskID(), context.getRetryAttempt(), nextScheduleTime}
               );
         }

         this.out
            .log(
               Level.FINE,
               "instanceID [{0}] has been added once again in TimeMap for the nextScheduleTime :: [{1}]",
               new Object[]{instanceID, new Date(nextScheduleTime)}
            );
         if (context.getRetryAttempt() != 0) {
            this.out.log(Level.INFO, "Adding to TimeMap with the same context.");
            TimeMap.getInstance(context.getPoolName()).removeExecutingTask(context);
            TimeMap.getInstance(context.getPoolName()).addToTimeMap(instanceID, nextScheduleTime, context);
         } else {
            this.out.log(Level.INFO, "Adding to TimeMap with different context.");
            TimeMap.getInstance(context.getPoolName()).removeExecutingTask(context);
            TimeMap timeMap = TimeMap.getInstance(context.getPoolName());
            timeMap.addToTimeMap(
               instanceID, isReminderEnabled ? nextScheduleTime - TaskEngineService.getTimeInMillis(context.getRemindBefore()) : nextScheduleTime
            );
            if (isReminderEnabled) {
               this.out
                  .log(
                     Level.INFO,
                     "Added reminder task to TimeMap with InstanceId: {0} having reminder time : {1} ",
                     new Object[]{instanceID, new Timestamp(nextScheduleTime - TaskEngineService.getTimeInMillis(context.getRemindBefore()))}
                  );
            }
         }
      }
   }

   private void resetRemindedCount(TaskContext context) throws Exception {
      if (context.isRemindTask() && context.getMaxReminderLimit() != -1) {
         UpdateQuery update = new UpdateQueryImpl("Scheduled_Task");
         update.setUpdateColumn("REMINDED_COUNT", 0);
         Criteria c = new Criteria(Column.getColumn("Scheduled_Task", "SCHEDULE_ID"), context.getScheduleID(), 0)
            .and(new Criteria(Column.getColumn("Scheduled_Task", "TASK_ID"), context.getTaskID(), 0));
         update.setCriteria(c);
         PersistenceUtil.getPersistence().update(update);
      }
   }

   private void updateRemindStatus(TaskContext context) throws Exception {
      if (context.isRemindTask()) {
         UpdateQuery update = new UpdateQueryImpl("Task_Input");
         update.setUpdateColumn("LAST_REMINDER_STATUS", -1);
         Criteria c = new Criteria(Column.getColumn("Task_Input", "INSTANCE_ID"), context.getID(), 0);
         update.setCriteria(c);
         PersistenceUtil.getPersistence().update(update);
      }
   }

   private void resetRetriedCount(TaskContext context) throws Exception {
      if (Configuration.getBoolean("save.retry.state", "false")) {
         context.resetRetriedCount();
         UpdateQuery updateRetryRow = new UpdateQueryImpl("ScheduledTask_Retry");
         updateRetryRow.setUpdateColumn("RETRIED_COUNT", 0);
         Criteria c = new Criteria(Column.getColumn("ScheduledTask_Retry", "SCHEDULE_ID"), context.getScheduleID(), 0);
         Criteria c1 = new Criteria(Column.getColumn("ScheduledTask_Retry", "TASK_ID"), context.getTaskID(), 0);
         updateRetryRow.setCriteria(c.and(c1));
         PersistenceUtil.getPersistence().update(updateRetryRow);
      }
   }

   private boolean isEqual(Integer num1, Integer num2) {
      return num1.equals(num2);
   }

   @Override
   public void audit(TaskContext taskContext, int auditType, String taskState) throws Exception {
      Row auditRow = taskContext.getAuditRow();
      DataObject auditObject = null;
      auditObject = PersistenceUtil.getPersistence().constructDataObject();
      if (auditType == 1) {
         if (!taskContext.getPoolName().equalsIgnoreCase("asynchThreadPool")) {
            Long taskID = taskContext.getTaskID();
            auditRow.set(7, taskID);
            Long scheduleID = taskContext.getScheduleID();
            auditRow.set("SCHEDULE_ID", scheduleID);
            String scheduleName = (String)taskContext.getTaskInputDO().getRow("Schedule").get(2);
            auditRow.set(3, scheduleName);
            Long instanceID = taskContext.getID();
            auditRow.set(4, instanceID);
            String taskName = (String)taskContext.getTaskRow().get(2);
            auditRow.set(8, taskName);
         } else {
            auditRow.set(3, "ASYNCHRONOUS TASK");
            auditRow.set(8, (String)taskContext.getTaskRow().get(3));
         }

         Long scheduleStartTime = taskContext.getExecutionStartTime();
         auditRow.set(5, new Timestamp(scheduleStartTime));
         auditRow.set(6, new Timestamp(0L));
         auditRow.set(11, new Timestamp(taskContext.getCurrentScheduleTime()));
         if (taskContext.getRetryAttempt() == 0) {
            auditRow.set("TASK_EXECUTION_STATUS", taskState);
         } else {
            auditRow.set("TASK_EXECUTION_STATUS", "RETRY_" + taskContext.getRetryAttempt() + "_" + taskState);
         }

         auditObject.addRow(auditRow);
      } else {
         auditObject.addRow(auditRow);
         ((WritableDataObject)auditObject).clearOperations();
         auditRow.set(6, new Timestamp(taskContext.getExecutionEndTime()));
         if (taskContext.getRetryAttempt() == 0) {
            auditRow.set(9, taskState);
         } else {
            auditRow.set(9, "RETRY_" + taskContext.getRetryAttempt() + "_" + taskState);
         }

         auditRow.set(10, taskContext.getAuditStatusMessage());
         auditObject.updateRow(auditRow);
      }

      DataObject extdAudit = taskContext.getAuditInfo();
      if (extdAudit != null) {
         List tableNames = extdAudit.getTableNames();

         for (String tableName : com.adventnet.persistence.PersistenceUtil.sortTables(tableNames)) {
            if (!tableName.equals("Schedule_Audit")) {
               Iterator rowIter = extdAudit.getRows(tableName);
               com.adventnet.persistence.PersistenceUtil.addChildRowsIntoDO(auditObject, rowIter);
            }
         }
      }

      this.out.log(Level.FINE, "The updated Audit oject is {0}", new Object[]{auditObject});
      PersistenceUtil.getPurePersistenceLiteNoTrans().update(auditObject);
      auditRow = auditObject.getRow("Schedule_Audit");
      taskContext.setAuditInfo(auditObject);
      if (auditType == 2) {
         taskContext.clearAuditRow();
      }
   }

   @Override
   public void updateNextScheduleTime(UpdateQuery query) throws Exception {
      DataAccess.update(query);
   }
}
