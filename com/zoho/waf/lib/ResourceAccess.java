package com.zoho.waf.lib;

import com.zoho.waf.agent.WAFAPITransaction;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFAgentRuleEngineManager;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.agent.resource.protection.ResourceAccessProtector;
import com.zoho.waf.api.WAFAppAPI;
import com.zoho.waf.core.attack.protection.error.AttackProtectionException;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.RuleSet;
import com.zoho.waf.core.rule.WAFProtectionPolicy;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.validator.Validator;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.lib.error.CallErrorCode;
import com.zoho.waf.lib.error.ResourceAccessErrorCode;
import com.zoho.waf.lib.error.ResourceAccessException;
import java.util.Collection;

public abstract class ResourceAccess<R, E> implements Call<E, ResourceAccessException> {
   protected final WAFAgentProxy agentProxy;
   protected ResourceAccessProtector<R, E> attackProtector;

   public ResourceAccess() throws ResourceAccessException {
      try {
         this.agentProxy = WAFAgentProxy.getInstance();
      } catch (WAFAgentException var2) {
         throw new ResourceAccessException(CallErrorCode.AGENT_NOT_INITIALIZED, var2);
      }
   }

   @Override
   public void before() throws ResourceAccessException {
      this.trackResourceAccess();
      this.validateResourceAccess();
   }

   private void trackResourceAccess() throws ResourceAccessException {
      if (this.agentProxy.isAPIResourceAccessDiscoveryEnabled()) {
         WAFAppAPI appAPI = WAFAPITransaction.getInstance().getCurrentAppAPI();
         if (appAPI != null && appAPI.isResourceAccessDiscoveryEnabled()) {
            this.trackAPIResourceAccess(appAPI);
         }
      }
   }

   protected abstract void trackAPIResourceAccess(WAFAppAPI var1) throws ResourceAccessException;

   private void validateResourceAccess() throws ResourceAccessException {
      this.checkAttackProtectionBeforeAccess();
      this.validateCustomProtection();
   }

   protected void validateCustomProtection() throws ResourceAccessException {
      TypeDefinition typeDef = this.getResourceAsTypeDef();
      Collection<WAFProtectionPolicy> policies = this.agentProxy.getWAFApp().getEgressPolicies();
      if (policies != null) {
         this.validatePolicy(policies, typeDef);
      }
   }

   protected void validatePolicy(Collection<WAFProtectionPolicy> policies, TypeDefinition typeDef) throws ResourceAccessException {
      for (WAFProtectionPolicy policy : policies) {
         RuleSet ruleSet = policy.getRuleSet();
         if (ruleSet != null) {
            try {
               Validator validator = WAFAgentRuleEngineManager.getInstance().getValidatorInstance(ruleSet, typeDef);
               validator.validate();
            } catch (ParseException var7) {
               throw new ResourceAccessException(ResourceAccessErrorCode.RESOURCE_PARSING_FAILED, var7);
            } catch (ValidationException | RuleException var8) {
               throw new ResourceAccessException(ResourceAccessErrorCode.RESOURCE_ACCESS_VALIDATION_FAILED, var8);
            }
         }
      }
   }

   protected abstract TypeDefinition getResourceAsTypeDef();

   private void checkAttackProtectionBeforeAccess() throws ResourceAccessException {
      if (this.attackProtector != null) {
         try {
            this.attackProtector.protectBefore();
         } catch (AttackProtectionException var2) {
            throw new ResourceAccessException(CallErrorCode.ATTACK_PROTECTION, var2);
         }
      }
   }

   @Override
   public void after() throws ResourceAccessException {
      this.checkAttackProtectionAfterAccess();
   }

   private void checkAttackProtectionAfterAccess() throws ResourceAccessException {
      if (this.attackProtector != null) {
         this.attackProtector.protectAfter(null);
      }
   }

   @Override
   public void error(E error) throws ResourceAccessException {
      this.checkAttackProtectionOnError(error);
   }

   private void checkAttackProtectionOnError(E error) throws ResourceAccessException {
      if (this.attackProtector != null) {
         this.attackProtector.protectAfter(error);
      }
   }
}
