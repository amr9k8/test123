package com.manageengine.ads.fw.onpremise.util;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class ThreadUtil {
   private static ExecutorService executorService = Executors.newCachedThreadPool();

   public static void executeTask(Runnable runnable) {
      executorService.submit(runnable);
   }

   public static <T> List<Future<T>> executeTask(List<Callable<T>> callables) {
      List<Future<T>> futures = new ArrayList<>();

      for (int i = 0; i < callables.size(); i++) {
         Future<T> future = executorService.submit(callables.get(i));
         futures.add(future);
      }

      return futures;
   }

   public static ExecutorService getExecutorService() {
      return executorService;
   }
}
