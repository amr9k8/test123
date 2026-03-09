package com.zoho.waf.agent.resource.protection;

import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.core.attack.protection.AttackProtection;
import com.zoho.waf.util.format.DataFormat;

public class ResourceAttackProtection extends AttackProtection {
   public ResourceAttackProtection(AttackMeta attackMeta, DataFormat data) {
      super(attackMeta, data);
   }
}
