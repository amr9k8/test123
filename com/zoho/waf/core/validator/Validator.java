package com.zoho.waf.core.validator;

import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.validator.error.ValidationException;

public abstract class Validator {
   protected Rule rule;
   protected ValidationResult result;

   public Validator(Rule rule) {
      this.rule = rule;
   }

   public Rule getRule() {
      return this.rule;
   }

   public void setRule(Rule rule) {
      this.rule = rule;
   }

   public void validate() throws ValidationException, ParseException, RuleException {
      this.validateAction();
   }

   public void validateAction() throws ValidationException {
   }

   public ValidationResult getResult() {
      return this.result;
   }

   public static ValidationResult validate(Rule rule, Object input) throws ValidationException, ParseException, RuleException {
      Validator validator = rule.getRuleEngineManager().getValidatorInstance(rule, input);
      validator.validate();
      return validator.getResult();
   }
}
