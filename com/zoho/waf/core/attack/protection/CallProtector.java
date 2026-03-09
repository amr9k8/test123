package com.zoho.waf.core.attack.protection;

import com.zoho.waf.core.attack.Attack;
import com.zoho.waf.core.attack.protection.error.AttackProtectionErrorCode;
import com.zoho.waf.core.attack.protection.error.AttackProtectionException;
import com.zoho.waf.core.attack.taint.AttackTaintTracker;
import com.zoho.waf.core.event.WAFOrgEvent;
import java.util.logging.Level;
import java.util.logging.Logger;

public abstract class CallProtector<D, CE, E extends WAFOrgEvent> extends AttackProtector<D, E> {
   private static final Logger LOGGER = Logger.getLogger(CallProtector.class.getName());
   protected final D data;

   public CallProtector(AttackTaintTracker attackTaintTracker, AttackProtection attackProtection, D data) throws AttackProtectionException {
      super(attackTaintTracker, attackProtection);
      this.data = data;
   }

   public final void protectBefore() throws AttackProtectionException {
      if (this.attackProtection.isBlockAttack() && this.attackProtection.isSinkInspectEnabled() && this.isAttackDetectedAtSource()) {
         AttackProtector<D, E>.AttackFinderStrategy attackFinder = this.getAttackFinder(this.data);
         if (attackFinder.hasNext()) {
            Attack attack = attackFinder.next();
            E event = this.newAttackEventOnBeforeExecution(attack, this.data);
            event.setSeverity(WAFOrgEvent.SEVERITY_TYPE.HIGH);
            this.pushBlockedEvent(event, attack);
            AttackProtectionErrorCode blockErrorCode = this.getAttackBlockErrorCode();
            LOGGER.log(Level.SEVERE, "{0} Attack Blocked. Attack: {1}", new Object[]{this.getAttackMeta().name(), attack.toString()});
            throw new AttackProtectionException(blockErrorCode);
         }
      }
   }

   public final void protectAfter(CE error) {
      if (this.isSuspiciousError(error)) {
         if (this.isAttackDetectedAtSource()) {
            if (this.attackProtection.isSinkInspectEnabled()) {
               AttackProtector<D, E>.AttackFinderStrategy attackFinder = this.getAttackFinder(this.data);

               while (attackFinder.hasNext()) {
                  Attack attack = attackFinder.next();
                  E event = this.newAttackEventOnAfterExecution(attack, this.data, error);
                  event.setSeverity(WAFOrgEvent.SEVERITY_TYPE.HIGH);
                  this.pushSuspectedEvent(event, attack);
               }
            } else {
               for (Attack attack : this.getDetectedAttacksAtSource()) {
                  E event = this.newAttackAttemptEventOnAfterExecution(attack, this.data, error);
                  event.setSeverity(WAFOrgEvent.SEVERITY_TYPE.MEDIUM);
                  this.pushSuspectedEvent(event, attack);
               }
            }
         } else {
            E event = this.newAttackAttemptEventOnAfterExecution(null, this.data, error);
            event.setSeverity(WAFOrgEvent.SEVERITY_TYPE.LOW);
            this.pushSuspectedEvent(event);
         }
      } else if (this.isAttackDetectedAtSource()) {
         if (this.attackProtection.isSinkInspectEnabled()) {
            AttackProtector<D, E>.AttackFinderStrategy attackFinder = this.getAttackFinder(this.data);

            while (attackFinder.hasNext()) {
               Attack attack = attackFinder.next();
               E event = this.newAttackEventOnAfterExecution(attack, this.data);
               event.setSeverity(WAFOrgEvent.SEVERITY_TYPE.CRITICAL);
               this.pushSuspectedEvent(event, attack);
            }
         } else {
            for (Attack attack : this.getDetectedAttacksAtSource()) {
               E event = this.newAttackAttemptEventOnAfterExecution(attack, this.data);
               event.setSeverity(WAFOrgEvent.SEVERITY_TYPE.LOW);
               this.pushSuspectedEvent(event, attack);
            }
         }
      }
   }

   protected boolean isSuspiciousError(CE error) {
      return error != null;
   }

   protected abstract E newAttackEventOnBeforeExecution(Attack var1, D var2);

   protected abstract E newAttackAttemptEventOnAfterExecution(Attack var1, D var2);

   protected abstract E newAttackAttemptEventOnAfterExecution(Attack var1, D var2, CE var3);

   protected abstract E newAttackEventOnAfterExecution(Attack var1, D var2);

   protected abstract E newAttackEventOnAfterExecution(Attack var1, D var2, CE var3);
}
