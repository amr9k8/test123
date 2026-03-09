package com.zoho.waf.agent.protection;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.core.attack.Attack;
import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.core.attack.protection.AttackProtection;
import com.zoho.waf.core.attack.protection.error.AttackProtectionErrorCode;
import com.zoho.waf.core.attack.protection.error.AttackProtectionException;
import com.zoho.waf.core.event.CallEvent;
import com.zoho.waf.core.event.CodeExecutionEvent;
import com.zoho.waf.core.event.WAFOrgEvent;

public class CodeInjectionProtector extends BaseCallProtector<CodeExecutionEvent> {
   public CodeInjectionProtector(WAFAgentProxy agentProxy, AttackProtection attackProtection, String code) throws AttackProtectionException {
      super(agentProxy, attackProtection, code);
   }

   @Override
   protected AttackMeta getAttackMeta() {
      return AttackMeta.CODE_INJECTION;
   }

   @Override
   protected AttackProtectionErrorCode getAttackBlockErrorCode() {
      return AttackProtectionErrorCode.CODE_INJECTION_ATTACK_BLOCKED;
   }

   protected CodeExecutionEvent newAttackEventOnBeforeExecution(Attack attack, String code) {
      return new CodeExecutionEvent("Code Injection Attack", attack, code, (CallEvent.CALL_STATUS)null);
   }

   protected CodeExecutionEvent newAttackAttemptEventOnAfterExecution(Attack attack, String code) {
      return new CodeExecutionEvent("Code Injection Attempt", attack, code, CallEvent.CALL_STATUS.SUCCESS);
   }

   protected CodeExecutionEvent newAttackAttemptEventOnAfterExecution(Attack attack, String code, String error) {
      return new CodeExecutionEvent("Code Injection Attempt", attack, code, error);
   }

   protected CodeExecutionEvent newAttackEventOnAfterExecution(Attack attack, String code) {
      return new CodeExecutionEvent("Code Injection Attack", attack, code, CallEvent.CALL_STATUS.SUCCESS);
   }

   protected CodeExecutionEvent newAttackEventOnAfterExecution(Attack attack, String code, String error) {
      return new CodeExecutionEvent("Code Injection Attack", attack, code, error);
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
