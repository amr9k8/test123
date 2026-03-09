package com.adventnet.iam.security;

import com.zoho.security.cache.CacheConfiguration;
import com.zoho.security.cache.RedisCacheAPI;
import com.zoho.security.dos.TimeFrame;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.TimeUnit;

public class DbCacheFixedAccessInfo extends DbCacheAccessInfo {
   public static final LRUCacheMap<String, DbCacheFixedAccessInfo> ACCESSINFO_CACHE = new LRUCacheMap<>(1000000, 100000, 1, TimeUnit.HOURS);
   protected final FixedTimeFrame[] throttleTimeFrameArray = new FixedTimeFrame[this.throttlesRule.getThrottleRuleMap().size()];
   protected final int weight = 12 + 32 * this.throttleTimeFrameArray.length;
   protected int redisCountFactor = 10;
   protected int redisTimeFactor = 10;
   protected long redisCountLimit = -1L;
   protected long redisTimeIntervalInMillis = -1L;
   protected int initialThresholdPercent = 50;
   protected int secondaryThresholdPercent = 80;
   protected long expireUnixTimeInMillis = -1L;
   protected List<String> throttleUniquekeyList = null;
   protected String key;

   DbCacheFixedAccessInfo(String throttlesKey, ThrottlesRule throttlesRule, CacheConfiguration cacheConfiguration) {
      super(throttlesKey, throttlesRule, cacheConfiguration);
      this.throttleUniquekeyList = this.constrcutAndGetKeys();
      this.key = throttlesRule.getKey();
   }

   @Override
   public synchronized AccessInfoLock tryLock(long currentAccessTimeInMillis, int throttleCreditScore) {
      this.throttleCreditScore = throttleCreditScore;
      if (this.isLocked()) {
         if (!this.isLockReleasedNow(currentAccessTimeInMillis)) {
            return this.lock;
         }

         this.unLock();
      }

      AccessInfoLock lock = this.lockAccessWhenViolatesThreshold(currentAccessTimeInMillis);
      this.lock = lock;
      this.setAccessInfoExpireTime(currentAccessTimeInMillis);
      return lock;
   }

   @Override
   public void unLock() {
      this.lock = null;
   }

   @Override
   protected Map<String, String> fetchInfoFromRedis(long currentAccessTimeInMillis, boolean validateAndLock) {
      return null;
   }

   @Override
   public int getAccessCount(long throttleDuration) {
      AccessInfoLock lock = this.getLock();
      if (lock == null) {
         Calendar currentCalendar = Calendar.getInstance();
         currentCalendar.setTimeInMillis(System.currentTimeMillis());
         String throttleRedisKey = this.getThrottleRedisKey(throttleDuration, currentCalendar, this.constructThrottleUniqueKey(throttleDuration));
         String accessCountData = RedisCacheAPI.getData(throttleRedisKey, this.cacheConfiguration);
         if (SecurityUtil.isValid(accessCountData)) {
            return Integer.valueOf(accessCountData);
         }
      }

      return 0;
   }

   @Override
   public AccessInfoLock getLock() {
      return this.lock;
   }

   private List<String> constrcutAndGetKeys() {
      List<String> keys = new ArrayList<>();

      for (ThrottleRule throttleRule : this.throttlesRule.getThrottleRuleMap().values()) {
         keys.add(this.constructThrottleUniqueKey(throttleRule));
      }

      return keys;
   }

   @Override
   protected void setLockInfo(Map<String, String> info, boolean isLockedNow) {
   }

   @Override
   protected boolean isLockPeriodExpired(long currentAccessTimeInMillis, AccessInfoLock lock) {
      return !((FixedWindowAccessInfoLock)lock).getViolatedTimeFrame().isTimeInRange(currentAccessTimeInMillis);
   }

   protected boolean isLockReleasedNow(long currentAccessTimeInMillis) {
      return this.isLockPeriodExpired(currentAccessTimeInMillis, this.lock);
   }

   @Override
   protected boolean isLocked() {
      return this.lock != null;
   }

   private AccessInfoLock lock(ThrottleRule violatedThrottle, long violatedTimeInMillis, TimeFrame violatedTimeFrame) {
      return new FixedWindowAccessInfoLock(this.throttlesRule, violatedThrottle, violatedTimeInMillis, violatedTimeFrame);
   }

