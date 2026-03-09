package com.zoho.waf.core.rule;

import com.zoho.waf.core.type.def.KeyValuePairDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.format.DataFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

public class KeyValuePairRuleSet extends RuleSet {
   private Map<String, KeyValuePairRule> map;
   private Collection<KeyValuePairRule> dynamicRules;

   public KeyValuePairRuleSet(RuleEngineManager ruleEngineManager, Rule parent, DataFormat ro) throws RuleException {
      super(ruleEngineManager, parent, ro);
   }

   public KeyValuePairRuleSet(RuleEngineManager ruleEngineManager, Rule parent, String name) throws RuleException {
      super(ruleEngineManager, parent, name);
      this.map = new HashMap<>();
      this.dynamicRules = new HashSet<>();
   }

   @Override
   protected Rule initObjectRule(DataFormat object) throws RuleException {
      KeyValuePairRule keyValuePairRule = new KeyValuePairRule(this.getRuleEngineManager(), this, object);
      if (this.map == null) {
         this.map = new HashMap<>();
         this.dynamicRules = new HashSet<>();
      }

      if (keyValuePairRule.getKey() != null) {
         this.map.put(keyValuePairRule.getKey(), keyValuePairRule);
      } else {
         this.dynamicRules.add(keyValuePairRule);
      }

      return keyValuePairRule;
   }

   public KeyValuePairRule getRule(Object object) {
      return this.map.get(object);
   }

   public Collection<KeyValuePairRule> getDefiniteRule() {
      return this.map != null ? this.map.values() : null;
   }

   public Collection<KeyValuePairRule> getDynamicRules() {
      return this.dynamicRules;
   }

   @Override
   public TypeDefinition.TYPE getRuleSetType() {
      return TypeDefinition.TYPE.KEY_VALUE_PAIR_SET;
   }

   @Override
   public void create() throws RuleException {
      super.create();
   }

   @Override
   public void createAndUpdate(Object keyValuePair) throws RuleException {
      if (keyValuePair instanceof KeyValuePairDefinition) {
         KeyValuePairRule keyValuePairRule = new KeyValuePairRule(this.getRuleEngineManager(), this, this.getName(), keyValuePair);
         keyValuePairRule.create();
         if (this.map == null) {
            this.map = new HashMap<>();
            this.dynamicRules = new ArrayList<>(0);
         }

         Rule keyRule = keyValuePairRule.getKeyRule();
         if (keyRule != null && keyRule instanceof ValueRule && ((ValueRule)keyRule).isSimpleRule()) {
            String key = (String)keyRule.getReference();
            if (!this.map.containsKey(key)) {
               this.map.put(key, keyValuePairRule);
               super.addRule(keyValuePairRule);
            } else {
               this.map.get(key).update(keyValuePair);
            }
         }
      }
   }
}
