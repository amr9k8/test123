package com.zoho.waf.api.http;

import com.zoho.waf.agent.WAFAgentRuleEngineManager;
import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.WAFAppAPI;
import com.zoho.waf.api.error.APIErrorCode;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.api.protection.CORSAPIProtectionRule;
import com.zoho.waf.api.protection.CSRFProtectionRule;
import com.zoho.waf.api.protection.CaptchaProtectionRule;
import com.zoho.waf.api.protection.FramingProtectionRule;
import com.zoho.waf.api.protection.HttpAPIProtectionRule;
import com.zoho.waf.api.protection.HttpCacheProtectionRule;
import com.zoho.waf.api.protection.RateLimitProtectionRule;
import com.zoho.waf.api.protection.RemoteIPProtectionRule;
import com.zoho.waf.api.type.APIDefinition;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleEngineManager;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.util.StringOrPatternKeyMap;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class WAFAppHttpAPI extends WAFAppAPI {
   private static final Logger LOGGER = Logger.getLogger(WAFAppHttpAPI.class.getName());
   public static final String PATH = "PATH";
   public static final String IS_PATH_PATTERN = "IS_PATH_PATTERN";
   public static final String METHOD = "METHOD";
   public static final String ACTION_PARAM_NAME = "ACTION_PARAM_NAME";
   public static final String ACTION_PARAM_VALUE = "ACTION_PARAM_VALUE";
   public static final String DOMAIN = "DOMAIN";
   public static final String PARAM = "PARAM";
   public static final String QUERY_PARAM = "QUERY_PARAM";
   public static final String BODY_PARAM = "BODY_PARAM";
   public static final String REQ_HEADER = "REQ_HEADER";
   public static final String FILE = "FILE";
   public static final String BODY = "BODY";
   public static final String COOKIE = "COOKIE";
   public static final String PATH_PARAM = "PATH_PARAM";
   public static final String CSRF_PROTECTION_RULE_ID = "CSRF_PROTECTION_RULE_ID";
   public static final String CSRF_PROTECTION_RULE_NAME = "CSRF_PROTECTION_RULE_NAME";
   public static final String CSRF_PROTECTION = "CSRF_PROTECTION";
   public static final String CORS_PROTECTION_RULE_ID = "CORS_PROTECTION_RULE_ID";
   public static final String CORS_PROTECTION_RULE_NAME = "CORS_PROTECTION_RULE_NAME";
   public static final String CORS_PROTECTION = "CORS_PROTECTION";
   public static final String RATE_LIMIT_PROTECTION_RULE_NAME = "RATE_LIMIT_PROTECTION_RULE_NAME";
   public static final String RATE_LIMIT_PROTECTION = "RATE_LIMIT_PROTECTION";
   public static final String PROTECTION_POLICY = "PROTECTION_POLICY";
   public static final String FRAMING_PROTECTION_RULE_ID = "FRAMING_PROTECTION_RULE_ID";
   public static final String FRAMING_PROTECTION_RULE_NAME = "FRAMING_PROTECTION_RULE_NAME";
   public static final String FRAMING_PROTECTION = "FRAMING_PROTECTION";
   public static final String HTTP_CACHE_PROTECTION_RULE_ID = "HTTP_CACHE_PROTECTION_RULE_ID";
   public static final String HTTP_CACHE_PROTECTION_RULE_NAME = "HTTP_CACHE_PROTECTION_RULE_NAME";
   public static final String HTTP_CACHE_PROTECTION = "HTTP_CACHE_PROTECTION";
   public static final String REMOTE_IP_PROTECTION_RULE_ID = "REMOTE_IP_PROTECTION_RULE_ID";
   public static final String REMOTE_IP_PROTECTION_RULE_NAME = "REMOTE_IP_PROTECTION_RULE_NAME";
   public static final String REMOTE_IP_PROTECTION = "REMOTE_IP_PROTECTION";
   public static final String CAPTCHA_PROTECTION_RULE_ID = "CAPTCHA_PROTECTION_RULE_ID";
   public static final String CAPTCHA_PROTECTION_RULE_NAME = "CAPTCHA_PROTECTION_RULE_NAME";
   public static final String CAPTCHA_PROTECTION = "CAPTCHA_PROTECTION";
   public static final String RES_HEADER = "RES_HEADER";
   public static final String DEFAULT_ACTION_PARAM = "__Z_WAF_ACTION_PARAM__";
   private Map<String, WAFAppHttpAPIRequestHeader> requestHeaderMap;
   private Map<String, WAFAppHttpAPIFile> fileMap;
   private Map<String, WAFAppHttpAPICookie> cookieMap;
   protected String path;
   private Pattern pathPattern;
   protected String method;
   protected String actionParamName;
   protected String actionParamValue;
   private boolean isPathPattern;
   private ValueRule domainRule;
   private StringOrPatternKeyMap<String, WAFAppHttpAPIParam> paramMap;
   private StringOrPatternKeyMap<String, WAFAppHttpAPIParam> queryParamRuleMap;
   private StringOrPatternKeyMap<String, WAFAppHttpAPIParam> bodyParamRuleMap;
   private HttpComponentRuleLookup queryParamRuleLookup = name -> {
      WAFAppHttpAPIParam param = this.getQueryParamRule(name);
      if (param == null) {
         param = this.app.getDefaultParameter(name);
      }

      return param;
   };
   private HttpComponentRuleLookup bodyParamRuleLookup = name -> {
      WAFAppHttpAPIParam param = this.getBodyParamRule(name);
      if (param == null) {
         param = this.app.getDefaultParameter(name);
      }

      return param;
   };
   private Map<String, WAFAppAPIPathParam> pathParamMap;
   private TreeSet<String> mandatoryQueryParam;
   private TreeSet<String> mandatoryBodyParam;
   private TreeSet<String> mandatoryRequestHeader;
   private TreeSet<String> mandatoryCookie;
   private ValueRule bodyRule;
   private CSRFProtectionRule csrfProtectionRule;
   private CORSAPIProtectionRule corsProtectionRule;
   private RateLimitProtectionRule rateLimitProtectionRule;
   private FramingProtectionRule framingProtectionRule;
   private HttpCacheProtectionRule httpCacheProtectionRule;
   private RemoteIPProtectionRule remoteIPProtectionRule;
   private CaptchaProtectionRule captchaProtectionRule;
   private String csrfProtectionRuleName;
   private String corsProtectionRuleName;
   private String rateLimitProtectionRuleName;
   private String framingProtectionRuleName;
   private String httpCacheProtectionRuleName;
   private String remoteIpProtectionRuleName;
   private String captchaProtectionRuleName;
   private Collection<WAFAppHttpAPIResponseHeader> responseHeaders;
   private Map<String, String> corsAPIHeaders;
   private Map<String, String> secureResponseHeaders;
   private WAFAppHttpAPIRequestHeader contentLengthRequestHeader;
   private StringOrPatternKeyMap<String, WAFAppHttpAPIRequestHeader> requestHeaderRuleMap;
   private StringOrPatternKeyMap<String, WAFAppHttpAPIFile> fileMapRule;
   private StringOrPatternKeyMap<String, WAFAppHttpAPICookie> cookieMapRule;
   private StringOrPatternKeyMap<String, WAFAppHttpAPIParam> aggregatedCommonParamRuleMap;
   private StringOrPatternKeyMap<String, WAFAppHttpAPIParam> aggregatedQueryParamRuleMap;
   private StringOrPatternKeyMap<String, WAFAppHttpAPIParam> aggregatedBodyParamRuleMap;
   private StringOrPatternKeyMap<String, WAFAppHttpAPICookie> aggregatedCookieMap;
   private StringOrPatternKeyMap<String, WAFAppHttpAPIRequestHeader> aggregatedRequestHeaderMap;

   protected WAFAppHttpAPI() {
      super(null, APIDefinition.PROTOCOL.HTTP, (String)null);
   }

   public WAFAppHttpAPI(WAFApp app, String name, String path, String method) {
      super(app, APIDefinition.PROTOCOL.HTTP, name);
      this.path = path;
      this.method = method;
   }

   public WAFAppHttpAPI(WAFApp app, DataFormat data) throws RuleException, APIException {
      super(app, data);
      this.path = data.getString("PATH");
      this.method = data.getString("METHOD");
      this.actionParamName = data.getString("ACTION_PARAM_NAME");
      this.actionParamValue = data.getString("ACTION_PARAM_VALUE");
      if (this.actionParamName == null) {
         this.actionParamName = "__Z_WAF_ACTION_PARAM__";
         this.actionParamValue = "__Z_WAF_ACTION_PARAM__";
      }

      Object isPathPattern = data.get("IS_PATH_PATTERN");
      if (isPathPattern != null) {
         this.isPathPattern = isPathPattern instanceof Boolean ? (Boolean)isPathPattern : Boolean.parseBoolean((String)isPathPattern);
      }

      this.init();
      this.initComponentRule(data);
      this.initResponseHeader(data);
   }

   public WAFAppHttpAPI(WAFApp app, HttpAPIDefinition httpAPIDefinition) {
      super(app, APIDefinition.PROTOCOL.HTTP, httpAPIDefinition);
      this.path = httpAPIDefinition.getURI();
      this.method = httpAPIDefinition.getMethod();
      this.actionParamName = "__Z_WAF_ACTION_PARAM__";
      this.actionParamValue = "__Z_WAF_ACTION_PARAM__";
      this.setName();
   }

   private void init() throws APIException {
      if (this.isPathPattern()) {
         String regexRefResolvedPath = this.subsituteURLRegexes(this.path);
         this.setPathPattern(regexRefResolvedPath);
      }
   }

   private String subsituteURLRegexes(String url) throws APIException {
      int startLoc = 0;

      while ((startLoc = url.indexOf("${", startLoc)) != -1) {
         int endLoc = url.substring(startLoc).indexOf(125);
         if (endLoc == -1) {
            LOGGER.log(Level.SEVERE, "PlaceHolder not closed properly for opened at {0} location", startLoc);
            throw new APIException(APIErrorCode.PATH_PATTERN_NOT_VALID);
         }

         endLoc += startLoc;
         String regex = url.substring(startLoc + 2, endLoc);
         Pattern pathPattern = null;

         try {
            pathPattern = WAFAgentRuleEngineManager.getInstance().getRegex(regex);
         } catch (RuleException var7) {
            LOGGER.log(Level.SEVERE, "Exception while resolving regex. Regex Name: {0}", regex);
            throw new APIException(APIErrorCode.PATH_PATTERN_NOT_VALID, var7);
         }

         if (pathPattern == null) {
            LOGGER.log(Level.SEVERE, "No regex found. Regex Name: {0}", regex);
            throw new APIException(APIErrorCode.PATH_PATTERN_DOES_NOT_EXIST);
         }

         String regexPatternStr = pathPattern.pattern();
         url = url.substring(0, startLoc) + regexPatternStr + url.substring(endLoc + 1);
         startLoc += regexPatternStr.length();
      }

      url = url.replaceAll("\\\\\\$", "\\$");
      url = url.replaceAll("\\\\\\{", "\\{");
      return url.replaceAll("\\\\\\}", "\\}");
   }

   public void initComponentRule(DataFormat data) throws RuleException, APIException {
      RuleEngineManager ruleEngineManager = WAFAgentRuleEngineManager.getInstance();
      Collection<DataFormat> paramDataFormats = data.getAllChildAsFormat("PARAM");
      if (paramDataFormats != null) {
         for (DataFormat paramDataFormat : paramDataFormats) {
            WAFAppHttpAPIParam param = new WAFAppHttpAPIParam(this.app, paramDataFormat);
            this.addParam(param);
         }
      }

      Collection<DataFormat> queryParamDataFormats = data.getAllChildAsFormat("QUERY_PARAM");
      if (queryParamDataFormats != null) {
         for (DataFormat queryParamDataFormat : queryParamDataFormats) {
            WAFAppHttpAPIParam param = new WAFAppHttpAPIParam(this.app, queryParamDataFormat);
            this.addQueryParamRule(param);
         }
      }

      Collection<DataFormat> bodyParamDataFormats = data.getAllChildAsFormat("BODY_PARAM");
      if (bodyParamDataFormats != null) {
         for (DataFormat bodyParamDataFormat : bodyParamDataFormats) {
            WAFAppHttpAPIParam param = new WAFAppHttpAPIParam(this.app, bodyParamDataFormat);
            this.addBodyParamRule(param);
         }
      }

      Collection<DataFormat> headerDataFormats = data.getAllChildAsFormat("REQ_HEADER");
      if (headerDataFormats != null) {
         for (DataFormat headerDataFormat : headerDataFormats) {
            WAFAppHttpAPIRequestHeader header = new WAFAppHttpAPIRequestHeader(this.app, headerDataFormat);
            this.addRequestHeader(header);
         }
      }

      Collection<DataFormat> cookieDataFormats = data.getAllChildAsFormat("COOKIE");
      if (cookieDataFormats != null) {
         for (DataFormat cookieDataFormat : cookieDataFormats) {
            WAFAppHttpAPICookie cookie = new WAFAppHttpAPICookie(this.app, cookieDataFormat);
            this.addAPICookie(cookie);
         }
      }

      Collection<DataFormat> fileDataFormats = data.getAllChildAsFormat("FILE");
      if (fileDataFormats != null) {
         for (DataFormat fileDataFormat : fileDataFormats) {
            WAFAppHttpAPIFile file = new WAFAppHttpAPIFile(this.app, fileDataFormat);
            this.addFile(file);
         }
      }

      Collection<DataFormat> pathParamDataFormats = data.getAllChildAsFormat("PATH_PARAM");
      if (pathParamDataFormats != null) {
         for (DataFormat pathParamDataFormat : pathParamDataFormats) {
            WAFAppAPIPathParam pathParam = new WAFAppAPIPathParam(this.app, pathParamDataFormat);
            this.addPathParam(pathParam);
         }
      }

      this.initAggregatedCommonParamRuleMap();
      this.initAggregatedQueryParamRuleMap();
      this.initAggregatedBodyParamRuleMap();
      this.initAggregatedCookieMap();
      this.initAggregatedRequestHeaderMap();
   }

   private void initAggregatedRequestHeaderMap() throws APIException {
      TreeSet<String> mandatorySet = new TreeSet<>();
      this.aggregatedRequestHeaderMap = new StringOrPatternKeyMap<>();
      if (this.requestHeaderRuleMap != null) {
         this.putRequestHeaderWithCheck(this.requestHeaderRuleMap, mandatorySet);
      }

      this.addProtectionRequestHeaderMap(this.getAuthenticationRule(), mandatorySet);
      this.addProtectionRequestHeaderMap(this.getAuthorizationRule(), mandatorySet);
      this.addProtectionRequestHeaderMap(this.csrfProtectionRule, mandatorySet);
      this.addProtectionRequestHeaderMap(this.corsProtectionRule, mandatorySet);
      this.addProtectionRequestHeaderMap(this.framingProtectionRule, mandatorySet);
      this.addProtectionRequestHeaderMap(this.httpCacheProtectionRule, mandatorySet);
      this.addProtectionRequestHeaderMap(this.remoteIPProtectionRule, mandatorySet);
      this.addProtectionRequestHeaderMap(this.captchaProtectionRule, mandatorySet);
      if (!mandatorySet.isEmpty()) {
         this.mandatoryRequestHeader = mandatorySet;
      }
   }

   private void addProtectionRequestHeaderMap(HttpAPIProtectionRule protectionRule, TreeSet<String> mandatorySet) throws APIException {
      if (protectionRule != null) {
         if (protectionRule.getProtectionHeaders() != null) {
            this.putRequestHeaderWithCheck(protectionRule.getProtectionHeaders(), mandatorySet);
         }
      }
   }

   private void putRequestHeaderWithCheck(StringOrPatternKeyMap<String, WAFAppHttpAPIRequestHeader> copyFromMap, TreeSet<String> mandatorySet) throws APIException {
      for (String key : copyFromMap.getMap().keySet()) {
         if (this.aggregatedRequestHeaderMap.getMap().containsKey(key)) {
            LOGGER.log(Level.SEVERE, "duplicate request header rule present, with name: {0}", key);
            throw new APIException(APIErrorCode.DUPLICATE_REQUEST_HEADER_RULE);
         }

         this.aggregatedRequestHeaderMap.getMap().put(key, copyFromMap.getMap().get(key));
         if (copyFromMap.getMap().get(key).isMandatory()) {
            mandatorySet.add(key);
         }
      }

      this.aggregatedRequestHeaderMap.getPatternMapping().putAll(copyFromMap.getPatternMapping());
      if (this.contentLengthRequestHeader != null && this.contentLengthRequestHeader.isMandatory()) {
         mandatorySet.add(this.contentLengthRequestHeader.getName());
      }
   }

   private void initAggregatedCookieMap() throws APIException {
      TreeSet<String> mandatorySet = new TreeSet<>();
      this.aggregatedCookieMap = new StringOrPatternKeyMap<>();
      if (this.cookieMapRule != null) {
         this.putCookieWithCheck(this.cookieMapRule, mandatorySet);
      }

      this.addProtectionCookieMap(this.getAuthenticationRule(), mandatorySet);
      this.addProtectionCookieMap(this.getAuthorizationRule(), mandatorySet);
      this.addProtectionCookieMap(this.csrfProtectionRule, mandatorySet);
      this.addProtectionCookieMap(this.corsProtectionRule, mandatorySet);
      this.addProtectionCookieMap(this.framingProtectionRule, mandatorySet);
      this.addProtectionCookieMap(this.httpCacheProtectionRule, mandatorySet);
      this.addProtectionCookieMap(this.remoteIPProtectionRule, mandatorySet);
      this.addProtectionCookieMap(this.captchaProtectionRule, mandatorySet);
      if (!mandatorySet.isEmpty()) {
         this.mandatoryCookie = mandatorySet;
      }
   }

   private void addProtectionCookieMap(HttpAPIProtectionRule protectionRule, TreeSet<String> mandatorySet) throws APIException {
      if (protectionRule != null) {
         if (protectionRule.getProtectionCookies() != null) {
            this.putCookieWithCheck(protectionRule.getProtectionCookies(), mandatorySet);
         }
      }
   }

   private void putCookieWithCheck(StringOrPatternKeyMap<String, WAFAppHttpAPICookie> copyFromMap, TreeSet<String> mandatorySet) throws APIException {
      for (String key : copyFromMap.getMap().keySet()) {
         if (this.aggregatedCookieMap.getMap().containsKey(key)) {
            LOGGER.log(Level.SEVERE, "duplicate cookie rule present, with name: {0}", key);
            throw new APIException(APIErrorCode.DUPLICATE_COOKIE_RULE);
         }

         this.aggregatedCookieMap.getMap().put(key, copyFromMap.getMap().get(key));
         if (copyFromMap.getMap().get(key).isMandatory()) {
            mandatorySet.add(key);
         }
      }

      this.aggregatedCookieMap.getPatternMapping().putAll(copyFromMap.getPatternMapping());
   }

   private void initAggregatedCommonParamRuleMap() throws APIException {
      this.aggregatedCommonParamRuleMap = new StringOrPatternKeyMap<>();
      if (this.paramMap != null) {
         this.putCommonParamsWithCheck(this.aggregatedCommonParamRuleMap, this.paramMap);
      }

      this.addProtectionCommonParamRuleMap(this.getAuthenticationRule());
      this.addProtectionCommonParamRuleMap(this.getAuthorizationRule());
      this.addProtectionCommonParamRuleMap(this.csrfProtectionRule);
      this.addProtectionCommonParamRuleMap(this.corsProtectionRule);
      this.addProtectionCommonParamRuleMap(this.framingProtectionRule);
      this.addProtectionCommonParamRuleMap(this.httpCacheProtectionRule);
      this.addProtectionCommonParamRuleMap(this.remoteIPProtectionRule);
      this.addProtectionCommonParamRuleMap(this.captchaProtectionRule);
   }

   private void initAggregatedQueryParamRuleMap() throws APIException {
      TreeSet<String> mandatorySet = new TreeSet<>();
      this.aggregatedQueryParamRuleMap = new StringOrPatternKeyMap<>();
      if (this.queryParamRuleMap != null) {
         this.putParamsWithCheck(this.aggregatedQueryParamRuleMap, this.queryParamRuleMap, mandatorySet);
      }

      this.addProtectionQueryParamRuleMap(this.getAuthenticationRule(), mandatorySet);
      this.addProtectionQueryParamRuleMap(this.getAuthorizationRule(), mandatorySet);
      this.addProtectionQueryParamRuleMap(this.csrfProtectionRule, mandatorySet);
      this.addProtectionQueryParamRuleMap(this.corsProtectionRule, mandatorySet);
      this.addProtectionQueryParamRuleMap(this.framingProtectionRule, mandatorySet);
      this.addProtectionQueryParamRuleMap(this.httpCacheProtectionRule, mandatorySet);
      this.addProtectionQueryParamRuleMap(this.remoteIPProtectionRule, mandatorySet);
      this.addProtectionQueryParamRuleMap(this.captchaProtectionRule, mandatorySet);
      if (!mandatorySet.isEmpty()) {
         this.mandatoryQueryParam = mandatorySet;
      }
   }

   private void initAggregatedBodyParamRuleMap() throws APIException {
      TreeSet<String> mandatorySet = new TreeSet<>();
      this.aggregatedBodyParamRuleMap = new StringOrPatternKeyMap<>();
      if (this.bodyParamRuleMap != null) {
         this.putParamsWithCheck(this.aggregatedBodyParamRuleMap, this.bodyParamRuleMap, mandatorySet);
      }

      this.addProtectionBodyParamRuleMap(this.getAuthenticationRule(), mandatorySet);
      this.addProtectionBodyParamRuleMap(this.getAuthorizationRule(), mandatorySet);
      this.addProtectionBodyParamRuleMap(this.csrfProtectionRule, mandatorySet);
      this.addProtectionBodyParamRuleMap(this.corsProtectionRule, mandatorySet);
      this.addProtectionBodyParamRuleMap(this.framingProtectionRule, mandatorySet);
      this.addProtectionBodyParamRuleMap(this.httpCacheProtectionRule, mandatorySet);
      this.addProtectionBodyParamRuleMap(this.remoteIPProtectionRule, mandatorySet);
      this.addProtectionBodyParamRuleMap(this.captchaProtectionRule, mandatorySet);
      if (!mandatorySet.isEmpty()) {
         this.mandatoryBodyParam = mandatorySet;
      }
   }

   private void addProtectionCommonParamRuleMap(HttpAPIProtectionRule protectionRule) throws APIException {
      if (protectionRule != null) {
         if (protectionRule.getProtectionParameters() != null) {
            this.putCommonParamsWithCheck(this.aggregatedCommonParamRuleMap, protectionRule.getProtectionParameters());
         }
      }
   }

   private void addProtectionQueryParamRuleMap(HttpAPIProtectionRule protectionRule, TreeSet<String> mandatorySet) throws APIException {
      if (protectionRule != null) {
         if (protectionRule.getProtectionQueryParameters() != null) {
            this.putParamsWithCheck(this.aggregatedQueryParamRuleMap, protectionRule.getProtectionQueryParameters(), mandatorySet);
         }
      }
   }

   private void addProtectionBodyParamRuleMap(HttpAPIProtectionRule protectionRule, TreeSet<String> mandatorySet) throws APIException {
      if (protectionRule != null) {
         if (protectionRule.getProtectionBodyParameters() != null) {
            this.putParamsWithCheck(this.aggregatedBodyParamRuleMap, protectionRule.getProtectionBodyParameters(), mandatorySet);
         }
      }
   }

   private void putParamsWithCheck(
      StringOrPatternKeyMap<String, WAFAppHttpAPIParam> aggregatedMap,
      StringOrPatternKeyMap<String, WAFAppHttpAPIParam> copyFromMap,
      TreeSet<String> mandatorySet
   ) throws APIException {
      for (String key : copyFromMap.getMap().keySet()) {
         if (aggregatedMap.getMap().containsKey(key)) {
            LOGGER.log(Level.SEVERE, "duplicate param rule present, with name: {0}", key);
            throw new APIException(APIErrorCode.DUPLICATE_PARAM_RULE);
         }

         aggregatedMap.getMap().put(key, copyFromMap.getMap().get(key));
         if (copyFromMap.getMap().get(key).isMandatory()) {
            mandatorySet.add(key);
         }
      }

      aggregatedMap.getPatternMapping().putAll(copyFromMap.getPatternMapping());
   }

   private void putCommonParamsWithCheck(
      StringOrPatternKeyMap<String, WAFAppHttpAPIParam> aggregatedMap, StringOrPatternKeyMap<String, WAFAppHttpAPIParam> copyFromMap
   ) throws APIException {
      for (String key : copyFromMap.getMap().keySet()) {
         if (aggregatedMap.getMap().containsKey(key)) {
            LOGGER.log(Level.SEVERE, "duplicate param rule present, with name: {0}", key);
            throw new APIException(APIErrorCode.DUPLICATE_PARAM_RULE);
         }

         aggregatedMap.getMap().put(key, copyFromMap.getMap().get(key));
      }

      aggregatedMap.getPatternMapping().putAll(copyFromMap.getPatternMapping());
   }

   @Override
   protected void initProtectionRule(DataFormat data) throws APIException, RuleException {
      super.initProtectionRule(data);
      this.csrfProtectionRuleName = data.getString("CSRF_PROTECTION");
      this.setCsrfProtectionRule((CSRFProtectionRule)this.getAPIProtectionRule(this.csrfProtectionRuleName));
      this.corsProtectionRuleName = data.getString("CORS_PROTECTION");
      this.setCorsProtectionRule((CORSAPIProtectionRule)this.getAPIProtectionRule(this.corsProtectionRuleName));
      this.framingProtectionRuleName = data.getString("FRAMING_PROTECTION");
      this.setFramingProtectionRule((FramingProtectionRule)this.getAPIProtectionRule(this.framingProtectionRuleName));
      this.httpCacheProtectionRuleName = data.getString("HTTP_CACHE_PROTECTION");
      this.setHttpCacheProtectionRule((HttpCacheProtectionRule)this.getAPIProtectionRule(this.httpCacheProtectionRuleName));
      this.remoteIpProtectionRuleName = data.getString("REMOTE_IP_PROTECTION");
      this.setRemoteIpProtectionRule((RemoteIPProtectionRule)this.getAPIProtectionRule(this.remoteIpProtectionRuleName));
      this.captchaProtectionRuleName = data.getString("CAPTCHA_PROTECTION");
      this.setCaptchaProtectionRule((CaptchaProtectionRule)this.getAPIProtectionRule(this.captchaProtectionRuleName));
      this.rateLimitProtectionRuleName = data.getString("RATE_LIMIT_PROTECTION");
      this.setRateLimitProtectionRule((RateLimitProtectionRule)this.getAPIProtectionRule(this.rateLimitProtectionRuleName));
      DataFormat rateLimitProtectionRuleData = data.getFirstChildAsFormat("RATE_LIMIT_PROTECTION");
      if (rateLimitProtectionRuleData != null) {
         this.setRateLimitProtectionRule(new RateLimitProtectionRule(this.app, rateLimitProtectionRuleData));
      }
   }

   private void initResponseHeader(DataFormat data) {
      Collection<DataFormat> responseHeaderROs = data.getAllChildAsFormat("RES_HEADER");
      if (responseHeaderROs != null) {
         this.responseHeaders = new ArrayList<>();

         for (DataFormat responseHeaderRO : responseHeaderROs) {
            WAFAppHttpAPIResponseHeader responseHeader = new WAFAppHttpAPIResponseHeader(responseHeaderRO);
            this.responseHeaders.add(responseHeader);
            if ("CORS".equals(responseHeader.getTag())) {
               if (this.corsAPIHeaders == null) {
                  this.corsAPIHeaders = new HashMap<>();
               }

               this.corsAPIHeaders.put(responseHeader.getName(), responseHeader.getValue());
            } else if ("SECURE".equals(responseHeader.getTag())) {
               if (this.secureResponseHeaders == null) {
                  this.secureResponseHeaders = new HashMap<>();
               }

               this.secureResponseHeaders.put(responseHeader.getName(), responseHeader.getValue());
            }
         }
      }
   }

   public String getUniquePath() {
      String uniquePath = this.path;
      if (this.getActionParamName() != null && this.getActionParamName() != "__Z_WAF_ACTION_PARAM__") {
         uniquePath = uniquePath + "?" + this.getActionParamName() + "=" + this.getActionParamValue();
      }

      return uniquePath;
   }

   public String getPath() {
      return this.path;
   }

   public void setPath(String path) {
      this.path = path;
   }

   public void setName() {
      this.name = this.getUniquePath();
      if (this.name.length() > 100) {
         this.name = this.name.substring(0, 99);
      }
   }

   private void setPathPattern(String regexRefResolvedPath) throws APIException {
      this.pathPattern = Pattern.compile(regexRefResolvedPath);
   }

   public Pattern getPathPattern() {
      return this.pathPattern;
   }

   public String getMethod() {
      return this.method;
   }

   public void setActionParamName(String actionParamName) {
      this.actionParamName = actionParamName;
   }

   public String getActionParamName() {
      return this.actionParamName;
   }

   public String getActualActionParamName() {
      return this.actionParamName == "__Z_WAF_ACTION_PARAM__" ? null : this.actionParamName;
   }

   public void setActionParamValue(String actionParamValue) {
      this.actionParamValue = actionParamValue;
   }

   public String getActionParamValue() {
      return this.actionParamValue;
   }

   public String getActualActionParamValue() {
      return this.actionParamValue == "__Z_WAF_ACTION_PARAM__" ? null : this.actionParamValue;
   }

   public boolean isPathPattern() {
      return this.isPathPattern;
   }

   public Collection<WAFAppHttpAPIResponseHeader> getResponseHeaders() {
      return this.responseHeaders;
   }

   public Map<String, String> getCorsAPIHeaders() {
      return this.corsAPIHeaders;
   }

   public Map<String, String> getSecureResponseHeaders() {
      return this.secureResponseHeaders;
   }

   void setDomainRule(ValueRule domainRule) {
      this.domainRule = domainRule;
   }

   public Rule getDomainRule() {
      return this.domainRule;
   }

   private void addParam(WAFAppHttpAPIParam param) {
      if (this.paramMap == null) {
         this.paramMap = new StringOrPatternKeyMap<>();
      }

      this.paramMap.put(param.getName(), param.getNamePattern(), param);
   }

   public void addQueryParamRule(WAFAppHttpAPIParam param) {
      if (this.queryParamRuleMap == null) {
         this.queryParamRuleMap = new StringOrPatternKeyMap<>();
      }

      this.queryParamRuleMap.put(param.getName(), param.getNamePattern(), param);
   }

   public void addLearnedQueryParamRule(WAFAppHttpAPIParam param) {
      this.addQueryParamRule(param);
      if (this.aggregatedQueryParamRuleMap == null) {
         this.aggregatedQueryParamRuleMap = new StringOrPatternKeyMap<>();
      }

      this.aggregatedQueryParamRuleMap.put(param.getName(), param.getNamePattern(), param);
   }

   public void addBodyParamRule(WAFAppHttpAPIParam param) {
      if (this.bodyParamRuleMap == null) {
         this.bodyParamRuleMap = new StringOrPatternKeyMap<>();
      }

      this.bodyParamRuleMap.put(param.getName(), param.getNamePattern(), param);
   }

   public void addLearnedBodyParamRule(WAFAppHttpAPIParam param) {
      this.addBodyParamRule(param);
      if (this.aggregatedBodyParamRuleMap == null) {
         this.aggregatedBodyParamRuleMap = new StringOrPatternKeyMap<>();
      }

      this.aggregatedBodyParamRuleMap.put(param.getName(), param.getNamePattern(), param);
   }

   WAFAppHttpAPIParam getCommonParamRule(String name) {
      WAFAppHttpAPIParam param = null;
      if (this.aggregatedCommonParamRuleMap != null) {
         param = this.aggregatedCommonParamRuleMap.get(name);
      }

      return param;
   }

   protected Map<String, WAFAppHttpAPIParam> getAggregatedCommonParamMap() {
      return this.aggregatedCommonParamRuleMap;
   }

   private WAFAppHttpAPIParam getQueryParamRule(String name) {
      WAFAppHttpAPIParam param = null;
      if (this.aggregatedQueryParamRuleMap != null) {
         param = this.aggregatedQueryParamRuleMap.get(name);
      }

      return param;
   }

   public HttpComponentRuleLookup getQueryParamRuleLookup() {
      return this.queryParamRuleLookup;
   }

   private WAFAppHttpAPIParam getBodyParamRule(String name) {
      WAFAppHttpAPIParam paramRule = null;
      if (this.aggregatedBodyParamRuleMap != null) {
         paramRule = this.aggregatedBodyParamRuleMap.get(name);
      }

      return paramRule;
   }

   public HttpComponentRuleLookup getBodyParamRuleLookup() {
      return this.bodyParamRuleLookup;
   }

   public void addRequestHeader(WAFAppHttpAPIRequestHeader header) {
      if (this.requestHeaderMap == null) {
         this.requestHeaderMap = new HashMap<>();
      }

      this.requestHeaderMap.put(StringUtil.toLowerCase(header.getName()), header);
      this.addRequestHeaderRule(header);
   }

   private void addRequestHeaderRule(WAFAppHttpAPIRequestHeader header) {
      if (header.name.equalsIgnoreCase("content-length")) {
         this.contentLengthRequestHeader = header;
      } else {
         if (this.requestHeaderRuleMap == null) {
            this.requestHeaderRuleMap = new StringOrPatternKeyMap<>();
         }

         this.requestHeaderRuleMap.put(StringUtil.toLowerCase(header.getName()), header.getNamePattern(), header);
      }
   }

   public void addLearnedRequestHeaderRule(WAFAppHttpAPIRequestHeader header) {
      this.addRequestHeader(header);
      if (this.aggregatedRequestHeaderMap == null) {
         this.aggregatedRequestHeaderMap = new StringOrPatternKeyMap<>();
      }

      this.aggregatedRequestHeaderMap.put(header.getName(), header.getNamePattern(), header);
   }

   public WAFAppHttpAPIRequestHeader getRequestHeader(String name) {
      return this.aggregatedRequestHeaderMap != null ? this.aggregatedRequestHeaderMap.get(name) : null;
   }

   public StringOrPatternKeyMap<String, WAFAppHttpAPIRequestHeader> getRequestHeaderRuleMap() {
      return this.requestHeaderRuleMap;
   }

   public void addAPICookie(WAFAppHttpAPICookie cookie) {
      if (this.cookieMap == null) {
         this.cookieMap = new HashMap<>();
      }

      this.cookieMap.put(cookie.getName(), cookie);
      this.addAPICookieRule(cookie);
   }

   private void addAPICookieRule(WAFAppHttpAPICookie cookie) {
      if (this.cookieMapRule == null) {
         this.cookieMapRule = new StringOrPatternKeyMap<>();
      }

      this.cookieMapRule.put(cookie.getName(), cookie.getNamePattern(), cookie);
   }

   public void addLearnedAPICookieRule(WAFAppHttpAPICookie cookie) {
      this.addAPICookie(cookie);
      if (this.aggregatedCookieMap == null) {
         this.aggregatedCookieMap = new StringOrPatternKeyMap<>();
      }

      this.aggregatedCookieMap.put(cookie.getName(), cookie.getNamePattern(), cookie);
   }

   public WAFAppHttpAPICookie getCookie(String cookieName) {
      return this.aggregatedCookieMap != null ? this.aggregatedCookieMap.get(cookieName) : null;
   }

   public StringOrPatternKeyMap<String, WAFAppHttpAPICookie> getCookieMapRule() {
      return this.cookieMapRule;
   }

   private void addPathParam(WAFAppAPIPathParam pathParam) {
      if (this.pathParamMap == null) {
         this.pathParamMap = new HashMap<>();
      }

      this.pathParamMap.put(pathParam.getName(), pathParam);
   }

   public void setPathParam(Map<String, WAFAppAPIPathParam> pathParamMap) {
      this.pathParamMap = pathParamMap;
   }

   public WAFAppAPIPathParam getPathParam(String key) {
      return this.pathParamMap.get(key);
   }

   public Map<String, WAFAppAPIPathParam> getPathParamMap() {
      return this.pathParamMap;
   }

   public void addFile(WAFAppHttpAPIFile file) {
      if (this.fileMap == null) {
         this.fileMap = new HashMap<>();
      }

      this.fileMap.put(file.getName(), file);
      this.addFileRule(file);
   }

   private void addFileRule(WAFAppHttpAPIFile file) {
      if (this.fileMapRule == null) {
         this.fileMapRule = new StringOrPatternKeyMap<>();
      }

      this.fileMapRule.put(file.getName(), file.getNamePattern(), file);
   }

   public WAFAppHttpAPIFile getFile(String name) {
      return this.fileMapRule != null ? this.fileMapRule.get(name) : null;
   }

   public StringOrPatternKeyMap<String, WAFAppHttpAPIFile> getFileMapRule() {
      return this.fileMapRule;
   }

   void setBodyRule(ValueRule bodyRule) {
      this.bodyRule = bodyRule;
   }

   public ValueRule getBodyRule() {
      return this.bodyRule;
   }

   public CSRFProtectionRule getCSRFfProtectionRule() {
      return this.csrfProtectionRule;
   }

   public CORSAPIProtectionRule getCORSProtectionRule() {
      return this.corsProtectionRule;
   }

   public RateLimitProtectionRule getRateLimitProtectionRule() {
      return this.rateLimitProtectionRule;
   }

   public FramingProtectionRule getFramingProtectionRule() {
      return this.framingProtectionRule;
   }

   public HttpCacheProtectionRule getHttpCacheProtectionRule() {
      return this.httpCacheProtectionRule;
   }

   public RemoteIPProtectionRule getRemoteIPProtectionRule() {
      return this.remoteIPProtectionRule;
   }

   public CaptchaProtectionRule getCaptchaProtectionRule() {
      return this.captchaProtectionRule;
   }

   public String getCsrfProtectionRuleName() {
      return this.csrfProtectionRuleName;
   }

   public String getCorsProtectionRuleName() {
      return this.corsProtectionRuleName;
   }

   public String getRateLimitProtectionRuleName() {
      return this.rateLimitProtectionRuleName;
   }

   public CSRFProtectionRule getCsrfProtectionRule() {
      return this.csrfProtectionRule;
   }

   private void setCsrfProtectionRule(CSRFProtectionRule csrfProtectionRule) {
      this.csrfProtectionRule = csrfProtectionRule;
   }

   public CORSAPIProtectionRule getCorsProtectionRule() {
      return this.corsProtectionRule;
   }

   private void setCorsProtectionRule(CORSAPIProtectionRule corsProtectionRule) {
      this.corsProtectionRule = corsProtectionRule;
   }

   private void setRateLimitProtectionRule(RateLimitProtectionRule rateLimitProtectionRule) {
      this.rateLimitProtectionRule = rateLimitProtectionRule;
   }

   private void setRemoteIpProtectionRule(RemoteIPProtectionRule remoteIPProtectionRule) {
      this.remoteIPProtectionRule = remoteIPProtectionRule;
   }

   private void setFramingProtectionRule(FramingProtectionRule framingProtectionRule) {
      this.framingProtectionRule = framingProtectionRule;
   }

   private void setHttpCacheProtectionRule(HttpCacheProtectionRule httpCacheProtectionRule) {
      this.httpCacheProtectionRule = httpCacheProtectionRule;
   }

   private void setCaptchaProtectionRule(CaptchaProtectionRule captchaProtectionRule) {
      this.captchaProtectionRule = captchaProtectionRule;
   }

   public String getFramingProtectionRuleName() {
      return this.framingProtectionRuleName;
   }

   public String getHttpCacheProtectionRuleName() {
      return this.httpCacheProtectionRuleName;
   }

   public String getRemoteIpProtectionRuleName() {
      return this.remoteIpProtectionRuleName;
   }

   public String getCaptchaProtectionRuleName() {
      return this.captchaProtectionRuleName;
   }

   public TreeSet<String> getMandatoryQueryParams() {
      return this.mandatoryQueryParam;
   }

   public TreeSet<String> getMandatoryBodyParams() {
      return this.mandatoryBodyParam;
   }

   public TreeSet<String> getMandatoryRequestHeaders() {
      return this.mandatoryRequestHeader;
   }

   public TreeSet<String> getMandatoryCookies() {
      return this.mandatoryCookie;
   }

   public WAFAppHttpAPIRequestHeader getContentLengthRequestHeader() {
      return this.contentLengthRequestHeader;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      data.put("PATH", this.getPath());
      if (this.isPathPattern()) {
         data.put("IS_PATH_PATTERN", this.isPathPattern());
      }

      data.put("METHOD", this.getMethod());
      if (this.getActionParamName() != null && this.getActionParamName() != "__Z_WAF_ACTION_PARAM__") {
         data.put("ACTION_PARAM_NAME", this.getActionParamName());
      }

      if (this.getActionParamValue() != null && this.getActionParamValue() != "__Z_WAF_ACTION_PARAM__") {
         data.put("ACTION_PARAM_VALUE", this.getActionParamValue());
      }

      if (this.getDomainRule() != null) {
         data.putChildViaFormat("BODY", this.getDomainRule().getData(formatter));
      }

      if (this.paramMap != null) {
         Collection<DataFormat> paramDataFormats = new ArrayList<>();

         for (WAFAppHttpAPIParam param : this.paramMap.values()) {
            paramDataFormats.add(param.getData(formatter));
         }

         data.putChildViaFormat("PARAM", paramDataFormats);
      }

      if (this.queryParamRuleMap != null) {
         Collection<DataFormat> paramDataFormats = new ArrayList<>();

         for (WAFAppHttpAPIParam param : this.queryParamRuleMap.values()) {
            paramDataFormats.add(param.getData(formatter));
         }

         data.putChildViaFormat("QUERY_PARAM", paramDataFormats);
      }

      if (this.bodyParamRuleMap != null) {
         Collection<DataFormat> paramDataFormats = new ArrayList<>();

         for (WAFAppHttpAPIParam param : this.bodyParamRuleMap.values()) {
            paramDataFormats.add(param.getData(formatter));
         }

         data.putChildViaFormat("BODY_PARAM", paramDataFormats);
      }

      if (this.requestHeaderMap != null) {
         Collection<DataFormat> headerDataFormats = new ArrayList<>();

         for (WAFAppHttpAPIRequestHeader header : this.requestHeaderMap.values()) {
            headerDataFormats.add(header.getData(formatter));
         }

         data.putChildViaFormat("REQ_HEADER", headerDataFormats);
      }

      if (this.getPathParamMap() != null) {
         Collection<DataFormat> pathParamDataFormats = new ArrayList<>();

         for (WAFAppAPIPathParam pathParam : this.getPathParamMap().values()) {
            pathParamDataFormats.add(pathParam.getData(formatter));
         }

         data.putChildViaFormat("PATH_PARAM", pathParamDataFormats);
      }

      if (this.cookieMap != null) {
         Collection<DataFormat> cookieDataFormat = new ArrayList<>();

         for (WAFAppHttpAPICookie cookie : this.cookieMap.values()) {
            cookieDataFormat.add(cookie.getData(formatter));
         }

         data.putChildViaFormat("COOKIE", cookieDataFormat);
      }

      if (this.fileMap != null) {
         Collection<DataFormat> fileDataFormats = new ArrayList<>();

         for (WAFAppHttpAPIFile file : this.fileMap.values()) {
            fileDataFormats.add(file.getData(formatter));
         }

         data.putChildViaFormat("FILE", fileDataFormats);
      }

      if (this.getBodyRule() != null) {
         data.putChildViaFormat("BODY", this.getBodyRule().getData(formatter));
      }

      if (this.getCsrfProtectionRuleName() != null) {
         data.put("CSRF_PROTECTION", this.getCsrfProtectionRuleName());
      }

      if (this.getCorsProtectionRuleName() != null) {
         data.put("CORS_PROTECTION", this.getCorsProtectionRuleName());
      }

      if (this.getFramingProtectionRuleName() != null) {
         data.put("FRAMING_PROTECTION", this.getFramingProtectionRuleName());
      }

      if (this.getHttpCacheProtectionRuleName() != null) {
         data.put("HTTP_CACHE_PROTECTION", this.getHttpCacheProtectionRuleName());
      }

      if (this.getRemoteIpProtectionRuleName() != null) {
         data.put("REMOTE_IP_PROTECTION", this.getRemoteIpProtectionRuleName());
      }

      if (this.getCaptchaProtectionRuleName() != null) {
         data.put("CAPTCHA_PROTECTION", this.getCaptchaProtectionRuleName());
      }

      if (this.getResponseHeaders() != null) {
         data.putChildViaFormat("RES_HEADER", this.getResponseHeaders().stream().map(res -> {
            return res.getData(formatter);
         }).collect(Collectors.toList()));
      }

      return data;
   }
}
