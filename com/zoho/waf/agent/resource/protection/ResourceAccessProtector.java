package com.zoho.waf.agent.resource.protection;

import com.zoho.waf.agent.WAFAPITransaction;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.api.http.WAFAppHttpAPI;
import com.zoho.waf.core.attack.Attack;
import com.zoho.waf.core.attack.protection.CallProtector;
import com.zoho.waf.core.attack.protection.error.AttackProtectionException;
import com.zoho.waf.core.event.WAFOrgEvent;
import com.zoho.waf.core.event.resource.ResourceAccessEvent;

public abstract class ResourceAccessProtector<R, E> extends CallProtector<R, E, ResourceAccessEvent> {
   public ResourceAccessProtector(WAFAgentProxy agentProxy, ResourceAttackProtection attackProtection, R resource) throws AttackProtectionException {
      super(agentProxy.isAttackTaintEnabled() ? agentProxy.getAttackTaintTracker() : null, attackProtection, resource);
   }

   protected void fillEvent(ResourceAccessEvent event, Attack attack, boolean isAttackBlocked) {
      event.setHttpAPI((WAFAppHttpAPI)WAFAPITransaction.getInstance().getCurrentAppAPI());
      super.fillEvent(event, attack, isAttackBlocked);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected void fillEvent(WAFOrgEvent var1, Attack var2, boolean var3) {
      this.fillEvent((ResourceAccessEvent)var1, var2, var3);
   }
}
