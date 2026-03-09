package com.zoho.waf.api.protection;

import com.google.common.base.Splitter;
import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.agent.ratelimiter.TimeUtil;
import com.zoho.waf.api.error.APIErrorCode;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.api.protection.rateLimitRule.RateLimitRule;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RateLimitProtectionRule extends HttpAPIProtectionRule {
   private static final Logger LOGGER = Logger.getLogger(RateLimitProtectionRule.class.getName());
   private final RateLimitProtectionRule.WindowType windowType;
   private final RateLimitProtectionRule.Scope scope;
   private final String key;
   private final boolean creditBasedRateLimit;
   private long maxDuration = -1L;
   private final String timeLogIntervalDurationStr;
   private long timeLogIntervalDuration = 1000L;
   private int rateLimitCreditScore;
   private TreeMap<Integer, RateLimitRule> rateLimitRuleMap = null;
   private List<String> serviceScopeRateLimitRulesAsList = null;
   private final boolean isLiveWindow;
   private HashMap<RateLimitProtectionRule.KeyType, List<String>> keyMap = null;

   public RateLimitProtectionRule(WAFApp app, DataFormat dataFormat) throws APIException, RuleException {
      super(app, dataFormat);
      this.windowType = RateLimitProtectionRule.WindowType.valueOf(dataFormat.getString(RateLimitProtectionRule.Attributes.WINDOW.getAttributeName()));
      this.timeLogIntervalDurationStr = dataFormat.getString(RateLimitProtectionRule.Attributes.TIMELOGINTERVALDURATION.getAttributeName());
      this.scope = RateLimitProtectionRule.Scope.valueOf(dataFormat.getString(RateLimitProtectionRule.Attributes.SCOPE.getAttributeName()));
      this.key = dataFormat.getString(RateLimitProtectionRule.Attributes.KEY.getAttributeName());
      if (WAFCommonUtil.isValid(this.key)) {
         this.parseKey();
      }

      if (WAFCommonUtil.isValid(dataFormat.get(RateLimitProtectionRule.Attributes.NAME.getAttributeName()))) {
         this.name = dataFormat.getString(RateLimitProtectionRule.Attributes.NAME.getAttributeName());
      }

      this.isLiveWindow = this.windowType.equals(RateLimitProtectionRule.WindowType.LIVE);
      this.creditBasedRateLimit = "true".equals(dataFormat.get(RateLimitProtectionRule.Attributes.CREDIT_BASED_RATE_LIMIT.getAttributeName()));
      String rateLimitCreditScore = dataFormat.getString(RateLimitProtectionRule.Attributes.RATE_LIMIT_CREDIT_SCORE.getAttributeName());
      this.rateLimitCreditScore = WAFCommonUtil.isValid(rateLimitCreditScore) ? Integer.valueOf(rateLimitCreditScore) : 1;
      if (WAFCommonUtil.isValid(this.timeLogIntervalDurationStr)) {
         if (this.windowType != RateLimitProtectionRule.WindowType.ROLLING) {
            LOGGER.log(Level.SEVERE, "The 'time-log-interval-duration' is only supported for ROLLING window.");
            throw new APIException(APIErrorCode.ERROR_RATE_LIMIT_RULE_MISCONFIGURATION);
         }

         this.timeLogIntervalDuration = TimeUtil.getTimeInMillis(this.timeLogIntervalDurationStr);
         if (this.timeLogIntervalDuration < 1L) {
            LOGGER.log(
               Level.SEVERE, "The 'time-log-interval-duration' value is must be >= 1 milliseconds. Invalid value: '" + this.timeLogIntervalDuration + "'."
            );
            throw new APIException(APIErrorCode.ERROR_RATE_LIMIT_RULE_MISCONFIGURATION);
         }
      }

      this.initRateLimitRule(dataFormat);
   }

   private void initRateLimitRule(DataFormat data) throws APIException {
      Collection<DataFormat> rateLimitElements = data.getAllChildAsFormat("rate-limit");
      if (!WAFCommonUtil.isValid(rateLimitElements)) {
         LOGGER.log(
            Level.SEVERE,
            "'rate-limit-protection' rule must have at least one 'rateLimit' rule configured. The <rate-limit-protection> rule info: \"{0}\"",
            new Object[]{this.toString()}
         );
         throw new APIException(APIErrorCode.ERROR_RATE_LIMIT_RULE_MISCONFIGURATION);
      } else if (this.windowType == RateLimitProtectionRule.WindowType.LIVE && rateLimitElements.size() > 1) {
         LOGGER.log(Level.SEVERE, "If rate-limit-protection 'window' is 'LIVE', then shouldn't configure more than one 'rate-limit' rule");
         throw new APIException(APIErrorCode.ERROR_RATE_LIMIT_LIVE_WINDOW_MISCONFIGURATION);
      } else {
         for (DataFormat rateLimitEle : rateLimitElements) {
            RateLimitRule throttle = RateLimitRule.createThrottleRule(rateLimitEle, this.getWindow());
            this.addThrottle(throttle);
         }
      }
   }

   public RateLimitProtectionRule addThrottle(RateLimitRule rateLimitRule) throws APIException {
      if (rateLimitRule == null) {
         return this;
      } else {
         if (this.rateLimitRuleMap == null) {
            this.rateLimitRuleMap = new TreeMap<>();
         }

         if (this.rateLimitRuleMap.containsKey(rateLimitRule.getDuration())) {
            LOGGER.log(Level.SEVERE, "The throttle with the duration \"" + rateLimitRule.getDuration() + "\"is already exist.");
            throw new APIException(APIErrorCode.ERROR_RATE_LIMIT_RULE_MISCONFIGURATION);
         } else if (this.windowType != rateLimitRule.getWindow()) {
            LOGGER.log(Level.SEVERE, "Should not add different throttle window rule");
            throw new APIException(APIErrorCode.ERROR_RATE_LIMIT_RULE_MISCONFIGURATION);
         } else if (this.windowType == RateLimitProtectionRule.WindowType.LIVE && this.rateLimitRuleMap.size() > 1) {
            LOGGER.log(Level.SEVERE, "If throttles 'window' is 'LIVE', then shouldn't configure more than one throttle element.");
            throw new APIException(APIErrorCode.ERROR_RATE_LIMIT_RULE_MISCONFIGURATION);
         } else {
            if (this.windowType == RateLimitProtectionRule.WindowType.ROLLING) {
               this.updateMaxDuration(rateLimitRule.getDuration());
            }

            this.rateLimitRuleMap.put(rateLimitRule.getDuration(), rateLimitRule);
            return this;
         }
      }
   }

   public List<String> getServiceScopeRateLimitRulesAsList() {
      if (this.serviceScopeRateLimitRulesAsList == null) {
         synchronized (this) {
            List<String> rateLimitRulesAsList = new ArrayList<>();

            for (RateLimitRule rateLimitRule : this.rateLimitRuleMap.values()) {
               rateLimitRulesAsList.addAll(rateLimitRule.getRuleAsList());
            }

            this.serviceScopeRateLimitRulesAsList = rateLimitRulesAsList;
         }
      }

      return this.serviceScopeRateLimitRulesAsList;
   }

   public RateLimitProtectionRule.WindowType getWindow() {
      return this.windowType;
   }

   public RateLimitProtectionRule.Scope getScope() {
      return this.scope;
   }

   public TreeMap<Integer, RateLimitRule> getRateLimitRuleMap() {
      return this.rateLimitRuleMap;
   }

   public RateLimitRule getThrottleRule(int throttleDuration) {
      return this.rateLimitRuleMap.get(throttleDuration);
   }

   public boolean isCreditBasedRateLimitingEnabled() {
      return this.creditBasedRateLimit;
   }

   public int getRateLimitCreditScore() {
      return this.rateLimitCreditScore;
   }

   public boolean isLiveWindow() {
      return this.isLiveWindow;
   }

   private void updateMaxDuration(long maxDuration) {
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

   private void parseKey() throws APIException {
      for (String keys : Splitter.on('+').split(this.key)) {
         List<String> splittedKey = Splitter.on('.').limit(2).splitToList(keys);

         try {
            RateLimitProtectionRule.KeyType type = RateLimitProtectionRule.KeyType.valueOf(splittedKey.get(0).toUpperCase());
            String name = splittedKey.get(1);

            try {
               switch (type) {
                  case URL:
                     name = name.toUpperCase();
                     this.addKeyToMap(type, name);
                     break;
                  case USER:
                     name = name.toUpperCase();
                     RateLimitProtectionRule.UserKeysName.valueOf(name);
                     this.addKeyToMap(type, name);
                     break;
                  case PROXY:
                     name = name.toUpperCase();
                     RateLimitProtectionRule.ProxyKeysName.valueOf(name);
                     this.addKeyToMap(type, name);
                     break;
                  default:
                     this.addKeyToMap(type, name);
               }
            } catch (IllegalArgumentException var7) {
               LOGGER.log(
                  Level.SEVERE,
                  "The rate-limit-protection \"key\" has a key-name \""
                     + name
                     + "\" is invalid. If the rate-limit-protection key-type is \"user\", then the key-name should be any of \"remoteip\" or \"zuid\" or \"authtoken\" or \"oauthtoken\"."
               );
               throw new APIException(APIErrorCode.ERROR_RATE_LIMIT_RULE_MISCONFIGURATION);
            }
         } catch (IllegalArgumentException var8) {
            LOGGER.log(
               Level.SEVERE,
               "The rate-limit-protection \"key\" has a key-type \""
                  + splittedKey.get(0)
                  + "\"' is invalid. The key-type should be any of the \"url\" or \"param\" or \"header\" or \"user\"."
            );
            throw new APIException(APIErrorCode.ERROR_RATE_LIMIT_RULE_MISCONFIGURATION);
         }
      }
   }

   private void addKeyToMap(RateLimitProtectionRule.KeyType type, String name) {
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

   Map<RateLimitProtectionRule.KeyType, List<String>> getKeyMap() {
      return this.keyMap;
   }

   @Override
   public String toString() {
      StringBuilder strBuilder = new StringBuilder();
      strBuilder.append("Key: \"");
      strBuilder.append(this.key);
      strBuilder.append("\", window: \"");
      strBuilder.append(this.windowType);
      strBuilder.append("\", scope: \"");
      strBuilder.append(this.scope.name());
      strBuilder.append("\"");
      return strBuilder.append(".").toString();
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      return null;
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

      // $VF: synthetic method
      private static RateLimitProtectionRule.ApiRateLimitResponseHeaderValueFields[] $values() {
         return new RateLimitProtectionRule.ApiRateLimitResponseHeaderValueFields[]{duration, remaining_count, retry_after};
      }
   }

   public static enum Attributes {
      WINDOW("window"),
      SCOPE("scope"),
      KEY("key"),
      NAME("name"),
      CREDIT_BASED_RATE_LIMIT("credit-based-rate-limit"),
      RATE_LIMIT_CREDIT_SCORE("rate-limit-credit-score"),
      TIMELOGINTERVALDURATION("time-log-interval-duration");

      private String attributeName = null;

      private Attributes(String attributeName) {
         this.attributeName = attributeName;
      }

      public String getAttributeName() {
         return this.attributeName;
      }

      // $VF: synthetic method
      private static RateLimitProtectionRule.Attributes[] $values() {
         return new RateLimitProtectionRule.Attributes[]{WINDOW, SCOPE, KEY, NAME, CREDIT_BASED_RATE_LIMIT, RATE_LIMIT_CREDIT_SCORE, TIMELOGINTERVALDURATION};
      }
   }

   public static enum KeyType {
      URL,
      HEADER,
      PARAM,
      USER,
      DYNAMIC_KEY,
      PROXY;

      public String getAliasName() {
         switch (this) {
            case URL:
               return "ul";
            case USER:
            default:
               return "ur";
            case PROXY:
               return "py";
            case HEADER:
               return "hr";
            case PARAM:
               return "pm";
            case DYNAMIC_KEY:
               return "dk";
         }
      }

      // $VF: synthetic method
      private static RateLimitProtectionRule.KeyType[] $values() {
         return new RateLimitProtectionRule.KeyType[]{URL, HEADER, PARAM, USER, DYNAMIC_KEY, PROXY};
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

      // $VF: synthetic method
      private static RateLimitProtectionRule.ProxyKeysName[] $values() {
         return new RateLimitProtectionRule.ProxyKeysName[]{IP, NAME};
      }
   }

   public static enum Scope {
      APPSERVER,
      SERVICE;

      // $VF: synthetic method
      private static RateLimitProtectionRule.Scope[] $values() {
         return new RateLimitProtectionRule.Scope[]{APPSERVER, SERVICE};
      }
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

      // $VF: synthetic method
      private static RateLimitProtectionRule.URLKeysName[] $values() {
         return new RateLimitProtectionRule.URLKeysName[]{PATH, DYNAMIC_KEY};
      }
   }

   public static enum UserKeysName {
      ZUID,
      AUTHTOKEN,
      OAUTHTOKEN,
      REMOTEIP;

      public String getAliasName() {
         switch (this) {
            case ZUID:
               return "zd";
            case AUTHTOKEN:
               return "ak";
            case OAUTHTOKEN:
               return "ok";
            default:
               return "rp";
         }
      }

      // $VF: synthetic method
      private static RateLimitProtectionRule.UserKeysName[] $values() {
         return new RateLimitProtectionRule.UserKeysName[]{ZUID, AUTHTOKEN, OAUTHTOKEN, REMOTEIP};
      }
   }

   public static enum WindowType {
      LIVE,
      FIXED,
      ROLLING,
      SLIDING;

      // $VF: synthetic method
      private static RateLimitProtectionRule.WindowType[] $values() {
         return new RateLimitProtectionRule.WindowType[]{LIVE, FIXED, ROLLING, SLIDING};
      }
   }
}
