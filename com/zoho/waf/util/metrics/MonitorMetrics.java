package com.zoho.waf.util.metrics;

import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.Timer.Builder;

public enum MonitorMetrics {
   ENTRY_VALIDATOR(new String[]{"monitor", "entry_validator"}),
   GEO_IP_PRASER_SUCCESS(new String[]{"monitor", "geo_ip_parser", "status", "success"}),
   GEO_IP_PRASER_FAILURE(new String[]{"monitor", "geo_ip_parser", "status", "failure"}),
   USERAGENT_PRASER_SUCCESS(new String[]{"monitor", "useragent_parser", "status", "success"}),
   USERAGENT_PRASER_FAILURE(new String[]{"monitor", "useragent_parser", "status", "failure"});

   private Timer timer;

   private MonitorMetrics(String[] tags) {
      this(tags, null);
   }

   private MonitorMetrics(String[] tags, double[] percentiles) {
      this(tags, percentiles, false);
   }

   private MonitorMetrics(String[] tags, double[] percentiles, boolean isHistogramRequired) {
      Builder timer = Timer.builder("Monitor.Metrics").tags(tags);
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
   private static MonitorMetrics[] $values() {
      return new MonitorMetrics[]{ENTRY_VALIDATOR, GEO_IP_PRASER_SUCCESS, GEO_IP_PRASER_FAILURE, USERAGENT_PRASER_SUCCESS, USERAGENT_PRASER_FAILURE};
   }
}
