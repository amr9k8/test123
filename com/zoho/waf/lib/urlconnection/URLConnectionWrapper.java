package com.zoho.waf.lib.urlconnection;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.core.condition.LogicalOperator;
import com.zoho.waf.core.condition.OPERATOR;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.DomainRule;
import com.zoho.waf.core.rule.HttpRequestRule;
import com.zoho.waf.core.rule.HttpResponseRule;
import com.zoho.waf.core.rule.IPRule;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.RuleSet;
import com.zoho.waf.core.rule.WAFDefaultRuleEngineManager;
import com.zoho.waf.core.rule.action.AllowAction;
import com.zoho.waf.core.type.def.FormDataDefinition;
import com.zoho.waf.core.util.MultiPartFormData;
import com.zoho.waf.core.validator.Validator;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.core.validator.error.ValidatorErrorCode;
import com.zoho.waf.lib.error.ResourceAccessErrorCode;
import com.zoho.waf.lib.error.ResourceAccessException;
import com.zoho.waf.lib.urlconnection.error.URLConnectionErrorCode;
import com.zoho.waf.lib.urlconnection.error.URLConnectionException;
import com.zoho.waf.lib.urlconnection.util.URLUtil;
import com.zoho.waf.util.HttpMethod;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.constant.CommonConstant;
import com.zoho.waf.util.stream.LimitedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.net.ssl.SSLException;

public class URLConnectionWrapper {
   private static final Logger LOGGER = Logger.getLogger(URLConnectionWrapper.class.getName());
   private static final int DEFAULT_MAX_REDIRECTS = 5;
   public static final String WAF_URL_WRAPPER = "WAF_URL_WRAPPER";
   private WAFAgentProxy agentProxy;
   private HttpRequestRule requestRule;
   private HttpResponseRule responseRule;
   private boolean allowInternalHost = false;
   private long responseBodyLengthLimit = -1L;
   private HttpURLConnectionRequest request;
   private boolean doInput = true;
   private boolean doOutput = false;
   private long ifModifiedSince = 0L;
   private boolean useCaches = true;
   private boolean defaultUseCaches = true;
   private int connectTimeout = 10000;
   private int readTimeout = 10000;
   private int chunkLength = -1;
   private int fixedContentLength = -1;
   private long fixedContentLengthLong = -1L;
   private boolean instanceFollowRedirects = true;
   private int maxRedirects = 5;
   private boolean enablePostRedirect = false;
   protected URL url;
   private String actualURL;
   private boolean isExcludeHeadersOnRedirect = false;
   private HttpAccess httpAccess;
   private static final List<String> HEADERS_TO_EXCLUDE_ON_REDIRECT = Arrays.asList("authorization", "cookie");
   private static final int MAX_FAIL_COUNT = 5;
   private static final long RETRY_DURATION = 1800000L;

   public URLConnectionWrapper(String urlString) throws URLConnectionException {
      this(null, urlString, false);
   }

   public URLConnectionWrapper(String urlString, boolean allowInternalHost) throws URLConnectionException {
      this(null, urlString, allowInternalHost);
   }

   public URLConnectionWrapper(URL context, String urlString, boolean allowInternalHost) throws URLConnectionException {
      this(urlString, Boolean.valueOf(allowInternalHost));
      this.url = URLUtil.parseAndValidate(context, urlString, allowInternalHost);
      this.initialize();
   }

   protected URLConnectionWrapper(String actualURL, Boolean allowInternalHost) {
      this();
      this.allowInternalHost = allowInternalHost;
      this.actualURL = actualURL;
   }

   protected URLConnectionWrapper() {
      if (this.getClass() != URLConnectionWrapper.class && !"com.zoho.security.api.wrapper.URLWrapper".equals(this.getClass().getName())) {
         throw new IllegalAccessError("URL_WRAPPER_INHERITENCE_NOT_ALLOWED");
      }
   }

