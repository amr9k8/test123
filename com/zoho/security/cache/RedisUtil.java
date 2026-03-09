package com.zoho.security.cache;

import com.zoho.cache.cg.RedisPoolConfig;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import redis.clients.jedis.Jedis;

public class RedisUtil {
   private static final Logger LOGGER = Logger.getLogger(RedisUtil.class.getName());
   private static Map<Integer, String> dbVsPoolName = new HashMap<>();
   private static Map<String, String> poolNamevsCategory = new HashMap<>();

   private static void initRedisConnectionPoolHandler(String categoryPoolDbname, CacheConfiguration cacheConfiguration) {
      try {
         synchronized (dbVsPoolName) {
            if (!dbVsPoolName.containsKey(cacheConfiguration.getDb())) {
               com.zoho.cache.cg.RedisConnectionPoolHandler.initialize(
                  categoryPoolDbname,
                  cacheConfiguration.getMaxTotal(),
                  cacheConfiguration.getReadTimeoutInMilliSeconds(),
                  cacheConfiguration.getDb(),
                  cacheConfiguration.getConnectionTimeoutInMilliSeconds(),
                  cacheConfiguration.getMaxWaitTimeinMilliSeconds()
               );
               dbVsPoolName.put(cacheConfiguration.getDb(), categoryPoolDbname);
            }
         }
      } catch (Exception var5) {
         LOGGER.log(
            Level.SEVERE,
            "Exception in initializing redis connection pool handler for db ''{0}'' : {1}",
            new Object[]{cacheConfiguration.getDb(), var5.getMessage()}
         );
      }
   }

   private static void initRedisCategoryPoolname(String categoryPoolname, CacheConfiguration cacheConfiguration) {
      try {
         synchronized (poolNamevsCategory) {
            if (!poolNamevsCategory.containsKey(categoryPoolname)) {
               RedisPoolConfig poolConfig = new RedisPoolConfig(
                  cacheConfiguration.getDb(),
                  cacheConfiguration.getMaxTotal(),
                  cacheConfiguration.getReadTimeoutInMilliSeconds(),
                  cacheConfiguration.getConnectionTimeoutInMilliSeconds(),
                  cacheConfiguration.getMaxWaitTimeinMilliSeconds()
               );
               com.zoho.cache.cg.RedisConnectionPoolHandler.initCategoryPoolname(categoryPoolname, cacheConfiguration.getCategory(), poolConfig);
               poolNamevsCategory.put(categoryPoolname, cacheConfiguration.getCategory());
            }
         }
      } catch (Exception var6) {
         LOGGER.log(
            Level.SEVERE,
            "Exception in initializing redis connection pool handler for category ''{0}'' and poolCategoryname ''{1}'': {2}",
            new Object[]{cacheConfiguration.getCategory(), categoryPoolname, var6.getMessage()}
         );
      }
   }

   public static Jedis getConnection(CacheConfiguration cacheConfiguration) {
      Jedis jedis = null;
      if (cacheConfiguration.getShard() != 0) {
         String categoryShardPoolDbname = cacheConfiguration.getPoolName()
            + "_"
            + cacheConfiguration.getCategory()
            + "_"
            + cacheConfiguration.getShard()
            + "_"
            + cacheConfiguration.getDb();

         try {
            if (!poolNamevsCategory.containsKey(categoryShardPoolDbname)) {
               initRedisCategoryPoolname(categoryShardPoolDbname, cacheConfiguration);
            }

            jedis = com.zoho.cache.cg.RedisConnectionPoolHandler.getRedisConnection(categoryShardPoolDbname, cacheConfiguration.getShard());
         } catch (Exception var5) {
            LOGGER.log(
               Level.SEVERE,
               "Exception in getting redis pool ''{0}'' connection. Category : {1}. Shard : {2}. Error-msg: {3}",
               new Object[]{categoryShardPoolDbname, cacheConfiguration.getCategory(), cacheConfiguration.getShard(), var5.getMessage()}
            );
         }
      } else {
         String categoryPoolDbname = cacheConfiguration.getPoolName() + "_" + cacheConfiguration.getCategory() + "_" + cacheConfiguration.getDb();

         try {
            if (!dbVsPoolName.containsKey(cacheConfiguration.getDb())) {
               initRedisConnectionPoolHandler(categoryPoolDbname, cacheConfiguration);
            }

            jedis = com.zoho.cache.cg.RedisConnectionPoolHandler.getRedisConnection(dbVsPoolName.get(cacheConfiguration.getDb()));
         } catch (Exception var4) {
            LOGGER.log(
               Level.SEVERE,
               "Exception in getting redis pool ''{0}'' connection. Db : {1}. Error-msg: {2}",
               new Object[]{categoryPoolDbname, cacheConfiguration.getDb(), var4.getMessage()}
            );
         }
      }

      return jedis;
   }

   public static Jedis getConnection() {
      Jedis jedis = null;

      try {
         jedis = com.zoho.cache.cg.RedisConnectionPoolHandler.getRedisConnection();
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception in getting default redis pool connection : {0}", new Object[]{var2.getMessage()});
      }

      return jedis;
   }
}
