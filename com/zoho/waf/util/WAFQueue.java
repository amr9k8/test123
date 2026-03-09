package com.zoho.waf.util;

import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.DataFormattable;
import com.zoho.waf.util.format.FormatFactory;
import java.util.Collection;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

public abstract class WAFQueue<E> implements Runnable {
   private static final Logger LOGGER = Logger.getLogger(WAFQueue.class.getName());
   private static final long SLEEP_TIME = TimeUnit.SECONDS.toMillis(5L);
   private static final long EXCEPTION_COUNT_LIMIT = 15L;
   private static final long QUEUE_COUNT_LIMIT = 100L;
   private final LinkedBlockingQueue<E> queue;
   private volatile boolean isQueueEnable = false;
   private boolean isRunning = false;
   private int exceptionCounter = 0;
   private int queueLimitCounter = 0;

   protected WAFQueue(int queueSize) {
      this.queue = new LinkedBlockingQueue<>(queueSize);
   }

   protected abstract void process(E var1) throws Exception;

   @Override
   public void run() {
      LOGGER.log(Level.INFO, "Started");
      this.isRunning = true;

      while (this.isQueueEnable) {
         E element = null;

         try {
            element = this.queue.take();
         } catch (Exception var5) {
            LOGGER.log(Level.INFO, "Exception occurred while fetching element from queue.", (Throwable)var5);
            continue;
         }

         try {
            this.process(element);
            this.exceptionCounter = 0;
         } catch (Exception var6) {
            this.exceptionCounter++;
            if (this.exceptionCounter == 15L) {
               this.exceptionCounter = 0;

               try {
                  Thread.sleep(SLEEP_TIME);
               } catch (InterruptedException var4) {
                  LOGGER.log(Level.INFO, "Interrupted Exception while sleeping in queue", (Throwable)var4);
               }
            }

            LOGGER.log(Level.INFO, "Exception occurred while processing element \"{0}\"", new Object[]{this.toString(element)});
         }
      }

      this.isRunning = false;
   }

   private Object toString(E element) {
      if (element instanceof DataFormat) {
         return ((DataFormat)element).getOriginal();
      } else {
         return element instanceof DataFormattable ? ((DataFormattable)element).getData(FormatFactory.JSON).getOriginal() : element;
      }
   }

   public void collectRemainings(Collection<E> elements) {
      this.queue.drainTo(elements);
   }

   public boolean isRunning() {
      return this.isQueueEnable ? this.isRunning : false;
   }

   private void incrementQueueLimitCounter() {
      this.queueLimitCounter++;
   }

   private void resetQueueLimitCounter() {
      this.queueLimitCounter = 0;
   }

   public boolean add(E element) {
      if (!this.isRunning()) {
         return false;
      } else if (this.queue.remainingCapacity() == 0) {
         this.incrementQueueLimitCounter();
         if (this.queueLimitCounter == 100L) {
            this.resetQueueLimitCounter();
            LOGGER.log(Level.INFO, "WAF Queue Limit Reached");
         }

         return false;
      } else {
         this.resetQueueLimitCounter();
         return this.queue.add(element);
      }
   }

   public void setQueueEnable(boolean isQueueEnable) {
      this.isQueueEnable = isQueueEnable;
   }
}
