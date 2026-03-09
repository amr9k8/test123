package com.zoho.sas.container;

import java.lang.Thread.State;
import java.lang.management.LockInfo;
import java.lang.management.ManagementFactory;
import java.lang.management.MonitorInfo;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.logging.Logger;

public class ThreadInformation {
   private static final Logger LOGGER = Logger.getLogger(ThreadInformation.class.getName());
   private static final String NEW_LINE = System.getProperty("line.separator");
   private static final String THREAD_STATE = "  Java.lang.Thread.State: ";
   private static final String ID = "\"  Id=";
   private static final String ON = " on ";
   private static final String WAITING = " waiting to lock ";
   private static final String LOCKED = " - locked ";
   private static final int NO_OF_LINES_PER_STACK_TRACE = 6;
   private static final int NO_OF_CHARS_PER_LINE = 75;

   public static void takeThreadDump() {
      StringBuilder stringBuilder = getThreadDump();
      LOGGER.info("Thread dump " + stringBuilder.toString());
   }

   public static StringBuilder getThreadDump() {
      ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();
      long[] threadIds = threadBean.getAllThreadIds();
      ThreadInfo[] threadInfoArray = threadBean.getThreadInfo(threadIds, true, true);
      int stringBuilderSize = threadIds.length * 6 * 75;
      StringBuilder stringBuilder = new StringBuilder(stringBuilderSize);

      for (ThreadInfo threadInfo : threadInfoArray) {
         if (threadInfo != null) {
            MonitorInfo[] monitorArray = threadInfo.getLockedMonitors();
            long threadId = threadInfo.getThreadId();
            long lockOwnerId = threadInfo.getLockOwnerId();
            String threadName = threadInfo.getThreadName();
            State threadState = threadInfo.getThreadState();
            String lockName = threadInfo.getLockName();
            String lockOwnerName = threadInfo.getLockOwnerName();
            LockInfo lockInfo = threadInfo.getLockInfo();
            StackTraceElement[] stackTrace = threadInfo.getStackTrace();
            stringBuilder.append(NEW_LINE);
            stringBuilder.append('"');
            stringBuilder.append(threadName);
            stringBuilder.append("\"  Id=");
            stringBuilder.append(threadId);
            stringBuilder.append("  Java.lang.Thread.State: ");
            stringBuilder.append(threadState);
            if (lockInfo != null) {
               if (threadState == State.WAITING || threadState == State.TIMED_WAITING) {
                  stringBuilder.append(" on ");
               }

               if (threadState == State.BLOCKED) {
                  stringBuilder.append(" waiting to lock ");
               }

               stringBuilder.append(lockInfo);
            }

            stringBuilder.append(NEW_LINE);
            if (lockOwnerName != null && lockOwnerId != -1L) {
               stringBuilder.append(" LockName: ").append(lockName);
               stringBuilder.append(" Owner Id: ").append(lockOwnerId);
               stringBuilder.append(" Owner Name: ").append(lockOwnerName);
               stringBuilder.append(NEW_LINE);
            }

            for (int i = 0; i < stackTrace.length; i++) {
               stringBuilder.append(" " + stackTrace[i] + NEW_LINE);

               for (int j = 0; j < monitorArray.length; j++) {
                  if (monitorArray[j].getLockedStackDepth() == i) {
                     stringBuilder.append(" - locked ");
                     stringBuilder.append(monitorArray[j].toString());
                     stringBuilder.append(NEW_LINE);
                  }
               }
            }
         }
      }

      return stringBuilder;
   }
}
