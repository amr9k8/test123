package com.manageengine.ads.fw.common.threat.action;

public abstract class ThreatAction implements Runnable {
   private final int priority;

   public ThreatAction(int priority) {
      this.priority = priority;
   }

   int getPriority() {
      return this.priority;
   }

   public static enum Priority {
      POLL,
      LOAD,
      CONFIG;
   }
}
