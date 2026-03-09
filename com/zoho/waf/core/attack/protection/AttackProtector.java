package com.zoho.waf.core.attack.protection;

import com.zoho.waf.agent.WAFAPITransaction;
import com.zoho.waf.core.attack.Attack;
import com.zoho.waf.core.attack.protection.error.AttackProtectionErrorCode;
import com.zoho.waf.core.attack.protection.error.AttackProtectionException;
import com.zoho.waf.core.attack.taint.AttackTaint;
import com.zoho.waf.core.attack.taint.AttackTaintTracker;
import com.zoho.waf.core.event.WAFOrgEvent;
import com.zoho.waf.util.WAFCommonUtil;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public abstract class AttackProtector<D, E extends WAFOrgEvent> extends AttackShield<E> {
   private static final Logger LOGGER = Logger.getLogger(AttackProtector.class.getName());
   protected final AttackProtection attackProtection;

   public AttackProtector(AttackProtection attackProtection) throws AttackProtectionException {
      this(null, attackProtection);
   }

   public AttackProtector(AttackTaintTracker attackTaintTracker, AttackProtection attackProtection) throws AttackProtectionException {
      super(attackTaintTracker);
      this.attackProtection = attackProtection;
      if (this.getAttackMeta() != attackProtection.getAttackMeta()) {
         LOGGER.log(
            Level.SEVERE, "Invalid Attack Protection Type: \"{0}\". It should be \"{1}\"", new Object[]{this.getAttackMeta(), attackProtection.getAttackMeta()}
         );
         throw new AttackProtectionException(AttackProtectionErrorCode.INVALID_ATTACK_PROTECTION_TYPE);
      }
   }

   protected boolean isAttackDetectedAtSource() {
      return WAFCommonUtil.isValid(this.getDetectedAttacksAtSource());
   }

   protected Collection<Attack> getDetectedAttacksAtSource() {
      WAFAPITransaction apiTransaction = WAFAPITransaction.getInstance();
      return apiTransaction != null ? apiTransaction.getTrackedAttacks(this.getAttackMeta()) : null;
   }

   protected abstract AttackProtectionErrorCode getAttackBlockErrorCode();

   protected AttackProtector<D, E>.AttackFinderStrategy getAttackFinder(D data) {
      return (AttackProtector<D, E>.AttackFinderStrategy)(this.isAttackTaintEnabled()
         ? this.getTaintBasedAttackFinderStrategy(data)
         : this.getPayloadPresentBasedAttackFinderStategry(data));
   }

   protected AttackProtector<D, E>.PayloadPresentStrategy<D> getPayloadPresentBasedAttackFinderStategry(D data) {
      return null;
   }

   protected AttackProtector<D, E>.AttackTaintStrategy<D> getTaintBasedAttackFinderStrategy(D data) {
      return null;
   }

   protected Collection<Attack> getAttackTaintsFromObject(Object obj) {
      Collection<AttackTaint> attackTaints = this.attackTaintTracker.getTrackedAttackTaints(obj);
      return WAFCommonUtil.isValid(attackTaints) ? attackTaints.stream().map(AttackTaint::getAttack).collect(Collectors.toList()) : null;
   }

   protected abstract class AttackFinderStrategy implements Iterator<Attack> {
      private Attack attack;

      @Override
      public final boolean hasNext() {
         this.attack = this.findAttack();
         return this.attack != null;
      }

      public final Attack next() {
         return this.attack;
      }

      protected abstract Attack findAttack();

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public Object next() {
         return this.next();
      }
   }

   protected abstract class AttackTaintStrategy<D> extends AttackProtector<D, E>.AttackFinderStrategy {
      private Iterator<Attack> carriedAttacksIterator;
      private D data;

      public AttackTaintStrategy(D data) {
         this.data = data;
      }

      @Override
      public Attack findAttack() {
         if (this.carriedAttacksIterator == null) {
            Collection<Attack> carriedAttacks = this.getAttackTaintsFromResource(this.data);
            if (carriedAttacks != null) {
               this.carriedAttacksIterator = carriedAttacks.iterator();
            } else {
               this.carriedAttacksIterator = Collections.emptyIterator();
            }
         }

         return this.carriedAttacksIterator.hasNext() ? this.carriedAttacksIterator.next() : null;
      }

      protected abstract Collection<Attack> getAttackTaintsFromResource(D var1);
   }

   protected abstract class PayloadPresentStrategy<D> extends AttackProtector<D, E>.AttackFinderStrategy {
      private final Iterator<Attack> detectedAttacksAtSource;
      private D data;

      public PayloadPresentStrategy(Collection<Attack> detectedAttacksAtSource, D data) {
         this.detectedAttacksAtSource = detectedAttacksAtSource.iterator();
         this.data = data;
      }

      @Override
      protected final Attack findAttack() {
         if (this.detectedAttacksAtSource.hasNext()) {
            Attack attack = this.detectedAttacksAtSource.next();
            if (this.resourceCarriesPayload(this.data, attack.getPayload())) {
               return attack;
            }
         }

         return null;
      }

      protected abstract boolean resourceCarriesPayload(D var1, String var2);
   }
}
