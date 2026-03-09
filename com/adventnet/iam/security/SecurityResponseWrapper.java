package com.adventnet.iam.security;

import com.zoho.security.eventfw.pojos.log.ZSEC_INVALID_CLICKJACKING_PREVENTION;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.util.StringUtil;
import java.io.IOException;
import java.io.PrintWriter;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.ServletOutputStream;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpServletResponseWrapper;
import org.json.JSONArray;
import org.json.JSONObject;

public class SecurityResponseWrapper extends HttpServletResponseWrapper {
   private static final Logger LOGGER = Logger.getLogger(SecurityResponseWrapper.class.getName());
   protected static final String XFRAME_HEADER_NAME = "X-Frame-Options";
   protected static final String CSP_HEADER_NAME = "Content-Security-Policy";
   protected static final String CSP_REPORT_ONLY_HEADER_NAME = "Content-Security-Policy-Report-Only";
   public static final String API_RATE_LIMIT_HEADER_NAME = "X-Rate-Limit";
   private static final String XFRAME_EXCLUDE_COOKIE_NAME = "_zxor";
   private static final Pattern REDIRECT_EXCLUDE_PATTERN = Pattern.compile(
      "https://accounts.(localzoho|zoho).com/login|https://gadgets.(localzoho|zoho).com/googledocs"
   );
   private static final List<String> DYNAMIC_HEADERS = Arrays.asList("X-Frame-Options", "Access-Control-Allow-Origin");
   private static final List<String> CACHE_HEADERS_LIST = Arrays.asList("Cache-Control", "Pragma", "Expires");
   private static final List<String> CSP_AND_COOKIE_HEADERS = Arrays.asList(
      "Content-Security-Policy", "Content-Security-Policy-Report-Only", "Set-Cookie", "Set-Cookie2"
   );
   private static final int DEFAULT_SIZE = 5;
   private boolean isAPIAuthenticatedViaCookie = false;
   private PrintWriter printWriter = null;
   private ServletOutputStream servletOutputStream = null;
   private Map<String, ResponseHeaderRule> configuredHeaders = null;
   private Map<String, Object> responseInfo = null;
   private boolean isStaticHeadersChecked;
   private boolean isDynamicHeadersChecked;
   private static final String CONTENT_ENCODING = "Content-Encoding";
   private boolean isContentLengthSetForPE = false;
   private static final String ALLOW_FULL_SERVICE_INTEGRATION = "allowfullintegration";

   public SecurityResponseWrapper(HttpServletResponse response) {
      super(response);
   }

   public void addDateHeader(String name, long date) {
      if (!this.isConfiguredHeader(name)) {
         super.addDateHeader(name, date);
      }
   }

   public void addIntHeader(String name, int value) {
      if (ResponseHeader.NAME.CONTENT_LENGTH.getName().equalsIgnoreCase(name) && ResponseUtil.isResponsePayloadEncryptionEnabled()) {
         this.isContentLengthSetForPE = true;
      } else if (!this.isConfiguredHeader(name)) {
         super.addIntHeader(name, value);
      }
   }

   public void addHeader(String name, String value) {
      if ("Content-Encoding".equalsIgnoreCase(name) && "gzip".equalsIgnoreCase(value) && ResponseUtil.isResponsePayloadEncryptionEnabled()) {
         super.addHeader("Waf-Content-Encoding", "aesgcm,gzip");
      } else if (ResponseHeader.NAME.CONTENT_LENGTH.getName().equalsIgnoreCase(name) && ResponseUtil.isResponsePayloadEncryptionEnabled()) {
         this.isContentLengthSetForPE = true;
      } else {
         if (ResponseHeader.NAME.LOCATION.getName().equalsIgnoreCase(name)) {
            HttpServletRequest request = SecurityUtil.getCurrentRequest();
            if (SecurityUtil.isValid(value) && request != null) {
               SecurityFilterProperties sfp = SecurityFilterProperties.getInstance(request);
               if ((sfp.isFullPayloadEncryptionEnabled() || sfp.isRequestPayloadEncryptionEnabled()) && SecurityUtil.isPayloadEncryptionHeaderExist(request)) {
                  value = this.encryptQueryParamsOfRedirectUrl(value, request.getHeader("Waf-Encryption-Key"));
               }

               SecurityRequestWrapper securedRequest = (SecurityRequestWrapper)request;
               if (securedRequest.getForwardedHost() != null && request.getProtocol().equals("HTTP/1.0")) {
                  value = this.constructAbsoluteUrlFromRelative(value);
               }
            }
         }

         if ("Content-Security-Policy".equalsIgnoreCase(name) || !this.isConfiguredHeader(name)) {
            super.addHeader(name, value);
         }
      }
   }

   public void setDateHeader(String name, long date) {
      if (!this.isConfiguredHeader(name)) {
         super.setDateHeader(name, date);
      }
   }

   public void setIntHeader(String name, int value) {
      if (ResponseHeader.NAME.CONTENT_LENGTH.getName().equalsIgnoreCase(name) && ResponseUtil.isResponsePayloadEncryptionEnabled()) {
         this.isContentLengthSetForPE = true;
      } else if (!this.isConfiguredHeader(name)) {
         super.setIntHeader(name, value);
      }
   }

