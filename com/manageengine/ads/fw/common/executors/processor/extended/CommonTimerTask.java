package com.manageengine.ads.fw.common.executors.processor.extended;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public class CommonTimerTask {
   public static <T> T execute(Callable<T> task, long time) throws InterruptedException, ExecutionException, TimeoutException {
      ExecutorService executor = Executors.newSingleThreadExecutor();
      Future<T> future = executor.submit(task);
      return future.get(time, TimeUnit.SECONDS);
   }
}