   protected void initialize() throws URLConnectionException {
      if (WAFAgentProxy.isInstanceInitialised()) {
         try {
            this.agentProxy = WAFAgentProxy.getInstance();
         } catch (WAFAgentException var2) {
            LOGGER.log(Level.SEVERE, "Agent proxy initialize failed.", (Throwable)var2);
            throw new URLConnectionException(URLConnectionErrorCode.POLICY_INITIALIZATION_FAILED);
         }
      }

      this.request = this.newHttpURLConnectionRequest(this.url);
   }

   public boolean isAgentProxyInitialize() {
      return this.agentProxy != null;
   }

   private void interceptRequestTraffic(HttpURLConnectionRequest request) throws ValidationException, ParseException, RuleException, ResourceAccessException {
      if (this.requestRule != null) {
         Validator validator = this.requestRule.getRuleEngineManager().getValidatorInstance(this.requestRule, request);
         validator.validate();
      }

      if (this.isAgentProxyInitialize()) {
         this.httpAccess = new HttpAccess(request);
         this.httpAccess.before();
      }
   }

   private void interceptResponseTraffic(HttpURLConnectionResponse response) throws ValidationException, ParseException, IOException, URLConnectionException, RuleException, ResourceAccessException {
      if (this.responseBodyLengthLimit != -1L) {
         if (response.getContentLength() != -1L && response.getContentLength() > this.responseBodyLengthLimit) {
            LOGGER.log(
               Level.SEVERE,
               "Response body content length \"{0}\" is greater than configured limit \"{1}\"",
               new Object[]{response.getContentLength(), this.responseBodyLengthLimit}
            );
            throw new URLConnectionException(URLConnectionErrorCode.RESPONSE_BODY_LENGTH_LIMIT_EXCEEDED);
         }

         InputStream responseBodyStream = response.getBody();
         if (responseBodyStream != null) {
            LimitedInputStream limitedResponseBodyStream = new LimitedInputStream(responseBodyStream, this.responseBodyLengthLimit);
            response.setBody(limitedResponseBodyStream);
         }
      }

      if (this.responseRule != null) {
         Validator validator = this.responseRule.getRuleEngineManager().getValidatorInstance(this.responseRule, this.request);
         validator.validate();
      }

      if (this.isAgentProxyInitialize()) {
         this.httpAccess.after(response);
      }
   }

   public HttpURLConnection openURLConnection() throws URLConnectionException {
      return this.openURLConnection(null);
   }

