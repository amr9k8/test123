package com.zoho.waf.agent;

import com.zoho.waf.agent.error.WAFAgentException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WAFAgentScheduler {
   private static final Logger LOGGER = Logger.getLogger(WAFAgentScheduler.class.getName());
   private final ScheduledThreadPoolExecutor scheduledThreadPoolExecutor;
   private final Map<String, WAFAgentScheduler.WAFAgentScheduledTaskTracker> scheduledTasks = new HashMap<>();

   public WAFAgentScheduler() {
      this(4);
   }

   public WAFAgentScheduler(int poolSize) {
      this.scheduledThreadPoolExecutor = new ScheduledThreadPoolExecutor(poolSize, newThreadFactory());
      this.scheduledThreadPoolExecutor.setRemoveOnCancelPolicy(true);
   }

   public void setDefaultPoolSize() {
      this.setPoolSize(4);
   }

   public void setPoolSize(int poolSize) {
      this.scheduledThreadPoolExecutor.setCorePoolSize(poolSize);
   }

   boolean isScheduled(String taskName) {
      return this.scheduledTasks.containsKey(taskName);
   }

   public void scheduleTask(WAFAgentScheduleTask task) throws WAFAgentException {
      String taskName = task.getName();
      if (this.scheduledTasks.containsKey(taskName)) {
         LOGGER.log(Level.SEVERE, "Already an instance of the agent task \"{0}\" has been scheduled", taskName);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_TASK_SCHEDULED_ALREADY);
      } else {
         this.scheduleTask(task, taskName);
      }
   }

   void startTask(String taskName) throws WAFAgentException {
      WAFAgentScheduler.WAFAgentScheduledTaskTracker taskTracker = this.scheduledTasks.get(taskName);
      if (taskTracker == null) {
         LOGGER.log(Level.SEVERE, "Agent task \"{0}\" not scheduled", taskName);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_TASK_NOT_SCHEDULED);
      } else {
         if (!taskTracker.isRunning()) {
            WAFAgentScheduleTask task = taskTracker.getTask();
            this.scheduleTask(task, taskName);
         }
      }
   }

   private void scheduleTask(WAFAgentScheduleTask task, String taskName) {
      ScheduledFuture<?> taskFuture;
      if (task.getScheduleTime() == -1L) {
         taskFuture = this.scheduledThreadPoolExecutor.schedule(task, task.getScheduleDelay(), TimeUnit.MILLISECONDS);
      } else {
         taskFuture = this.scheduledThreadPoolExecutor.scheduleWithFixedDelay(task, task.getScheduleDelay(), task.getScheduleTime(), TimeUnit.MILLISECONDS);
      }

      WAFAgentScheduler.WAFAgentScheduledTaskTracker tracker = new WAFAgentScheduler.WAFAgentScheduledTaskTracker(task, taskFuture);
      this.scheduledTasks.put(taskName, tracker);
   }

   public void stopTask(String taskName) throws WAFAgentException {
      WAFAgentScheduler.WAFAgentScheduledTaskTracker taskTracker = this.scheduledTasks.get(taskName);
      if (taskTracker == null) {
         LOGGER.log(Level.SEVERE, "Agent task \"{0}\" not scheduled", taskName);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_TASK_NOT_SCHEDULED);
      } else {
         if (taskTracker.isRunning()) {
            ScheduledFuture<?> scheduledFuture = taskTracker.getScheduledFuture();
            scheduledFuture.cancel(true);
         }

         this.scheduledTasks.remove(taskName);
      }
   }

   public void reStartTask(String taskName, WAFAgentScheduleTask task) throws WAFAgentException {
      WAFAgentScheduler.WAFAgentScheduledTaskTracker taskTracker = this.scheduledTasks.get(taskName);
      if (taskTracker == null) {
         LOGGER.log(Level.SEVERE, "Agent task \"{0}\" not scheduled", taskName);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_TASK_NOT_SCHEDULED);
      } else {
         if (taskTracker.isRunning()) {
            this.stopTask(taskName);
         }

         this.scheduleTask(task, taskName);
      }
   }

   private static ThreadFactory newThreadFactory() {
      return new ThreadFactory() {
         @Override
         public Thread newThread(Runnable r) {
            Thread thread = new Thread(r, "waf_agent_scheduler");
            thread.setDaemon(true);
            return thread;
         }
      };
   }

   private class WAFAgentScheduledTaskTracker {
      private final WAFAgentScheduleTask task;
      private final ScheduledFuture<?> scheduledFuture;

      public WAFAgentScheduledTaskTracker(WAFAgentScheduleTask task, ScheduledFuture<?> scheduledFuture) {
         this.task = task;
         this.scheduledFuture = scheduledFuture;
      }

      public WAFAgentScheduleTask getTask() {
         return this.task;
      }

      public ScheduledFuture<?> getScheduledFuture() {
         return this.scheduledFuture;
      }

      public boolean isRunning() {
         return this.scheduledFuture != null && !this.scheduledFuture.isCancelled() && !this.scheduledFuture.isDone();
      }
   }
}
