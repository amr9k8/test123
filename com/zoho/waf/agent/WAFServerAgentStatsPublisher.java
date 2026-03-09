package com.zoho.waf.agent;

import com.zoho.waf.agent.call.WAFAgentServerPostCall;
import com.zoho.waf.agent.call.error.WAFAgentServerCallErrorCode;
import com.zoho.waf.agent.call.error.WAFAgentServerCallException;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.agent.stats.WAFAgentStats;
import com.zoho.waf.util.constant.CommonConstant;
import com.zoho.waf.util.error.GeneralException;
import com.zoho.waf.util.stats.IntWrapper;
import com.zoho.waf.util.stats.Measurement;
import com.zoho.waf.util.stats.StatsAccumulator;
import com.zoho.waf.util.stats.StatsKeyBase;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONWriter;

public class WAFServerAgentStatsPublisher extends WAFAgentServerPostCall {
   private static final Logger LOGGER = Logger.getLogger(WAFServerAgentStatsPublisher.class.getName());
   private final WAFAgentStats agentStats;

   public WAFServerAgentStatsPublisher(WAFAgentProxy agentProxy, WAFAgentStats agentStats) {
      super(agentProxy, "/waf/agent/stats");
      this.agentStats = agentStats;
   }

   private void initHeaders() {
      this.addJsonRequestContentTypeHeader();
   }

   private void initParams() {
      this.addPortalIdToQueryParam();
      this.addAppIdToQueryParam();
      this.addQueryParam("agentIP", this.getAgentProxy().getWAFAgent().getIp());
   }

   @Override
   protected void writeBody(OutputStream os) throws IOException, GeneralException {
      OutputStreamWriter outputStreamWriter = new OutputStreamWriter(os, CommonConstant.STD_CHARSET);
      JSONWriter jsonWriter = new JSONWriter(outputStreamWriter);
      jsonWriter.array();

      for (StatsAccumulator statsAccumulator : this.agentStats.getStatsAccumulators()) {
         this.writeStatsAccumulator(jsonWriter, statsAccumulator);
      }

      jsonWriter.endArray();
      outputStreamWriter.flush();
   }

   private void writeStatsAccumulator(JSONWriter jsonWriter, StatsAccumulator statsAccumulator) throws IOException, GeneralException {
      ConcurrentMap<StatsKeyBase, IntWrapper[]> map = statsAccumulator.getAsMap();
      jsonWriter.object();
      Measurement measurement = statsAccumulator.getMeasurement();
      jsonWriter.key("MEASUREMENT").value(measurement.getMeasurementMetaData());
      jsonWriter.key("VALUE");
      int totalPublishedCount = this.writeStatsMeasurement(jsonWriter, map);
      if (totalPublishedCount > 0) {
         LOGGER.log(
            Level.FINE,
            "Agent Stats Publish Metric :: Measurement Name: {0}, Total Published Count: {1}",
            new Object[]{measurement.getName(), totalPublishedCount}
         );
      }

      jsonWriter.endObject();
   }

   private int writeStatsMeasurement(JSONWriter jsonWriter, ConcurrentMap<StatsKeyBase, IntWrapper[]> statsValue) throws IOException, WAFAgentServerCallException {
      int totalPublishedCount = 0;
      jsonWriter.array();
      Iterator<Entry<StatsKeyBase, IntWrapper[]>> iterator = statsValue.entrySet().iterator();

      try {
         while (iterator.hasNext()) {
            Entry<StatsKeyBase, IntWrapper[]> entry = iterator.next();
            StatsKeyBase key = entry.getKey();
            if (key.startTimestamp + key.getMeasurement().getWindowDuration().toMillis() <= System.currentTimeMillis()) {
               jsonWriter.object();
               jsonWriter.key("KEY").value(key.toJson());
               List<Integer> value = this.getValue(entry.getValue());
               jsonWriter.key("STATS").value(new JSONArray(value));
               jsonWriter.endObject();
               iterator.remove();
               totalPublishedCount += value.get(0);
            }
         }
      } catch (IllegalArgumentException | IllegalAccessException | JSONException var8) {
         LOGGER.log(Level.SEVERE, "Exeption occured when writing agent stats in agent server call");
         throw new WAFAgentServerCallException(WAFAgentServerCallErrorCode.BODY_PARAM_INIT_FAILED, var8);
      }

      jsonWriter.endArray();
      return totalPublishedCount;
   }

   private List<Integer> getValue(IntWrapper[] valueWrappers) {
      List<Integer> value = new ArrayList<>(valueWrappers.length);

      for (int i = 0; i < valueWrappers.length; i++) {
         value.add(i, valueWrappers[i].get());
      }

      return value;
   }

   public void send() throws IOException, WAFAgentServerCallException, WAFAgentException {
      this.initHeaders();
      this.initParams();
      this.doCall();
   }
}
