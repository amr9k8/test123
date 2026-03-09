package com.zoho.waf.lib.httpapiaccess;

import com.zoho.waf.agent.AppProtection;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.agent.protection.XSSProtector;
import com.zoho.waf.api.protection.attack.HttpAPIAttackProtection;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.attack.protection.error.AttackProtectionErrorCode;
import com.zoho.waf.core.attack.protection.error.AttackProtectionException;
import java.io.PrintWriter;

public class HttpAPIResponsePrintWriterWrapper extends PrintWriter {
   private HttpAPIDefinition inputHttpAPI;
   private XSSProtector reflectedXSSProtector;

   public HttpAPIResponsePrintWriterWrapper(HttpAPIDefinition inputHttpAPI, PrintWriter out) throws AttackProtectionException {
      super(out);
      this.inputHttpAPI = inputHttpAPI;
      this.reflectedXSSProtector = this.newReflectedXSSProtector();
   }

   protected XSSProtector newReflectedXSSProtector() throws AttackProtectionException {
      if (!WAFAgentProxy.isInstanceInitialised()) {
         return null;
      } else {
         WAFAgentProxy agentProxy;
         try {
            agentProxy = WAFAgentProxy.getInstance();
         } catch (WAFAgentException var5) {
            throw new AttackProtectionException(AttackProtectionErrorCode.ATTACK_PROTECTION_FAILED, var5);
         }

         WAFApp app = agentProxy.getWAFApp();
         if (app.getAppProtection() != null) {
            AppProtection appProtection = app.getAppProtection();
            HttpAPIAttackProtection reflectedXSSProtectionRule = appProtection.getXSSProtection();
            if (reflectedXSSProtectionRule != null && reflectedXSSProtectionRule.isEnabled()) {
               return new XSSProtector(agentProxy, reflectedXSSProtectionRule.getAttackProtection());
            }
         }

         return null;
      }
   }

   @Override
   public void write(String s) {
      if (this.reflectedXSSProtector != null) {
         try {
            this.reflectedXSSProtector.protect(this.inputHttpAPI, s);
         } catch (AttackProtectionException var3) {
            throw new RuntimeException(var3.getMessage());
         }
      }

      super.write(s);
   }

   @Override
   public void print(String s) {
      if (this.reflectedXSSProtector != null) {
         try {
            this.reflectedXSSProtector.protect(this.inputHttpAPI, s);
         } catch (AttackProtectionException var3) {
            throw new RuntimeException(var3.getMessage());
         }
      }

      super.print(s);
   }
}
