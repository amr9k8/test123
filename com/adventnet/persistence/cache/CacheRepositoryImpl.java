package com.adventnet.persistence.cache;

import com.adventnet.db.persistence.metadata.MetaDataChangeEvent;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.util.SASCachePlugin;
import com.adventnet.persistence.OperationInfo;
import com.adventnet.persistence.PersistenceInitializer;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CacheRepositoryImpl implements CacheRepository {
   private static Logger _logger = Logger.getLogger(CacheRepositoryImpl.class.getName());
   private DataObjectCache dataObjectCache = null;
   private CacheStatsUtil cacheStats = new CacheStatsUtil();

   @Override
   public void initialize(int maxSize, boolean useSoftReference) {
      if (PersistenceInitializer.onSAS()) {
         throw new UnsupportedOperationException("Not supported yet.");
      } else {
         this.dataObjectCache = new DataObjectCache(maxSize, useSoftReference, this.cacheStats);
         if (useSoftReference) {
            Thread cleanupThread = new Thread(new CacheRepositoryImpl.CleanUpRunnable());
            cleanupThread.setDaemon(true);
            cleanupThread.start();
         }
      }
   }

   @Override
   public Object addToCache(Object refId, Object cachedData) {
      _logger.log(Level.FINER, " Object {0}  added to the cache refId = {0} , cachedData = {1} ", new Object[]{refId, cachedData});
      if (!PersistenceInitializer.onSAS()) {
         return this.dataObjectCache.addToCache(refId, cachedData);
      } else {
         try {
            SASCachePlugin.getSASCachePluginImpl().put(refId, cachedData);
         } catch (Exception var4) {
            _logger.log(Level.INFO, "{0}", (Throwable)var4);
         }

         return null;
      }
   }

   @Override
   public Object addToCache(Object refId, Object cachedData, List tablesList) {
      if (PersistenceInitializer.onSAS()) {
         return this.addToCache(refId, cachedData);
      } else {
         _logger.log(Level.FINER, " Object {0}  added to the cache", refId);
         return this.dataObjectCache.addToCache(refId, cachedData, tablesList);
      }
   }

   @Override
   public void clearCachedData() {
      if (PersistenceInitializer.onSAS()) {
         try {
            SASCachePlugin.getSASCachePluginImpl().invalidate(new ArrayList());
         } catch (Exception var2) {
            _logger.log(Level.INFO, "{0}", (Throwable)var2);
         }
      }

      this.dataObjectCache.clearAllCachedData();
   }

   @Override
   public void clearCachedData(String dbID) {
      if (PersistenceInitializer.onSAS()) {
         throw new UnsupportedOperationException("Not supported yet.");
      } else {
         this.dataObjectCache.clearAllCachedData();
      }
   }

   @Override
   public String getCacheSummary(boolean includeTimeSummary, boolean includeCachedData) {
      if (PersistenceInitializer.onSAS()) {
         throw new UnsupportedOperationException("Not supported yet.");
      } else {
         return this.dataObjectCache.getCacheSummary(includeTimeSummary, includeCachedData);
      }
   }

   @Override
   public void writeCacheSummary(OutputStream os, boolean includeTimeSummary, boolean includeCachedData) {
      try {
         this.dataObjectCache.writeCacheSummary(os, includeTimeSummary, includeCachedData);
      } catch (IOException var5) {
         _logger.log(Level.SEVERE, " {0}", (Throwable)var5);
      }
   }

   @Override
   public boolean getCachingStatus() {
      if (PersistenceInitializer.onSAS()) {
         throw new UnsupportedOperationException("Not supported yet.");
      } else {
         return this.dataObjectCache.getCacheingStatus();
      }
   }

   @Override
   public boolean getCloningStatus() {
      return PersistenceInitializer.onSAS() ? false : this.dataObjectCache.getCloneingStatus();
   }

   @Override
   public Object getFromCache(Object refId) {
      if (PersistenceInitializer.onSAS()) {
         try {
            return SASCachePlugin.getSASCachePluginImpl().get(refId);
         } catch (Exception var3) {
            _logger.log(Level.INFO, "{0}", (Throwable)var3);
            return null;
         }
      } else {
         return this.dataObjectCache.getFromCache(refId);
      }
   }

   @Override
   public Object getFromCache(Object refId, List tablesList, boolean cloneData) {
      return PersistenceInitializer.onSAS() ? this.getFromCache(refId) : this.dataObjectCache.getFromCache(refId, cloneData);
   }

   @Override
   public String getRemovedTableSummary() {
      if (PersistenceInitializer.onSAS()) {
         throw new UnsupportedOperationException("Not supported yet.");
      } else {
         return this.dataObjectCache.getRemovedTableSummary();
      }
   }

   @Override
   public boolean isUseSoftReference() {
      if (PersistenceInitializer.onSAS()) {
         throw new UnsupportedOperationException("Not supported yet.");
      } else {
         return this.dataObjectCache.isUseSoftReference();
      }
   }

   @Override
   public void removeCachedData(Object refId) {
      if (PersistenceInitializer.onSAS()) {
         try {
            SASCachePlugin.getSASCachePluginImpl().invalidate(refId);
         } catch (Exception var3) {
            _logger.log(Level.INFO, "{0}", (Throwable)var3);
         }
      }

      this.dataObjectCache.clearCachedData(refId);
   }

   @Override
   public List removeCachedData(List tablesList) {
      if (PersistenceInitializer.onSAS()) {
         try {
            SASCachePlugin.getSASCachePluginImpl().invalidate(tablesList);
         } catch (Exception var3) {
            _logger.log(Level.INFO, "{0}", (Throwable)var3);
         }

         return null;
      } else {
         return this.dataObjectCache.clearCachedData(tablesList);
      }
   }

   @Override
   public void setCachingStatus(boolean status) {
      if (PersistenceInitializer.onSAS()) {
         throw new UnsupportedOperationException("Not supported yet.");
      } else {
         this.dataObjectCache.setCacheingStatus(status);
      }
   }

   @Override
   public void setCloningStatus(boolean cloning) {
      if (PersistenceInitializer.onSAS()) {
         throw new UnsupportedOperationException("Not supported yet.");
      } else {
         this.dataObjectCache.setCloneingStatus(cloning);
      }
   }

   @Override
   public void setUseSoftReference(boolean useSoftReferenceArg) {
      if (PersistenceInitializer.onSAS()) {
         throw new UnsupportedOperationException("Not supported yet.");
      } else {
         this.dataObjectCache.setUseSoftReference(useSoftReferenceArg);
      }
   }

   @Override
   public void changeCacheForChangeInDeployment() {
      if (PersistenceInitializer.onSAS()) {
         throw new UnsupportedOperationException("Not supported yet.");
      } else {
         this.clearCachedData();
      }
   }

   @Override
   public void changeCacheForChangeInTables(Object notifiedDataObject) {
      if (PersistenceInitializer.onSAS()) {
         throw new UnsupportedOperationException("Not supported yet.");
      } else {
         List tablesList = null;
         if (notifiedDataObject instanceof OperationInfo) {
            tablesList = ((OperationInfo)notifiedDataObject).getTableNames();
         } else if (notifiedDataObject instanceof MetaDataChangeEvent) {
            MetaDataChangeEvent mdcEvent = (MetaDataChangeEvent)notifiedDataObject;
            int operationType = mdcEvent.getOperationType();
            tablesList = new ArrayList();
            switch (operationType) {
               case 2:
                  AlterTableQuery alterTableQuery = (AlterTableQuery)mdcEvent.getObject();
                  tablesList.add(alterTableQuery.getTableName());
                  break;
               case 3:
                  TableDefinition tableDefinition = (TableDefinition)mdcEvent.getObject();
                  tablesList.add(tableDefinition.getTableName());
               case 4:
               default:
                  break;
               case 5:
                  List tables = (List)mdcEvent.getObject();

                  for (int i = 0; i < tables.size(); i++) {
                     tablesList.add(((TableDefinition)tables.get(i)).getTableName());
                  }
            }
         }

         if (tablesList != null) {
            this.removeCachedData(tablesList);
         }
      }
   }

   @Override
   public int getMaxSize() {
      if (PersistenceInitializer.onSAS()) {
         throw new UnsupportedOperationException("Not supported yet.");
      } else {
         return this.dataObjectCache.getMaximumSize();
      }
   }

   @Override
   public void setMaxSize(int newMaxSize) {
      if (PersistenceInitializer.onSAS()) {
         throw new UnsupportedOperationException("Not supported yet.");
      } else {
         this.dataObjectCache.setMaximumSize(newMaxSize);
      }
   }

   @Override
   public long currentSize() {
      if (PersistenceInitializer.onSAS()) {
         throw new UnsupportedOperationException("Not supported yet.");
      } else {
         return this.dataObjectCache.getCurrentSize();
      }
   }

   @Override
   public long getCount() {
      if (PersistenceInitializer.onSAS()) {
         throw new UnsupportedOperationException("Not supported yet.");
      } else {
         return this.cacheStats.getCount();
      }
   }

   @Override
   public long getMissCount() {
      if (PersistenceInitializer.onSAS()) {
         throw new UnsupportedOperationException("Not supported yet.");
      } else {
         return this.cacheStats.getMissCount();
      }
   }

   @Override
   public long putCount() {
      if (PersistenceInitializer.onSAS()) {
         throw new UnsupportedOperationException("Not supported yet.");
      } else {
         return this.cacheStats.putCount();
      }
   }

   @Override
   public long putMissCount() {
      if (PersistenceInitializer.onSAS()) {
         throw new UnsupportedOperationException("Not supported yet.");
      } else {
         return this.cacheStats.putMissCount();
      }
   }

   @Override
   public long evictionCount() {
      if (PersistenceInitializer.onSAS()) {
         throw new UnsupportedOperationException("Not supported yet.");
      } else {
         return this.cacheStats.evictionCount();
      }
   }

   private class CleanUpRunnable implements Runnable {
      private CleanUpRunnable() {
      }

      @Override
      public void run() {
         while (true) {
            try {
               Thread.sleep(30000L);
            } catch (Exception var2) {
            }

            CacheRepositoryImpl.this.dataObjectCache.cleanUp();
         }
      }
   }
}
