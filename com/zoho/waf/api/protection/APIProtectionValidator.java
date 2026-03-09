package com.zoho.waf.api.protection;

import com.zoho.waf.api.error.APIParseException;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.validator.ValidationResult;
import com.zoho.waf.core.validator.Validator;
import com.zoho.waf.core.validator.error.ValidationException;
import java.util.logging.Logger;

public abstract class APIProtectionValidator extends Validator {
   private static final Logger LOGGER = Logger.getLogger(APIProtectionValidator.class.getName());
   private HttpAPIProtectionRule rule;
   protected HttpAPIDefinition apiDefinition;

   public APIProtectionValidator(HttpAPIProtectionRule rule, HttpAPIDefinition apiDefinition) {
      super(rule);
      this.rule = rule;
      this.apiDefinition = apiDefinition;
      this.result = new ValidationResult(this, false);
   }

   public HttpAPIProtectionRule getProtectionRule() {
      return this.rule;
   }

   public HttpAPIDefinition getApiDefinition() {
      return this.apiDefinition;
   }

   @Override
   public void validate() throws ValidationException, ParseException, RuleException {
      this.result = new ValidationResult(this.rule, false);
      boolean isMatched = this.checkProtection();
      this.result.setMatched(isMatched);
      super.validate();
   }

   public abstract boolean checkProtection() throws APIValidationException, APIParseException, RuleException;
}
