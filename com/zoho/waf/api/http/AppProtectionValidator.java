package com.zoho.waf.api.http;

import com.zoho.waf.agent.AppProtection;
import com.zoho.waf.agent.WAFAPITransaction;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.core.parser.URLParser;
import com.zoho.waf.agent.core.type.Domain;
import com.zoho.waf.agent.core.type.IP;
import com.zoho.waf.agent.core.type.URL;
import com.zoho.waf.agent.error.AppProtectionException;
import com.zoho.waf.agent.http.HttpAccessTracker;
import com.zoho.waf.api.error.APIParseException;
import com.zoho.waf.api.error.APIValidationErrorCode;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.protection.GeoFenceProtectionRule;
import com.zoho.waf.api.protection.GeoFenceProtectionValidator;
import com.zoho.waf.api.protection.HSTSAPIProtectionRule;
import com.zoho.waf.api.protection.HSTSAPIProtectionValidator;
import com.zoho.waf.api.protection.HttpMethodProtectionRule;
import com.zoho.waf.api.protection.HttpMethodProtectionValidator;
import com.zoho.waf.api.protection.MatrixParamAPIProtectionRule;
import com.zoho.waf.api.protection.MatrixParamAPIProtectionValidator;
import com.zoho.waf.api.protection.RemoteIPProtectionRule;
import com.zoho.waf.api.protection.RemoteIPProtectionValidator;
import com.zoho.waf.api.protection.attack.HttpAPIAttackDetector;
import com.zoho.waf.api.protection.attack.HttpAPIAttackProtection;
import com.zoho.waf.api.protection.attack.pathtraversal.HttpAPIPathTraversalProtector;
import com.zoho.waf.api.protection.attack.pathtraversal.PathTraversalProtection;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.attack.protection.error.AttackProtectionErrorCode;
import com.zoho.waf.core.attack.protection.error.AttackProtectionException;
import com.zoho.waf.core.event.AppAPIAccessEvent;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.URLUtil;
import com.zoho.waf.util.constant.AppConstant;
import java.util.logging.Level;
import java.util.logging.Logger;

public class AppProtectionValidator {
   private static final Logger LOGGER = Logger.getLogger(AppProtectionValidator.class.getName());
   private final WAFAgentProxy agentProxy;
   private final AppProtection appProtection;
   private HttpAccessTracker tracker;
   private HttpAPIPathTraversalProtector pathTraversalProtector;
   public static final String GREY_LISTED_REMOTE_IP = "Grey Listed Remote IP";
   private static final String MALICIOUS_REFERER_DOMAIN = "Malicious Referer Domain";
   private static final String MALICIOUS_REFERER_URL = "Malicious Referer URL";

   public AppProtectionValidator(WAFAgentProxy agentProxy, AppProtection appProtection, HttpAccessTracker tracker) {
      this.agentProxy = agentProxy;
      this.appProtection = appProtection;
      this.tracker = tracker;
   }

   public void validate(TypeDefinition definition) throws AppProtectionException, APIValidationException, APIParseException, RuleException, AttackProtectionException {
      if (definition instanceof HttpAPIDefinition) {
         try {
            this.validateAPI((HttpAPIDefinition)definition);
         } catch (APIValidationException | APIParseException | RuleException | AttackProtectionException var4) {
            if (var4.getErrorCode() instanceof APIValidationErrorCode) {
               APIValidationErrorCode apiValidationErrorCode = (APIValidationErrorCode)var4.getErrorCode();
               this.tracker.blocked(apiValidationErrorCode.getAttackMeta());
            } else if (var4.getErrorCode() instanceof AttackProtectionErrorCode) {
               AttackProtectionErrorCode attackProtectionErrorCode = (AttackProtectionErrorCode)var4.getErrorCode();
               this.tracker.blocked(attackProtectionErrorCode.getAttackMeta());
            } else {
               this.tracker.blocked();
            }

            throw var4;
         }
      }
   }

