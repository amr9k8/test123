package com.zoho.waf.agent.http;

import com.zoho.waf.agent.WAFAPITransaction;
import com.zoho.waf.agent.WAFAgentConfiguration;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFAgentRuleEngineManager;
import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.agent.error.AppProtectionException;
import com.zoho.waf.agent.error.ProtectionPolicyException;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.agent.protection.policy.WAFPortalAppProtectionPolicyValidator;
import com.zoho.waf.api.error.APIParseException;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.http.AppProtectionValidator;
import com.zoho.waf.api.http.HttpAPIValidator;
import com.zoho.waf.api.protection.attack.pathtraversal.HttpAPIPathTraversalProtector;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.attack.protection.error.AttackProtectionException;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.RuleEngineManager;
import com.zoho.waf.core.rule.RuleErrorCode;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.RuleSet;
import com.zoho.waf.core.rule.WAFProtectionPolicy;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.type.def.HttpResponseDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.validator.Validator;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.util.constant.AppConstant;
import com.zoho.waf.util.date.DateFormat;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Collection;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.imageio.ImageIO;

public class WAFHttpAPIInterceptor {
   private static final Logger LOGGER = Logger.getLogger(WAFHttpAPIInterceptor.class.getName());
   protected WAFAgentProxy agentProxy;

   public void init(WAFAgentConfiguration agentConfiguration) throws WAFAgentException {
      this.agentProxy = new WAFAgentProxy(agentConfiguration);
   }

   public boolean isInitialized() {
      return this.agentProxy != null;
   }

   public boolean isAgentEnabled() {
      return this.isInitialized() ? this.agentProxy.getWAFAgent().isAgentEnabled() : false;
   }

   public void interceptBefore(HttpAPIDefinition apiDefinition) throws ValidationException, ParseException, RuleException {
      WAFAPITransaction apiTransaction = WAFAPITransaction.getInstance();
      apiTransaction.setAgentProxy(this.agentProxy);
      apiTransaction.setCurrentRequest(apiDefinition);
      HttpAPIAccessTracker httpAPIAccessTracker = new HttpAPIAccessTracker(apiDefinition);
      if (this.agentProxy.isAgentStatsEnabled()) {
         apiTransaction.setHttpAPIAccessTracker(httpAPIAccessTracker);
      }

      this.validateAppProtection(apiTransaction, httpAPIAccessTracker, apiDefinition);
      this.validateProtectionPolicies(apiTransaction, httpAPIAccessTracker, apiDefinition);
      HttpAPIValidator httpAPIValidator = new HttpAPIValidator(this.agentProxy, apiDefinition, httpAPIAccessTracker);
      apiTransaction.setHttpAPIValidator(httpAPIValidator);
      httpAPIValidator.validate();
   }

   public void interceptAfter(HttpAPIDefinition apiDefinition) throws ValidationException, ParseException, RuleException {
      this.checkAttackProtection(apiDefinition);
      this.validateCustomProtection(apiDefinition);
   }

   private void validateCustomProtection(HttpAPIDefinition apiDefinition) throws ValidationException, ParseException, RuleException {
      Collection<WAFProtectionPolicy> policies = this.agentProxy.getWAFApp().getEgressPolicies();
      if (policies != null) {
         this.validatePolicy(policies, apiDefinition);
      }
   }

   private void checkAttackProtection(HttpAPIDefinition apiDefinition) throws APIParseException, APIValidationException, RuleException {
      WAFAPITransaction apiTransaction = WAFAPITransaction.getInstance();
      if (apiTransaction.getCurrentAppProtectionValidator() != null) {
         HttpAPIPathTraversalProtector pathTraversalProtector = apiTransaction.getCurrentAppProtectionValidator().getPathTraversalProtector();
         if (pathTraversalProtector != null) {
            pathTraversalProtector.protectAfterAPIAccess(apiDefinition.getResponse());
         }
      }
   }

