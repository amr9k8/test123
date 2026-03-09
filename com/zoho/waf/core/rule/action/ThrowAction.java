package com.zoho.waf.core.rule.action;

import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.validator.ValidationResult;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.core.validator.error.ValidatorErrorCode;
import com.zoho.waf.util.format.DataFormat;

public abstract class ThrowAction extends Action {
   public ThrowAction() {
   }

   public ThrowAction(DataFormat ro) {
      super(ro);
   }

   public ThrowAction(String name, String description, boolean matchCriteria) {
      super(name, description, matchCriteria);
   }

   @Override
   public void doAction(Object input, Rule rule, ValidationResult result) throws ValidationException {
      throw new ValidationException(ValidatorErrorCode.ERROR_INVALID_INPUT).setValidationResult(result);
   }
}
