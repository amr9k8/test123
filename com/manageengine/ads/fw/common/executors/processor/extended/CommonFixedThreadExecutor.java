package com.manageengine.ads.fw.common.executors.processor.extended;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class CommonFixedThreadExecutor implements Executor {
   private static final int MAX_THREADS = 1;
   private static CommonFixedThreadExecutor executor = null;
   private static ExecutorService service = null;

   private CommonFixedThreadExecutor() {
      service = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS, new PriorityBlockingQueue<>());
   }

   public static Executor getInstance() {
      if (executor == null) {
         executor = new CommonFixedThreadExecutor();
      }

      return executor;
   }

   @Override
   public void execute(Runnable command) {
      service.execute(command);
   }
}
