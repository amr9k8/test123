package com.adventnet.db.migration.adapter;

import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.logging.Logger;

public class DBMigrationRetryQueryQueue {
   private static final Logger LOGGER = Logger.getLogger(DBMigrationRetryQueryQueue.class.getName());
   private static Map<String, List<String>> tableNameNeedsFKTriggers = null;
   private static Map<String, List<IndexDefinition>> tableNameVsFKIdx = null;
   private static Map<String, Integer> fkTriggersRequesterVsRequestCount = null;
   private static Map<String, Queue<ForeignKeyDefinition>> retryFK = null;
   private static int retryRequests = 0;

   public static void initialize() {
      tableNameNeedsFKTriggers = new ConcurrentHashMap<>();
      tableNameVsFKIdx = new ConcurrentHashMap<>();
      fkTriggersRequesterVsRequestCount = new ConcurrentHashMap<>();
      retryFK = new ConcurrentHashMap<>();
   }

   public static void addToFKTriggerQueue(String tableName, String requesterTableName) {
      List<String> arrayList = !tableNameNeedsFKTriggers.containsKey(tableName)
         ? Collections.synchronizedList(new ArrayList<>())
         : tableNameNeedsFKTriggers.get(tableName);
      arrayList.add(requesterTableName);
      tableNameNeedsFKTriggers.put(tableName, arrayList);
      Integer count = fkTriggersRequesterVsRequestCount.containsKey(requesterTableName) ? fkTriggersRequesterVsRequestCount.get(requesterTableName) + 1 : 1;
      fkTriggersRequesterVsRequestCount.put(requesterTableName, count);
   }

   public static Set<String> getTableNamesHasFKRetryQuries() {
      return Collections.unmodifiableSet(tableNameNeedsFKTriggers.keySet());
   }

   public static List<String> getFKTriggerRequesterNames(String tableName) {
      return tableNameNeedsFKTriggers.get(tableName);
   }

   public static void processedFKTriggerCreation(String tableName) {
      tableNameNeedsFKTriggers.remove(tableName);
   }

   public static synchronized void servedFKTriggerRequest(String requesterName) {
      Integer requestCount = fkTriggersRequesterVsRequestCount.get(requesterName);
      if (requestCount == 1) {
         LOGGER.info("Request served for " + requesterName);
         fkTriggersRequesterVsRequestCount.remove(requesterName);
      } else {
         requestCount = requestCount - 1;
         LOGGER.info("Request served hence decremented request count to " + requestCount + " for " + requesterName);
         fkTriggersRequesterVsRequestCount.put(requesterName, requestCount);
      }
   }

   public static synchronized boolean hasAnyPendingFKTriggerRequest(String requesterName) {
      LOGGER.fine(fkTriggersRequesterVsRequestCount.toString());
      return fkTriggersRequesterVsRequestCount.containsKey(requesterName);
   }

   public static Set<String> getTableNamesHasFKIndexRetryQuries() {
      return Collections.unmodifiableSet(tableNameVsFKIdx.keySet());
   }

   public static List<IndexDefinition> getFKIndexes(String tableName) {
      List<IndexDefinition> list = tableNameVsFKIdx.get(tableName);
      return list == null ? Collections.EMPTY_LIST : list;
   }

   public static void addToFKIndexQueue(String tableName, IndexDefinition idxDef) {
      List<IndexDefinition> list = tableNameVsFKIdx.get(tableName);
      if (list != null) {
         list.add(idxDef);
      } else {
         List<IndexDefinition> var3 = new ArrayList();
         var3.add(idxDef);
         tableNameVsFKIdx.put(tableName, var3);
      }
   }

   public static void addToFKRetryQuery(String tableName, ForeignKeyDefinition fkDef) {
      retryRequests++;
      Queue<ForeignKeyDefinition> retryQueue = retryFK.get(tableName);
      if (retryQueue != null) {
         retryQueue.add(fkDef);
      } else {
         Queue<ForeignKeyDefinition> var3 = new ConcurrentLinkedQueue();
         var3.add(fkDef);
         retryFK.put(tableName, var3);
      }
   }

   public static Map<String, Queue<ForeignKeyDefinition>> getRetryFKQueue() {
      return retryFK;
   }

   public static int getTotalRetryFKCount() {
      return retryRequests;
   }
}