   public HttpURLConnection openURLConnection(Proxy proxy) throws URLConnectionException {
      HttpURLConnectionRequest request = this.request;
      int redirects = 0;
      List<WAFProxyServer> proxyServerList = this.getProxyServerList(proxy);
      Iterator<WAFProxyServer> itr = proxyServerList.iterator();

      while (itr.hasNext()) {
         WAFProxyServer proxyServer = itr.next();
         proxy = proxyServer.getProxy();

         try {
            do {
               this.interceptRequestTraffic(request);
               HttpURLConnectionResponse response = this.send(request, proxy);
               this.interceptResponseTraffic(response);
               URL redirectURL = this.followRedirect(response);
               if (redirectURL == null) {
                  return response.getConnection();
               }

               String redirectMethod;
               if (HttpMethod.POST.name().equals(request.getMethod()) && this.enablePostRedirect) {
                  redirectMethod = HttpMethod.POST.name();
               } else {
                  redirectMethod = HttpMethod.GET.name();
               }

               request = this.newHttpURLConnectionRequest(request, redirectURL, redirectMethod);
            } while (redirects++ < this.maxRedirects);

            LOGGER.log(
               Level.SEVERE,
               "Redirect limit exceeded for this url : {0} & MaxRedirects : {1} ",
               new Object[]{WAFCommonUtil.getMaskedUrl(this.actualURL), this.maxRedirects}
            );
            throw new URLConnectionException(URLConnectionErrorCode.URL_REDIRECT_LIMIT_EXCEEEDED);
         } catch (URLConnectionException var10) {
            throw var10;
         } catch (ParseException var11) {
            throw new URLConnectionException(URLConnectionErrorCode.URL_PARSING_FAILED, var11);
         } catch (ValidationException | RuleException var12) {
            if (var12.getErrorCode() == ValidatorErrorCode.ERROR_VALIDATION_ACTION && var12.getCause() instanceof ValidationException) {
               ValidationException cause = (ValidationException)var12.getCause();
               if (cause.getErrorCode() == ValidatorErrorCode.ERROR_INVALID_INPUT) {
                  LOGGER.log(Level.SEVERE, "Http URL Connection Validation Failed. Validation Result: {0}", cause.getValidationResult());
               }
            }

            throw new URLConnectionException(URLConnectionErrorCode.URL_VALIDATION_FAILED, var12);
         } catch (ResourceAccessException var13) {
            if (var13.getErrorCode() == ResourceAccessErrorCode.RESOURCE_PARSING_FAILED) {
               throw new URLConnectionException(URLConnectionErrorCode.URL_PARSING_FAILED, var13);
            }

            if (var13.getErrorCode() == ResourceAccessErrorCode.RESOURCE_ACCESS_VALIDATION_FAILED) {
               throw new URLConnectionException(URLConnectionErrorCode.URL_VALIDATION_FAILED, var13);
            }

            throw new URLConnectionException(URLConnectionErrorCode.URL_RESOURCE_ACCESS_FAILED, var13);
         } catch (IOException var14) {
            if (itr.hasNext() && !(var14 instanceof SSLException)) {
               if ("https".equalsIgnoreCase(this.request.getScheme())) {
                  String errorMessage = var14.getMessage();
                  if (errorMessage != null && errorMessage.startsWith("Unable to tunnel through proxy")) {
                     this.handleIOException(var14);
                  }
               }

               LOGGER.log(Level.INFO, "Cannot connect to proxy server : {0}, Error : {1}", new Object[]{proxy, var14.getMessage()});
               if (proxyServer.getFailCount() < 5) {
                  proxyServer.update();
               }
            } else {
               this.handleIOException(var14);
            }
         }
      }

      return null;
   }

   private HttpURLConnectionRequest newHttpURLConnectionRequest(URL url) throws URLConnectionException {
      this.request = new HttpURLConnectionRequest();
      this.request.setURL(url);
      this.request.setMethod("GET");
      return this.request;
   }

   private HttpURLConnectionRequest newHttpURLConnectionRequest(HttpURLConnectionRequest requestContext, URL url, String method) throws URLConnectionException, IOException {
      this.request = new HttpURLConnectionRequest(requestContext, url, method);
      return this.request;
   }

   protected String getWAFUrlWrapperHeaderName() {
      return "WAF_URL_WRAPPER";
   }

   private HttpURLConnectionResponse send(HttpURLConnectionRequest request, Proxy proxy) throws IOException {
      HttpURLConnection connection = this.newConnection(request.getConnectionURL(), proxy);
      this.sendRequest(connection, request);
      return new HttpURLConnectionResponse(connection);
   }

   private HttpURLConnection newConnection(URL url, Proxy proxy) throws IOException {
      HttpURLConnection connection = proxy != null ? (HttpURLConnection)url.openConnection(proxy) : (HttpURLConnection)url.openConnection();
      connection.setInstanceFollowRedirects(false);
      connection.setDoInput(this.doInput);
      connection.setDoOutput(this.doOutput);
      connection.setConnectTimeout(this.connectTimeout);
      connection.setReadTimeout(this.readTimeout);
      connection.setUseCaches(this.useCaches);
      connection.setIfModifiedSince(this.ifModifiedSince);
      connection.setDefaultUseCaches(this.defaultUseCaches);
      if (this.fixedContentLength != -1) {
         connection.setFixedLengthStreamingMode(this.fixedContentLength);
      }

      if (this.fixedContentLengthLong != -1L) {
         connection.setFixedLengthStreamingMode(this.fixedContentLengthLong);
      }

      if (this.chunkLength != -1) {
         connection.setChunkedStreamingMode(this.chunkLength);
      }

      return connection;
   }

