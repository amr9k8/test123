package com.adventnet.taskengine.inmemory;

import java.util.concurrent.Callable;

public class ExecutorListener<T> implements Callable<T> {
   public Object preRun(Callable callable, String className) throws Exception {
      return callable;
   }

   @Override
   public T call() throws Exception {
      return null;
   }
}
