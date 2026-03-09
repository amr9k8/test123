package com.adventnet.taskengine.internal;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.mfw.message.MessageListener;
import com.adventnet.mfw.message.Messenger;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.Scheduler;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskCompletionHandler;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.util.PersistenceUtil;
import com.zoho.conf.Configuration;
import java.sql.Timestamp;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.transaction.TransactionManager;

public class ScheduleExecutor implements Runnable, MessageListener {
   private static Logger out = Logger.getLogger(ScheduleExecutor.class.getName());
   private static int count = 0;
   private int instanceid = 0;
   private String poolName;
   private TaskContext context = null;

   public ScheduleExecutor(String poolName, TaskContext taskContext) throws Exception {
      this.poolName = poolName;
      this.instanceid = ++count;
      this.registerForServerShutDownNotification();
      this.context = taskContext;
   }

   public void onMessage(Object notifyObject) {
      try {
         out.log(Level.FINE, "[{0}] received the SERVER_SHUTDOWN_NOTIFICATION", this);
         if (this.context != null) {
            Properties properties = (Properties)notifyObject;
            out.log(Level.FINE, "properties got from notification :: [{0}]", properties);
            Task task = this.context.getTaskInstance();
            task.stopTask();
            out.log(Level.FINE, "Successfully stopped the task [{0}] which was executing.", task);
         }
      } catch (Exception var4) {
         out.log(Level.SEVERE, "Exception occurred while stopping the task in ScheduleExecutor.onMessage method :: [{0}]", (Throwable)var4);
      }
   }

   private void registerForServerShutDownNotification() throws Exception {
      Messenger.subscribe("SERVER_SHUTDOWN_NOTIFICATION", this, false, null);
   }

   private void unregisterForServerShutDownNotification() throws Exception {
      Messenger.unsubscribe("SERVER_SHUTDOWN_NOTIFICATION", this);
   }

