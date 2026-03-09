package com.manageengine.ads.fw.common.executors.processor.queue.priority;

public class PriorityQueueFieldRunnable extends PriorityQueueComparator implements Runnable {
   public PriorityQueueFieldRunnable() {
   }

   public PriorityQueueFieldRunnable(Priority priority) {
      super(priority);
   }

   @Override
   public void run() {
   }
}