   private void sendRequest(HttpURLConnection connection, HttpURLConnectionRequest request) throws IOException {
      connection.setRequestMethod(request.getMethod());
      if (request.getHeaderMap() != null) {
         for (Entry<String, String[]> headerEntry : request.getHeaderMap().entrySet()) {
            if ((!this.isExcludeHeadersOnRedirect || !HEADERS_TO_EXCLUDE_ON_REDIRECT.contains(headerEntry.getKey().toLowerCase()))
               && !headerEntry.getKey().equalsIgnoreCase(this.getWAFUrlWrapperHeaderName())
               && headerEntry.getValue().length > 0) {
               connection.setRequestProperty(headerEntry.getKey(), headerEntry.getValue()[0]);
            }
         }
      }

      connection.setRequestProperty(this.getWAFUrlWrapperHeaderName(), "true");
      if (!"POST".equals(request.getMethod()) && !"PUT".equals(request.getMethod())) {
         connection.connect();
      } else if (request.getRequestBody() != null || request.getMultiPartFormData() != null) {
         connection.setDoOutput(true);
         OutputStream outputStream = connection.getOutputStream();
         Object body = request.getRequestBody();
         if (body instanceof byte[]) {
            outputStream.write((byte[])body);
            outputStream.flush();
            outputStream.close();
         } else if (request.getMultiPartFormData() != null) {
            MultiPartFormData multiPartFormData = request.getMultiPartFormData();
            multiPartFormData.write(outputStream);
         }
      }
   }

   public void setRequestParameters(Map<String, String[]> parameters) {
      this.request.setParameterMap(parameters);
   }

   public String getPath() {
      return this.request.getURI();
   }

   public void setRequestHeader(String name, String[] values) {
      this.request.addHeader(name, values);
   }

   public void setRequestHeaders(Map<String, String[]> headers) {
      for (Entry<String, String[]> header : headers.entrySet()) {
         this.setRequestHeader(header.getKey(), header.getValue());
      }
   }

   public void addRequestHeader(String name, String value) {
      this.request.addHeader(name, value);
   }

   public Map<String, String[]> getRequestHeaders() {
      return this.request.getHeaderMap();
   }

   public void setRequestBody(byte[] bytes) {
      this.request.setRequestBody(bytes);
   }

   public void setRequestBody(String body) {
      this.setRequestBody(body.getBytes(CommonConstant.STD_CHARSET));
   }

   public Object getRequestBody() {
      try {
         return this.request.getRequestBody();
      } catch (IOException var2) {
         return null;
      }
   }

   public void setRequestBodyParts(Map<String, List<FormDataDefinition>> bodyParts) {
      this.request.setBodyParts(bodyParts);
   }

   public void addRequestBodyParts(String fieldName, List<FormDataDefinition> formData) {
      this.request.addBodyParts(fieldName, formData);
   }

   public Map<String, List<FormDataDefinition>> getRequestBodyParts() {
      return this.request.getBodyParts();
   }

   private URL followRedirect(HttpURLConnectionResponse response) throws IOException, URLConnectionException {
      if (!this.instanceFollowRedirectsAllowed()) {
         return null;
      } else {
         String redirectStr = this.getRedirectLocation(response);
         return redirectStr != null ? this.parseAndValidateRedirectURL(redirectStr) : null;
      }
   }

   private String getRedirectLocation(HttpURLConnectionResponse response) throws IOException {
      int statusCode = response.getStatusCode();
      return statusCode >= 300 && statusCode <= 307 && statusCode != 306 && statusCode != 304 ? response.getLocationHeader() : null;
   }

   protected boolean instanceFollowRedirectsAllowed() {
      return this.instanceFollowRedirects;
   }

