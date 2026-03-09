package com.zoho.waf.core.rule;

import com.zoho.waf.core.condition.OPERATOR;
import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.def.KeyValuePairDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class KeyValuePairRule extends ValueRule {
   private Rule keyRule;
   private Rule valueRule;
   private String key;
   private static final int DEFAULT_LIMIT = 10;

   public KeyValuePairRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat ro) throws RuleException {
      super(ruleEngineManager, parent, ro);
   }

   public KeyValuePairRule(RuleEngineManager ruleEngineManager, Rule parent, String name, Object object) throws RuleException {
      super(ruleEngineManager, parent, name, object);
   }

   @Override
   protected void initialize(DataFormat ro) throws RuleException {
      super.initialize(ro);
      this.key = ro.getString(KeyValuePairDefinition.KEY_VALUE_PAIR_COMPONENT.KEY.name());
      this.keyRule = this.initComponentRule(KeyValuePairDefinition.KEY_VALUE_PAIR_COMPONENT.KEY, ro);
      if (this.keyRule != null && this.keyRule.getReference() != null && ((ValueRule)this.keyRule).isSimpleRule()) {
         this.key = (String)this.keyRule.getReference();
      }

      if (this.keyRule == null && this.key != null) {
         this.keyRule = new ValueRule(this.getRuleEngineManager(), this, this.getName(), this.key, OPERATOR.EQUAL_TO);
         super.addComponentRule(KeyValuePairDefinition.KEY_VALUE_PAIR_COMPONENT.KEY, this.keyRule);
      }

      this.valueRule = this.initComponentRule(KeyValuePairDefinition.KEY_VALUE_PAIR_COMPONENT.VALUE, ro);
   }

   @Override
   public TypeDefinition.TYPE getAssociatedType() {
      return TypeDefinition.TYPE.KEY_VALUE_PAIR;
   }

   public Rule getKeyRule() {
      return this.keyRule;
   }

   public Rule getValueRule() {
      return this.valueRule;
   }

   public int getLimit() {
      return 10;
   }

   public String getKey() {
      return this.key;
   }

   @Override
   public void setComponentRule(Component component, Rule rule) {
      if (component instanceof KeyValuePairDefinition.KEY_VALUE_PAIR_COMPONENT) {
         KeyValuePairDefinition.KEY_VALUE_PAIR_COMPONENT keyValuePairComponent = (KeyValuePairDefinition.KEY_VALUE_PAIR_COMPONENT)component;
         switch (keyValuePairComponent) {
            case KEY:
               this.keyRule = rule;
               break;
            case VALUE:
               this.valueRule = rule;
               break;
            default:
               return;
         }
      } else {
         super.setComponentRule(component, rule);
      }
   }

   @Override
   public Rule getComponentRule(Component component) {
      if (component instanceof KeyValuePairDefinition.KEY_VALUE_PAIR_COMPONENT) {
         KeyValuePairDefinition.KEY_VALUE_PAIR_COMPONENT keyValuePairComponent = (KeyValuePairDefinition.KEY_VALUE_PAIR_COMPONENT)component;
         switch (keyValuePairComponent) {
            case KEY:
               return this.getKeyRule();
            case VALUE:
               return this.getValueRule();
            default:
               return null;
         }
      } else {
         return super.getComponentRule(component);
      }
   }

   @Override
   public boolean isEmptyRule() {
      return (this.keyRule == null || this.keyRule.isEmptyRule()) && (this.valueRule == null || this.valueRule.isEmptyRule());
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = super.getData(formatter);
      if (this.key != null) {
         ro.put(KeyValuePairDefinition.KEY_VALUE_PAIR_COMPONENT.KEY.getName(), this.key);
      } else if (this.keyRule != null) {
         ro.putChildViaFormat(KeyValuePairDefinition.KEY_VALUE_PAIR_COMPONENT.KEY.getName(), this.keyRule.getData(formatter));
      }

      if (this.valueRule != null) {
         ro.putChildViaFormat(KeyValuePairDefinition.KEY_VALUE_PAIR_COMPONENT.VALUE.getName(), this.valueRule.getData(formatter));
      }

      return ro;
   }
}
