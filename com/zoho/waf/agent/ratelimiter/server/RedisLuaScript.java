package com.zoho.waf.agent.ratelimiter.server;

import com.zoho.waf.core.util.StreamUtil;
import com.zoho.waf.util.WAFCommonUtil;
import redis.clients.jedis.Jedis;

public class RedisLuaScript {
   public static final RedisLuaScript ROLLING_WINDOW_VALIDATOR_SCRIPT_PATH = new RedisLuaScript("lua/RollingWindowValidatorScript.lua");
   public static final RedisLuaScript SLIDING_WINDOW_VALIDATION_SCRIPT_PATH = new RedisLuaScript("lua/SlidingWindowValidatorScript.lua");
   public static final RedisLuaScript LIVE_WINDOW_ACCESS_ENTER_HANDLER_SCRIPT_PATH = new RedisLuaScript("lua/LiveWindowAccessEnterHandlerScript.lua");
   public static final RedisLuaScript LIVE_WINDOW_ACCESS_EXIT_HANDLER_SCRIPT_PATH = new RedisLuaScript("lua/LiveWindowAccessExitHandlerScript.lua");
   public static final RedisLuaScript LIVE_WINDOW_APP_SERVER_COUNT_CLEANER_SCRIPT_PATH = new RedisLuaScript("lua/LiveWindowAppServerCountCleanerScript.lua");
   private String path;
   private String scriptSha1Hash = null;

   public RedisLuaScript(String path) {
      this.path = path;
   }

   public String getScriptSha1Hash() {
      return this.scriptSha1Hash;
   }

   public String getScriptSha1Hash(Jedis jedis) {
      if (this.scriptSha1Hash == null || !jedis.scriptExists(this.scriptSha1Hash)) {
         String script = StreamUtil.convertInputStreamAsStringWithTrim(WAFCommonUtil.getResourceAsStream(RedisLuaScript.class, this.path));
         this.scriptSha1Hash = jedis.scriptLoad(script);
      }

      return this.scriptSha1Hash;
   }

   @Override
   public String toString() {
      StringBuilder strBuilder = new StringBuilder();
      strBuilder.append("ScriptSha1Hash: \"");
      strBuilder.append(this.scriptSha1Hash);
      strBuilder.append("\"");
      return strBuilder.append(".").toString();
   }
}
