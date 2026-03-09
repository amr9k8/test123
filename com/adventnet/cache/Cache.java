package com.adventnet.cache;

import com.adventnet.cache.dataobject.CASObject;
import com.adventnet.cache.exception.CacheException;
import java.util.Map;

public interface Cache {
   String getName();

   int getType();

   Object get(String var1) throws CacheException;

   Map<String, Object> getMulti(String[] var1) throws CacheException;

   void put(String var1, Object var2) throws CacheException;

   void put(String var1, Object var2, long var3) throws CacheException;

   void remove(String var1) throws CacheException;

   Map getStats() throws CacheException;

   void purgeCache() throws CacheException;

   CASObject getForSet(String var1) throws CacheException;

   boolean checkAndSet(String var1, long var2, Object var4) throws CacheException;

   boolean checkAndSet(String var1, long var2, Object var4, long var5) throws CacheException;

   long addOrIncrement(String var1, long var2) throws CacheException;

   long increment(String var1) throws CacheException;

   long increment(String var1, long var2) throws CacheException;

   void append(String var1, String var2) throws CacheException;

   void prepend(String var1, String var2) throws CacheException;

   boolean add(String var1, Object var2) throws CacheException;

   boolean add(String var1, Object var2, long var3) throws CacheException;
}
