package com.zoho.waf.core.rule;

import com.zoho.waf.core.type.IndexValuePair;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.format.DataFormat;

public class ArrayRule extends CollectionInputRule {
   public ArrayRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      super(ruleEngineManager, parent, object);
   }

   public ArrayRule(RuleEngineManager ruleEngineManager, Rule parent, String name, Object object) throws RuleException {
      super(ruleEngineManager, parent, name, object);
   }

   @Override
   public TypeDefinition.TYPE getAssociatedType() {
      return TypeDefinition.TYPE.ARRAY;
   }

   @Override
   public void create() throws RuleException {
      if (this.getReference() instanceof Object[]) {
         Object[] arrayObject = (Object[])this.getReference();
         this.maxSize = arrayObject.length;
         IndexValuePairRuleSet itemRule = new IndexValuePairRuleSet(this.getRuleEngineManager(), this, this.getName());

         for (int i = 0; i < arrayObject.length; i++) {
            IndexValuePair indexValuePair = new IndexValuePair(i, arrayObject[i]);
            itemRule.createAndUpdate(indexValuePair);
         }

         this.itemRule = itemRule;
      }
   }
}
