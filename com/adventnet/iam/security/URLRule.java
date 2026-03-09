package com.adventnet.iam.security;

import com.zoho.security.eventfw.pojos.event.ZSEC_GHOSTCAT_VULNERABILITY;
import com.zoho.security.eventfw.pojos.log.ZSEC_WAF_CONFIG_LOOKUP_PROBLEM;
import com.zoho.waf.agent.WAFAPITransaction;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.error.ProtectionPolicyException;
import com.zoho.waf.agent.protection.policy.WAFProtectionPolicy;
import com.zoho.waf.agent.protection.policy.WAFProtectionPolicyValidator;
import com.zoho.waf.agent.protection.policy.WAFProtectionPolicy.PROTECTION_POLICY_TYPE;
import com.zoho.waf.api.error.APIParseException;
import com.zoho.waf.api.error.APIValidationErrorCode;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.http.WAFAppHttpAPI;
import com.zoho.waf.api.protection.RemoteIPProtectionRule;
import com.zoho.waf.api.protection.RemoteIPProtectionValidator;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.util.StringUtil;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class URLRule {
   static final Logger logger = Logger.getLogger(URLRule.class.getName());
   private String url = null;
   public static final String ZSEC_DEFAULT_OPERATION_VALUE = "ZSEC_DEFAULT_OPERATION_VALUE";
   public static final String REQUEST_URL_RULE = "RequestURLRule";
   private String actionParamName = null;
   private String redirectURL = null;
   private Map<String, Map<String, ActionRule>> actionRuleLookupMap = new LinkedHashMap<>();
   private List<ActionRule> allActionRules = new LinkedList<>();
   private boolean urlInRegex = false;
   private List<String> webhookAccessMethods = null;
   private boolean isWebhookAccessAllowed = false;

   public URLRule(String url, String actionParamName, boolean inRegex) {
      this(url, actionParamName, inRegex, null);
   }

   public URLRule(String url, String actionParamName, boolean inRegex, String redirectURL) {
      this.urlInRegex = inRegex;
      this.setUrl(url);
      this.actionParamName = actionParamName;
      this.redirectURL = redirectURL;
   }

   public URLRule(String url, String actionParamName) {
      this.setUrl(url);
      this.actionParamName = actionParamName;
   }

   public void setAccessMethodForWebhook(boolean isAccessAllowed, List<String> accessMethodsForWebhook) {
      this.webhookAccessMethods = accessMethodsForWebhook;
      this.isWebhookAccessAllowed = isAccessAllowed;
   }

   protected boolean isWebhookAccessllowed() {
      return this.isWebhookAccessAllowed;
   }

   public List<String> getAllowedMethodsInWebhook() {
      return this.webhookAccessMethods;
   }

   public String getUrl() {
      return this.url;
   }

   public void setUrl(String url) {
      this.url = url;
   }

   public String getActionParamName() {
      return this.actionParamName;
   }

   public void setActionParamName(String actionParamName) {
      this.actionParamName = actionParamName;
   }

   public void setURLInRegex(boolean regex) {
      this.urlInRegex = regex;
   }

   public boolean isURLInRegex() {
      return this.urlInRegex;
   }

   public ActionRule getActionRule(String method, String opParamValue) {
      method = SecurityUtil.getValidValue(method, "GET");
      opParamValue = SecurityUtil.getValidValue(opParamValue, "ZSEC_DEFAULT_OPERATION_VALUE");
      if (this.actionRuleLookupMap.containsKey(method)) {
         Map<String, ActionRule> actionrule_map = this.actionRuleLookupMap.get(method);
         if (actionrule_map.containsKey(opParamValue)) {
            return actionrule_map.get(opParamValue);
         }
      }

      return null;
   }

   public Map<String, Map<String, ActionRule>> getActionRuleLookupMap() {
      return this.actionRuleLookupMap;
   }

   public List<ActionRule> getAllActionRule() {
      if (this.allActionRules.isEmpty()) {
         for (Map<String, ActionRule> actionruleLookupMap : this.actionRuleLookupMap.values()) {
            Collection<ActionRule> actionRules = actionruleLookupMap.values();
            this.allActionRules.addAll(actionRules);
         }
      }

      return this.allActionRules;
   }

   protected void addActionRule(String method, String operationParamValue, ActionRule actionRule) {
      if (!this.actionRuleLookupMap.containsKey(method)) {
         Map<String, ActionRule> actionrule_map = new HashMap<>();
         actionrule_map.put(operationParamValue, actionRule);
         this.actionRuleLookupMap.put(method, actionrule_map);
      } else {
         Map<String, ActionRule> actionrule_map = this.actionRuleLookupMap.get(method);
         if (actionrule_map.containsKey(operationParamValue)) {
            if (operationParamValue.equalsIgnoreCase("ZSEC_DEFAULT_OPERATION_VALUE")) {
               throw new RuntimeException(
                  " '" + method + "' is already defined for the Same URL '" + this.getUrl() + "' NOTE : default method is \"GET\" if method is not configured "
               );
            }

            throw new RuntimeException("Operation paramater value '" + operationParamValue + "' is already defined for the URL '" + this.getUrl() + "'");
         }

         actionrule_map.put(operationParamValue, actionRule);
      }
   }

   public void setRedirectURL(String redirectURL) {
      this.redirectURL = redirectURL;
   }

   public String getRedirectURL() {
      return this.redirectURL;
   }

   String validateConfiguration(SecurityFilterProperties sfp) {
      List<String> errorMessages = new ArrayList<>();

      for (ActionRule arule : this.getAllActionRule()) {
         String result = arule.validateConfiguration(sfp);
         if (result != null) {
            errorMessages.add(result);
         }
      }

      return errorMessages.size() > 0 ? this.convertToString(errorMessages) : null;
   }

   String convertToString(List<String> messages) {
      String str = this.toString();

      for (String message : messages) {
         str = str + "\n" + message;
      }

      return str + "\n";
   }

   public static SecurityRequestWrapper validateURLRule(
      HttpServletRequest request, SecurityRequestWrapper securedRequest, HttpServletResponse serResponse, String inputStreamContent
   ) throws IOException {
      SecurityFilterProperties securityFilterConfig = SecurityFilterProperties.getInstance(request);
      SecurityResponseWrapper response = (SecurityResponseWrapper)serResponse;
      UserAgent ua = securedRequest.getUserAgent();
      if (!securedRequest.skipHeaderValidationAPIMode
         && ua != null
         && !securityFilterConfig.isAllowedUserAgent(ua.getBrowserName(), ua.getBrowserMajorVersion())) {
         logger.log(
            Level.SEVERE,
            "UNSUPPORTED_BROWSER_VERSION. VERSION {0}, BROWSER NAME {1}, URL {2}",
            new Object[]{ua.getBrowserMajorVersion(), ua.getBrowserName(), securedRequest.getRequestURI()}
         );
         throw new IAMSecurityException("UNSUPPORTED_BROWSER_VERSION", securedRequest.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"));
      } else {
         request.setAttribute(SecurityResponseWrapper.class.getName(), response);
         securedRequest.setOriginalInputStreamContent(inputStreamContent);
         String uri = SecurityUtil.getRequestURIForURLRuleLookup(securedRequest, securityFilterConfig);
         URLRule urlRule = securityFilterConfig.getURLRule(uri);
         String standardRequestPath = null;
         URLRule urlRule_standardPath = null;
         if (securityFilterConfig.followServletStdForUrlPath() != SecurityFilterProperties.FollowServletStdMode.DISABLED) {
            standardRequestPath = SecurityUtil.ignoreURIPrefixAndTrailingSlash(SecurityUtil.getStandardRequestPathForAnalysis(request), securityFilterConfig);
            urlRule_standardPath = securityFilterConfig.getURLRule(standardRequestPath);
         }

         if (securityFilterConfig.followServletStdForUrlPath() == SecurityFilterProperties.FollowServletStdMode.ENFORCEMENT) {
            urlRule = urlRule_standardPath;
         } else if (securityFilterConfig.followServletStdForUrlPath() == SecurityFilterProperties.FollowServletStdMode.LOGGING) {
            if (urlRule_standardPath == null && urlRule != null && !"/".equals(uri)) {
               ZSEC_WAF_CONFIG_LOOKUP_PROBLEM.pushSsWcNotFound(
                  uri, urlRule.getUrl(), standardRequestPath, request.getServletPath(), request.getPathInfo(), null
               );
            } else if (urlRule_standardPath != null && urlRule == null) {
               ZSEC_WAF_CONFIG_LOOKUP_PROBLEM.pushRqWcNotFound(
                  uri, standardRequestPath, urlRule_standardPath.getUrl(), request.getServletPath(), request.getPathInfo(), null
               );
            } else if (urlRule_standardPath != null && urlRule != null && !urlRule_standardPath.getUrl().equals(urlRule.getUrl())) {
               ZSEC_WAF_CONFIG_LOOKUP_PROBLEM.pushRqAndSsWcMismatch(
                  uri, urlRule.getUrl(), standardRequestPath, urlRule_standardPath.getUrl(), request.getServletPath(), request.getPathInfo(), null
               );
            }
         }

         if (urlRule == null) {
            if (securityFilterConfig.followServletStdForUrlPath() == SecurityFilterProperties.FollowServletStdMode.ENFORCEMENT) {
               logger.log(
                  Level.SEVERE,
                  "URL rule is not configured for the standard request path: {0} with request URI: {1}",
                  new Object[]{standardRequestPath, request.getRequestURI()}
               );
            }

            throw new IAMSecurityException(
               "URL_RULE_NOT_CONFIGURED", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer")
            );
         } else {
            securedRequest.setURLRule(urlRule);
            if (urlRule.getRedirectURL() != null && !"".equals(urlRule.getRedirectURL())) {
               String redirectURLHttps = urlRule.getRedirectURL();
               String queryString = request.getQueryString();
               if (queryString != null) {
                  if (redirectURLHttps.indexOf(63) != -1) {
                     redirectURLHttps = redirectURLHttps + "&" + queryString;
                  } else {
                     redirectURLHttps = redirectURLHttps + "?" + queryString;
                  }
               }

               response.sendRedirect(request.getContextPath() + redirectURLHttps);
               return securedRequest;
            } else {
               ActionRule actionRule = securityFilterConfig.getURLActionRule(securedRequest, urlRule);
               if (actionRule != null) {
                  if (actionRule.isErrorPage()) {
                     securedRequest.setAttribute("RequestURLRule", request.getAttribute("urlrule"));
                  }

                  securedRequest.setAttribute("urlrule", actionRule);
                  response.setStaticHeaders(
                     securedRequest, actionRule.getResponseHeaderRules(), securityFilterConfig, securedRequest.skipHeaderValidationAPIMode
                  );
                  if (actionRule.getUrlBlacklistRules() != null) {
                     for (BlacklistRule urlBlacklistRule : actionRule.getUrlBlacklistRules()) {
                        if (SecurityUtil.isBlacklisted(uri, urlBlacklistRule)) {
                           logger.log(
                              Level.SEVERE,
                              "Blacklisted URL found, Request URI: \"{0}\", Blacklisted Config: \"{1}\", URL Path: \"{2}\"",
                              new Object[]{uri, urlBlacklistRule.getValue(), actionRule.getPath()}
                           );
                           throw new IAMSecurityException(
                              "BLACKLISTED_URL", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer")
                           );
                        }
                     }
                  }

                  if (securityFilterConfig.isAgentProxyInitialized()) {
                     WAFAgentProxy agentProxy = securityFilterConfig.getAgentProxy();
                     WAFAppHttpAPI appHttpAPI = actionRule.getAppHttpAPI();
                     if (appHttpAPI != null) {
                        WAFAPITransaction wafapiTransaction = WAFAPITransaction.getInstance();
                        wafapiTransaction.setCurrentAppAPI(appHttpAPI);
                        HttpAPIDefinition inputHttpAPI = wafapiTransaction.getCurrentRequest();

                        try {
                           validateAPIPolicy(agentProxy, inputHttpAPI, appHttpAPI.getAPIId());
                        } catch (ValidationException var21) {
                           logger.log(
                              Level.SEVERE,
                              "Protecton policy validation failed. Http API Path : {0}, Method : {1}, message: {2}",
                              new Object[]{inputHttpAPI.getPath(), inputHttpAPI.getMethod(), var21.getMessage()}
                           );
                           throw new IAMSecurityException(var21.getErrorCode().getMessage());
                        }

                        RemoteIPProtectionRule remoteIpProtectionRule = appHttpAPI.getRemoteIPProtectionRule();
                        if (remoteIpProtectionRule != null && remoteIpProtectionRule.isEnabled()) {
                           RemoteIPProtectionValidator remoteIpValidator = new RemoteIPProtectionValidator(agentProxy, remoteIpProtectionRule, inputHttpAPI);

                           try {
                              if (!remoteIpValidator.checkProtection()) {
                                 logger.log(
                                    Level.SEVERE,
                                    "Remote IP validation failed. Http API Path : {0}, Method : {1}, Request URI: {2}",
                                    new Object[]{inputHttpAPI.getPath(), inputHttpAPI.getMethod(), inputHttpAPI.getURI()}
                                 );
                                 throw new APIValidationException(APIValidationErrorCode.INVALID_REMOTE_IP);
                              }
                           } catch (APIParseException | APIValidationException var19) {
                              logger.log(
                                 Level.SEVERE,
                                 "Remote IP validated failed with exception. Http API Path : {0}, Method : {1}, Request URI: {2}, Error: {3} ",
                                 new Object[]{inputHttpAPI.getPath(), inputHttpAPI.getMethod(), inputHttpAPI.getURI(), var19.toString()}
                              );
                              throw new IAMSecurityException(var19.getErrorCode().getMessage());
                           } catch (Throwable var20) {
                              logger.log(
                                 Level.SEVERE,
                                 "Error occured while validating remote ip protection. Http API Path : {0}, Method : {1}, Request URI: {2}, Error: {3} ",
                                 new Object[]{inputHttpAPI.getPath(), inputHttpAPI.getMethod(), inputHttpAPI.getURI(), var20.toString()}
                              );
                           }
                        }
                     }
                  }

                  if (actionRule.torIPBlockingEnabled() || securityFilterConfig.torIPBlockingEnabled()) {
                     String remoteIP = securedRequest.getRemoteAddr();
                     if (SecurityUtil.isBlacklistedIP(remoteIP)) {
                        logger.log(
                           Level.SEVERE,
                           "Blacklisted IP found, Request URI: \"{0}\", Blacklisted IP Category: \"{1}\", URL Path: \"{2}\"",
                           new Object[]{uri, "TOR", actionRule.getPath()}
                        );
                        throw new IAMSecurityException(
                           "BLACKLISTED_IP", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer")
                        );
                     }
                  }

                  String includeSPath = (String)request.getAttribute("javax.servlet.include.servlet_path");
                  if (includeSPath != null) {
                     Map<String, String> includeAttributes = new HashMap<>(2);
                     includeAttributes.put("javax.servlet.include.servlet_path", includeSPath);
                     String pathInfo = (String)request.getAttribute("javax.servlet.include.path_info");
                     if (pathInfo != null) {
                        includeAttributes.put("javax.servlet.include.path_info", pathInfo);
                     }

                     ZSEC_GHOSTCAT_VULNERABILITY.pushInfo(
                        request.getRequestURI(),
                        actionRule.getPrefix(),
                        actionRule.getPath(),
                        actionRule.getMethod(),
                        actionRule.getOperationValue(),
                        request.getServletPath(),
                        request.getPathInfo(),
                        includeAttributes,
                        null
                     );
                  }

                  if (!securedRequest.skipHeaderValidationAPIMode
                     && (
                        SecurityFilterProperties.RequestHeaderValidationMode.DISABLE != securityFilterConfig.getInternalReqHeaderValidationMode()
                           || SecurityFilterProperties.RequestHeaderValidationMode.DISABLE != securityFilterConfig.getReqHeaderValidationMode()
                     )) {
                     actionRule.validateRequestHeaders(securedRequest, securityFilterConfig);
                  }

                  if (actionRule.isCORSUrl() && securedRequest.isCorsRequest()) {
                     if (securedRequest.isCorsPreFlightRequest()) {
                        response.setDynamicHeaders(
                           securedRequest, actionRule.getResponseHeaderRules(), securityFilterConfig, securedRequest.skipHeaderValidationAPIMode
                        );
                        return securedRequest;
                     }

                     request.setAttribute("CORS_REQUEST_TYPE", SecurityFilterProperties.CORS_REQUEST_TYPE.APPLICATION);
                  } else if (securedRequest.isCorsPreFlightRequest()) {
                     logger.log(
                        Level.SEVERE,
                        " CORS response headers are not configured for url \"{0}\" , kindly configure the CORS response headers in order to handle the CORS Requests  ",
                        new Object[]{request.getRequestURI()}
                     );
                     throw new IAMSecurityException("CORS_NOT_CONFIGURED");
                  }
               }

               if (securityFilterConfig.isRequestOptionsEnabled() && securedRequest.isOptionsURL()) {
                  String methodStr = "";
                  int i = 0;
                  Set<String> methodSet = urlRule.actionRuleLookupMap.keySet();

                  for (String method : methodSet) {
                     i++;
                     methodStr = methodStr + (i <= methodSet.size() - 1 ? method + "," : method);
                  }

                  if (!methodSet.contains("OPTIONS")) {
                     methodStr = methodStr + ",OPTIONS";
                  }

                  response.addHeader("Allow", methodStr);
                  response.getWriter().println();
                  response.setStatus(200);
                  return securedRequest;
               } else {
                  securedRequest.setURLActionRule(actionRule);
                  if (actionRule.parseRequestBody()) {
                     if (securedRequest.isMultipartRequest()
                        && !actionRule.fileUploadAfterAuthentication()
                        && !securityFilterConfig.fileUploadAfterAuthentication()
                        && !actionRule.parseMultipartOffline()) {
                        securedRequest.initMultipartParams();
                     } else if ((
                           !securedRequest.isAPIRequestValidation || request instanceof APIRequestWrapper && ((APIRequestWrapper)request).hasInputStream()
                        )
                        && !SecurityUtil.isFormURLEncodedRequest(securedRequest)) {
                        ParameterRule inputStreamRule = SecurityUtil.getInputStreamRule(request, actionRule);
                        if (inputStreamRule != null && !inputStreamRule.isImportFile()) {
                           if ((securedRequest instanceof SecurityRequestBodyWrapper || securedRequest instanceof SecurityRequestDecryptionWrapper)
                              && !securedRequest.isMultipartRequest()) {
                              String streamContent = securedRequest instanceof SecurityRequestBodyWrapper
                                 ? ((SecurityRequestBodyWrapper)securedRequest).getCachedRequestBody()
                                 : ((SecurityRequestDecryptionWrapper)securedRequest).getCachedRequestBodyAsString();
                              securedRequest.setOriginalInputStreamContent(streamContent);
                           } else {
                              boolean isBinaryType = inputStreamRule.isInputStreamTypeBinary();
                              long maxSize = isBinaryType
                                 ? inputStreamRule.getInputStreamMaxSizeInKB()
                                 : SecurityUtil.getMaxLengthFromInputStreamRule(request, inputStreamRule, actionRule);
                              securedRequest.cacheInputStream(maxSize, isBinaryType);
                           }
                        }
                     }
                  }

                  if (actionRule.dynamicParseRequestBody()) {
                     securedRequest.initDynamicParsedParams(securityFilterConfig.getSecurityProvider().getParsedParamsFromRequestBody(securedRequest));
                  }

                  if (actionRule.isCaptchaVerificationEnabled()
                     && !SimpleCaptchaUtil.verifyCAPTCHA(
                        securedRequest, securedRequest.getParameterForValidation("captcha-digest"), securedRequest.getParameterForValidation("captcha")
                     )) {
                     throw new IAMSecurityException(
                        "CAPTCHA_VERIFICATION_FAILED", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer")
                     );
                  } else {
                     securedRequest.validateDefaultParameters();
                     if (actionRule.containsImportContent()) {
                        securedRequest.importFiles();
                     }

                     securedRequest.setAttribute("ZSEC_URL_UNIQUE_PATH", actionRule.getUniquePath());
                     actionRule.validate(securedRequest, response);
                     if (actionRule.isRequestBodyRequiredForVerification()
                        && (securedRequest instanceof SecurityRequestBodyWrapper || securedRequest instanceof SecurityRequestDecryptionWrapper)) {
                        securityFilterConfig.getSecurityProvider().verifyRequest(securedRequest, actionRule);
                     }

                     if (!actionRule.isRequestPartialPayloadEncryptionEnabled()
                        && (
                           !securedRequest.isMultipartRequest()
                              || !actionRule.fileUploadAfterAuthentication()
                                 && !securityFilterConfig.fileUploadAfterAuthentication()
                                 && !actionRule.parseMultipartOffline()
                        )) {
                        securedRequest = validateParamsAndBody(securedRequest, actionRule, securityFilterConfig);
                     }

                     return securedRequest;
                  }
               }
            }
         }
      }
   }

   private static void validateAPIPolicy(WAFAgentProxy agentProxy, HttpAPIDefinition inputHttpAPI, long apiID) throws ProtectionPolicyException {
      List<WAFProtectionPolicy> apiProtectionPolicies = agentProxy.getWAFApp().getAPIProtectionPolicy(PROTECTION_POLICY_TYPE.REMOTE_IP, apiID);
      if (apiProtectionPolicies != null) {
         for (WAFProtectionPolicy protectionPolicy : apiProtectionPolicies) {
            if (protectionPolicy.isEnabled() && !protectionPolicy.isExpired()) {
               WAFProtectionPolicyValidator validator = WAFProtectionPolicyValidator.getInstance(
                  agentProxy, protectionPolicy, WAFAPITransaction.getInstance().getHttpAPIAccessTracker(), inputHttpAPI
               );
               validator.validate();
            }
         }
      }
   }

   public static SecurityRequestWrapper validateParamsAndBody(
      SecurityRequestWrapper securedRequest, ActionRule actionRule, SecurityFilterProperties securityFilterConfig
   ) throws IOException {
      if (actionRule.getOrCriteriaRules() != null) {
         for (OrCriteriaRule criteriaRule : actionRule.getOrCriteriaRules()) {
            int noOfOccurrences = 0;
            List<String> configuredParams = new ArrayList<>();
            List<String> requestParams = new ArrayList<>();

            for (ParameterRule paramRule : criteriaRule.getParameterRules()) {
               configuredParams.add(paramRule.getParamName());
               int individualParamOccurrence = paramRule.getNumberOfOccurances(securedRequest.getParameterValuesForValidation(paramRule.getParamName()));
               if (individualParamOccurrence > 0) {
                  if (paramRule.isMaxOccurrenceConfigured) {
                     paramRule.checkForMaxOccurrence(securedRequest, individualParamOccurrence, paramRule.getParamName());
                  }

                  noOfOccurrences += individualParamOccurrence;
                  requestParams.add(paramRule.getParamName());
                  if (ParameterRule.isParamOccuranceExceedsMaxLimit(noOfOccurrences, criteriaRule.getMaxOccurrences())) {
                     logger.log(
                        Level.SEVERE,
                        "The occurrences of the parameters \"{0}\" for the URL \"{1}\" is more than the maximum occurances configured in the criteria rule :\n{2}",
                        new Object[]{requestParams.toString(), securedRequest.getRequestURI(), criteriaRule.toString()}
                     );
                     throw new IAMSecurityException(
                        "MORE_THAN_MAX_OCCURANCE",
                        securedRequest.getRequestURI(),
                        securedRequest.getRemoteAddr(),
                        securedRequest.getHeader("Referer"),
                        requestParams.toString(),
                        noOfOccurrences
                     );
                  }
               }
            }

            if (ParameterRule.isParamOccuranceLessThanMinLimit(noOfOccurrences, criteriaRule.getMinOccurrences(), securedRequest)) {
               if (noOfOccurrences == 0) {
                  logger.log(
                     Level.SEVERE,
                     "Expecting one of the parameters \"{0}\" for the URL : \"{1}\", Criteria Rule is : \n{2}",
                     new Object[]{configuredParams.toString(), securedRequest.getRequestURI(), criteriaRule.toString()}
                  );
               } else {
                  logger.log(
                     Level.SEVERE,
                     "The occurrences of the parameters \"{0}\" for the URL \"{1}\" is less than the minimum occurances configured in the criteria rule :\n{2}",
                     new Object[]{requestParams.toString(), securedRequest.getRequestURI(), criteriaRule.toString()}
                  );
               }

               throw new IAMSecurityException(
                  "LESS_THAN_MIN_OCCURANCE",
                  securedRequest.getRequestURI(),
                  securedRequest.getRemoteAddr(),
                  securedRequest.getHeader("Referer"),
                  noOfOccurrences == 0 ? configuredParams.toString() : requestParams.toString(),
                  noOfOccurrences
               );
            }
         }
      }

      IAMSecurityException exception = null;

      for (ParameterRule paramRulex : actionRule.getParameterRules().values()) {
         try {
            paramRulex.validate(securedRequest);
         } catch (IAMSecurityException var16) {
            if (paramRulex.getDefaultValue() != null) {
               if (paramRulex.isParamNameInRegex()) {
                  Enumeration<String> params = securedRequest.getParameterNames();
                  RegexRule regexRule = securityFilterConfig.getRegexRule(paramRulex.getParamName());

                  while (params.hasMoreElements()) {
                     String paramName = params.nextElement();
                     if (!securedRequest.isValidated(paramName) && SecurityUtil.matchPattern(paramName, regexRule)) {
                        securedRequest.addValidatedParameterValue(paramName, paramRulex.getDefaultValue(), paramRulex);
                        securedRequest.addValidatedParameter(paramName);
                     }
                  }
               } else {
                  securedRequest.addValidatedParameterValue(paramRulex.getParamName(), paramRulex.getDefaultValue(), paramRulex);
                  securedRequest.addValidatedParameter(paramRulex.getParamName());
               }
            } else if (paramRulex.isInputStream(paramRulex.getParamName())
               && paramRulex.streamContentValidationMode == SecurityFilterProperties.InputStreamValidationMode.LOG) {
               logger.log(
                  Level.SEVERE,
                  "Inputstream content validation - log mode enabled, so the exception \"{0}\" occurred during inputstream validation for the URL \"{1}\" is skipped",
                  new Object[]{var16.getMessage(), securedRequest.getRequestURI()}
               );
            } else {
               if (!actionRule.throwAllErrors()) {
                  throw var16;
               }

               if (exception == null) {
                  exception = new IAMSecurityException();
               }

               exception.addIAMSecurityException(var16);
            }
         }
      }

      if (exception != null) {
         throw exception;
      } else {
         if (securedRequest.getMultipartFiles() != null) {
            for (UploadedFileItem fileItem : securedRequest.getMultipartFiles()) {
               UploadFileRule rule = actionRule.getUploadFileRule(fileItem.getFieldName());
               if (rule == null) {
                  rule = securityFilterConfig.getSecurityProvider().getDynamicFileRule(securedRequest, actionRule, fileItem);
               }

               if (rule == null) {
                  throw new RuntimeException("File rule not configured for the URL " + securedRequest.getRequestURI());
               }

               try {
                  rule.validate(securedRequest, fileItem);
               } catch (IAMSecurityException var15) {
                  if (!actionRule.throwAllErrors()) {
                     throw var15;
                  }

                  if (exception == null) {
                     exception = new IAMSecurityException();
                  }

                  exception.addIAMSecurityException(var15);
               }
            }
         }

         if (exception != null) {
            throw exception;
         } else {
            if (actionRule.hasDynamicParams()) {
               List<ParameterRule> paramRules = securityFilterConfig.getSecurityProvider().getDynamicParameterRules(securedRequest);
               if (paramRules != null) {
                  if (securityFilterConfig.isDevelopmentMode()) {
                     List<String> errorMessages = new ArrayList<>();

                     for (ParameterRule paramRulex : paramRules) {
                        String result = paramRulex.validateConfiguration(securityFilterConfig);
                        if (result != null) {
                           errorMessages.add(result);
                        }
                     }

                     if (errorMessages.size() > 0) {
                        logger.log(Level.SEVERE, RuleSetParser.convertToString(errorMessages));
                        throw new RuntimeException("Invalid dynamic parameter rules specified.");
                     }
                  }

                  for (ParameterRule paramRulexx : paramRules) {
                     if (paramRulexx.isParamNameInRegex()
                        && !paramRulexx.isMaxOccurrenceConfigured
                        && !securityFilterConfig.isEnabledIndividualOccurrenceCheckForDynamicParams()) {
                        paramRulexx.setMaxOccurrences(securityFilterConfig.getDynamicParamsMaxOccurrenceLimit());
                     }

                     paramRulexx.ruleName = "param";

                     try {
                        paramRulexx.validate(securedRequest);
                     } catch (IAMSecurityException var14) {
                        if (!actionRule.throwAllErrors()) {
                           throw var14;
                        }

                        if (exception == null) {
                           exception = new IAMSecurityException();
                        }

                        exception.addIAMSecurityException(var14);
                     }
                  }
               }
            }

            if (exception != null) {
               throw exception;
            } else {
               ParameterRule dynamicInputStreamRule = securityFilterConfig.getSecurityProvider().getDynamicInputStreamRule(securedRequest, actionRule);
               if (dynamicInputStreamRule != null && actionRule.getInputStreamRule() == null && actionRule.getParamOrStreamRule() == null) {
                  if (securityFilterConfig.isDevelopmentMode()) {
                     String result = dynamicInputStreamRule.validateConfiguration(securityFilterConfig);
                     if (result != null) {
                        logger.log(
                           Level.SEVERE,
                           "Invalid dynamic inputstream rule specified for the url : {0}, Error Message : {1}",
                           new Object[]{actionRule.getUniquePath(), result}
                        );
                        throw new IAMSecurityException("INVALID_CONFIGURATION");
                     }
                  }

                  dynamicInputStreamRule.validate(securedRequest);
               }

               Enumeration<String> params = securedRequest.getParameterNames();
               List<String> extraParamsList = new ArrayList<>();
               ParameterRule extraParamRule = SecurityUtil.getExtraParameterRule(securedRequest, actionRule);
               boolean isExtraParamRuleExist = extraParamRule != null && !actionRule.isErrorPage();
               boolean extraParamMaskingEnabled = securityFilterConfig.isExtraParamMaskingEnabled() && securedRequest.enableSecretValueMasking;
               boolean extraParamRuleDebugLogAdded = false;
               SecurityLogRequestWrapper securedLogRequest = (SecurityLogRequestWrapper)SecurityUtil.getCurrentLogRequest();
               List<String> globalSecretParams = SecurityFilterProperties.getInstance(securedRequest).getSecretRequestParamsFromProperty();

               while (params.hasMoreElements()) {
                  String paramName = params.nextElement();
                  if (!SecurityUtil.isCaptchaParam(paramName, actionRule)
                     && !SecurityUtil.isPayloadEncryptionParam(paramName, securityFilterConfig, securedRequest)
                     && !SecurityUtil.isOperationParamOrHipDigestParam(paramName, actionRule)
                     && !securedRequest.isValidated(paramName)) {
                     if (isExtraParamRuleExist) {
                        if (!extraParamRuleDebugLogAdded && actionRule.getExtraParameterRule() == null) {
                           logger.log(
                              Level.INFO,
                              "Extra parameters are validated with extraparam rule configured globally for the request URI : {0}, URL Path : {1}",
                              new Object[]{securedRequest.getRequestURI(), actionRule.getUniquePath()}
                           );
                           extraParamRuleDebugLogAdded = true;
                        }

                        extraParamsList.add(paramName);
                        if (extraParamMaskingEnabled) {
                           securedLogRequest.addExtraParameter(paramName);
                        }

                        if (extraParamsList.size() > extraParamRule.getLimit()) {
                           logger.log(
                              Level.SEVERE,
                              "Extra parameter limit({0}) exceeded : {1} for the URI : {2}",
                              new Object[]{extraParamRule.getLimit(), extraParamsList, actionRule.getUniquePath()}
                           );
                           throw new IAMSecurityException(
                              "EXTRA_PARAM_LIMIT_EXCEEDED",
                              securedRequest.getRequestURI(),
                              securedRequest.getRemoteAddr(),
                              securedRequest.getHeader("Referer"),
                              extraParamsList.get(0)
                           );
                        }

                        extraParamRule.validateParam(securedRequest, paramName);
                     } else {
                        if (!actionRule.isIgnoreExtraParam() && !actionRule.isErrorPage()) {
                           if (extraParamMaskingEnabled) {
                              securedLogRequest.addExtraParameter(paramName);
                           } else if (securedRequest.enableSecretValueMasking && globalSecretParams.contains(StringUtil.toLowerCase(paramName))) {
                              securedLogRequest.addSecretParameter(paramName);
                           }

                           logger.log(
                              Level.SEVERE,
                              "Extra parameter found : the parameter name : {0} for the URI : {1}",
                              new Object[]{paramName, actionRule.getUniquePath()}
                           );
                           throw new IAMSecurityException(
                              "EXTRA_PARAM_FOUND",
                              securedRequest.getRequestURI(),
                              securedRequest.getRemoteAddr(),
                              securedRequest.getHeader("Referer"),
                              paramName
                           );
                        }

                        securedRequest.addUnvalidatedExtraParam(paramName);
                        if (securedRequest.enableSecretValueMasking && globalSecretParams.contains(StringUtil.toLowerCase(paramName))) {
                           securedLogRequest.addSecretParameter(paramName);
                        }
                     }
                  }
               }

               if (!extraParamsList.isEmpty()) {
                  logger.log(
                     Level.WARNING,
                     "Extra parameter found: the parameter List : {0} for the URI : {1}",
                     new Object[]{extraParamsList, actionRule.getUniquePath()}
                  );
               } else {
                  List<String> unValidatedExtraParams = securedRequest.getUnvalidatedExtraParams();
                  if (unValidatedExtraParams != null && !unValidatedExtraParams.isEmpty()) {
                     logger.log(
                        Level.WARNING, "Ignored Extra parameter List : {0} for the URI : {1}", new Object[]{unValidatedExtraParams, actionRule.getUniquePath()}
                     );
                     if (securityFilterConfig.isIgnoreExtraParamMaskingEnabled() && securedRequest.enableSecretValueMasking) {
                        securedLogRequest.addIgnoredExtraParameters(unValidatedExtraParams);
                     }
                  }
               }

               securedRequest.paramValidationCompleted = true;
               securedRequest.unLock();
               securedRequest.validateQueryString();
               return securedRequest;
            }
         }
      }
   }

   static SecurityRequestWrapper validatePartialEncryptionEnabledRequestBody(
      SecurityRequestWrapper securedRequest, ActionRule actionRule, SecurityFilterProperties securityFilterConfig
   ) throws IOException {
      return actionRule.isRequestPartialPayloadEncryptionEnabled() ? validateParamsAndBody(securedRequest, actionRule, securityFilterConfig) : securedRequest;
   }

   @Override
   public String toString() {
      String str = "URLRule ::  path = \"" + this.url + "\"";
      if (this.actionParamName != null && this.actionParamName.length() > 0) {
         str = str + " actionParamName = \"" + this.actionParamName + "\"";
      }

      return str + "  urlInRegex  = \"" + this.urlInRegex + "\"";
   }
}