   public void setHeader(String name, String value) {
      if (ResponseUtil.isResponsePayloadEncryptionEnabled()) {
         if ("Content-Encoding".equalsIgnoreCase(name) && "gzip".equalsIgnoreCase(value)) {
            super.setHeader("Waf-Content-Encoding", "aesgcm,gzip");
            return;
         }

         if (ResponseHeader.NAME.CONTENT_LENGTH.getName().equalsIgnoreCase(name)) {
            this.isContentLengthSetForPE = true;
            return;
         }
      }

      if (ResponseHeader.NAME.LOCATION.getName().equalsIgnoreCase(name)) {
         HttpServletRequest request = SecurityUtil.getCurrentRequest();
         if (SecurityUtil.isValid(value) && request != null) {
            SecurityFilterProperties sfp = SecurityFilterProperties.getInstance(request);
            if ((sfp.isFullPayloadEncryptionEnabled() || sfp.isRequestPayloadEncryptionEnabled()) && SecurityUtil.isPayloadEncryptionHeaderExist(request)) {
               value = this.encryptQueryParamsOfRedirectUrl(value, request.getHeader("Waf-Encryption-Key"));
            }

            SecurityRequestWrapper securedRequest = (SecurityRequestWrapper)request;
            if (securedRequest.getForwardedHost() != null && request.getProtocol().equals("HTTP/1.0")) {
               value = this.constructAbsoluteUrlFromRelative(value);
            }
         }
      }

      if ("Content-Security-Policy".equalsIgnoreCase(name) || CACHE_HEADERS_LIST.contains(name) || !this.isConfiguredHeader(name)) {
         super.setHeader(name, value);
      }
   }

   void setHeaderToSuper(String name, String value) {
      super.setHeader(name, value);
   }

   void addHeaderToSuper(String name, String value) {
      super.addHeader(name, value);
   }

   public void sendRedirect(String location) throws IOException {
      HttpServletRequest request = SecurityUtil.getCurrentRequest();
      if (SecurityUtil.isValid(location) && request != null) {
         SecurityFilterProperties sfp = SecurityFilterProperties.getInstance(request);
         if (sfp.addURLParamFrameoriginToRedirectURL()) {
            String frameoriginParamValue = request.getParameter("frameorigin");
            if (frameoriginParamValue != null) {
               location = this.appendFrameoriginParamToRedirectUrl(location, frameoriginParamValue);
            }
         }

         if (SecurityUtil.isRequestPayloadEncryptionEnabled(sfp) && SecurityUtil.isPayloadEncryptionHeaderExist(request)) {
            location = this.encryptQueryParamsOfRedirectUrl(location, request.getHeader("Waf-Encryption-Key"));
         }

         SecurityRequestWrapper securedRequest = (SecurityRequestWrapper)request;
         if (securedRequest.getForwardedHost() != null && request.getProtocol().equals("HTTP/1.0")) {
            location = this.constructAbsoluteUrlFromRelative(location);
         }
      }

      if (!this.isConfiguredHeader(ResponseHeader.NAME.LOCATION.getName())) {
         super.sendRedirect(location);
      }
   }

   private String constructAbsoluteUrlFromRelative(String location) {
      HttpServletRequest request = SecurityUtil.getCurrentRequest();

      try {
         URI uri = new URI(location);
         if (!uri.isAbsolute()) {
            StringBuffer url = SecurityUtil.getRequestDomain(request);
            url.append(location);
            location = url.toString();
         }
      } catch (URISyntaxException var5) {
         LOGGER.log(Level.WARNING, "Invalid Redirect URL, Exception : {0}", new Object[]{var5.getMessage()});
      }

      return location;
   }

   private String encryptQueryParamsOfRedirectUrl(String redirectUrl, String wafEncryptionKey) {
      URI uri = null;

      try {
         uri = new URI(redirectUrl);
      } catch (URISyntaxException var10) {
         LOGGER.log(Level.WARNING, "Payload Encryption :: Invalid Redirect URL, Exception : {0}", new Object[]{var10.getMessage()});
         throw new IAMSecurityException("INVALID_REDIRECT_URL");
      }

      if (uri != null && this.isSameDomainRedirection(uri, redirectUrl)) {
         String queryString = uri.getQuery();
         if (queryString != null) {
            try {
               String encryptedQs = EncryptUtil.encrypt(queryString, SecurityUtil.getPayloadEncryptionKey(SecurityUtil.getCurrentRequest()));
               int queryIndex = redirectUrl.indexOf("?");
               int fragmentIndex = redirectUrl.indexOf("#");
               if (fragmentIndex != -1) {
                  String redirectUrlWithEncryptedParam = redirectUrl.substring(0, fragmentIndex);
               }

               String var12 = redirectUrl.substring(0, queryIndex);
               var12 = var12 + "?" + encryptedQs;
               if (fragmentIndex != -1) {
                  var12 = var12 + redirectUrl.substring(fragmentIndex);
               }

               return var12;
            } catch (Exception var9) {
               LOGGER.log(Level.SEVERE, "Payload Encryption :: Unable to decrypt the Request Payload, Error : {0}", var9.getMessage());
               throw new IAMSecurityException("UNABLE_TO_DECRYPT");
            }
         }
      }

      return redirectUrl;
   }

   private boolean isSameDomainRedirection(URI uri, String redirectUrl) {
      boolean isSameDomainRedirection = false;
      if (uri != null) {
         if (SecurityUtil.isValidScheme(uri.getScheme()) || redirectUrl.startsWith("//")) {
            String redirectUrlDomain = uri.getHost();
            if (redirectUrlDomain != null && uri.getPort() != -1) {
               redirectUrlDomain = redirectUrlDomain + ":" + Integer.toString(uri.getPort());
            }

            if (SecurityUtil.getRequestDomain().equals(redirectUrlDomain)) {
               isSameDomainRedirection = true;
            }
         } else if (uri.getScheme() == null && uri.getHost() == null) {
            isSameDomainRedirection = true;
         }
      }

      return isSameDomainRedirection;
   }

   private String appendFrameoriginParamToRedirectUrl(String redirectUrl, String frameoriginParamValue) {
      URI uri = null;

      try {
         uri = new URI(redirectUrl);
      } catch (URISyntaxException var9) {
         LOGGER.log(Level.WARNING, "Invalid Redirect URL");
      }

      if (uri != null) {
         boolean appendFrameoriginParam = this.isSameDomainRedirection(uri, redirectUrl);
         if (appendFrameoriginParam) {
            String queryString = uri.getQuery();
            if (queryString == null || !queryString.contains("frameorigin=")) {
               String separator = "";
               if (queryString == null) {
                  separator = "?";
               } else if (queryString.length() > 0) {
                  separator = "&";
               }

               String foParamValue = separator + "frameorigin=" + frameoriginParamValue;
               String fragment = uri.getFragment();
               if (fragment == null) {
                  redirectUrl = redirectUrl + foParamValue;
               } else {
                  redirectUrl = redirectUrl.substring(0, redirectUrl.indexOf("#")) + foParamValue + "#" + fragment;
               }
            }
         }
      }

      return redirectUrl;
   }

