package com.adventnet.taskengine.internal;

import com.adventnet.db.adapter.postgres.PostgresBackupHandler;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.mfw.message.MessageListener;
import com.adventnet.mfw.message.Messenger;
import com.adventnet.mfw.service.Service;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.backup.DbBackupTask;
import com.adventnet.taskengine.util.PersistenceUtil;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Properties;
import java.util.Timer;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TaskEngineService implements Service {
   private static RefreshController refreshController;
   public static UpdateController updateController;
   private static Map<String, ThreadPoolExecutor> threadPoolMap;
   private static Timer timer = new Timer("FetchAndUpdateTimer");
   private static Logger out = Logger.getLogger(TaskEngineService.class.getName());
   protected static long updatePeriod = 120000L;
   protected static long refreshPeriod = 600000L;
   protected static String TIMEUNIT = "Minutes";
   private static boolean isServiceStarted = false;
   static Map<String, BlockingQueue<Runnable>> blockingQueueMap = new HashMap<>();
   BlockingQueue<Runnable> blockingQueue = null;
   public ThreadPoolExecutor executor = null;

   public void create(DataObject serviceDO) throws Exception {
      if (Boolean.getBoolean("ignore.scheduler")) {
         out.log(Level.SEVERE, "Scheduler has not been initialized since the System Property ignore.scheduler is set to true");
      } else {
         out.log(Level.FINE, "3.Entering TaskEngineService CreateService.");
         Iterator properties = serviceDO.get("ServiceProperties", "PROPERTY");
         Iterator values = serviceDO.get("ServiceProperties", "VALUE");
         Properties propertyMap = new Properties();

         while (properties.hasNext() && values.hasNext()) {
            propertyMap.setProperty(properties.next().toString(), values.next().toString());
         }

         String updatePeriodStr = (String)propertyMap.get("UpdatePeriod");
         if (updatePeriodStr != null && !updatePeriodStr.equals("")) {
            updatePeriod = Long.parseLong(updatePeriodStr);
         }
      }
   }

   private void initializeThreadPoolMap() throws Exception {
      Map<String, ThreadPoolExecutor> map = new HashMap<>();

      for (String poolName : PersistenceUtil.getThreadPoolNames()) {
         Integer size = PersistenceUtil.getThreadPoolSize(poolName);
         if (size <= 0) {
            throw new IllegalArgumentException("PoolName :: [" + poolName + "] PoolSize :: [" + size + "]. The size of a thread pool should be more than 0");
         }

         this.blockingQueue = new ArrayBlockingQueue<>(size);
         TaskEngineService.TEThreadFactory threadFacInstance = new TaskEngineService.TEThreadFactory(poolName);
         int coreSize = size == 1 ? 0 : (size == 2 ? 1 : 2);
         this.executor = new ThreadPoolExecutor(coreSize, size, 60000L, TimeUnit.MILLISECONDS, this.blockingQueue, threadFacInstance);
         out.log(Level.INFO, "Executor created for PoolName : {0}, CoreSize : {1}, MaxSize : {2}", new Object[]{poolName, coreSize, size});
         map.put(poolName, this.executor);
         blockingQueueMap.put(poolName, this.blockingQueue);
      }

      threadPoolMap = map;
   }

   public static ThreadPoolExecutor getExecutor(String poolName) {
      if (threadPoolMap.containsKey(poolName)) {
         return threadPoolMap.get(poolName);
      } else {
         out.log(Level.INFO, "No such thread pool exists : {0} ", poolName);
         return null;
      }
   }

   public static void setMaxPoolSize(String poolName, int newSize) {
      if (newSize > 0 && newSize > getExecutor(poolName).getCorePoolSize()) {
         getExecutor(poolName).setMaximumPoolSize(newSize);
      } else {
         out.log(
            Level.INFO,
            "MaxPoolSize should be greater than corePoolSize :: CorePoolSize : {0} New MaxPoolSize : {1}",
            new Object[]{getExecutor(poolName).getCorePoolSize(), newSize}
         );
      }
   }

   public void start() throws Exception {
      if (isServiceStarted) {
         out.log(Level.WARNING, "Scheduler service is already running !");
      } else if (System.getProperty("ignore.scheduler", "false").equalsIgnoreCase("true")) {
         out.log(Level.SEVERE, "Scheduler has not been started since the System Property ignore.scheduler is set to true");
      } else {
         this.initializeThreadPoolMap();
         refreshController = this.createRefreshController();
         updateController = this.createUpdateController();
         MessageListener listener = new MessageListener() {
            public void onMessage(Object object) {
               long delay = 10000L;
               TaskEngineService.timer.scheduleAtFixedRate(TaskEngineService.refreshController, delay, TaskEngineService.refreshPeriod);
               if (!System.getProperty("updatecontroller.disable", "false").equalsIgnoreCase("true")) {
                  TaskEngineService.timer.scheduleAtFixedRate(TaskEngineService.updateController, delay, TaskEngineService.updatePeriod);
               }

               TaskEngineService.out.info("scheduled refreshcontoller and updateController");
            }
         };
         if (PersistenceInitializer.getConfigurationValue("DBName").equals("postgres")) {
            Messenger.subscribe("startupNotification", new PostgresBackupHandler(), true, null);
         }

         Messenger.subscribe("startupNotification", new DbBackupTask(), true, null);
         Messenger.subscribe("startupNotification", listener, true, null);
         Criteria criteria = new Criteria(Column.getColumn("Schedule_Audit", "TASK_EXECUTION_STATUS"), "PROCESSING", 12, false);
         DataObject auditDO = DataAccess.get("Schedule_Audit", criteria);
         Iterator iterator = auditDO.getRows("Schedule_Audit");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            String status = (String)row.get(9);
            row.set(9, status.replaceAll("PROCESSING", "FAILURE"));
            auditDO.updateRow(row);
         }

         DataAccess.update(auditDO);
         isServiceStarted = true;
      }
   }

   private RefreshController createRefreshController() throws Exception {
      RefreshController refreshController = null;
      String className = System.getProperty("RefreshController");
      if (className != null) {
         Class clazz = PersistenceUtil.getClass(className);
         refreshController = (RefreshController)clazz.newInstance();
      } else {
         refreshController = new RefreshController();
      }

      return refreshController;
   }

   private UpdateController createUpdateController() throws Exception {
      UpdateController updateController = null;
      String className = System.getProperty("UpdateController");
      if (className != null) {
         Class clazz = PersistenceUtil.getClass(className);
         updateController = (UpdateController)clazz.newInstance();
      } else {
         updateController = new UpdateController();
      }

      return updateController;
   }

   public static void setBatchUpdatePeriod(long period) throws Exception {
      updatePeriod = period;
   }

   public void stop() throws Exception {
      if (!isServiceStarted) {
         out.log(Level.WARNING, "Scheduler has not been started.");
      } else if (System.getProperty("ignore.scheduler", "false").equalsIgnoreCase("true")) {
         out.log(Level.SEVERE, "Scheduler has not been stopped since the System Property ignore.scheduler is set to true");
      } else {
         this.shutdownNow(threadPoolMap);
         updateController.batchUpdate();
         timer.cancel();
         isServiceStarted = false;
      }
   }

   private void shutdownNow(Map<String, ThreadPoolExecutor> map) throws Exception {
      for (String key : map.keySet()) {
         map.get(key).shutdownNow();
      }
   }

   public void destroy() throws Exception {
   }

   public static String getPoolStatus(String poolName) throws Exception {
      return " PoolName - " + poolName + " :: " + getExecutor(poolName).toString();
   }

   public boolean isServiceStarted() {
      return isServiceStarted;
   }

   protected static int getTimeInMillis(int value) {
      return (int)(
         TIMEUNIT.equalsIgnoreCase("seconds")
            ? TimeUnit.SECONDS.toMillis(value)
            : (TIMEUNIT.equalsIgnoreCase("minutes") ? TimeUnit.MINUTES.toMillis(value) : TimeUnit.HOURS.toMillis(value))
      );
   }

   class TEThreadFactory implements ThreadFactory {
      String poolName = "";
      int count = 0;

      public TEThreadFactory(String poolName) {
         this.poolName = poolName;
      }

      @Override
      public Thread newThread(Runnable r) {
         return new Thread(r, this.poolName + "_" + this.count++);
      }
   }
}
