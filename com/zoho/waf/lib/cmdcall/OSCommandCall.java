package com.zoho.waf.lib.cmdcall;

import com.zoho.waf.agent.AppProtection;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.agent.protection.OSCommandInjectionProtector;
import com.zoho.waf.api.protection.attack.HttpAPIAttackProtection;
import com.zoho.waf.core.attack.protection.error.AttackProtectionException;
import com.zoho.waf.lib.Call;
import com.zoho.waf.lib.error.CallErrorCode;
import com.zoho.waf.lib.error.CallException;

public class OSCommandCall implements Call<String, CallException> {
   private WAFAgentProxy agentProxy;
   private final String command;
   private OSCommandInjectionProtector commandInjectionProtector;

   public OSCommandCall(String command) throws CallException {
      try {
         this.agentProxy = WAFAgentProxy.getInstance();
      } catch (WAFAgentException var3) {
         throw new CallException(CallErrorCode.AGENT_NOT_INITIALIZED, var3);
      }

      this.command = command;
      this.commandInjectionProtector = this.newCommandInjectionProtector();
   }

   @Override
   public void before() throws CallException {
      this.checkAttackProtectionBeforeCall();
   }

   private void checkAttackProtectionBeforeCall() throws CallException {
      if (this.commandInjectionProtector != null) {
         try {
            this.commandInjectionProtector.protectBefore();
         } catch (AttackProtectionException var2) {
            throw new CallException(CallErrorCode.ATTACK_PROTECTION, var2);
         }
      }
   }

   @Override
   public void after() {
      this.checkAttackProtectionAfterCall();
   }

   private void checkAttackProtectionAfterCall() {
      if (this.commandInjectionProtector != null) {
         this.commandInjectionProtector.protectAfter(null);
      }
   }

   public void error(String error) {
      this.checkAttackProtectionOnError(error);
   }

   private void checkAttackProtectionOnError(String error) {
      if (this.commandInjectionProtector != null) {
         this.commandInjectionProtector.protectAfter(error);
      }
   }

   protected OSCommandInjectionProtector newCommandInjectionProtector() throws CallException {
      WAFApp app = this.agentProxy.getWAFApp();
      if (app.getAppProtection() != null) {
         AppProtection appProtection = app.getAppProtection();
         HttpAPIAttackProtection commandInjectionProtectionRule = appProtection.getOsCommandInjectionProtection();
         if (commandInjectionProtectionRule != null && commandInjectionProtectionRule.isEnabled()) {
            try {
               return new OSCommandInjectionProtector(this.agentProxy, commandInjectionProtectionRule.getAttackProtection(), this.command);
            } catch (AttackProtectionException var5) {
               throw new CallException(CallErrorCode.ATTACK_PROTECTION_INITIALIZATION_FAILED, var5);
            }
         }
      }

      return null;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public void error(Object var1) throws CallException {
      this.error((String)var1);
   }
}
