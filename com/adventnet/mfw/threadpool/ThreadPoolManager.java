package com.adventnet.mfw.threadpool;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class ThreadPoolManager {
   private static ThreadPoolManager threadPoolManager = new ThreadPoolManager();
   private static Map<String, ThreadPoolExecutor> executorsMap;
   public static final String DEFAULT_POOL = "Default";
   public static final int DEFAULT_POOL_SIZE = 5;
   public static final long DEFAULT_ALIVE_TIME = 0L;
   public static final Integer DEFAULT_MAX_POOL_SIZE = 10;

   private ThreadPoolManager() {
   }

   public static ThreadPoolManager getInstance() {
      return threadPoolManager;
   }

   private synchronized ThreadPoolExecutor getOrCreate(String poolName, Integer threadCorePoolSize, Integer threadMaxPoolSize, Integer queueSize, Long idleTime) throws ThreadPoolException {
      if (executorsMap == null) {
         executorsMap = new HashMap<>();
      }

      if (poolName == null) {
         poolName = "Default";
      }

      if (executorsMap.containsKey(poolName)) {
         return executorsMap.get(poolName);
      } else {
         threadCorePoolSize = threadCorePoolSize != null ? threadCorePoolSize : 5;
         threadMaxPoolSize = threadMaxPoolSize != null ? threadMaxPoolSize : DEFAULT_MAX_POOL_SIZE;
         idleTime = idleTime != null ? idleTime : 0L;
         if (threadMaxPoolSize < threadCorePoolSize) {
            throw new ThreadPoolException(ThreadPoolException.ThreadPoolErrorCodes.INVALID_MAXPOOLSIZE);
         } else {
            BlockingQueue<Runnable> blockingQueue = queueSize != null ? new LinkedBlockingDeque<>(queueSize) : new LinkedBlockingDeque<>();
            ThreadPoolExecutor executor = new ThreadPoolExecutor(threadCorePoolSize, threadMaxPoolSize, idleTime, TimeUnit.MILLISECONDS, blockingQueue);
            executor.setThreadFactory(new ThreadPoolManager.ThreadFactoryImpl(poolName));
            executorsMap.put(poolName, executor);
            return executor;
         }
      }
   }

   public ThreadPoolExecutor createDefaultExecutor(String poolName) throws ThreadPoolException {
      return this.getOrCreate(poolName, null, null, null, null);
   }

   public ThreadPoolExecutor createThreadPoolExecutor(String poolName, Integer poolSize, Integer maxPoolSize) throws ThreadPoolException {
      return this.getOrCreate(poolName, poolSize, maxPoolSize, null, null);
   }

   public ThreadPoolExecutor createThreadPoolExecutor(String poolName, Integer poolSize, Integer maxPoolSize, Long aliveTime, Integer queueSize) throws ThreadPoolException {
      return this.getOrCreate(poolName, poolSize, maxPoolSize, queueSize, aliveTime);
   }

   public ThreadPoolExecutor getThreadPoolExecutor(String poolName) throws ThreadPoolException {
      if (poolName == null) {
         throw new ThreadPoolException(ThreadPoolException.ThreadPoolErrorCodes.INVALID_POOLNAME);
      } else {
         return executorsMap.get(poolName);
      }
   }

   public void setThreadName(String poolName, String threadName) throws ThreadPoolException {
      ThreadPoolExecutor executor = this.getThreadPoolExecutor(poolName);
      if (executor == null) {
         throw new ThreadPoolException(ThreadPoolException.ThreadPoolErrorCodes.INVALID_POOLNAME);
      } else {
         ThreadPoolManager.ThreadFactoryImpl threadFactory = (ThreadPoolManager.ThreadFactoryImpl)this.getThreadPoolExecutor(poolName).getThreadFactory();
         threadFactory.setThreadName(threadName);
      }
   }

   public Future<?> submit(String poolName, Runnable task) throws ThreadPoolException {
      ThreadPoolExecutor executor = this.getThreadPoolExecutor(poolName);
      if (executor == null) {
         throw new ThreadPoolException(ThreadPoolException.ThreadPoolErrorCodes.INVALID_POOLNAME);
      } else {
         return executor.submit(task);
      }
   }

   public <T> Future<T> submit(String poolName, Callable<T> task) throws ThreadPoolException {
      ThreadPoolExecutor executor = this.getThreadPoolExecutor(poolName);
      if (executor == null) {
         throw new ThreadPoolException(ThreadPoolException.ThreadPoolErrorCodes.INVALID_POOLNAME);
      } else {
         return executor.submit(task);
      }
   }

   public void shutdown(String poolName) throws ThreadPoolException {
      ThreadPoolExecutor executor = this.getThreadPoolExecutor(poolName);
      if (executor == null) {
         throw new ThreadPoolException(ThreadPoolException.ThreadPoolErrorCodes.INVALID_POOLNAME);
      } else {
         executorsMap.remove(poolName);
         executor.shutdown();
      }
   }

   public void awaitTermination(String poolName, long timeout, TimeUnit unit) throws ThreadPoolException, InterruptedException {
      ThreadPoolExecutor executor = this.getThreadPoolExecutor(poolName);
      if (executor == null) {
         throw new ThreadPoolException(ThreadPoolException.ThreadPoolErrorCodes.INVALID_POOLNAME);
      } else {
         executor.awaitTermination(timeout, unit);
      }
   }

   public List<Runnable> shutdownNow(String poolName) throws ThreadPoolException {
      ThreadPoolExecutor executor = this.getThreadPoolExecutor(poolName);
      if (executor == null) {
         throw new ThreadPoolException(ThreadPoolException.ThreadPoolErrorCodes.INVALID_POOLNAME);
      } else {
         executorsMap.remove(poolName);
         return executor.shutdownNow();
      }
   }

   public boolean isShutdown(String poolName) throws ThreadPoolException {
      ThreadPoolExecutor executor = this.getThreadPoolExecutor(poolName);
      if (executor == null) {
         throw new ThreadPoolException(ThreadPoolException.ThreadPoolErrorCodes.INVALID_POOLNAME);
      } else {
         return executor.isShutdown();
      }
   }

   public boolean isTerminated(String poolName) throws ThreadPoolException {
      ThreadPoolExecutor executor = this.getThreadPoolExecutor(poolName);
      if (executor == null) {
         throw new ThreadPoolException(ThreadPoolException.ThreadPoolErrorCodes.INVALID_POOLNAME);
      } else {
         return executor.isTerminated();
      }
   }

   public boolean isTerminating(String poolName) throws ThreadPoolException {
      ThreadPoolExecutor executor = this.getThreadPoolExecutor(poolName);
      if (executor == null) {
         throw new ThreadPoolException(ThreadPoolException.ThreadPoolErrorCodes.INVALID_POOLNAME);
      } else {
         return executor.isTerminating();
      }
   }

   public class ThreadFactoryImpl implements ThreadFactory {
      private String threadName;

      protected ThreadFactoryImpl(String name) {
         this.threadName = name;
      }

      @Override
      public Thread newThread(Runnable r) {
         return new Thread(r, this.threadName);
      }

      public void setThreadName(String threadName) {
         this.threadName = threadName;
      }
   }
}
