package com.manageengine.ads.fw.util.queue.priority;

public class PriorityQueueEntry<E> implements Comparable<PriorityQueueEntry<E>> {
   protected Priority priority = Priority.DEFAULT;
   protected E data = (E)null;

   public PriorityQueueEntry(E data) {
      if (data == null) {
         throw new NullPointerException();
      } else {
         this.data = data;
      }
   }

   public PriorityQueueEntry(E data, Priority prioRity) {
      this.priority = prioRity;
      if (data == null) {
         throw new NullPointerException();
      } else {
         this.data = data;
      }
   }

   public int compareTo(PriorityQueueEntry<E> obj) {
      int x = this.priority.getPriority();
      int y = obj.priority.getPriority();
      return x < y ? -1 : (x == y ? 0 : 1);
   }

   public E getData() {
      return this.data;
   }

   public void setData(E data) {
      this.data = data;
   }

   public Priority getPriority() {
      return this.priority;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public int compareTo(Object var1) {
      return this.compareTo((PriorityQueueEntry<E>)var1);
   }
}
