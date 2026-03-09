package com.adventnet.iam.security;

import com.zoho.security.cache.CacheConstants;
import com.zoho.waf.util.metrics.MetricsManager;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.Timer.Builder;
import java.time.Duration;

public enum DbCacheTimerMetrics {
   DB_CACHE_FIXED_TIMER(
      CacheConstants.PoolNames.FIXED,
      "fixed.window.increment.timer",
      new String[]{"window", "fixed", "operation", "increment", "lua", "false"},
      new double[]{0.5, 0.8, 0.9, 0.95, 0.99}
   ),
   DB_CACHE_SLIDING_TIMER(
      CacheConstants.PoolNames.SLIDING,
      "sliding.window.increment.timer",
      new String[]{"window", "sliding", "operation", "increment", "lua", "true"},
      new double[]{0.5, 0.8, 0.9, 0.95, 0.99}
   ),
   DB_CACHE_ROLLING_TIMER(
      CacheConstants.PoolNames.ROLLING,
      "rolling.window.increment.timer",
      new String[]{"window", "rolling", "operation", "increment", "lua", "true"},
      new double[]{0.5, 0.8, 0.9, 0.95, 0.99}
   ),
   DB_CACHE_LIVE_ENTRY_TIMER(
      CacheConstants.PoolNames.LIVE,
      "live.window.increment.timer",
      new String[]{"window", "live", "operation", "increment", "lua", "true"},
      new double[]{0.5, 0.8, 0.9, 0.95, 0.99}
   ),
   DB_CACHE_LIVE_EXIT_TIMER(
      CacheConstants.PoolNames.LIVE,
      "live.window.decrement.timer",
      new String[]{"window", "live", "operation", "decrement", "lua", "true"},
      new double[]{0.5, 0.8, 0.9, 0.95, 0.99}
   );

   private final CacheConstants.PoolNames poolName;
   private final Timer timer;

   private DbCacheTimerMetrics(CacheConstants.PoolNames poolName, String name, String[] tags, double[] percentiles) {
      this.poolName = poolName;
      Builder timer = Timer.builder(name).tags(tags);
      timer.distributionStatisticExpiry(Duration.ofMinutes(10L));
      timer.distributionStatisticBufferLength(1);
      if (percentiles != null && percentiles.length > 0) {
         timer = timer.publishPercentiles(percentiles);
      }

      this.timer = MetricsManager.getTimer(timer);
   }

   public CacheConstants.PoolNames getPoolName() {
      return this.poolName;
   }

   public Timer getTimer() {
      return this.timer;
   }
}
