package com.zoho.waf.core.rule;

import com.zoho.waf.core.type.def.IndexValuePairDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.Range;
import com.zoho.waf.util.format.DataFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public class IndexValuePairRuleSet extends RuleSet {
   private static final Logger LOGGER = Logger.getLogger(IndexValuePairRuleSet.class.getName());
   private IndexValuePairRule rule;
   private Map<Range, IndexValuePairRule> ruleMap;

   public IndexValuePairRuleSet(RuleEngineManager ruleEngineManager, Rule parent, DataFormat ro) throws RuleException {
      super(ruleEngineManager, parent, ro);
   }

   public IndexValuePairRuleSet(RuleEngineManager ruleEngineManager, Rule parent, String name) throws RuleException {
      super(ruleEngineManager, parent, name);
   }

   @Override
   protected Rule initObjectRule(DataFormat representationObject) throws RuleException {
      IndexValuePairRule rule = new IndexValuePairRule(this.getRuleEngineManager(), this, representationObject);
      if (rule.getIndex() == null) {
         if (this.rule != null) {
            LOGGER.log(
               Level.SEVERE,
               "More than one array rule without index not allowed. Rule Name: {0}, Existing No Index Rule: {1}, New No Index Rule: {2}",
               new Object[]{this.getName(), this.rule.getName(), rule.getName()}
            );
            throw new RuleException(RuleErrorCode.INVALID_RULE);
         }

         this.rule = rule;
      } else {
         if (this.ruleMap == null) {
            this.ruleMap = new LinkedHashMap<>();
         }

         this.ruleMap.put(rule.getIndex(), rule);
      }

      return rule;
   }

   public IndexValuePairRule getRule(int index) {
      if (this.ruleMap != null) {
         for (Entry<Range, IndexValuePairRule> rangeObject : this.ruleMap.entrySet()) {
            if (rangeObject.getKey().contains(index)) {
               return rangeObject.getValue();
            }
         }
      }

      return this.rule;
   }

   @Override
   public TypeDefinition.TYPE getRuleSetType() {
      return TypeDefinition.TYPE.INDEX_VALUE_PAIR_SET;
   }

   @Override
   public void createAndUpdate(Object reference) throws RuleException {
      if (reference instanceof IndexValuePairDefinition) {
         if (this.ruleMap == null) {
            this.ruleMap = new LinkedHashMap<>();
         }

         IndexValuePairDefinition indexValuePairDef = (IndexValuePairDefinition)reference;
         IndexValuePairRule indexValuePairRule = new IndexValuePairRule(this.getRuleEngineManager(), this, this.getName(), indexValuePairDef);
         indexValuePairRule.create();
         if (indexValuePairRule.getIndex() == null) {
            if (this.rule != null) {
               this.rule.update(indexValuePairDef);
            } else {
               this.rule = indexValuePairRule;
               super.addRule(this.rule);
            }
         } else if (!this.ruleMap.containsKey(indexValuePairRule.getIndex())) {
            this.ruleMap.put(indexValuePairRule.getIndex(), indexValuePairRule);
            super.addRule(indexValuePairRule);
         } else {
            IndexValuePairRule existingIndexValuePairRule = this.ruleMap.get(indexValuePairRule.getIndex());
            existingIndexValuePairRule.update(indexValuePairDef);
         }
      }
   }
}
