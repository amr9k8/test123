package com.zoho.waf.util.counter;

public abstract class CyclicCounter implements Counter {
   protected int maxVal;

   public CyclicCounter(int maxVal) {
      if (maxVal <= 0) {
         throw new IllegalArgumentException("Input value " + maxVal + " less than or equal to 0.");
      } else {
         this.maxVal = maxVal;
      }
   }

   @Override
   public abstract int getNext();

   public void setMaxValue(int newMaxVal) {
      this.maxVal = newMaxVal;
   }

   public abstract int resetAndGetNext();
}
