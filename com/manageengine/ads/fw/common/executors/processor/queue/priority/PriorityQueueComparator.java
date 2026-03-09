package com.manageengine.ads.fw.common.executors.processor.queue.priority;

public class PriorityQueueComparator implements Comparable<PriorityQueueComparator> {
   protected Priority prioRity = Priority.DEFAULT;

   public PriorityQueueComparator() {
   }

   public PriorityQueueComparator(Priority prioRity) {
      this.prioRity = prioRity;
   }

   public int compareTo(PriorityQueueComparator object) {
      int x = this.prioRity.getPriority();
      int y = object.prioRity.getPriority();
      return x < y ? -1 : (x == y ? 0 : 1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public int compareTo(Object var1) {
      return this.compareTo((PriorityQueueComparator)var1);
   }
}
