package com.zoho.waf.agent.ratelimiter.agent;

import com.zoho.waf.agent.ratelimiter.LiveWindowRateLimitLockInfo;
import com.zoho.waf.agent.ratelimiter.Window;
import com.zoho.waf.api.protection.rateLimitRule.RateLimitRule;
import java.util.concurrent.atomic.AtomicInteger;

public class AgentLiveWindow extends Window {
   private final AtomicInteger count = new AtomicInteger();

   public AgentLiveWindow(int threshold) {
      super(threshold);
   }

   public AgentLiveWindow(RateLimitRule rateLimitRule) {
      this(rateLimitRule.getThreshold());
   }

   @Override
   public boolean preRequest(int throttleCreditScore, long currentRequestArrivalTimeInMillis) {
      int currentCount;
      do {
         currentCount = this.count.get();
         if (currentCount + throttleCreditScore > this.threshold) {
            this.lock = new LiveWindowRateLimitLockInfo(currentRequestArrivalTimeInMillis, this.threshold, currentCount + throttleCreditScore);
            return true;
         }
      } while (!this.count.compareAndSet(currentCount, currentCount + throttleCreditScore));

      return false;
   }

   @Override
   public void postRequest(int throttleCreditScore) {
      this.count.addAndGet(-throttleCreditScore);
   }
}
