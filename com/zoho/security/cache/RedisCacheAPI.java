package com.zoho.security.cache;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.exceptions.JedisException;

public class RedisCacheAPI {
   private static final Logger LOGGER = Logger.getLogger(RedisCacheAPI.class.getName());

   private RedisCacheAPI() {
   }

   public static Jedis getConnection(Jedis jedis, CacheConfiguration cacheConfiguration) {
      if (cacheConfiguration.isSasDependant() && cacheConfiguration.isAppTeamCluster()) {
         jedis = RedisUtil.getConnection(cacheConfiguration);
      } else {
         jedis = RedisConnectionPoolHandler.getJedisObjFromJedisPool(cacheConfiguration);
      }

      return jedis;
   }

   public static String getData(String key, CacheConfiguration cacheConfiguration) throws JedisException {
      if (key == null) {
         LOGGER.log(Level.WARNING, "Null key not sent to Redis");
         return null;
      } else {
         Jedis jedis = null;

         String e;
         try {
            jedis = getConnection(jedis, cacheConfiguration);
            e = jedis.get(key);
         } catch (JedisException var7) {
            LOGGER.log(
               Level.SEVERE,
               "JedisException occurred while performing the operation ''GET''. Error-msg: {0}, Cause: {1}",
               new Object[]{var7.getMessage(), var7.getCause()}
            );
            throw var7;
         } finally {
            returnJedis(jedis, cacheConfiguration);
         }

         return e;
      }
   }

   public static void setData(String key, String value, CacheConfiguration cacheConfiguration) throws JedisException {
      if (key == null) {
         LOGGER.log(Level.WARNING, "Null key not sent to Redis");
      } else {
         Jedis jedis = null;

         try {
            jedis = getConnection(jedis, cacheConfiguration);
            jedis.set(key, value);
         } catch (JedisException var8) {
            LOGGER.log(
               Level.SEVERE,
               "JedisException occurred while performing the operation ''SET''. Error-msg: {0}, Cause: {1}",
               new Object[]{var8.getMessage(), var8.getCause()}
            );
            throw var8;
         } finally {
            returnJedis(jedis, cacheConfiguration);
         }
      }
   }

   public static void setDataWithExpireTime(String key, String value, long expireTimeInSeconds, CacheConfiguration cacheConfiguration) throws JedisException {
      if (key == null) {
         LOGGER.log(Level.WARNING, "Null key not sent to Redis");
      } else {
         Jedis jedis = null;

         try {
            jedis = getConnection(jedis, cacheConfiguration);
            jedis.setex(key, expireTimeInSeconds, value);
         } catch (JedisException var10) {
            LOGGER.log(
               Level.SEVERE,
               "JedisException occurred while performing the operation ''SETEX''. Error-msg: {0}, Cause: {1}",
               new Object[]{var10.getMessage(), var10.getCause()}
            );
            throw var10;
         } finally {
            returnJedis(jedis, cacheConfiguration);
         }
      }
   }

   public static long incrementAndGetValue(String key, long count, CacheConfiguration cacheConfiguration) throws JedisException {
      if (key == null) {
         LOGGER.log(Level.WARNING, "Null key not sent to Redis");
         return -1L;
      } else {
         Jedis jedis = null;

         long e;
         try {
            jedis = getConnection(jedis, cacheConfiguration);
            e = jedis.incrBy(key, count);
         } catch (JedisException var10) {
            LOGGER.log(
               Level.SEVERE,
               "JedisException occurred while performing the operation ''INCRBY''. Error-msg: {0}, Cause: {1}",
               new Object[]{var10.getMessage(), var10.getCause()}
            );
            throw var10;
         } finally {
            returnJedis(jedis, cacheConfiguration);
         }

         return e;
      }
   }

   public static long pexpireAt(String key, long millisecondsTimestamp, CacheConfiguration cacheConfiguration) {
      if (key == null) {
         LOGGER.log(Level.WARNING, "Null key not sent to Redis");
         return -1L;
      } else {
         Jedis jedis = null;

         long e;
         try {
            jedis = getConnection(jedis, cacheConfiguration);
            e = jedis.pexpire(key, millisecondsTimestamp);
         } catch (JedisException var10) {
            LOGGER.log(
               Level.SEVERE,
               "JedisException occurred while performing the operation ''PEXPIREAT''. Error-msg: {0}, Cause: {1}",
               new Object[]{var10.getMessage(), var10.getCause()}
            );
            throw var10;
         } finally {
            returnJedis(jedis, cacheConfiguration);
         }

         return e;
      }
   }

