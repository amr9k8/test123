package com.zoho.waf.util;

import java.util.TimerTask;

public abstract class CancellableTimerTask extends TimerTask {
   protected volatile boolean cancelled = false;

   @Override
   public boolean cancel() {
      this.cancelled = true;
      return super.cancel();
   }

   public boolean isCancelled() {
      return this.cancelled;
   }
}
