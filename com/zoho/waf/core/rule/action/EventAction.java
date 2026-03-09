package com.zoho.waf.core.rule.action;

import com.zoho.waf.core.event.WAFOrgEvent;
import com.zoho.waf.core.event.rule.WAFHttpRequestRuleEvent;
import com.zoho.waf.core.rule.HttpRequestRule;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.validator.ValidationResult;
import com.zoho.waf.util.error.GeneralException;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.logging.Level;
import java.util.logging.Logger;

public class EventAction extends Action {
   private static final Logger LOGGER = Logger.getLogger(EventAction.class.getName());

   public EventAction(DataFormat ro) {
      super(ro);
   }

   @Override
   public void doAction(Object input, Rule rule, ValidationResult result) throws GeneralException {
      if (input instanceof TypeDefinition && rule instanceof ValueRule) {
         TypeDefinition inputDef = (TypeDefinition)input;
         ValueRule inputRule = (ValueRule)rule;
         WAFOrgEvent event = null;
         switch (inputRule.getAssociatedType()) {
            case HTTP_REQUEST:
               event = new WAFHttpRequestRuleEvent(inputDef, (HttpRequestRule)inputRule, result);
            default:
               if (event != null) {
                  boolean added = this.pushEvent(event);
                  if (!added) {
                     LOGGER.log(Level.SEVERE, "Failed to add an event \"{0}\" to queue", event.getData(FormatFactory.JSON).getOriginal());
                  }
               }
         }
      }
   }

   protected boolean pushEvent(WAFOrgEvent event) {
      return true;
   }

   @Override
   public Action.ACTION_TYPE getType() {
      return Action.ACTION_TYPE.EVENT;
   }
}
