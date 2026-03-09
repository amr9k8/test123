package com.adventnet.iam.security;

import com.zoho.security.dos.Util;
import com.zoho.waf.util.StringUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.w3c.dom.Element;

public class ThrottlesRule {
   private static final Logger LOGGER = Logger.getLogger(ThrottlesRule.class.getName());
   private String name;
   private final ThrottlesRule.Windows window;
   private ThrottlesRule.Scopes scope;
   private String key;
   private String timeLogIntervalDurationStr;
   private HashMap<ThrottlesRule.KeyType, List<String>> keyMap = null;
   private TreeMap<Long, ThrottleRule> throttleRuleMap = null;
   private boolean hasDynamicKey;
   private boolean dynamicThrottle;
   private boolean creditBasedThrottle;
   private int throttlesRuleCreditScore;
   private List<String> serviceScopeThrottleRulesAsList = null;
   private ThrottlesRule.RollingWindowInfo rollingWindowInfo = null;
   private boolean enableLockInfoCache = false;
   private double scaleFactorLockInfoBlock = 0.0;
   private boolean enableRedisUpdateConfig = false;
   private int redisCacheUpdateTimeFactor = 10;
   private int redisCacheUpdateCountFactor = 10;
   private long redisCacheUpdateTimeInMillis = -1L;
   private long redisCacheUpdateCountLimit = -1L;
   private String shardType = ThrottlesRule.UserKeysName.ZUID.name();

   public ThrottlesRule(ThrottlesRule.Windows window) {
      this(window, null);
   }

   public ThrottlesRule(ThrottlesRule.Windows window, ThrottlesRule.Scopes scope) {
      this(window, scope, null);
   }

   public ThrottlesRule(ThrottlesRule.Windows window, ThrottlesRule.Scopes scope, String key) {
      this(window, scope, key, null, false, null);
   }

   public ThrottlesRule(ThrottlesRule.Windows window, ThrottlesRule.Scopes scope, String key, String name, boolean enableDynamicThrottle) {
      this(window, scope, key, name, enableDynamicThrottle, null);
   }

   public ThrottlesRule(
      ThrottlesRule.Windows window, ThrottlesRule.Scopes scope, String key, String name, boolean enableDynamicThrottle, String timeLogIntervalDuration
   ) {
      this.window = window;
      this.scope = scope;
      this.key = key;
      this.dynamicThrottle = enableDynamicThrottle;
      this.timeLogIntervalDurationStr = timeLogIntervalDuration;
      if (SecurityUtil.isValid(name)) {
         this.name = name;
      }

      if (Util.isValidString(key)) {
         this.parseKey();
      }

      this.validateThrottlesRule();
   }

   ThrottlesRule(Element throttlesEle) {
      this(
         ThrottlesRule.Windows.valueOf(throttlesEle.getAttribute(ThrottlesRule.Attributes.WINDOW.getAttributeName())),
         ThrottlesRule.Scopes.valueOf(throttlesEle.getAttribute(ThrottlesRule.Attributes.SCOPE.getAttributeName())),
         throttlesEle.getAttribute(ThrottlesRule.Attributes.KEY.getAttributeName()),
         throttlesEle.getAttribute(ThrottlesRule.Attributes.NAME.getAttributeName()),
         "true".equals(throttlesEle.getAttribute(ThrottlesRule.Attributes.DYNAMIC_THROTTLE.getAttributeName())),
         throttlesEle.getAttribute(ThrottlesRule.Attributes.TIMELOGINTERVALDURATION.getAttributeName())
      );
      if (!Util.isValidString(this.key)) {
         throw new RuntimeException("The null/empty throttle key value is not allowed.");
      } else {
         this.creditBasedThrottle = "true".equals(throttlesEle.getAttribute(ThrottlesRule.Attributes.CREDIT_BASED_THROTTLE.getAttributeName()));
         String throttlesRuleCreditScore = throttlesEle.getAttribute(ThrottlesRule.Attributes.THROTTLES_RULE_CREDIT_SCORE.getAttributeName());
         if (SecurityUtil.isValid(throttlesRuleCreditScore)) {
            this.setThrottlesRuleCreditScore(Integer.valueOf(throttlesRuleCreditScore));
         }

         if (Util.isValidString(throttlesEle.getAttribute(ThrottlesRule.Attributes.SHARD_TYPE.getAttributeName()))) {
            this.shardType = StringUtil.toUpperCase(throttlesEle.getAttribute(ThrottlesRule.Attributes.SHARD_TYPE.getAttributeName()));
         }

         this.validateLockInfoCacheConfig(throttlesEle);
         this.initRedisCacheUpdateConfig(throttlesEle);
         this.initThrottleRule(throttlesEle);
      }
   }