   public void setContentType(String type) {
      if (!this.isConfiguredHeader(ResponseHeader.NAME.CONTENT_TYPE.getName())) {
         super.setContentType(type);
      }
   }

   public void setContentLength(int len) {
      if (!this.isConfiguredHeader(ResponseHeader.NAME.CONTENT_LENGTH.getName())) {
         if (ResponseUtil.isResponsePayloadEncryptionEnabled()) {
            this.isContentLengthSetForPE = true;
         } else {
            super.setContentLength(len);
         }
      }
   }

   public void setContentLengthLong(long length) {
      if (!this.isConfiguredHeader(ResponseHeader.NAME.CONTENT_LENGTH.getName())) {
         if (ResponseUtil.isResponsePayloadEncryptionEnabled()) {
            this.isContentLengthSetForPE = true;
         } else {
            super.setContentLengthLong(length);
         }
      }
   }

   public void reset() {
      super.reset();
      this.setAllResponseHeaders();
   }

   public ServletOutputStream getOutputStream() throws IOException {
      if (this.servletOutputStream == null) {
         String jsonImpurity = this.getJsonImpurity();
         if (SecurityUtil.isValid(jsonImpurity)) {
            this.servletOutputStream = new SecurityServletOutPutStream(super.getOutputStream());
            this.servletOutputStream.write(jsonImpurity.getBytes());
         } else if (ResponseUtil.isResponsePayloadEncryptionEnabled()) {
            this.servletOutputStream = new SecurityServletOutPutStream(super.getOutputStream());
         } else {
            this.servletOutputStream = super.getOutputStream();
         }
      }

      return this.servletOutputStream;
   }

   public PrintWriter getWriter() throws IOException {
      if (this.printWriter == null) {
         String jsonImpurity = this.getJsonImpurity();
         if (SecurityUtil.isValid(jsonImpurity)) {
            this.printWriter = new SecurityPrintWriter(super.getWriter());
            this.printWriter.append(jsonImpurity);
         } else if (ResponseUtil.isResponsePayloadEncryptionEnabled()) {
            this.printWriter = new SecurityPrintWriter(super.getWriter());
         } else {
            this.printWriter = super.getWriter();
         }
      }

      return this.printWriter;
   }

   PrintWriter getPrintWriter() {
      return this.printWriter;
   }

   ServletOutputStream getServletOutputStream() {
      return this.servletOutputStream;
   }

   void setCacheControlHeaders(SecurityFilterProperties securityFilterConfig, SecurityRequestWrapper securedRequest) {
      List<String> disabledCacheHeaders = null;
      if (securedRequest != null) {
         ActionRule actionRule = (ActionRule)securedRequest.getAttribute("urlrule");
         if (actionRule != null && actionRule.getDisabledCacheHeaders() != null) {
            disabledCacheHeaders = actionRule.getDisabledCacheHeaders();
         }
      }

      if (disabledCacheHeaders == null || !disabledCacheHeaders.contains("all")) {
         for (ResponseHeaderRule cacheHeaderRule : securityFilterConfig.getSafeResponseHeaderRules("cache-headers")) {
            if (disabledCacheHeaders == null || !disabledCacheHeaders.contains(cacheHeaderRule.getHeaderName())) {
               this.setHeaderToSuper(cacheHeaderRule.getHeaderName(), cacheHeaderRule.getHeaderValue());
            }
         }
      }
   }

   void setConnectionHeaders(SecurityFilterProperties securityFilterConfig) {
      for (ResponseHeaderRule connectionHeaderRule : securityFilterConfig.getSafeResponseHeaderRules("connection-headers")) {
         this.setHeaderToSuper(connectionHeaderRule.getHeaderName(), connectionHeaderRule.getHeaderValue());
      }
   }

   public Map<String, ResponseHeaderRule> getConfiguredHeaders() {
      if (this.configuredHeaders == null || this.configuredHeaders.isEmpty()) {
         HttpServletRequest request = SecurityUtil.getCurrentRequest();
         if (request != null) {
            SecurityRequestWrapper securedRequest = (SecurityRequestWrapper)request;
            ActionRule actionRule = (ActionRule)securedRequest.getAttribute("urlrule");
            if (actionRule != null) {
               this.configuredHeaders = actionRule.getResponseHeaderRules();
            } else {
               LOGGER.log(Level.SEVERE, "Action Rule is empty for the request URI : {0}", securedRequest.getRequestURI());
            }
         }
      }

      return this.configuredHeaders;
   }

   private boolean isConfiguredHeader(String name) {
      if (this.getConfiguredHeaders() != null && this.getConfiguredHeaders().containsKey(name)) {
         return true;
      } else {
         HttpServletRequest request = SecurityUtil.getCurrentRequest();
         if (request != null) {
            SecurityRequestWrapper securedRequest = (SecurityRequestWrapper)request;
            SecurityFilterProperties securityFilterProperties = SecurityFilterProperties.getInstance(securedRequest);
            ActionRule actionRule = securedRequest.getURLActionRule();
            if (actionRule != null
               && !actionRule.isPublicURL()
               && securityFilterProperties.getSafeResponseHeaderRules("cache-headers") != null
               && CACHE_HEADERS_LIST.contains(name)) {
               return true;
            }
         }

         return false;
      }
   }

