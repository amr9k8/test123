package com.zoho.waf.agent.protection;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.attack.Attack;
import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.core.attack.protection.AttackProtection;
import com.zoho.waf.core.attack.protection.AttackProtector;
import com.zoho.waf.core.attack.protection.error.AttackProtectionErrorCode;
import com.zoho.waf.core.attack.protection.error.AttackProtectionException;
import com.zoho.waf.core.event.AppAPIAccessEvent;
import com.zoho.waf.core.event.WAFOrgEvent;
import com.zoho.waf.core.type.def.HttpResponseDefinition;
import java.util.Collection;
import java.util.logging.Level;
import java.util.logging.Logger;

public class XSSProtector extends AttackProtector<String, AppAPIAccessEvent> {
   private static final Logger LOGGER = Logger.getLogger(XSSProtector.class.getName());

   public XSSProtector(WAFAgentProxy agentProxy, AttackProtection attackProtection) throws AttackProtectionException {
      super(agentProxy.isAttackTaintEnabled() ? agentProxy.getAttackTaintTracker() : null, attackProtection);
   }

   @Override
   protected AttackMeta getAttackMeta() {
      return AttackMeta.CROSS_SITE_SCRIPTING;
   }

   @Override
   protected AttackProtectionErrorCode getAttackBlockErrorCode() {
      return AttackProtectionErrorCode.XSS_ATTACK_BLOCKED;
   }

   public void protect(HttpAPIDefinition inputHttpAPI, String responseWriteContent) throws AttackProtectionException {
      if (this.isAttackDetectedAtSource() && this.attackProtection.isSinkInspectEnabled()) {
         if (this.isHtmlOrNoResponseContentType(inputHttpAPI)) {
            AttackProtector<String, AppAPIAccessEvent>.AttackFinderStrategy attackFinder = this.getAttackFinder(responseWriteContent);
            if (attackFinder.hasNext()) {
               if (this.attackProtection.isBlockAttack()) {
                  Attack attack = attackFinder.next();
                  AppAPIAccessEvent apiAccessEvent = new AppAPIAccessEvent("XSS Attack", inputHttpAPI, attack);
                  apiAccessEvent.setSeverity(WAFOrgEvent.SEVERITY_TYPE.HIGH);
                  this.pushBlockedEvent(apiAccessEvent, attack);
                  AttackProtectionErrorCode blockErrorCode = this.getAttackBlockErrorCode();
                  LOGGER.log(Level.SEVERE, "{0} Attack Blocked. Attack: {1}", new Object[]{this.getAttackMeta().name(), attack.toString()});
                  throw new AttackProtectionException(blockErrorCode);
               }

               do {
                  Attack attack = attackFinder.next();
                  AppAPIAccessEvent apiAccessEvent = new AppAPIAccessEvent("XSS Attack", inputHttpAPI, attack);
                  apiAccessEvent.setSeverity(WAFOrgEvent.SEVERITY_TYPE.CRITICAL);
                  this.pushSuspectedEvent(apiAccessEvent, attack);
               } while (attackFinder.hasNext());
            }
         } else {
            AttackProtector<String, AppAPIAccessEvent>.AttackFinderStrategy attackFinder = this.getAttackFinder(responseWriteContent);

            while (attackFinder.hasNext()) {
               Attack attack = attackFinder.next();
               AppAPIAccessEvent apiAccessEvent = new AppAPIAccessEvent("XSS Attempt", inputHttpAPI, attack);
               apiAccessEvent.setSeverity(WAFOrgEvent.SEVERITY_TYPE.MEDIUM);
               this.pushSuspectedEvent(apiAccessEvent, attack);
            }
         }
      }
   }

   private boolean isHtmlOrNoResponseContentType(HttpAPIDefinition inputHttpAPI) {
      HttpResponseDefinition response = inputHttpAPI.getResponse();
      String responseContentType = response.getContentType();
      return responseContentType == null || responseContentType.startsWith("text/html");
   }

   protected AttackProtector<String, AppAPIAccessEvent>.PayloadPresentStrategy<String> getPayloadPresentBasedAttackFinderStategry(String responseWriteContent) {
      return new AttackProtector<String, AppAPIAccessEvent>.PayloadPresentStrategy<String>(this.getDetectedAttacksAtSource(), responseWriteContent) {
         protected boolean resourceCarriesPayload(String responseWriteContent, String payload) {
            return responseWriteContent.contains(payload);
         }

         // $VF: synthetic method
         // $VF: bridge method
         @Override
         protected boolean resourceCarriesPayload(Object var1, String var2) {
            return this.resourceCarriesPayload((String)var1, var2);
         }
      };
   }

   protected AttackProtector<String, AppAPIAccessEvent>.AttackTaintStrategy<String> getTaintBasedAttackFinderStrategy(String responseWriteContent) {
      return new AttackProtector<String, AppAPIAccessEvent>.AttackTaintStrategy<String>(responseWriteContent) {
         protected Collection<Attack> getAttackTaintsFromResource(String responseWriteContent) {
            return XSSProtector.this.getAttackTaintsFromObject(responseWriteContent);
         }

         // $VF: synthetic method
         // $VF: bridge method
         @Override
         protected Collection getAttackTaintsFromResource(Object var1) {
            return this.getAttackTaintsFromResource((String)var1);
         }
      };
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected AttackProtector.AttackTaintStrategy getTaintBasedAttackFinderStrategy(Object var1) {
      return this.getTaintBasedAttackFinderStrategy((String)var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected AttackProtector.PayloadPresentStrategy getPayloadPresentBasedAttackFinderStategry(Object var1) {
      return this.getPayloadPresentBasedAttackFinderStategry((String)var1);
   }
}
