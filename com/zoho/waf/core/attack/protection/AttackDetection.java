package com.zoho.waf.core.attack.protection;

import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleException;

public class AttackDetection {
   private AttackMeta attackMeta;
   private Rule detectionRule;

   public AttackDetection(AttackMeta attackMeta, Rule detectionRule) throws RuleException {
      this.attackMeta = attackMeta;
      this.detectionRule = detectionRule;
   }

   public AttackMeta getAttackMeta() {
      return this.attackMeta;
   }

   public Rule getDetectionRule() {
      return this.detectionRule;
   }
}
