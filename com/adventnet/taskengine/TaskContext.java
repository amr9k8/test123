package com.adventnet.taskengine;

import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.util.PersistenceUtil;
import com.zoho.conf.Configuration;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TaskContext {
   private static String className = TaskContext.class.getName();
   private static Logger logger = Logger.getLogger(className);
   private Long id;
   private Row taskEngineTaskRow;
   private Row schTaskRow;
   private Row taskInputRow;
   private DataObject auditObject;
   private Long execStartTime;
   private Long execEndTime;
   private Long actualScheduleTime;
   private Object env;
   private Long taskID = null;
   private Long scheduleID = null;
   private Long scheduleTime;
   private DataObject taskInputDO = null;
   private static AtomicLong asynchronousTaskID = new AtomicLong(0L);
   private int scheduleType = 5;
   private Object userObject = null;
   private String poolName = null;
   private boolean isAsynch = false;
   private boolean isEnabled = true;
   private String taskHandlerClass;
   private Row auditRow = null;
   private Long auditID = null;
   private String auditStatusMessage = null;
   private Task taskInstance = null;
   private int retryAttempt = 0;
   private int retriedCount = 0;
   private int transactionTime = 0;
   private boolean isExecuting = false;
   private boolean isSuccess = false;
   boolean isReminderEnabled = false;
   int remindStatus = -1;
   int remindBefore = -1;
   int remindedCount = -1;
   int maxReminderCount = -1;
   int executeWithin = -1;
   long configuredScheduleTime = -1L;

   public TaskContext(Long id) {
      this.id = id;
   }

   public TaskContext() {
      this.id = asynchronousTaskID.incrementAndGet();
      this.poolName = "asynchThreadPool";
   }

   public int getScheduleType() {
      return this.scheduleType;
   }

   public void setScheduleType(int scheduleType) {
      this.scheduleType = scheduleType;
   }

   public Long getID() {
      return this.id;
   }

   public Long getTaskID() {
      return this.taskID;
   }

   public Long getScheduleID() {
      return this.scheduleID;
   }

   public Long getCurrentScheduleTime() {
      return this.scheduleTime;
   }

   public void setCurrentScheduleTime(Long scheduleTime) {
      this.scheduleTime = scheduleTime;
   }

   public Object getEnv() {
      return this.env;
   }

   public void setEnv(Object obj) {
      this.env = obj;
   }

   public void setExecutionStartTime(Long startTime) {
      this.execStartTime = startTime;
   }

   public void setExecutionEndTime(Long endTime) {
      this.execEndTime = endTime;
   }

   public void setAuditInfo(DataObject auditObject) {
      this.auditObject = auditObject;
   }

   public Long getExecutionStartTime() {
      return this.execStartTime;
   }

   public Long getExecutionEndTime() {
      return this.execEndTime;
   }

   public Row getTaskRow() {
      if (this.taskInputDO == null) {
         this.getTaskInputDO();
      }

      return this.taskEngineTaskRow;
   }

   public Row getScheduledTaskRow() {
      if (this.taskInputDO == null) {
         this.getTaskInputDO();
      }

      return this.schTaskRow;
   }

   public Iterator getDefaultTaskInputs() {
      try {
         if (this.taskInputDO == null) {
            this.getTaskInputDO();
         }

         return this.taskInputDO.getRows("Default_Task_Input");
      } catch (DataAccessException var2) {
         logger.log(Level.SEVERE, "Exception occurred while TaskContext.getDefaultTaskInputs :: [{0}]", (Throwable)var2);
         return new ArrayList().iterator();
      }
   }

   public DataObject getAuditInfo() {
      return this.auditObject;
   }

   public void setTaskInputDO(DataObject taskInput) {
      if (this.poolName.equalsIgnoreCase("asynchThreadPool")) {
         this.taskInputDO = taskInput;

         try {
            this.taskEngineTaskRow = taskInput.getRow("TaskEngine_Task");
            this.taskInputRow = this.taskInputDO.getRow("Task_Input");
         } catch (DataAccessException var3) {
            throw new IllegalArgumentException("Exception occurred while setting taskInputDO [{0}]", var3);
         }
      } else {
         throw new RuntimeException("TaskInputDO should be set only for AsynchronousTasks and not for other tasks");
      }
   }

   public boolean isAdminStatusEnabled() {
      return this.isEnabled;
   }

   public void setAdminStatus(boolean enabled) {
      this.isEnabled = enabled;
   }

   public DataObject getTaskInputDO() {
      if (this.taskInputDO == null && (this.poolName == null || !this.poolName.equalsIgnoreCase("asynchThreadPool"))) {
         try {
            this.taskInputDO = PersistenceUtil.getTaskInputDO(this.id);
            if (this.taskInputDO.isEmpty()) {
               this.isEnabled = false;
               logger.log(Level.FINE, "taskInputDO fetched for the instanceID is null");
               return null;
            }

            logger.log(Level.FINE, "taskInputDO fetched from PersistenceUtil :: [{0}]", this.taskInputDO);
            this.taskID = (Long)this.taskInputDO.getRow("TaskEngine_Task").get(1);
            this.scheduleID = (Long)this.taskInputDO.getRow("Schedule").get(1);
            this.taskEngineTaskRow = this.taskInputDO.getRow("TaskEngine_Task");
            this.schTaskRow = this.taskInputDO.getRow("Scheduled_Task");
            this.transactionTime = (Integer)this.schTaskRow.get(7);
            this.taskInputRow = this.taskInputDO.getRow("Task_Input");
            int schTask_AdminStatus = (Integer)this.schTaskRow.get(5);
            int taskInp_AdminStatus = (Integer)this.taskInputRow.get("ADMIN_STATUS");
            this.isEnabled = schTask_AdminStatus == 3 && taskInp_AdminStatus == 3;
            Iterator it = this.taskInputDO.getRows("Default_Task_Input");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               String key = row.get(2).toString().toLowerCase(Locale.ENGLISH);
               if (key.equals("task.completion.handler")) {
                  this.taskHandlerClass = (String)row.get(4);
                  break;
               }
            }

            this.remindBefore = (Integer)this.schTaskRow.get("REMIND_BEFORE");
            logger.log(Level.FINE, "scheduledTask Row : {0}", this.schTaskRow);
            logger.log(Level.FINE, "Lets set RemindBefore : {0}", this.remindBefore);
            if (this.remindBefore > 0) {
               this.isReminderEnabled = true;
               this.remindedCount = (Integer)this.schTaskRow.get("REMINDED_COUNT");
               this.remindStatus = (Integer)this.taskInputRow.get("LAST_REMINDER_STATUS");
               this.executeWithin = (Integer)this.schTaskRow.get("EXECUTE_WITHIN");
               this.maxReminderCount = (Integer)this.schTaskRow.get("MAX_REMINDER_COUNT");
               this.configuredScheduleTime = ((Timestamp)this.taskInputRow.get("ACTUAL_SCHEDULED_TIME")).getTime();
            }

            if (Configuration.getBoolean("save.retry.state", "false")) {
               Row retryRow = this.taskInputDO.getRow("ScheduledTask_Retry");
               if (retryRow != null) {
                  this.retriedCount = (Integer)retryRow.get("RETRIED_COUNT");
                  logger.log(Level.INFO, "Retry Count  :: [{0}]", this.retriedCount);
                  if (this.retriedCount > 0) {
                     this.retryAttempt = this.retriedCount + 1;
                  }

                  logger.log(Level.INFO, "Retry Attempt  :: [{0}]", this.retryAttempt);
               }
            }
         } catch (DataAccessException var6) {
            var6.printStackTrace();
            logger.log(Level.SEVERE, "Exception occurred while fetching the taskInputDO :: [{0}]", (Throwable)var6);
         }
      }

      return this.taskInputDO;
   }

   public void setActualScheduleTime(Long actualScheduleTime) {
      this.actualScheduleTime = actualScheduleTime;
   }

   public Long getActualScheduleTime() {
      return this.actualScheduleTime;
   }

   @Override
   public int hashCode() {
      return this.id.hashCode();
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (obj instanceof TaskContext) {
         TaskContext tc = (TaskContext)obj;
         return this.id.equals(tc.id);
      } else {
         return false;
      }
   }

   @Override
   public String toString() {
      return "TaskContext: id:" + this.id + " ScheduledExecutionTime: " + new Timestamp(this.actualScheduleTime).toString() + " env: " + this.env;
   }

   public void setUserObject(Object object) {
      this.userObject = object;
   }

   public Object getUserObject() {
      return this.userObject;
   }

   public void setAuditRow(Row auditRow) {
      this.auditRow = auditRow;
      this.auditID = (Long)this.auditRow.get(1);
   }

   public Row getAuditRow() {
      if (this.auditRow == null && !this.getPoolName().equalsIgnoreCase("asynchThreadPool") && (Boolean)this.getScheduledTaskRow().get(6)) {
         this.auditRow = new Row("Schedule_Audit");
      }

      return this.auditRow;
   }

   public void clearAuditRow() {
      this.auditRow = null;
   }

   public Long getAuditID() {
      return this.auditID;
   }

   public void setAuditStatusMessage(String auditStatusMsg) {
      this.auditStatusMessage = auditStatusMsg;
   }

   public String getAuditStatusMessage() {
      return this.auditStatusMessage;
   }

   public Task getTaskInstance() throws Exception {
      if (this.taskInstance == null) {
         String className = (String)this.getTaskInputDO().getRow("TaskEngine_Task").get(3);
         Class c = PersistenceUtil.getClass(className);
         this.taskInstance = (Task)c.newInstance();
      }

      return this.taskInstance;
   }

   public void resetRetryAttempt() {
      this.retryAttempt = 0;
   }

   public void incrementRetryAttempt() {
      this.retryAttempt++;
   }

   public int getRetryAttempt() {
      return this.retryAttempt;
   }

   public void incrementRetriedCount() {
      this.retriedCount++;
   }

   public void resetRetriedCount() {
      this.retriedCount = 0;
   }

   public int getRetriedCount() {
      return this.retriedCount;
   }

   public Row getTaskInputRow() {
      return this.taskInputRow;
   }

   public String getPoolName() {
      if (this.poolName == null) {
         this.getTaskInputDO();

         try {
            Long poolID = (Long)this.getTaskInputRow().get("POOL_ID");
            this.poolName = PersistenceUtil.getPoolName(poolID);
         } catch (Exception var2) {
            var2.printStackTrace();
         }
      }

      return this.poolName;
   }

   public void setTransactionTime(int seconds) {
      if (this.isAsynch) {
         this.transactionTime = seconds;
      } else {
         throw new IllegalArgumentException("setTransactionTime can be set only for AsynchronousTasks");
      }
   }

   public int getTransactionTime() {
      return this.transactionTime;
   }

   public void flushConfigurations() {
      this.taskInputDO = null;
   }

   public boolean isExecuting() {
      return this.isExecuting;
   }

   public void setTaskIsExecuting() {
      this.isExecuting = true;
   }

   public boolean isSuccess() {
      return this.isSuccess;
   }

   public void setExecutionStatus(boolean isSuccess) {
      this.isSuccess = isSuccess;
   }

   public TaskCompletionHandler getTaskHandlerInstance() throws Exception {
      if (this.taskHandlerClass != null) {
         Class c = PersistenceUtil.getClass(this.taskHandlerClass);
         return (TaskCompletionHandler)c.newInstance();
      } else {
         return null;
      }
   }

   public void setAsync(boolean isAsync) {
      this.isAsynch = isAsync;
   }

   public void setReminder(boolean isReminderEnabled) {
      this.isReminderEnabled = isReminderEnabled;
   }

   public boolean isRemindTask() {
      return this.isReminderEnabled;
   }

   public void setRemindStatus(int status) {
      this.remindStatus = status;
   }

   public int getRemindStatus() {
      return this.remindStatus;
   }

   public void setRemindBefore(int remindBefore) {
      this.remindBefore = remindBefore;
   }

   public int getRemindBefore() {
      return this.remindBefore;
   }

   public void setAlreadyRemindedCount(int remindedCount) {
      this.remindedCount = remindedCount;
   }

   public int getRemindedCount() {
      return this.remindedCount;
   }

   public void incrementRemindedCount() {
      this.remindedCount++;
   }

   public void setMaxReminderLimit(int maxReminderCount) {
      this.maxReminderCount = maxReminderCount;
   }

   public int getMaxReminderLimit() {
      return this.maxReminderCount;
   }

   public void setExecuteWithinTime(int executeWithin) {
      this.executeWithin = executeWithin;
   }

   public int getExecuteWithInTime() {
      return this.executeWithin;
   }

   public void setConfiguredScheduleTime(long configuredScheduleTime) {
      this.configuredScheduleTime = configuredScheduleTime;
   }

   public long getConfiguredScheduleTime() {
      return this.configuredScheduleTime;
   }
}