   private ResponseLogRule getResponseLogRule(SecurityRequestWrapper securedRequest) {
      SecurityFilterProperties filterProps = SecurityFilterProperties.getInstance(securedRequest);
      ActionRule rule = securedRequest.getURLActionRule();
      if (filterProps.isLogResponseEnabled()
         && (
            filterProps.getExcludeURLsInLogResponse() == null
               || !filterProps.getExcludeURLsInLogResponse().matcher(securedRequest.getValidatedRequestPath()).matches()
         )
         && rule != null) {
         ResponseRule responseRule = rule.getResponseRule();
         if (responseRule != null) {
            ResponseLogRule logRule = responseRule.getResponseLogRule();
            if (logRule != null) {
               String contentType = this.getContentType();
               if (contentType != null) {
                  contentType = contentType.split(";")[0];
               }

               if (logRule.getAllowedContentTypes() != null && logRule.getAllowedContentTypes().contains(contentType)) {
                  return logRule;
               }
            }
         }
      }

      return null;
   }

   private boolean isJSONResponse() {
      String contentType = this.getContentType();
      return SecurityUtil.isValid(contentType) ? StringUtil.toLowerCase(contentType).contains("json") : false;
   }

   private String getJsonImpurity() {
      SecurityRequestWrapper securedRequest = (SecurityRequestWrapper)SecurityUtil.getCurrentRequest();
      if (securedRequest != null) {
         ActionRule rule = securedRequest.getURLActionRule();
         if (rule != null) {
            String jsonImpurity = rule.getJSONImpurity();
            if (this.isJSONResponse() && (!rule.isAPI() || this.isAPIAuthenticatedViaCookie)) {
               return jsonImpurity;
            }
         }
      }

      return null;
   }

   public void setApiAuthenticatedViaCookie() {
      this.isAPIAuthenticatedViaCookie = true;
   }

   void setAllResponseHeaders() {
      HttpServletRequest request = SecurityUtil.getCurrentRequest();
      this.setAllResponseHeaders(request, SecurityFilterProperties.getInstance(request));
   }

   void setAllResponseHeaders(HttpServletRequest request, SecurityFilterProperties securityFilterConfig) {
      if (request != null && (!this.isStaticHeadersChecked || !this.isDynamicHeadersChecked)) {
         boolean skipHeaderValidationAPIMode = false;
         if (request instanceof SecurityRequestWrapper) {
            skipHeaderValidationAPIMode = ((SecurityRequestWrapper)request).skipHeaderValidationAPIMode;
         }

         Map<String, ResponseHeaderRule> responseHeaderRuleMap = null;
         ActionRule actionRule = (ActionRule)request.getAttribute("urlrule");
         if (actionRule != null) {
            responseHeaderRuleMap = actionRule.getResponseHeaderRules();
         } else {
            responseHeaderRuleMap = securityFilterConfig.getDefaultResponseHeaderMap();
            List<String> disableSafeHeaders = securityFilterConfig.getDefaultDisableSafeHeaders();

            for (ResponseHeaderRule responseHeaderRule : securityFilterConfig.getSafeResponseHeaderRules("secure-headers")) {
               if (!disableSafeHeaders.contains(responseHeaderRule.getHeaderName())) {
                  responseHeaderRuleMap.put(responseHeaderRule.getHeaderName(), responseHeaderRule);
               }
            }
         }

         if (!this.isStaticHeadersChecked) {
            this.setStaticHeaders(request, responseHeaderRuleMap, securityFilterConfig, skipHeaderValidationAPIMode);
         }

         if (!this.isDynamicHeadersChecked) {
            this.setDynamicHeaders((SecurityRequestWrapper)request, responseHeaderRuleMap, securityFilterConfig, skipHeaderValidationAPIMode);
         }
      }
   }

   void setStaticHeaders(
      HttpServletRequest request,
      Map<String, ResponseHeaderRule> responseHeaderRuleMap,
      SecurityFilterProperties securityFilterConfig,
      boolean skipHeaderValidationAPIMode
   ) {
      if (request != null && responseHeaderRuleMap != null && !responseHeaderRuleMap.isEmpty() && !skipHeaderValidationAPIMode) {
         this.isStaticHeadersChecked = true;

         for (ResponseHeaderRule responseHeaderRule : responseHeaderRuleMap.values()) {
            String responseHeaderName = responseHeaderRule.getHeaderName();
            String responseHeaderValue = responseHeaderRule.getHeaderValue();
            if (!DYNAMIC_HEADERS.contains(responseHeaderName)) {
               if ("Content-Type".equals(responseHeaderName)) {
                  super.setContentType(responseHeaderValue);
               } else if (!"Content-Security-Policy-Report-Only".equalsIgnoreCase(responseHeaderName)
                  && !"Content-Security-Policy".equalsIgnoreCase(responseHeaderName)) {
                  if ("Content-Encoding".equalsIgnoreCase(responseHeaderName)
                     && "gzip".equalsIgnoreCase(responseHeaderValue)
                     && ResponseUtil.isResponsePayloadEncryptionEnabled()) {
                     this.setHeaderToSuper("Waf-Content-Encoding", "aesgcm,gzip");
                  } else {
                     this.setHeaderToSuper(responseHeaderName, responseHeaderValue);
                  }
               } else {
                  if (responseHeaderValue.contains("${report_uri}")) {
                     WAFAgentProxy agentProxy = securityFilterConfig.getAgentProxy();
                     if (!securityFilterConfig.isCSPReportURIEnabled() || agentProxy == null || !agentProxy.isApiHttpResponseCSPReportURIEnabled()) {
                        continue;
                     }

                     if (!securityFilterConfig.isDevelopmentMode()) {
                        String reportURI = agentProxy.getApiHttpResponseCSPReportURI() != null
                           ? agentProxy.getApiHttpResponseCSPReportURI()
                           : securityFilterConfig.getCSPReportURI();
                        if (reportURI == null) {
                           LOGGER.log(
                              Level.SEVERE,
                              "Invalid CSP ReportURI configuration :: value should be configured either by Appsense property \"api.http.response.csp.reporturi\" or by SAS property \"csp.reporturi\""
                           );
                           throw new IAMSecurityException("INVALID_CONFIGURATION");
                        }

                        responseHeaderValue = responseHeaderValue.replace("${report_uri}", reportURI);
                     }
                  }

                  if (responseHeaderValue.contains("${csp_nonce}")) {
                     responseHeaderValue = responseHeaderValue.replace("${csp_nonce}", SecurityUtil.getCSPNonce(request));
                  }

                  this.setHeaderToSuper(responseHeaderName, responseHeaderValue);
               }
            }
         }
      }
   }

