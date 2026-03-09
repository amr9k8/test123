package com.zoho.waf.agent.ratelimiter.agent;

import com.zoho.waf.api.protection.rateLimitRule.RollingWindowRateLimitRule;

public class AgentRollingWindowProgressiveLock extends AgentRollingWindow {
   private final int watchDuration;
   private final int violationLimit;
   private final int lockFactor;
   private int violationCount = 0;

   public AgentRollingWindowProgressiveLock(int threshold, int duration, int lockPeriod, int watchDuration, int violationLimit, int lockFactor) {
      super(threshold, duration, lockPeriod);
      this.watchDuration = watchDuration;
      this.violationLimit = violationLimit;
      this.lockFactor = lockFactor;
   }

   public AgentRollingWindowProgressiveLock(RollingWindowRateLimitRule rateLimitRule) {
      this(
         rateLimitRule.getThreshold(),
         rateLimitRule.getDuration(),
         rateLimitRule.getLockPeriod(),
         rateLimitRule.getWatchTime(),
         rateLimitRule.getViolationLimit(),
         rateLimitRule.getLockFactor()
      );
   }

   @Override
   protected boolean preViolationCheck(long time) {
      if (this.lockTime != -1L && this.lockTime + this.watchDuration > time) {
         if (super.preViolationCheck(time)) {
            return true;
         }

         this.violationCount++;
         if (this.violationCount >= this.violationLimit) {
            this.lockTill = time + this.lockFactor * this.lockPeriod * (this.violationCount - this.violationLimit);
            this.lockTime = time;
         }
      } else if (this.lockTime != -1L) {
         this.violationCount = 0;
      }

      return false;
   }

   @Override
   protected void violationAction(long time) {
      this.lockTime = time;
      if (this.lockTime > this.lockTill) {
         this.lockTill = time + this.lockPeriod;
      }

      this.accessTimes.clear();
      this.size.set(0);
   }

   @Override
   protected void clearState() {
      super.clearState();
   }
}
