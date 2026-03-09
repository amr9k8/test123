package com.adventnet.iam.security;

import com.zoho.security.cache.CacheConfiguration;
import com.zoho.security.cache.RedisCacheAPI;
import com.zoho.security.dos.TimeFrame;
import java.util.logging.Level;
import java.util.logging.Logger;
import redis.clients.jedis.exceptions.JedisException;

public class FixedTimeFrame extends TimeFrame {
   public static final Logger LOGGER = Logger.getLogger(FixedTimeFrame.class.getName());
   private TimeFrame smallTimeFrame = null;
   private long countLimit = 1L;
   private boolean countLimitZero = true;
   private long threshold;
   private long duration;
   private long smallDuration;
   private int initialThresholdPercent;
   private int secondaryThresholdPercent;
   private String throttlesKey;
   private CacheConfiguration cacheConfiguration;

   public FixedTimeFrame(
      long intervalStartTime,
      long intervalEndTime,
      ThrottleRule throttleRule,
      int initialThresholdPercent,
      int secondaryThresholdPercent,
      long redisCountLimit,
      long redisTimeInterval,
      String throttlesKey,
      CacheConfiguration cacheConfiguration
   ) {
      super(intervalStartTime, intervalEndTime, getThrottlesKeyCount(throttlesKey, cacheConfiguration));
      this.threshold = throttleRule.getThreshold();
      this.duration = throttleRule.getDuration();
      this.throttlesKey = throttlesKey;
      this.cacheConfiguration = cacheConfiguration;
      this.initialThresholdPercent = initialThresholdPercent;
      this.secondaryThresholdPercent = secondaryThresholdPercent;
      this.countLimit = redisCountLimit;
      this.smallDuration = redisTimeInterval;
   }

   public static int getThrottlesKeyCount(String throttlesKey, CacheConfiguration cacheConfiguration) {
      return (Integer)DbCacheTimerMetrics.DB_CACHE_FIXED_TIMER.getTimer().record(() -> {
         return (int)RedisCacheAPI.incrementAndGetValue(throttlesKey, 0L, cacheConfiguration);
      });
   }

   public void incrementAndGetValueFromCache() {
      try {
         DbCacheTimerMetrics.DB_CACHE_FIXED_TIMER.getTimer().record(() -> {
            this.accessCount = (int)RedisCacheAPI.incrementAndGetValue(this.throttlesKey, this.smallTimeFrame.getAccessCount(), this.cacheConfiguration);
         });
      } catch (JedisException var2) {
         this.smallTimeFrame.setAccessCount(0);
         LOGGER.log(Level.INFO, "JedisException occured while incrementing accesscount in Redis Cache. Error-msg: {0}", new Object[]{var2.getMessage()});
         throw var2;
      }
   }

   protected void setExpireTime(long currentAccessTimeInMillis) {
      long expireTimeInMillis = this.getEndTime() - currentAccessTimeInMillis;
      DbCacheTimerMetrics.DB_CACHE_FIXED_TIMER.getTimer().record(() -> {
         RedisCacheAPI.pexpireAt(this.throttlesKey, expireTimeInMillis, this.cacheConfiguration);
      });
   }

   public void increment(long currentTimeInMillis, int throttleCreditScore) {
      if (this.smallTimeFrame != null && !this.smallTimeFrame.isTimeInRange(currentTimeInMillis)) {
         this.incrementAndGetValueFromCache();
         LOGGER.log(
            Level.FINE,
            "Time interval for Redis cache update exceeded. Incremented value {0} in redis access count for key {1,e} at TimeStamp: {2}. Throttle Duration: {3}, Current window access count: {4}",
            new Object[]{this.smallTimeFrame.getAccessCount(), this.throttlesKey, currentTimeInMillis, this.duration, this.accessCount}
         );
         this.smallTimeFrame = null;
      }

      if (this.smallTimeFrame == null) {
         long timeDiff = currentTimeInMillis - this.getStartTime();
         long smallTimeFrameFactor = timeDiff / this.smallDuration;
         long smallTimeFrameStartTime = this.getStartTime() + smallTimeFrameFactor * this.smallDuration;
         this.smallTimeFrame = new TimeFrame(smallTimeFrameStartTime, smallTimeFrameStartTime + this.smallDuration, 0);
      }

      this.smallTimeFrame.incrementAndGetAccessCount(throttleCreditScore);
      this.accessCount += throttleCreditScore;
      long percent = this.accessCount * 100 / this.threshold;
      if (percent > this.secondaryThresholdPercent) {
         this.countLimit = 1L;
      } else if (this.countLimitZero && percent > this.initialThresholdPercent) {
         this.countLimit /= 2L;
         this.countLimitZero = false;
      }

      if (this.smallTimeFrame.getAccessCount() >= this.countLimit) {
         this.incrementAndGetValueFromCache();
         LOGGER.log(
            Level.FINE,
            "Count limit for Redis cache update exceeded. Incremented value {0} in redis access count for key {1,e} at TimeStamp: {2}. Throttle Duration: {3}. Current window access count: {4}",
            new Object[]{this.smallTimeFrame.getAccessCount(), this.throttlesKey, currentTimeInMillis, this.duration, this.accessCount}
         );
         this.smallTimeFrame.setAccessCount(0);
      }
   }
}
