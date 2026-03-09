package com.zoho.waf.api.protection;

import com.zoho.waf.agent.WAFAgentRuleEngineManager;
import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.error.APIErrorCode;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.api.http.WAFAppHttpAPICookie;
import com.zoho.waf.api.http.WAFAppHttpAPIParam;
import com.zoho.waf.api.http.WAFAppHttpAPIRequestHeader;
import com.zoho.waf.api.protection.attack.HttpAPIAttackProtection;
import com.zoho.waf.api.protection.attack.pathtraversal.PathTraversalProtection;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.MapUtil;
import com.zoho.waf.util.StringOrPatternKeyMap;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.DataFormattable;
import com.zoho.waf.util.format.FormatFactory;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public class HttpAPIProtectionRule extends Rule implements DataFormattable {
   private static final Logger LOGGER = Logger.getLogger(HttpAPIProtectionRule.class.getName());
   public static final String RESOURCE_NAME = "HttpAPIProtectionRule";
   public static final String PARAM = "PARAM";
   public static final String TYPE = "TYPE";
   public static final String QUERY_PARAM = "QUERY_PARAM";
   public static final String BODY_PARAM = "BODY_PARAM";
   public static final String REQ_HEADER = "REQ_HEADER";
   public static final String COOKIE = "COOKIE";
   public static final String PATH_PARAM = "PATH_PARAM";
   private WAFApp app;
   private String type;
   private HttpAPIProtectionRule.API_PROTECTION_TYPE protectionType;
   private StringOrPatternKeyMap<String, WAFAppHttpAPIParam> apiProtectionParams;
   private StringOrPatternKeyMap<String, WAFAppHttpAPIParam> apiProtectionQueryParams;
   private StringOrPatternKeyMap<String, WAFAppHttpAPIParam> apiProtectionBodyParams;
   private StringOrPatternKeyMap<String, WAFAppHttpAPIRequestHeader> apiProtectionReqHeaders = new StringOrPatternKeyMap<>();
   private StringOrPatternKeyMap<String, WAFAppHttpAPICookie> apiProtectionCookies = new StringOrPatternKeyMap<>();

   public HttpAPIProtectionRule(WAFApp app, DataFormat data) throws RuleException, APIException {
      super(WAFAgentRuleEngineManager.getInstance(), null, data);
      this.app = app;
      this.type = data.getString("TYPE");
      this.protectionType = HttpAPIProtectionRule.API_PROTECTION_TYPE.valueOf(this.type.toUpperCase());
      this.initHeaders(data);
      this.initParameters(data);
      this.initCookies(data);
   }

   public void update(DataFormat data) throws RuleException, APIException {
      this.apiProtectionParams = new StringOrPatternKeyMap<>();
      this.apiProtectionReqHeaders = new StringOrPatternKeyMap<>();
      this.apiProtectionCookies = new StringOrPatternKeyMap<>();
      this.initHeaders(data);
      this.initParameters(data);
      this.initCookies(data);
   }

   private void initCookies(DataFormat data) throws RuleException, APIException {
      if (data.getAllChildAsFormat("COOKIE") != null) {
         for (DataFormat cookieData : data.getAllChildAsFormat("COOKIE")) {
            WAFAppHttpAPICookie cookie = new WAFAppHttpAPICookie(this.app, cookieData);
            this.apiProtectionCookies.put(cookie.getName(), cookie.getNamePattern(), cookie);
         }
      }
   }

   private void initParameters(DataFormat data) throws RuleException, APIException {
      if (data.getAllChildAsFormat("PARAM") != null) {
         this.apiProtectionParams = new StringOrPatternKeyMap<>();

         for (DataFormat paramData : data.getAllChildAsFormat("PARAM")) {
            WAFAppHttpAPIParam param = new WAFAppHttpAPIParam(this.app, paramData);
            this.apiProtectionParams.put(param.getName(), param.getNamePattern(), param);
         }
      }

      if (data.getAllChildAsFormat("QUERY_PARAM") != null) {
         this.apiProtectionQueryParams = new StringOrPatternKeyMap<>();

         for (DataFormat paramData : data.getAllChildAsFormat("QUERY_PARAM")) {
            WAFAppHttpAPIParam param = new WAFAppHttpAPIParam(this.app, paramData);
            this.apiProtectionQueryParams.put(param.getName(), param.getNamePattern(), param);
         }
      }

      if (data.getAllChildAsFormat("BODY_PARAM") != null) {
         this.apiProtectionBodyParams = new StringOrPatternKeyMap<>();

         for (DataFormat paramData : data.getAllChildAsFormat("BODY_PARAM")) {
            WAFAppHttpAPIParam param = new WAFAppHttpAPIParam(this.app, paramData);
            this.apiProtectionBodyParams.put(param.getName(), param.getNamePattern(), param);
         }
      }
   }

   private void initHeaders(DataFormat data) throws RuleException, APIException {
      if (data.getAllChildAsFormat("REQ_HEADER") != null) {
         for (DataFormat headerData : data.getAllChildAsFormat("REQ_HEADER")) {
            WAFAppHttpAPIRequestHeader header = new WAFAppHttpAPIRequestHeader(this.app, headerData);
            if (header.getName().equalsIgnoreCase("content-length")) {
               LOGGER.log(Level.SEVERE, "content-length header shouldn't be configured in protection rule");
               throw new APIException(APIErrorCode.INVALID_HEADER_RULE);
            }

            this.apiProtectionReqHeaders.put(header.getName(), header.getNamePattern(), header);
         }
      }
   }

   @Override
   public void create() {
   }

   @Override
   public void update(Object input) {
   }

   public WAFAppHttpAPIParam getQueryOrCommonParameterRule(String name) {
      WAFAppHttpAPIParam param = null;
      if (this.apiProtectionQueryParams != null) {
         param = this.apiProtectionQueryParams.get(name);
      }

      if (param == null) {
         param = this.getParameterRule(name);
      }

      return param;
   }

   public WAFAppHttpAPIParam getBodyOrCommonParameterRule(String name) {
      WAFAppHttpAPIParam param = this.getBodyParameterRule(name);
      if (param == null) {
         param = this.getParameterRule(name);
      }

      return param;
   }

   public WAFAppHttpAPIParam getBodyParameterRule(String name) {
      return this.apiProtectionBodyParams != null ? this.apiProtectionBodyParams.get(name) : null;
   }

   private WAFAppHttpAPIParam getParameterRule(String name) {
      return this.apiProtectionParams != null ? this.apiProtectionParams.get(name) : null;
   }

   public WAFAppHttpAPIRequestHeader getProtectionHeader(String name) {
      return this.apiProtectionReqHeaders.get(name);
   }

   public WAFAppHttpAPICookie getProtectionCookie(String name) {
      return this.apiProtectionCookies.get(name);
   }

   public StringOrPatternKeyMap<String, WAFAppHttpAPIParam> getProtectionParameters() {
      return this.apiProtectionParams;
   }

   public StringOrPatternKeyMap<String, WAFAppHttpAPIRequestHeader> getProtectionHeaders() {
      return this.apiProtectionReqHeaders;
   }

   public StringOrPatternKeyMap<String, WAFAppHttpAPICookie> getProtectionCookies() {
      return this.apiProtectionCookies;
   }

   public StringOrPatternKeyMap<String, WAFAppHttpAPIParam> getProtectionQueryParameters() {
      return this.apiProtectionQueryParams;
   }

   public StringOrPatternKeyMap<String, WAFAppHttpAPIParam> getProtectionBodyParameters() {
      return this.apiProtectionBodyParams;
   }

   public String getType() {
      return this.type;
   }

   public HttpAPIProtectionRule.API_PROTECTION_TYPE getProtectionType() {
      return this.protectionType;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat dataFormat = super.getData(formatter);
      dataFormat.put("TYPE", this.type);
      if (MapUtil.isNotEmpty(this.apiProtectionParams)) {
         dataFormat.putChildViaFormat("PARAM", this.getProtectionParameters().values().stream().map(res -> {
            return res.getData(formatter);
         }).collect(Collectors.toList()));
      }

      if (MapUtil.isNotEmpty(this.apiProtectionQueryParams)) {
         dataFormat.putChildViaFormat("QUERY_PARAM", this.apiProtectionQueryParams.values().stream().map(res -> {
            return res.getData(formatter);
         }).collect(Collectors.toList()));
      }

      if (MapUtil.isNotEmpty(this.apiProtectionBodyParams)) {
         dataFormat.putChildViaFormat("BODY_PARAM", this.apiProtectionBodyParams.values().stream().map(res -> {
            return res.getData(formatter);
         }).collect(Collectors.toList()));
      }

      if (!this.apiProtectionReqHeaders.isEmpty()) {
         dataFormat.putChildViaFormat("REQ_HEADER", this.getProtectionHeaders().values().stream().map(res -> {
            return res.getData(formatter);
         }).collect(Collectors.toList()));
      }

      if (!this.apiProtectionCookies.isEmpty()) {
         dataFormat.putChildViaFormat("COOKIE", this.getProtectionCookies().values().stream().map(res -> {
            return res.getData(formatter);
         }).collect(Collectors.toList()));
      }

      return dataFormat;
   }

   public static HttpAPIProtectionRule getInstance(WAFApp app, DataFormat dataFormat) throws RuleException, APIException {
      HttpAPIProtectionRule.API_PROTECTION_TYPE type = HttpAPIProtectionRule.API_PROTECTION_TYPE.valueOf(StringUtil.toUpperCase(dataFormat.getString("TYPE")));
      return getInstance(app, type, dataFormat);
   }

   public static HttpAPIProtectionRule getInstance(WAFApp app, HttpAPIProtectionRule.API_PROTECTION_TYPE type, DataFormat dataFormat) throws RuleException, APIException {
      switch (type) {
         case AUTHENTICATION:
            return new AuthenticationRule(app, dataFormat);
         case AUTHORIZATION:
            return new AuthorizationRule(app, dataFormat);
         case CAPTCHA_PROTECTION:
            return new CaptchaProtectionRule(app, dataFormat);
         case CSRF_PROTECTION:
            return new CSRFProtectionRule(app, dataFormat);
         case CORS_PROTECTION:
            return new CORSAPIProtectionRule(app, dataFormat);
         case METHOD_PROTECTION:
            return new HttpMethodProtectionRule(app, dataFormat);
         case FRAMING_PROTECTION:
            return new FramingProtectionRule(app, dataFormat);
         case HSTS_PROTECTION:
            return new HSTSAPIProtectionRule(app, dataFormat);
         case HTTP_CACHE_PROTECTION:
            return new HttpCacheProtectionRule(app, dataFormat);
         case MATRIX_PARAM_PROTECTION:
            return new MatrixParamAPIProtectionRule(app, dataFormat);
         case REMOTE_IP_PROTECTION:
            return new RemoteIPProtectionRule(app, dataFormat);
         case GEO_FENCE_PROTECTION:
            return new GeoFenceProtectionRule(app, dataFormat);
         case SQL_INJECTION_PROTECTION:
         case SSRF_PROTECTION:
         case XSS_PROTECTION:
         case OS_COMMAND_INJECTION_PROTECTION:
         case CODE_INJECTION_PROTECTION:
            return new HttpAPIAttackProtection(app, dataFormat);
         case PATH_TRAVERSAL_PROTECTION:
            return new PathTraversalProtection(app, dataFormat);
         case RATE_LIMIT_PROTECTION:
            return new RateLimitProtectionRule(app, dataFormat);
         default:
            return null;
      }
   }

   public static enum API_PROTECTION_TYPE {
      AUTHENTICATION("AuthenticationRule"),
      AUTHORIZATION("AuthorizationRule"),
      CAPTCHA_PROTECTION("CaptchaProtectionRule"),
      CORS_PROTECTION("CORSAPIProtectionRule"),
      CSRF_PROTECTION("CSRFProtectionRule"),
      METHOD_PROTECTION("HttpMethodProtectionRule"),
      FRAMING_PROTECTION("FramingProtectionRule"),
      HTTP_CACHE_PROTECTION("HttpCacheProtectionRule"),
      HSTS_PROTECTION("HSTSAPIProtectionRule"),
      MATRIX_PARAM_PROTECTION("MatrixParamProtectionRule"),
      REMOTE_IP_PROTECTION("RemoteIPProtectionRule"),
      SQL_INJECTION_PROTECTION("SQLInjectionProtection"),
      PATH_TRAVERSAL_PROTECTION("PathTraversalProtectionRule"),
      SSRF_PROTECTION("SSRFProtection"),
      XSS_PROTECTION("XSSProtection"),
      OS_COMMAND_INJECTION_PROTECTION("CommandInjectionProtection"),
      CODE_INJECTION_PROTECTION("CodeInjectionProtection"),
      RATE_LIMIT_PROTECTION("RateLimitProtectionRule"),
      GEO_FENCE_PROTECTION("GeoFenceProtectionRule");

      private String resourceName;

      private API_PROTECTION_TYPE(String name) {
         this.resourceName = name;
      }

      public String getResourceName() {
         return this.resourceName;
      }

      // $VF: synthetic method
      private static HttpAPIProtectionRule.API_PROTECTION_TYPE[] $values() {
         return new HttpAPIProtectionRule.API_PROTECTION_TYPE[]{
            AUTHENTICATION,
            AUTHORIZATION,
            CAPTCHA_PROTECTION,
            CORS_PROTECTION,
            CSRF_PROTECTION,
            METHOD_PROTECTION,
            FRAMING_PROTECTION,
            HTTP_CACHE_PROTECTION,
            HSTS_PROTECTION,
            MATRIX_PARAM_PROTECTION,
            REMOTE_IP_PROTECTION,
            SQL_INJECTION_PROTECTION,
            PATH_TRAVERSAL_PROTECTION,
            SSRF_PROTECTION,
            XSS_PROTECTION,
            OS_COMMAND_INJECTION_PROTECTION,
            CODE_INJECTION_PROTECTION,
            RATE_LIMIT_PROTECTION,
            GEO_FENCE_PROTECTION
         };
      }
   }
}
