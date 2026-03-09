package com.manageengine.ads.fw.onpremise.cache;

import com.adventnet.persistence.cache.CacheManager;
import com.adventnet.persistence.cache.CacheRepository;
import com.manageengine.ads.fw.common.cache.CacheAdapter;
import java.util.ArrayList;
import java.util.List;

public class OnPremCacheImpl implements CacheAdapter {
   @Override
   public void put(String cacheName, Object obj) {
      CacheRepository repo = CacheManager.getCacheRepository();
      if (repo != null) {
         repo.addToCache(cacheName, obj);
      }
   }

   @Override
   public void put(String cacheName, Object obj, Long timeOut) {
      this.put(cacheName, obj);
   }

   @Override
   public void put(String cacheName, Object obj, Boolean writeThroughCacheEnabled) {
      this.put(cacheName, obj);
   }

   @Override
   public void put(String cacheName, Object obj, Long timeOut, boolean isUserBased) {
      this.put(cacheName, obj);
   }

   @Override
   public void put(String cacheName, Object obj, Long timeOut, Boolean writeThroughCacheEnabled) {
      this.put(cacheName, obj);
   }

   @Override
   public void put(String cacheName, Object obj, Long timeOut, Boolean writeThroughCacheEnabled, boolean isUserBased) {
      this.put(cacheName, obj);
   }

   @Override
   public void put(String cacheName, Object obj, Long timeOut, Boolean writeThroughCacheEnabled, boolean isUserBased, boolean isCommonSpace) {
      this.put(cacheName, obj);
   }

   @Override
   public Object get(String cacheName) {
      CacheRepository repo = CacheManager.getCacheRepository();
      return repo.getFromCache(cacheName);
   }

   @Override
   public Object get(String cacheName, Boolean writeThroughCacheEnabled) {
      return this.get(cacheName);
   }

   @Override
   public Object get(String cacheName, Boolean writeThroughCacheEnabled, Boolean isUserBased) {
      return this.get(cacheName);
   }

   @Override
   public Object get(String cacheName, Boolean writeThroughCacheEnabled, Boolean isUserBased, boolean isCommonSpace) {
      return this.get(cacheName);
   }

   @Override
   public List<Object> getBatch(String[] cacheNames) {
      CacheRepository repo = CacheManager.getCacheRepository();
      List<Object> result = new ArrayList<>();

      for (String cacheName : cacheNames) {
         result.add(repo.getFromCache(cacheName));
      }

      return result;
   }

   @Override
   public void removeCache(String cacheName) {
      CacheRepository repo = CacheManager.getCacheRepository();
      repo.removeCachedData(cacheName);
   }

   @Override
   public void removeCache(String cacheName, Boolean writeThroughCacheEnabled) {
      this.removeCache(cacheName);
   }

   @Override
   public void removeCache(String cacheName, Boolean writeThroughCacheEnabled, boolean isUserBased) {
      this.removeCache(cacheName);
   }

   @Override
   public void removeCache(String cacheName, Boolean writeThroughCacheEnabled, boolean isUserBased, boolean isCommonSpace) {
      this.removeCache(cacheName);
   }

   @Override
   public void removeCache(String[] cacheName, Boolean writeThroughCacheEnabled, boolean isUserBased, boolean isCommonSpace) {
   }

   @Override
   public boolean containsKey(String cacheName) {
      return this.containsKey(cacheName, false);
   }

   @Override
   public boolean containsKey(String cacheName, Boolean writeThroughCacheEnabled) {
      return this.get(cacheName, writeThroughCacheEnabled) != null;
   }

   @Override
   public Long putNx(String cacheName, Object object, Boolean writeThroughCacheEnabled) {
      return null;
   }

   @Override
   public Long putNx(String cacheName, Object object, Long timeOut, Boolean writeThroughCacheEnabled, boolean isUserBased, boolean isCommonSpace) {
      return null;
   }
}