   private void validatePolicy(Collection<WAFProtectionPolicy> policies, TypeDefinition typeDef) throws ValidationException, ParseException, RuleException {
      for (WAFProtectionPolicy policy : policies) {
         if (policy.getRuleSet() != null) {
            RuleSet ruleSet = policy.getRuleSet();

            try {
               RuleEngineManager ruleEngineManager = WAFAgentRuleEngineManager.getInstance();
               Validator validator = ruleEngineManager.getValidatorInstance(ruleSet, typeDef);
               validator.validate();
            } catch (RuleException var8) {
               LOGGER.log(Level.SEVERE, "Rule Engine Manager Initialization failed for this ruleset:{0}", ruleSet);
               throw new RuleException(RuleErrorCode.VALIDATOR_INITIALIZATION_FAILED, var8);
            }
         }
      }
   }

   private void validateAppProtection(WAFAPITransaction apiTransaction, HttpAPIAccessTracker httpAPIAccessTracker, TypeDefinition definition) throws AppProtectionException, APIValidationException, APIParseException, RuleException, AttackProtectionException {
      WAFApp app = this.agentProxy.getWAFApp();
      if (app.getAppProtection() != null) {
         AppProtectionValidator appProtectionValidator = new AppProtectionValidator(this.agentProxy, app.getAppProtection(), httpAPIAccessTracker);
         apiTransaction.setAppProtectionValidator(appProtectionValidator);
         appProtectionValidator.validate(definition);
      }
   }

   private void validateProtectionPolicies(WAFAPITransaction apiTransaction, HttpAPIAccessTracker httpAPIAccessTracker, TypeDefinition definition) throws ProtectionPolicyException {
      WAFPortalAppProtectionPolicyValidator protectionPolicyValidator = new WAFPortalAppProtectionPolicyValidator(this.agentProxy, httpAPIAccessTracker);
      protectionPolicyValidator.validate(definition);
   }

   public boolean isWAFRequest(HttpAPIDefinition api) throws IOException {
      if (AppConstant.AGENT_SCOPED_URLS.isAgentUrl(api.getPath())) {
         this.handleAgentScopedUrl(AppConstant.AGENT_SCOPED_URLS.value(api.getPath()), api);
         return true;
      } else {
         return false;
      }
   }

   private void handleAgentScopedUrl(AppConstant.AGENT_SCOPED_URLS agenturl, HttpRequestDefinition requestWrapper) throws IOException {
      HttpResponseDefinition response = requestWrapper.getResponse();
      if (agenturl.getUrl().equals("/showcaptcha")) {
         Object result = this.agentProxy.handleWAFScopedUrl(agenturl, requestWrapper.getParameter("digest"));
         if (result instanceof BufferedImage) {
            BufferedImage captcha = (BufferedImage)result;
            String expireValuesAsDate = DateFormat.IMF_FIX_DATE.format(0L);
            response.setHeader("Expires", expireValuesAsDate);
            response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
            response.setHeader("Pragma", "no-cache");
            response.setContentType("image/jpeg");
            OutputStream out = response.getOutputStream();
            ImageIO.write(captcha, "jpg", out);
            response.setStatus(HttpResponseDefinition.RESPONSE_STATUS.OK.getValue());
         } else {
            response.setStatus(HttpResponseDefinition.RESPONSE_STATUS.BAD_REQUEST.getValue());
         }
      } else {
         Object result = this.agentProxy.handleWAFScopedUrl(agenturl, requestWrapper.getParameter("configdata"), requestWrapper.getParameter("service"));
         if (result != null) {
            if (agenturl.getResponseType() != null) {
               response.setContentType(agenturl.getResponseType());
               response.getWriter().println(result);
            }

            response.setStatus(HttpResponseDefinition.RESPONSE_STATUS.OK.getValue());
         } else {
            response.setStatus(HttpResponseDefinition.RESPONSE_STATUS.BAD_REQUEST.getValue());
         }
      }
   }
}