   public static void removeData(String key, CacheConfiguration cacheConfiguration) throws JedisException {
      if (key == null) {
         LOGGER.log(Level.WARNING, "Null key not sent to Redis");
      } else {
         Jedis jedis = null;

         try {
            jedis = getConnection(jedis, cacheConfiguration);
            jedis.del(key);
         } catch (JedisException var7) {
            LOGGER.log(
               Level.SEVERE,
               "JedisException occurred while performing the operation ''DEL''. Error-msg: {0}, Cause: {1}",
               new Object[]{var7.getMessage(), var7.getCause()}
            );
            throw var7;
         } finally {
            returnJedis(jedis, cacheConfiguration);
         }
      }
   }

   public static Map<String, String> getDataMap(String key, CacheConfiguration cacheConfiguration) throws JedisException {
      if (key == null) {
         LOGGER.log(Level.WARNING, "Null key not sent to Redis");
         return null;
      } else {
         Jedis jedis = null;

         Map e;
         try {
            jedis = getConnection(jedis, cacheConfiguration);
            e = jedis.hgetAll(key);
         } catch (JedisException var7) {
            LOGGER.log(
               Level.SEVERE,
               "JedisException occurred while performing the operation ''HGETALL''. Error-msg: {0}, Cause: {1}",
               new Object[]{var7.getMessage(), var7.getCause()}
            );
            throw var7;
         } finally {
            returnJedis(jedis, cacheConfiguration);
         }

         return e;
      }
   }

   public static String getDataFromMap(String key, String field, CacheConfiguration cacheConfiguration) throws JedisException {
      if (key == null) {
         LOGGER.log(Level.WARNING, "Null key not sent to Redis");
         return null;
      } else {
         Jedis jedis = null;

         String e;
         try {
            jedis = getConnection(jedis, cacheConfiguration);
            e = jedis.hget(key, field);
         } catch (JedisException var8) {
            LOGGER.log(
               Level.SEVERE,
               "JedisException occurred while performing the operation ''HGET''. Error-msg: {0}, Cause: {1}",
               new Object[]{var8.getMessage(), var8.getCause()}
            );
            throw var8;
         } finally {
            returnJedis(jedis, cacheConfiguration);
         }

         return e;
      }
   }

   public static void putDatumIntoMap(String key, String field, String value, CacheConfiguration cacheConfiguration) throws JedisException {
      if (key == null) {
         LOGGER.log(Level.WARNING, "Null key not sent to Redis");
      } else {
         Jedis jedis = null;

         try {
            jedis = getConnection(jedis, cacheConfiguration);
            jedis.hset(key, field, value);
         } catch (JedisException var9) {
            LOGGER.log(
               Level.SEVERE,
               "JedisException occurred while performing the operation ''HSET''. Error-msg: {0}, Cause: {1}",
               new Object[]{var9.getMessage(), var9.getCause()}
            );
            throw var9;
         } finally {
            returnJedis(jedis, cacheConfiguration);
         }
      }
   }

   public static void putDataIntoMap(String key, Map<String, String> dataMap, CacheConfiguration cacheConfiguration) throws JedisException {
      if (key == null) {
         LOGGER.log(Level.WARNING, "Null key not sent to Redis");
      } else {
         Jedis jedis = null;

         try {
            jedis = getConnection(jedis, cacheConfiguration);
            jedis.hmset(key, dataMap);
         } catch (JedisException var8) {
            LOGGER.log(
               Level.SEVERE,
               "JedisException occurred while performing the operation ''HSET''. Error-msg: {0}, Cause: {1}",
               new Object[]{var8.getMessage(), var8.getCause()}
            );
            throw var8;
         } finally {
            returnJedis(jedis, cacheConfiguration);
         }
      }
   }

   public static long putDataIntoMapIfNotExists(String key, String field, String value, CacheConfiguration cacheConfiguration) throws JedisException {
      if (key != null && field != null) {
         Jedis jedis = null;

         long e;
         try {
            jedis = getConnection(jedis, cacheConfiguration);
            e = jedis.hsetnx(key, field, value);
         } catch (JedisException var10) {
            LOGGER.log(
               Level.SEVERE,
               "JedisException occurred while performing the operation ''HSET''. Error-msg: {0}, Cause: {1}",
               new Object[]{var10.getMessage(), var10.getCause()}
            );
            throw var10;
         } finally {
            returnJedis(jedis, cacheConfiguration);
         }

         return e;
      } else {
         LOGGER.log(Level.WARNING, "Null key/field not sent to Redis");
         return -1L;
      }
   }

   public static long addDataIntoSet(String key, String[] members, CacheConfiguration cacheConfiguration) throws JedisException {
      if (key == null) {
         LOGGER.log(Level.WARNING, "Null key not sent to Redis");
         return -1L;
      } else {
         Jedis jedis = null;

         long e;
         try {
            jedis = getConnection(jedis, cacheConfiguration);
            e = jedis.sadd(key, members);
         } catch (JedisException var9) {
            LOGGER.log(
               Level.SEVERE,
               "JedisException occurred while performing the operation ''SADD''. Error-msg: {0}, Cause: {1}",
               new Object[]{var9.getMessage(), var9.getCause()}
            );
            throw var9;
         } finally {
            returnJedis(jedis, cacheConfiguration);
         }

         return e;
      }
   }

