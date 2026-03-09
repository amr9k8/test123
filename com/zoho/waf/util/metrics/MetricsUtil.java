package com.zoho.waf.util.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.FunctionCounter;
import io.micrometer.core.instrument.FunctionTimer;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.LongTaskTimer;
import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.Meter.Id;
import io.micrometer.core.instrument.distribution.CountAtBucket;
import io.micrometer.core.instrument.distribution.HistogramSnapshot;
import io.micrometer.core.instrument.distribution.ValueAtPercentile;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONObject;

public class MetricsUtil {
   private static JSONObject addId(JSONObject json, Id id, String type) {
      JSONObject finalJson = json == null ? new JSONObject() : json;
      finalJson.put("NAME", id.getName());
      if (!id.getTags().isEmpty()) {
         JSONObject tagJSON = new JSONObject();
         finalJson.put("TAGS", tagJSON);
         id.getTags().forEach(tag -> {
            tagJSON.put(tag.getKey(), tag.getValue());
         });
      }

      finalJson.put("TYPE", id.getType().name());
      finalJson.put("_TYPE", type);
      return finalJson;
   }

   public static JSONObject serialize(JSONObject json, Counter meter) {
      json = addId(json, meter.getId(), "Counter");
      json.put("COUNT", meter.count());
      return json;
   }

   public static JSONObject serialize(JSONObject json, FunctionCounter meter) {
      json = addId(json, meter.getId(), "FunctionCounter");
      json.put("COUNT", meter.count());
      return json;
   }

   public static JSONObject serialize(JSONObject json, Gauge meter) {
      json = addId(json, meter.getId(), "Gauge");
      json.put("VALUE", meter.value());
      return json;
   }

   private static void serialize(JSONObject json, HistogramSnapshot histogramSnapshot, TimeUnit timeUnit) {
      if (timeUnit == null) {
         json.put("TOTAL", histogramSnapshot.total());
         json.put("MAX", histogramSnapshot.max());
         json.put("MEAN", histogramSnapshot.mean());
      } else {
         json.put("TOTAL_TIME", histogramSnapshot.total(timeUnit));
         json.put("MAX_TIME", histogramSnapshot.max(timeUnit));
         json.put("MEAN_TIME", histogramSnapshot.mean(timeUnit));
      }

      json.put("COUNT", histogramSnapshot.count());
      JSONArray countAt = new JSONArray();

      for (CountAtBucket countAtBucket : histogramSnapshot.histogramCounts()) {
         JSONObject bucket = new JSONObject();
         countAt.put(bucket);
         bucket.put("BUCKET", countAtBucket.bucket());
         bucket.put("COUNT", countAtBucket.count());
      }

      if (countAt.length() != 0) {
         json.put("COUNT_AT_BUCKET", countAt);
      }

      countAt = new JSONArray();

      for (ValueAtPercentile valueAtPercentile : histogramSnapshot.percentileValues()) {
         JSONObject bucket = new JSONObject();
         countAt.put(bucket);
         bucket.put("PERCENTILE", valueAtPercentile.percentile());
         bucket.put("VALUE", valueAtPercentile.value());
      }

      if (countAt.length() != 0) {
         json.put("VALUE_AT_PERCENTILE", countAt);
      }
   }

   public static JSONObject serialize(JSONObject json, Timer meter) {
      json = addId(json, meter.getId(), "Timer");
      json.put("TIME_UNIT", meter.baseTimeUnit());
      serialize(json, meter.takeSnapshot(), meter.baseTimeUnit());
      return json;
   }

   public static JSONObject serialize(JSONObject json, LongTaskTimer meter) {
      json = addId(json, meter.getId(), "LongTaskTimer");
      json.put("TIME_UNIT", meter.baseTimeUnit());
      serialize(json, meter.takeSnapshot(), meter.baseTimeUnit());
      return json;
   }

   public static JSONObject serialize(JSONObject json, FunctionTimer meter) {
      json = addId(json, meter.getId(), "FunctionTimer");
      json.put("TIME_UNIT", meter.baseTimeUnit());
      json.put("COUNT", meter.count());
      json.put("TOTAL_TIME", meter.totalTime(meter.baseTimeUnit()));
      json.put("MEAN_TIME", meter.mean(meter.baseTimeUnit()));
      return json;
   }

   public static JSONObject serialize(JSONObject json, DistributionSummary meter) {
      json = addId(json, meter.getId(), "DistributionSummary");
      json.put("TOTAL", meter.totalAmount());
      json.put("MEAN", meter.mean());
      json.put("MAX", meter.max());
      serialize(json, meter.takeSnapshot(), null);
      return json;
   }

   public static JSONObject serialize(Meter meter) {
      if (meter instanceof Counter) {
         return serialize(null, (Counter)meter);
      } else if (meter instanceof Gauge) {
         return serialize(null, (Gauge)meter);
      } else if (meter instanceof Timer) {
         return serialize(null, (Timer)meter);
      } else if (meter instanceof LongTaskTimer) {
         return serialize(null, (LongTaskTimer)meter);
      } else if (meter instanceof FunctionCounter) {
         return serialize(null, (FunctionCounter)meter);
      } else if (meter instanceof FunctionTimer) {
         return serialize(null, (FunctionTimer)meter);
      } else if (meter instanceof DistributionSummary) {
         return serialize(null, (DistributionSummary)meter);
      } else {
         throw new IllegalArgumentException("Unsupported Meter type!");
      }
   }
}
