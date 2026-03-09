package com.manageengine.ads.fw.common.threat.action;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.Persistence;
import com.manageengine.ads.fw.common.threat.Configuration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ThreatActionExecutorServiceAPI {
   private static final Logger LOGGER = Logger.getLogger(ThreatActionExecutorServiceAPI.class.getName());
   private static final ExecutorService ACTION_SERVICE = new ThreadPoolExecutor(5, 5, 0L, TimeUnit.MILLISECONDS, new LinkedBlockingQueue()) {
      @Override
      protected void beforeExecute(Thread t, Runnable r) {
         super.beforeExecute(t, r);
         t.setName("threatmanagement[action]");
      }
   };
   protected static final Map<Long, ThreatActionExecutor> SERVER_EXECUTOR_MAP = new HashMap<>();
   protected static final Map<Long, Future<?>> SERVER_FUTURE_MAP = new HashMap<>();
   private static final Map<Long, ReentrantLock> SERVER_ACTION_LOCKS_MAP = new HashMap<>();

   public static void init(Persistence persistence) {
      try {
         UpdateQuery threatServerUpdateQuery = new UpdateQueryImpl("ADSThreatAnalyticsServers");
         Criteria pollingStatusCriteria = new Criteria(
            Column.getColumn("ADSThreatAnalyticsServers", "ANALYTICS_SERVER_STATUS"), Configuration.ThreatServerStatus.POLLING.ordinal(), 0
         );
         threatServerUpdateQuery.setCriteria(pollingStatusCriteria);
         threatServerUpdateQuery.setUpdateColumn("ANALYTICS_SERVER_STATUS", Configuration.ThreatServerStatus.POLLING_FAILED.ordinal());
         persistence.update(threatServerUpdateQuery);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Failed to reset statuses: ", (Throwable)var3);
      }
   }

   public static void cancelServerFuture(long serverId) {
      Future<?> serverFuture = SERVER_FUTURE_MAP.get(serverId);
      if (serverFuture != null) {
         serverFuture.cancel(true);
      }
   }

   protected static ReentrantLock getServerActionLock(Long serverId) {
      if (SERVER_ACTION_LOCKS_MAP.containsKey(serverId)) {
         return SERVER_ACTION_LOCKS_MAP.get(serverId);
      } else {
         ReentrantLock reentrantLock = new ReentrantLock();
         SERVER_ACTION_LOCKS_MAP.put(serverId, reentrantLock);
         return reentrantLock;
      }
   }

   public static void removeServerActionExecutor(Long serverId) {
      SERVER_EXECUTOR_MAP.remove(serverId);
   }

   public static void shutdownActionService() {
      ACTION_SERVICE.shutdown();

      try {
         if (!ACTION_SERVICE.awaitTermination(5L, TimeUnit.SECONDS)) {
            List<Runnable> failedTasks = ACTION_SERVICE.shutdownNow();
            LOGGER.log(Level.SEVERE, "Failed to stop {0} poll tasks", new Object[]{failedTasks.size()});
         } else {
            LOGGER.log(Level.INFO, "Action service safely shut-down");
         }
      } catch (InterruptedException var2) {
         List<Runnable> failedTasks = ACTION_SERVICE.shutdownNow();
         LOGGER.log(Level.SEVERE, "Interrupted {0} poll tasks", new Object[]{failedTasks.size()});
      }
   }

   static {
      Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
         @Override
         public void run() {
            ThreatActionExecutorServiceAPI.ACTION_SERVICE.shutdown();

            try {
               if (!ThreatActionExecutorServiceAPI.ACTION_SERVICE.awaitTermination(5L, TimeUnit.SECONDS)) {
                  List<Runnable> failedTasks = ThreatActionExecutorServiceAPI.ACTION_SERVICE.shutdownNow();
                  ThreatActionExecutorServiceAPI.LOGGER.log(Level.SEVERE, "Failed to stop {0} poll tasks", new Object[]{failedTasks.size()});
               } else {
                  ThreatActionExecutorServiceAPI.LOGGER.log(Level.INFO, "Action service safely shut-down");
               }
            } catch (InterruptedException var3) {
               List<Runnable> failedTasks = ThreatActionExecutorServiceAPI.ACTION_SERVICE.shutdownNow();
               ThreatActionExecutorServiceAPI.LOGGER.log(Level.SEVERE, "Interrupted {0} poll tasks", new Object[]{failedTasks.size()});
            }
         }
      }));
   }
}
