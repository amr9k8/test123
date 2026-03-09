package com.zoho.waf.util.stats;

import com.github.benmanes.caffeine.cache.RemovalCause;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.cache.CacheMetric;
import java.util.logging.Level;
import java.util.logging.Logger;

public class StatAccumulatorMetric extends CacheMetric<StatsKeyBase, IntWrapper[]> {
   private static final Logger LOGGER = Logger.getLogger(StatAccumulatorMetric.class.getName());
   private Level logLevel = Level.INFO;
   private final String measurementName;
   private String removalCause = "DEFAULT";

   public StatAccumulatorMetric(String measurementName, Level logLevel) {
      this.setLogLevel(logLevel);
      this.measurementName = measurementName;
   }

   public int weigh(StatsKeyBase key, IntWrapper[] value) {
      return value[0].get();
   }

   public void onRemoval(StatsKeyBase key, IntWrapper[] value, RemovalCause cause) {
      super.onRemoval(key, value, cause);
      if (cause != RemovalCause.EXPLICIT) {
         this.generateStatsLossLog(cause.name());
      }
   }

   @Override
   public void recordLoadFailure(long loadTime) {
      super.recordLoadFailure(loadTime);
      this.generateStatsLossLog("LOAD_FAILURE");
   }

   public void setLogLevel(Level stasLogLevel) {
      this.logLevel = stasLogLevel != null ? stasLogLevel : Level.INFO;
   }

   public void generateStatsLossLog(String cause) {
      if (WAFCommonUtil.isValid(cause) && !cause.equals(this.removalCause)) {
         this.removalCause = cause;
         if (!cause.equals("DEFAULT")) {
            LOGGER.log(
               this.logLevel, "Agent Stats Accumlator Loss Metric :: Measurement Name: {0},Loss factor : {1}", new Object[]{this.measurementName, cause}
            );
         }
      }
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public void onRemoval(Object var1, Object var2, RemovalCause var3) {
      this.onRemoval((StatsKeyBase)var1, (IntWrapper[])var2, var3);
   }

   // $VF: synthetic method
   // $VF: bridge method
   public int weigh(Object var1, Object var2) {
      return this.weigh((StatsKeyBase)var1, (IntWrapper[])var2);
   }
}
