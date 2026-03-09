package com.manageengine.ads.fw.incident.imworkflow;

import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.logging.Level;
import java.util.logging.Logger;

public class IMExecutionHandler {
   protected static final Logger LOGGER = Logger.getLogger("ADSLogger");
   private static IMExecutionHandler handler = null;
   private ThreadPoolExecutor imWorkflowThreadpoolExec = null;
   private static Hashtable<Long, IMExecuteTemplateAction> executionIdWorkflowHash = null;
   private static Hashtable<Long, ArrayList<Long>> templateIdVsExecutionIds = null;
   private static int maxPoolSize = 10;

   public static IMExecutionHandler getInstance() {
      if (handler == null) {
         synchronized (IMExecutionHandler.class) {
            handler = new IMExecutionHandler();
         }
      }

      return handler;
   }

   private IMExecutionHandler() {
      executionIdWorkflowHash = new Hashtable<>();
      templateIdVsExecutionIds = new Hashtable<>();
      if (CommonUtil.getProductParamValue("MAX_THREADPOOL_SIZE") != null) {
         maxPoolSize = Integer.parseInt(CommonUtil.getProductParamValue("MAX_THREADPOOL_SIZE"));
      }

      LOGGER.log(Level.INFO, "IM Executor initializing, max size :: " + maxPoolSize);
      this.imWorkflowThreadpoolExec = (ThreadPoolExecutor)Executors.newFixedThreadPool(maxPoolSize);
   }

   public Boolean addTask(IMExecuteTemplateAction task, Long executionId, Long templateId) {
      Boolean taskAdded = this.addToPool(task);
      if (taskAdded) {
         this.addTaskMapping(task, executionId, templateId);
      } else {
         IMUtil.auditExecutionCompleted(executionId, 0, "ads.incident_workflow.task_rejected");
         LOGGER.log(Level.INFO, "Failed to add task :: " + executionId);
      }

      return taskAdded;
   }

   private Boolean addToPool(IMExecuteTemplateAction task) {
      Boolean taskAdded = false;

      try {
         this.imWorkflowThreadpoolExec.execute(task);
         taskAdded = true;
      } catch (RejectedExecutionException var4) {
         LOGGER.log(Level.INFO, "Task rejected by threadpool");
      }

      return taskAdded;
   }

   public boolean interruptTask(Long templateId, Long userId) {
      boolean isSuccess = true;
      LOGGER.log(Level.INFO, "Template :: " + templateId + ". Interrupted by :: " + userId);
      if (templateIdVsExecutionIds.get(templateId) != null) {
         ArrayList<Long> executionIdList = templateIdVsExecutionIds.get(templateId);

         for (int i = 0; i < executionIdList.size(); i++) {
            IMExecuteTemplateAction task = executionIdWorkflowHash.get(executionIdList.get(i));
            if (task != null && !task.getIsCompleted()) {
               task.interruptExecution();
            } else {
               LOGGER.log(Level.INFO, "Unable to interrupt execution, either task is null or task is completed :: " + executionIdList.get(i));
            }
         }
      } else {
         LOGGER.log(Level.INFO, "No active executions found for this templateId");
      }

      return isSuccess;
   }

   public boolean interruptExecution(Long templateId, Long userId, Long executionId) {
      boolean isSuccess = true;
      LOGGER.log(Level.INFO, "Template :: " + templateId + ". Interrupted by :: " + userId);
      if (templateIdVsExecutionIds.get(templateId) != null) {
         ArrayList<Long> executionIdList = templateIdVsExecutionIds.get(templateId);
         if (executionIdList.contains(executionId)) {
            IMExecuteTemplateAction task = executionIdWorkflowHash.get(executionId);
            if (task != null && !task.getIsCompleted()) {
               task.interruptExecution();
            } else {
               isSuccess = false;
               LOGGER.log(Level.INFO, "Unable to interrupt execution, either task is null or task is completed :: " + executionId);
            }
         }
      } else {
         LOGGER.log(Level.INFO, "No active executions found for this templateId");
      }

      return isSuccess;
   }

   public void removeTask(Long templateId, Long executionId) {
      LOGGER.log(Level.INFO, "Removing workflow task :: " + executionId);
      if (templateIdVsExecutionIds.get(templateId) != null) {
         ArrayList<Long> executionIdList = templateIdVsExecutionIds.get(templateId);

         for (int i = 0; i < executionIdList.size(); i++) {
            if (executionId.equals(executionIdList.get(i))) {
               executionIdList.remove(i);
               LOGGER.log(Level.FINE, "Removed from execution list.");
            }
         }
      } else {
         LOGGER.log(Level.INFO, "No active executions found for this templateId!!");
      }

      executionIdWorkflowHash.remove(executionId);
   }

   private void addTaskMapping(IMExecuteTemplateAction task, Long executionId, Long templateId) {
      executionIdWorkflowHash.put(executionId, task);
      ArrayList<Long> executionIdList = new ArrayList<>();
      if (templateIdVsExecutionIds.get(templateId) != null) {
         executionIdList = templateIdVsExecutionIds.get(templateId);
         executionIdList.add(executionId);
      } else {
         executionIdList.add(executionId);
         templateIdVsExecutionIds.put(templateId, executionIdList);
      }
   }

   public boolean isTemplateExecuting(Long templateId) {
      if (templateIdVsExecutionIds.get(templateId) != null) {
         ArrayList<Long> executionIdList = templateIdVsExecutionIds.get(templateId);

         for (int i = 0; i < executionIdList.size(); i++) {
            IMExecuteTemplateAction task = executionIdWorkflowHash.get(executionIdList.get(i));
            if (task != null && !task.getIsCompleted()) {
               return true;
            }
         }
      }

      return false;
   }

   public boolean checkTemplateExecuting(Long executionId) {
      IMExecuteTemplateAction task = executionIdWorkflowHash.get(executionId);
      return task != null && !task.getIsCompleted();
   }
}
