package com.adventnet.ds;

import com.zoho.cp.Metrics;
import com.zoho.cp.TraceInfo;
import com.zoho.cp.ConnectionPool.ConnectionPoolStats;
import java.util.Arrays;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class DSUtil {
   static DataSourcePlugIn dsPlugIn = null;
   private static final Logger LOGGER = Logger.getLogger(DSUtil.class.getName());
   private static final Logger CONNECTION_DUMP_LOGGER = Logger.getLogger("ConnectionDump");

   public static boolean setDSPlugIn(DataSourcePlugIn newDsPlugIn) {
      if (dsPlugIn == null) {
         dsPlugIn = newDsPlugIn;
         return true;
      } else {
         LOGGER.log(Level.SEVERE, "Modifying DataSourcePlugIn is not allowed");
         return false;
      }
   }

   public static String getDataSourcePlugInImplClass() throws Exception {
      return dsPlugIn != null ? dsPlugIn.getDataSourcePlugInImplClass() : null;
   }

   public static void dumpInUseConnections() {
      dumpInUseConnections(dsPlugIn);
   }

   public static void dumpInUseConnections(String dsName) {
      dumpInUseConnections(DataSourceManager.getDataSourcePlugIn(dsName));
   }

   private static void dumpInUseConnections(DataSourcePlugIn plugIn) {
      if (plugIn != null) {
         TreeSet<TraceInfo> traceInfos = plugIn.getTraceInfos();
         if (traceInfos != null && !traceInfos.isEmpty()) {
            Metrics<ConnectionPoolStats> connectionPoolStatsMetrics = plugIn.getStats();
            CONNECTION_DUMP_LOGGER.log(Level.INFO, "Connection Pool Stats :: {0}", connectionPoolStatsMetrics);
            CONNECTION_DUMP_LOGGER.log(Level.INFO, "In use TraceInfo count :: {0}", traceInfos.size());
            if (traceInfos.size() > 0) {
               CONNECTION_DUMP_LOGGER.warning("In use TraceInfo :: " + getTraceInfosAsJSON(traceInfos));
            }
         }
      }
   }

   public static int getInUseConnectionCount(long timeInSeconds) {
      TreeSet<TraceInfo> traceInfos = dsPlugIn.getTraceInfos();
      if (traceInfos != null && !traceInfos.isEmpty()) {
         int count = 0;
         long timeInMilliSeconds = timeInSeconds * 1000L;
         long currentTime = System.currentTimeMillis();

         for (TraceInfo traceInfo : traceInfos) {
            long creationTime = traceInfo.getStartTime();
            if (creationTime <= currentTime - timeInMilliSeconds) {
               count++;
            }
         }

         return count;
      } else {
         Metrics<ConnectionPoolStats> connectionPoolStatsMetrics = dsPlugIn.getStats();
         return connectionPoolStatsMetrics.get(ConnectionPoolStats.used_connections);
      }
   }

   public static TreeSet<TraceInfo> getInUseTraceInfo(long timeInSeconds) {
      TreeSet<TraceInfo> traceInfos = dsPlugIn.getTraceInfos();
      if (traceInfos != null && !traceInfos.isEmpty()) {
         long timeInMilliSeconds = timeInSeconds * 1000L;
         long currentTime = System.currentTimeMillis();
         TreeSet<TraceInfo> localTraceInfos = new TreeSet<>();

         for (TraceInfo traceInfo : traceInfos) {
            long creationTime = traceInfo.getStartTime();
            if (creationTime <= currentTime - timeInMilliSeconds) {
               localTraceInfos.add(traceInfo);
            }
         }

         return localTraceInfos;
      } else {
         return new TreeSet<>();
      }
   }

   public static void abortAllConnections(boolean forceAbort) {
      if (null != dsPlugIn) {
         dsPlugIn.abortAllConnections(true);
      }
   }

   public static JSONArray getTraceInfosAsJSON(TreeSet<TraceInfo> traceInfos) {
      JSONArray jsonArray = new JSONArray();

      for (TraceInfo traceInfo : traceInfos) {
         JSONObject jsonObject = new JSONObject();
         traceInfo.toMap().forEach((key, value) -> {
            if (!String.valueOf(key).contains("metadata") && !String.valueOf(key).contains("Thread Stack")) {
               jsonObject.put(String.valueOf(key), String.valueOf(value));
            }
         });
         JSONArray jsonArray1 = new JSONArray();
         Arrays.stream(traceInfo.getSte()).forEach(jsonArray1::put);
         jsonObject.put("stackTrace", jsonArray1);
         if (traceInfo.getMetaData() != null) {
            traceInfo.getMetaData().forEach((key, value) -> {
               jsonObject.put(String.valueOf(key), String.valueOf(value));
            });
         }

         jsonArray.put(jsonObject);
      }

      return jsonArray;
   }
}
