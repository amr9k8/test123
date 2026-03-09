package com.zoho.waf.core.rule;

import com.zoho.waf.core.condition.OPERATOR;
import com.zoho.waf.core.rule.action.Action;
import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.Property;
import com.zoho.waf.core.type.def.HttpResponseDefinition;
import com.zoho.waf.core.type.def.StringDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class HttpResponseRule extends ValueRule {
   private Rule statusRule;
   private Rule headerRule;
   private Rule bodyRule;

   public HttpResponseRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      super(ruleEngineManager, parent, object);
   }

   public HttpResponseRule(RuleEngineManager ruleEngineManager, Rule parent, String name, Object value) throws RuleException {
      super(ruleEngineManager, parent, name, value);
   }

   public HttpResponseRule(RuleEngineManager ruleEngineManager) throws RuleException {
      super(ruleEngineManager);
   }

   @Override
   protected void initComponentRules(DataFormat object) throws RuleException {
      super.initComponentRules(object);

      for (HttpResponseDefinition.HTTP_RESPONSE_COMPONENT component : HttpResponseDefinition.HTTP_RESPONSE_COMPONENT.values()) {
         switch (component) {
            case STATUS:
               this.statusRule = this.initComponentRule(HttpResponseDefinition.HTTP_RESPONSE_COMPONENT.STATUS, object);
               break;
            case HEADER:
               this.headerRule = this.initComponentRule(HttpResponseDefinition.HTTP_RESPONSE_COMPONENT.HEADER, object);
               break;
            case BODY:
               this.bodyRule = this.initComponentRule(HttpResponseDefinition.HTTP_RESPONSE_COMPONENT.BODY, object);
               break;
            default:
               throw new RuntimeException("COMPONENT_NOT_HANDLED : " + component.getName());
         }
      }
   }

   @Override
   public TypeDefinition.TYPE getAssociatedType() {
      return TypeDefinition.TYPE.HTTP_RESPONSE;
   }

   @Override
   public Rule getComponentRule(Component component) {
      if (component instanceof HttpResponseDefinition.HTTP_RESPONSE_COMPONENT) {
         HttpResponseDefinition.HTTP_RESPONSE_COMPONENT httpRequestComponent = (HttpResponseDefinition.HTTP_RESPONSE_COMPONENT)component;
         switch (httpRequestComponent) {
            case STATUS:
               return this.statusRule;
            case HEADER:
               return this.headerRule;
            case BODY:
               return this.bodyRule;
         }
      }

      return null;
   }

   @Override
   public void setComponentRule(Component component, Rule subComponentRule) {
      if (component instanceof HttpResponseDefinition.HTTP_RESPONSE_COMPONENT) {
         HttpResponseDefinition.HTTP_RESPONSE_COMPONENT httpRequestComponent = (HttpResponseDefinition.HTTP_RESPONSE_COMPONENT)component;
         switch (httpRequestComponent) {
            case STATUS:
               this.statusRule = subComponentRule;
               break;
            case HEADER:
               this.headerRule = subComponentRule;
               break;
            case BODY:
               this.bodyRule = subComponentRule;
         }

         this.addComponentRule(httpRequestComponent, subComponentRule);
      }
   }

   @Override
   public DataFormat getData(FormatFactory format) {
      DataFormat ro = super.getData(format);

      for (HttpResponseDefinition.HTTP_RESPONSE_COMPONENT component : HttpResponseDefinition.HTTP_RESPONSE_COMPONENT.values()) {
         switch (component) {
            case STATUS:
               if (this.statusRule != null) {
                  ro.putChildViaFormat(HttpResponseDefinition.HTTP_RESPONSE_COMPONENT.STATUS.getName(), this.statusRule.getData(format));
               }
               break;
            case HEADER:
               if (this.headerRule != null) {
                  ro.putChildViaFormat(HttpResponseDefinition.HTTP_RESPONSE_COMPONENT.HEADER.getName(), this.headerRule.getData(format));
               }
               break;
            case BODY:
               if (this.bodyRule != null) {
                  ro.putChildViaFormat(HttpResponseDefinition.HTTP_RESPONSE_COMPONENT.BODY.getName(), this.bodyRule.getData(format));
               }
         }
      }

      return ro;
   }

   @Override
   public void create() {
      if (this.getReference() instanceof HttpResponseDefinition) {
         HttpResponseDefinition typedef = (HttpResponseDefinition)this.getReference();

         for (Property property : typedef.getProperties().values()) {
            if (property.isAllowedForLearn()) {
               Object propertyObject = typedef.getProperty(property);
               if (propertyObject != null) {
                  Rule propertyRule = this.getRuleEngineManager().getRuleWithLearning(this, propertyObject);
                  this.setPropertyRule(property, propertyRule);
               }
            }
         }

         for (Component component : typedef.getComponents().values()) {
            Object componentValue = typedef.getParsedComponentValue(component).getValue();
            if (componentValue != null) {
               if (component.isAllowedForLearn() && componentValue != null) {
                  Rule componentRule = this.getRuleEngineManager().getRuleWithLearning(this, componentValue);
                  this.setComponentRule(component, componentRule);
               }

               typedef.setValidatedComponentValue(component, componentValue);
            }
         }
      }
   }

   protected static class AbstractBuilder<R extends HttpResponseRule, B extends HttpResponseRule.AbstractBuilder<R, B>> extends ValueRule.AbstractBuilder<R, B> {
      protected AbstractBuilder(R rule) throws RuleException {
         super(rule);
      }

      public B status(Rule statusRule) {
         this.getRule().statusRule = statusRule;
         this.addComponentRule(HttpResponseDefinition.HTTP_RESPONSE_COMPONENT.STATUS, statusRule);
         return this.self();
      }

      public B header(Rule headerRule) {
         this.getRule().headerRule = headerRule;
         this.addComponentRule(HttpResponseDefinition.HTTP_RESPONSE_COMPONENT.HEADER, headerRule);
         return this.self();
      }

      public B body(Rule bodyRule) {
         this.getRule().bodyRule = bodyRule;
         this.addComponentRule(HttpResponseDefinition.HTTP_RESPONSE_COMPONENT.BODY, bodyRule);
         return this.self();
      }

      protected HttpResponseRule getRule() {
         return this.rule;
      }
   }

   public static final class Builder extends HttpResponseRule.AbstractBuilder<HttpResponseRule, HttpResponseRule.Builder> {
      public Builder(RuleEngineManager ruleEngineManager) throws RuleException {
         super(new HttpResponseRule(ruleEngineManager));
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public HttpResponseRule.AbstractBuilder body(Rule var1) {
         return super.body(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public HttpResponseRule.AbstractBuilder header(Rule var1) {
         return super.header(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public HttpResponseRule.AbstractBuilder status(Rule var1) {
         return super.status(var1);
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
