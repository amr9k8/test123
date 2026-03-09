package com.zoho.waf.agent.stats;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import com.zoho.waf.util.ConverterUtil;
import com.zoho.waf.util.stats.Measurement;
import com.zoho.waf.util.stats.StatsKeyBase;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

public enum AgentStatMeasurement implements Measurement {
   HTTP_API("HTTP_API", Duration.ofMinutes(5L), HttpAPIAccessStat.class, ImmutableList.of("count", "time_taken", "file_count")),
   HTTP_API_ATTACK("HttpAPIAttack", Duration.ofMinutes(5L), HttpAPIAttackStat.class, ImmutableList.of("count"));

   public final String measurementName;
   public final List<String> fields;
   public final Duration windowDuration;
   public final Class<? extends StatsKeyBase> clazz;
   private Set<String> allFields;

   private AgentStatMeasurement(String measurementName, Duration windowDuration, Class<? extends StatsKeyBase> clazz, List<String> fields) {
      this.measurementName = measurementName;
      this.windowDuration = windowDuration;
      this.clazz = clazz;
      this.fields = fields;
      this.allFields = this.getAllFields();
   }

   @Override
   public String getName() {
      return this.measurementName;
   }

   @Override
   public Duration getWindowDuration() {
      return this.windowDuration;
   }

   @Override
   public List<String> getFields() {
      return this.fields;
   }

   private ImmutableSet<String> getAllFields() {
      Set<String> fields = new HashSet<>();

      for (Field field : this.clazz.getDeclaredFields()) {
         if (!Modifier.isStatic(field.getModifiers()) && Modifier.isPublic(field.getModifiers()) && !field.getName().equals("startTimestamp")) {
            fields.add((String)ConverterUtil.LOWER_CAMEL_TO_LOWER_UNDERSCORE.convert(field.getName()));
         }
      }

      return ImmutableSet.copyOf(fields);
   }

   public boolean isValidField(String field) {
      return this.allFields.contains(field);
   }

   @Override
   public JSONObject getMeasurementMetaData() {
      JSONObject measurement = new JSONObject();
      measurement.put("FIELD", new JSONArray(this.getFields()));
      measurement.put("TAG", new JSONArray(this.getAllFields()));
      measurement.put("NAME", this.measurementName);
      measurement.put("CLAZZ", this.clazz.getName());
      measurement.put("WINDOW_DURATION", this.windowDuration.toMillis());
      return measurement;
   }

   // $VF: synthetic method
   private static AgentStatMeasurement[] $values() {
      return new AgentStatMeasurement[]{HTTP_API, HTTP_API_ATTACK};
   }
}