   protected URL parseAndValidateRedirectURL(String redirectStr) throws URLConnectionException {
      if (!redirectStr.startsWith("http://") && !redirectStr.startsWith("https://")) {
         return URLUtil.parseAndValidate(this.request.getConnectionURL(), redirectStr, this.allowInternalHost);
      } else {
         URL redirectURL = URLUtil.parseAndValidate(null, redirectStr, this.allowInternalHost);
         if (!this.isValidRedirectProtocol(this.request.getConnectionURL().getProtocol(), redirectURL.getProtocol())) {
            return null;
         } else {
            if (!this.request.getConnectionURL().getHost().equals(redirectURL.getHost()) || this.request.getConnectionURL().getPort() != redirectURL.getPort()) {
               this.isExcludeHeadersOnRedirect = true;
            }

            return redirectURL;
         }
      }
   }

   protected boolean isValidRedirectProtocol(String protocol, String redirectProtocol) {
      return protocol.equalsIgnoreCase(redirectProtocol);
   }

   protected void handleIOException(IOException ex) throws URLConnectionException {
      if (this.isAgentProxyInitialize()) {
         try {
            this.httpAccess.error(ex.getMessage());
         } catch (ResourceAccessException var3) {
            throw new URLConnectionException(URLConnectionErrorCode.URL_RESOURCE_ACCESS_FAILED, var3);
         }
      }

      LOGGER.log(
         Level.SEVERE,
         "URLWrapper Error :: Unable to make connection to the URL : {0}, Actual URL : {1}, Exception Message : {2}",
         new Object[]{WAFCommonUtil.getMaskedUrl(this.request.getConnectionURL().toString()), WAFCommonUtil.getMaskedUrl(this.actualURL), ex.getMessage()}
      );
      URLConnectionException secEx = new URLConnectionException(URLConnectionErrorCode.URL_CONNECTION_FAILED);
      secEx.initCause(ex);
      throw secEx;
   }

   public void setRequestRule(HttpRequestRule requestRule) {
      this.requestRule = requestRule;
   }

   public void setResponseRule(HttpResponseRule responseRule) {
      this.responseRule = responseRule;
   }

   public void setResponseBodyLengthLimit(long bodyLengthLimit) {
      this.responseBodyLengthLimit = bodyLengthLimit;
   }

   public long getResponseBodyLengthLimit() {
      return this.responseBodyLengthLimit;
   }

   public String getActualURL() {
      return this.actualURL;
   }

   public boolean isAllowInternalHost() {
      return this.allowInternalHost;
   }

   public String getRequestMethod() {
      return this.request.getMethod();
   }

   public int getMaxRedirects() {
      return this.maxRedirects;
   }

   public void setMaxRedirects(int maxRedirects) {
      this.maxRedirects = maxRedirects;
   }

   public boolean getDoInput() {
      return this.doInput;
   }

   public void setDoInput(boolean doInput) {
      this.doInput = doInput;
   }

   public boolean getDoOutput() {
      return this.doOutput;
   }

   public void setDoOutput(boolean doOutput) {
      this.doOutput = doOutput;
   }

   public long getIfModifiedSince() {
      return this.ifModifiedSince;
   }

   public void setIfModifiedSince(long ifModifiedSince) {
      this.ifModifiedSince = ifModifiedSince;
   }

   public boolean getUseCaches() {
      return this.useCaches;
   }

   public void setUseCaches(boolean useCaches) {
      this.useCaches = useCaches;
   }

   public boolean getDefaultUseCaches() {
      return this.defaultUseCaches;
   }

   public void setDefaultUseCaches(boolean defaultUseCaches) {
      this.defaultUseCaches = defaultUseCaches;
   }

   public int getConnectTimeout() {
      return this.connectTimeout;
   }

   public void setConnectTimeout(int connectTimeout) {
      this.connectTimeout = connectTimeout;
   }

   public int getReadTimeout() {
      return this.readTimeout;
   }

