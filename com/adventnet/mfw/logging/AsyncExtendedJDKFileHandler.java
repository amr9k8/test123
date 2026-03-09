package com.adventnet.mfw.logging;

import com.adventnet.persistence.internal.AppResources;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.TimeUnit;
import java.util.logging.FileHandler;
import java.util.logging.LogRecord;

public class AsyncExtendedJDKFileHandler extends FileHandler {
   protected static AsyncExtendedJDKFileHandler.LoggerThread logger = new AsyncExtendedJDKFileHandler.LoggerThread();
   private static final int OVERFLOW_DROP_LAST = 1;
   private static final int OVERFLOW_DROP_FIRST = 2;
   private static final int OVERFLOW_DROP_FLUSH = 3;
   private static final int OVERFLOW_DROP_CURRENT = 4;
   private static final int OVERFLOW_DROP_TYPE = Integer.parseInt(System.getProperty("asyncOverflowDropType", "1"));
   private static final int DEFAULT_MAX_RECORDS = Integer.parseInt(System.getProperty("asyncMaxRecordCount", "10000"));
   protected static LinkedBlockingDeque<AsyncExtendedJDKFileHandler.LogEntry> queue = new LinkedBlockingDeque<>(DEFAULT_MAX_RECORDS);
   protected volatile boolean closed = false;

   public AsyncExtendedJDKFileHandler() throws IOException, SecurityException {
   }

   public AsyncExtendedJDKFileHandler(String pattern) throws IOException, SecurityException {
      super(pattern);
   }

   public AsyncExtendedJDKFileHandler(String pattern, boolean append) throws IOException, SecurityException {
      super(pattern, append);
   }

   public AsyncExtendedJDKFileHandler(String pattern, int limit, int count) throws IOException, SecurityException {
      super(pattern, limit, count);
   }

   public AsyncExtendedJDKFileHandler(String pattern, int limit, int count, boolean append) throws IOException, SecurityException {
      super(pattern, limit, count, append);
   }

   @Override
   public void close() {
      if (!this.closed) {
         this.closed = true;
         super.close();
      }
   }

   @Override
   public void publish(LogRecord record) {
      if (this.isLoggable(record)) {
         AsyncExtendedJDKFileHandler.LogEntry entry = new AsyncExtendedJDKFileHandler.LogEntry(record, this);
         boolean added = false;

         try {
            while (!added && !queue.offer(entry)) {
               switch (OVERFLOW_DROP_TYPE) {
                  case 1:
                     queue.pollLast();
                     break;
                  case 2:
                     queue.pollFirst();
                     break;
                  case 3:
                     added = queue.offer(entry, 1000L, TimeUnit.MILLISECONDS);
                     break;
                  case 4:
                     added = true;
               }
            }
         } catch (InterruptedException var5) {
            Thread.interrupted();
         }
      }
   }

   protected void publishInternal(LogRecord record) {
      super.publish(record);
   }

   static {
      String serverHome = AppResources.SERVER_HOME;
      String logDir = serverHome + File.separator + "logs";
      File file = new File(logDir);
      if (!file.exists()) {
         file.mkdir();
      }

      logger.start();
   }

   protected static class LogEntry {
      private LogRecord record;
      private AsyncExtendedJDKFileHandler handler;

      public LogEntry(LogRecord record, AsyncExtendedJDKFileHandler handler) {
         this.record = record;
         this.handler = handler;
      }

      public boolean flush() {
         if (this.handler.closed) {
            return false;
         } else {
            this.handler.publishInternal(this.record);
            return true;
         }
      }
   }

   protected static class LoggerThread extends Thread {
      protected boolean run = true;

      public LoggerThread() {
         this.setDaemon(true);
         this.setName("AsyncExtendedJDKFileHandler-" + System.identityHashCode(this));
      }

      @Override
      public void run() {
         while (this.run) {
            try {
               AsyncExtendedJDKFileHandler.LogEntry entry = AsyncExtendedJDKFileHandler.queue.poll(1000L, TimeUnit.MILLISECONDS);
               if (entry != null) {
                  entry.flush();
               }
            } catch (Exception var2) {
               var2.printStackTrace();
            }
         }
      }
   }
}
