package com.manageengine.ads.fw.common.cache;

import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CacheHandler {
   private static final CacheAdapter CACHE_ADAPTER;
   private static final Logger LOGGER = Logger.getLogger(CacheHandler.class.getName());

   public static Object put(String cacheName, Object object) {
      CACHE_ADAPTER.put(cacheName, object);
      return get(cacheName);
   }

   public static Object put(String cacheName, Object object, Long timeOut) {
      CACHE_ADAPTER.put(cacheName, object, timeOut);
      return get(cacheName);
   }

   public static Object put(String cacheName, Object object, Boolean writeThroughCacheEnabled) {
      CACHE_ADAPTER.put(cacheName, object, writeThroughCacheEnabled);
      return get(cacheName, writeThroughCacheEnabled);
   }

   public static Object put(String cacheName, Long timeOut, boolean isUserBased) {
      CACHE_ADAPTER.put(cacheName, timeOut, isUserBased);
      return get(cacheName, false, isUserBased);
   }

   public static Object put(String cacheName, Object object, Long timeOut, Boolean writeThroughCacheEnabled) {
      CACHE_ADAPTER.put(cacheName, object, timeOut, writeThroughCacheEnabled);
      return get(cacheName, writeThroughCacheEnabled);
   }

   public static Object put(String cacheName, Object object, Long timeOut, Boolean writeThroughCacheEnabled, boolean isUserBased) {
      CACHE_ADAPTER.put(cacheName, object, timeOut, writeThroughCacheEnabled, isUserBased);
      return get(cacheName, writeThroughCacheEnabled, isUserBased);
   }

   public static Object put(String cacheName, Object object, Long timeOut, Boolean writeThroughCacheEnabled, boolean isUserBased, boolean isCommonSpace) {
      CACHE_ADAPTER.put(cacheName, object, timeOut, writeThroughCacheEnabled, isUserBased, isCommonSpace);
      return get(cacheName, writeThroughCacheEnabled, isUserBased);
   }

   public static boolean containsKey(String cacheName) {
      return CACHE_ADAPTER.containsKey(cacheName);
   }

   public static boolean containsKey(String cacheName, Boolean writeThroughCacheEnabled) {
      return CACHE_ADAPTER.containsKey(cacheName, writeThroughCacheEnabled);
   }

   public static Object get(String cacheName) {
      return CACHE_ADAPTER.get(cacheName);
   }

   public static List<Object> getBatch(String[] cacheNames) {
      return CACHE_ADAPTER.getBatch(cacheNames);
   }

   public static Object get(String cacheName, Boolean writeThroughCacheEnabled) {
      return CACHE_ADAPTER.get(cacheName, writeThroughCacheEnabled);
   }

   public static Object get(String cacheName, Boolean writeThroughCacheEnabled, Boolean isUserBased) {
      return CACHE_ADAPTER.get(cacheName, writeThroughCacheEnabled, isUserBased);
   }

   public static Object get(String cacheName, Boolean writeThroughCacheEnabled, Boolean isUserBased, boolean isCommonSpace) {
      return CACHE_ADAPTER.get(cacheName, writeThroughCacheEnabled, isUserBased, isCommonSpace);
   }

   public static void removeCache(String cacheName) {
      CACHE_ADAPTER.removeCache(cacheName);
   }

   public static void removeCache(String cacheName, Boolean writeThroughCacheEnabled) {
      CACHE_ADAPTER.removeCache(cacheName, writeThroughCacheEnabled);
   }

   public static void removeCache(String cacheName, Boolean writeThroughCacheEnabled, boolean isUserBased) {
      CACHE_ADAPTER.removeCache(cacheName, writeThroughCacheEnabled, isUserBased);
   }

   public static void removeCache(String cacheName, Boolean writeThroughCacheEnabled, boolean isUserBased, boolean isCommonSpace) {
      CACHE_ADAPTER.removeCache(cacheName, writeThroughCacheEnabled, isUserBased, isCommonSpace);
   }

   public static void removeCache(String[] cacheName, Boolean writeThroughCacheEnabled, boolean isUserBased, boolean isCommonSpace) {
      CACHE_ADAPTER.removeCache(cacheName, writeThroughCacheEnabled, isUserBased, isCommonSpace);
   }

   public static Object getCache(String cacheName) {
      return get(cacheName);
   }

   public static Object createCache(String cacheName, Object object) {
      return put(cacheName, object);
   }

   public static Long putNx(String lockKey, Object object, boolean writeThroughCacheEnabled) {
      return CACHE_ADAPTER.putNx(lockKey, object, writeThroughCacheEnabled);
   }

   public static Long putNx(String lockKey, Object object, Long timeOut, Boolean writeThroughCacheEnabled, boolean isUserBased, boolean isCommonSpace) {
      return CACHE_ADAPTER.putNx(lockKey, object, timeOut, writeThroughCacheEnabled, isUserBased, isCommonSpace);
   }

   static {
      CacheAdapter cacheAdapter = null;

      try {
         cacheAdapter = (CacheAdapter)ObjectFactory.getInstance().getImpl("CACHE_IMPL");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while getting cache adapter", (Throwable)var5);
      } finally {
         CACHE_ADAPTER = cacheAdapter;
      }
   }
}
