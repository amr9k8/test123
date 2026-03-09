package com.adventnet.taskengine.internal;

import java.util.concurrent.ThreadFactory;

public class SimpleThreadFactory implements ThreadFactory {
   private String factoryName = null;
   private int threadID = 1;

   public SimpleThreadFactory(String fName) {
      this.factoryName = fName;
   }

   @Override
   public Thread newThread(Runnable runnable) {
      return new Thread(runnable, this.factoryName + "-" + this.threadID++);
   }
}
