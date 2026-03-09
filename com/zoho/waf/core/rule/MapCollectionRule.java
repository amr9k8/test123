package com.zoho.waf.core.rule;

import com.zoho.waf.core.type.KeyValuePair;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.format.DataFormat;
import java.util.Map;
import java.util.Map.Entry;

public class MapCollectionRule extends CollectionInputRule {
   public MapCollectionRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      super(ruleEngineManager, parent, object);
   }

   public MapCollectionRule(RuleEngineManager ruleEngineManager, Rule parent, String name, Object object) throws RuleException {
      super(ruleEngineManager, parent, name, object);
   }

   @Override
   public TypeDefinition.TYPE getAssociatedType() {
      return TypeDefinition.TYPE.MAP;
   }

   @Override
   public void create() throws RuleException {
      if (this.getReference() instanceof Map) {
         Map<String, Object> inputMap = (Map<String, Object>)this.getReference();
         this.maxSize = inputMap.size();
         KeyValuePairRuleSet policy = new KeyValuePairRuleSet(this.getRuleEngineManager(), this, this.getName());

         for (Entry<String, Object> entrySet : inputMap.entrySet()) {
            KeyValuePair keyValuePair = new KeyValuePair(entrySet.getKey(), entrySet.getValue());
            policy.createAndUpdate(keyValuePair);
         }

         this.itemRule = policy;
      }
   }
}