   private void initRedisCacheUpdateConfig(Element throttlesEle) {
      this.enableRedisUpdateConfig = "true".equals(throttlesEle.getAttribute(ThrottlesRule.Attributes.ENABLE_REDIS_UPDATE_CONFIG.getAttributeName()));
      if (this.enableRedisUpdateConfig && this.scope == ThrottlesRule.Scopes.SERVICE && this.window == ThrottlesRule.Windows.FIXED) {
         this.redisCacheUpdateCountFactor = SecurityUtil.getInt(throttlesEle.getAttribute(ThrottlesRule.Attributes.REDIS_CACHE_COUNT_FACTOR.getAttributeName()));
         this.redisCacheUpdateTimeFactor = SecurityUtil.getInt(throttlesEle.getAttribute(ThrottlesRule.Attributes.REDIS_CACHE_TIME_FACTOR.getAttributeName()));
         this.redisCacheUpdateCountLimit = SecurityUtil.getInt(throttlesEle.getAttribute(ThrottlesRule.Attributes.REDIS_CACHE_COUNT_LIMIT.getAttributeName()));
         this.redisCacheUpdateTimeInMillis = SecurityUtil.getInt(
            throttlesEle.getAttribute(ThrottlesRule.Attributes.REDIS_CACHE_TIME_INTERVAL.getAttributeName())
         );
      }
   }

   private void validateLockInfoCacheConfig(Element throttlesEle) {
      if (this.scope != ThrottlesRule.Scopes.SERVICE
         && this.window != ThrottlesRule.Windows.FIXED
         && this.window != ThrottlesRule.Windows.SLIDING
         && Util.isValidString(throttlesEle.getAttribute(ThrottlesRule.Attributes.ENABLE_LOCKINFO_CACHE.getAttributeName()))) {
         throw new RuntimeException("The 'enable-lockinfo-cache' is only supported for SERVICE scope and FIXED/SLIDING window.");
      } else {
         this.enableLockInfoCache = "true".equals(throttlesEle.getAttribute(ThrottlesRule.Attributes.ENABLE_LOCKINFO_CACHE.getAttributeName()));
         if (Util.isValidString(throttlesEle.getAttribute(ThrottlesRule.Attributes.SCALEFACTOR_LOCKINFO_BLOCK.getAttributeName()))) {
            if (this.scope != ThrottlesRule.Scopes.SERVICE || this.window != ThrottlesRule.Windows.SLIDING) {
               throw new RuntimeException(
                  "The 'scalefactor-lockinfo-cache' is only supported when enable-lockinfo-cache is enabled for SERVICE scope and SLIDING window."
               );
            }

            this.scaleFactorLockInfoBlock = SecurityUtil.getDouble(
               throttlesEle.getAttribute(ThrottlesRule.Attributes.SCALEFACTOR_LOCKINFO_BLOCK.getAttributeName())
            );
         }
      }
   }

   private void validateThrottlesRule() {
      if ((this.hasDynamicKey || this.isDynamicThrottleEnabled()) && this.name == null) {
         throw new RuntimeException("The 'name' attribute is mandatory for throttles rule when it has 'url.dynamic_key' or 'dynamic-throttle'.");
      } else {
         if (this.window == ThrottlesRule.Windows.ROLLING) {
            this.rollingWindowInfo = new ThrottlesRule.RollingWindowInfo();
            if (Util.isValidString(this.timeLogIntervalDurationStr)) {
               this.rollingWindowInfo.setTimeLogIntervalDuration(Util.getTimeInMillis(this.timeLogIntervalDurationStr));
               if (this.rollingWindowInfo.getTimeLogIntervalDuration() < 1L) {
                  throw new RuntimeException(
                     "The 'time-log-interval-duration' value is must be >= 1 milliseconds. Invalid value: '" + this.timeLogIntervalDurationStr + "'."
                  );
               }
            }
         } else if (Util.isValidString(this.timeLogIntervalDurationStr)) {
            throw new RuntimeException("The 'time-log-interval-duration' is only supported for ROLLING window.");
         }
      }
   }

   public static ThrottlesRule createDynamicThrottlesRule(ThrottlesRule throttlesRule) {
      return new ThrottlesRule(
         throttlesRule.getWindow(),
         throttlesRule.getScope(),
         throttlesRule.getKey(),
         throttlesRule.getName(),
         throttlesRule.isDynamicThrottleEnabled(),
         throttlesRule.getTimeLogIntervalDurationStr()
      );
   }

