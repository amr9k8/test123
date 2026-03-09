package com.zoho.waf.agent.stats;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.api.http.HttpAPIAccess;
import com.zoho.waf.util.stats.StatAccumulatorMetric;
import com.zoho.waf.util.stats.StatsAccumulator;
import com.zoho.waf.util.stats.StatsManager;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WAFAgentStats {
   private static final Logger LOGGER = Logger.getLogger(WAFAgentStats.class.getName());
   public static final String LOAD_FAILURE = "LOAD_FAILURE";
   public static final String DEFAULT = "DEFAULT";
   private final Map<AgentStatMeasurement, StatsAccumulator> stats = new EnumMap<>(AgentStatMeasurement.class);
   private final WAFAgentProxy agentProxy;

   public WAFAgentStats(WAFAgentProxy agentProxy) {
      this.agentProxy = agentProxy;
      this.init();
   }

   private void init() {
      for (AgentStatMeasurement measurement : AgentStatMeasurement.values()) {
         StatsAccumulator statsAccumulator = StatsManager.newAccumulator(measurement, this.agentProxy.getStatsLogLevel());
         this.stats.put(measurement, statsAccumulator);
      }
   }

   public boolean hasStats() {
      for (StatsAccumulator statsAccumulator : this.stats.values()) {
         if (!statsAccumulator.getAsMap().isEmpty()) {
            return true;
         }
      }

      return false;
   }

   public Collection<StatsAccumulator> getStatsAccumulators() {
      return this.stats.values();
   }

   public void updateLogLevel() {
      for (StatsAccumulator statsAccumulator : this.stats.values()) {
         statsAccumulator.getStatsMetric().setLogLevel(this.agentProxy.getStatsLogLevel());
      }
   }

   public void logMetric() {
      for (StatsAccumulator statsAccumulator : this.stats.values()) {
         StatAccumulatorMetric metric = statsAccumulator.getStatsMetric();
         LOGGER.log(
            Level.FINE,
            "Agent Stats Accumlator Metric :: Measurement Name: {0}, Total Cache Hit Count: {1}, Total Load Failure Count: {2}, Total Server uploaded Count: {3}, Total stats drop count(excluding garbage collection and server uploaded case): {4},  Total Garbage collected entries: {5}, Current entries managed by stats(in memory): {6},",
            new Object[]{
               statsAccumulator.getMeasurement().getName(),
               metric.getCacheHitCount(),
               metric.getlLoadFailureCount(),
               metric.getServerUploadedCount(),
               metric.getStatsLossCount(),
               metric.getGarbageCollectedCount(),
               metric.getInMemoryEntryCount()
            }
         );
         metric.generateStatsLossLog("DEFAULT");
      }
   }

   public void addAPIAccess(HttpAPIAccess httpAPIAccess) {
      HttpAPIAccessStat httpAPIAccessStat = new HttpAPIAccessStat(httpAPIAccess, !this.agentProxy.isAPIAccessStatsEnabled());
      Long timeTaken = httpAPIAccess.getTimeTaken();
      int fileCount = 0;
      if (httpAPIAccess.getFileUploads() != null) {
         fileCount = httpAPIAccess.getFileUploads().size();
      }

      this.stats.get(AgentStatMeasurement.HTTP_API).accumulate(httpAPIAccessStat, 1, timeTaken.intValue(), fileCount);
   }

   public void addHttpAPIAttackStat(HttpAPIAttackStat httpAPIAttackStat) {
      this.stats.get(AgentStatMeasurement.HTTP_API_ATTACK).accumulate(httpAPIAttackStat, 1);
   }
}
