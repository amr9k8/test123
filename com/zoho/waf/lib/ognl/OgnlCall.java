package com.zoho.waf.lib.ognl;

import com.zoho.waf.agent.AppProtection;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.agent.protection.CodeInjectionProtector;
import com.zoho.waf.api.protection.attack.HttpAPIAttackProtection;
import com.zoho.waf.core.attack.protection.error.AttackProtectionException;
import com.zoho.waf.lib.Call;
import com.zoho.waf.lib.error.CallErrorCode;
import com.zoho.waf.lib.error.CallException;

public class OgnlCall implements Call<String, CallException> {
   private WAFAgentProxy agentProxy;
   private final String data;
   private CodeInjectionProtector ognlInjectionProtector;

   public OgnlCall(String data) throws CallException {
      try {
         this.agentProxy = WAFAgentProxy.getInstance();
      } catch (WAFAgentException var3) {
         throw new CallException(CallErrorCode.AGENT_NOT_INITIALIZED, var3);
      }

      this.data = data;
      this.ognlInjectionProtector = this.newOgnlInjectionProtector();
   }

   @Override
   public void before() throws CallException {
      this.checkAttackProtectionBeforeCall();
   }

   private void checkAttackProtectionBeforeCall() throws CallException {
      if (this.ognlInjectionProtector != null) {
         try {
            this.ognlInjectionProtector.protectBefore();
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
      if (this.ognlInjectionProtector != null) {
         this.ognlInjectionProtector.protectAfter(null);
      }
   }

   public void error(String error) {
      this.checkAttackProtectionOnError(error);
   }

   private void checkAttackProtectionOnError(String error) {
      if (this.ognlInjectionProtector != null) {
         this.ognlInjectionProtector.protectAfter(error);
      }
   }

   protected CodeInjectionProtector newOgnlInjectionProtector() throws CallException {
      WAFApp app = this.agentProxy.getWAFApp();
      if (app.getAppProtection() != null) {
         AppProtection appProtection = app.getAppProtection();
         HttpAPIAttackProtection codeInjectionProtection = appProtection.getCodeInjectionProtection();
         if (codeInjectionProtection != null && codeInjectionProtection.isEnabled()) {
            try {
               return new CodeInjectionProtector(this.agentProxy, codeInjectionProtection.getAttackProtection(), this.data);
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
