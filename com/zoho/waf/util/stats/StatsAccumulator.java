package com.zoho.waf.util.stats;

import com.github.benmanes.caffeine.cache.LoadingCache;
import com.zoho.waf.util.cache.CacheManager;
import java.util.concurrent.ConcurrentMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class StatsAccumulator {
   public static final Logger LOGGER = Logger.getLogger(StatsAccumulator.class.getName());
   private final Measurement measurement;
   private final LoadingCache<StatsKeyBase, IntWrapper[]> statsCache;
   private StatAccumulatorMetric statsMetric;

   StatsAccumulator(Measurement measurement, boolean atomic, Level statsLogLevel) {
      this.measurement = measurement;
      this.statsMetric = new StatAccumulatorMetric(this.measurement.getName(), statsLogLevel);
      this.statsCache = CacheManager.createCacheWithSoftvalues(
         "stats-accumulator",
         this.statsMetric,
         k -> {
            return k.startTimestamp + k.getMeasurement().getWindowDuration().toMillis() > System.currentTimeMillis()
               ? IntWrapper.getWrapper(atomic, this.measurement.getFields().size())
               : null;
         },
         "measurement",
         this.measurement.getName()
      );
   }

   public void accumulate(StatsKeyBase key) {
      if (key.getMeasurement() == this.measurement) {
         for (IntWrapper intWrapper : (IntWrapper[])this.statsCache.get(key)) {
            intWrapper.add(1);
         }
      }
   }

   public void accumulate(StatsKeyBase key, int... count) {
      if (key.getMeasurement() == this.measurement) {
         IntWrapper[] intWrappers = (IntWrapper[])this.statsCache.get(key);
         if (intWrappers != null) {
            for (int idx = 0; idx < intWrappers.length; idx++) {
               intWrappers[idx].add(count[idx]);
            }
         }
      }
   }

   public Measurement getMeasurement() {
      return this.measurement;
   }

   public ConcurrentMap<StatsKeyBase, IntWrapper[]> getAsMap() {
      return this.statsCache.asMap();
   }

   public StatAccumulatorMetric getStatsMetric() {
      return this.statsMetric;
   }
}
