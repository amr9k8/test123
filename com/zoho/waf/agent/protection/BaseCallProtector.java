package com.zoho.waf.agent.protection;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.core.attack.Attack;
import com.zoho.waf.core.attack.protection.AttackProtection;
import com.zoho.waf.core.attack.protection.AttackProtector;
import com.zoho.waf.core.attack.protection.CallProtector;
import com.zoho.waf.core.attack.protection.error.AttackProtectionException;
import com.zoho.waf.core.event.WAFOrgEvent;
import java.util.Collection;

public abstract class BaseCallProtector<E extends WAFOrgEvent> extends CallProtector<String, String, E> {
   public BaseCallProtector(WAFAgentProxy agentProxy, AttackProtection attackProtection, String data) throws AttackProtectionException {
      super(agentProxy.isAttackTaintEnabled() ? agentProxy.getAttackTaintTracker() : null, attackProtection, data);
   }

   protected final AttackProtector<String, E>.PayloadPresentStrategy<String> getPayloadPresentBasedAttackFinderStategry(String data) {
      return new AttackProtector<String, E>.PayloadPresentStrategy<String>(this.getDetectedAttacksAtSource(), data) {
         protected boolean resourceCarriesPayload(String data, String payload) {
            return data.contains(payload);
         }

         // $VF: synthetic method
         // $VF: bridge method
         @Override
         protected boolean resourceCarriesPayload(Object var1, String var2) {
            return this.resourceCarriesPayload((String)var1, var2);
         }
      };
   }

   protected final AttackProtector<String, E>.AttackTaintStrategy<String> getTaintBasedAttackFinderStrategy(String data) {
      return new AttackProtector<String, E>.AttackTaintStrategy<String>(data) {
         protected Collection<Attack> getAttackTaintsFromResource(String data) {
            return BaseCallProtector.this.getAttackTaintsFromObject(data);
         }

         // $VF: synthetic method
         // $VF: bridge method
         @Override
         protected Collection getAttackTaintsFromResource(Object var1) {
            return this.getAttackTaintsFromResource((String)var1);
         }
      };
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