   protected AccessInfoLock lockAccessWhenViolatesThreshold(long currentAccessTimeInMillis) {
      AccessInfoLock lock = null;
      Calendar currentCalendar = Calendar.getInstance();
      currentCalendar.setTimeInMillis(currentAccessTimeInMillis);
      int throttleRuleIndex = -1;

      for (ThrottleRule throttleRule : this.throttlesRule.getThrottleRuleMap().values()) {
         String throttleUniqueKey = this.throttleUniquekeyList.get(++throttleRuleIndex);
         FixedTimeFrame throttleTimeFrame = this.getTimeFrame(throttleRule, throttleUniqueKey, throttleRuleIndex, currentCalendar);
         if (!this.isLocked()) {
            throttleTimeFrame.increment(currentAccessTimeInMillis, this.throttleCreditScore);
            if (throttleTimeFrame.getAccessCount() > throttleRule.getThreshold()) {
               lock = this.lock(
                  throttleRule,
                  currentAccessTimeInMillis,
                  new TimeFrame(throttleTimeFrame.getStartTime(), throttleTimeFrame.getEndTime(), throttleTimeFrame.getAccessCount())
               );
            }
         }

         this.throttleDurationVsAccessCount.put(throttleRule.getDuration(), throttleTimeFrame.getAccessCount());
      }

      return lock;
   }

   private FixedTimeFrame getTimeFrame(ThrottleRule throttleRule, String throttleUniqueKey, int throttleRuleIndex, Calendar currentCalendar) {
      FixedTimeFrame throttleTimeFrame = this.throttleTimeFrameArray[throttleRuleIndex];
      if (throttleTimeFrame == null || !throttleTimeFrame.isTimeInRange(currentCalendar.getTimeInMillis())) {
         this.throttleTimeFrameArray[throttleRuleIndex] = throttleTimeFrame = this.createTimeFrame(throttleRule, currentCalendar, throttleUniqueKey);
      }

      return throttleTimeFrame;
   }

   private String getThrottleRedisKey(long duration, Calendar currentCalendar, String throttleUniqueKey) {
      long currentAccessTimeInMillis = currentCalendar.getTimeInMillis();
      long windowStartTimeInMillis = currentAccessTimeInMillis - currentAccessTimeInMillis % duration;
      return throttleUniqueKey + "_" + windowStartTimeInMillis;
   }

   protected FixedTimeFrame createTimeFrame(ThrottleRule throttleRule, Calendar currentCalendar, String throttleUniqueKey) {
      long currentAccessTimeInMillis = currentCalendar.getTimeInMillis();
      long windowStartTimeInMillis = currentAccessTimeInMillis - currentAccessTimeInMillis % throttleRule.getDuration();
      if (this.redisTimeIntervalInMillis == -1L) {
         this.redisTimeIntervalInMillis = throttleRule.getDuration() / this.redisTimeFactor;
      }

      if (this.redisCountLimit == -1L) {
         this.redisCountLimit = throttleRule.getThreshold() / this.redisCountFactor;
      }

      String redisThrottleKey = throttleUniqueKey + "_" + windowStartTimeInMillis;
      FixedTimeFrame timeFrame = new FixedTimeFrame(
         windowStartTimeInMillis,
         windowStartTimeInMillis + throttleRule.getDuration(),
         throttleRule,
         this.initialThresholdPercent,
         this.secondaryThresholdPercent,
         this.redisCountLimit,
         this.redisTimeIntervalInMillis,
         redisThrottleKey,
         this.cacheConfiguration
      );
      timeFrame.setExpireTime(currentAccessTimeInMillis);
      return timeFrame;
   }

   protected void updateAccess(long currentAccessTimeInMillis) {
      int throttleTimeFrameIndex = 0;

      for (Entry<Long, Integer> entry : this.throttleDurationVsAccessCount.entrySet()) {
         int accessCount = this.throttleTimeFrameArray[throttleTimeFrameIndex++].incrementAndGetAccessCount(this.throttleCreditScore);
         this.throttleDurationVsAccessCount.put(entry.getKey(), accessCount);
      }
   }

   protected void setAccessInfoExpireTime(long currentAccessTimeInMillis) {
      for (int i = 0; i < this.throttlesRule.getThrottleRuleMap().size(); i++) {
         long expireTime = this.throttleTimeFrameArray[i].getEndTime();
         if (expireTime > this.expireUnixTimeInMillis) {
            this.expireUnixTimeInMillis = expireTime;
         }
      }
   }

   public boolean isExpired(long accessTimeInSec) {
      return this.expireUnixTimeInMillis != -1L && accessTimeInSec > this.expireUnixTimeInMillis;
   }

   public long getWeight() {
      return this.weight;
   }

   protected void setRedisTimeAndCountValues(long timeInterval, long countLimit, int timeFactor, int countFactor) {
      this.redisTimeIntervalInMillis = timeInterval;
      this.redisCountLimit = countLimit;
      this.redisTimeFactor = timeFactor;
      this.redisCountFactor = countFactor;
   }

   protected void setRedisUpdateThresholdPercent(int initialPercent, int secondaryPercent) {
      this.initialThresholdPercent = initialPercent;
      this.secondaryThresholdPercent = secondaryPercent;
   }
}
