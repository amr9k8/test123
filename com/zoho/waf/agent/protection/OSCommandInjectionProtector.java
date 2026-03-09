package com.zoho.waf.agent.protection;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.core.attack.Attack;
import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.core.attack.protection.AttackProtection;
import com.zoho.waf.core.attack.protection.error.AttackProtectionErrorCode;
import com.zoho.waf.core.attack.protection.error.AttackProtectionException;
import com.zoho.waf.core.event.CallEvent;
import com.zoho.waf.core.event.OSCommandExecutionEvent;
import com.zoho.waf.core.event.WAFOrgEvent;

public class OSCommandInjectionProtector extends BaseCallProtector<OSCommandExecutionEvent> {
   public OSCommandInjectionProtector(WAFAgentProxy agentProxy, AttackProtection attackProtection, String command) throws AttackProtectionException {
      super(agentProxy, attackProtection, command);
   }

   @Override
   protected AttackMeta getAttackMeta() {
      return AttackMeta.OS_COMMAND_INJECTION;
   }

   @Override
   protected AttackProtectionErrorCode getAttackBlockErrorCode() {
      return AttackProtectionErrorCode.OS_COMMAND_INJECTION_ATTACK_BLOCKED;
   }

   protected OSCommandExecutionEvent newAttackEventOnBeforeExecution(Attack attack, String command) {
      return new OSCommandExecutionEvent("OS Command Injection Attack", attack, command, (CallEvent.CALL_STATUS)null);
   }

   protected OSCommandExecutionEvent newAttackAttemptEventOnAfterExecution(Attack attack, String command) {
      return new OSCommandExecutionEvent("OS Command Injection Attempt", attack, command, CallEvent.CALL_STATUS.SUCCESS);
   }

   protected OSCommandExecutionEvent newAttackAttemptEventOnAfterExecution(Attack attack, String command, String error) {
      return new OSCommandExecutionEvent("OS Command Injection Attempt", attack, command, error);
   }

   protected OSCommandExecutionEvent newAttackEventOnAfterExecution(Attack attack, String command) {
      return new OSCommandExecutionEvent("OS Command Injection Attack", attack, command, CallEvent.CALL_STATUS.SUCCESS);
   }

   protected OSCommandExecutionEvent newAttackEventOnAfterExecution(Attack attack, String command, String error) {
      return new OSCommandExecutionEvent("OS Command Injection Attack", attack, command, error);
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
}
