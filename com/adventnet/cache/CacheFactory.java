package com.adventnet.cache;

import com.adventnet.cache.exception.CacheException;
import com.adventnet.cache.memcache.MemCacheWrapper;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class CacheFactory {
   private Map<String, Cache> cacheMap = null;
   private static volatile CacheFactory handle;

   private CacheFactory() {
      this.cacheMap = new ConcurrentHashMap<>();
   }

   public static CacheFactory getInstance() {
      if (handle == null) {
         synchronized (CacheFactory.class) {
            if (handle == null) {
               handle = new CacheFactory();
            }
         }
      }

      return handle;
   }

   public Cache createCache(String cacheName, int cacheType, String poolName) throws CacheException {
      Cache retCache = null;
      if (cacheType == 2) {
         if (!MemCacheWrapper.isPoolAvailable(poolName)) {
            throw new CacheException(107, poolName + " given is not initialized ");
         } else {
            retCache = MemCacheWrapper.getCache(poolName);
            if (retCache != null) {
               this.cacheMap.put(cacheName, retCache);
            }

            ((BaseCache)retCache).setName(cacheName);
            return retCache;
         }
      } else {
         throw new CacheException(106, "Unsupported CacheType");
      }
   }

   public Cache getCache(String cacheName) {
      return cacheName != null ? this.cacheMap.get(cacheName) : null;
   }
}
