package com.adventnet.persistence.cache;

import java.io.OutputStream;
import java.util.List;

public interface CacheRepository {
   void initialize(int var1, boolean var2);

   Object addToCache(Object var1, Object var2);

   Object addToCache(Object var1, Object var2, List var3);

   Object getFromCache(Object var1);

   Object getFromCache(Object var1, List var2, boolean var3);

   void clearCachedData();

   void clearCachedData(String var1);

   void removeCachedData(Object var1);

   List removeCachedData(List var1);

   boolean getCloningStatus();

   void setCloningStatus(boolean var1);

   /** @deprecated */
   String getCacheSummary(boolean var1, boolean var2);

   void writeCacheSummary(OutputStream var1, boolean var2, boolean var3);

   void setCachingStatus(boolean var1);

   boolean getCachingStatus();

   void setUseSoftReference(boolean var1);

   boolean isUseSoftReference();

   String getRemovedTableSummary();

   void changeCacheForChangeInDeployment();

   void changeCacheForChangeInTables(Object var1);

   int getMaxSize();

   void setMaxSize(int var1);

   long currentSize();

   long getCount();

   long getMissCount();

   long putCount();

   long putMissCount();

   long evictionCount();
}
