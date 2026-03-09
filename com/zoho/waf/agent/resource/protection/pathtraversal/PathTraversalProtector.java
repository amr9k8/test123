package com.zoho.waf.agent.resource.protection.pathtraversal;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.resource.protection.ResourceAccessProtector;
import com.zoho.waf.agent.resource.protection.ResourceAttackProtection;
import com.zoho.waf.core.attack.Attack;
import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.core.attack.protection.AttackProtector;
import com.zoho.waf.core.attack.protection.error.AttackProtectionErrorCode;
import com.zoho.waf.core.attack.protection.error.AttackProtectionException;
import com.zoho.waf.core.event.WAFOrgEvent;
import com.zoho.waf.core.event.resource.FileResourceAccessEvent;
import com.zoho.waf.core.event.resource.ResourceAccessEvent;
import java.util.Collection;

public class PathTraversalProtector extends ResourceAccessProtector<String, String> {
   public PathTraversalProtector(WAFAgentProxy agentProxy, ResourceAttackProtection ssfAttackProtection, String path) throws AttackProtectionException {
      super(agentProxy, ssfAttackProtection, path);
   }

   @Override
   protected AttackMeta getAttackMeta() {
      return AttackMeta.PATH_TRAVERSAL;
   }

   @Override
   protected AttackProtectionErrorCode getAttackBlockErrorCode() {
      return AttackProtectionErrorCode.PATH_TRAVERSAL_ATTACK_BLOCKED;
   }

   protected AttackProtector<String, ResourceAccessEvent>.PayloadPresentStrategy<String> getPayloadPresentBasedAttackFinderStategry(String path) {
      return new AttackProtector<String, ResourceAccessEvent>.PayloadPresentStrategy<String>(this.getDetectedAttacksAtSource(), path) {
         protected boolean resourceCarriesPayload(String path, String payload) {
            return path.contains(payload);
         }

         // $VF: synthetic method
         // $VF: bridge method
         @Override
         protected boolean resourceCarriesPayload(Object var1, String var2) {
            return this.resourceCarriesPayload((String)var1, var2);
         }
      };
   }

   protected AttackProtector<String, ResourceAccessEvent>.AttackTaintStrategy<String> getTaintBasedAttackFinderStrategy(String path) {
      return new AttackProtector<String, ResourceAccessEvent>.AttackTaintStrategy<String>(path) {
         protected Collection<Attack> getAttackTaintsFromResource(String path) {
            return PathTraversalProtector.this.getAttackTaintsFromObject(path);
         }

         // $VF: synthetic method
         // $VF: bridge method
         @Override
         protected Collection getAttackTaintsFromResource(Object var1) {
            return this.getAttackTaintsFromResource((String)var1);
         }
      };
   }

   protected FileResourceAccessEvent newAttackEventOnBeforeExecution(Attack attack, String path) {
      return new FileResourceAccessEvent("Path Traversal Attack", attack, path, (ResourceAccessEvent.RESOURCE_ACCESS_STATUS)null);
   }

   protected FileResourceAccessEvent newAttackAttemptEventOnAfterExecution(Attack attack, String path) {
      return new FileResourceAccessEvent("Path Traversal Attempt", attack, path, ResourceAccessEvent.RESOURCE_ACCESS_STATUS.SUCCESS);
   }

   protected FileResourceAccessEvent newAttackAttemptEventOnAfterExecution(Attack attack, String path, String errorMessage) {
      return new FileResourceAccessEvent("Path Traversal Attempt", attack, path, errorMessage);
   }

   protected FileResourceAccessEvent newAttackEventOnAfterExecution(Attack attack, String path) {
      return new FileResourceAccessEvent("Path Traversal Attack", attack, path, ResourceAccessEvent.RESOURCE_ACCESS_STATUS.SUCCESS);
   }

   protected FileResourceAccessEvent newAttackEventOnAfterExecution(Attack attack, String path, String errorMessage) {
      return new FileResourceAccessEvent("Path Traversal Attack", attack, path, errorMessage);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected WAFOrgEvent newAttackEventOnAfterExecution(Attack var1, Object var2, Object var3) {
      return this.newAttackEventOnAfterExecution(var1, (String)var2, (String)var3);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected WAFOrgEvent newAttackEventOnAfterExecution(Attack var1, Object var2) {
      return this.newAttackEventOnAfterExecution(var1, (String)var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected WAFOrgEvent newAttackAttemptEventOnAfterExecution(Attack var1, Object var2, Object var3) {
      return this.newAttackAttemptEventOnAfterExecution(var1, (String)var2, (String)var3);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected WAFOrgEvent newAttackAttemptEventOnAfterExecution(Attack var1, Object var2) {
      return this.newAttackAttemptEventOnAfterExecution(var1, (String)var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected WAFOrgEvent newAttackEventOnBeforeExecution(Attack var1, Object var2) {
      return this.newAttackEventOnBeforeExecution(var1, (String)var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected AttackProtector.AttackTaintStrategy getTaintBasedAttackFinderStrategy(Object var1) {
      return this.getTaintBasedAttackFinderStrategy((String)var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected AttackProtector.PayloadPresentStrategy getPayloadPresentBasedAttackFinderStategry(Object var1) {
      return this.getPayloadPresentBasedAttackFinderStategry((String)var1);
   }
}
