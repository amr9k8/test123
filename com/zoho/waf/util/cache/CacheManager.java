package com.zoho.waf.util.cache;

import com.github.benmanes.caffeine.cache.AsyncLoadingCache;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.CacheLoader;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Expiry;
import com.github.benmanes.caffeine.cache.LoadingCache;
import com.github.benmanes.caffeine.cache.stats.CacheStats;
import com.zoho.waf.util.containers.Triplet;
import java.lang.ref.SoftReference;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

public class CacheManager {
   private static final List<SoftReference<Triplet<String, Supplier<CacheStats>, String[]>>> CACHES = new ArrayList<>();

   private static void track(String cacheName, Cache cache, String... tags) {
      CACHES.add(new SoftReference<>(new Triplet<>(cacheName, cache::stats, tags)));
   }

   private static Caffeine<Object, Object> getCacheBuilder() {
      return Caffeine.newBuilder().recordStats();
   }

   public static <K, V> Cache<K, V> createCache(String cacheName, String... tags) {
      Cache<K, V> cache = getCacheBuilder().build();
      track(cacheName, cache, tags);
      return cache;
   }

   public static <K, V> Cache<K, V> createCache(String cacheName, long size, long expireDuration, TimeUnit timeUnit, String... tags) {
      Cache<K, V> cache = getCacheBuilder().maximumSize(size).expireAfterWrite(expireDuration, timeUnit).build();
      track(cacheName, cache, tags);
      return cache;
   }

   public static <K, V> Cache<K, V> createCacheWithAccessExpiry(String cacheName, long expireDuration, TimeUnit timeUnit, String... tags) {
      Cache<K, V> cache = getCacheBuilder().expireAfterAccess(expireDuration, timeUnit).build();
      track(cacheName, cache, tags);
      return cache;
   }

   public static <K, V> LoadingCache<K, V> createCache(
      String cacheName, long size, long expireDuration, TimeUnit timeUnit, CacheLoader<K, V> cacheLoader, String... tags
   ) {
      LoadingCache<K, V> cache = getCacheBuilder().maximumSize(size).expireAfterWrite(expireDuration, timeUnit).build(cacheLoader);
      track(cacheName, cache, tags);
      return cache;
   }

   public static <K, V> LoadingCache<K, V> createCacheWithAccessExpiry(
      String cacheName, long expireDuration, TimeUnit timeUnit, CacheLoader<K, V> cacheLoader, String... tags
   ) {
      LoadingCache<K, V> cache = getCacheBuilder().expireAfterAccess(expireDuration, timeUnit).build(cacheLoader);
      track(cacheName, cache, tags);
      return cache;
   }

   public static <K, V> LoadingCache<K, V> createCache(String cacheName, CacheLoader<K, V> cacheLoader, String... tags) {
      LoadingCache<K, V> cache = Caffeine.newBuilder().build(cacheLoader);
      track(cacheName, cache, tags);
      return cache;
   }

   @Deprecated
   public static <K, V> LoadingCache<K, V> createCacheWithoutTracking(String cacheName, CacheLoader<K, V> cacheLoader, String... tags) {
      return Caffeine.newBuilder().build(cacheLoader);
   }

   public static <K, V> LoadingCache<K, V> createCacheWithRecordStats(
      String cacheName, CacheMetric<K, V> statsCounter, CacheLoader<K, V> cacheLoader, String... tags
   ) {
      LoadingCache<K, V> cache = Caffeine.newBuilder().recordStats(() -> {
         return statsCounter;
      }).removalListener(statsCounter).weakValues().build(cacheLoader);
      track(cacheName, cache, tags);
      return cache;
   }

   public static <K, V> LoadingCache<K, V> createCacheWithSoftvalues(
      String cacheName, CacheMetric<K, V> statsCounter, CacheLoader<K, V> cacheLoader, String... tags
   ) {
      LoadingCache<K, V> cache = Caffeine.newBuilder().recordStats(() -> {
         return statsCounter;
      }).removalListener(statsCounter).softValues().build(cacheLoader);
      track(cacheName, cache, tags);
      return cache;
   }

   public static <K, V> AsyncLoadingCache<K, V> createAsyncCache(
      String cacheName, long size, long expireDuration, TimeUnit timeUnit, CacheLoader<K, V> cacheLoader, String... tags
   ) {
      AsyncLoadingCache<K, V> asyncCache = getCacheBuilder().maximumSize(size).expireAfterWrite(expireDuration, timeUnit).buildAsync(cacheLoader);
      track(cacheName, asyncCache.synchronous(), tags);
      return asyncCache;
   }

   public static <K, V> Cache<K, V> createCacheWithCustomExpiry(String cacheName, Expiry<K, V> expiryPolicy, String... tags) {
      Cache<K, V> cache = getCacheBuilder().expireAfter(expiryPolicy).build();
      track(cacheName, cache, tags);
      return cache;
   }

   public static List<SoftReference<Triplet<String, Supplier<CacheStats>, String[]>>> getCacheForStats() {
      return CACHES;
   }
}
