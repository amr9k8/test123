package com.zoho.waf.agent.ratelimiter.server;

import com.zoho.waf.agent.ratelimiter.FixedWindowRateLimitLockInfo;
import com.zoho.waf.api.protection.RateLimitProtectionRule;
import com.zoho.waf.api.protection.rateLimitRule.RateLimitRule;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;

public class ServerFixedWindow extends ServerScopeWindow {
   public static final Logger LOGGER = Logger.getLogger(ServerFixedWindow.class.getName());
   private final AtomicLong lockTill = new AtomicLong();
   private final AtomicLong currentWindow = new AtomicLong();
   private final AtomicLong currentSmallWindow = new AtomicLong();
   private final AtomicInteger currentCount = new AtomicInteger();
   private final AtomicInteger currentSmallCount = new AtomicInteger();
   private final AtomicLong endTime = new AtomicLong();
   private int redisCountFactor = 1;
   private int redisTimeFactor = 10;

   public ServerFixedWindow(String requestRateLimitKey, RateLimitProtectionRule rateLimitProtectionRule) throws Exception {
      super(requestRateLimitKey, rateLimitProtectionRule);
   }

   private void incrementAndGetValueFromCache(long currentAccessTimeInMillis) throws Exception {
      this.currentCount.set((int)RedisCacheAPI.incrementAndGetValue(this.requestWindowKey, this.currentSmallCount.get()));
   }

   private void setExpireTime(long currentAccessTimeInMillis) throws Exception {
      long expireTimeInMillis = this.endTime.get() - currentAccessTimeInMillis;
      RedisCacheAPI.setExpireTime(this.requestWindowKey, expireTimeInMillis);
   }

   @Override
   public boolean preRequest(int throttleCreditScore, long currentAccessTimeInMillis) throws Exception {
      Iterator var4 = this.rateLimitProtectionRule.getRateLimitRuleMap().values().iterator();
      if (var4.hasNext()) {
         RateLimitRule rateLimitRule = (RateLimitRule)var4.next();
         int threshold = rateLimitRule.getThreshold();
         int duration = rateLimitRule.getDuration();

         long time;
         long currentLockTill;
         do {
            time = System.currentTimeMillis();
            if (this.lockTill.get() > time) {
               return true;
            }

            long timeToWindow = time - time % duration;
            if (this.currentWindow.get() != timeToWindow) {
               this.moveWindow(timeToWindow, duration, currentAccessTimeInMillis);
            }

            long timeToSmallWindow = timeToWindow + duration / this.redisTimeFactor;
            if (this.currentSmallWindow.get() != timeToSmallWindow) {
               this.moveSmallWindow(timeToSmallWindow, time);
            }

            currentLockTill = this.lockTill.get();
            if (this.currentSmallCount.get() > this.redisCountFactor) {
               this.incrementAndGetValueFromCache(currentAccessTimeInMillis);
               this.currentSmallCount.set(0);
            }

            if (this.currentCount.get() + throttleCreditScore <= threshold) {
               this.currentCount.addAndGet(throttleCreditScore);
               this.currentSmallCount.addAndGet(throttleCreditScore);
               return false;
            }
         } while (!this.lockTill.compareAndSet(currentLockTill, time + duration));

         this.lock = new FixedWindowRateLimitLockInfo(
            currentAccessTimeInMillis, threshold, duration, new TimeFrame(this.currentWindow.get(), this.endTime.get(), this.currentCount.get())
         );
         return true;
      } else {
         return false;
      }
   }

   private void moveSmallWindow(long timeToSmallWindow, long currentAccessTimeInMillis) throws Exception {
      synchronized (this) {
         this.incrementAndGetValueFromCache(currentAccessTimeInMillis);
         this.currentSmallWindow.set(timeToSmallWindow);
         this.currentSmallCount.set(0);
      }
   }

   private void moveWindow(long newWindowTime, long duration, long currentAccessTimeInMillis) throws Exception {
      synchronized (this) {
         if (this.currentWindow.get() != newWindowTime) {
            this.currentWindow.set(newWindowTime);
            this.endTime.set(newWindowTime + duration);
            this.lockTill.set(0L);
            this.currentCount.set(0);
            this.incrementAndGetValueFromCache(currentAccessTimeInMillis);
            this.setExpireTime(currentAccessTimeInMillis);
         }
      }
   }

   @Override
   protected Map<String, String> fetchInfoFromRedis(boolean validateAndLock, int rateLimitCreditScore, long currentAccessTimeInMillis) {
      return null;
   }

   @Override
   protected void setLockInfo(Map<String, String> info, boolean isLockedNow) {
   }
}
