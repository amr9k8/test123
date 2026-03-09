package com.zoho.waf.lib.dbaccess;

import com.zoho.waf.agent.AppProtection;
import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.agent.resource.protection.ResourceAttackProtection;
import com.zoho.waf.agent.resource.protection.sqli.SQLError;
import com.zoho.waf.agent.resource.protection.sqli.SQLInjectionProtector;
import com.zoho.waf.api.WAFAppAPI;
import com.zoho.waf.api.protection.attack.HttpAPIAttackProtection;
import com.zoho.waf.core.attack.protection.error.AttackProtectionException;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.lib.ResourceAccess;
import com.zoho.waf.lib.error.CallErrorCode;
import com.zoho.waf.lib.error.ResourceAccessException;

public class DBAccess extends ResourceAccess<String, SQLError> {
   private final String query;

   protected DBAccess() throws ResourceAccessException {
      this.query = null;
   }

   public DBAccess(String query) throws ResourceAccessException {
      this.query = query;
      super.attackProtector = this.newSQLInjectionProtector(query);
   }

   @Override
   protected void trackAPIResourceAccess(WAFAppAPI appAPI) throws ResourceAccessException {
   }

   @Override
   protected TypeDefinition getResourceAsTypeDef() {
      return null;
   }

   @Override
   protected void validateCustomProtection() throws ResourceAccessException {
   }

   private SQLInjectionProtector newSQLInjectionProtector(String path) throws ResourceAccessException {
      WAFApp app = this.agentProxy.getWAFApp();
      if (app.getAppProtection() != null) {
         AppProtection appProtection = app.getAppProtection();
         HttpAPIAttackProtection sqlInjectionProtectionRule = appProtection.getSQLInjectionProtection();
         if (sqlInjectionProtectionRule != null && sqlInjectionProtectionRule.isEnabled()) {
            try {
               return new SQLInjectionProtector(this.agentProxy, (ResourceAttackProtection)sqlInjectionProtectionRule.getAttackProtection(), this.query);
            } catch (AttackProtectionException var6) {
               throw new ResourceAccessException(CallErrorCode.ATTACK_PROTECTION_INITIALIZATION_FAILED, var6);
            }
         }
      }

      return null;
   }
}
