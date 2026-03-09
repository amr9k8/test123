package com.zoho.waf.agent.ratelimiter.server;

import com.zoho.waf.util.RedisUtil;
import java.util.List;
import java.util.Map;
import redis.clients.jedis.exceptions.JedisException;

public class RedisCacheAPI {
   protected static void setValueWithExpireTimeInSeconds(String key, String value, long expireTimeInSeconds) throws JedisException {
      RedisUtil.setValueWithExpireTimeInSeconds(key, expireTimeInSeconds, value, 1);
   }

   protected static String getValue(String key) throws JedisException {
      return RedisUtil.getValue(key, 1);
   }

   protected static void deleteValue(String key) throws JedisException {
      RedisUtil.deleteValue(key, 1);
   }

   protected static long incrementAndGetValue(String key, long count) throws JedisException {
      return RedisUtil.incrementAndGetValue(key, count, 1);
   }

   protected static void setExpireTime(String key, long expireTimeInMilliSeconds) throws JedisException {
      RedisUtil.setExpireTime(key, expireTimeInMilliSeconds, 1);
   }

   protected static Object evalSHA(RedisLuaScript luaScript, int keyCount, String[] params) throws JedisException {
      return RedisUtil.evalSHA(luaScript, keyCount, params, 1);
   }

   protected static Object evalSHA(RedisLuaScript luaScript, List<String> keys, List<String> args) throws JedisException {
      return RedisUtil.evalSHA(luaScript, keys, args, 1);
   }

   protected static Map<String, String> getDataMap(String key) throws JedisException {
      return RedisUtil.getDataMap(key, 1);
   }
}
