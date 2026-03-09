package com.zoho.waf.core.rule;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.type.def.ZLogsBaseDefinition;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class ZLogsBaseRule extends ValueRule {
   private Rule logTypeRule;
   private Rule customFieldRule;

   public ZLogsBaseRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      super(ruleEngineManager, parent, object);
   }

   @Override
   protected void initComponentRules(DataFormat object) throws RuleException {
      super.initComponentRules(object);
      this.logTypeRule = this.initComponentRule(ZLogsBaseDefinition.ZLOGS_BASE_COMPONENT.LOG_TYPE, object);
      this.customFieldRule = this.initComponentRule(ZLogsBaseDefinition.ZLOGS_BASE_COMPONENT.CUSTOM, object);
   }

   @Override
   public void setComponentRule(Component component, Rule subComponentRule) {
      if (component instanceof ZLogsBaseDefinition.ZLOGS_BASE_COMPONENT) {
         ZLogsBaseDefinition.ZLOGS_BASE_COMPONENT coordCompoennt = (ZLogsBaseDefinition.ZLOGS_BASE_COMPONENT)component;
         switch (coordCompoennt) {
            case LOG_TYPE:
               this.logTypeRule = subComponentRule;
               break;
            case CUSTOM:
               this.customFieldRule = subComponentRule;
         }

         this.addComponentRule(coordCompoennt, subComponentRule);
      }
   }

   @Override
   public Rule getComponentRule(Component component) {
      if (component instanceof ZLogsBaseDefinition.ZLOGS_BASE_COMPONENT) {
         ZLogsBaseDefinition.ZLOGS_BASE_COMPONENT coordCompoennt = (ZLogsBaseDefinition.ZLOGS_BASE_COMPONENT)component;
         switch (coordCompoennt) {
            case LOG_TYPE:
               return this.logTypeRule;
            case CUSTOM:
               return this.customFieldRule;
         }
      }

      return null;
   }

   @Override
   public TypeDefinition.TYPE getAssociatedType() {
      return TypeDefinition.TYPE.ZLOGS_BASE;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat representationObject = super.getData(formatter);

      for (ZLogsBaseDefinition.ZLOGS_BASE_COMPONENT component : ZLogsBaseDefinition.ZLOGS_BASE_COMPONENT.values()) {
         switch (component) {
            case LOG_TYPE:
               if (this.logTypeRule != null) {
                  representationObject.putChildViaFormat(ZLogsBaseDefinition.ZLOGS_BASE_COMPONENT.LOG_TYPE.getName(), this.logTypeRule.getData(formatter));
               }
               break;
            case CUSTOM:
               if (this.customFieldRule != null) {
                  representationObject.putChildViaFormat(ZLogsBaseDefinition.ZLOGS_BASE_COMPONENT.CUSTOM.getName(), this.customFieldRule.getData(formatter));
               }
         }
      }

      return representationObject;
   }
}
