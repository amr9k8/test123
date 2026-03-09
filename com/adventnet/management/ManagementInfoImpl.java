package com.adventnet.management;

import java.lang.management.ManagementFactory;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ManagementInfoImpl implements ManagementInfo {
   private static final Logger LOGGER = Logger.getLogger(ManagementInfoImpl.class.getName());

   @Override
   public Properties getStatistics() {
      Properties memoryStats = this.getMemoryStats();
      Properties threadStats = this.getThreadStats();
      Properties stats = new Properties();
      stats.putAll(memoryStats);
      stats.putAll(threadStats);
      return stats;
   }

   private Properties getMemoryStats() {
      double freeMemory = Runtime.getRuntime().freeMemory() / 1024L / 1024L;
      double totalMemory = Runtime.getRuntime().totalMemory() / 1024L / 1024L;
      double freeMemoryInPer = freeMemory * 100.0 / totalMemory;
      double heapMemory = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getCommitted() / 1024L / 1024L;
      double nonheapMemory = ManagementFactory.getMemoryMXBean().getNonHeapMemoryUsage().getCommitted() / 1024L / 1024L;
      Properties memoryStats = new Properties();
      memoryStats.setProperty("Free Memory (MB)", this.roundOff(freeMemory));
      memoryStats.setProperty("Free Memory in Percentage", this.roundOff(freeMemoryInPer));
      memoryStats.setProperty("HeapMemory Usage (MB)", this.roundOff(heapMemory));
      memoryStats.setProperty("NonHeapMemory Usage (MB)", this.roundOff(nonheapMemory));
      return memoryStats;
   }

   private String roundOff(double valueInDouble) {
      String value = String.valueOf(valueInDouble);
      int indexOfDot = value.indexOf(46);
      if (indexOfDot > 0 && indexOfDot + 3 < value.length()) {
         value = value.substring(0, indexOfDot + 3);
      }

      return value;
   }

   private Properties getThreadStats() {
      Properties threadStats = new Properties();

      try {
         long[] deadlocked = ManagementFactory.getThreadMXBean().findMonitorDeadlockedThreads();
         long deadlockedThreads = deadlocked == null ? 0L : deadlocked.length;
         long runnableThreads = 0L;
         long newThreads = 0L;
         long blockedThreads = 0L;
         long daemonThreads = 0L;
         ThreadGroup threadGroup = Thread.currentThread().getThreadGroup();
         int count = threadGroup.activeCount();
         Thread[] listOfThreads = new Thread[count];
         threadGroup.enumerate(listOfThreads);

         for (int i = 0; i < count; i++) {
            Thread th = listOfThreads[i];
            if (th.isDaemon()) {
               daemonThreads++;
            }

            if (th.getState().toString().equals("RUNNABLE")) {
               runnableThreads++;
            } else if (th.getState().toString().equals("NEW")) {
               newThreads++;
            } else if (th.getState().toString().equals("BLOCKED")) {
               blockedThreads++;
            }
         }

         threadStats.setProperty("Daemon Threads", String.valueOf(daemonThreads));
         threadStats.setProperty("Runnable Threads", String.valueOf(runnableThreads));
         threadStats.setProperty("Blocked Threads", String.valueOf(blockedThreads));
         threadStats.setProperty("Active Threads", String.valueOf(count));
         threadStats.setProperty("Deadlocked Threads", String.valueOf(deadlockedThreads));
      } catch (Exception var18) {
         LOGGER.log(Level.INFO, var18.getMessage(), (Throwable)var18);
      }

      return threadStats;
   }
}
