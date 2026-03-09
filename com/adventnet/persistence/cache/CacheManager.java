package com.adventnet.persistence.cache;

public class CacheManager {
   private static CacheRepository cacheRepo;

   public static void setCacheRepository(CacheRepository cacheRepository) {
      cacheRepo = cacheRepository;
   }

   public static CacheRepository getCacheRepository() {
      return cacheRepo;
   }
}
