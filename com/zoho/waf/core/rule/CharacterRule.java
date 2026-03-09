package com.zoho.waf.core.rule;

import com.zoho.waf.core.condition.OPERATOR;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CharacterRule extends ValueRule {
   private static final Logger LOGGER = Logger.getLogger(CharacterRule.class.getName());

   public CharacterRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      super(ruleEngineManager, parent, object);
   }

   public CharacterRule(RuleEngineManager ruleEngineManager, Rule parent, String name, Object value) throws RuleException {
      super(ruleEngineManager, parent, name, value);
   }

   @Override
   public TypeDefinition.TYPE getAssociatedType() {
      return TypeDefinition.TYPE.CHAR;
   }

   @Override
   protected void checkReferenceValue(String reference) throws RuleException {
      if (this.getOperator() != OPERATOR.EQUAL_TO && this.getOperator() != OPERATOR.IN) {
         LOGGER.log(
            Level.SEVERE,
            "Invalid rule reference for given operator. Rule Name: {0}, Operator: {1}, Reference: {2}",
            new Object[]{this.getName(), this.getOperator(), reference}
         );
         throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
      } else if (!WAFCommonUtil.isChar(reference)) {
         LOGGER.log(
            Level.SEVERE,
            "Give reference value is not a character. Rule Name: {0}, Operator: {1}, Reference: {2}",
            new Object[]{this.getName(), this.getOperator(), reference}
         );
         throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
      }
   }

   @Override
   public boolean isEmptyRule() {
      return this.operator == null;
   }
}
