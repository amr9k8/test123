package com.zoho.waf.agent;

public abstract class WAFAgentScheduleTask implements Runnable {
   private final String name;

   public WAFAgentScheduleTask(String name) {
      this.name = name;
   }

   public String getName() {
      return this.name;
   }

   @Override
   public final void run() {
      Thread currentThread = Thread.currentThread();
      String oldThreadName = currentThread.getName();
      currentThread.setName(this.getName());

      try {
         this.process();
      } finally {
         currentThread.setName(oldThreadName);
      }
   }

   protected abstract void process();

   public abstract long getScheduleDelay();

   public abstract long getScheduleTime();
}
