package com.zoho.waf.lib.urlconnection;

import com.zoho.waf.agent.AppProtection;
import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.agent.resource.AppHttpAPIResource;
import com.zoho.waf.agent.resource.protection.ResourceAttackProtection;
import com.zoho.waf.api.WAFAppAPI;
import com.zoho.waf.api.protection.attack.HttpAPIAttackProtection;
import com.zoho.waf.api.protection.attack.ssrf.SSRFProtector;
import com.zoho.waf.api.resourceaccess.AppAPIResourceAccess;
import com.zoho.waf.core.attack.protection.error.AttackProtectionException;
import com.zoho.waf.core.rule.WAFProtectionPolicy;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.lib.ResourceAccess;
import com.zoho.waf.lib.error.CallErrorCode;
import com.zoho.waf.lib.error.ResourceAccessException;
import java.util.Collection;
import java.util.logging.Logger;

public class HttpAccess extends ResourceAccess<HttpRequestDefinition, String> {
   public static final Logger LOGGER = Logger.getLogger(HttpAccess.class.getName());
   private final HttpRequestDefinition requestDefinition;

   public HttpAccess(HttpRequestDefinition requestDefinition) throws ResourceAccessException {
      this.requestDefinition = requestDefinition;
      super.attackProtector = this.newSSRFProtector();
   }

   @Override
   protected void trackAPIResourceAccess(WAFAppAPI appAPI) throws ResourceAccessException {
      AppHttpAPIResource appAPIResource = new AppHttpAPIResource(
         this.requestDefinition.getServerName(), this.requestDefinition.getServerPort(), this.requestDefinition.getURI(), this.requestDefinition.getMethod()
      );
      AppAPIResourceAccess appAPIResourceAccess = new AppAPIResourceAccess(appAPIResource);
      appAPI.addAppAPIResourceAccesss(appAPIResourceAccess);
   }

   @Override
   protected TypeDefinition getResourceAsTypeDef() {
      return this.requestDefinition;
   }

   public void after(HttpURLConnectionResponse response) throws ResourceAccessException {
      Collection<WAFProtectionPolicy> policies = this.agentProxy.getWAFApp().getIngressPolicies();
      if (policies != null) {
         this.validatePolicy(policies, response);
      }
   }

   protected SSRFProtector newSSRFProtector() throws ResourceAccessException {
      WAFApp app = this.agentProxy.getWAFApp();
      if (app.getAppProtection() != null) {
         AppProtection appProtection = app.getAppProtection();
         HttpAPIAttackProtection ssrfProtectionRule = appProtection.getSSRFProtection();
         if (ssrfProtectionRule != null && ssrfProtectionRule.isEnabled()) {
            try {
               return new SSRFProtector(this.agentProxy, (ResourceAttackProtection)ssrfProtectionRule.getAttackProtection(), this.requestDefinition);
            } catch (AttackProtectionException var5) {
               throw new ResourceAccessException(CallErrorCode.ATTACK_PROTECTION_INITIALIZATION_FAILED, var5);
            }
         }
      }

      return null;
   }
}
