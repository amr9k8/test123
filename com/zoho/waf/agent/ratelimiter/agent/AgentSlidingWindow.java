package com.zoho.waf.agent.ratelimiter.agent;

import com.zoho.waf.agent.ratelimiter.SlidingWindowRateLimitLockInfo;
import com.zoho.waf.agent.ratelimiter.TimedWindow;
import com.zoho.waf.agent.ratelimiter.server.TimeFrame;
import com.zoho.waf.api.protection.rateLimitRule.RateLimitRule;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicIntegerArray;
import java.util.concurrent.atomic.AtomicLong;

public class AgentSlidingWindow extends TimedWindow {
   private final AtomicIntegerArray windowCounts;
   private final long[] windowTimes;
   private final int windowDuration;
   private int windowParts = 3;
   private volatile int head = -1;
   private volatile int tail = -1;
   private AtomicLong lockTill = new AtomicLong();
   private AtomicInteger totalCount = new AtomicInteger();

   public AgentSlidingWindow(int threshold, int duration) {
      super(threshold, duration);
      this.windowParts = Math.max(duration > 3600000 ? 10 : Math.min((duration + 1800000) / 600000, 10), 3);
      this.windowDuration = duration / this.windowParts;
      this.windowCounts = new AtomicIntegerArray(this.windowParts + 1);
      this.windowTimes = new long[this.windowParts + 1];
      Arrays.fill(this.windowTimes, Long.MAX_VALUE);
   }

   public AgentSlidingWindow(RateLimitRule rateLimitRule) {
      this(rateLimitRule.getThreshold(), rateLimitRule.getDuration());
   }

   @Override
   public boolean preRequest(int throttleCreditScore, long currentRequestArrivalTimeInMillis) {
      while (this.lockTill.get() <= currentRequestArrivalTimeInMillis) {
         long currentLockTill = this.lockTill.get();
         long excessWindowTime = currentRequestArrivalTimeInMillis % this.windowDuration;
         long timeToWindow = currentRequestArrivalTimeInMillis - excessWindowTime;
         if (timeToWindow != this.windowTimes[this.head == -1 ? 0 : this.head]) {
            this.moveWindow(timeToWindow);
         }

         int prevWindowCount = 0;
         float percentageExcess = (float)excessWindowTime / this.windowDuration;
         if (this.tail > -1) {
            prevWindowCount = (int)(this.windowCounts.get(this.tail) - this.windowCounts.get(this.tail) * (1.0F - percentageExcess));
         }

         int fractionalTotalCount = this.totalCount.get() - prevWindowCount;
         if (fractionalTotalCount + throttleCreditScore > this.threshold) {
            if (!this.lockTill.compareAndSet(currentLockTill, currentRequestArrivalTimeInMillis + this.duration)) {
               continue;
            }

            this.lock = new SlidingWindowRateLimitLockInfo(
               currentRequestArrivalTimeInMillis,
               this.threshold,
               this.duration,
               new TimeFrame(timeToWindow, timeToWindow + this.duration, fractionalTotalCount),
               prevWindowCount
            );
            return true;
         }

         this.windowCounts.incrementAndGet(this.head);
         this.totalCount.addAndGet(throttleCreditScore);
         return false;
      }

      return true;
   }

   private void moveWindow(long newWindowTime) {
      synchronized (this) {
         if (newWindowTime != this.windowTimes[this.head == -1 ? 0 : this.head]) {
            this.head = (this.head + 1) % this.windowCounts.length();
            if (this.head == this.windowParts && this.tail == -1) {
               this.tail++;
            }

            for (long firstWindowTime = newWindowTime - this.duration;
               this.tail > -1 && this.windowTimes[this.tail] < firstWindowTime;
               this.tail = (this.tail + 1) % this.windowCounts.length()
            ) {
               this.totalCount.addAndGet(-this.windowCounts.get(this.tail));
            }

            this.windowCounts.set(this.head, 0);
            this.windowTimes[this.head] = newWindowTime;
         }
      }
   }
}
