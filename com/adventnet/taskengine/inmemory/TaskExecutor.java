package com.adventnet.taskengine.inmemory;

import com.zoho.conf.Configuration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionHandler;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

public class TaskExecutor {
   private static Class listenerClass;
   private static ConcurrentHashMap<String, TaskExecutor> map = new ConcurrentHashMap<>();
   private ThreadPoolExecutor executor;
   private AtomicLong counter = new AtomicLong(1L);

   private TaskExecutor(final String name, int threadPoolSize, int queueSize, RejectedExecutionHandler executionHandler, boolean isFixed) {
      ThreadFactory tf = new ThreadFactory() {
         @Override
         public Thread newThread(Runnable run) {
            return new Thread(run, name + "-" + TaskExecutor.this.counter.getAndIncrement());
         }
      };
      BlockingQueue queue = new LinkedBlockingQueue(queueSize);
      this.executor = new ThreadPoolExecutor(threadPoolSize, threadPoolSize, 1L, TimeUnit.MINUTES, queue, tf, executionHandler);
      if (!isFixed) {
         this.executor.allowCoreThreadTimeOut(true);
      }
   }

   public static void newExecutor(String name, int threadPoolSize, int queueSize, RejectedExecutionHandler handler) throws Exception {
      validate(name, threadPoolSize, queueSize, handler);
      TaskExecutor executor = new TaskExecutor(name, threadPoolSize, queueSize, handler, false);
      map.put(name, executor);
   }

   public static void newFixedExecutor(String name, int threadPoolSize, int queueSize, RejectedExecutionHandler handler) throws Exception {
      validate(name, threadPoolSize, queueSize, handler);
      TaskExecutor executor = new TaskExecutor(name, threadPoolSize, queueSize, handler, true);
      map.put(name, executor);
   }

   private static void validate(String name, int threadPoolSize, int queueSize, RejectedExecutionHandler handler) throws Exception {
      if (threadPoolSize <= 0) {
         throw new IllegalArgumentException("ThreadPoolSize must be greater than 0");
      } else if (queueSize <= 0) {
         throw new IllegalArgumentException("Internal Queue Size must be greater 0");
      } else if (handler == null) {
         throw new IllegalArgumentException("RejectedExecutionHandler must not be NULL");
      } else if (map.containsKey(name)) {
         throw new IllegalArgumentException("TaskExecutor '" + name + "' already exists");
      }
   }

   public static TaskExecutor getExecutor(String name) throws Exception {
      TaskExecutor executor = map.get(name);
      if (executor == null) {
         throw new IllegalArgumentException("TaskExecutor '" + name + "' not found");
      } else {
         return executor;
      }
   }

   public <T> Future<T> submit(Callable<T> callable) throws Exception {
      return this.submit(callable, callable.getClass().getName());
   }

   private <T> Future<T> submit(Callable<T> callable, String className) throws Exception {
      ExecutorListener listener = (ExecutorListener)listenerClass.newInstance();
      Callable<T> wrapper = (Callable<T>)listener.preRun(callable, className);
      return this.executor.submit(wrapper);
   }

   public Future submit(final Runnable runnable) throws Exception {
      Callable callable = new Callable() {
         @Override
         public Object call() throws Exception {
            runnable.run();
            return null;
         }
      };
      return this.submit(callable, runnable.getClass().getName());
   }

   static {
      try {
         String str = ExecutorListener.class.getName();
         String listenerClassName = Configuration.getString(str);
         listenerClassName = listenerClassName == null ? str : listenerClassName;
         listenerClass = Class.forName(listenerClassName);
      } catch (Exception var2) {
         throw new RuntimeException(var2);
      }
   }
}