   private void initThrottleRule(Element throttlesEle) throws RuntimeException {
      List<Element> throttleElements = RuleSetParser.getChildNodesByTagName(throttlesEle, "throttle");

      try {
         if (!SecurityUtil.isValidList(throttleElements)) {
            throw new RuntimeException("The <throttles> element must has at least one <throttle> element");
         } else {
            for (Element throttleEle : throttleElements) {
               ThrottleRule throttle = ThrottleRule.createThrottleRule(throttleEle, this.window);
               this.addThrottle(throttle);
            }
         }
      } catch (RuntimeException var6) {
         LOGGER.log(Level.SEVERE, "SecurityMisConfiguration in parsing <throttle> element. The <throttles> rule info: {0}", new Object[]{this.toString()});
         throw var6;
      }
   }

   public ThrottlesRule addThrottle(ThrottleRule throttle) {
      if (throttle == null) {
         return this;
      } else {
         if (this.throttleRuleMap == null) {
            this.throttleRuleMap = new TreeMap<>();
         }

         if (this.throttleRuleMap.containsKey(throttle.getDuration())) {
            throw new RuntimeException("The throttle with the duration \"" + throttle.getDuration() + "\"is already exist.");
         } else if (this.window != throttle.getWindow()) {
            throw new RuntimeException("Should not add different throttle window rule");
         } else if (this.window == ThrottlesRule.Windows.LIVE && this.throttleRuleMap.size() > 1) {
            throw new RuntimeException("If throttles 'window' is 'LIVE', then shouldn't configure more than one throttle element.");
         } else {
            if (this.window == ThrottlesRule.Windows.ROLLING) {
               this.rollingWindowInfo.updateMaxDuration(throttle.getDuration());
            }

            this.throttleRuleMap.put(throttle.getDuration(), throttle);
            return this;
         }
      }
   }

   void addThrottleRules(List<ThrottleRule> throttleRuleList) {
      if (throttleRuleList != null) {
         for (ThrottleRule throttleRule : throttleRuleList) {
            this.addThrottle(throttleRule);
         }
      }
   }

   private void parseKey() {
      for (String keys : this.key.split("\\+")) {
         String[] splittedKey = keys.split("\\.", 2);

         try {
            ThrottlesRule.KeyType type = ThrottlesRule.KeyType.valueOf(StringUtil.toUpperCase(splittedKey[0]));
            String name = splittedKey[1];

            try {
               switch (type) {
                  case URL:
                     name = StringUtil.toUpperCase(name);
                     if (ThrottlesRule.URLKeysName.valueOf(name) == ThrottlesRule.URLKeysName.DYNAMIC_KEY) {
                        this.hasDynamicKey = true;
                     }

                     this.addKeyToMap(type, name);
                     break;
                  case PROXY:
                     name = StringUtil.toUpperCase(name);
                     ThrottlesRule.ProxyKeysName.valueOf(name);
                     this.addKeyToMap(type, name);
                     break;
                  case USER:
                     name = StringUtil.toUpperCase(name);
                     ThrottlesRule.UserKeysName.valueOf(name);
                     this.addKeyToMap(type, name);
                     break;
                  default:
                     this.addKeyToMap(type, name);
               }
            } catch (IllegalArgumentException var9) {
               throw new RuntimeException(
                  "The throttles \"key\" has a key-name \""
                     + name
                     + "\" is invalid. If the throttles key-type is \"user\", then the key-name should be any of \"remoteip\" or \"zuid\" or \"authtoken\" or \"oauthtoken\"."
               );
            }
         } catch (IllegalArgumentException var10) {
            throw new RuntimeException(
               "The throttles \"key\" has a key-type \""
                  + splittedKey[0]
                  + "\"' is invalid. The key-type should be any of the \"url\" or \"param\" or \"header\" or \"user\"."
            );
         }
      }
   }

   private void addKeyToMap(ThrottlesRule.KeyType type, String name) {
      if (this.keyMap == null) {
         this.keyMap = new HashMap<>();
      }

      List<String> keyList = this.keyMap.get(type);
      if (keyList == null) {
         keyList = new ArrayList<>();
      }

      keyList.add(name);
      this.keyMap.put(type, keyList);
   }

   public String getName() {
      return this.name;
   }

   public void disableDynamicThrottle() {
      this.dynamicThrottle = false;
   }

