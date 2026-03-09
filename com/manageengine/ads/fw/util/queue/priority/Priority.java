package com.manageengine.ads.fw.util.queue.priority;

public enum Priority {
   HIGH,
   MEDIUM,
   LOW,
   DEFAULT;

   public int getPriority() {
      switch (this) {
         case HIGH:
            return 10;
         case MEDIUM:
            return 20;
         case LOW:
            return 100;
         default:
            return 50;
      }
   }
}
