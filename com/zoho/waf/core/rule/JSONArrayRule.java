package com.zoho.waf.core.rule;

import com.zoho.waf.core.type.IndexValuePair;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.format.DataFormat;
import org.json.JSONArray;

public class JSONArrayRule extends ArrayRule {
   public JSONArrayRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      super(ruleEngineManager, parent, object);
   }

   public JSONArrayRule(RuleEngineManager ruleEngineManager, Rule parent, String name, Object object) throws RuleException {
      super(ruleEngineManager, parent, name, object);
   }

   @Override
   public TypeDefinition.TYPE getAssociatedType() {
      return TypeDefinition.TYPE.JSONARRAY;
   }

   @Override
   public void create() throws RuleException {
      if (this.getReference() instanceof JSONArray) {
         JSONArray jsonArray = (JSONArray)this.getReference();
         this.maxSize = jsonArray.length();
         IndexValuePairRuleSet itemRule = new IndexValuePairRuleSet(this.getRuleEngineManager(), this, this.getName());

         for (int i = 0; i < jsonArray.length(); i++) {
            IndexValuePair indexValuePair = new IndexValuePair(i, jsonArray.get(i));
            itemRule.createAndUpdate(indexValuePair);
         }

         this.itemRule = itemRule;
      }
   }
}
