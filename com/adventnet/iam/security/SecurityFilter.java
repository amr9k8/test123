package com.adventnet.iam.security;

import com.adventnet.iam.IAMUtil;
import com.adventnet.iam.User;
import com.adventnet.iam.xss.XSSUtil;
import com.zoho.security.SFCorePlugin;
import com.zoho.security.apiimpact.APIImpactProvider;
import com.zoho.security.eventfw.ExecutionTimer;
import com.zoho.security.eventfw.pojos.event.ZSEC_SECRET_PARAM_IN_QUERYSTRING;
import com.zoho.security.eventfw.pojos.log.ZSEC_EXCEPTION_ANOMALY;
import com.zoho.security.eventfw.pojos.log.ZSEC_PERFORMANCE_ANOMALY;
import com.zoho.security.eventfw.pojos.log.ZSEC_REQUEST_INFO;
import com.zoho.security.eventfw.pojos.log.ZSEC_SERVLET_STD_ATTRIBUTE_MISUSE;
import com.zoho.security.eventfwimpl.ZSecAccessLogsCustomFieldsImplProvider;
import com.zoho.security.eventfwimpl.ZSecSinglePointLoggerImplProvider;
import com.zoho.security.rule.ExceptionRule;
import com.zoho.security.scheduler.BlackListIPFetcher;
import com.zoho.waf.agent.WAFAPITransaction;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFContextManager;
import com.zoho.waf.agent.error.AppProtectionException;
import com.zoho.waf.agent.error.ProtectionPolicyException;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.agent.http.HttpAPIAccessTracker;
import com.zoho.waf.api.auth.AuthenticateAPI;
import com.zoho.waf.api.auth.SessionToken;
import com.zoho.waf.api.auth.UserPrincipal;
import com.zoho.waf.api.error.APIParseException;
import com.zoho.waf.api.error.APIValidationErrorCode;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.http.WAFStatus;
import com.zoho.waf.api.protection.UserProtectionValidator;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.core.attack.protection.error.AttackProtectionException;
import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.Property;
import com.zoho.waf.core.type.Useragent;
import com.zoho.waf.core.validator.ValidationResult;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.core.validator.error.ValidatorErrorCode;
import com.zoho.waf.internal.WAFAgentV0;
import com.zoho.waf.internal.auth.IAMTempAuthProvider.IAMUserPrincipal;
import com.zoho.waf.internal.error.ZSecErrorCodeToAttack;
import com.zoho.waf.plugin.servlet.WAFRequestWrapper;
import com.zoho.waf.util.FileUtil;
import com.zoho.waf.util.HashUtil;
import com.zoho.waf.util.HashUtil.HashType;
import com.zoho.waf.util.constant.AppConstant.AGENT_SCOPED_URLS;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.DispatcherType;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class SecurityFilter extends com.zoho.waf.internal.SecurityFilter implements Filter {
   public static final Logger logger = Logger.getLogger(SecurityFilter.class.getName());
   private SecurityFilterProperties securityFilterConfig = null;
   private Authenticator authImpl = null;
   private String contextPath = null;
   private static final ThreadLocal<String> CURRENT_THREAD_NAME = new ThreadLocal<>();

   public void init(FilterConfig filterConfig) throws ServletException {
      try {
         this.contextPath = filterConfig.getServletContext().getRealPath("");
         this.securityFilterConfig = new SecurityFilterProperties(filterConfig);
         if (this.securityFilterConfig.isAuthenticationProviderConfigured()) {
            this.authImpl = this.securityFilterConfig.getAuthenticationProvider();
            if (this.authImpl != null) {
               this.authImpl.init(filterConfig);
               this.authImpl.init(this.securityFilterConfig);
            }
         }
      } catch (Exception var6) {
         logger.log(Level.WARNING, null, var6);
         throw new ServletException(var6);
      }

      if (!SecurityFilterProperties.containsFilterInstance(this.contextPath)) {
         SecurityFilterProperties.addFilterInstance(this.contextPath, this.securityFilterConfig);
         this.securityFilterConfig.validateProxyRules(true);
         if (SecurityFilterProperties.getServiceName() != null && !this.isAgentProxyInitialized()) {
            try {
               WAFAgentV0Configuration agentV0Configuration = new WAFAgentV0Configuration(this.securityFilterConfig);
               this.init(agentV0Configuration);
               this.securityFilterConfig.setAgentProxy(this.agentProxy);
               WAFAgentV0 agentV0 = WAFAgentV0.getInstance(this.agentProxy, this.contextPath, this.securityFilterConfig);
               this.initWAFAgentV0(agentV0);
               this.cleanOldLocalConfigCaches();
            } catch (WAFAgentException var4) {
               logger.log(Level.SEVERE, "WAF Agent Proxy initialization failed.", (Throwable)var4);
            } catch (Throwable var5) {
               logger.log(Level.SEVERE, "Error while initializing the WAF Agent Proxy.", var5);
            }
         }

         this.securityFilterConfig.initPiiDetector();
         DoSController.initLiveWindowThrottles(this.securityFilterConfig);
         this.deleteUnClearedOldTempFiles();
         SecurityUtil.deleteUnClearedTempFilesAtFileUploadDir();
         this.securityFilterConfig.getTempFileUploadDirMonitoring().init();
         this.securityFilterConfig.getDbCacheMetricsMonitoring().init();
      }

      if (this.securityFilterConfig.taskToBeScheduledToFetchBlacklistIP) {
         BlackListIPFetcher.schedule();
      }

      logger.log(Level.INFO, "Security Filter configurations loaded for the context path :: {0}", this.contextPath);
   }

   private boolean isAgentProxyInitialized() {
      if (WAFAgentProxy.isInstanceInitialised()) {
         LOGGER.log(Level.WARNING, "Agent proxy has already been initialized or begun. Context Path: {0}", this.contextPath);
         return true;
      } else {
         return false;
      }
   }

   private void cleanOldLocalConfigCaches() {
      String oldLocalConfigDirectoryPath = FileUtil.getUserHomeDir() + File.separator + "appsense";
      File oldLocalConfigDirectory = new File(oldLocalConfigDirectoryPath);
      if (oldLocalConfigDirectory.exists()) {
         FileUtil.deleteDir(oldLocalConfigDirectory);
         logger.log(Level.SEVERE, "Old Local Config Directory Cleared. Directory: {0}", oldLocalConfigDirectoryPath);
      }
   }

   public void doFilter(ServletRequest req, ServletResponse res, FilterChain fc) throws IOException, ServletException {
      logger.log(Level.FINE, "DEBUG ::: SECURITY FILTER STARTS :: ");
      logger.log(Level.FINE, "Req encoding : {0}", req.getCharacterEncoding());
      boolean enableSecretValueMasking = false;

      try {
         if (req.getCharacterEncoding() == null) {
            req.setCharacterEncoding(this.securityFilterConfig.getRequestEncoding());
         }
      } catch (Exception var97) {
         logger.log(Level.SEVERE, "{0}. So proceeding with default configuration [UTF-8] for request encoding", var97.getMessage());

         try {
            req.setCharacterEncoding("UTF-8");
         } catch (Exception var96) {
            logger.log(Level.WARNING, null, var96);
         }
      }

      HttpServletRequest request = (HttpServletRequest)req;
      ExecutionTimer uvTimer = ExecutionTimer.startInstance();
      request.setAttribute("ZSEC_CONTEXT_PATH", this.contextPath);
      Object zLogsVersion = request.getAttribute("ZLOGS_VERSION");
      enableSecretValueMasking = zLogsVersion != null && (Integer)zLogsVersion > 1 || this.securityFilterConfig.isEnabledSecretParamLoggingMask();
      if (enableSecretValueMasking) {
         SecurityUtil.setCurrentLogRequest(new SecurityLogRequestWrapper(request));
      }

      HttpServletResponse serResponse = (HttpServletResponse)res;
      SecurityResponseWrapper response = new SecurityResponseWrapper(serResponse);
      if (this.securityFilterConfig.getResponseEncoding() != null) {
         serResponse.setCharacterEncoding(this.securityFilterConfig.getResponseEncoding());
      }

      SecurityRequestWrapper securedRequest = null;

      try {
         request.setAttribute("ZSEC_REQUEST_PATH", null);
         this.setThreadName(request);
         if (SecurityUtil.isRequestPayloadEncryptionEnabled(this.securityFilterConfig) && SecurityUtil.isPayloadEncryptionHeaderExist(request)) {
            securedRequest = new SecurityRequestDecryptionWrapper(request, this.securityFilterConfig);
            request = securedRequest;
         }

         com.zoho.waf.internal.SecurityRequestWrapper requestWrapper = this.getWrappedRequest(request, response);
         if (!this.interceptIngressTraffic(requestWrapper, request, response)) {
            String uri = request.getRequestURI();
            if (uri.contains(";")) {
               logger.log(Level.SEVERE, "******INVALID******* Pathparameter value is present in the request : {0}", uri);
               throw new IAMSecurityException("URL_RULE_NOT_CONFIGURED");
            } else if (!this.securityFilterConfig.isDisablePathParameterURIDecodingCheck() && (uri.contains("%3b") || uri.contains("%3B"))) {
               logger.log(Level.SEVERE, "******INVALID ENCODED URL******* Pathparameter value is present in the request : {0}", uri);
               throw new IAMSecurityException("URL_RULE_NOT_CONFIGURED");
            } else {
               if (DispatcherType.REQUEST.equals(request.getDispatcherType()) && (uri.contains(".") || uri.contains("%2e") || uri.contains("%2E"))) {
                  for (String pattern : SecurityUtil.PATH_TRAVERSAL_PATTERNS) {
                     if (uri.contains(pattern)) {
                        logger.log(Level.SEVERE, "Dot Dot Slash is present in the request URI : {0}", uri);
                        throw new IAMSecurityException("URL_RULE_NOT_CONFIGURED");
                     }
                  }
               }

               String contextPath = SecurityUtil.getContextPath(request);
               if (!SecurityFilterProperties.containsFilterInstance(contextPath)) {
                  SecurityFilterProperties.addFilterInstance(contextPath, this.securityFilterConfig);
               }

               String webappName = contextPath.substring(contextPath.lastIndexOf(File.separator) + 1);
               SecurityUtil.setCurrentWebapp(webappName);
               String queryString = request.getQueryString();
               String lookupURI = SecurityUtil.getRequestPath(request);
               logger.log(Level.FINE, "The request URI is {0}", uri);
               logger.log(Level.FINE, "The request Security Framework lookup URI is {0}", lookupURI);
               String serverName = SecurityUtil.getServerName(request);
               if (!this.securityFilterConfig.isEnableHSTS()
                  || !this.isHSTSAllowedDomains(serverName)
                  || !this.enforceHSTS(request, response, queryString, serverName)) {
                  boolean isReDispatched = SecurityUtil.getCurrentRequest() != null;
                  ProxyURL pUrl = this.securityFilterConfig.getProxyURL(request);
                  if (pUrl != null) {
                     request.setAttribute("ZSEC_PROXY_URL_UNIQUE_PATH", pUrl.getPath());
                     logger.log(Level.FINE, "The proxy url is {0}", pUrl);
                     ProxyUtil.service(request, serResponse, pUrl);
                  } else {
                     ActionRule actionRule = this.securityFilterConfig.getActionRuleByQueryString(request, queryString);
                     if (actionRule != null) {
                        actionRule.preRequestHeadersCheck(request, this.securityFilterConfig);
                     }

                     String streamContent = null;
                     if (SecurityUtil.isFormURLEncodedRequest(request)) {
                        streamContent = this.getInputStreamFromRequest(request, actionRule);
                        if (streamContent == null) {
                           if (actionRule != null && !actionRule.parseRequestBody()) {
                              request.getInputStream();
                           } else if (request instanceof SecurityRequestDecryptionWrapper) {
                              ((SecurityRequestDecryptionWrapper)request).parseRequestBody();
                           }
                        }
                     }

                     if (securedRequest == null) {
                        if (actionRule != null && actionRule.isRequestBodyRequiredForVerification() && !SecurityUtil.isMultipartRequest(request)) {
                           securedRequest = SecurityRequestWrapper.getRequestBodyWrapperInstance(request);
                        } else {
                           securedRequest = SecurityRequestWrapper.getRequestWrapperInstance(request);
                        }
                     }

                     securedRequest.enableSecretValueMasking = enableSecretValueMasking;
                     securedRequest.enableURINormalization = this.securityFilterConfig.isEnabledRequestURINormalization();
                     SecurityUtil.setCurrentRequest(securedRequest);
                     request.setAttribute(SecurityRequestWrapper.class.getName(), securedRequest);
                     securedRequest.setUserAgent();
                     this.addUserAgentInWAFReq(securedRequest, requestWrapper);
                     if ((this.agentProxy == null || !this.securityFilterConfig.enableNewThrottle()) && this.securityFilterConfig.isCaptchURL(request)) {
                        String hipDigest = request.getParameter("digest");
                        String hipCode = AccessInfo.getHipCodeFromCache(hipDigest);
                        if (hipCode == null) {
                           throw new ServletException("Invalid hip digest");
                        } else {
                           SimpleCaptchaUtil.renderCAPTCHA(request, serResponse, hipCode);
                        }
                     } else {
                        try {
                           if (this.securityFilterConfig.isDevelopmentMode() && this.securityFilterConfig.reInitConfiguration()) {
                              RuleSetParser.validateXMLConfiguration(this.securityFilterConfig, this.getAllURLRule());
                           }

                           ExecutionTimer urvtimer = ExecutionTimer.startInstance();
                           request = URLRule.validateURLRule(request, securedRequest, response, streamContent);
                           ZSEC_PERFORMANCE_ANOMALY.pushUrlruleValidation(request.getRequestURI(), urvtimer);
                           actionRule = (ActionRule)request.getAttribute("urlrule");
                           if (response.isCommitted()
                              || "OPTIONS".equals(request.getMethod())
                                 && (this.securityFilterConfig.isRequestOptionsEnabled() || securedRequest.isCorsPreFlightRequest())
                              || request.getAttribute(ValidationException.class.getName()) != null && (actionRule == null || !actionRule.isErrorPage())) {
                              return;
                           }
                        } catch (IAMSecurityException var98) {
                           throw var98;
                        } catch (Exception var99) {
                           logger.log(Level.SEVERE, "Exception occured while validating the Input Parameters", (Throwable)var99);
                           throw new ServletException(var99);
                        }

                        if ((actionRule.isISCSystemAuthRequired() || actionRule.isDCSystemAuthRequired()) && actionRule.isSystemAuthRequired()) {
                           actionRule.checkForSystemAuthentication(securedRequest);
                        }

                        if (actionRule.isErrorPage()) {
                           if (request.getAttribute("javax.servlet.error.request_uri") == null) {
                              if (isReDispatched) {
                                 ZSEC_SERVLET_STD_ATTRIBUTE_MISUSE.pushErrAttrNotsetInErrRq(
                                    request.getRequestURI(),
                                    actionRule.getPrefix(),
                                    actionRule.getPath(),
                                    actionRule.getMethod(),
                                    actionRule.getOperationValue(),
                                    request.getDispatcherType().toString(),
                                    null
                                 );
                              }

                              response.setStatus(400);
                           } else {
                              this.doNextFilter(request, response, fc);
                           }
                        } else if (!this.securityFilterConfig.isAgentProxyInitialized() || !this.isWAFRequest(requestWrapper)) {
                           if (AGENT_SCOPED_URLS.CLEAR_LOCAL_CACHE.getUrl().equals(requestWrapper.getPath())) {
                              File localCacheFile = new File(FileUtil.getUserHomeDir(), "Zoho_WAF");
                              FileUtil.deleteDir(localCacheFile);
                           } else if ("/getzsecservicename".equals(uri)) {
                              serResponse.getWriter().println(SecurityFilterProperties.getServiceName());
                              serResponse.setStatus(200);
                           } else if (actionRule.isPublicURL() || this.authImpl == null) {
                              securedRequest = URLRule.validatePartialEncryptionEnabledRequestBody(securedRequest, actionRule, this.securityFilterConfig);
                              response.setDynamicHeaders(securedRequest, actionRule.getResponseHeaderRules(), this.securityFilterConfig, false);
                              DoSController.controlDoS(request, response, actionRule);
                              DoSController.doLiveThrottle(request, true);
                              this.securityFilterConfig.getSecurityProvider().authorize(request, response, actionRule);
                              if (actionRule.isDynamicURLRedirectionEnabled()) {
                                 this.handleDynamicURLRedirection(securedRequest, response, actionRule);
                              } else {
                                 ZSEC_PERFORMANCE_ANOMALY.pushUrlValidation(request.getRequestURI(), uvTimer);
                                 if (SecurityUtil.WafAgentUrls.CLEAN_LIVE_WINDOW_COUNT.getPath().equals(actionRule.getPath())) {
                                    DoSController.cleanLiveWindowCount(securedRequest, response);
                                 } else {
                                    this.setAccessLogCustomFields(request, securedRequest);
                                    if (securedRequest.isMultipartRequest()
                                       && !actionRule.parseMultipartOffline()
                                       && (actionRule.fileUploadAfterAuthentication() || this.securityFilterConfig.fileUploadAfterAuthentication())) {
                                       securedRequest.initMultipartParams();
                                       URLRule.validateParamsAndBody(securedRequest, actionRule, this.securityFilterConfig);
                                    }

                                    this.setAPIImpactToThreadLocal(request, actionRule);
                                    this.handlePayloadEncryptionRequest(request);
                                    this.doNextFilter(request, response, fc);
                                    this.interceptEgressTraffic(requestWrapper);
                                 }
                              }
                           } else {
                              response.setCacheControlHeaders(this.securityFilterConfig, securedRequest);
                              ExecutionTimer authTimer = ExecutionTimer.startInstance();
                              if (!this.authImpl.authenticate(request, response)) {
                                 this.setAccessLogCustomFields(request, securedRequest);
                                 response.setDynamicHeaders(securedRequest, actionRule.getResponseHeaderRules(), this.securityFilterConfig, false);
                                 ZSEC_PERFORMANCE_ANOMALY.pushUrlValidation(request.getRequestURI(), uvTimer);
                              } else {
                                 securedRequest = URLRule.validatePartialEncryptionEnabledRequestBody(securedRequest, actionRule, this.securityFilterConfig);
                                 if (this.authImpl instanceof ZSecAuthenticationProviderImpl) {
                                    validateCSRFTokenForWebApiURL(request, response, actionRule);
                                    DoSController.controlDoS(request, response, actionRule);
                                    SecurityFilterProperties.getInstance(request).getSecurityProvider().authorize(request, response, actionRule);
                                 }

                                 ZSEC_PERFORMANCE_ANOMALY.pushAuthentication(request.getRequestURI(), authTimer);
                                 this.checkUserProtection(securedRequest, requestWrapper);
                                 response.setDynamicHeaders(securedRequest, actionRule.getResponseHeaderRules(), this.securityFilterConfig, false);
                                 if ("/_app/monitoring/status".equals(uri)) {
                                    serResponse.getWriter().write("Success");
                                    serResponse.setStatus(200);
                                 } else {
                                    DoSController.doLiveThrottle(request, true);
                                    this.setAccessLogCustomFields(request, securedRequest);
                                    if (SecurityUtil.isPayloadEncryptionEnabled(this.securityFilterConfig, actionRule)) {
                                       String scope = null;
                                       String clientKeyId = null;
                                       String serverKeyId = null;

                                       try {
                                          PayloadEncryptionKeyManager peKeyManager = this.securityFilterConfig.getPayloadEncryptionKeyManager();
                                          uri = SecurityUtil.ignoreURIPrefixAndTrailingSlash(uri, this.securityFilterConfig);
                                          if ("/zwaf/encryption/server/keymeta".equals(uri)) {
                                             JSONArray metaInfo = peKeyManager.getServerKeyMeta(securedRequest);
                                             response.setContentType("application/json");
                                             serResponse.getWriter().println(metaInfo);
                                             serResponse.setStatus(200);
                                             return;
                                          }

                                          if ("/zwaf/encryption/server/key".equals(uri) || "/zwaf/encryption/server/key/fetch".equals(uri)) {
                                             scope = securedRequest.getParameter("scope");
                                             serverKeyId = this.securityFilterConfig
                                                .getSecurityProvider()
                                                .getEncryptionKeyId(securedRequest, scope, ZSecConstants.ENCRYPTION_TYPE.PAYLOAD);
                                             JSONObject object = SecurityUtil.getPayloadEncryptionServerKeyAsJson(
                                                this.securityFilterConfig, securedRequest, serverKeyId
                                             );
                                             if (object == null) {
                                                serResponse.getWriter().println("Bad Request");
                                                serResponse.setStatus(400);
                                                return;
                                             }

                                             object.put("waf-encryption-id", "ZWafId-" + serverKeyId);
                                             response.setContentType("application/json");
                                             serResponse.getWriter().println(object);
                                             serResponse.setStatus(200);
                                             return;
                                          }

                                          if ("/zwaf/encryption/handshake".equals(uri)) {
                                             scope = securedRequest.getParameter("scope");
                                             JSONObject clientKeyJson = securedRequest.getJSONObjectParameter("data");
                                             serverKeyId = this.securityFilterConfig
                                                .getSecurityProvider()
                                                .getEncryptionKeyId(securedRequest, scope, ZSecConstants.ENCRYPTION_TYPE.PAYLOAD);
                                             if (clientKeyJson != null) {
                                                String clientPublicKey = clientKeyJson.getString("client-public-key");
                                                clientKeyId = SecurityUtil.generatePayloadEncryptionClientId(request, clientPublicKey);
                                                clientKeyId = peKeyManager.storeClientPublicKey(
                                                   securedRequest, serverKeyId, clientKeyId, clientPublicKey, 24, clientKeyJson
                                                );
                                                if (this.securityFilterConfig.isEnabledPayloadEncryptionCookieSet()) {
                                                   SecurityUtil.addPayloadEncryptionCookie(
                                                      securedRequest, serResponse, "_zwaf_enc_clientid", clientKeyId, 72000
                                                   );
                                                }
                                             }

                                             JSONObject object = SecurityUtil.getPayloadEncryptionServerKeyAsJson(
                                                this.securityFilterConfig, securedRequest, serverKeyId
                                             );
                                             if (object == null) {
                                                serResponse.getWriter().println("Bad Request");
                                                serResponse.setStatus(400);
                                                return;
                                             }

                                             object.put("waf-encryption-id", "ZWafId-" + serverKeyId + "-cid-" + clientKeyId);
                                             object.put("client-id-expiry", 72000);
                                             response.setContentType("application/json");
                                             serResponse.getWriter().println(object);
                                             if (this.securityFilterConfig.isEnabledPayloadEncryptionCookieSet()) {
                                                SecurityUtil.addPayloadEncryptionCookie(securedRequest, serResponse, "_zwaf_enc_serverid", serverKeyId, -1);
                                             }

                                             serResponse.setStatus(200);
                                             return;
                                          }
                                       } catch (Exception var101) {
                                          logger.log(
                                             Level.SEVERE,
                                             "Error occurred while storing/retrieving public key for the scope : {0}, ServerKeyId : {1}, ClientKeyId : {2}, Error : {3}",
                                             new Object[]{scope, serverKeyId, clientKeyId, var101.getMessage()}
                                          );
                                          serResponse.getWriter().println("Bad Request");
                                          serResponse.setStatus(400);
                                          return;
                                       }
                                    }

                                    if ("/zwaf/encryption/sharedkey".equals(uri)) {
                                       String serviceId = null;
                                       String keyId = null;

                                       try {
                                          serviceId = this.securityFilterConfig
                                             .getSecurityProvider()
                                             .getEncryptionKeyId(securedRequest, null, ZSecConstants.ENCRYPTION_TYPE.CLIENT);
                                          keyId = SecurityUtil.getCookie(request, SecurityUtil.getCSRFCookieName(request));
                                          keyId = HashUtil.getHash(keyId, HashType.SHA256);
                                          PayloadEncryptionKeyManager peKeyManagerx = this.securityFilterConfig.getPayloadEncryptionKeyManager();
                                          String requestMethod = request.getMethod();
                                          if ("get".equalsIgnoreCase(requestMethod)) {
                                             String sharedKey = peKeyManagerx.getSymmetricKey(request, serviceId, keyId, null);
                                             JSONObject objectx = new JSONObject();
                                             objectx.put("waf-encryption-sharedkey", sharedKey);
                                             response.setContentType("application/json");
                                             serResponse.getWriter().println(objectx);
                                          } else if ("post".equalsIgnoreCase(requestMethod)) {
                                             String sharedKey = securedRequest.getParameter("key");
                                             peKeyManagerx.storeSymmetricKey(request, serviceId, keyId, sharedKey, 168, null);
                                          } else if ("delete".equalsIgnoreCase(requestMethod)) {
                                             peKeyManagerx.deleteSymmetricKey(request, serviceId, keyId, null);
                                          }

                                          serResponse.setStatus(200);
                                       } catch (Exception var100) {
                                          logger.log(
                                             Level.SEVERE,
                                             "Error occurred while storing/retrieving shared key for the ServiceId : {0}, KeyId : {1}, Error : {2}",
                                             new Object[]{serviceId, MaskUtil.getCSRFMaskedValue(keyId), var100.getMessage()}
                                          );
                                          serResponse.getWriter().println("Bad Request");
                                          serResponse.setStatus(400);
                                       }
                                    } else if (actionRule.isDynamicURLRedirectionEnabled()) {
                                       this.handleDynamicURLRedirection(securedRequest, response, actionRule);
                                    } else {
                                       ZSEC_PERFORMANCE_ANOMALY.pushUrlValidation(request.getRequestURI(), uvTimer);
                                       if (securedRequest.isMultipartRequest()
                                          && !actionRule.parseMultipartOffline()
                                          && (actionRule.fileUploadAfterAuthentication() || this.securityFilterConfig.fileUploadAfterAuthentication())) {
                                          securedRequest.initMultipartParams();
                                          URLRule.validateParamsAndBody(securedRequest, actionRule, this.securityFilterConfig);
                                       }

                                       this.setAPIImpactToThreadLocal(request, actionRule);
                                       this.handlePayloadEncryptionRequest(request);
                                       this.doNextFilter(request, response, fc);
                                    }
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      } catch (IAMSecurityException var102) {
         ZSEC_PERFORMANCE_ANOMALY.pushUrlValidation(request.getRequestURI(), uvTimer);
         this.handleSecurityExceptions(request, securedRequest, response, var102);
      } finally {
         if (securedRequest != null) {
            if (!securedRequest.secretParamsInQs.isEmpty()) {
               ZSEC_SECRET_PARAM_IN_QUERYSTRING.pushInfo(
                  securedRequest.getRequestURI(),
                  securedRequest.getURLActionRulePrefix(),
                  securedRequest.getURLActionRulePath(),
                  securedRequest.getURLActionRuleMethod(),
                  securedRequest.getURLActionRuleOperation(),
                  securedRequest.getDispatcherType().toString(),
                  securedRequest.getActualRequestMethod(),
                  SecurityUtil.getHttpOverrideMethod((HttpServletRequest)req),
                  SecurityUtil.getSourceDomain(securedRequest),
                  request.getHeader("User-Agent"),
                  securedRequest.secretParamsInQs,
                  null
               );
            }

            ZSEC_REQUEST_INFO.pushInfo(securedRequest.toMap(), response.toMap(), null);
         } else {
            List<String> errorCodes = SecurityUtil.getErrorCodes(request);
            if (!errorCodes.isEmpty()) {
               Map<String, Object> requestInfo = new HashMap<>();
               SecurityUtil.fillErrorCodeRequestInfo(errorCodes, requestInfo);
               ZSecAccessLogsCustomFieldsImplProvider.doLog(request, requestInfo, response.toMap());
            }
         }

         if (enableSecretValueMasking) {
            MaskUtil.maskSensitiveValues(request, response, securedRequest, this.securityFilterConfig);
         }

         DoSController.doLiveThrottle(request, false);
         ZSecSinglePointLoggerImplProvider.pushEvents();
         this.storeRequestTrace(this.securityFilterConfig, request);

         try {
            this.cleanupTempFiles(request);
         } catch (Exception var95) {
            logger.log(Level.WARNING, null, var95);
         }

         try {
            if (this.authImpl != null) {
               this.authImpl.cleanupIAMCredentials(request);
            }
         } catch (Exception var94) {
            logger.log(Level.WARNING, null, var94);
         }

         if (this.securityFilterConfig.getPlugins() != null) {
            for (SFCorePlugin plugin : this.securityFilterConfig.getPlugins()) {
               plugin.clean();
            }
         }

         this.trackActionRule(securedRequest);
         SecurityUtil.cleanUpThreadLocals();
         WAFContextManager.getInstance().clear();
         this.reSetThreadName();
      }
   }

   private boolean interceptIngressTraffic(WAFRequestWrapper requestWrapper, HttpServletRequest request, SecurityResponseWrapper response) throws IOException {
      try {
         if (this.securityFilterConfig.isAgentProxyInitialized()) {
            super.interceptBefore(requestWrapper);
         }
      } catch (APIValidationException var6) {
         if (var6.getErrorCode() != APIValidationErrorCode.CUSTOM_PROTECTION_VALIDATION_FAILED || !(var6.getCause() instanceof ValidationException)) {
            logger.log(Level.SEVERE, "API Validation Exception: {0}", var6.getMessage());
            throw (IAMSecurityException)new IAMSecurityException(var6.getErrorCode().getMessage()).initCause(var6);
         }

         ValidationException ve = (ValidationException)var6.getCause();
         if (ve.getErrorCode() == ValidatorErrorCode.ERROR_INVALID_INPUT) {
            logger.log(Level.SEVERE, "Http Request Blocked. Validation Result: {0}", this.toJSONObject(ve.getValidationResult()));
            request.setAttribute(ValidationException.class.getName(), ve);
            response.sendError(400, "Bad Request");
            return true;
         }
      } catch (AppProtectionException var7) {
         logger.log(Level.SEVERE, "App protection Exception: {0}", var7.getMessage());
         throw (IAMSecurityException)new IAMSecurityException(var7.getErrorCode().getMessage()).initCause(var7);
      } catch (AttackProtectionException var8) {
         logger.log(Level.SEVERE, "Attack protection Exception: {0}", var8.getMessage());
         throw (IAMSecurityException)new IAMSecurityException(var8.getErrorCode().getMessage()).initCause(var8);
      } catch (ProtectionPolicyException var9) {
         logger.log(Level.SEVERE, "Protection policy protection Exception: {0}", var9.getMessage());
         throw (IAMSecurityException)new IAMSecurityException(var9.getErrorCode().getMessage()).initCause(var9);
      } catch (Throwable var10) {
         logger.log(Level.SEVERE, "Error occured while intercepting request using WAFNg. Error: {0} ", var10.toString());
      }

      return false;
   }

   private void checkUserProtection(SecurityRequestWrapper securedReq, HttpAPIDefinition inputHttpAPI) {
      if (this.securityFilterConfig.isAgentProxyInitialized()) {
         if (SecurityFilterProperties.isUsingIAMImpl()) {
            this.setIAMUserPrincipal(securedReq, inputHttpAPI);
         }

         UserProtectionValidator userProtection = new UserProtectionValidator(this.agentProxy, inputHttpAPI);

         try {
            if (!userProtection.checkProtection()) {
               LOGGER.log(
                  Level.SEVERE,
                  "User validation failed. Http API : {0}, Method : {1}, Remote_IP: {2}",
                  new Object[]{inputHttpAPI.getPath(), inputHttpAPI.getMethod(), inputHttpAPI.getRemoteAddr()}
               );
               throw new APIValidationException(APIValidationErrorCode.INVALID_USER);
            }
         } catch (APIParseException | APIValidationException var5) {
            logger.log(
               Level.SEVERE,
               "User validated failed with exception. Http API Path : {0}, Method : {1}, Request URI: {2}, Error: {3} ",
               new Object[]{inputHttpAPI.getPath(), inputHttpAPI.getMethod(), inputHttpAPI.getURI(), var5.toString()}
            );
            throw new IAMSecurityException(var5.getErrorCode().getMessage());
         } catch (Throwable var6) {
            logger.log(
               Level.SEVERE,
               "Error occured while validating user protection. Http API Path : {0}, Method : {1}, Request URI: {2}, Error: {3} ",
               new Object[]{inputHttpAPI.getPath(), inputHttpAPI.getMethod(), inputHttpAPI.getURI(), var6.toString()}
            );
         }
      }
   }

   private void setIAMUserPrincipal(SecurityRequestWrapper securedReq, HttpAPIDefinition inputHttpAPI) {
      User user = IAMUtil.getCurrentUser();
      if (user != null) {
         String ticket = IAMUtil.getCurrentTicket();
         SessionToken sessionToken = new SessionToken(ticket);
         UserPrincipal userPrincipal = new IAMUserPrincipal(sessionToken, user, securedReq.roles, securedReq.getRemoteUser());
         ((AuthenticateAPI)inputHttpAPI).setUserPrincipal(userPrincipal);
      }
   }

   private JSONObject toJSONObject(ValidationResult validationResult) {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("RULE_NAME", validationResult.getRule().getName());
      jsonObject.put("IS_MATCHED", validationResult.isMatched());
      if (validationResult.getPropertyResults() != null) {
         JSONObject propertyResults = new JSONObject();

         for (Entry<Property, ValidationResult> propertyResultEntry : validationResult.getPropertyResults().entrySet()) {
            propertyResults.put(propertyResultEntry.getKey().getName(), this.toJSONObject(propertyResultEntry.getValue()));
         }

         jsonObject.put("PROPERTY_RESULT", propertyResults);
      }

      if (validationResult.getComponentResults() != null) {
         JSONObject componentResults = new JSONObject();

         for (Entry<Component, ValidationResult> componentResultEntry : validationResult.getComponentResults().entrySet()) {
            componentResults.put(componentResultEntry.getKey().getName(), this.toJSONObject(componentResultEntry.getValue()));
         }

         jsonObject.put("COMPONENT_RESULT", componentResults);
      }

      if (validationResult.getCollectionRuleResults() != null) {
         JSONArray collectionRuleResults = new JSONArray();

         for (ValidationResult ruleResult : validationResult.getCollectionRuleResults()) {
            collectionRuleResults.put(this.toJSONObject(ruleResult));
         }

         jsonObject.put("COLLECTION_RULE_RESULT", collectionRuleResults);
      }

      return jsonObject;
   }

   private void interceptEgressTraffic(WAFRequestWrapper requestWrapper) {
      try {
         if (this.securityFilterConfig.isAgentProxyInitialized()) {
            super.interceptAfter(requestWrapper);
         }
      } catch (ValidationException var3) {
         ValidationException ex = var3;
         if (var3.getErrorCode() == ValidatorErrorCode.ERROR_VALIDATION_ACTION && var3.getCause() instanceof ValidationException) {
            ex = (ValidationException)var3.getCause();
            if (ex.getErrorCode() == ValidatorErrorCode.ERROR_INVALID_INPUT) {
               logger.log(Level.SEVERE, "Http response Blocked. Validation Result: {0}", ex.getValidationResult());
               return;
            }
         }

         logger.log(
            Level.SEVERE,
            "Intercepting request ingress traffic failed with exception. ErrorCode: {0}, Validation Result: {1}",
            new Object[]{ex.getErrorCode(), ex.getValidationResult()}
         );
      } catch (Throwable var4) {
         logger.log(Level.SEVERE, "Error occured while intercepting request using WAFNg. Error: {0} ", var4.toString());
      }
   }

   private void setAPIImpactToThreadLocal(HttpServletRequest request, ActionRule actionRule) {
      if (actionRule.getImpactType() != null) {
         if (actionRule.getImpactType() == ActionRule.ImpactType.STATIC) {
            SecurityUtil.setCurrentAPIImpact(actionRule.getAPIImpact());
         } else {
            APIImpactProvider apiImpactProvider = this.securityFilterConfig.getAPIImpactProvider();
            if (apiImpactProvider != null) {
               SecurityUtil.setCurrentAPIImpact(apiImpactProvider.getAPIImpact(request));
            }
         }
      }
   }

   private void setAccessLogCustomFields(HttpServletRequest request, SecurityRequestWrapper securityRequest) {
      if (securityRequest == null) {
         securityRequest = SecurityRequestWrapper.getRequestWrapperInstance(request);
      }

      this.securityFilterConfig.getSecurityProvider().setAccessLogCustomFields(securityRequest);
   }

   boolean isHSTSAllowedDomains(String serverName) {
      String[] whiteListDomains = this.securityFilterConfig.getHSTSAllowedDomains();
      if (whiteListDomains != null) {
         for (String whiteListDomain : whiteListDomains) {
            if ("trusted".equalsIgnoreCase(whiteListDomain)) {
               Authenticator authProviderImpl = this.securityFilterConfig.getAuthenticationProvider();
               if (authProviderImpl != null && authProviderImpl.isTrustedDomain(serverName)) {
                  return true;
               }
            }

            if (whiteListDomain.equals(serverName)) {
               return true;
            }
         }

         return false;
      } else {
         return true;
      }
   }

   private boolean enforceHSTS(HttpServletRequest request, SecurityResponseWrapper response, String queryString, String serverName) {
      String var5 = request.getScheme();
      switch (var5) {
         case "https":
            response.setConnectionHeaders(this.securityFilterConfig);
            break;
         case "http":
            if (this.securityFilterConfig.enableHSTSRedirection()) {
               String query = queryString != null ? "?" + queryString : "";
               String url = "https://" + serverName + request.getRequestURI() + query;
               response.setStatus(301);
               response.setHeaderToSuper("Location", url);
               return true;
            }
      }

      return false;
   }

   void handlePayloadEncryptionRequest(HttpServletRequest request) {
      try {
         if (SecurityUtil.isRequestPayloadEncryptionEnabled(this.securityFilterConfig)) {
            this.securityFilterConfig.getSecurityProvider().handlePayloadEncryptionRequest(request);
         }
      } catch (Exception var3) {
         logger.log(
            Level.SEVERE,
            "Error occurred while verifying whether payload encryption is enabled for this request : {0}, Exception : {1}",
            new Object[]{request.getRequestURI(), var3.getMessage()}
         );
         throw new IAMSecurityException("INVALID_PAYLOAD_ENCRYPTION_REQUEST", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"));
      }
   }

   void doNextFilter(ServletRequest req, ServletResponse res, FilterChain fc) throws IOException, ServletException {
      fc.doFilter(req, res);
      if (ResponseUtil.isResponsePayloadEncryptionEnabled()) {
         if (res instanceof SecurityResponseWrapper) {
            long startTime = System.currentTimeMillis();
            ResponseUtil.encryptResponsePayload((HttpServletRequest)req, (SecurityResponseWrapper)res, this.securityFilterConfig);
            logger.log(Level.FINE, "Payload Encryption :: Time taken to encrypt Response Payload is : {0} ms", System.currentTimeMillis() - startTime);
         } else {
            logger.log(Level.WARNING, "Payload Encryption :: Unable to encrypt the response since Request is not passed via SecurityFilter");
         }
      }
   }

   private void handleSecurityExceptions(
      HttpServletRequest request, SecurityRequestWrapper securedRequest, SecurityResponseWrapper response, IAMSecurityException ex
   ) throws IOException {
      if (securedRequest != null) {
         securedRequest.setIAMSecurityException(ex);
      }

      this.trackSecurityException(ex, WAFStatus.blocked);
      request.setAttribute(IAMSecurityException.class.getName(), ex);
      this.setAccessLogCustomFields(request, securedRequest);
      this.setResponseHeaderForFailedRequest(securedRequest, request, response);
      boolean enableSendError = this.securityFilterConfig.isSendErrorEnabled();
      if (enableSendError && SecurityUtil.isValid(ex.getErrorCode())) {
         int statusCode = -1;
         short var9;
         if (this.securityFilterConfig.getBlockedMethods().contains(request.getMethod())) {
            var9 = 400;
            response.setStatus(var9);
            logger.log(Level.SEVERE, "Error Page will not be called for {0} method", request.getMethod());
         } else {
            ExceptionRule exceptionRule = this.securityFilterConfig.getExceptionRule(ex.getErrorCode());
            String message;
            if (exceptionRule != null) {
               var9 = exceptionRule.getStatusCode();
               message = exceptionRule.getStatusMessage();
            } else {
               var9 = 400;
               message = "Bad Request";
            }

            response.sendError(var9, message);
         }

         logger.log(Level.SEVERE, " IAMSecurityException Error Code : {0} ", ex.getErrorCode());
         logger.log(Level.FINE, "IAMSecurityException", (Throwable)ex);
         if (IAMSecurityException.anomalous_Error_Codes.contains(ex.getErrorCode()) && this.securityFilterConfig.pushSecurityException()) {
            ZSEC_EXCEPTION_ANOMALY.pushAnomalousException(
               ex.getErrorCode(), ex.getParameterValue(), request.getRemoteAddr(), var9, request.getHeader("User-Agent"), null
            );
         }
      } else {
         throw ex;
      }
   }

   private void trackActionRule(SecurityRequestWrapper securedRequest) {
      try {
         if (securedRequest == null) {
            return;
         }

         ActionRule actionRule = (ActionRule)securedRequest.getAttribute("urlrule");
         if (actionRule == null) {
            URLRule urlRule = securedRequest.getURLRule();
            if (urlRule == null) {
               return;
            }

            actionRule = new ActionRule();
            actionRule.setPath(urlRule.getUrl());
            IAMSecurityException exception = securedRequest.getIAMSecurityException();
            if (exception != null && !"INVALID_METHOD".equalsIgnoreCase(exception.getErrorCode())) {
               actionRule.setMethod(securedRequest.getMethod());
            }
         }

         HttpAPIAccessTracker httpAPIAccessTracker = WAFAPITransaction.getInstance().getHttpAPIAccessTracker();
         if (httpAPIAccessTracker != null) {
            httpAPIAccessTracker.setHttpAPIRule(actionRule);
         }
      } catch (Throwable var5) {
         logger.log(Level.WARNING, "Error while tracking agent stats : {0}", var5.getMessage());
      }
   }

   private void trackSecurityException(IAMSecurityException ex, WAFStatus status) {
      HttpAPIAccessTracker httpAPIAccessTracker = WAFAPITransaction.getInstance().getHttpAPIAccessTracker();
      if (httpAPIAccessTracker != null) {
         AttackMeta attack = ZSecErrorCodeToAttack.getAttack(ex.getErrorCode());
         if (attack == null) {
            attack = AttackMeta.OTHERS;
         }

         httpAPIAccessTracker.status(status, new AttackMeta[]{attack});
      }
   }

   private void addUserAgentInWAFReq(SecurityRequestWrapper securedReq, com.zoho.waf.internal.SecurityRequestWrapper wafRequest) {
      UserAgent userAgent = securedReq.getUserAgent();
      if (userAgent != null) {
         Useragent wafUserAgent = new Useragent(
            userAgent.getDeviceName(),
            userAgent.getDeviceType(),
            userAgent.getOsName(),
            userAgent.getOsMajorVersion(),
            userAgent.getOsMinorVersion(),
            userAgent.getBrowserName(),
            userAgent.getBrowserMajorVersion(),
            userAgent.getBrowserMinorVersion()
         );
         wafRequest.setUserAgent(wafUserAgent);
      }
   }

   private void setResponseHeaderForFailedRequest(SecurityRequestWrapper securedRequest, HttpServletRequest request, SecurityResponseWrapper response) {
      try {
         if (securedRequest != null) {
            response.setAllResponseHeaders(securedRequest, this.securityFilterConfig);
         } else {
            for (ResponseHeaderRule safeHeader : this.securityFilterConfig.getSafeResponseHeaderRules("secure-headers")) {
               response.setHeader(safeHeader.getHeaderName(), safeHeader.getHeaderValue());
            }
         }
      } catch (IAMSecurityException var6) {
         logger.log(Level.FINE, "Failed to set response headers for url {0} .Error : {1}", new Object[]{request.getRequestURI(), var6.getMessage()});
      }
   }

   public void storeRequestTrace(SecurityFilterProperties filterConfig, HttpServletRequest sRequest) {
      logger.log(Level.FINE, "*** END METHOD ****");
   }

   private String getInputStreamFromRequest(HttpServletRequest request, ActionRule actionRule) throws IOException {
      ParameterRule inputStreamRule = actionRule != null && actionRule.hasInputStream()
         ? actionRule.getInputStreamRule()
         : this.securityFilterConfig.getSecurityProvider().getDynamicInputStreamRule(request, actionRule);
      if (inputStreamRule == null || !SecurityUtil.isFormURLEncodedRequest(request, this.securityFilterConfig, actionRule)) {
         return null;
      } else if (!inputStreamRule.isImportFile() && !inputStreamRule.isInputStreamTypeBinary()) {
         return SecurityUtil.convertInputStreamAsString(
            request.getInputStream(), SecurityUtil.getMaxLengthFromInputStreamRule(request, inputStreamRule, actionRule)
         );
      } else {
         throw new UnsupportedOperationException(
            "\"application/x-www-form-urlencoded\" content type based validation is not supported for inputstream if inputstream rule has type=\"binary\" or import=file=\"true\" configuration"
         );
      }
   }

   public String getCSRFCookieName() {
      return this.securityFilterConfig.getCSRFCookieName();
   }

   public String getCSRFParamName() {
      return this.securityFilterConfig.getCSRFParamName();
   }

   public static String getCSRFCookieName(HttpServletRequest request) {
      return SecurityFilterProperties.getInstance(request).getCSRFCookieName();
   }

   public static String getCSRFParamName(HttpServletRequest request) {
      return SecurityFilterProperties.getInstance(request).getCSRFParamName();
   }

   static boolean isInDevelopmentMode(HttpServletRequest request) {
      return SecurityFilterProperties.getInstance(request).isDevelopmentMode();
   }

   public static boolean isTrustedIP(String ipAddress) {
      return SecurityFilterProperties.isTrustedIP(ipAddress);
   }

   public void destroy() {
   }

   protected Collection<URLRule> getAllURLRule() {
      return this.securityFilterConfig.getAllURLRule();
   }

   protected URLRule getURLRule(String url) {
      return this.securityFilterConfig.getURLRule(url);
   }

   private void cleanupTempFiles(HttpServletRequest request) {
      try {
         boolean doCleanUpLaterForParseMultipartOffline = false;
         if (request instanceof SecurityRequestWrapper && ((SecurityRequestWrapper)request).getURLActionRule() != null) {
            doCleanUpLaterForParseMultipartOffline = ((SecurityRequestWrapper)request).getURLActionRule().parseMultipartOffline();
         }

         if (!doCleanUpLaterForParseMultipartOffline) {
            this.cleanupFiles(request, "MULTIPART_FORM_REQUEST");
         }

         this.cleanupFiles(request, "IMPORTED_DATA_AS_FILE");
         this.cleanupFile(request, "STREAM_CONTENT_AS_FILE");
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception while deleting the temp files", (Throwable)var3);
      }
   }

   private void cleanupFiles(HttpServletRequest request, String requestAttribute) {
      if (request.getAttribute(requestAttribute) != null) {
         for (UploadedFileItem p : (ArrayList)request.getAttribute(requestAttribute)) {
            File f = p.getUploadedFileForValidation();
            if (f != null && f.exists()) {
               f.delete();
            }
         }
      }
   }

   private void cleanupFile(HttpServletRequest request, String requestAttribute) {
      if (request.getAttribute(requestAttribute) != null) {
         UploadedFileItem fileItem = (UploadedFileItem)request.getAttribute(requestAttribute);
         File f = fileItem.getUploadedFileForValidation();
         if (f != null && f.exists()) {
            f.delete();
         }
      }
   }

   public void addXSSUtil(String xssPatternName, XSSUtil xssUtil) {
      this.securityFilterConfig.addXSSUtil(xssPatternName, xssUtil);
   }

   public XSSUtil getXSSUtil(String xssPatternName) {
      return this.securityFilterConfig.getXSSUtil(xssPatternName);
   }

   public static XSSUtil getXSSUtil(SecurityRequestWrapper request, String xssPatternName) {
      return SecurityFilterProperties.getInstance(request).getXSSUtil(xssPatternName);
   }

   public void addRegularExpressions(Properties prop) {
      this.securityFilterConfig.addRegularExpressions(prop);
   }

   public void addRegularExpressions(String name, String pattern) {
      this.securityFilterConfig.addRegularExpressions(name, pattern);
   }

   public void addProperties(Properties prop) {
      this.securityFilterConfig.addProperties(prop);
   }

   public void addContentTypes(Properties prop) {
      this.securityFilterConfig.addContentTypes(prop);
   }

   public Pattern getContentTypes(String name) {
      return this.securityFilterConfig.getContentTypes(name);
   }

   public static Pattern getContentTypes(SecurityRequestWrapper request, String name) {
      return SecurityFilterProperties.getInstance(request).getContentTypes(name);
   }

   public static void addRegularExpressions(SecurityRequestWrapper request, Properties prop) {
      SecurityFilterProperties.getInstance(request).addRegularExpressions(prop);
   }

   public static void addRegularExpressions(SecurityRequestWrapper request, String name, String pattern) {
      SecurityFilterProperties.getInstance(request).addRegularExpressions(name, pattern);
   }

   public static Pattern getRegexPattern(SecurityRequestWrapper request, String regexName) {
      return SecurityFilterProperties.getInstance(request).getRegexPattern(regexName);
   }

   public Pattern getRegexPattern(String regexName) {
      return this.securityFilterConfig.getRegexPattern(regexName);
   }

   public static SecurityFilterProperties getInitParameters(HttpServletRequest request) {
      return SecurityFilterProperties.getInstance(request);
   }

   public SecurityFilterProperties getInitParameters() {
      return this.securityFilterConfig;
   }

   private void setThreadName(HttpServletRequest request) {
      CURRENT_THREAD_NAME.set(Thread.currentThread().getName());
      String threadStr = SecurityUtil.getRequestPath(request) + "-" + System.currentTimeMillis() + "_###_" + Thread.currentThread().getName();
      Thread.currentThread().setName(threadStr);
   }

   private void reSetThreadName() {
      Thread.currentThread().setName(CURRENT_THREAD_NAME.get());
      CURRENT_THREAD_NAME.set("");
   }

   private void deleteUnClearedOldTempFiles() {
      File tmpDirectory = SecurityFilterProperties.getTemporaryDir();
      long clearedFilesSize = 0L;
      long unClearedFilesSize = 0L;
      long unClearedDirsCount = 0L;
      if (tmpDirectory.exists()) {
         for (File tempFile : tmpDirectory.listFiles()) {
            if (tempFile.isFile()) {
               if (!tempFile.getName().startsWith("upload_") && !tempFile.getName().startsWith("SFZEW") && !tempFile.getName().startsWith("SFEXIF_")) {
                  unClearedFilesSize += tempFile.length();
               } else {
                  clearedFilesSize += tempFile.length();
                  tempFile.delete();
               }
            } else {
               unClearedDirsCount++;
            }
         }
      }

      logger.log(
         Level.INFO,
         "Temp directory: {0}, IsExists: {1}, ClearedTempFilesSize: {2} bytes, UnClearedTempFilesSize: {3} bytes, UnClearedDirsCount: {4}",
         new Object[]{tmpDirectory, tmpDirectory.exists(), clearedFilesSize, unClearedFilesSize, unClearedDirsCount}
      );
   }

   private void handleDynamicURLRedirection(SecurityRequestWrapper securedRequest, SecurityResponseWrapper response, ActionRule rule) throws IOException {
      String redirectURL = this.securityFilterConfig.getSecurityProvider().getDynamicRedirectURL(securedRequest, rule);
      if (SecurityUtil.isValid(redirectURL)) {
         response.sendRedirect(redirectURL);
      } else {
         logger.log(Level.SEVERE, "Invalid Redirect URL provided for the URL : {0}", securedRequest.getRequestURI());
         throw new IAMSecurityException("INVALID_URL");
      }
   }

   private static void validateCSRFTokenForWebApiURL(HttpServletRequest request, HttpServletResponse response, ActionRule rule) {
      if (rule.isAPI()
         && Authenticator.AUTH_TYPE.PASSWORD.getValue().equals(request.getAttribute("ZSEC_AUTH_TYPE"))
         && !rule.validateCSRFToken((SecurityRequestWrapper)request, response)) {
         throw new IAMSecurityException("INVALID_CSRF_TOKEN", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"));
      }
   }
}
