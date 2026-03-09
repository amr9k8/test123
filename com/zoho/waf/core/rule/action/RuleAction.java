package com.zoho.waf.core.rule.action;

import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleEngineManager;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.validator.ValidationResult;
import com.zoho.waf.core.validator.Validator;
import com.zoho.waf.util.error.GeneralException;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class RuleAction extends Action {
   public static final String RULE = "RULE";
   protected Rule rule;

   public RuleAction(RuleEngineManager ruleEngineManager, DataFormat ro) throws RuleException {
      super(ro);
      this.rule = ruleEngineManager.getRuleInstance(ro.getFirstChildAsFormat("RULE"));
   }

   @Override
   public void doAction(Object input, Rule rule, ValidationResult result) throws GeneralException {
      Validator.validate(this.rule, input);
   }

   @Override
   public Action.ACTION_TYPE getType() {
      return Action.ACTION_TYPE.RULE;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = super.getData(formatter);
      ro.putChildViaFormat("RULE", this.rule.getData(formatter));
      return ro;
   }
}
