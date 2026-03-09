package com.zoho.waf.core.rule;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.Property;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.type.def.UrlDefinition;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class UrlRule extends ValueRule {
   private Rule schemeRule;
   private Rule domainRule;
   private Rule portRule;
   private Rule pathRule;
   private Rule queryStringRule;
   private Rule fragmentRule;
   private BooleanRule malicious;
   private BooleanRule internal;
   private BooleanRule trusted;

   public UrlRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      super(ruleEngineManager, parent, object);
   }

   public UrlRule(RuleEngineManager ruleEngineManager, Rule parent, String name, Object value) throws RuleException {
      super(ruleEngineManager, parent, name, value);
   }

   public UrlRule(RuleEngineManager ruleEngineManager) throws RuleException {
      super(ruleEngineManager);
   }

   @Override
   protected void initialize(DataFormat object) throws RuleException {
      super.initialize(object);
      this.malicious = this.getBooleanPropertyRule(UrlDefinition.URL_PROPERTY.MALICIOUS, object);
      this.initComponentRules(object);
   }

   @Override
   protected void initComponentRules(DataFormat object) throws RuleException {
      super.initComponentRules(object);

      for (UrlDefinition.URL_COMPONENTS component : UrlDefinition.URL_COMPONENTS.values()) {
         switch (component) {
            case SCHEME:
               this.schemeRule = this.initComponentRule(UrlDefinition.URL_COMPONENTS.SCHEME, object);
               break;
            case DOMAIN:
               this.domainRule = this.initComponentRule(UrlDefinition.URL_COMPONENTS.DOMAIN, object);
               break;
            case PORT:
               this.portRule = this.initComponentRule(UrlDefinition.URL_COMPONENTS.PORT, object);
               break;
            case PATH:
               this.pathRule = this.initComponentRule(UrlDefinition.URL_COMPONENTS.PATH, object);
               break;
            case QUERY_STRING:
               this.queryStringRule = this.initComponentRule(UrlDefinition.URL_COMPONENTS.QUERY_STRING, object);
               break;
            case FRAGMENT:
               this.fragmentRule = this.initComponentRule(UrlDefinition.URL_COMPONENTS.FRAGMENT, object);
               break;
            default:
               throw new RuntimeException("COMPONENT_NOT_HANDLED : " + component.getName());
         }
      }
   }

   @Override
   public TypeDefinition.TYPE getAssociatedType() {
      return TypeDefinition.TYPE.URL;
   }

   @Override
   public Rule getComponentRule(Component component) {
      if (component instanceof UrlDefinition.URL_COMPONENTS) {
         switch ((UrlDefinition.URL_COMPONENTS)component) {
            case SCHEME:
               return this.schemeRule;
            case DOMAIN:
               return this.domainRule;
            case PORT:
               return this.portRule;
            case PATH:
               return this.pathRule;
            case QUERY_STRING:
               return this.queryStringRule;
            case FRAGMENT:
               return this.fragmentRule;
         }
      }

      return null;
   }

   @Override
   public void setComponentRule(Component component, Rule subComponentRule) {
      if (component instanceof UrlDefinition.URL_COMPONENTS) {
         switch ((UrlDefinition.URL_COMPONENTS)component) {
            case SCHEME:
               this.schemeRule = subComponentRule;
            case DOMAIN:
               this.domainRule = subComponentRule;
            case PORT:
               this.portRule = subComponentRule;
            case PATH:
               this.pathRule = subComponentRule;
            case QUERY_STRING:
               this.queryStringRule = subComponentRule;
            case FRAGMENT:
               this.fragmentRule = subComponentRule;
            default:
               this.addComponentRule(component, subComponentRule);
         }
      }
   }

   @Override
   public DataFormat getData(FormatFactory format) {
      DataFormat ro = super.getData(format);

      for (UrlDefinition.URL_COMPONENTS component : UrlDefinition.URL_COMPONENTS.values()) {
         switch (component) {
            case SCHEME:
               if (this.schemeRule != null) {
                  ro.putChildViaFormat(UrlDefinition.URL_COMPONENTS.SCHEME.getName(), this.schemeRule.getData(format));
               }
               break;
            case DOMAIN:
               if (this.domainRule != null) {
                  ro.putChildViaFormat(UrlDefinition.URL_COMPONENTS.DOMAIN.getName(), this.domainRule.getData(format));
               }
               break;
            case PORT:
               if (this.portRule != null) {
                  ro.putChildViaFormat(UrlDefinition.URL_COMPONENTS.PORT.getName(), this.portRule.getData(format));
               }
               break;
            case PATH:
               if (this.pathRule != null) {
                  ro.putChildViaFormat(UrlDefinition.URL_COMPONENTS.PATH.getName(), this.pathRule.getData(format));
               }
               break;
            case QUERY_STRING:
               if (this.queryStringRule != null) {
                  ro.putChildViaFormat(UrlDefinition.URL_COMPONENTS.QUERY_STRING.getName(), this.queryStringRule.getData(format));
               }
               break;
            case FRAGMENT:
               if (this.fragmentRule != null) {
                  ro.putChildViaFormat(UrlDefinition.URL_COMPONENTS.FRAGMENT.getName(), this.fragmentRule.getData(format));
               }
         }
      }

      return ro;
   }

   @Override
   public void create() {
      if (this.getReference() instanceof HttpRequestDefinition) {
         UrlDefinition typedef = (UrlDefinition)this.getReference();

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

   public BooleanRule internal() {
      return this.internal;
   }

   public BooleanRule trusted() {
      return this.trusted;
   }

   public BooleanRule malicious() {
      return this.malicious;
   }

   @Override
   public Rule getPropertyRule(Property property) {
      if (property instanceof UrlDefinition.URL_PROPERTY) {
         UrlDefinition.URL_PROPERTY urlProperty = (UrlDefinition.URL_PROPERTY)property;
         switch (urlProperty) {
            case MALICIOUS:
               return this.malicious;
         }
      }

      return super.getPropertyRule(property);
   }
}