   public boolean isDynamicThrottleEnabled() {
      return this.dynamicThrottle;
   }

   public void enableCreditBasedThrottle() {
      this.creditBasedThrottle = true;
   }

   public boolean isCreditBasedThrottleEnabled() {
      return this.creditBasedThrottle;
   }

   public void setThrottlesRuleCreditScore(int throttlesRuleCreditScore) {
      this.throttlesRuleCreditScore = throttlesRuleCreditScore;
   }

   public int getThrottlesRuleCreditScore() {
      return this.throttlesRuleCreditScore;
   }

   public void enableLockInfoCache() {
      this.enableLockInfoCache = true;
   }

   public boolean isEnableLockInfoCache() {
      return this.enableLockInfoCache;
   }

   public void setScaleFactorLockInfoCache(double scalefactor) {
      this.scaleFactorLockInfoBlock = scalefactor;
   }

   public double getScaleFactorLockInfoCache() {
      return this.scaleFactorLockInfoBlock;
   }

   public void enableRedisUpdateConfig() {
      this.enableRedisUpdateConfig = true;
   }

   public boolean isEnableRedisUpdateConfig() {
      return this.enableRedisUpdateConfig;
   }

   public int getRedisCacheUpdateTimeFactor() {
      return this.redisCacheUpdateTimeFactor;
   }

   public void setRedisCacheUpdateTimeFactor(int timeFactor) {
      this.redisCacheUpdateTimeFactor = timeFactor;
   }

   public int getRedisCacheUpdateCountFactor() {
      return this.redisCacheUpdateCountFactor;
   }

   public void setRedisCacheUpdateCountFactor(int countFactor) {
      this.redisCacheUpdateCountFactor = countFactor;
   }

   public long getRedisCacheUpdateTimeInterval() {
      return this.redisCacheUpdateTimeInMillis;
   }

   public void setRedisCacheUpdateTimeInterval(long timeInterval) {
      this.redisCacheUpdateTimeInMillis = timeInterval;
   }

   public long getRedisCacheUpdateCountLimit() {
      return this.redisCacheUpdateCountLimit;
   }

   public void setRedisCacheUpdateCountLimit(long countLimit) {
      this.redisCacheUpdateCountLimit = countLimit;
   }

   public String getShardType() {
      return this.shardType;
   }

   public void enableZoidSharding() {
      this.shardType = ThrottlesRule.UserKeysName.ZOID.name();
   }

   public void setShardType(String shardType) {
      this.shardType = StringUtil.toUpperCase(shardType);
   }

   public ThrottlesRule.Windows getWindow() {
      return this.window;
   }

   public void setScope(ThrottlesRule.Scopes scope) {
      this.scope = scope;
   }

   public ThrottlesRule.Scopes getScope() {
      return this.scope;
   }

   public String getKey() {
      return this.key;
   }

   public String getTimeLogIntervalDurationStr() {
      return this.timeLogIntervalDurationStr;
   }

   long getTimeLogInterval() {
      return this.rollingWindowInfo.getTimeLogIntervalDuration();
   }

   List<String> getServiceScopeThrottleRulesAsList() {
      if (this.serviceScopeThrottleRulesAsList == null) {
         synchronized (this) {
            List<String> throttleRulesAsList = new ArrayList<>();

            for (ThrottleRule throttle : this.throttleRuleMap.values()) {
               throttleRulesAsList.addAll(throttle.getRuleAsList());
            }

            this.serviceScopeThrottleRulesAsList = throttleRulesAsList;
         }
      }

      return this.serviceScopeThrottleRulesAsList;
   }

   Map<ThrottlesRule.KeyType, List<String>> getKeyMap() {
      return this.keyMap;
   }

   public TreeMap<Long, ThrottleRule> getThrottleRuleMap() {
      return this.throttleRuleMap;
   }

   public ThrottleRule getThrottleRule(long throttleDuration) {
      return this.throttleRuleMap.get(throttleDuration);
   }

   long getMaxDuration() {
      return this.rollingWindowInfo.getMaxDuration();
   }

