package com.zoho.waf.api.http;

import com.zoho.waf.agent.AppProtection;
import com.zoho.waf.agent.WAFAPITransaction;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.core.type.IP;
import com.zoho.waf.agent.error.ProtectionPolicyException;
import com.zoho.waf.agent.http.HttpAPIAccessTracker;
import com.zoho.waf.agent.protection.policy.WAFProtectionPolicy;
import com.zoho.waf.agent.protection.policy.WAFProtectionPolicyValidator;
import com.zoho.waf.api.WAFAppAPI;
import com.zoho.waf.api.WAFAppAPIConfiguration;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.api.error.APIParseException;
import com.zoho.waf.api.error.APIValidationErrorCode;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.protection.AuthenticationRule;
import com.zoho.waf.api.protection.AuthenticationValidator;
import com.zoho.waf.api.protection.AuthorizationRule;
import com.zoho.waf.api.protection.AuthorizationValidator;
import com.zoho.waf.api.protection.CORSAPIProtectionRule;
import com.zoho.waf.api.protection.CORSAPIProtectionValidator;
import com.zoho.waf.api.protection.CSRFProtectionRule;
import com.zoho.waf.api.protection.CSRFProtectionValidator;
import com.zoho.waf.api.protection.CaptchaProtectionRule;
import com.zoho.waf.api.protection.CaptchaProtectionValidator;
import com.zoho.waf.api.protection.FramingProtectionRule;
import com.zoho.waf.api.protection.FramingProtectionValidator;
import com.zoho.waf.api.protection.HttpCacheProtectionRule;
import com.zoho.waf.api.protection.HttpCacheProtectionValidator;
import com.zoho.waf.api.protection.RateLimitProtectionRule;
import com.zoho.waf.api.protection.RateLimitProtectionValidator;
import com.zoho.waf.api.protection.RemoteIPProtectionRule;
import com.zoho.waf.api.protection.RemoteIPProtectionValidator;
import com.zoho.waf.api.protection.UserProtectionValidator;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.core.event.AppAPIAccessEvent;
import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.validator.ValidationResult;
import com.zoho.waf.core.validator.Validator;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.core.validator.error.ValidatorErrorCode;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public class HttpAPIValidator {
   private static final Logger LOGGER = Logger.getLogger(HttpAPIValidator.class.getName());
   private static final String MALICIOUS_IP_ACCESS = "Malicious IP Access";
   private WAFAgentProxy agentProxy;
   private AppProtection appProtection;
   private HttpAPIDefinition inputAPIDefinition;
   private HttpAPICustomProtectionValidator customProtectionValidator;
   private HttpAPIAccessTracker httpAPIAccessTracker;

   public HttpAPIValidator(WAFAgentProxy proxy, HttpAPIDefinition apiDefinition, HttpAPIAccessTracker httpAPIAccessTracker) {
      this.agentProxy = proxy;
      this.appProtection = this.agentProxy.getWAFApp().getAppProtection();
      this.inputAPIDefinition = apiDefinition;
      this.httpAPIAccessTracker = httpAPIAccessTracker;
      if (this.agentProxy.getWAFApp().getIngressPolicies() != null) {
         this.customProtectionValidator = new HttpAPICustomProtectionValidator(
            this.agentProxy, apiDefinition, httpAPIAccessTracker, this.agentProxy.getWAFApp().getIngressPolicies()
         );
      }
   }

   public void validate() throws APIValidationException, ParseException, RuleException {
      try {
         this.validateInput();
      } catch (APIValidationException var3) {
         AttackMeta attackMeta = this.getAttackFromAPIValidationException(var3);
         if (attackMeta != null) {
            this.httpAPIAccessTracker.blocked(attackMeta);
         } else {
            this.httpAPIAccessTracker.blocked();
         }

         throw var3;
      }
   }

   private AttackMeta getAttackFromAPIValidationException(APIValidationException e) {
      APIValidationErrorCode apiValidationErrorCode = (APIValidationErrorCode)e.getErrorCode();
      if (apiValidationErrorCode == APIValidationErrorCode.CUSTOM_PROTECTION_VALIDATION_FAILED && e.getCause() instanceof ValidationException) {
         ValidationException ve = (ValidationException)e.getCause();
         if (ve.getErrorCode() == ValidatorErrorCode.ERROR_INVALID_INPUT) {
            ValidationResult vr = ve.getValidationResult();
            Rule rule = vr.getRule();
            return rule.getAttacks() != null && !rule.getAttacks().isEmpty() ? rule.getAttacks().get(0) : AttackMeta.OTHERS;
         }
      }

      return apiValidationErrorCode.getAttackMeta();
   }

   public void validateInput() throws APIValidationException, ParseException, RuleException {
      String uri = this.inputAPIDefinition.getPath();
      String method = this.inputAPIDefinition.getMethod();
      String remoteIP = this.inputAPIDefinition.getRemoteAddr();
      this.validateCustomProtection(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.REMOTE_IP);
      this.validateCustomProtection(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.URI);
      this.validateCustomProtection(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.METHOD);
      this.validateCustomProtection(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.SCHEME);
      this.validateCustomProtection(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.DOMAIN);
      this.validateCustomProtection(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.PORT);
      this.validateCustomProtection(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.HEADER);
      this.validateCustomProtection(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.COOKIE);
      this.validateCustomProtection(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.QUERY_STRING);
      this.validateCustomProtection(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.QUERY_PARAM);
      this.validateCustomProtection(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.PARAM);

      Optional<WAFAppHttpAPI> httpAPIOptional;
      try {
         httpAPIOptional = this.lookupAPI(this.inputAPIDefinition);
      } catch (APIException var26) {
         LOGGER.log(Level.SEVERE, "API lookup failed. Http Path : {0}, Method : {1}, Remote_IP: {2}", new Object[]{uri, method, remoteIP});
         throw new APIValidationException(APIValidationErrorCode.API_LOOKUP_FAILED, var26);
      }

      if (httpAPIOptional.isPresent()) {
         WAFAppHttpAPI httpAPI = httpAPIOptional.get();
         WAFAPITransaction wafapiTransaction = WAFAPITransaction.getInstance();
         wafapiTransaction.setCurrentAppAPI(httpAPI);
         this.inputAPIDefinition.setAppAPI(httpAPI);
         this.httpAPIAccessTracker.setHttpAPIRule(httpAPI);

         try {
            this.validateAPIPolicy(httpAPI.getAPIId());
         } catch (ValidationException var25) {
            LOGGER.log(
               Level.SEVERE, "Protecton policy validation failed. Http API : {0}, Method : {1}, message: {2}", new Object[]{uri, method, var25.getMessage()}
            );
            throw new APIValidationException(APIValidationErrorCode.POLICY_VALIDATION_FAILED, var25);
         }
      }

      Optional<Rule> domainRuleOptional = httpAPIOptional.map(WAFAppHttpAPI::getDomainRule);
      if (domainRuleOptional.isPresent()) {
         Rule domainRule = domainRuleOptional.get();
         String domainValue = this.inputAPIDefinition.getServerName();

         ValidationResult result;
         try {
            result = Validator.validate(domainRule, domainValue);
         } catch (ParseException var23) {
            LOGGER.log(Level.SEVERE, "Domain parsing failed. Http API : {0}, Method : {1}, Domain: {2}", new Object[]{uri, method, domainValue});
            throw new APIParseException(ParseErrorCode.DOMAIN_PARSING_FAILED, var23);
         } catch (ValidationException var24) {
            LOGGER.log(Level.SEVERE, "Domain validation failed. Http API : {0}, Method : {1}, Domain: {2}", new Object[]{uri, method, domainValue});
            throw new APIValidationException(APIValidationErrorCode.DOMAIN_VALIDATION_FAILED, var24);
         }

         if (!result.isMatched()) {
            LOGGER.log(Level.SEVERE, "Invalid domain value is passed. Http API : {0}, Method : {1}, Domain: {2}", new Object[]{uri, method, domainValue});
            throw new APIValidationException(APIValidationErrorCode.INVALID_DOMAIN);
         }
      }

      RemoteIPProtectionRule apiRemoteIpProtectionRule = httpAPIOptional.map(WAFAppHttpAPI::getRemoteIPProtectionRule).orElse(null);
      if (apiRemoteIpProtectionRule != null && apiRemoteIpProtectionRule.isEnabled()) {
         RemoteIPProtectionValidator remoteIpValidator = new RemoteIPProtectionValidator(this.agentProxy, apiRemoteIpProtectionRule, this.inputAPIDefinition);
         if (!remoteIpValidator.checkProtection()) {
            LOGGER.log(Level.SEVERE, "Remote IP validation failed. Http API : {0}, Method : {1}, Remote_IP: {2}", new Object[]{uri, method, remoteIP});
            throw new APIValidationException(APIValidationErrorCode.INVALID_REMOTE_IP);
         }

         this.monitorMaliciousRemoteIP(apiRemoteIpProtectionRule, remoteIP);
      } else if (this.appProtection != null) {
         RemoteIPProtectionRule appRemoteIpProtectionRule = this.appProtection.getRemoteIPProtectionRule();
         this.monitorMaliciousRemoteIP(appRemoteIpProtectionRule, remoteIP);
      }

      RateLimitProtectionRule ratelimitProtectionRule = httpAPIOptional.map(WAFAppHttpAPI::getRateLimitProtectionRule).orElse(null);
      if (ratelimitProtectionRule != null) {
         RateLimitProtectionValidator rateLimitProtectionValidator = new RateLimitProtectionValidator(
            this.agentProxy, ratelimitProtectionRule, this.inputAPIDefinition
         );
         rateLimitProtectionValidator.checkProtection();
      }

      WAFAppHttpAPIRequestHeader contentLengthHeader = httpAPIOptional.map(WAFAppHttpAPI::getContentLengthRequestHeader).orElse(null);
      if (contentLengthHeader == null) {
         contentLengthHeader = this.agentProxy.getDefaultContentLengthHeader();
      }

      if (contentLengthHeader != null) {
         HttpRequestHeaderValidator requestHeaderValidator = new HttpRequestHeaderValidator(this.agentProxy, this.inputAPIDefinition, contentLengthHeader);
         requestHeaderValidator.validatingContentLengthRequestHeader();
      }

      if (httpAPIOptional.isPresent() && this.agentProxy.isHeaderValidationEnabled()) {
         HttpRequestHeaderValidator requestHeaderValidator = new HttpRequestHeaderValidator(this.agentProxy, this.inputAPIDefinition, httpAPIOptional.get());
         requestHeaderValidator.validate();
      } else {
         this.inputAPIDefinition.setValidatedComponentValue(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.HEADER, this.inputAPIDefinition.getParsedHeaderMap());
      }

      if (httpAPIOptional.isPresent() && this.agentProxy.isCookieValidationEnabled()) {
         HttpRequestCookieValidator requestCookieValidator = new HttpRequestCookieValidator(this.agentProxy, this.inputAPIDefinition, httpAPIOptional.get());
         requestCookieValidator.validate();
      } else {
         this.inputAPIDefinition.setValidatedComponentValue(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.COOKIE, this.inputAPIDefinition.getParsedCookies());
      }

      if (httpAPIOptional.isPresent()) {
         HttpRequestQueryParamValidator requestParamValidator = new HttpRequestQueryParamValidator(
            this.agentProxy, this.inputAPIDefinition, httpAPIOptional.get(), this.inputAPIDefinition.getParsedQueryParameterMap()
         );
         requestParamValidator.validate();
      } else {
         this.inputAPIDefinition
            .setValidatedComponentValue(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.QUERY_PARAM, this.inputAPIDefinition.getParsedQueryParameterMap());
      }

      RequestBodyValidation requestBodyValidation = null;
      if (httpAPIOptional.isPresent() && this.agentProxy.isBodyValidationEnabled()) {
         requestBodyValidation = new RequestBodyValidation(
            this.agentProxy, httpAPIOptional.get(), this.customProtectionValidator, this.inputAPIDefinition, this.httpAPIAccessTracker
         );
         if (!requestBodyValidation.validateBodyLast()) {
            requestBodyValidation.parse();
            requestBodyValidation.validate();
         }
      } else {
         this.inputAPIDefinition
            .setValidatedComponentValue(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.BODY_PARAM, this.inputAPIDefinition.getParsedBodyParameterMap());
         this.validateCustomProtection(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.BODY_PARAM);
         this.validateCustomProtection(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.FILE);
      }

      AuthenticationRule authenticationRule = httpAPIOptional.map(WAFAppAPI::getAuthenticationRule).orElse(null);
      if (authenticationRule != null && authenticationRule.isEnabled()) {
         ValidationResult resultx;
         try {
            AuthenticationValidator authenticationValidator = new AuthenticationValidator(authenticationRule, this.inputAPIDefinition);
            authenticationValidator.validate();
            resultx = authenticationValidator.getResult();
         } catch (ParseException var21) {
            LOGGER.log(Level.SEVERE, "Http Request parsing failed. Http API : {0}, Method : {1}, Remote IP : {2}", new Object[]{uri, method, remoteIP});
            throw new APIParseException(ParseErrorCode.REQUEST_PARSING_FAILED, var21);
         } catch (ValidationException var22) {
            LOGGER.log(Level.SEVERE, "Authentication. Http API : {0}, Method : {1}, Remote IP : {2}", new Object[]{uri, method, remoteIP});
            throw new APIValidationException(APIValidationErrorCode.AUTHENTICATION_FAILED, var22);
         }

         if (!resultx.isMatched()) {
            LOGGER.log(Level.SEVERE, "Authentication Failed. Http API : {0}, Method : {1}, Remote IP : {2}", new Object[]{uri, method, remoteIP});
            throw new APIValidationException(APIValidationErrorCode.AUTHENTICATION_FAILED);
         }

         UserProtectionValidator userProtection = new UserProtectionValidator(this.agentProxy, this.inputAPIDefinition);
         userProtection.checkProtection();
      }

      CSRFProtectionRule csrfRule = httpAPIOptional.map(WAFAppHttpAPI::getCSRFfProtectionRule).orElse(null);
      if (csrfRule != null && csrfRule.isEnabled()) {
         CSRFProtectionValidator csrfProtection = new CSRFProtectionValidator(csrfRule, this.inputAPIDefinition);
         if (!csrfProtection.checkProtection()) {
            LOGGER.log(
               Level.SEVERE,
               "CSRF Protection Check Failed. Http API : {0}, Method : {1}, Remote IP : {2}, Client ID Name: {3}, Verification ID Name: {4}",
               new Object[]{
                  this.inputAPIDefinition.getPath(),
                  this.inputAPIDefinition.getMethod(),
                  this.inputAPIDefinition.getRemoteAddr(),
                  this.agentProxy.getClientIdName(),
                  csrfRule.getVerificationIDName()
               }
            );
            throw new APIValidationException(APIValidationErrorCode.CSRF_PROTECTION_VALIDATION_FAILED);
         }
      } else if (!this.inputAPIDefinition.isWriteAPI() && this.inputAPIDefinition.isWebHttpAPI()) {
         CSRFTokenUtil.validateAndSetCSRFCookie(this.agentProxy.getClientIdName(), this.inputAPIDefinition);
      }

      FramingProtectionRule framingProtectionRule = httpAPIOptional.map(WAFAppHttpAPI::getFramingProtectionRule).orElse(null);
      if (framingProtectionRule != null && framingProtectionRule.isEnabled()) {
         FramingProtectionValidator protection = new FramingProtectionValidator(framingProtectionRule, this.inputAPIDefinition);
         protection.checkProtection();
      }

      CORSAPIProtectionRule corsRule = httpAPIOptional.map(WAFAppHttpAPI::getCORSProtectionRule).orElse(null);
      if (corsRule != null && corsRule.isEnabled()) {
         CORSAPIProtectionValidator protection = new CORSAPIProtectionValidator(corsRule, this.inputAPIDefinition);
         protection.checkProtection();
         if (this.inputAPIDefinition.getResponse().isCommitted()) {
            return;
         }
      }

      Map<String, String> safeHeaders = httpAPIOptional.map(WAFAppHttpAPI::getSecureResponseHeaders).orElse(null);
      if (safeHeaders != null) {
         for (Entry<String, String> header : safeHeaders.entrySet()) {
            this.inputAPIDefinition.getResponse().setHeader(header.getKey(), header.getValue());
         }
      }

      AuthorizationRule authorizationRule = httpAPIOptional.map(WAFAppAPI::getAuthorizationRule).orElse(null);
      if (authorizationRule != null) {
         ValidationResult resultxx;
         try {
            AuthorizationValidator authorizationValidator = new AuthorizationValidator(authorizationRule, this.inputAPIDefinition, httpAPIOptional.get());
            authorizationValidator.validate();
            resultxx = authorizationValidator.getResult();
         } catch (ParseException var19) {
            LOGGER.log(Level.SEVERE, "Http Request parsing failed. Http API : {0}, Method : {1}, Remote IP : {2}", new Object[]{uri, method, remoteIP});
            throw new APIParseException(ParseErrorCode.REQUEST_PARSING_FAILED, var19);
         } catch (ValidationException var20) {
            LOGGER.log(Level.SEVERE, "Authorization Failed. Http API : {0}, Method : {1}, Remote IP : {2}", new Object[]{uri, method, remoteIP});
            throw new APIValidationException(APIValidationErrorCode.AUTHORIZATION_FAILED, var20);
         }

         if (!resultxx.isMatched()) {
            LOGGER.log(Level.SEVERE, "Authorization Failed. Http API : {0}, Method : {1}, Remote IP : {2}", new Object[]{uri, method, remoteIP});
            throw new APIValidationException(APIValidationErrorCode.AUTHORIZATION_FAILED);
         }
      }

      HttpCacheProtectionRule httpCacheControlRule = httpAPIOptional.map(WAFAppHttpAPI::getHttpCacheProtectionRule).orElse(null);
      if (httpCacheControlRule != null && httpCacheControlRule.isEnabled()) {
         HttpCacheProtectionValidator httpCacheControlValidator = new HttpCacheProtectionValidator(httpCacheControlRule, this.inputAPIDefinition);
         httpCacheControlValidator.checkProtection();
      }

      if (this.agentProxy.isBodyValidationEnabled() && requestBodyValidation != null && requestBodyValidation.validateBodyLast()) {
         requestBodyValidation.parse();
         requestBodyValidation.validate();
      }

      CaptchaProtectionRule captchaProtectionRule = httpAPIOptional.map(WAFAppHttpAPI::getCaptchaProtectionRule).orElse(null);
      if (captchaProtectionRule != null) {
         CaptchaProtectionValidator captchaProtectionValidator = new CaptchaProtectionValidator(captchaProtectionRule, this.inputAPIDefinition);
         if (!captchaProtectionValidator.checkProtection()) {
            LOGGER.log(
               Level.SEVERE,
               "CAPTCHA Protection Check Failed. Http API : {0}, Method : {1}, Remote IP : {2}, Provider Name: {3}",
               new Object[]{
                  this.inputAPIDefinition.getPath(),
                  this.inputAPIDefinition.getMethod(),
                  this.inputAPIDefinition.getRemoteAddr(),
                  captchaProtectionRule.getCaptchaProviderName()
               }
            );
            throw new APIValidationException(APIValidationErrorCode.CAPTCHA_PROTECTION_VALIDATION_FAILED);
         }

         this.inputAPIDefinition.setHIPVerified(true);
      }
   }

   private void validateAPIPolicy(long apiID) throws ProtectionPolicyException {
      List<WAFProtectionPolicy> apiProtectionPolicies = this.agentProxy
         .getWAFApp()
         .getAPIProtectionPolicy(WAFProtectionPolicy.PROTECTION_POLICY_TYPE.REMOTE_IP, apiID);
      if (apiProtectionPolicies != null) {
         for (WAFProtectionPolicy protectionPolicy : apiProtectionPolicies) {
            if (protectionPolicy.isEnabled() && !protectionPolicy.isExpired()) {
               WAFProtectionPolicyValidator validator = WAFProtectionPolicyValidator.getInstance(
                  this.agentProxy, protectionPolicy, this.httpAPIAccessTracker, this.inputAPIDefinition
               );
               validator.validate();
            }
         }
      }
   }

   private void monitorMaliciousRemoteIP(RemoteIPProtectionRule remoteIpProtectionRule, String remoteIP) {
      if ((remoteIpProtectionRule == null || !remoteIpProtectionRule.isBlockMalicious()) && this.agentProxy.isMonitorMaliciousRemoteIPEnable()) {
         IP ip = new IP(remoteIP, this.agentProxy);
         if (ip.isMalicious()) {
            AppAPIAccessEvent apiAccessEvent = new AppAPIAccessEvent("Malicious IP Access", this.inputAPIDefinition);
            WAFAPITransaction.getInstance().trackSuspectedEvent(apiAccessEvent);
         }
      }
   }

   private Optional<WAFAppHttpAPI> lookupAPI(HttpAPIDefinition inputAPIDefinition) throws APIValidationException, APIException {
      if (!this.agentProxy.isEnabledAPISecurity() && !this.agentProxy.isApiDiscoveryEnabled()) {
         return Optional.ofNullable(null);
      } else {
         WAFAppHttpAPI appHttpAPI = this.lookupConfiguredAPI(inputAPIDefinition);
         if (this.agentProxy.isEnabledAPISecurity() && appHttpAPI == null && !this.agentProxy.isApiDiscoveryEnabled()) {
            LOGGER.log(
               Level.SEVERE,
               "API rule not found for the request uri : {0} & method : {1}",
               new Object[]{inputAPIDefinition.getPath(), inputAPIDefinition.getMethod()}
            );
            throw new APIValidationException(APIValidationErrorCode.API_NOT_FOUND);
         } else {
            if (this.agentProxy.isApiDiscoveryEnabled() && appHttpAPI == null) {
               this.learnAPI(inputAPIDefinition);
            }

            return Optional.ofNullable(appHttpAPI);
         }
      }
   }

   private WAFAppHttpAPI lookupConfiguredAPI(HttpAPIDefinition inputAPIDefinition) throws APIException, APIValidationException {
      WAFAppAPIConfiguration httpAPIConfiguration = this.agentProxy
         .getWAFApp()
         .getAppAPIConfiguration()
         .getProtocolConfiguration(inputAPIDefinition.getAPIProtocol());
      if (httpAPIConfiguration != null) {
         return (WAFAppHttpAPI)httpAPIConfiguration.getAPI(inputAPIDefinition);
      } else {
         LOGGER.log(Level.SEVERE, "API rule not found for the protocol : {0}", inputAPIDefinition.getAPIProtocol());
         return null;
      }
   }

   private void learnAPI(HttpAPIDefinition inputAPIDefinition) throws APIException, APIValidationException {
      WAFAppAPIConfiguration httpAPIConfiguration = this.agentProxy
         .getWAFApp()
         .getAppAPIConfiguration()
         .getProtocolConfiguration(inputAPIDefinition.getAPIProtocol());
      if (httpAPIConfiguration != null) {
         httpAPIConfiguration.handleAPINotFound(inputAPIDefinition);
      } else {
         LOGGER.log(Level.SEVERE, "API rule not found for the protocol : {0}", inputAPIDefinition.getAPIProtocol());
      }
   }

   private void validateCustomProtection(HttpRequestDefinition.HTTP_REQUEST_COMPONENT httpRequestComponent) throws APIValidationException {
      if (this.customProtectionValidator != null) {
         this.customProtectionValidator.validateComponent(httpRequestComponent);
      }
   }
}
