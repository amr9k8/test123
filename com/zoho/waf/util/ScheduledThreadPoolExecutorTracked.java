package com.zoho.waf.util;

import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadFactory;

public class ScheduledThreadPoolExecutorTracked extends ScheduledThreadPoolExecutor {
   public ScheduledThreadPoolExecutorTracked(String poolName, int corePoolSize, ThreadFactory threadFactory) {
      super(corePoolSize, threadFactory);
      AppThreadPoolStats.addExecutor(poolName, this);
   }
}
