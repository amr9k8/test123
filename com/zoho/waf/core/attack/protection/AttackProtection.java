package com.zoho.waf.core.attack.protection;

import com.zoho.waf.agent.resource.protection.ResourceAttackProtection;
import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.core.rule.RuleErrorCode;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.DataFormattable;
import com.zoho.waf.util.format.FormatFactory;
import java.util.logging.Level;
import java.util.logging.Logger;

public class AttackProtection implements DataFormattable {
   private static final Logger LOGGER = Logger.getLogger(AttackProtection.class.getName());
   private static final String ATTACK_TYPE = "ATTACK_TYPE";
   private static final String SINK_INSPECT = "SINK_INSPECT";
   private static final String BLOCK_ATTACK = "BLOCK_ATTACK";
   private AttackMeta attackMeta;
   private boolean sinkInspect;
   private boolean blockAttack;

   public AttackProtection(AttackMeta attackMeta, DataFormat data) {
      this.attackMeta = attackMeta;
      this.sinkInspect = WAFCommonUtil.toBoolean(true, data.get("SINK_INSPECT"));
      this.blockAttack = WAFCommonUtil.toBoolean(true, data.get("BLOCK_ATTACK"));
   }

   public AttackMeta getAttackMeta() {
      return this.attackMeta;
   }

   public boolean isSinkInspectEnabled() {
      return this.sinkInspect;
   }

   public boolean isBlockAttack() {
      return this.blockAttack;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      this.getData(data);
      return data;
   }

   public void getData(DataFormat data) {
      data.put("ATTACK_TYPE", this.getAttackMeta().name());
      if (!this.isSinkInspectEnabled()) {
         data.put("SINK_INSPECT", this.isSinkInspectEnabled());
      }

      if (!this.isBlockAttack()) {
         data.put("BLOCK_ATTACK", this.isBlockAttack());
      }
   }

   public static AttackProtection newInstance(AttackMeta attackMeta, DataFormat data) throws RuleException {
      switch (attackMeta) {
         case SQL_INJECTION:
         case SERVER_SIDE_REQUEST_FORGERY:
         case PATH_TRAVERSAL:
            return new ResourceAttackProtection(attackMeta, data);
         case CROSS_SITE_SCRIPTING:
         case OS_COMMAND_INJECTION:
         case CODE_INJECTION:
            return new AttackProtection(attackMeta, data);
         default:
            LOGGER.log(Level.SEVERE, "Attack protection is not defined for attack meta type: {0}", attackMeta);
            throw new RuleException(RuleErrorCode.INVALID_ATTACK_PROTECTION);
      }
   }
}
