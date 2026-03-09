package com.zoho.waf.old.validator;

import com.zoho.waf.old.rule.Rule;
import java.util.logging.Level;
import java.util.logging.Logger;

public class BooleanValidator extends ValueValidator {
   private static final Logger LOGGER = Logger.getLogger(BooleanValidator.class.getName());

   public BooleanValidator(Object input, Rule rule, CleanResult result) {
      super(input, rule, result);
   }

   @Override
   protected boolean compare(CleanResult cleanResult) throws ValidationException {
      Object input = cleanResult.getParsedObject();
      if (input instanceof Boolean) {
         cleanResult.setParsedObject((Boolean)input);
      } else {
         String inputString = input.toString();
         if ("true".equalsIgnoreCase(inputString)) {
            cleanResult.setParsedObject(true);
         } else {
            if (!"false".equalsIgnoreCase(inputString)) {
               String rulename = this.rule.getName() != null ? "for name=\"" + this.rule.getName() + "\"" : "";
               LOGGER.log(Level.SEVERE, " passed value =\"{0}\" {1} not a boolean value", new Object[]{cleanResult.getMaskedValue(), rulename});
               throw new ValidationException(ValidatorErrorCode.ERROR_INPUT_TYPE_NOT_MATCHED, new Object[]{cleanResult.getMaskedValue(), rulename}, cleanResult);
            }

            cleanResult.setParsedObject(false);
         }
      }

      return true;
   }
}
