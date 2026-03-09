package com.zoho.waf.util.metrics;

import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.Timer.Builder;

public enum WAFMetrics {
   WAFAGENT_NOTIFICATION_HANDLER(new String[]{"agent_notification", "wafagent_notification_handler"}),
   WAFAGENT_NOTIFICATION(new String[]{"agent_notification", "wafagent_notifier"});

   private Timer timer;

   private WAFMetrics(String[] tags) {
      this(tags, null, false);
   }

   private WAFMetrics(String[] tags, double[] percentiles, boolean isHistogramRequired) {
      Builder timer = Timer.builder("WAF.Metrics").tags(tags);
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
   private static WAFMetrics[] $values() {
      return new WAFMetrics[]{WAFAGENT_NOTIFICATION_HANDLER, WAFAGENT_NOTIFICATION};
   }
}
