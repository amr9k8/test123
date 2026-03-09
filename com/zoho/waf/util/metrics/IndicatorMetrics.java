package com.zoho.waf.util.metrics;

import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.Timer.Builder;

public enum IndicatorMetrics {
   MYSQL_DB_SYNCER(new String[]{"syncer", "mysql_db_syncer"}),
   ADD_WHITELIST_DOMAIN(new String[]{"indicator", "add_whitelist_domain"}),
   UPDATE_WHITELIST_DOMAIN(new String[]{"indicator", "update_whitelist_domain"}),
   UPDATE_WHITELIST_DOMAIN_RANK(new String[]{"indicator", "update_whitelist_domain_rank"}),
   GET_WHITELIST_DOMAIN(new String[]{"indicator", "get_whitelist_domain"}),
   GET_WHITELIST_DOMAIN_SOURCE_MAPPING(new String[]{"indicator_mapping", "get_whitelist_domain_source_mapping"}),
   ADD_WHITELIST_DOMAIN_SOURCE_MAPPING(new String[]{"indicator_mapping", "add_whitelist_domain_source_mapping"}),
   UPDATE_WHITELIST_DOMAIN_SOURCE_MAPPING(new String[]{"indicator_mapping", "update_whitelist_domain_source_mapping"});

   private Timer timer;

   private IndicatorMetrics(String[] tags) {
      this(tags, null);
   }

   private IndicatorMetrics(String[] tags, double[] percentiles) {
      this(tags, percentiles, false);
   }

   private IndicatorMetrics(String[] tags, double[] percentiles, boolean isHistogramRequired) {
      Builder timer = Timer.builder("Indicator.Metrics").tags(tags);
      if (percentiles != null && percentiles.length > 0) {
         timer = timer.publishPercentiles(percentiles);
      }

      if (isHistogramRequired) {
         timer = timer.publishPercentileHistogram();
      }

      this.timer = MetricsManager.getTimer(timer);
   }

   public Timer getTimer() {
      return this.timer;
   }

   // $VF: synthetic method
   private static IndicatorMetrics[] $values() {
      return new IndicatorMetrics[]{
         MYSQL_DB_SYNCER,
         ADD_WHITELIST_DOMAIN,
         UPDATE_WHITELIST_DOMAIN,
         UPDATE_WHITELIST_DOMAIN_RANK,
         GET_WHITELIST_DOMAIN,
         GET_WHITELIST_DOMAIN_SOURCE_MAPPING,
         ADD_WHITELIST_DOMAIN_SOURCE_MAPPING,
         UPDATE_WHITELIST_DOMAIN_SOURCE_MAPPING
      };
   }
}
