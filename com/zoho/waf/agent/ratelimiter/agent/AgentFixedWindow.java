package com.zoho.waf.agent.ratelimiter.agent;

import com.zoho.waf.agent.ratelimiter.FixedWindowRateLimitLockInfo;
import com.zoho.waf.agent.ratelimiter.TimedWindow;
import com.zoho.waf.agent.ratelimiter.server.TimeFrame;
import com.zoho.waf.api.protection.rateLimitRule.RateLimitRule;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public class AgentFixedWindow extends TimedWindow {
   private final AtomicLong lockTill = new AtomicLong();
   private final AtomicLong currentWindow = new AtomicLong();
   private final AtomicInteger currentCount = new AtomicInteger();

   public AgentFixedWindow(int threshold, int duration) {
      super(threshold, duration);
   }

   public AgentFixedWindow(RateLimitRule rateLimitRule) {
      this(rateLimitRule.getThreshold(), rateLimitRule.getDuration());
   }

   @Override
   public boolean preRequest(int throttleCreditScore, long currentRequestArrivalTimeInMillis) {
      while (this.lockTill.get() <= currentRequestArrivalTimeInMillis) {
         long timeToWindow = currentRequestArrivalTimeInMillis - currentRequestArrivalTimeInMillis % this.duration;
         if (this.currentWindow.get() != timeToWindow) {
            this.moveWindow(timeToWindow);
         }

         long currentLockTill = this.lockTill.get();
         if (this.currentCount.get() + throttleCreditScore > this.threshold) {
            if (!this.lockTill.compareAndSet(currentLockTill, currentRequestArrivalTimeInMillis + this.duration)) {
               continue;
            }

            this.lock = new FixedWindowRateLimitLockInfo(
               currentRequestArrivalTimeInMillis,
               this.threshold,
               this.duration,
               new TimeFrame(this.currentWindow.get(), this.currentWindow.get() + this.duration, this.currentCount.get())
            );
            return true;
         }

         this.currentCount.addAndGet(throttleCreditScore);
         return false;
      }

      return true;
   }

   private void moveWindow(long newWindowTime) {
      synchronized (this) {
         if (this.currentWindow.get() != newWindowTime) {
            this.currentWindow.set(newWindowTime);
            this.lockTill.set(0L);
            this.currentCount.set(0);
         }
      }
   }
}
