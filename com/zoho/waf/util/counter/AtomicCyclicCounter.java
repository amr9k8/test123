package com.zoho.waf.util.counter;

import java.util.concurrent.atomic.AtomicInteger;

public class AtomicCyclicCounter extends CyclicCounter {
   public static final int INITIAL_VALUE = -1;
   private final AtomicInteger ai = new AtomicInteger(-1);

   public AtomicCyclicCounter(int maxVal) {
      super(maxVal);
   }

   @Override
   public int getNext() {
      if (this.maxVal == 1) {
         return 0;
      } else {
         int curVal;
         int newVal;
         do {
            curVal = this.ai.get();
            newVal = (curVal + 1) % this.maxVal;
         } while (!this.ai.compareAndSet(curVal, newVal));

         return newVal;
      }
   }

   @Override
   public int resetAndGetNext() {
      this.ai.set(-1);
      return this.getNext();
   }
}
