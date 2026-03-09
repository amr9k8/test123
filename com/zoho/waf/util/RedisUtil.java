package com.zoho.waf.util;

import com.zoho.cache.cg.RedisConnectionPoolHandler;
import com.zoho.waf.agent.ratelimiter.server.RedisLuaScript;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.exceptions.JedisException;
import redis.clients.jedis.params.ScanParams;
import redis.clients.jedis.resps.ScanResult;

public class RedisUtil {
   private static final Logger LOGGER = Logger.getLogger(RedisUtil.class.getName());
   private static final String POOL_NAME_PREFIX = "WAF_REDIS_DB_";
   private static final int MAX_ACTIVE_CONNECTION = 10;
   private static final int READ_TIMEOUT = 200;
   public static final int WAF_SERVER_REDISDB_NUMBER = 1;
   public static final int AMW_REDISDB_NUMBER = 2;
   private static Map<Integer, String> dbVsPoolName = new HashMap<>();

   private static void initRedisConnectionPoolHandler(int db) {
      String poolName = "WAF_REDIS_DB_" + db;

      try {
         synchronized (dbVsPoolName) {
            if (!dbVsPoolName.containsKey(db)) {
               RedisConnectionPoolHandler.initialize(poolName, 10, 200, db);
               dbVsPoolName.put(db, poolName);
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in initializing redis connection pool handler for db ''{0}'' : {1}", new Object[]{db, var5.getMessage()});
      }
   }

   private static Jedis getConnection(int db) {
      Jedis jedis = null;

      try {
         if (!dbVsPoolName.containsKey(db)) {
            initRedisConnectionPoolHandler(db);
         }

         jedis = RedisConnectionPoolHandler.getRedisConnection(dbVsPoolName.get(db));
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception in getting redis pool ''{0}'' connection : {1}", new Object[]{dbVsPoolName.get(db), var3.getMessage()});
      }

      return jedis;
   }

   private static Jedis getConnection() {
      Jedis jedis = null;

      try {
         jedis = RedisConnectionPoolHandler.getRedisConnection();
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception in getting default redis pool connection : {0}", new Object[]{var2.getMessage()});
      }

      return jedis;
   }

   public static String getInfo() {
      Jedis jedis = null;
      String info = null;

      try {
         jedis = getConnection();
         if (isValid(jedis)) {
            return jedis.info();
         }
      } catch (JedisException var6) {
         LOGGER.log(Level.SEVERE, "JedisException occurred while performing the operation ''INFO''. Error-msg: {0}", new Object[]{var6.getMessage()});
         throw var6;
      } finally {
         if (isValid(jedis)) {
            RedisConnectionPoolHandler.returnRedis(jedis);
         }
      }

      return info;
   }

   public static String getValue(String key, int db) throws JedisException {
      Jedis jedis = null;
      String value = null;

      String e;
      try {
         jedis = getConnection(db);
         if (!isValid(jedis) || !jedis.exists(key)) {
            return value;
         }

         value = jedis.get(key);
         e = value;
      } catch (JedisException var8) {
         LOGGER.log(Level.SEVERE, "JedisException occurred while performing the operation ''GET''. Error-msg: {0}", new Object[]{var8.getMessage()});
         throw var8;
      } finally {
         if (isValid(jedis)) {
            RedisConnectionPoolHandler.returnRedis(jedis);
         }
      }

      return e;
   }

   public static long incrementAndGetValue(String key, long count, int db) throws JedisException {
      Jedis jedis = null;
      long value = -1L;

      try {
         jedis = getConnection(db);
         if (isValid(jedis)) {
            return jedis.incrBy(key, count);
         }
      } catch (JedisException var12) {
         LOGGER.log(Level.SEVERE, "JedisException occurred while performing the operation ''INCRBY''. Error-msg: {0}", new Object[]{var12.getMessage()});
         throw var12;
      } finally {
         if (isValid(jedis)) {
            RedisConnectionPoolHandler.returnRedis(jedis);
         }
      }

      return value;
   }

   public static Set<String> getKeys(String pattern, int db) throws JedisException {
      Jedis jedis = null;
      Set<String> value = new HashSet<>();
      int scanCount = 100;

      Object var8;
      try {
         jedis = getConnection(db);
         if (!isValid(jedis)) {
            return value;
         }

         ScanParams scanParams = new ScanParams().match(pattern).count(scanCount);
         String cursor = ScanParams.SCAN_POINTER_START;

         ScanResult<String> scanResult;
         do {
            scanResult = jedis.scan(cursor, scanParams);
            cursor = scanResult.getCursor();
            value.addAll(scanResult.getResult());
         } while (!scanResult.isCompleteIteration());

         var8 = value;
      } catch (JedisException var12) {
         LOGGER.log(Level.SEVERE, "JedisException occurred while performing the operation ''KEYS''. Error-msg: {0}", new Object[]{var12.getMessage()});
         throw var12;
      } finally {
         if (isValid(jedis)) {
            RedisConnectionPoolHandler.returnRedis(jedis);
         }
      }

      return (Set<String>)var8;
   }

   public static void setValueWithExpireTimeInSeconds(String key, long expireTimeInSeconds, String value, int db) throws JedisException {
      Jedis jedis = null;

      try {
         jedis = getConnection(db);
         if (isValid(jedis)) {
            jedis.setex(key, expireTimeInSeconds, value);
         }
      } catch (JedisException var10) {
         LOGGER.log(Level.SEVERE, "JedisException occurred while performing the operation ''SETEX''. Error-msg: {0}", new Object[]{var10.getMessage()});
         throw var10;
      } finally {
         if (isValid(jedis)) {
            RedisConnectionPoolHandler.returnRedis(jedis);
         }
      }
   }

   public static void setExpireTime(String key, long expireTimeInMilliSeconds, int db) throws JedisException {
      Jedis jedis = null;

      try {
         jedis = getConnection(db);
         if (isValid(jedis)) {
            jedis.pexpire(key, expireTimeInMilliSeconds);
         }
      } catch (JedisException var9) {
         LOGGER.log(Level.SEVERE, "JedisException occurred while performing the operation ''PEXPIREAT''. Error-msg: {0}", new Object[]{var9.getMessage()});
         throw var9;
      } finally {
         if (isValid(jedis)) {
            RedisConnectionPoolHandler.returnRedis(jedis);
         }
      }
   }

   public static Long getExpiryTime(String key, int db) throws JedisException {
      Jedis jedis = null;

      Long e;
      try {
         jedis = getConnection(db);
         if (!isValid(jedis) || !jedis.exists(key)) {
            return -1L;
         }

         e = jedis.ttl(key);
      } catch (JedisException var7) {
         LOGGER.log(Level.SEVERE, "JedisException occurred while performing the operation ''TTL''. Error-msg: {0}", new Object[]{var7.getMessage()});
         throw var7;
      } finally {
         if (isValid(jedis)) {
            RedisConnectionPoolHandler.returnRedis(jedis);
         }
      }

      return e;
   }

   public static Long deleteValue(String key, int db) throws JedisException {
      Jedis jedis = null;
      Long response = 0L;

      try {
         jedis = getConnection(db);
         if (isValid(jedis)) {
            response = jedis.del(key);
            LOGGER.log(Level.INFO, "key : {0} , delete response : {1}", new Object[]{key, response});
         }
      } catch (JedisException var8) {
         LOGGER.log(Level.SEVERE, "JedisException occurred while performing the operation ''DEL''. Error-msg: {0}", new Object[]{var8.getMessage()});
         throw var8;
      } finally {
         if (isValid(jedis)) {
            RedisConnectionPoolHandler.returnRedis(jedis);
         }
      }

      return response;
   }

   public static Object evalSHA(RedisLuaScript luaScript, int keyCount, String[] params, int db) throws JedisException {
      if (luaScript == null) {
         LOGGER.log(Level.WARNING, "Null Lua script not sent to Redis");
         return null;
      } else {
         Jedis jedis = null;
         Object info = null;

         try {
            jedis = getConnection(db);
            if (isValid(jedis) && luaScript.getScriptSha1Hash(jedis) != null) {
               info = jedis.evalsha(luaScript.getScriptSha1Hash(jedis), keyCount, params);
            }
         } catch (JedisException var10) {
            LOGGER.log(Level.SEVERE, "JedisException occurred while performing the operation ''evalsha''. Error-msg: {0}", new Object[]{var10.getMessage()});
            throw var10;
         } finally {
            if (isValid(jedis)) {
               RedisConnectionPoolHandler.returnRedis(jedis);
            }
         }

         return info;
      }
   }

   public static Object evalSHA(RedisLuaScript luaScript, List<String> keys, List<String> args, int db) throws JedisException {
      if (luaScript == null) {
         LOGGER.log(Level.WARNING, "Null Lua script not sent to Redis");
         return null;
      } else {
         Jedis jedis = null;
         Object info = null;

         try {
            jedis = getConnection(db);
            if (isValid(jedis) && luaScript.getScriptSha1Hash(jedis) != null) {
               info = jedis.evalsha(luaScript.getScriptSha1Hash(jedis), keys, args);
            }
         } catch (JedisException var10) {
            LOGGER.log(Level.SEVERE, "JedisException occurred while performing the operation ''evalsha''. Error-msg: {0}", new Object[]{var10.getMessage()});
            throw var10;
         } finally {
            if (isValid(jedis)) {
               RedisConnectionPoolHandler.returnRedis(jedis);
            }
         }

         return info;
      }
   }

   public static Map<String, String> getDataMap(String key, int db) throws JedisException {
      if (key == null) {
         LOGGER.log(Level.WARNING, "Null key not sent to Redis");
         return null;
      } else {
         Jedis jedis = null;

         Map e;
         try {
            jedis = getConnection(db);
            if (!isValid(jedis)) {
               return null;
            }

            e = jedis.hgetAll(key);
         } catch (JedisException var7) {
            LOGGER.log(Level.SEVERE, "JedisException occurred while performing the operation ''HGETALL''. Error-msg: {0}", new Object[]{var7.getMessage()});
            throw var7;
         } finally {
            if (isValid(jedis)) {
               RedisConnectionPoolHandler.returnRedis(jedis);
            }
         }

         return e;
      }
   }

   protected static boolean isValid(Object value) {
      return value != null && !value.equals("null") && !value.equals("");
   }

   public static void execute(Consumer<Jedis> consumer) {
      Jedis jedis = null;

      try {
         jedis = getConnection();
         if (isValid(jedis)) {
            consumer.accept(jedis);
         }
      } catch (JedisException var6) {
         LOGGER.log(Level.SEVERE, "JedisException occurred while performing the operation of consumer. Error-msg: {0}", new Object[]{var6.getMessage()});
         throw var6;
      } finally {
         if (isValid(jedis)) {
            RedisConnectionPoolHandler.returnRedis(jedis);
         }
      }
   }
}
