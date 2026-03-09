package com.manageengine.ads.fw.adsync.syncthreadpool;

import com.manageengine.ads.fw.util.CommonUtil;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.RunnableFuture;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class ADSyncThreadPoolExecutor {
   private static ThreadPoolExecutor executor = null;
   private static ThreadPoolExecutor totalSyncExecutor = null;
   private static ThreadPoolExecutor rangedAttrSyncExecutor = null;
   private static int maxPoolSize = 5;
   private static int rangeAttrSyncMaxPoolSize = 3;
   private static int totalSyncMaxPoolSize = 1;
   public static final Integer VIEW_ATTR_THREAD_POOL_EXECUTOR = 1;
   public static final Integer TOTAL_ATTR_THREAD_POOL_EXECUTOR = 2;
   public static final Integer RANGED_ATTR_THREAD_POOL_EXECUTOR = 3;

   private ADSyncThreadPoolExecutor() {
      if (CommonUtil.getProductParamValue("MAX_THREADPOOL_SIZE") != null) {
         maxPoolSize = Integer.parseInt(CommonUtil.getProductParamValue("MAX_THREADPOOL_SIZE"));
      }

      executor = new ThreadPoolExecutor(maxPoolSize, maxPoolSize, 0L, TimeUnit.MILLISECONDS, new PriorityBlockingQueue<>(10, PriorityFuture.comp)) {
         @Override
         protected RunnableFuture newTaskFor(Callable callable) {
            RunnableFuture newTaskFor = super.newTaskFor(callable);
            return new PriorityFuture(newTaskFor, ((PriorityCallable)callable).getPriority());
         }
      };
      totalSyncExecutor = new ThreadPoolExecutor(
         totalSyncMaxPoolSize, totalSyncMaxPoolSize, 0L, TimeUnit.MILLISECONDS, new PriorityBlockingQueue<>(10, PriorityFuture.comp)
      ) {
         @Override
         protected RunnableFuture newTaskFor(Callable callable) {
            RunnableFuture newTaskFor = super.newTaskFor(callable);
            return new PriorityFuture(newTaskFor, ((PriorityCallable)callable).getPriority());
         }
      };
      rangedAttrSyncExecutor = new ThreadPoolExecutor(
         rangeAttrSyncMaxPoolSize, rangeAttrSyncMaxPoolSize, 0L, TimeUnit.MILLISECONDS, new PriorityBlockingQueue<>(10, PriorityFuture.comp)
      ) {
         @Override
         protected RunnableFuture newTaskFor(Callable callable) {
            RunnableFuture newTaskFor = super.newTaskFor(callable);
            return new PriorityFuture(newTaskFor, ((PriorityCallable)callable).getPriority());
         }
      };
   }

   public static ThreadPoolExecutor getInstance() {
      if (executor == null) {
         synchronized (ADSyncThreadPoolExecutor.class) {
            if (executor == null) {
               new ADSyncThreadPoolExecutor();
            }
         }
      }

      return executor;
   }

   public static ThreadPoolExecutor getTotalSyncInstance() {
      if (totalSyncExecutor == null) {
         synchronized (ADSyncThreadPoolExecutor.class) {
            if (totalSyncExecutor == null) {
               new ADSyncThreadPoolExecutor();
            }
         }
      }

      return totalSyncExecutor;
   }

   public static ThreadPoolExecutor getRangedAttrSyncInstance() {
      if (rangedAttrSyncExecutor == null) {
         synchronized (ADSyncThreadPoolExecutor.class) {
            if (rangedAttrSyncExecutor == null) {
               new ADSyncThreadPoolExecutor();
            }
         }
      }

      return rangedAttrSyncExecutor;
   }
}