   @Override
   public void run() {
      int status = 0;
      int lastRemindStatus = this.context.getRemindStatus();
      boolean isRemindTask = this.context.isRemindTask();
      if (isRemindTask && (lastRemindStatus == -1 || lastRemindStatus == 2)) {
         long time = -1L;
         boolean isContextRemovedFromExecutingTasks = false;

         try {
            if (this.context.getCurrentScheduleTime() == 0L) {
               this.context.setCurrentScheduleTime(System.currentTimeMillis());
            }

            this.updateActualScheduledTime();
            out.log(Level.FINE, "RemindTask is about to start for  : {0}", this.context.getID());
            status = this.context.getTaskInstance().remindTask(this.context);
            byte var36;
            if (status <= 0) {
               time = -1L;
               var36 = 3;
            } else {
               long taskExecutionTime = this.context.getCurrentScheduleTime();
               long currentTime = System.currentTimeMillis();
               long deferredTime = taskExecutionTime < currentTime ? currentTime : taskExecutionTime;
               time = deferredTime + TaskEngineService.getTimeInMillis(status);
               var36 = 2;
            }

            out.log(Level.FINE, "Deferred Time calculated as per returned value  from remindTask : {0}", new Timestamp(time));
            if (this.context.getMaxReminderLimit() > 0) {
               this.context.incrementRemindedCount();
               this.updateRemindedCountInDB();
               if (this.context.getRemindedCount() == this.context.getMaxReminderLimit() && status != 0) {
                  out.log(
                     Level.WARNING,
                     "As the Reminder maximum limit is reached, task execution will continue for schedule having instanceID : {0}",
                     this.context.getID()
                  );
                  var36 = 3;
               }
            }

            if (this.context.getExecuteWithInTime() > 0 && status != 0) {
               long deferredTime = this.context.getCurrentScheduleTime() + TaskEngineService.getTimeInMillis(status);
               long executeWithinTime = this.context.getConfiguredScheduleTime() + TaskEngineService.getTimeInMillis(this.context.getExecuteWithInTime());
               if (deferredTime > executeWithinTime) {
                  out.log(
                     Level.WARNING,
                     "As the Reminder can't be allowed beyond remind within time, task execution will continue for schedule having instanceID : {0}",
                     this.context.getID()
                  );
                  time = -1L;
                  var36 = 3;
               }
            }

            this.addRemindAudit(time);
            this.updateRemindDetails(time, var36);
            this.removeFromExecutingTask(this.context);
            isContextRemovedFromExecutingTasks = true;
            long refreshControllerTimeRange = System.currentTimeMillis() + TaskEngineService.refreshPeriod;
            if (time != -1L && var36 == 2) {
               long reminderTime = time - TaskEngineService.getTimeInMillis(this.context.getRemindBefore());
               out.log(Level.FINE, "Next Reminder Time : {0}", new Timestamp(reminderTime));
               out.log(Level.FINE, "RefreshController Limit : {0}", new Timestamp(refreshControllerTimeRange));
               if (reminderTime < refreshControllerTimeRange) {
                  out.log(
                     Level.INFO,
                     "Adding reminder task to TimeMap  after deferring with InstanceId: {0} having reminder time : {1} ",
                     new Object[]{this.context.getID(), new Timestamp(reminderTime)}
                  );
                  TimeMap.getInstance(this.context.getPoolName()).addToTimeMap(this.context.getID(), reminderTime);
               }
            }

            if (var36 == 3) {
               long scheduledTime = time == -1L ? this.context.getCurrentScheduleTime() : time;
               if (scheduledTime < refreshControllerTimeRange) {
                  out.log(
                     Level.INFO,
                     "Adding scheduled task to TimeMap  with InstanceId: {0} having scheduled time : {1} ",
                     new Object[]{this.context.getID(), new Timestamp(scheduledTime)}
                  );
                  TimeMap.getInstance(this.context.getPoolName()).addToTimeMap(this.context.getID(), scheduledTime);
               }
            }
         } catch (Exception var32) {
            out.log(Level.SEVERE, "Exception while reminding the Task:{0}", (Throwable)var32);
         } finally {
            if (!isContextRemovedFromExecutingTasks) {
               this.removeFromExecutingTask(this.context);
            }
         }
      }

      if (isRemindTask && this.context.getRemindStatus() == 3 || !isRemindTask) {
         boolean remove = true;

         try {
            out.log(Level.FINE, "Task assigned for execution : {0}", this.context.getID());
            long scheduletime = this.context.getCurrentScheduleTime();
            long currentTime = System.currentTimeMillis();
            long delay = scheduletime - currentTime;
            if (delay > 0L) {
               out.log(Level.FINE, "Going to sleep for : {0} millis", delay);
               Thread.sleep(delay + 500L);
            }

            remove = this.executeNextTask(this.context);
         } catch (Throwable var31) {
            out.log(Level.SEVERE, "", var31);
         } finally {
            if (remove) {
               this.removeFromExecutingTask(this.context);
            }

            try {
               Runnable runnable = new Runnable() {
                  @Override
                  public void run() {
                     boolean isSuccess = ScheduleExecutor.this.context.isSuccess();

                     try {
                        TaskCompletionHandler handlerInstance = ScheduleExecutor.this.context.getTaskHandlerInstance();
                        if (handlerInstance != null) {
                           if (isSuccess) {
                              handlerInstance.onSuccess(ScheduleExecutor.this.context);
                           } else {
                              handlerInstance.onFailure(ScheduleExecutor.this.context);
                           }
                        }
                     } catch (Exception var4) {
                        ScheduleExecutor.out.log(Level.SEVERE, "", (Throwable)var4);
                     }
                  }
               };
               SimpleThreadFactory stf = new SimpleThreadFactory("TaskCompletionThread");
               Thread t = stf.newThread(runnable);
               t.start();
               this.unregisterForServerShutDownNotification();
            } catch (Exception var30) {
               var30.printStackTrace();
               out.log(Level.SEVERE, "", (Throwable)var30);
            }
         }
      }
   }

