package com.zoho.waf.util;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadPoolExecutor;
import org.json.JSONArray;
import org.json.JSONObject;

public class AppThreadPoolStats {
   private static final Map<String, ThreadPoolExecutor> POOL_NAME_VS_EXECUTORS = new HashMap<>();

   public static void addExecutor(String poolName, ThreadPoolExecutor exe) {
      POOL_NAME_VS_EXECUTORS.put(poolName, exe);
   }

   public static Map<String, ThreadPoolExecutor> getPoolNameVsExecutors() {
      return Collections.unmodifiableMap(POOL_NAME_VS_EXECUTORS);
   }

   public static JSONArray getStats() {
      JSONArray containerJson = new JSONArray();

      for (Entry<String, ThreadPoolExecutor> e : POOL_NAME_VS_EXECUTORS.entrySet()) {
         ThreadPoolExecutor executor = e.getValue();
         JSONObject json = new JSONObject();
         json.put("NAME", e.getKey());
         json.put("CORE_SIZE", executor.getCorePoolSize());
         json.put("ACTIVE_POOL_SIZE", executor.getActiveCount());
         json.put("CURRENT_POOL_SIZE", executor.getPoolSize());
         json.put("LARGEST_POOL_SIZE", executor.getLargestPoolSize());
         json.put("MAX_POOL_SIZE", executor.getMaximumPoolSize());
         json.put("CURRENT_QUEUE_SIZE", executor.getQueue().size());
         json.put("REMAINING_QUEUE_SIZE", executor.getQueue().remainingCapacity());
         json.put("IS_SCHEDULED_THREADPOOL_EXECUTOR", executor instanceof ScheduledThreadPoolExecutor);
         containerJson.put(json);
      }

      return containerJson;
   }
}
