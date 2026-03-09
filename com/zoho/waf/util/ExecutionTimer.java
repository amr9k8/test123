package com.zoho.waf.util;

import java.util.logging.Level;
import java.util.logging.Logger;

public class ExecutionTimer {
   private long startTime = -1L;
   private long stopTime = -1L;
   private long executionTime = -1L;
   public static final Logger LOGGER = Logger.getLogger(ExecutionTimer.class.getName());

   public static ExecutionTimer startInstance() {
      ExecutionTimer timer = new ExecutionTimer();
      timer.startTimer();
      return timer;
   }

   private void startTimer() {
      this.startTime = System.currentTimeMillis();
   }

   public void stop() {
      if (this.startTime != -1L) {
         this.stopTime = System.currentTimeMillis();
         this.executionTime = this.stopTime - this.startTime;
      } else {
         LOGGER.log(Level.SEVERE, "Timer is not running. stop() called without starting the timer  ");
      }
   }

   public boolean isStopped() {
      return this.stopTime != -1L;
   }

   public long getExecutionTime() {
      if (this.startTime != -1L && !this.isStopped()) {
         this.stop();
      }

      return this.executionTime;
   }
}
