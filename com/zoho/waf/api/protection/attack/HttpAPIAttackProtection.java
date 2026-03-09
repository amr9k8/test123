package com.zoho.waf.api.protection.attack;

import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.api.protection.HttpAPIProtectionRule;
import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.core.attack.protection.AttackDetection;
import com.zoho.waf.core.attack.protection.AttackProtection;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleErrorCode;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.DataFormattable;
import com.zoho.waf.util.format.FormatFactory;
import java.util.logging.Level;
import java.util.logging.Logger;

public class HttpAPIAttackProtection extends HttpAPIProtectionRule implements DataFormattable {
   private static final Logger LOGGER = Logger.getLogger(HttpAPIAttackProtection.class.getName());
   private static final String ATTACK_DETECTION_RULE = "ATTACK_DETECTION_RULE";
   private AttackMeta attackMeta;
   private AttackDetection attackDetection;
   private AttackProtection attackProtection;

   public HttpAPIAttackProtection(WAFApp app, DataFormat data) throws RuleException, APIException {
      super(app, data);
      DataFormat detectionRuleData = data.getFirstChildAsFormat("ATTACK_DETECTION_RULE");
      if (detectionRuleData != null) {
         Rule detectionRule = null;
         this.attackDetection = new AttackDetection(this.getAttackMeta(), detectionRule);
         this.attackProtection = AttackProtection.newInstance(this.getAttackMeta(), data);
      } else {
         LOGGER.log(Level.SEVERE, "Attack detection rule must be defined");
         throw new RuleException(RuleErrorCode.INVALID_RULE);
      }
   }

   public AttackMeta getAttackMeta() throws RuleException {
      if (this.attackMeta == null) {
         switch (this.getProtectionType()) {
            case PATH_TRAVERSAL_PROTECTION:
               this.attackMeta = AttackMeta.PATH_TRAVERSAL;
               break;
            case SQL_INJECTION_PROTECTION:
               this.attackMeta = AttackMeta.SQL_INJECTION;
               break;
            case SSRF_PROTECTION:
               this.attackMeta = AttackMeta.SERVER_SIDE_REQUEST_FORGERY;
               break;
            case XSS_PROTECTION:
               this.attackMeta = AttackMeta.CROSS_SITE_SCRIPTING;
               break;
            case OS_COMMAND_INJECTION_PROTECTION:
               this.attackMeta = AttackMeta.OS_COMMAND_INJECTION;
               break;
            case CODE_INJECTION_PROTECTION:
               this.attackMeta = AttackMeta.CODE_INJECTION;
               break;
            default:
               LOGGER.log(Level.SEVERE, "Attack meta not defined for protection type: {0}", this.getProtectionType());
               throw new RuleException(RuleErrorCode.INVALID_ATTACK_META);
         }
      }

      return this.attackMeta;
   }

   public AttackDetection getAttackDetection() {
      return this.attackDetection;
   }

   public AttackProtection getAttackProtection() {
      return this.attackProtection;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      if (this.getAttackDetection() != null) {
         data.putChildViaFormat("ATTACK_DETECTION_RULE", this.getAttackDetection().getDetectionRule().getData(formatter));
      }

      this.getAttackProtection().getData(data);
      return data;
   }
}