   void setDynamicHeaders(
      SecurityRequestWrapper request,
      Map<String, ResponseHeaderRule> responseHeaderRuleMap,
      SecurityFilterProperties securityFilterConfig,
      boolean skipHeaderValidationAPIMode
   ) {
      if (request != null && !skipHeaderValidationAPIMode) {
         this.isDynamicHeadersChecked = true;

         for (String dynamicHeader : DYNAMIC_HEADERS) {
            ResponseHeaderRule responseHeaderRule = responseHeaderRuleMap != null ? responseHeaderRuleMap.get(dynamicHeader) : null;
            if ("X-Frame-Options".equals(dynamicHeader)) {
               if (responseHeaderRule != null) {
                  this.checkAndSetXFrameOption(securityFilterConfig, request, responseHeaderRule);
               }
            } else if ("Access-Control-Allow-Origin".equals(dynamicHeader)) {
               this.setCORSHeadersIfCorsRequest(securityFilterConfig, request, responseHeaderRule);
            }
         }
      }
   }

   private void setCORSHeadersIfCorsRequest(
      SecurityFilterProperties securityFilterConfig, SecurityRequestWrapper request, ResponseHeaderRule accessControlAllowOriginHeaderRule
   ) {
      if (request.getAttribute("CORS_REQUEST_TYPE") instanceof SecurityFilterProperties.CORS_REQUEST_TYPE) {
         ActionRule actionRule = (ActionRule)request.getAttribute("urlrule");
         if (actionRule != null && actionRule.isEnabledDynamicCorsHeaders()) {
            securityFilterConfig.getSecurityProvider().setCORSResponseHeaders(request, this, actionRule);
         } else if (accessControlAllowOriginHeaderRule != null) {
            this.checkAndSetCORSHeaders(securityFilterConfig, request, accessControlAllowOriginHeaderRule);
         }
      }
   }

