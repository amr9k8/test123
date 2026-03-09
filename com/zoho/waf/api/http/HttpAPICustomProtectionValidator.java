package com.zoho.waf.api.http;

import com.zoho.waf.agent.WAFAPITransaction;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFAgentRuleEngineManager;
import com.zoho.waf.agent.attack.LiveAttack;
import com.zoho.waf.agent.attack.LiveAttackQueue;
import com.zoho.waf.agent.http.HttpAPIAccessTracker;
import com.zoho.waf.agent.stats.HttpAPIAttackStat;
import com.zoho.waf.agent.stats.WAFAgentStats;
import com.zoho.waf.api.error.APIValidationErrorCode;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.core.event.AppAPIAccessEvent;
import com.zoho.waf.core.event.WAFOrgEvent;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleEngineManager;
import com.zoho.waf.core.rule.RuleSet;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.rule.WAFProtectionPolicy;
import com.zoho.waf.core.rule.action.Action;
import com.zoho.waf.core.rule.action.BlockAction;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.validator.RuleSetValidator;
import com.zoho.waf.core.validator.ValidationResult;
import com.zoho.waf.core.validator.ValueValidator;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.util.StringUtil;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class HttpAPICustomProtectionValidator {
   private static final Logger LOGGER = Logger.getLogger(HttpAPICustomProtectionValidator.class.getName());
   private static final String HTTP_API_ATTACK_EVENT_NAME = "Http API Attack";
   private final WAFAgentProxy agentProxy;
   private final Collection<WAFProtectionPolicy> ingressPolicies;
   private final Map<Rule, ValidationResult> activeRules;
   private final HttpAPIDefinition inputHttpAPI;
   private final Set<HttpRequestDefinition.HTTP_REQUEST_COMPONENT> validatedComponents;
   private final HttpAPIAccessTracker httpAPIAccessTracker;

   public HttpAPICustomProtectionValidator(
      WAFAgentProxy agentProxy, HttpAPIDefinition inputHttpAPI, HttpAPIAccessTracker httpAPIAccessTracker, Collection<WAFProtectionPolicy> ingressPolicies
   ) {
      this.agentProxy = agentProxy;
      this.inputHttpAPI = inputHttpAPI;
      this.httpAPIAccessTracker = httpAPIAccessTracker;
      this.ingressPolicies = ingressPolicies;
      this.activeRules = new HashMap<>();
      this.validatedComponents = new HashSet<>();
   }

   public void validateComponent(HttpRequestDefinition.HTTP_REQUEST_COMPONENT httpRequestComponent) throws APIValidationException {
      this.validatedComponents.add(httpRequestComponent);

      for (WAFProtectionPolicy policy : this.ingressPolicies) {
         if (policy.getRuleSet() != null && policy.getRuleSet().getRules() != null) {
            try {
               RuleSet ruleSet = policy.getRuleSet();
               RuleEngineManager ruleEngineManager = WAFAgentRuleEngineManager.getInstance();
               RuleSetValidator validator = ruleEngineManager.getRuleSetValidatorInstance(ruleSet, this.inputHttpAPI);
               Map<Rule, ValidationResult> componentValidationResult = validator.validateComponent(httpRequestComponent);
               this.validateComponentResult(componentValidationResult, policy.getPolicyAutoId());
               this.validateActiveRules(httpRequestComponent, this.inputHttpAPI, policy.getPolicyAutoId());
               if (!componentValidationResult.isEmpty()) {
                  this.activeRules.putAll(componentValidationResult);
               }
            } catch (ValidationException var8) {
               LOGGER.log(
                  Level.SEVERE, "Custom protection validation failed for Component: {0}, Policy: {1}", new Object[]{httpRequestComponent, policy.getName()}
               );
               throw new APIValidationException(APIValidationErrorCode.CUSTOM_PROTECTION_VALIDATION_FAILED, var8);
            } catch (Throwable var9) {
               LOGGER.log(Level.SEVERE, "Rule validation failed. Policy Id: " + policy.getPolicyAutoId(), var9);
            }
         }
      }
   }

   private void validateActiveRules(
      HttpRequestDefinition.HTTP_REQUEST_COMPONENT httpRequestComponent, HttpRequestDefinition requestDefinition, long policyAutoId
   ) throws ValidationException {
      Iterator<Entry<Rule, ValidationResult>> it = this.activeRules.entrySet().iterator();

      while (it.hasNext()) {
         Entry<Rule, ValidationResult> entry = it.next();
         Rule rule = entry.getKey();

         try {
            ValueValidator validator = (ValueValidator)rule.getRuleEngineManager().getValidatorInstance(rule, requestDefinition);
            ValidationResult result = validator.validateComponent(httpRequestComponent);
            if (result != null) {
               if (result.isMatched()) {
                  entry.getValue().addComponentResult(httpRequestComponent, result);
                  if (this.isAllComponentValidated(rule)) {
                     this.doActions(rule, entry.getValue(), policyAutoId);
                     it.remove();
                  }
               } else {
                  it.remove();
               }
            }
         } catch (ValidationException var10) {
            throw var10;
         } catch (Throwable var11) {
            it.remove();
            LOGGER.log(Level.SEVERE, "Rule validation failed. Rule Id: " + rule.getRuleAutoId(), var11);
         }
      }
   }

   private void validateComponentResult(Map<Rule, ValidationResult> componentValidationResult, long policyAutoId) throws ValidationException {
      if (!componentValidationResult.isEmpty()) {
         Iterator<Entry<Rule, ValidationResult>> it = componentValidationResult.entrySet().iterator();

         while (it.hasNext()) {
            Entry<Rule, ValidationResult> entry = it.next();
            Rule rule = entry.getKey();
            ValidationResult result = entry.getValue();
            if (this.isAllComponentValidated(rule)) {
               this.doActions(rule, result, policyAutoId);
               it.remove();
            }
         }
      }
   }

   private boolean isAllComponentValidated(Rule rule) throws ValidationException {
      if (rule instanceof ValueRule) {
         ValueRule valueRule = (ValueRule)rule;
         if (this.validatedComponents.containsAll(valueRule.getRuleConfiguredComponents())) {
            return true;
         }
      }

      return false;
   }

   public void doActions(Rule rule, ValidationResult result, long policyAutoId) throws ValidationException {
      List<Action> actions = rule.getTrueActions();
      if (actions != null) {
         AttackMeta attackMeta = this.getAttackMeta(rule);

         for (Action action : actions) {
            if (action.getType() == Action.ACTION_TYPE.BLOCK) {
               this.doBlockAction(rule, attackMeta, (BlockAction)action, result, policyAutoId);
            } else if (action.getType() == Action.ACTION_TYPE.EVENT) {
               WAFAPITransaction apiTransaction = WAFAPITransaction.getInstance();
               this.trackAttack(rule, attackMeta, WAFStatus.suspected);
               AppAPIAccessEvent apiAccessEvent = new AppAPIAccessEvent("Http API Attack", this.inputHttpAPI, rule.getRuleAutoId(), policyAutoId);
               apiAccessEvent.attack(attackMeta, null, null, false);
               apiAccessEvent.setSeverity(WAFOrgEvent.SEVERITY_TYPE.MEDIUM);
               apiTransaction.trackSuspectedEvent(apiAccessEvent);
               this.httpAPIAccessTracker.suspected(attackMeta);
            }
         }
      }
   }

   private void doBlockAction(Rule rule, AttackMeta attackMeta, BlockAction blockAction, ValidationResult result, long policyAutoId) throws ValidationException {
      boolean isBlockActiveMode = blockAction.isActiveMode();
      this.trackAttack(rule, attackMeta, isBlockActiveMode ? WAFStatus.blocked : WAFStatus.allowed);
      WAFAPITransaction apiTransaction = WAFAPITransaction.getInstance();
      AppAPIAccessEvent apiAccessEvent = new AppAPIAccessEvent("Http API Attack", this.inputHttpAPI, rule.getRuleAutoId(), policyAutoId);
      apiAccessEvent.attack(attackMeta, null, null, isBlockActiveMode);
      apiAccessEvent.setSeverity(isBlockActiveMode ? WAFOrgEvent.SEVERITY_TYPE.HIGH : WAFOrgEvent.SEVERITY_TYPE.CRITICAL);
      apiTransaction.trackEvent(apiAccessEvent);
      if (!isBlockActiveMode) {
         this.trackLiveAttack(rule, attackMeta, blockAction.getActivationDelayExpiry());
         this.httpAPIAccessTracker.allowed(attackMeta);
      } else {
         LOGGER.log(
            Level.SEVERE,
            "Attack on Http API Access Blocked. Http API : {0}, Method : {1}, Remote IP : {2}, Attack Meta: {3}",
            new Object[]{this.inputHttpAPI.getPath(), this.inputHttpAPI.getMethod(), this.inputHttpAPI.getRemoteAddr(), attackMeta}
         );
         blockAction.doAction(this.inputHttpAPI, rule, result);
      }
   }

   private void trackLiveAttack(Rule rule, AttackMeta attackMeta, long expiryTime) {
      LiveAttackQueue liveAttackQueue = this.agentProxy.getLiveAttackQueue();
      if (liveAttackQueue != null) {
         ConcurrentMap<Long, Long> notifiedAttacks = this.agentProxy.getNotifiedAttacks();
         Long existingValue = notifiedAttacks.putIfAbsent(rule.getRuleAutoId(), expiryTime);
         if (existingValue == null) {
            LiveAttack liveAttack = new LiveAttack(
               attackMeta,
               this.httpAPIAccessTracker.getHttpAPIRule() != null ? this.httpAPIAccessTracker.getHttpAPIRule().getAPIId() : -1L,
               rule.getRuleAutoId(),
               this.httpAPIAccessTracker.getApiDefinition().getRemoteAddr(),
               System.currentTimeMillis()
            );
            liveAttackQueue.add(liveAttack);
         }
      }
   }

   private void trackAttack(Rule rule, AttackMeta attackMeta, WAFStatus status) {
      WAFAgentStats agentStats = this.agentProxy.getAgentStats();
      if (agentStats != null) {
         String path = null;
         String method = null;
         String actionParam = null;
         WAFAppHttpAPI httpAPIRule = this.httpAPIAccessTracker.getHttpAPIRule();
         if (httpAPIRule != null) {
            path = httpAPIRule.getPath();
            method = httpAPIRule.getMethod();
            if (httpAPIRule.getActualActionParamName() != null && httpAPIRule.getActualActionParamValue() != null) {
               actionParam = StringUtil.combineStrings("=", httpAPIRule.getActualActionParamName(), httpAPIRule.getActualActionParamValue());
            }
         }

         HttpAPIAttackStat httpAPIAttackStat = new HttpAPIAttackStat(path, method, actionParam, rule.getRuleAutoId(), attackMeta, status);
         agentStats.addHttpAPIAttackStat(httpAPIAttackStat);
      }
   }

   private AttackMeta getAttackMeta(Rule rule) {
      return rule.getAttacks() != null && !rule.getAttacks().isEmpty() ? rule.getAttacks().get(0) : AttackMeta.OTHERS;
   }
}
