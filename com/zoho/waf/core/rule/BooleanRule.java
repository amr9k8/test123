package com.zoho.waf.core.rule;

import com.zoho.waf.core.condition.OPERATOR;
import com.zoho.waf.core.type.BooleanType;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import java.util.logging.Level;
import java.util.logging.Logger;

public class BooleanRule extends ValueRule {
   private static final Logger LOGGER = Logger.getLogger(BooleanRule.class.getName());

   public BooleanRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      super(ruleEngineManager, parent, object);
   }

   public BooleanRule(RuleEngineManager ruleEngineManager, Rule parent, String name, Object value) throws RuleException {
      super(ruleEngineManager, parent, name, value, (OPERATOR)null);
   }

   @Override
   void initReference(Object reference) throws RuleException {
      if (WAFCommonUtil.isBoolean(reference)) {
         this.reference = WAFCommonUtil.toBoolean(reference);
      } else if (reference != null) {
         LOGGER.log(Level.SEVERE, "This Boolean rule reference :{0} is not boolean", reference);
         throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
      }
   }

   @Override
   public void create() throws RuleException {
      if (this.getReference() instanceof Boolean) {
         this.operator = OPERATOR.EQUAL_TO;
      }
   }

   @Override
   public void update(Object input) {
      if (input instanceof BooleanType) {
         input = ((BooleanType)input).getValue();
      } else {
         input = new BooleanType(WAFCommonUtil.toBoolean(input));
      }

      if (this.reference == null) {
         this.reference = input;
      } else if (this.reference != null) {
         this.reference = null;
         this.operator = null;
      }
   }

   @Override
   public TypeDefinition.TYPE getAssociatedType() {
      return TypeDefinition.TYPE.BOOLEAN;
   }

   @Override
   public boolean isEmptyRule() {
      return this.operator == null && this.reference == null;
   }
}