   void checkAndSetCORSHeaders(
      SecurityFilterProperties securityFilterConfig, SecurityRequestWrapper request, ResponseHeaderRule accessControlAllowOriginHeaderRule
   ) {
      String origin = request.getHeader("Origin");
      String responseHeaderValue = accessControlAllowOriginHeaderRule.getHeaderValue();
      Authenticator authenticator = securityFilterConfig.getAuthenticationProvider();
      boolean isValidCORSOrigin = true;
      boolean isCorsPreflightReq = request.isCorsPreFlightRequest();
      if (!"trusted".equals(responseHeaderValue) && !"oauthtrusted".equals(responseHeaderValue) && !"trusted|oauthtrusted".equals(responseHeaderValue)) {
         if ("*".equals(responseHeaderValue)) {
            LOGGER.log(Level.FINE, " All Origins are allowed ");
            origin = "*";
         } else {
            isValidCORSOrigin = responseHeaderValue.equalsIgnoreCase(origin);
            if (!isValidCORSOrigin) {
               Pattern pt = SecurityUtil.getRegexPattern(request, responseHeaderValue);
               isValidCORSOrigin = pt != null ? pt.matcher(origin).matches() : false;
            }
         }
      } else if (isCorsPreflightReq) {
         LOGGER.log(Level.FINE, " Origin : \"{0}\" ; preflight request is allowed for all trusted clients", origin);
      } else if ("trusted".equals(responseHeaderValue)) {
         isValidCORSOrigin = this.isTrustedCORSOrigin(securityFilterConfig, origin, request, accessControlAllowOriginHeaderRule.getAllowedServices());
      } else if ("oauthtrusted".equals(responseHeaderValue) && authenticator != null) {
         isValidCORSOrigin = this.isOAuthTrustedCORSOrigin(securityFilterConfig, origin, request);
      } else if ("trusted|oauthtrusted".equals(responseHeaderValue)
         && authenticator != null
         && !this.isTrustedCORSOrigin(securityFilterConfig, origin, request, accessControlAllowOriginHeaderRule.getAllowedServices())) {
         isValidCORSOrigin = this.isOAuthTrustedCORSOrigin(securityFilterConfig, origin, request);
      }

      if (isValidCORSOrigin) {
         this.setResponseCoHeaders(accessControlAllowOriginHeaderRule, origin, request);
      } else if (!isCorsPreflightReq) {
         LOGGER.log(Level.SEVERE, "CORS request \"{0}\" from origin : \"{1}\" is not allowed", new Object[]{request.getRequestURI(), origin});
         throw new IAMSecurityException("UNAUTHORIZED_CORS_REQUEST", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"));
      }
   }

   private boolean isOAuthTrustedCORSOrigin(SecurityFilterProperties securityFilterConfig, String origin, HttpServletRequest request) {
      Authenticator authenticator = securityFilterConfig.getAuthenticationProvider();
      if (authenticator.isClientOAuthTrustedDomain(origin)) {
         LOGGER.log(Level.FINE, " Origin : \"{0}\" is matched with OAuth Trusted Domain List provided by Client ", origin);
         return true;
      } else {
         LOGGER.log(Level.SEVERE, " Origin : \"{0}\" Did not get matched with the Client provided OAuth Domain List ", origin);
         return false;
      }
   }

   private boolean isTrustedCORSOrigin(SecurityFilterProperties securityFilterConfig, String origin, HttpServletRequest request, List<String> allowedServices) {
      SecurityProvider securityProvider = securityFilterConfig.getSecurityProvider();
      Authenticator authenticator = securityFilterConfig.getAuthenticationProvider();
      String originDomain = SecurityUtil.getDomainWithPort(origin);
      if (authenticator != null && originDomain != null && authenticator.isTrustedDomain(originDomain)) {
         LOGGER.log(Level.FINE, " Origin : \"{0}\" is matched with Account WhiteList ", origin);
         if (!isAllowedService(origin, allowedServices, securityFilterConfig, new ArrayList<>(1))) {
            LOGGER.log(Level.SEVERE, " Origin : \"{0}\" Did not get matched with allowed service configuration", origin);
            return false;
         }

         LOGGER.log(Level.FINE, " Origin : \"{0}\" is matched with allowed service configuration ", origin);
      } else {
         if (!securityProvider.isTrusted(request, originDomain, ZSecConstants.TRUSTED_FEATURES.CORS.value)) {
            LOGGER.log(Level.SEVERE, " Origin : \"{0}\" Did not get matched with WhiteLists ", origin);
            return false;
         }

         LOGGER.log(Level.FINE, " Origin : \"{0}\" is matched with Service WhiteList ", origin);
      }

      return true;
   }

   void setResponseCoHeaders(ResponseHeaderRule responseHeaderRule, String origin, HttpServletRequest request) {
      this.setHeaderToSuper(responseHeaderRule.getHeaderName(), origin);
      this.setHeaderToSuper("Vary", "Origin");

      for (ResponseHeaderRule innerResponseHeader : responseHeaderRule.getInnerResponseHeaderList()) {
         this.setHeaderToSuper(innerResponseHeader.getHeaderName(), innerResponseHeader.getHeaderValue());
      }
   }

   void checkAndSetXFrameOption(SecurityFilterProperties securityFilterConfig, SecurityRequestWrapper request, ResponseHeaderRule xframeHeaderRule) {
      UserAgent ua = request.getUserAgent();
      String xframeType = StringUtil.toLowerCase(xframeHeaderRule.getHeaderValue());
      if (ResponseHeader.XFRAME_OPTIONS_ZSTD_VALUES.contains(xframeType)) {
         if (ua != null) {
            switch (xframeType) {
               case "enableontrusted":
                  if (this.checkAndSetEnableOnTrusted(securityFilterConfig, request, ua, xframeHeaderRule)) {
                     return;
                  }
                  break;
               case "enableontrustedlist":
                  if (!this.checkAndSetEnableOnServiceTrustedList(securityFilterConfig, request, ua, xframeHeaderRule)) {
                     this.setHeaderToSuper("X-Frame-Options", "DENY");
                  }

                  return;
               case "trusted-list":
                  if (this.checkAndSetServiceTrustedList(securityFilterConfig, request, ua)) {
                     return;
                  }
                  break;
               case "trusted":
                  if (securityFilterConfig.isAuthenticationProviderConfigured()
                     && this.checkAndSetTrustedDomains(securityFilterConfig, request, ua, xframeHeaderRule)) {
                     return;
                  }
                  break;
               case "trusted|trusted-list":
                  String allowFromURL = request.getParameter("frameorigin");
                  allowFromURL = allowFromURL == null ? SecurityUtil.getCookie(request, "_zxor") : allowFromURL;
                  if (!SecurityUtil.isValid(allowFromURL)) {
                     if (this.checkAndSetServiceTrustedList(securityFilterConfig, request, ua)) {
                        return;
                     }
                  } else if (securityFilterConfig.isAuthenticationProviderConfigured()
                     && this.checkAndSetTrustedDomains(securityFilterConfig, request, ua, xframeHeaderRule)) {
                     return;
                  }
            }
         }

         String xframeOptionsDefaultValue = StringUtil.toLowerCase(xframeHeaderRule.getDefaultValue());
         xframeType = "sameorigin".equals(xframeOptionsDefaultValue) ? xframeOptionsDefaultValue : "deny";
      }

      this.setHeaderToSuper("X-Frame-Options", StringUtil.toUpperCase(xframeType));
   }

   private boolean checkAndSetTrustedDomains(
      SecurityFilterProperties securityFilterConfig, SecurityRequestWrapper request, UserAgent ua, ResponseHeaderRule xframeHeaderRule
   ) {
      boolean isCookie = false;
      String allowFromURL = request.getParameter("frameorigin");
      if (allowFromURL == null) {
         allowFromURL = SecurityUtil.getCookie(request, "_zxor");
         isCookie = true;
      }

      if (SecurityUtil.isValid(allowFromURL)) {
         String urlWhiteList = allowFromURL.replace(",", "|");
         String[] frameOriginURLs = urlWhiteList.split("\\|");
         allowFromURL = frameOriginURLs[0].trim();
         String allowFromDomain = SecurityUtil.getDomainWithPort(allowFromURL);
         if (allowFromDomain != null) {
            boolean isCSP = this.isCspFrameAncestorsSupported(ua);
            if (!isCSP && !this.isXFrameOptionsAllowFromSupported(ua)) {
               String refferer = request.getHeader("Referer");
               String referrerDomain = SecurityUtil.getDomainWithPort(refferer);
               Authenticator authProviderImpl = securityFilterConfig.getAuthenticationProvider();
               SecurityProvider secProvider = securityFilterConfig.getSecurityProvider();
               boolean trusted = false;
               List<String> trustedServicesList = new ArrayList<>(1);
               if (referrerDomain != null) {
                  if (authProviderImpl.isTrustedDomain(SecurityUtil.getDomain(refferer))
                     && authProviderImpl.isTrustedDomain(SecurityUtil.getDomain(allowFromURL))) {
                     trusted = isAllowedService(allowFromURL, xframeHeaderRule.getAllowedServices(), securityFilterConfig, trustedServicesList);
                  } else if (secProvider.isTrusted(request, referrerDomain, ZSecConstants.TRUSTED_FEATURES.IFRAME.value)
                     && secProvider.isTrusted(request, allowFromDomain, ZSecConstants.TRUSTED_FEATURES.IFRAME.value)) {
                     trusted = true;
                  }
               }

               if (trusted) {
                  ZSEC_INVALID_CLICKJACKING_PREVENTION.pushInfo(
                     referrerDomain, request.getHeader("User-Agent"), ua.getBrowserName(), ua.getBrowserMajorVersion(), null
                  );
                  if (allowFromDomain.equals(referrerDomain)) {
                     if (!isCookie) {
                        setTrustedServicesList(request, trustedServicesList);
                        this.addXFrameOptionFrameOriginCookie(allowFromURL, xframeHeaderRule, request);
                     }

                     return true;
                  }

                  if (referrerDomain.equals(request.getServerName()) || REDIRECT_EXCLUDE_PATTERN.matcher(refferer).find()) {
                     return true;
                  }
               }

               if (isCookie) {
                  this.addXFrameOptionFrameOriginCookie("", xframeHeaderRule, request);
               }
            } else if (this.setFrameOptionsHeaderAndCookie(urlWhiteList, frameOriginURLs, isCookie, xframeHeaderRule, request, securityFilterConfig, isCSP)) {
               return true;
            }
         }
      }

      return false;
   }

   private static void setTrustedServicesList(SecurityRequestWrapper request, List<String> trustedServicesList) {
      if (trustedServicesList.size() > 0) {
         request.setAttribute("ZSEC_XFRAME_TRUSTED_SERVICE", trustedServicesList);
      }
   }

   private boolean checkAndSetServiceTrustedList(SecurityFilterProperties securityFilterConfig, SecurityRequestWrapper request, UserAgent ua) {
      List<String> trustedDomains = securityFilterConfig.getSecurityProvider().getTrustedDomainList(request.getHeader("host"));
      return trustedDomains != null && this.isValidTrustedDomains(trustedDomains)
         ? this.setTrustedDomains(this.isCspFrameAncestorsSupported(ua), trustedDomains)
         : false;
   }

   private boolean setTrustedDomains(boolean isCSP, List<String> trustedDomains) {
      if (isCSP) {
         this.addHeaderToSuper("Content-Security-Policy", "frame-ancestors 'self' " + this.getDomainListAsString(trustedDomains));
         return true;
      } else {
         this.setHeaderToSuper("X-Frame-Options", "ALLOW-FROM " + trustedDomains.get(0).trim());
         return true;
      }
   }

   private boolean checkAndSetEnableOnTrusted(
      SecurityFilterProperties securityFilterConfig, SecurityRequestWrapper request, UserAgent ua, ResponseHeaderRule xframeHeaderRule
   ) {
      boolean enabledTrustedCheck = securityFilterConfig.getSecurityProvider().enableXFrameTrustedCheck(request);
      if (!enabledTrustedCheck) {
         LOGGER.log(
            Level.FINE,
            "Trusted check is disabled for the request URI : {0}, Referer : {1}, frameorigin : {2}",
            new Object[]{request.getRequestURI(), MaskUtil.getMaskedUrl(request.getHeader("Referer")), request.getParameter("frameorigin")}
         );
         return true;
      } else {
         return securityFilterConfig.isAuthenticationProviderConfigured()
            && this.checkAndSetTrustedDomains(securityFilterConfig, request, ua, xframeHeaderRule);
      }
   }

   private boolean checkAndSetEnableOnServiceTrustedList(
      SecurityFilterProperties securityFilterConfig, SecurityRequestWrapper request, UserAgent ua, ResponseHeaderRule xframeHeaderRule
   ) {
      boolean isCookie = false;
      List<String> trustedDomains = securityFilterConfig.getSecurityProvider().getTrustedDomainList(request.getHeader("host"));
      if (trustedDomains == null) {
         return true;
      } else {
         String allowFromURL = request.getParameter("frameorigin");
         if (allowFromURL == null) {
            allowFromURL = SecurityUtil.getCookie(request, "_zxor");
            if (allowFromURL != null) {
               isCookie = true;
            }
         }

         if (SecurityUtil.isValid(allowFromURL) && !allowFromURL.contains(",") && !allowFromURL.contains("|")) {
            if (this.isValidTrustedDomains(trustedDomains) && trustedDomains.contains(allowFromURL)) {
               if (!isCookie) {
                  this.addXFrameOptionFrameOriginCookie(allowFromURL, xframeHeaderRule, request);
               }

               return this.setTrustedDomains(this.isCspFrameAncestorsSupported(ua), Arrays.asList(allowFromURL));
            }
         } else {
            LOGGER.log(Level.SEVERE, "Frame origin validation failed");
         }

         if (isCookie) {
            this.addXFrameOptionFrameOriginCookie("", xframeHeaderRule, request);
         }

         return false;
      }
   }

   private boolean isValidTrustedDomains(List<String> trustedDomains) {
      if (trustedDomains.size() > 0 && trustedDomains.size() <= 5) {
         for (String domain : trustedDomains) {
            if (domain.contains("*")) {
               LOGGER.log(Level.SEVERE, " \"* \" not allowed in the X-Frame-Options : trusted-list ");
               return false;
            }
         }

         return true;
      } else {
         LOGGER.log(
            Level.SEVERE,
            " \"SIZE Limit Exceeded \" for  X-Frame-Options : trusted-list - input-size : {0} , Maximum size : {1}",
            new Object[]{trustedDomains.size(), 5}
         );
         return false;
      }
   }

   private String getDomainListAsString(List<String> trustedDomains) {
      StringBuilder domainBuilder = new StringBuilder();

      for (String domain : trustedDomains) {
         domainBuilder.append(domain).append(" ");
      }

      return domainBuilder.toString();
   }

   private boolean isCspFrameAncestorsSupported(UserAgent ua) {
      return ua.isAllowedBrowserAndVersion("Firefox", 24)
         || ua.isAllowedBrowserAndVersion("Chrome", 39)
         || ua.isAllowedBrowserAndVersion("Opera", 26)
         || ua.isAllowedBrowserAndVersion("Safari", 10)
         || ua.isAllowedBrowserAndVersion("Edge", 15)
         || ua.isAllowedBrowserAndVersion("Electron App", 0)
         || ua.isAllowedBrowserAndVersion("Ulaa", 0);
   }

   private boolean isXFrameOptionsAllowFromSupported(UserAgent ua) {
      return ua.isAllowedBrowserAndVersion("Firefox", 18) || ua.isAllowedBrowserAndVersion("IE", 8) || ua.isAllowedBrowserAndVersion("Edge", 14);
   }

   private boolean setFrameOptionsHeaderAndCookie(
      String urlWhiteList,
      String[] frameOriginURLs,
      boolean isCookie,
      ResponseHeaderRule xframeHeaderRule,
      SecurityRequestWrapper request,
      SecurityFilterProperties securityFilterConfig,
      boolean isCSP
   ) {
      SecurityProvider securityProvider = securityFilterConfig.getSecurityProvider();
      Authenticator authProviderImpl = securityFilterConfig.getAuthenticationProvider();
      List<String> trustedDomains = new ArrayList<>();
      List<String> trustedServicesList = new ArrayList<>(frameOriginURLs.length);

      for (String allowFromURL : frameOriginURLs) {
         boolean trusted = false;
         if (authProviderImpl.isTrustedDomain(SecurityUtil.getDomain(allowFromURL))) {
            trusted = isAllowedService(allowFromURL, xframeHeaderRule.getAllowedServices(), securityFilterConfig, trustedServicesList);
         } else if (securityProvider.isTrusted(request, SecurityUtil.getDomainWithPort(allowFromURL), ZSecConstants.TRUSTED_FEATURES.IFRAME.value)) {
            trusted = true;
         }

         if (!trusted) {
            if (isCookie) {
               this.addXFrameOptionFrameOriginCookie("", xframeHeaderRule, request);
            }

            return false;
         }

         if (!isCSP) {
            trustedDomains.add(allowFromURL);
            break;
         }

         trustedDomains.add(allowFromURL);
      }

      if (!isCookie) {
         setTrustedServicesList(request, trustedServicesList);
         this.addXFrameOptionFrameOriginCookie(urlWhiteList, xframeHeaderRule, request);
      }

      this.setTrustedDomains(isCSP, trustedDomains);
      return true;
   }

   private static boolean isAllowedService(
      String allowFromURL, List<String> allowedServices, SecurityFilterProperties securityFilterConfig, List<String> trustedServicesList
   ) {
      if (allowedServices == null) {
         return true;
      } else {
         String allowFromDomain = SecurityUtil.getDomainWithPort(allowFromURL);
         String requestedService = SecurityUtil.getTrustedService(allowFromDomain);
         if (requestedService == null) {
            if (allowFromDomain.equals(SecurityUtil.getRequestDomain())) {
               requestedService = SecurityFilterProperties.getServiceName();
            } else {
               allowFromURL = allowFromURL.startsWith("https") ? "https://" + allowFromDomain : "http://" + allowFromDomain;
               requestedService = securityFilterConfig.getAuthenticationProvider().getServiceNameForDomain(allowFromURL);
            }

            SecurityUtil.addTrustedServiceForDomain(allowFromDomain, requestedService);
         }

         boolean trustedService = requestedService != null && allowedServices.contains(requestedService);
         if (trustedService) {
            trustedServicesList.add(requestedService);
         }

         return trustedService;
      }
   }

   private void addXFrameOptionFrameOriginCookie(String param, ResponseHeaderRule xframeHeaderRule, HttpServletRequest request) {
      HttpCookie cookie = new HttpCookie("_zxor", param);
      cookie.encloseValueWithQuotes = true;
      if ("allowfullintegration".equals(xframeHeaderRule.getScope())) {
         cookie.setPath("/");
      }

      if ("https".equalsIgnoreCase(request.getScheme())) {
         cookie.setSecure(true);
         UserAgent ua = ((SecurityRequestWrapper)request).getUserAgent();
         if (ua != null && !ua.isSameSiteNoneIncompatibleClient()) {
            cookie.setSameSite(HttpCookie.SAMESITE.NONE.getValue());
         }
      }

      this.addHeader("Set-Cookie", cookie.generateCookie());
   }

   public Map<String, Object> toMap() {
      if (this.responseInfo != null) {
         return this.responseInfo;
      } else {
         this.responseInfo = new HashMap<>();
         this.responseInfo.put("RES_CONTENT_TYPE", super.getContentType());
         Collection<String> headerNames = super.getHeaderNames();
         this.responseInfo.put("RES_HEADER", headerNames);
         this.responseInfo.put(InfoFields.ACCESSLOGFIELDS.RES_HEADER_CNT.getValue(), headerNames.size());
         if (headerNames.size() > 0) {
            this.logResponseHeaderSize();
         }

         return this.responseInfo;
      }
   }

   private void logResponseHeaderSize() {
      int totalSize = 0;
      JSONArray headerArray = new JSONArray();
      List<String> headers = new ArrayList<>();

      for (String headerName : super.getHeaderNames()) {
         if (headerName == null) {
            LOGGER.log(Level.WARNING, "Invalid Response Header Name");
         } else if (!headers.contains(headerName)) {
            headers.add(headerName);
            int headerNameLength = headerName.length();
            int headerLength = 0;

            for (String headerValue : super.getHeaders(headerName)) {
               if (headerValue != null) {
                  headerLength += headerNameLength + headerValue.length();
               }
            }

            if (CSP_AND_COOKIE_HEADERS.contains(headerName)) {
               JSONObject innerObj = new JSONObject();
               innerObj.put("name", headerName);
               innerObj.put("size", headerLength);
               headerArray.put(innerObj);
            }

            totalSize += headerLength;
         }
      }

      this.responseInfo.put(InfoFields.ACCESSLOGFIELDS.RES_HEADER_SIZE_IN_BYTES.getValue(), totalSize);
      if (headerArray.length() > 0) {
         this.responseInfo.put(InfoFields.ACCESSLOGFIELDS.INDIVIDUAL_RES_HEADER_SIZE_IN_BYTES.getValue(), headerArray);
      }
   }

   public void flushBuffer() throws IOException {
      if (ResponseUtil.isResponsePayloadEncryptionEnabled()) {
         LOGGER.log(Level.WARNING, "For payload encryption enabled case, Response data will be encrypted and flushed all at once at the end of request..");
      } else {
         super.flushBuffer();
      }
   }

   boolean isContentLengthSetForPE() {
      return this.isContentLengthSetForPE;
   }
}
