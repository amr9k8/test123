package com.manageengine.ads.fw.adsync.syncthreadpool;

import java.util.Comparator;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.RunnableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public class PriorityFuture implements RunnableFuture {
   private RunnableFuture src;
   private int priority;
   public static Comparator<Runnable> comp = new Comparator<Runnable>() {
      public int compare(Runnable o1, Runnable o2) {
         if (o1 == null && o2 == null) {
            return 0;
         } else if (o1 == null) {
            return -1;
         } else if (o2 == null) {
            return 1;
         } else {
            int p1 = ((PriorityFuture)o1).getPriority();
            int p2 = ((PriorityFuture)o2).getPriority();
            return p1 > p2 ? 1 : (p1 == p2 ? 0 : -1);
         }
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public int compare(Object var1, Object var2) {
         return this.compare((Runnable)var1, (Runnable)var2);
      }
   };

   public PriorityFuture(RunnableFuture other, int priority) {
      this.src = other;
      this.priority = priority;
   }

   public int getPriority() {
      return this.priority;
   }

   @Override
   public boolean cancel(boolean mayInterruptIfRunning) {
      return this.src.cancel(mayInterruptIfRunning);
   }

   @Override
   public boolean isCancelled() {
      return this.src.isCancelled();
   }

   @Override
   public boolean isDone() {
      return this.src.isDone();
   }

   @Override
   public void run() {
      this.src.run();
   }

   @Override
   public Object get() throws InterruptedException, ExecutionException {
      return null;
   }

   @Override
   public Object get(long timeout, TimeUnit unit) throws InterruptedException, ExecutionException, TimeoutException {
      return null;
   }
}
