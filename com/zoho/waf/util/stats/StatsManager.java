package com.zoho.waf.util.stats;

import java.util.logging.Level;

public class StatsManager {
   public static StatsAccumulator newAccumulator(Measurement measurement, Level logLevel) {
      return new StatsAccumulator(measurement, true, logLevel);
   }
}
