package com.zoho.waf.agent.ratelimiter.agent;

import com.zoho.waf.agent.ratelimiter.RollingWindowRateLimitLockInfo;
import com.zoho.waf.agent.ratelimiter.TimedWindow;
import com.zoho.waf.agent.ratelimiter.server.TimeFrame;
import com.zoho.waf.api.captcha.Captcha;
import java.util.Iterator;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

public abstract class AbstractAgentRollingWindow extends TimedWindow {
   protected final ConcurrentLinkedQueue<Long> accessTimes = new ConcurrentLinkedQueue<>();
   protected final AtomicInteger size = new AtomicInteger();
   protected volatile long lockTill = 0L;
   private volatile boolean stateChanged = false;
   protected final int lockPeriod;
   protected Captcha captcha = null;

   protected AbstractAgentRollingWindow(int threshold, int duration, int lockPeriod) {
      super(threshold, duration);
      this.lockPeriod = lockPeriod;
   }

   @Override
   public boolean preRequest(int throttleCreditScore, long currentRequestArrivalTimeInMillis) {
      if (this.preViolationCheck(currentRequestArrivalTimeInMillis)) {
         return true;
      } else {
         if (this.stateChanged) {
            this.clearState();
            this.stateChanged = false;
         }

         long windowStartTime = currentRequestArrivalTimeInMillis - this.duration;
         Iterator<Long> iterator = this.accessTimes.iterator();

         while (iterator.hasNext()) {
            if (windowStartTime > iterator.next()) {
               iterator.remove();
               this.size.decrementAndGet();
            }
         }

         if (this.size.get() + throttleCreditScore > this.threshold) {
            this.violationAction(currentRequestArrivalTimeInMillis);
            this.stateChanged = true;
            if (this.captcha != null) {
               this.lock = new RollingWindowRateLimitLockInfo(
                  currentRequestArrivalTimeInMillis,
                  this.threshold,
                  this.duration,
                  new TimeFrame(windowStartTime, windowStartTime + this.duration, this.size.get()),
                  this.captcha.getCaptchaString(),
                  this.captcha.getCaptchaDigest()
               );
            } else {
               this.lock = new RollingWindowRateLimitLockInfo(
                  currentRequestArrivalTimeInMillis,
                  this.threshold,
                  this.duration,
                  new TimeFrame(windowStartTime, windowStartTime + this.duration, this.size.get()),
                  this.lockTill
               );
            }

            return true;
         } else {
            this.accessTimes.add(currentRequestArrivalTimeInMillis);
            this.size.addAndGet(throttleCreditScore);
            return false;
         }
      }
   }

   protected abstract boolean preViolationCheck(long var1);

   protected abstract void violationAction(long var1);

   protected abstract void clearState();
}
