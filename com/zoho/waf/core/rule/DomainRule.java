package com.zoho.waf.core.rule;

import com.zoho.waf.core.condition.OPERATOR;
import com.zoho.waf.core.rule.action.Action;
import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.Property;
import com.zoho.waf.core.type.def.DomainDefinition;
import com.zoho.waf.core.type.def.StringDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class DomainRule extends ValueRule {
   private BooleanRule malicious;
   private BooleanRule trusted;
   private BooleanRule internal;

   public DomainRule(RuleEngineManager ruleEngineManager) throws RuleException {
      super(ruleEngineManager);
   }

   public DomainRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      super(ruleEngineManager, parent, object);
   }

   @Override
   protected void initialize(DataFormat object) throws RuleException {
      super.initialize(object);
      this.malicious = this.getBooleanPropertyRule(DomainDefinition.DOMAIN_PROPERTY.MALICIOUS, object);
      this.internal = this.getBooleanPropertyRule(DomainDefinition.DOMAIN_PROPERTY.INTERNAL, object);
      this.trusted = this.getBooleanPropertyRule(DomainDefinition.DOMAIN_PROPERTY.TRUSTED, object);
   }

   @Override
   public void initComponentRules(DataFormat object) throws RuleException {
      super.initComponentRules(object);
   }

   public BooleanRule malicious() {
      return this.malicious;
   }

   public BooleanRule internal() {
      return this.internal;
   }

   public BooleanRule trusted() {
      return this.trusted;
   }

   @Override
   public TypeDefinition.TYPE getAssociatedType() {
      return TypeDefinition.TYPE.DOMAIN;
   }

   @Override
   public Rule getPropertyRule(Property property) {
      if (property instanceof DomainDefinition.DOMAIN_PROPERTY) {
         switch ((DomainDefinition.DOMAIN_PROPERTY)property) {
            case MALICIOUS:
               return this.malicious;
            case INTERNAL:
               return this.internal;
            case TRUSTED:
               return this.trusted;
         }
      }

      return super.getPropertyRule(property);
   }

   @Override
   public Rule getComponentRule(Component component) {
      if (component instanceof DomainDefinition.DOMAIN_COMPONENT) {
         switch ((DomainDefinition.DOMAIN_COMPONENT)component) {
         }
      }

      return null;
   }

   @Override
   public boolean isEmptyRule() {
      return this.operator == null && super.isEmptyRule();
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      if (this.malicious != null) {
         this.putBooleanProperty(DomainDefinition.DOMAIN_PROPERTY.MALICIOUS, this.malicious, data);
      }

      if (this.internal != null) {
         this.putBooleanProperty(DomainDefinition.DOMAIN_PROPERTY.INTERNAL, this.internal, data);
      }

      if (this.trusted != null) {
         this.putBooleanProperty(DomainDefinition.DOMAIN_PROPERTY.TRUSTED, this.trusted, data);
      }

      return data;
   }

   protected static class AbstractBuilder<R extends DomainRule, B extends DomainRule.AbstractBuilder<R, B>> extends ValueRule.AbstractBuilder<R, B> {
      protected AbstractBuilder(R rule) throws RuleException {
         super(rule);
      }

      public B malicious(boolean booleanValue) throws RuleException {
         this.getRule().malicious = this.getBooleanPropertyRule(DomainDefinition.DOMAIN_PROPERTY.MALICIOUS, booleanValue);
         return this.self();
      }

      public B trusted(boolean booleanValue) throws RuleException {
         this.getRule().trusted = this.getBooleanPropertyRule(DomainDefinition.DOMAIN_PROPERTY.TRUSTED, booleanValue);
         return this.self();
      }

      public B internal(boolean booleanValue) throws RuleException {
         this.getRule().internal = this.getBooleanPropertyRule(DomainDefinition.DOMAIN_PROPERTY.INTERNAL, booleanValue);
         return this.self();
      }

      protected DomainRule getRule() {
         return this.rule;
      }
   }

   public static final class Builder extends DomainRule.AbstractBuilder<DomainRule, DomainRule.Builder> {
      public Builder(RuleEngineManager ruleEngineManager) throws RuleException {
         super(new DomainRule(ruleEngineManager));
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public DomainRule.AbstractBuilder internal(boolean var1) throws RuleException {
         return super.internal(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public DomainRule.AbstractBuilder trusted(boolean var1) throws RuleException {
         return super.trusted(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public DomainRule.AbstractBuilder malicious(boolean var1) throws RuleException {
         return super.malicious(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public ValueRule build() {
         return super.build();
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public ValueRule.AbstractBuilder action(Action var1) {
         return super.action(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public ValueRule.AbstractBuilder operator(OPERATOR var1, Object var2, StringDefinition.STRING_REFERENCE_FORMAT var3) throws RuleException {
         return super.operator(var1, var2, var3);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public ValueRule.AbstractBuilder operator(OPERATOR var1, Object var2) throws RuleException {
         return super.operator(var1, var2);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public ValueRule.AbstractBuilder operator(OPERATOR var1) throws RuleException {
         return super.operator(var1);
      }
   }
}