   public static Set<String> getDataSet(String key, CacheConfiguration cacheConfiguration) throws JedisException {
      if (key == null) {
         LOGGER.log(Level.WARNING, "Null key not sent to Redis");
         return null;
      } else {
         Jedis jedis = null;

         Set e;
         try {
            jedis = getConnection(jedis, cacheConfiguration);
            e = jedis.smembers(key);
         } catch (JedisException var7) {
            LOGGER.log(
               Level.SEVERE,
               "JedisException occurred while performing the operation ''SMEMBERS''. Error-msg: {0}, Cause: {1}",
               new Object[]{var7.getMessage(), var7.getCause()}
            );
            throw var7;
         } finally {
            returnJedis(jedis, cacheConfiguration);
         }

         return e;
      }
   }

   public static long removeDataFromSet(String key, String[] members, CacheConfiguration cacheConfiguration) throws JedisException {
      if (key == null) {
         LOGGER.log(Level.WARNING, "Null key not sent to Redis");
         return -1L;
      } else {
         Jedis jedis = null;

         long e;
         try {
            jedis = getConnection(jedis, cacheConfiguration);
            e = jedis.srem(key, members);
         } catch (JedisException var9) {
            LOGGER.log(
               Level.SEVERE,
               "JedisException occurred while performing the operation ''SREM''. Error-msg: {0}, Cause: {1}",
               new Object[]{var9.getMessage(), var9.getCause()}
            );
            throw var9;
         } finally {
            returnJedis(jedis, cacheConfiguration);
         }

         return e;
      }
   }

   public static Object evalSHA(RedisLuaScript luaScript, int keyCount, String[] params, CacheConfiguration cacheConfiguration) throws JedisException {
      if (luaScript != null && luaScript.getScript() != null) {
         Jedis jedis = null;

         Object e;
         try {
            jedis = getConnection(jedis, cacheConfiguration);
            e = jedis.evalsha(luaScript.getScriptSha1Hash(jedis), keyCount, params);
         } catch (JedisException var9) {
            LOGGER.log(
               Level.SEVERE,
               "JedisException occurred while performing the operation ''evalsha''. Error-msg: {0}, Cause: {1}",
               new Object[]{var9.getMessage(), var9.getCause()}
            );
            throw var9;
         } finally {
            returnJedis(jedis, cacheConfiguration);
         }

         return e;
      } else {
         LOGGER.log(Level.WARNING, "Null Lua script not sent to Redis");
         return null;
      }
   }

   public static Object evalSHA(RedisLuaScript luaScript, List<String> keys, List<String> args, CacheConfiguration cacheConfiguration) {
      if (luaScript != null && luaScript.getScript() != null) {
         Jedis jedis = null;

         Object e;
         try {
            jedis = getConnection(jedis, cacheConfiguration);
            e = jedis.evalsha(luaScript.getScriptSha1Hash(jedis), keys, args);
         } catch (JedisException var9) {
            LOGGER.log(
               Level.SEVERE,
               "JedisException occurred while performing the operation ''evalsha''. Error-msg: {0}, Cause: {1}",
               new Object[]{var9.getMessage(), var9.getCause()}
            );
            throw var9;
         } finally {
            returnJedis(jedis, cacheConfiguration);
         }

         return e;
      } else {
         LOGGER.log(Level.WARNING, "Null Lua script not sent to Redis");
         return null;
      }
   }

   public static String ping(CacheConfiguration cacheConfiguration) {
      Jedis jedis = null;

      String e;
      try {
         jedis = getConnection(jedis, cacheConfiguration);
         e = jedis.ping();
      } catch (JedisException var6) {
         LOGGER.log(
            Level.SEVERE,
            "JedisException occurred while performing the operation ''ping''. Error-msg: {0}, Cause: {1}",
            new Object[]{var6.getMessage(), var6.getCause()}
         );
         throw var6;
      } finally {
         returnJedis(jedis, cacheConfiguration);
      }

      return e;
   }

   private static void returnJedis(Jedis jedis, CacheConfiguration cacheConfiguration) {
      if (!cacheConfiguration.isSasDependant() || !cacheConfiguration.isAppTeamCluster()) {
         RedisConnectionPoolHandler.returnJedisObjToPool(jedis, cacheConfiguration);
      } else if (isValid(jedis)) {
         com.zoho.cache.cg.RedisConnectionPoolHandler.returnRedis(jedis);
      }
   }

   private static boolean isValid(Object value) {
      return value != null && !value.equals("null") && !value.equals("");
   }
}