   public void setReadTimeout(int readTimeout) {
      this.readTimeout = readTimeout;
   }

   public void setChunkedStreamingMode(int chunkLen) {
      this.chunkLength = chunkLen;
   }

   public void setFixedLengthStreamingMode(int contentLength) {
      this.fixedContentLength = contentLength;
   }

   public void setFixedLengthStreamingMode(long contentLength) {
      this.fixedContentLengthLong = contentLength;
   }

   public void setInstanceFollowRedirects(boolean followRedirects) {
      this.instanceFollowRedirects = followRedirects;
   }

   public boolean getInstanceFollowRedirects() {
      return this.instanceFollowRedirects;
   }

   public void setEnablePostRedirection(boolean enablePostRedirect) {
      this.enablePostRedirect = enablePostRedirect;
   }

   public boolean isEnabledPostRedirection() {
      return this.enablePostRedirect;
   }

   public void setRequestMethod(String method) {
      this.request.setMethod(method);
   }

   private List<WAFProxyServer> getProxyServerList(Proxy instProxy) {
      List<WAFProxyServer> proxyServerList = new ArrayList<>();
      if (instProxy != null) {
         WAFProxyServer proxyServer = new WAFProxyServer(instProxy);
         proxyServerList.add(proxyServer);
      } else if (this.agentProxy != null && this.agentProxy.getHttpProxyServerList() != null) {
         List<WAFProxyServer> inActiveProxyServerList = new ArrayList<>();

         for (WAFProxyServer proxyServer : this.agentProxy.getHttpProxyServerList()) {
            if (proxyServer.getFailCount() >= 5) {
               LOGGER.log(Level.INFO, "Proxy server : {0} is marked down ", proxyServer.getProxy());
               proxyServer.markAsInActive();
            }

            if (proxyServer.isActive()) {
               proxyServerList.add(proxyServer);
            } else if (System.currentTimeMillis() - proxyServer.getFailureTime() > 1800000L) {
               LOGGER.log(Level.INFO, "Going to retry proxy server : {0}", proxyServer.getProxy());
               proxyServer.reset();
               proxyServerList.add(proxyServer);
            } else {
               inActiveProxyServerList.add(proxyServer);
            }
         }

         if (inActiveProxyServerList.size() > 0) {
            proxyServerList.addAll(inActiveProxyServerList);
         }
      } else {
         proxyServerList.add(new WAFProxyServer());
      }

      return proxyServerList;
   }

   public static void main(String[] args) throws URLConnectionException, WAFAgentException, IOException, RuleException {
      URLConnectionWrapper urlWrapper = new URLConnectionWrapper("http://anand-8434.csez.zohocorpin.com:8000/test.txt", true);
      urlWrapper.setResponseBodyLengthLimit(10L);
      HttpURLConnection connection = urlWrapper.openURLConnection();
   }

   private static HttpRequestRule createRequestRule() throws RuleException {
      WAFDefaultRuleEngineManager ruleEngineManager = WAFDefaultRuleEngineManager.getInstance();
      HttpRequestRule.Builder requestRuleBuilder = new HttpRequestRule.Builder(ruleEngineManager);
      RuleSet.Builder domainRuleBuilder = new RuleSet.Builder(ruleEngineManager, LogicalOperator.OR);
      domainRuleBuilder.append(
         ((DomainRule.Builder)((DomainRule.Builder)new DomainRule.Builder(ruleEngineManager).operator(OPERATOR.HAS)).internal(false)).build()
      );
      domainRuleBuilder.append(((IPRule.Builder)((IPRule.Builder)new IPRule.Builder(ruleEngineManager).operator(OPERATOR.HAS)).internal(false)).build());
      requestRuleBuilder.domain(domainRuleBuilder.build());
      return (HttpRequestRule)((HttpRequestRule.Builder)requestRuleBuilder.action(AllowAction.ALLOW_ACTION)).build();
   }
}
