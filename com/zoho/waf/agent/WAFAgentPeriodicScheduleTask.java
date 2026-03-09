package com.zoho.waf.agent;

public abstract class WAFAgentPeriodicScheduleTask extends WAFAgentScheduleTask {
   private final long scheduleTime;
   private final long delayTime;

   public WAFAgentPeriodicScheduleTask(String name, long scheduleTime) {
      super(name);
      this.scheduleTime = scheduleTime;
      this.delayTime = 0L;
   }

   public WAFAgentPeriodicScheduleTask(String name, long scheduleTime, long delayTime) {
      super(name);
      this.scheduleTime = scheduleTime;
      this.delayTime = delayTime;
   }

   @Override
   public final long getScheduleDelay() {
      return this.delayTime;
   }

   @Override
   public final long getScheduleTime() {
      return this.scheduleTime;
   }
}
