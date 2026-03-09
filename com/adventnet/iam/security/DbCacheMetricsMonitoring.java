package com.adventnet.iam.security;

import com.zoho.security.cache.CacheConfiguration;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.distribution.ValueAtPercentile;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DbCacheMetricsMonitoring implements Runnable {
   private static final Logger LOGGER = Logger.getLogger(DbCacheMetricsMonitoring.class.getName());
   private ScheduledFuture<?> handle;
   private long scheduleTime;
   private boolean enable;
   private SecurityFilterProperties securityFilterProperties;

   public DbCacheMetricsMonitoring(boolean enable, long scheduleTime, SecurityFilterProperties securityFilterProperties) {
      this.setEnable(enable);
      this.scheduleTime = scheduleTime;
      this.securityFilterProperties = securityFilterProperties;
   }

   void init() {
      this.handle = SecurityUtil.getWafScheduler().scheduleAtFixedRate(this, 0L, this.getScheduleTime(), TimeUnit.MILLISECONDS);
   }

   void reInit() {
      this.handle.cancel(false);
      this.init();
   }

   @Override
   public void run() {
      for (DbCacheTimerMetrics metrics : DbCacheTimerMetrics.values()) {
         List<CacheConfiguration> cacheConfigurationList = this.securityFilterProperties.getCacheConfigurationList(metrics.getPoolName().name());
         if (cacheConfigurationList != null) {
            Timer timer = metrics.getTimer();
            double max = timer.max(TimeUnit.MILLISECONDS);
            double avg = timer.mean(TimeUnit.MILLISECONDS);
            long count = timer.count();
            double sum = timer.totalTime(TimeUnit.MILLISECONDS);
            double min = timer.takeSnapshot().percentileValues()[0].value(TimeUnit.MILLISECONDS);
            if (min != 0.0 || max != 0.0) {
               StringBuilder sb = new StringBuilder();

               for (ValueAtPercentile valueAtPercentile : timer.takeSnapshot().percentileValues()) {
                  double valueMillis = valueAtPercentile.value(TimeUnit.MILLISECONDS);
                  sb.append(String.format("p%.0f: %f ms, ", valueAtPercentile.percentile() * 100.0, valueMillis));
               }

               LOGGER.log(
                  Level.SEVERE,
                  "Redis cache update Metrics: {0} - Min: {1} ms, Max: {2} ms, Percentiles:{3}Avg: {4} ms, Sum: {5} ms, Count: {6}",
                  new Object[]{timer.getId().getName(), min, max, sb.toString(), avg, sum, count}
               );
            }
         }
      }
   }

   public long getScheduleTime() {
      return this.scheduleTime;
   }

   public void setScheduleTime(long time) {
      this.scheduleTime = time;
   }

   public boolean isEnable() {
      return this.enable;
   }

   public void setEnable(boolean enable) {
      this.enable = enable;
   }
}
