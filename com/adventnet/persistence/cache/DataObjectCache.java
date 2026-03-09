package com.adventnet.persistence.cache;

import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.WritableDataObject;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.ref.SoftReference;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DataObjectCache {
   private static Logger logger = Logger.getLogger(DataObjectCache.class.getName());
   private static Set<String> tablesNotToBeChecked = new HashSet<>();
   private String[] divs = new String[]{
      "\n----------------------------------------------------------------------------------------",
      "\n========================================================================================"
   };
   private boolean useSoftReference = true;
   private boolean cachingStatus = false;
   private boolean cloningStatus = true;
   private CacheStatsUtil cacheStats = null;
   private volatile Map doCache = null;
   private DataObjectCache.LockUtil lockUtil = null;
   private int maxSize = -1;
   private Map<String, String> cachedTables = new ConcurrentHashMap<>();
   private ConcurrentHashMap<String, Integer[]> removedTableStats = new ConcurrentHashMap<>();

   public DataObjectCache(int maxSize, boolean useSoftReference, CacheStatsUtil cacheStats) {
      this.maxSize = maxSize;
      this.useSoftReference = useSoftReference;
      this.cacheStats = cacheStats;
      this.initDOCacheMap();
   }

   private void initDOCacheMap() {
      if (this.maxSize == -1) {
         this.doCache = new ConcurrentHashMap();
         this.lockUtil = new DataObjectCache.LockUtil() {
            @Override
            public void acquireReadLock() {
            }

            @Override
            public void releaseReadLock() {
            }

            @Override
            public void acquireWriteLock() {
            }

            @Override
            public void releaseWriteLock() {
            }
         };
      } else {
         final ReadWriteLock rwl = new ReentrantReadWriteLock();
         this.doCache = new SyncMap(new DataObjectCache.LRUMap(this.maxSize), rwl);
         this.lockUtil = new DataObjectCache.LockUtil() {
            @Override
            public void acquireReadLock() {
               rwl.readLock().lock();
            }

            @Override
            public void releaseReadLock() {
               rwl.readLock().unlock();
            }

            @Override
            public void acquireWriteLock() {
               rwl.writeLock().lock();
            }

            @Override
            public void releaseWriteLock() {
               rwl.writeLock().unlock();
            }
         };
      }
   }

   public Object getFromCache(Object refId) {
      return this.getFromCache(refId, true);
   }

   public Object getFromCache(Object refId, boolean cloneData) {
      this.cacheStats.incrGetCount();
      if (!this.cachingStatus) {
         this.cacheStats.incrGetMissCount();
         return null;
      } else {
         DataObjectCache.CachedDOReference cachedRef = this.getCachedData(this.doCache.get(refId));
         if (cachedRef == null) {
            logger.log(Level.FINER, " Data not present  for {0}", refId);
            this.cacheStats.incrGetMissCount();
            return null;
         } else {
            cachedRef.numTimesUsed++;
            return !cloneData ? cachedRef.cachedData : this.cloneIfNeeded(cachedRef.cachedData);
         }
      }
   }

   public Object addToCache(Object refId, Object cachedData) {
      return this.addToCache(refId, cachedData, new ArrayList<>());
   }

   public Object addToCache(Object refId, Object cachedData, List<String> tablesList) {
      this.cacheStats.incrPutCount();
      if (!this.cachingStatus) {
         this.cacheStats.incrPutMissCount();
         return cachedData;
      } else {
         SelectQuery selQuery = null;
         if (refId instanceof SelectQuery) {
            selQuery = (SelectQuery)refId;
         }

         if (refId instanceof List) {
            selQuery = (SelectQuery)((List)refId).get(0);
         }

         logger.log(Level.FINER, " Adding cached data for {0}", refId);
         DataObjectCache.CachedDOReference ref = new DataObjectCache.CachedDOReference(refId, cachedData, selQuery, tablesList);
         List tableNames = ref.tablesList;
         int i = 0;

         for (int j = tableNames.size(); i < j; i++) {
            String tableName = (String)tableNames.get(i);
            if (!tablesNotToBeChecked.contains(tableName)) {
               if (this.isTemplate(tableName)) {
                  throw new IllegalArgumentException("Trying to store template table [" + tableName + "] data in cache. Not Supported.");
               }

               this.cachedTables.put(tableName, tableName);
            }
         }

         if (cachedData instanceof WritableDataObject) {
            ((WritableDataObject)cachedData).makeImmutable();
         }

         Object cacheValue = ref;
         if (this.useSoftReference) {
            cacheValue = new SoftReference<>(ref);
         }

         this.doCache.put(refId, cacheValue);
         return this.cloneIfNeeded(cachedData);
      }
   }

   private boolean isTemplate(String tableName) {
      try {
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
         return td == null ? false : td.isTemplate();
      } catch (MetaDataException var3) {
         throw new RuntimeException(var3);
      }
   }

   public boolean getCacheingStatus() {
      return this.cachingStatus;
   }

   public void setCacheingStatus(boolean status) {
      boolean oldstatus = this.cachingStatus;
      this.cachingStatus = status;
      if (oldstatus && !status) {
         this.clearAllCachedData();
      }
   }

   public boolean getCloneingStatus() {
      return this.cloningStatus;
   }

   public void setCloneingStatus(boolean status) {
      this.cloningStatus = status;
   }

   public boolean isUseSoftReference() {
      return this.useSoftReference;
   }

   public void setUseSoftReference(boolean useSoftReferenceArg) {
      boolean oldstatus = this.useSoftReference;
      this.useSoftReference = useSoftReferenceArg;
      if (oldstatus != useSoftReferenceArg) {
         this.clearAllCachedData();
      }
   }

   public long getCurrentSize() {
      return this.doCache.size();
   }

   public int getMaximumSize() {
      return this.maxSize;
   }

   public void setMaximumSize(int new_maxSize) {
      int old_maxSize = this.maxSize;
      this.maxSize = new_maxSize;
      if (old_maxSize != new_maxSize && (old_maxSize == -1 || new_maxSize <= old_maxSize)) {
         this.clearAllCachedData();
      }
   }

   public void clearCachedData(Object refId) {
      logger.log(Level.FINER, "clearCachedData refId {0}", refId);
      if (refId != null) {
         if (refId instanceof DataObjectCache.CacheComparator) {
            this.removeFromCache((DataObjectCache.CacheComparator)refId);
         } else {
            this.doCache.remove(refId);
         }
      }
   }

   public List clearCachedData(List tablesList) {
      logger.log(Level.FINER, "clearCachedData tablesList {0}", tablesList);
      if (tablesList == null) {
         return null;
      } else {
         List removedObjectIds = new ArrayList();
         Set<String> toBeCleared = new HashSet<>();
         int i = 0;

         for (int j = tablesList.size(); i < j; i++) {
            String remTableName = (String)tablesList.get(i);
            if (this.cachedTables.remove(remTableName) != null) {
               toBeCleared.add(remTableName);
               Integer[] counts = this.removedTableStats.get(remTableName);
               if (counts == null) {
                  counts = new Integer[]{new Integer(1), new Integer(0)};
                  this.removedTableStats.put(remTableName, counts);
               } else {
                  counts[0] = new Integer(counts[0] + 1);
               }
            }
         }

         if (toBeCleared.size() > 0) {
            this.lockUtil.acquireWriteLock();

            try {
               logger.log(Level.FINER, " To Be Cleared {0}", toBeCleared);
               Iterator ite = this.doCache.values().iterator();

               while (ite.hasNext()) {
                  DataObjectCache.CachedDOReference ref = this.getCachedData(ite.next());
                  if (ref != null) {
                     int size = ref.tablesList.size();

                     for (int k = 0; k < size; k++) {
                        String tableName = ref.tablesList.get(k);
                        if (toBeCleared.contains(tableName)) {
                           logger.log(Level.FINER, "DataObject refering to table {0}. Removing DO {1}", new Object[]{tableName, ref.cachedData});
                           Integer[] counts = this.removedTableStats.get(tableName);
                           counts[1] = new Integer(counts[1] + 1);
                           removedObjectIds.add(ref.getRefId());
                           ite.remove();
                           break;
                        }
                     }
                  }
               }
            } finally {
               this.lockUtil.releaseWriteLock();
            }
         }

         return removedObjectIds;
      }
   }

   public void writeCacheSummary(OutputStream os, boolean includeTimeSummary, boolean includeCachedData) throws IOException {
      synchronized (this.cachedTables) {
         if (os != null) {
            os.write(this.divs[1].getBytes());
            os.write((" Tables : (" + this.cachedTables.size() + ":").getBytes());
            int tblCount = 0;
            Iterator ite = this.cachedTables.values().iterator();

            while (ite.hasNext()) {
               os.write(("\n" + ++tblCount + " : " + ite.next()).getBytes());
            }

            os.write(this.divs[1].getBytes());
            os.write(("\nCache Size " + this.doCache.size()).getBytes());
            int count = 0;
            Iterator itex = this.doCache.values().iterator();

            while (itex.hasNext()) {
               DataObjectCache.CachedDOReference ref = this.getCachedData(itex.next());
               if (ref != null) {
                  os.write(this.divs[0].getBytes());
                  os.write(("\n" + ++count + " : Num Used : " + ref.numTimesUsed).getBytes());
                  if (includeTimeSummary) {
                     long time = System.currentTimeMillis();
                     if (ref.selQuery != null) {
                        for (int i = 0; i < ref.numTimesUsed; i++) {
                           ref.selQuery.toString();
                        }
                     }

                     long timeTaken = System.currentTimeMillis() - time;
                     time = System.currentTimeMillis();
                     if (ref.cachedData instanceof DataObject) {
                        DataObject cachedDo = (DataObject)ref.cachedData;

                        for (int i = 0; i < ref.numTimesUsed; i++) {
                           cachedDo.clone();
                        }
                     }

                     long cloneTimeTaken = System.currentTimeMillis() - time;
                     os.write((" : ToString Time : " + timeTaken + " : Clone Time : " + cloneTimeTaken).getBytes());
                  }

                  os.write((" : RefId : " + ref.refId).getBytes());
               }
            }

            os.write(this.divs[1].getBytes());
            if (includeCachedData) {
               os.write("\n------------------------- DataObject ------------------".getBytes());
               int var18 = 0;
               itex = this.doCache.values().iterator();

               while (itex.hasNext()) {
                  DataObjectCache.CachedDOReference ref = this.getCachedData(itex.next());
                  if (ref != null) {
                     os.write((++var18 + " : CachedData : " + ref.cachedData).getBytes());
                  }
               }
            }
         } else {
            logger.log(Level.SEVERE, " OutputStream is null ");
         }
      }
   }

   /** @deprecated */
   public String getCacheSummary(boolean includeTimeSummary, boolean includeCachedData) {
      StringBuffer strBuf = new StringBuffer();
      strBuf.append(this.divs[1]);
      strBuf.append(" Tables : (" + this.cachedTables.size() + ":");
      int tblCount = 0;
      Iterator ite = this.cachedTables.values().iterator();

      while (ite.hasNext()) {
         strBuf.append("\n" + ++tblCount + " : " + ite.next());
      }

      strBuf.append(this.divs[1]);
      strBuf.append("\nCache Size " + this.doCache.size());
      this.lockUtil.acquireReadLock();

      String var20;
      try {
         int count = 0;
         Iterator itex = this.doCache.values().iterator();

         while (itex.hasNext()) {
            DataObjectCache.CachedDOReference ref = this.getCachedData(itex.next());
            if (ref != null) {
               strBuf.append(this.divs[0]);
               strBuf.append("\n" + ++count + " : Num Used : " + ref.numTimesUsed);
               if (includeTimeSummary) {
                  long time = System.currentTimeMillis();
                  if (ref.selQuery != null) {
                     for (int i = 0; i < ref.numTimesUsed; i++) {
                        ref.selQuery.toString();
                     }
                  }

                  long timeTaken = System.currentTimeMillis() - time;
                  time = System.currentTimeMillis();
                  if (ref.cachedData instanceof DataObject) {
                     DataObject cachedDo = (DataObject)ref.cachedData;

                     for (int i = 0; i < ref.numTimesUsed; i++) {
                        cachedDo.clone();
                     }
                  }

                  long cloneTimeTaken = System.currentTimeMillis() - time;
                  strBuf.append(" : ToString Time : " + timeTaken + " : Clone Time : " + cloneTimeTaken);
               }

               strBuf.append(" : RefId : " + ref.refId);
            }
         }

         strBuf.append(this.divs[1]);
         if (includeCachedData) {
            strBuf.append("\n------------------------- DataObject ------------------");
            int var18 = 0;
            Iterator itexx = this.doCache.values().iterator();

            while (itexx.hasNext()) {
               DataObjectCache.CachedDOReference ref = this.getCachedData(itexx.next());
               if (ref != null) {
                  strBuf.append(++var18 + " : CachedData : " + ref.cachedData);
               }
            }
         }

         var20 = strBuf.toString();
      } finally {
         this.lockUtil.releaseReadLock();
      }

      return var20;
   }

   public String getRemovedTableSummary() {
      StringBuffer strBuf = new StringBuffer();
      strBuf.append("\n Table Name - NumTimes Removed - Num Data Objects Removed");

      for (Entry statsEntry : this.removedTableStats.entrySet()) {
         strBuf.append("\n" + statsEntry.getKey() + " : " + ((Integer[])statsEntry.getValue())[0] + " : " + ((Integer[])statsEntry.getValue())[1]);
      }

      return strBuf.toString();
   }

   private List<String> extractTableNamesFromTable(List tablesList) {
      ArrayList<String> namesList = new ArrayList<>(tablesList.size());
      int i = 0;

      for (int j = tablesList.size(); i < j; i++) {
         namesList.add(((Table)tablesList.get(i)).getTableName());
      }

      return namesList;
   }

   public static ArrayList getTableNames(List dataObjectList) {
      ArrayList<String> tableNames = new ArrayList<>();

      try {
         int i = 0;

         for (int j = dataObjectList.size(); i < j; i++) {
            DataObject dob = (DataObject)dataObjectList.get(i);
            List curTableNames = dob.getTableNames();
            int k = 0;

            for (int l = curTableNames.size(); k < l; k++) {
               String tableName = (String)curTableNames.get(k);
               if (!tableNames.contains(tableName)) {
                  tableNames.add(tableName);
               }
            }
         }

         return tableNames;
      } catch (Exception var9) {
         throw new RuntimeException(var9);
      }
   }

   public void clearAllCachedData() {
      logger.log(Level.FINER, " clearing all cachedData ");
      boolean enableCachingStatus = false;
      if (this.cachingStatus) {
         this.cachingStatus = false;
         enableCachingStatus = true;
      }

      this.cachedTables.clear();
      this.removedTableStats.clear();
      this.initDOCacheMap();
      if (enableCachingStatus) {
         this.cachingStatus = true;
      }
   }

   private Object cloneIfNeeded(Object cachedData) {
      return this.cloningStatus && cachedData instanceof DataObject ? ((DataObject)cachedData).clone() : cachedData;
   }

   public DataObjectCache.CachedDOReference getCachedData(Object cachedInfo) {
      if (cachedInfo == null) {
         return null;
      } else {
         return cachedInfo instanceof SoftReference
            ? (DataObjectCache.CachedDOReference)((SoftReference)cachedInfo).get()
            : (DataObjectCache.CachedDOReference)cachedInfo;
      }
   }

   public DataObjectCache.CachedDOReference[] getCachedReferences() {
      Map temp = this.doCache;
      ArrayList<DataObjectCache.CachedDOReference> refArray = new ArrayList<>(temp.size());
      this.lockUtil.acquireReadLock();

      try {
         Iterator iterator = temp.values().iterator();

         while (iterator.hasNext()) {
            DataObjectCache.CachedDOReference ref = this.getCachedData(iterator.next());
            if (ref != null) {
               refArray.add(ref);
            }
         }
      } finally {
         this.lockUtil.releaseReadLock();
      }

      return refArray.toArray(new DataObjectCache.CachedDOReference[refArray.size()]);
   }

   public void removeCachedReferences(DataObjectCache.CachedDOReference[] refArray) {
      for (DataObjectCache.CachedDOReference ref : refArray) {
         Object key = ref.getRefId();
         this.doCache.remove(key);
      }
   }

   private void removeFromCache(DataObjectCache.CacheComparator criteria) {
      logger.log(Level.FINER, " clearing all objects matching criteria matched through CacheComparator");

      try {
         DataObjectCache.CachedDOReference[] refArray = this.getCachedReferences();
         List<DataObjectCache.CachedDOReference> resultantVector = new ArrayList<>();

         for (DataObjectCache.CachedDOReference reference : refArray) {
            Object value = reference.getCachedData();
            if (value instanceof DataObjectCache.CacheComparator) {
               DataObjectCache.CacheComparator configuration = (DataObjectCache.CacheComparator)value;
               boolean result = configuration.compare(criteria);
               if (result) {
                  resultantVector.add(reference);
               }
            }
         }

         if (resultantVector.size() > 0) {
            DataObjectCache.CachedDOReference[] resultantArray = resultantVector.toArray(new DataObjectCache.CachedDOReference[resultantVector.size()]);
            this.removeCachedReferences(resultantArray);
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   public void cleanUp() {
      if (this.useSoftReference) {
         Iterator ite = this.doCache.entrySet().iterator();

         while (ite.hasNext()) {
            Entry entry = (Entry)ite.next();
            DataObjectCache.CachedDOReference ref = this.getCachedData(entry.getValue());
            if (ref == null) {
               logger.log(Level.FINER, "The reference for {0} has been cleaned up", entry.getKey());
               ite.remove();
               this.cacheStats.incrEvictionCount();
            }
         }
      }
   }

   static {
      tablesNotToBeChecked.add("ConfigurationRecord");
      tablesNotToBeChecked.add("ModuleOwnedCR");
      tablesNotToBeChecked.add("DrivenMICR");
      tablesNotToBeChecked.add("ConfigurationRecord_PIDX");
   }

   public interface CacheComparator {
      boolean compare(DataObjectCache.CacheComparator var1);
   }

   public class CachedDOReference {
      private Object refId;
      private Object cachedData;
      private SelectQuery selQuery;
      private int numTimesUsed = 1;
      private List<String> tablesList = null;

      CachedDOReference(Object refIdArg, Object cachedDataArg, SelectQuery selQueryArg, List<String> tablesListArg) {
         this.refId = refIdArg;
         this.cachedData = cachedDataArg;
         this.selQuery = selQueryArg;
         this.tablesList = tablesListArg;
         if (this.tablesList == null && this.selQuery != null) {
            this.tablesList = DataObjectCache.this.extractTableNamesFromTable(this.selQuery.getTableList());
         }

         if (this.tablesList == null) {
            this.tablesList = new ArrayList<>();
         }
      }

      public Object getCachedData() {
         return this.cachedData;
      }

      public List getTablesList() {
         return this.tablesList;
      }

      public Object getRefId() {
         return this.refId;
      }
   }

   private class LRUMap<K, V> extends LinkedHashMap<K, V> {
      public LRUMap(int initialCapacity) {
         super(initialCapacity, 0.75F, true);
      }

      @Override
      protected boolean removeEldestEntry(Entry<K, V> eldest) {
         boolean isRemove = this.size() > DataObjectCache.this.maxSize;
         if (isRemove) {
            DataObjectCache.this.cacheStats.incrEvictionCount();
         }

         return isRemove;
      }
   }

   private interface LockUtil {
      void acquireReadLock();

      void releaseReadLock();

      void acquireWriteLock();

      void releaseWriteLock();
   }
}
