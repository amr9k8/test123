package com.zoho.waf.core.attack.protection;

import com.zoho.waf.agent.WAFAPITransaction;
import com.zoho.waf.core.attack.Attack;
import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.core.attack.taint.AttackTaintTracker;
import com.zoho.waf.core.event.WAFOrgEvent;

public abstract class AttackShield<E extends WAFOrgEvent> {
   protected final AttackTaintTracker attackTaintTracker;

   public AttackShield(AttackTaintTracker attackTaintTracker) {
      this.attackTaintTracker = attackTaintTracker;
   }

   public boolean isAttackTaintEnabled() {
      return this.attackTaintTracker != null;
   }

   protected abstract AttackMeta getAttackMeta();

   protected void pushBlockedEvent(E event, Attack attack) {
      this.fillEvent(event, attack, true);
      WAFAPITransaction.getInstance().trackBlockedEvent(event);
   }

   protected void pushSuspectedEvent(E event, Attack attack) {
      this.fillEvent(event, attack);
      this.pushSuspectedEvent(event);
   }

   protected void pushSuspectedEvent(E event) {
      WAFAPITransaction.getInstance().trackSuspectedEvent(event);
   }

   private void fillEvent(E event, Attack attack) {
      this.fillEvent(event, attack, false);
   }

   protected void fillEvent(E event, Attack attack, boolean isAttackBlocked) {
      this.fillAttackFields(event, attack, isAttackBlocked);
   }

   private void fillAttackFields(E event, Attack attack, boolean isAttackBlocked) {
      String payloadCarrier = attack.getPayloadCarrier();
      event.attack(this.getAttackMeta(), attack.getPayload(), payloadCarrier, isAttackBlocked);
   }
}