   private void removeFromExecutingTask(TaskContext ctx) {
      try {
         if (ctx != null) {
            out.log(Level.INFO, "Removing task context from Executing Task list : {0}", ctx);
            TimeMap.getInstance(this.poolName).removeExecutingTask(ctx);
         }
      } catch (Exception var3) {
         out.log(Level.INFO, "Exception occured while removeExecutingTask :: ", (Throwable)var3);
      }
   }

   private boolean executeNextTask(TaskContext context) throws Throwable {
      boolean toBeRemoved = true;
      Scheduler executorBean = null;
      String beanName = "ScheduleExecutorWT";
      String execStatus = "SUCCESS";
      if (context == null) {
         return toBeRemoved;
      } else {
         DataObject taskInputDO = context.getTaskInputDO();
         if (taskInputDO != null && context.isAdminStatusEnabled()) {
            int transactionTime = 0;
            transactionTime = context.getTransactionTime();
            out.log(Level.FINE, "transactionTime :: [{0}]", transactionTime);
            TransactionManager temp = PersistenceUtil.getTransactionManager();
            temp.setTransactionTimeout(PersistenceUtil.getTransactionTimeOut());
            if (transactionTime > 0) {
               temp.setTransactionTimeout(transactionTime);
            } else if (transactionTime < 0) {
               beanName = "ScheduleExecutorNT";
            }

            executorBean = (Scheduler)BeanUtil.lookup(beanName);

            try {
               executorBean.executeTask(context);
               context.setExecutionStatus(true);
            } catch (Throwable var20) {
               execStatus = "FAILURE";
               context.setExecutionStatus(false);
               out.log(Level.SEVERE, "Exception in the Task:{0}", var20);
            } finally {
               UpdateQuery updateTask_InputRow = new UpdateQueryImpl("Task_Input");
               updateTask_InputRow.setUpdateColumn("EXECUTION_START_TIME", new Timestamp(context.getExecutionStartTime()));
               if (!execStatus.equalsIgnoreCase("FAILURE")) {
                  updateTask_InputRow.setUpdateColumn("EXECUTION_FINISH_TIME", new Timestamp(context.getExecutionEndTime()));
               }

               updateTask_InputRow.setCriteria(new Criteria(Column.getColumn("Task_Input", "INSTANCE_ID"), context.getID(), 0));
               DataAccess.update(updateTask_InputRow);
               if (context.getAuditRow() != null) {
                  executorBean.audit(context, 2, !context.isSuccess() ? "FAILURE" : "SUCCESS");
               }

               if (Configuration.getBoolean("save.retry.state", "false")) {
                  if (!context.isSuccess() && context.getRetryAttempt() != 0) {
                     context.incrementRetriedCount();
                     UpdateQuery updateRetryRow = new UpdateQueryImpl("ScheduledTask_Retry");
                     updateRetryRow.setUpdateColumn("RETRIED_COUNT", context.getRetryAttempt());
                     Criteria c = new Criteria(Column.getColumn("ScheduledTask_Retry", "SCHEDULE_ID"), context.getScheduleID(), 0);
                     Criteria c1 = new Criteria(Column.getColumn("ScheduledTask_Retry", "TASK_ID"), context.getTaskID(), 0);
                     updateRetryRow.setCriteria(c.and(c1));
                     DataAccess.update(updateRetryRow);
                  }

                  if (context.isSuccess() && context.getRetriedCount() != 0) {
                     context.resetRetriedCount();
                     UpdateQuery updateRetryRow = new UpdateQueryImpl("ScheduledTask_Retry");
                     updateRetryRow.setUpdateColumn("RETRIED_COUNT", 0);
                     Criteria c = new Criteria(Column.getColumn("ScheduledTask_Retry", "SCHEDULE_ID"), context.getScheduleID(), 0);
                     Criteria c1 = new Criteria(Column.getColumn("ScheduledTask_Retry", "TASK_ID"), context.getTaskID(), 0);
                     updateRetryRow.setCriteria(c.and(c1));
                     DataAccess.update(updateRetryRow);
                  }
               }

               this.removeFromExecutingTask(context);
               toBeRemoved = false;
               if (!context.getPoolName().equalsIgnoreCase("asynchThreadPool")) {
                  executorBean.reschedule(context, execStatus);
               }
            }

            return toBeRemoved;
         } else {
            out.log(
               Level.SEVERE,
               "Not scheduling this TaskInput of instanceID :: [{0}], since it is not found in the DB :: [{1}]",
               new Object[]{context.getID(), taskInputDO}
            );
            return toBeRemoved;
         }
      }
   }

