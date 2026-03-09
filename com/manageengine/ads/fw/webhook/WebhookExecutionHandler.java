package com.manageengine.ads.fw.webhook;

import com.manageengine.ads.fw.util.CommonUtil;
import java.util.Hashtable;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WebhookExecutionHandler {
   protected static final Logger LOGGER = Logger.getLogger("ADSLogger");
   private static WebhookExecutionHandler instance = null;
   private ThreadPoolExecutor webhookThreadpoolExec = null;
   private static int maxPoolSize = 10;
   private static Hashtable<Long, WebhookExecuteAction> auditIdExecutionHash = null;

   public static WebhookExecutionHandler getInstance() {
      if (instance == null) {
         synchronized (WebhookExecutionHandler.class) {
            instance = new WebhookExecutionHandler();
         }
      }

      return instance;
   }

   private WebhookExecutionHandler() {
      if (CommonUtil.getProductParamValue("MAX_THREADPOOL_SIZE") != null) {
         maxPoolSize = Integer.parseInt(CommonUtil.getProductParamValue("MAX_THREADPOOL_SIZE"));
      }

      LOGGER.log(Level.INFO, "Webhook Executor initializing, max size :: {0}", maxPoolSize);
      this.webhookThreadpoolExec = (ThreadPoolExecutor)Executors.newFixedThreadPool(maxPoolSize);
      auditIdExecutionHash = new Hashtable<>();
   }

   public boolean addTask(WebhookExecuteAction task, Long auditId) {
      Boolean taskAdded = this.addToPool(task);
      if (taskAdded) {
         auditIdExecutionHash.put(auditId, task);
      } else {
         LOGGER.log(Level.INFO, "Failed to add task :: {0}", auditId);
      }

      return taskAdded;
   }

   public void removeTask(Long auditId) {
      if (auditIdExecutionHash.get(auditId) != null) {
         auditIdExecutionHash.remove(auditId);
      } else {
         LOGGER.log(Level.INFO, "No active executions found for this auditId :: {0}", auditId);
      }
   }

   private boolean addToPool(WebhookExecuteAction task) {
      try {
         this.webhookThreadpoolExec.execute(task);
         return true;
      } catch (RejectedExecutionException var3) {
         LOGGER.log(Level.INFO, "Task rejected by threadpool");
         return false;
      }
   }
}
