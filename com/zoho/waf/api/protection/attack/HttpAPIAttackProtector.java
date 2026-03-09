package com.zoho.waf.api.protection.attack;

import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.attack.protection.AttackProtection;
import com.zoho.waf.core.attack.protection.AttackProtector;
import com.zoho.waf.core.attack.protection.error.AttackProtectionException;
import com.zoho.waf.core.event.AppAPIAccessEvent;

public abstract class HttpAPIAttackProtector extends AttackProtector<Object, AppAPIAccessEvent> {
   protected final HttpAPIDefinition inputHttpAPI;

   public HttpAPIAttackProtector(AttackProtection attackProtection, HttpAPIDefinition inputHttpAPI) throws AttackProtectionException {
      super(attackProtection);
      this.inputHttpAPI = inputHttpAPI;
   }
}