   private void validateAPI(HttpAPIDefinition apiDefinition) throws AppProtectionException, APIValidationException, APIParseException, RuleException, AttackProtectionException {
      String uri = apiDefinition.getPath();
      String method = apiDefinition.getMethod();
      String remoteIP = apiDefinition.getRemoteAddr();
      if (!AppConstant.AGENT_SCOPED_URLS.isAgentUrl(apiDefinition.getPath())) {
         HSTSAPIProtectionRule hstsProtectionRule = this.appProtection.getHstsProtectionRule();
         if (hstsProtectionRule != null && hstsProtectionRule.isEnabled() && apiDefinition.getScheme() != null) {
            HSTSAPIProtectionValidator hstsApiValidator = new HSTSAPIProtectionValidator(hstsProtectionRule, apiDefinition);
            if (!hstsApiValidator.checkProtection()) {
               LOGGER.log(Level.SEVERE, "Insecure transport. Http API : {0}, Method : {1}, Remote IP : {2}", new Object[]{uri, method, remoteIP});
               throw this.newAppProtectionException(APIValidationErrorCode.INSECURE_TRANSPORT);
            }
         }

         PathTraversalProtection pathTraversalProtection = this.appProtection.getPathTraversalProtection();
         if (pathTraversalProtection != null && pathTraversalProtection.isEnabled()) {
            HttpAPIAttackDetector pathTraversalAttackDetector = HttpAPIAttackDetector.newInstance(
               this.agentProxy, pathTraversalProtection.getAttackDetection(), apiDefinition
            );
            pathTraversalAttackDetector.detect();
            this.pathTraversalProtector = new HttpAPIPathTraversalProtector(pathTraversalProtection, apiDefinition);
            this.pathTraversalProtector.protectBeforeAPIAccess();
         }

         MatrixParamAPIProtectionRule matrixParamRule = this.appProtection.getMatrixParamProtectionRule();
         if (matrixParamRule != null && matrixParamRule.isEnabled()) {
            MatrixParamAPIProtectionValidator matrixParamValidator = new MatrixParamAPIProtectionValidator(matrixParamRule, apiDefinition);
            if (!matrixParamValidator.checkProtection()) {
               LOGGER.log(
                  Level.SEVERE,
                  "Request URI with path or matrix parameter is not allowed . Http API : {0}, Method : {1}, Remote IP : {2}",
                  new Object[]{uri, method, remoteIP}
               );
               throw this.newAppProtectionException(APIValidationErrorCode.MATRIX_PARAMETER_NOT_ALLOWED);
            }
         }

         HttpMethodProtectionRule methodRule = this.appProtection.getMethodProtectionRule();
         if (methodRule != null && methodRule.isEnabled()) {
            HttpMethodProtectionValidator validator = new HttpMethodProtectionValidator(methodRule, apiDefinition);
            if (!validator.checkProtection()) {
               LOGGER.log(Level.SEVERE, "Invalid method. Http API : {0}, Method : {1}", new Object[]{uri, method});
               throw this.newAppProtectionException(APIValidationErrorCode.INVALID_METHOD);
            }
         }

         IP ip = new IP(remoteIP);
         if (!ip.isInternal()) {
            RemoteIPProtectionRule remoteIpProtectionRule = this.appProtection.getRemoteIPProtectionRule();
            if (remoteIpProtectionRule != null && remoteIpProtectionRule.isEnabled()) {
               RemoteIPProtectionValidator remoteIpValidator = new RemoteIPProtectionValidator(this.agentProxy, remoteIpProtectionRule, apiDefinition);
               if (!remoteIpValidator.checkProtection()) {
                  LOGGER.log(Level.SEVERE, "Remote IP validation failed. Http API : {0}, Method : {1}, Remote_IP: {2}", new Object[]{uri, method, remoteIP});
                  throw new APIValidationException(APIValidationErrorCode.INVALID_REMOTE_IP);
               }
            }
         }

         GeoFenceProtectionRule geoFenceProtection = this.appProtection.getGeoFenceProtectionRule();
         if (geoFenceProtection != null && geoFenceProtection.isEnabled()) {
            GeoFenceProtectionValidator geoFenceValidator = new GeoFenceProtectionValidator(this.agentProxy, geoFenceProtection, apiDefinition);
            geoFenceValidator.checkProtection();
         }

         HttpAPIAttackProtection sqlInjectionProtection = this.appProtection.getSQLInjectionProtection();
         if (sqlInjectionProtection != null && sqlInjectionProtection.isEnabled()) {
            HttpAPIAttackDetector sqlInjectionAttackDetector = HttpAPIAttackDetector.newInstance(
               this.agentProxy, sqlInjectionProtection.getAttackDetection(), apiDefinition
            );
            sqlInjectionAttackDetector.detect();
         }

         HttpAPIAttackProtection ssrfProtection = this.appProtection.getSSRFProtection();
         if (ssrfProtection != null && ssrfProtection.isEnabled()) {
            HttpAPIAttackDetector ssrfAttackDetector = HttpAPIAttackDetector.newInstance(this.agentProxy, ssrfProtection.getAttackDetection(), apiDefinition);
            ssrfAttackDetector.detect();
         }

         HttpAPIAttackProtection xssProtection = this.appProtection.getXSSProtection();
         if (xssProtection != null && xssProtection.isEnabled()) {
            HttpAPIAttackDetector xssAttackDetector = HttpAPIAttackDetector.newInstance(this.agentProxy, xssProtection.getAttackDetection(), apiDefinition);
            xssAttackDetector.detect();
         }

         HttpAPIAttackProtection commandInjectionProtection = this.appProtection.getOsCommandInjectionProtection();
         if (commandInjectionProtection != null && commandInjectionProtection.isEnabled()) {
            HttpAPIAttackDetector commandInjectionAttackDetector = HttpAPIAttackDetector.newInstance(
               this.agentProxy, commandInjectionProtection.getAttackDetection(), apiDefinition
            );
            commandInjectionAttackDetector.detect();
         }

         HttpAPIAttackProtection codeInjectionProtection = this.appProtection.getCodeInjectionProtection();
         if (codeInjectionProtection != null && codeInjectionProtection.isEnabled()) {
            HttpAPIAttackDetector codeInjectionDetector = HttpAPIAttackDetector.newInstance(
               this.agentProxy, codeInjectionProtection.getAttackDetection(), apiDefinition
            );
            codeInjectionDetector.detect();
         }

         this.checkReferer(apiDefinition);
      }
   }

