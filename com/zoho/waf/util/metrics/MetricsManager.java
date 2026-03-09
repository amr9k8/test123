package com.zoho.waf.util.metrics;

import com.zoho.waf.util.NetworkUtil;
import com.zoho.waf.util.StringUtil;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tag;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.Counter.Builder;
import io.micrometer.core.instrument.Timer.Sample;
import io.micrometer.core.instrument.binder.jvm.ClassLoaderMetrics;
import io.micrometer.core.instrument.binder.jvm.ExecutorServiceMetrics;
import io.micrometer.core.instrument.binder.jvm.JvmGcMetrics;
import io.micrometer.core.instrument.binder.jvm.JvmInfoMetrics;
import io.micrometer.core.instrument.binder.jvm.JvmMemoryMetrics;
import io.micrometer.core.instrument.binder.jvm.JvmThreadMetrics;
import io.micrometer.core.instrument.binder.system.ProcessorMetrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.concurrent.ExecutorService;
import java.util.logging.Logger;
import java.util.stream.Stream;
import org.json.JSONArray;

public class MetricsManager {
   private static final MeterRegistry METER_REGISTRY = getMetricsRegistry();
   public static final Logger LOGGER = Logger.getLogger(MetricsManager.class.getName());

   public static void init() {
   }

   private static MeterRegistry getMetricsRegistry() {
      LOGGER.info("using SimpleMeterRegistry");
      return new SimpleMeterRegistry();
   }

   private static void builtInMetricsBinders() {
      new ClassLoaderMetrics().bindTo(METER_REGISTRY);
      new JvmMemoryMetrics().bindTo(METER_REGISTRY);
      new JvmGcMetrics().bindTo(METER_REGISTRY);
      new ProcessorMetrics().bindTo(METER_REGISTRY);
      new JvmThreadMetrics().bindTo(METER_REGISTRY);
      new JvmInfoMetrics().bindTo(METER_REGISTRY);
   }

   public static Sample getTimerSample() {
      return Timer.start(METER_REGISTRY);
   }

   public static DeltaCounter getCounter(Builder builder) {
      Counter counter = builder.register(METER_REGISTRY);
      return new DeltaCounter(counter.getId(), counter);
   }

   public static Gauge getGauge(io.micrometer.core.instrument.Gauge.Builder builder) {
      return builder.register(METER_REGISTRY);
   }

   public static Timer getTimer(io.micrometer.core.instrument.Timer.Builder builder) {
      return builder.register(METER_REGISTRY);
   }

   public static void monitor(ExecutorService service, String threadPoolName) {
      ExecutorServiceMetrics.monitor(METER_REGISTRY, service, threadPoolName, new Tag[0]);
   }

   public static JSONArray getMeters(
      String nameFilter, MetricsManager.FilterType nameFilterType, String tagFilterKey, String tagFilterValue, MetricsManager.FilterType tagFilterValueType
   ) {
      Stream<Meter> meterStream = METER_REGISTRY.getMeters().stream();
      if (StringUtil.isEmpty(nameFilter) && StringUtil.isEmpty(tagFilterKey)) {
         return getMeters();
      } else {
         if (StringUtil.isNotEmpty(nameFilter)) {
            meterStream = MetricsManager.FilterType.filter(nameFilterType, meterStream, nameFilter);
         }

         if (StringUtil.isNotEmpty(tagFilterKey) && StringUtil.isNotEmpty(tagFilterValue)) {
            meterStream = meterStream.filter(meter -> {
               String tagValue = meter.getId().getTag(tagFilterKey);
               return tagValue != null && MetricsManager.FilterType.matches(tagFilterValueType, tagValue, tagFilterValue);
            });
         }

         return getMeters(meterStream);
      }
   }

   public static JSONArray getMeters() {
      return getMeters(METER_REGISTRY.getMeters().stream());
   }

   private static JSONArray getMeters(Stream<Meter> meters) {
      JSONArray meterArray = new JSONArray();
      meters.forEach(meter -> {
         meterArray.put(MetricsUtil.serialize(meter));
      });
      return meterArray;
   }

   static {
      METER_REGISTRY.config().commonTags(new String[]{"ip", NetworkUtil.APP_SERVER_IP});
      builtInMetricsBinders();
   }

   public static enum FilterType {
      STARTS_WITH,
      CONTAINS,
      EQUALS,
      NOT_CONTAINS;

      public static Stream<Meter> filter(MetricsManager.FilterType filterType, Stream<Meter> stream, String value) {
         return stream.filter(meter -> {
            return matches(filterType, meter.getId().getName(), value);
         });
      }

      public static boolean matches(MetricsManager.FilterType filterType, String input, String value) {
         switch (filterType) {
            case EQUALS:
               return input.equals(value);
            case CONTAINS:
               return input.contains(value);
            case STARTS_WITH:
               return input.startsWith(value);
            case NOT_CONTAINS:
               return !input.contains(value);
            default:
               throw new IllegalStateException();
         }
      }

      // $VF: synthetic method
      private static MetricsManager.FilterType[] $values() {
         return new MetricsManager.FilterType[]{STARTS_WITH, CONTAINS, EQUALS, NOT_CONTAINS};
      }
   }
}