   public String getPoolName() {
      return this.poolName;
   }

   private void updateRemindedCountInDB() throws Exception {
      UpdateQuery update = new UpdateQueryImpl("Scheduled_Task");
      update.setUpdateColumn("REMINDED_COUNT", this.context.getRemindedCount());
      Criteria c = new Criteria(Column.getColumn("Scheduled_Task", "SCHEDULE_ID"), this.context.getScheduleID(), 0)
         .and(new Criteria(Column.getColumn("Scheduled_Task", "TASK_ID"), this.context.getTaskID(), 0));
      update.setCriteria(c);
      out.log(Level.FINER, "Going to update reminder count in database as follows : {0}", RelationalAPI.getInstance().getUpdateSQL(update));
      PersistenceUtil.getPersistence().update(update);
   }

   private void addRemindAudit(long time) throws Exception {
      DataObject auditObject = null;
      auditObject = PersistenceUtil.getPersistence().constructDataObject();
      Row remindAudit = new Row("Reminder_Audit");
      remindAudit.set("TASK_INPUT_ID", this.context.getID());
      remindAudit.set("SCHEDULE_ID", this.context.getScheduleID());
      remindAudit.set("TASK_ID", this.context.getTaskID());
      remindAudit.set("SCHEDULED_TIME", new Timestamp(this.context.getCurrentScheduleTime()));
      remindAudit.set("REMINDER_EXECUTED_TIME", new Timestamp(System.currentTimeMillis()));
      if (time != -1L) {
         remindAudit.set("RESCHEDULE_TIME", new Timestamp(time));
      }

      auditObject.addRow(remindAudit);
      out.log(Level.FINER, "Going to add audit row for Remind Audit: {0}", remindAudit);
      PersistenceUtil.getPersistence().add(auditObject);
   }

   private void updateRemindDetails(long time, int lastRemindStatus) throws Exception {
      UpdateQuery update = new UpdateQueryImpl("Task_Input");
      if (time != -1L) {
         update.setUpdateColumn("SCHEDULE_TIME", new Timestamp(time));
      }

      update.setUpdateColumn("LAST_REMINDER_STATUS", lastRemindStatus);
      Criteria c = new Criteria(Column.getColumn("Task_Input", "INSTANCE_ID"), this.context.getID(), 0);
      update.setCriteria(c);
      out.log(Level.FINER, "Going to update reminder details as follows : {0}", RelationalAPI.getInstance().getUpdateSQL(update));
      PersistenceUtil.getPersistence().update(update);
   }

   private void updateActualScheduledTime() throws Exception {
      if (this.context.getConfiguredScheduleTime() == 0L) {
         UpdateQuery update = new UpdateQueryImpl("Task_Input");
         update.setUpdateColumn("ACTUAL_SCHEDULED_TIME", new Timestamp(System.currentTimeMillis()));
         Criteria c = new Criteria(Column.getColumn("Task_Input", "INSTANCE_ID"), this.context.getID(), 0);
         update.setCriteria(c);
         out.log(Level.FINER, "Update Query Execution  for Actual Scheduled Time: {0}", RelationalAPI.getInstance().getUpdateSQL(update));
         PersistenceUtil.getPersistence().update(update);
         this.context.setConfiguredScheduleTime(System.currentTimeMillis());
      }
   }

   @Override
   public String toString() {
      return "ScheduleExecutor-"
         + this.poolName
         + ", id: "
         + this.context.getID()
         + ", ScheduledExecutionTime : "
         + new Timestamp(this.context.getActualScheduleTime()).toString();
   }
}