   @Override
   public String toString() {
      StringBuilder strBuilder = new StringBuilder();
      strBuilder.append("Key: \"");
      strBuilder.append(this.key);
      strBuilder.append("\", window: \"");
      strBuilder.append(this.window.name());
      strBuilder.append("\", scope: \"");
      strBuilder.append(this.scope.name());
      strBuilder.append("\"");
      if (this.scope == ThrottlesRule.Scopes.SERVICE && this.enableLockInfoCache) {
         strBuilder.append(", enableLockInfoCache: \"");
         strBuilder.append(this.enableLockInfoCache);
         strBuilder.append("\"");
         if (this.window == ThrottlesRule.Windows.SLIDING && this.scaleFactorLockInfoBlock > 0.0) {
            strBuilder.append(", scaleFactorLockInfoBlock: \"");
            strBuilder.append(this.scaleFactorLockInfoBlock);
            strBuilder.append("\"");
         }
      }

      if (this.window == ThrottlesRule.Windows.ROLLING) {
         strBuilder.append(", timeLogIntervalDuration: \"");
         strBuilder.append(this.rollingWindowInfo.getTimeLogIntervalDuration());
         strBuilder.append(" sec\"]");
      }

      return strBuilder.append(".").toString();
   }

   public static enum ApiRateLimitResponseHeaderValueFields {
      duration("duration"),
      remaining_count("remaining-count"),
      retry_after("retry-after");

      private final String header;

      private ApiRateLimitResponseHeaderValueFields(String header) {
         this.header = header;
      }

      public String getHeader() {
         return this.header;
      }
   }

   public static enum Attributes {
      WINDOW("window"),
      SCOPE("scope"),
      KEY("key"),
      SHARD_TYPE("shard-type"),
      TIMELOGINTERVALDURATION("time-log-interval-duration"),
      NAME("name"),
      DYNAMIC_THROTTLE("dynamic-throttle"),
      CREDIT_BASED_THROTTLE("credit-based-throttle"),
      THROTTLES_RULE_CREDIT_SCORE("throttle-credit-score"),
      ENABLE_LOCKINFO_CACHE("enable-lockinfo-cache"),
      SCALEFACTOR_LOCKINFO_BLOCK("scalefactor-lockinfo-block"),
      ENABLE_REDIS_UPDATE_CONFIG("enable-redis-update-config"),
      REDIS_CACHE_TIME_FACTOR("rediscache-update-timefactor"),
      REDIS_CACHE_COUNT_FACTOR("rediscache-update-countfactor"),
      REDIS_CACHE_TIME_INTERVAL("rediscache-update-timeinterval"),
      REDIS_CACHE_COUNT_LIMIT("rediscache-update-countlimit");

      private String attributeName = null;

      private Attributes(String attributeName) {
         this.attributeName = attributeName;
      }

      public String getAttributeName() {
         return this.attributeName;
      }
   }

   public static enum KeyType {
      URL,
      HEADER,
      PARAM,
      USER,
      DYNAMICKEY,
      PROXY;

      public String getAliasName() {
         switch (this) {
            case URL:
               return "ul";
            case HEADER:
               return "hr";
            case PARAM:
               return "pm";
            case DYNAMICKEY:
               return "dk";
            case PROXY:
               return "py";
            default:
               return "ur";
         }
      }
   }

   public static enum ProxyKeysName {
      IP,
      NAME;

      public String getAliasName() {
         switch (this) {
            case IP:
               return "ip";
            default:
               return "name";
         }
      }
   }

   private class RollingWindowInfo {
      private long maxDuration = -1L;
      private long timeLogIntervalDuration = 1000L;

      private RollingWindowInfo() {
      }

      public void updateMaxDuration(long maxDuration) {
         if (maxDuration > this.maxDuration) {
            this.maxDuration = maxDuration;
         }
      }

      private void setTimeLogIntervalDuration(long timeLogIntervalDuration) {
         this.timeLogIntervalDuration = timeLogIntervalDuration;
      }

      public long getMaxDuration() {
         return this.maxDuration;
      }

      public long getTimeLogIntervalDuration() {
         return this.timeLogIntervalDuration;
      }
   }

   public static enum Scopes {
      APPSERVER,
      SERVICE;
   }

   public static enum URLKeysName {
      PATH,
      DYNAMIC_KEY;

      public String getAliasName() {
         switch (this) {
            case PATH:
               return "ph";
            default:
               return "dk";
         }
      }
   }

   public static enum UserKeysName {
      ZUID,
      ZOID,
      AUTHTOKEN,
      OAUTHTOKEN,
      REMOTEIP;

      public String getAliasName() {
         switch (this) {
            case ZUID:
               return "zd";
            case ZOID:
               return "zo";
            case AUTHTOKEN:
               return "ak";
            case OAUTHTOKEN:
               return "ok";
            default:
               return "rp";
         }
      }
   }

   public static enum Windows {
      LIVE,
      FIXED,
      ROLLING,
      SLIDING;
   }
}
