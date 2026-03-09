package com.zoho.waf.agent.ratelimiter;

import com.zoho.waf.agent.ratelimiter.agent.AgentRollingWindowHipLock;
import com.zoho.waf.util.wrapper.KeyBase;

public abstract class Window extends KeyBase {
   protected final int threshold;
   protected RateLimitLockInfo lock = null;

   protected Window(int threshold) {
      this.threshold = threshold;
   }

   public abstract boolean preRequest(int var1, long var2);

   public void postRequest(int throttleCreditScore) {
   }

   public RateLimitLockInfo getLock() {
      return this.lock;
   }

   public boolean verifyHip(String userHipCode) {
      AgentRollingWindowHipLock rollingWindow = (AgentRollingWindowHipLock)this;
      return rollingWindow.verifyHip(userHipCode);
   }

   @Override
   public boolean equal(Object o) {
      if (this == o) {
         return true;
      } else if (o != null && this.getClass() == o.getClass()) {
         Window window = (Window)o;
         return this.threshold == window.threshold;
      } else {
         return false;
      }
   }

   @Override
   public int hash() {
      int result = super.hashCode();
      return 31 * result + this.threshold;
   }
}
