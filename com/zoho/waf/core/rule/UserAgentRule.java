package com.zoho.waf.core.rule;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.Useragent;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.type.def.UseragentDefinition;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.logging.Level;
import java.util.logging.Logger;

public class UserAgentRule extends ValueRule {
   private static final Logger LOGGER = Logger.getLogger(UserAgentRule.class.getName());
   private Rule deviceNameRule;
   private Rule deviceTypeRule;
   private Rule osNameRule;
   private Rule osMajorVersionRule;
   private Rule osMinorVersionRule;
   private Rule browserNameRule;
   private Rule browserMajorVersionRule;
   private Rule browserMinorVersionRule;

   public UserAgentRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      super(ruleEngineManager, parent, object);
   }

   @Override
   protected void initComponentRules(DataFormat object) throws RuleException {
      super.initComponentRules(object);
      this.deviceNameRule = this.initComponentRule(UseragentDefinition.USERAGENT_COMPONENT.DEVICE_NAME, object);
      this.deviceTypeRule = this.initComponentRule(UseragentDefinition.USERAGENT_COMPONENT.DEVICE_TYPE, object);
      this.osNameRule = this.initComponentRule(UseragentDefinition.USERAGENT_COMPONENT.OS_NAME, object);
      this.osMajorVersionRule = this.initComponentRule(UseragentDefinition.USERAGENT_COMPONENT.OS_MAJOR_VERSION, object);
      this.osMinorVersionRule = this.initComponentRule(UseragentDefinition.USERAGENT_COMPONENT.OS_MINOR_VERSION, object);
      this.browserNameRule = this.initComponentRule(UseragentDefinition.USERAGENT_COMPONENT.BROWSER_NAME, object);
      this.browserMajorVersionRule = this.initComponentRule(UseragentDefinition.USERAGENT_COMPONENT.BROWSER_MAJOR_VERSION, object);
      this.browserMinorVersionRule = this.initComponentRule(UseragentDefinition.USERAGENT_COMPONENT.BROWSER_MINOR_VERSION, object);
   }

   @Override
   public Rule getComponentRule(Component component) {
      if (component instanceof UseragentDefinition.USERAGENT_COMPONENT) {
         UseragentDefinition.USERAGENT_COMPONENT uaComponent = (UseragentDefinition.USERAGENT_COMPONENT)component;
         switch (uaComponent) {
            case DEVICE_NAME:
               return this.deviceNameRule;
            case DEVICE_TYPE:
               return this.deviceTypeRule;
            case OS_NAME:
               return this.osNameRule;
            case OS_MAJOR_VERSION:
               return this.osMajorVersionRule;
            case OS_MINOR_VERSION:
               return this.osMinorVersionRule;
            case BROWSER_NAME:
               return this.browserNameRule;
            case BROWSER_MAJOR_VERSION:
               return this.browserMajorVersionRule;
            case BROWSER_MINOR_VERSION:
               return this.browserMinorVersionRule;
         }
      }

      return null;
   }

   @Override
   public void setComponentRule(Component component, Rule subComponentRule) {
      if (component instanceof UseragentDefinition.USERAGENT_COMPONENT) {
         UseragentDefinition.USERAGENT_COMPONENT uaComponent = (UseragentDefinition.USERAGENT_COMPONENT)component;
         switch (uaComponent) {
            case DEVICE_NAME:
               this.deviceNameRule = subComponentRule;
               break;
            case DEVICE_TYPE:
               this.deviceTypeRule = subComponentRule;
               break;
            case OS_NAME:
               this.osNameRule = subComponentRule;
               break;
            case OS_MAJOR_VERSION:
               this.osMajorVersionRule = subComponentRule;
               break;
            case OS_MINOR_VERSION:
               this.osMinorVersionRule = subComponentRule;
               break;
            case BROWSER_NAME:
               this.browserNameRule = subComponentRule;
               break;
            case BROWSER_MAJOR_VERSION:
               this.browserMajorVersionRule = subComponentRule;
               break;
            case BROWSER_MINOR_VERSION:
               this.browserMinorVersionRule = subComponentRule;
         }

         this.addComponentRule(uaComponent, subComponentRule);
      }
   }

   @Override
   void initReference(Object reference) throws RuleException {
      if (this.getOperator() != null && reference instanceof String) {
         String referenceStr = (String)reference;
         super.checkReferenceValue(referenceStr);
         String[] referenceValues = StringUtil.toLowerCase(referenceStr).split(":");
         if (referenceValues.length != 8) {
            LOGGER.log(Level.SEVERE, "Invalid useragent referenced. Operator: {0}, Reference: {1}", new Object[]{this.getOperator(), this.getReference()});
            throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
         }

         this.setReference(
            new Useragent(
               referenceValues[0],
               referenceValues[1],
               referenceValues[2],
               Integer.parseInt(referenceValues[3]),
               Integer.parseInt(referenceValues[4]),
               referenceValues[5],
               Integer.parseInt(referenceValues[6]),
               Integer.parseInt(referenceValues[7])
            )
         );
      } else {
         super.initReference(reference);
      }
   }

   @Override
   public TypeDefinition.TYPE getAssociatedType() {
      return TypeDefinition.TYPE.USERAGENT;
   }

   public Rule getDeviceNameRule() {
      return this.deviceNameRule;
   }

   public Rule getDeviceTypeRule() {
      return this.deviceTypeRule;
   }

   public Rule getOsNameRule() {
      return this.osNameRule;
   }

   public Rule getOsMajorVersionRule() {
      return this.osMajorVersionRule;
   }

   public Rule getOsMinorVersionRule() {
      return this.osMinorVersionRule;
   }

   public Rule getBrowserNameRule() {
      return this.browserNameRule;
   }

   public Rule getBrowserMajorVersionRule() {
      return this.browserMajorVersionRule;
   }

   public Rule getBrowserMinorVersionRule() {
      return this.browserMinorVersionRule;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat object = super.getData(formatter);
      Object ref = this.getReference();
      if (ref != null && ref instanceof Useragent) {
         Useragent useragentRef = (Useragent)ref;
         object.put("REFERENCE", useragentRef.toString());
      }

      for (UseragentDefinition.USERAGENT_COMPONENT component : UseragentDefinition.USERAGENT_COMPONENT.values()) {
         switch (component) {
            case DEVICE_NAME:
               if (this.deviceNameRule != null) {
                  object.putChildViaFormat(UseragentDefinition.USERAGENT_COMPONENT.DEVICE_NAME.getName(), this.deviceNameRule.getData(formatter));
               }
               break;
            case DEVICE_TYPE:
               if (this.deviceTypeRule != null) {
                  object.putChildViaFormat(UseragentDefinition.USERAGENT_COMPONENT.DEVICE_TYPE.getName(), this.deviceTypeRule.getData(formatter));
               }
               break;
            case OS_NAME:
               if (this.osNameRule != null) {
                  object.putChildViaFormat(UseragentDefinition.USERAGENT_COMPONENT.OS_NAME.getName(), this.osNameRule.getData(formatter));
               }
               break;
            case OS_MAJOR_VERSION:
               if (this.osMajorVersionRule != null) {
                  object.putChildViaFormat(UseragentDefinition.USERAGENT_COMPONENT.OS_MAJOR_VERSION.getName(), this.osMajorVersionRule.getData(formatter));
               }
               break;
            case OS_MINOR_VERSION:
               if (this.osMinorVersionRule != null) {
                  object.putChildViaFormat(UseragentDefinition.USERAGENT_COMPONENT.OS_MINOR_VERSION.getName(), this.osMinorVersionRule.getData(formatter));
               }
               break;
            case BROWSER_NAME:
               if (this.browserNameRule != null) {
                  object.putChildViaFormat(UseragentDefinition.USERAGENT_COMPONENT.BROWSER_NAME.getName(), this.browserNameRule.getData(formatter));
               }
               break;
            case BROWSER_MAJOR_VERSION:
               if (this.browserMajorVersionRule != null) {
                  object.putChildViaFormat(
                     UseragentDefinition.USERAGENT_COMPONENT.BROWSER_MAJOR_VERSION.getName(), this.browserMajorVersionRule.getData(formatter)
                  );
               }
               break;
            case BROWSER_MINOR_VERSION:
               if (this.browserMinorVersionRule != null) {
                  object.putChildViaFormat(
                     UseragentDefinition.USERAGENT_COMPONENT.BROWSER_MINOR_VERSION.getName(), this.browserMinorVersionRule.getData(formatter)
                  );
               }
         }
      }

      return object;
   }
}
