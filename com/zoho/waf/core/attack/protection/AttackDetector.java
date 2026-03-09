package com.zoho.waf.core.attack.protection;

import com.zoho.waf.agent.WAFAPITransaction;
import com.zoho.waf.api.protection.attack.HttpAPIAttack;
import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.core.attack.taint.AttackTaintTracker;
import com.zoho.waf.core.event.WAFOrgEvent;
import com.zoho.waf.util.error.GeneralException;

public abstract class AttackDetector<E extends WAFOrgEvent> extends AttackShield<E> {
   protected final AttackDetection attackDetection;

   public AttackDetector(AttackTaintTracker attackTaintTracker, AttackDetection attackDetection) {
      super(attackTaintTracker);
      this.attackDetection = attackDetection;
   }

   @Override
   protected final AttackMeta getAttackMeta() {
      return this.attackDetection.getAttackMeta();
   }

   protected abstract void detect() throws GeneralException;

   protected void attackDetected(HttpAPIAttack httpAPIAttack) {
      E e = this.newEvent();
      this.pushSuspectedEvent(e, httpAPIAttack);
      WAFAPITransaction apiTransaction = WAFAPITransaction.getInstance();
      apiTransaction.trackSuspectedAttack(httpAPIAttack);
      if (this.isAttackTaintEnabled()) {
         this.attackTaintTracker.tractAttack(httpAPIAttack);
      }
   }

   protected abstract E newEvent();
}
