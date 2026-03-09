package com.zoho.waf.core.rule;

import com.zoho.waf.core.condition.LogicalOperator;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class RuleSet extends Rule {
   private static final String RULE = "RULE";
   protected List<Rule> rules;

   public RuleSet(RuleEngineManager ruleEngineManager, Rule parent, DataFormat data) throws RuleException {
      super(ruleEngineManager, parent, data);
   }

   public RuleSet(RuleEngineManager ruleEngineManager, Rule parent, String name) throws RuleException {
      super(ruleEngineManager, parent, name);
   }

   public RuleSet(RuleEngineManager ruleEngineManager, Collection<DataFormat> ruleDatas) throws RuleException {
      super(ruleEngineManager);
      this.initRules(ruleDatas);
   }

   public RuleSet(RuleEngineManager ruleEngineManager) throws RuleException {
      super(ruleEngineManager);
   }

   @Override
   protected void initialize(DataFormat data) throws RuleException {
      super.initialize(data);
      this.initRules(data.getAllChildAsFormat("RULE"));
   }

   private void initRules(Collection<DataFormat> ruleROs) throws RuleException {
      if (ruleROs != null) {
         for (DataFormat ruleRO : ruleROs) {
            Rule objectRule = this.initObjectRule(ruleRO);
            this.addRule(objectRule);
         }
      }
   }

   @Override
   protected void addRule(Rule objectRule) {
      super.addRule(objectRule);
      if (this.rules == null) {
         this.rules = new ArrayList<>();
      }

      this.rules.add(objectRule);
   }

   public TypeDefinition.TYPE getRuleSetType() {
      return TypeDefinition.TYPE.RULESET;
   }

   protected Rule initObjectRule(DataFormat ruleData) throws RuleException {
      return this.getRuleEngineManager().getRuleInstance(this, ruleData);
   }

   public List<Rule> getRules() {
      return this.rules;
   }

   @Override
   public void create() throws RuleException {
      this.createAndUpdate(this.getReference());
   }

   @Override
   public void update(Object input) throws RuleException {
      this.createAndUpdate(input);
   }

   protected void createAndUpdate(Object reference) throws RuleException {
      Rule rule = this.getRuleEngineManager().getRuleWithLearning(this, reference);
      this.addRule(rule);
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat representationObject = super.getData(formatter);
      representationObject.put("TYPE", this.getRuleSetType().name());
      Collection<DataFormat> ruleROs = new ArrayList<>();
      if (this.rules != null) {
         for (Rule rule : this.rules) {
            ruleROs.add(rule.getData(formatter));
         }
      }

      representationObject.putChildViaFormat("RULE", ruleROs);
      return representationObject;
   }

   @Override
   public boolean equals(Object actualOutput) {
      if (this instanceof RuleSet) {
         RuleSet actualPolicy = (RuleSet)actualOutput;
         if (actualPolicy != null) {
            List<Rule> expectedRules = this.getRules();
            int i = 0;

            for (Rule rule : actualPolicy.getRules()) {
               if (!expectedRules.get(i).equals(rule)) {
                  return false;
               }

               i++;
            }

            return true;
         }
      }

      return super.equals(actualOutput);
   }

   @Override
   public int hashCode() {
      return super.hashCode();
   }

   @Override
   public boolean isEmptyRule() {
      if (this.rules != null && !this.rules.isEmpty()) {
         for (Rule rule : this.rules) {
            if (rule.isEmptyRule()) {
               return true;
            }
         }

         return false;
      } else {
         return true;
      }
   }

   public static final class Builder {
      private final RuleSet ruleSet;

      public Builder(RuleEngineManager ruleEngineManager, LogicalOperator logicalOperator) throws RuleException {
         this(ruleEngineManager);
         this.ruleSet.logicalOperator = logicalOperator;
      }

      public Builder(RuleEngineManager ruleEngineManager) throws RuleException {
         this.ruleSet = new RuleSet(ruleEngineManager);
      }

      public RuleSet.Builder append(Collection<Rule> rules) {
         rules.forEach(this::append);
         return this;
      }

      public RuleSet.Builder append(Rule rule) {
         this.ruleSet.addRule(rule);
         return this;
      }

      public RuleSet build() {
         return this.ruleSet;
      }
   }
}
