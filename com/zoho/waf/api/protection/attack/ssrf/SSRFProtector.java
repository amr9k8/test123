package com.zoho.waf.api.protection.attack.ssrf;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.resource.protection.ResourceAccessProtector;
import com.zoho.waf.agent.resource.protection.ResourceAttackProtection;
import com.zoho.waf.core.attack.Attack;
import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.core.attack.protection.AttackProtector;
import com.zoho.waf.core.attack.protection.error.AttackProtectionErrorCode;
import com.zoho.waf.core.attack.protection.error.AttackProtectionException;
import com.zoho.waf.core.event.WAFOrgEvent;
import com.zoho.waf.core.event.resource.APIResourceAccessEvent;
import com.zoho.waf.core.event.resource.ResourceAccessEvent;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import java.util.Collection;

public class SSRFProtector extends ResourceAccessProtector<HttpRequestDefinition, String> {
   public SSRFProtector(WAFAgentProxy agentProxy, ResourceAttackProtection ssfAttackProtection, HttpRequestDefinition apiResource) throws AttackProtectionException {
      super(agentProxy, ssfAttackProtection, apiResource);
   }

   @Override
   protected AttackMeta getAttackMeta() {
      return AttackMeta.SERVER_SIDE_REQUEST_FORGERY;
   }

   @Override
   protected AttackProtectionErrorCode getAttackBlockErrorCode() {
      return AttackProtectionErrorCode.SSRF_ATTACK_BLOCKED;
   }

   protected AttackProtector<HttpRequestDefinition, ResourceAccessEvent>.PayloadPresentStrategy<HttpRequestDefinition> getPayloadPresentBasedAttackFinderStategry(
      HttpRequestDefinition apiResource
   ) {
      return new AttackProtector<HttpRequestDefinition, ResourceAccessEvent>.PayloadPresentStrategy<HttpRequestDefinition>(
         this.getDetectedAttacksAtSource(), apiResource
      ) {
         protected boolean resourceCarriesPayload(HttpRequestDefinition apiResource, String payload) {
            String url = apiResource.getURL();
            return url.contains(payload);
         }

         // $VF: synthetic method
         // $VF: bridge method
         @Override
         protected boolean resourceCarriesPayload(Object var1, String var2) {
            return this.resourceCarriesPayload((HttpRequestDefinition)var1, var2);
         }
      };
   }

   protected AttackProtector<HttpRequestDefinition, ResourceAccessEvent>.AttackTaintStrategy<HttpRequestDefinition> getTaintBasedAttackFinderStrategy(
      HttpRequestDefinition apiResource
   ) {
      return new AttackProtector<HttpRequestDefinition, ResourceAccessEvent>.AttackTaintStrategy<HttpRequestDefinition>(apiResource) {
         protected Collection<Attack> getAttackTaintsFromResource(HttpRequestDefinition apiResource) {
            String url = apiResource.getURL();
            return SSRFProtector.this.getAttackTaintsFromObject(url);
         }

         // $VF: synthetic method
         // $VF: bridge method
         @Override
         protected Collection getAttackTaintsFromResource(Object var1) {
            return this.getAttackTaintsFromResource((HttpRequestDefinition)var1);
         }
      };
   }

   protected APIResourceAccessEvent newAttackEventOnBeforeExecution(Attack attack, HttpRequestDefinition apiResource) {
      return new APIResourceAccessEvent("SSRF Attack", attack, apiResource, (ResourceAccessEvent.RESOURCE_ACCESS_STATUS)null);
   }

   protected APIResourceAccessEvent newAttackAttemptEventOnAfterExecution(Attack attack, HttpRequestDefinition apiResource) {
      return new APIResourceAccessEvent("SSRF Attempt", attack, apiResource, ResourceAccessEvent.RESOURCE_ACCESS_STATUS.SUCCESS);
   }

   protected APIResourceAccessEvent newAttackAttemptEventOnAfterExecution(Attack attack, HttpRequestDefinition apiResource, String errorMessage) {
      return new APIResourceAccessEvent("SSRF Attempt", attack, apiResource, errorMessage);
   }

   protected APIResourceAccessEvent newAttackEventOnAfterExecution(Attack attack, HttpRequestDefinition apiResource) {
      return new APIResourceAccessEvent("SSRF Attack", attack, apiResource, ResourceAccessEvent.RESOURCE_ACCESS_STATUS.SUCCESS);
   }

   protected APIResourceAccessEvent newAttackEventOnAfterExecution(Attack attack, HttpRequestDefinition apiResource, String errorMessage) {
      return new APIResourceAccessEvent("SSRF Attack", attack, apiResource, errorMessage);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected WAFOrgEvent newAttackEventOnAfterExecution(Attack var1, Object var2, Object var3) {
      return this.newAttackEventOnAfterExecution(var1, (HttpRequestDefinition)var2, (String)var3);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected WAFOrgEvent newAttackEventOnAfterExecution(Attack var1, Object var2) {
      return this.newAttackEventOnAfterExecution(var1, (HttpRequestDefinition)var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected WAFOrgEvent newAttackAttemptEventOnAfterExecution(Attack var1, Object var2, Object var3) {
      return this.newAttackAttemptEventOnAfterExecution(var1, (HttpRequestDefinition)var2, (String)var3);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected WAFOrgEvent newAttackAttemptEventOnAfterExecution(Attack var1, Object var2) {
      return this.newAttackAttemptEventOnAfterExecution(var1, (HttpRequestDefinition)var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected WAFOrgEvent newAttackEventOnBeforeExecution(Attack var1, Object var2) {
      return this.newAttackEventOnBeforeExecution(var1, (HttpRequestDefinition)var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected AttackProtector.AttackTaintStrategy getTaintBasedAttackFinderStrategy(Object var1) {
      return this.getTaintBasedAttackFinderStrategy((HttpRequestDefinition)var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected AttackProtector.PayloadPresentStrategy getPayloadPresentBasedAttackFinderStategry(Object var1) {
      return this.getPayloadPresentBasedAttackFinderStategry((HttpRequestDefinition)var1);
   }
}
