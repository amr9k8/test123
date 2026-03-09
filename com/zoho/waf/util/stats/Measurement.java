package com.zoho.waf.util.stats;

import java.time.Duration;
import java.util.List;
import org.json.JSONObject;

public interface Measurement {
   String COUNT = "count";

   String getName();

   Duration getWindowDuration();

   List<String> getFields();

   JSONObject getMeasurementMetaData();
}
