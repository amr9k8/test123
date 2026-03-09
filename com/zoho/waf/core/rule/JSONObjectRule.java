package com.zoho.waf.core.rule;

import com.zoho.waf.core.type.KeyValuePair;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.format.DataFormat;
import org.json.JSONObject;

public class JSONObjectRule extends MapCollectionRule {
   public JSONObjectRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      super(ruleEngineManager, parent, object);
   }

   public JSONObjectRule(RuleEngineManager ruleEngineManager, Rule parent, String name, Object object) throws RuleException {
      super(ruleEngineManager, parent, name, object);
   }

   @Override
   public TypeDefinition.TYPE getAssociatedType() {
      return TypeDefinition.TYPE.JSONOBJECT;
   }

   @Override
   public void create() throws RuleException {
      if (this.getReference() instanceof JSONObject) {
         JSONObject jsonObject = (JSONObject)this.getReference();
         this.maxSize = jsonObject.length();
         KeyValuePairRuleSet policy = new KeyValuePairRuleSet(this.getRuleEngineManager(), this, this.getName());

         for (String key : jsonObject.keySet()) {
            Object value = jsonObject.get(key);
            KeyValuePair keyValuePair = new KeyValuePair(key, value);
            policy.createAndUpdate(keyValuePair);
         }

         this.itemRule = policy;
      }
   }
}
