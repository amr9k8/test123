package com.manageengine.ads.fw.common.executors.processor.queue.priority;

public class PriorityQueueField<E> extends PriorityQueueComparator {
   private E data = (E)null;

   public PriorityQueueField(E data) {
      if (data == null) {
         throw new NullPointerException();
      } else {
         this.data = data;
      }
   }

   public PriorityQueueField(E data, Priority prioRity) {
      super(prioRity);
      if (data == null) {
         throw new NullPointerException();
      } else {
         this.data = data;
      }
   }

   public E getData() {
      return this.data;
   }

   public void setData(E data) {
      this.data = data;
   }
}