   private void checkReferer(HttpAPIDefinition apiDefinition) {
      if (this.agentProxy.isMonitorMaliciousRefererEnable()) {
         String refererURL = apiDefinition.getReferer();
         if (URLUtil.isValid(refererURL)) {
            URLParser urlParser = new URLParser(refererURL);

            try {
               URL url = (URL)urlParser.parse();
               if (url.isMalicious()) {
                  AppAPIAccessEvent apiAccessEvent = new AppAPIAccessEvent("Malicious Referer URL", apiDefinition);
                  WAFAPITransaction.getInstance().trackSuspectedEvent(apiAccessEvent);
                  return;
               }

               Domain domain = (Domain)url.getDomain();
               if (domain.isMalicious()) {
                  AppAPIAccessEvent apiAccessEvent = new AppAPIAccessEvent("Malicious Referer Domain", apiDefinition);
                  WAFAPITransaction.getInstance().trackSuspectedEvent(apiAccessEvent);
                  return;
               }
            } catch (Exception var7) {
               LOGGER.log(Level.WARNING, "Unable to check Referer URL : {0} ,Error Message : {1}", new Object[]{refererURL, var7.getMessage()});
            }
         }
      }
   }

   private AppProtectionException newAppProtectionException(APIValidationErrorCode apiValidationErrorCode) {
      this.tracker.blocked(apiValidationErrorCode.getAttackMeta());
      return new AppProtectionException(apiValidationErrorCode);
   }

   public HttpAPIPathTraversalProtector getPathTraversalProtector() {
      return this.pathTraversalProtector;
   }
}
