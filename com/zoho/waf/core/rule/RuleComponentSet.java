package com.zoho.waf.core.rule;

import com.zoho.waf.core.condition.LogicalOperator;
import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.MapAndSet;
import com.zoho.waf.util.MapUtil;
import com.zoho.waf.util.format.DataFormat;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;

public class RuleComponentSet extends RuleSet {
   private Map<Component, MapAndSet<Object, Set<Rule>, Rule>> componentCache;
   private LinkedHashSet<Component> customComponentOrder;

   public RuleComponentSet(RuleEngineManager ruleEngineManager, Rule parent, DataFormat ro) throws RuleException {
      super(ruleEngineManager, parent, ro);
   }

   public RuleComponentSet(RuleEngineManager ruleEngineManager, Collection<DataFormat> ruleDatas) throws RuleException {
      super(ruleEngineManager, ruleDatas);
   }

   private RuleComponentSet(RuleEngineManager ruleEngineManager) throws RuleException {
      super(ruleEngineManager);
   }

   private RuleComponentSet(RuleEngineManager ruleEngineManager, LinkedHashSet<Component> customComponentOrder) throws RuleException {
      super(ruleEngineManager);
      this.customComponentOrder = customComponentOrder;
   }

   @Override
   public void addRule(Rule rule) {
      if (this.componentCache == null) {
         this.componentCache = new HashMap<>();
      }

      if (rule instanceof ValueRule) {
         super.addRule(rule);
         ValueRule valueRule = (ValueRule)rule;
         if (valueRule.getCustomComponentsRule() != null) {
            this.addRuleByComponent(valueRule, valueRule.getCustomComponentsRule(), null);
         }

         Map<Rule, Component> componentRules = valueRule.getComponentRules();
         if (componentRules != null) {
            if (this.customComponentOrder != null) {
               for (Component component : this.customComponentOrder) {
                  Rule componentRule = MapUtil.getKeyByValue(componentRules, component);
                  if (componentRule != null) {
                     this.addRuleByComponent(valueRule, componentRule, component);
                     break;
                  }
               }
            } else {
               Iterator var8 = componentRules.entrySet().iterator();
               if (var8.hasNext()) {
                  Entry<Rule, Component> componentRuleEntry = (Entry<Rule, Component>)var8.next();
                  Component componentx = componentRuleEntry.getValue();
                  Rule componentRule = componentRuleEntry.getKey();
                  this.addRuleByComponent(valueRule, componentRule, componentx);
                  return;
               }
            }
         }
      }
   }

   private void addRuleByComponent(Rule rule, Rule subcomponentRule, Component component) {
      if (!this.componentCache.containsKey(component)) {
         this.componentCache.put(component, new MapAndSet<>(new HashMap<>(), new HashSet<>()));
      }

      MapAndSet<Object, Set<Rule>, Rule> flattenedValueMapAndSet = this.componentCache.get(component);
      if (subcomponentRule instanceof ValueRule) {
         ValueRule valueRule = (ValueRule)subcomponentRule;
         if (valueRule.isSimpleRule()) {
            Map<Object, Set<Rule>> flattenedValMap = flattenedValueMapAndSet.getMap();
            Object value = valueRule.getReference();
            Set<Rule> ruleList = flattenedValMap.get(value);
            if (ruleList == null) {
               ruleList = new HashSet<>();
               flattenedValMap.put(value, ruleList);
            }

            ruleList.add(rule);
         } else {
            flattenedValueMapAndSet.addEntry(rule);
         }
      } else {
         this.componentCache.get(component).addEntry(rule);
      }
   }

   public MapAndSet geComponentRule(Component component) {
      return this.componentCache != null && this.componentCache.containsKey(component) ? this.componentCache.get(component) : null;
   }

   @Override
   public TypeDefinition.TYPE getRuleSetType() {
      return TypeDefinition.TYPE.RULE_COMPONENT_SET;
   }

   public static final class Builder {
      private final RuleComponentSet ruleSet;

      public Builder(RuleEngineManager ruleEngineManager) throws RuleException {
         this.ruleSet = new RuleComponentSet(ruleEngineManager);
      }

      public Builder(RuleEngineManager ruleEngineManager, LinkedHashSet<Component> customComponentOrder) throws RuleException {
         this.ruleSet = new RuleComponentSet(ruleEngineManager, customComponentOrder);
      }

      public Builder(RuleEngineManager ruleEngineManager, LogicalOperator logicalOperator) throws RuleException {
         this(ruleEngineManager);
         this.ruleSet.logicalOperator = logicalOperator;
      }

      public RuleComponentSet.Builder append(Collection<Rule> rules) {
         rules.forEach(this::append);
         return this;
      }

      public RuleComponentSet.Builder append(Rule rule) {
         this.ruleSet.addRule(rule);
         return this;
      }

      public RuleComponentSet build() {
         return this.ruleSet;
      }
   }
}
