package com.zoho.waf.agent;

public abstract class WAFAgentFixedDelayScheduleTask extends WAFAgentScheduleTask {
   private final long delayTime;

   public WAFAgentFixedDelayScheduleTask(String name) {
      this(name, 0L);
   }

   public WAFAgentFixedDelayScheduleTask(String name, long delayTime) {
      super(name);
      this.delayTime = delayTime;
   }

   @Override
   public final long getScheduleDelay() {
      return this.delayTime;
   }

   @Override
   public final long getScheduleTime() {
      return -1L;
   }
}
