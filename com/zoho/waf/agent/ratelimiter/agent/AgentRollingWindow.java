package com.zoho.waf.agent.ratelimiter.agent;

import com.zoho.waf.api.protection.rateLimitRule.RollingWindowRateLimitRule;

public class AgentRollingWindow extends AbstractAgentRollingWindow {
   protected long lockTime = -1L;

   public AgentRollingWindow(int threshold, int duration, int lockPeriod) {
      super(threshold, duration, lockPeriod);
   }

   public AgentRollingWindow(RollingWindowRateLimitRule rateLimitRule) {
      this(rateLimitRule.getThreshold(), rateLimitRule.getDuration(), rateLimitRule.getLockPeriod());
   }

   @Override
   protected boolean preViolationCheck(long time) {
      return this.lockTill > time;
   }

   @Override
   protected void violationAction(long time) {
      this.lockTime = time;
      this.lockTill = time + this.lockPeriod;
      this.accessTimes.clear();
      this.size.set(0);
   }

   @Override
   protected void clearState() {
      this.lockTime = -1L;
   }
}
