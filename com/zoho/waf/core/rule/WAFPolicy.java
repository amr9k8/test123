package com.zoho.waf.core.rule;

import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.DataFormattable;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public class WAFPolicy implements DataFormattable {
   private static final Logger LOGGER = Logger.getLogger(WAFPolicy.class.getName());
   public static final String POLICY_AUTO_ID = "POLICY_AUTO_ID";
   public static final String NAME = "NAME";
   public static final String ENABLED = "ENABLED";
   public static final String RULE = "RULE";
   protected RuleEngineManager ruleEngineManager;
   protected long policyAutoId = -1L;
   protected String name;
   protected boolean enabled;
   protected Collection<Rule> rules;
   protected RuleSet ruleSet;

   public WAFPolicy(RuleEngineManager ruleEngineManager, DataFormat data) throws RuleException, PolicyException {
      this(ruleEngineManager);
      this.init(data);
   }

   public WAFPolicy(RuleEngineManager ruleEngineManager) {
      this.ruleEngineManager = ruleEngineManager;
   }

   protected void init(DataFormat data) throws RuleException, PolicyException {
      this.policyAutoId = WAFCommonUtil.toLong(data.get("POLICY_AUTO_ID"));
      this.name = data.getString("NAME");
      this.enabled = WAFCommonUtil.toBoolean(data.get("ENABLED"));
      Collection<DataFormat> ruleDataCollection = data.getAllChildAsFormat("RULE");
      if (ruleDataCollection != null) {
         this.initRules(ruleDataCollection);
      }
   }

   protected void initRules(Collection<DataFormat> ruleDataCollection) throws RuleException {
      if (ruleDataCollection != null) {
         Collection<Rule> rules = new ArrayList<>(ruleDataCollection.size());

         for (DataFormat ruleData : ruleDataCollection) {
            try {
               rules.add(this.ruleEngineManager.getRuleInstance(ruleData));
            } catch (RuleException var6) {
               LOGGER.log(
                  Level.SEVERE,
                  "Rule initialize failed with exception. Policy Name: " + this.getName() + " Rule Data: " + ruleData.getOriginal(),
                  (Throwable)var6
               );
            }
         }

         this.setRules(rules);
      }
   }

   protected void setRules(Collection<Rule> rules) throws RuleException {
      this.rules = rules;
      Collection<Rule> enabledRules = rules.stream().filter(Rule::isEnabled).collect(Collectors.toList());
      this.ruleSet = new RuleComponentSet.Builder(this.ruleEngineManager).append(enabledRules).build();
   }

   public long getPolicyAutoId() {
      return this.policyAutoId;
   }

   public String getName() {
      return this.name;
   }

   public boolean isEnabled() {
      return this.enabled;
   }

   public Collection<Rule> getRules() {
      return this.rules;
   }

   public RuleSet getRuleSet() {
      return this.ruleSet;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      if (this.policyAutoId != -1L) {
         data.put("POLICY_AUTO_ID", this.policyAutoId);
      }

      data.put("NAME", this.getName());
      data.put("ENABLED", this.isEnabled());
      if (this.getRules() != null) {
         Collection<Rule> rules = this.getRules();
         Collection<DataFormat> ruleDatas = new ArrayList<>(rules.size());

         for (Rule rule : rules) {
            ruleDatas.add(rule.getData(formatter));
         }

         data.putChildViaFormat("RULE", ruleDatas);
      }

      return data;
   }

   protected abstract static class AbstractBuilder<P extends WAFPolicy, B extends WAFPolicy.AbstractBuilder<P, B>> implements WAFPolicy.PolicyBuilder<P, B> {
      protected void from(P policy) {
         this.id(policy.policyAutoId);
         this.name(policy.name);
         this.getPolicy().enabled = policy.enabled;
         if (policy.ruleSet != null) {
            this.rules(policy.ruleSet);
         }
      }

      protected abstract P getPolicy();

      public B id(long policyAutoId) {
         this.getPolicy().policyAutoId = policyAutoId;
         return this.self();
      }

      public B name(String name) {
         this.getPolicy().name = name;
         return this.self();
      }

      public B rules(Collection<Rule> rules) throws RuleException {
         this.getPolicy().setRules(rules);
         return this.self();
      }

      public B rules(RuleSet ruleSet) {
         this.getPolicy().rules = ruleSet.getRules();
         this.getPolicy().ruleSet = ruleSet;
         return this.self();
      }

      @Override
      public P build() {
         return this.getPolicy();
      }

      protected B self() {
         return (B)this;
      }
   }

   public static final class Builder extends WAFPolicy.AbstractBuilder<WAFPolicy, WAFPolicy.Builder> {
      private WAFPolicy policy;

      public Builder(RuleEngineManager ruleEngineManager) throws RuleException {
         this.policy = new WAFPolicy(ruleEngineManager);
      }

      @Override
      protected WAFPolicy getPolicy() {
         return this.policy;
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public WAFPolicy build() {
         return super.build();
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public WAFPolicy.AbstractBuilder rules(RuleSet var1) {
         return super.rules(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public WAFPolicy.AbstractBuilder rules(Collection var1) throws RuleException {
         return super.rules(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public WAFPolicy.AbstractBuilder name(String var1) {
         return super.name(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public WAFPolicy.AbstractBuilder id(long var1) {
         return super.id(var1);
      }
   }

   public interface PolicyBuilder<R extends WAFPolicy, B extends WAFPolicy.PolicyBuilder<R, B>> {
      R build();
   }
}
