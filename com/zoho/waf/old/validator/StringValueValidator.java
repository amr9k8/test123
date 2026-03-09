package com.zoho.waf.old.validator;

import com.zoho.waf.old.rule.Rule;
import com.zoho.waf.old.rule.RuleException;
import com.zoho.waf.old.rule.StringValueRule;
import com.zoho.waf.old.rule.policy.RegexpPolicy;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public class StringValueValidator extends ValueValidator {
   private static final Logger LOGGER = Logger.getLogger(StringValueValidator.class.getName());
   StringValueRule stringValueRule;

   public StringValueValidator(Object input, Rule rule, CleanResult result) {
      super(input, rule, result);
      this.stringValueRule = (StringValueRule)rule;
   }

   @Override
   public boolean compare(CleanResult result) throws ValidationException, RuleException, ParseException {
      Object input = result.getParsedObject();
      boolean match = super.compare(result);
      if (match) {
         return match;
      } else {
         String value = input.toString();
         if (this.stringValueRule.getRegex() == null && this.stringValueRule.getRegexNameList() == null && this.stringValueRule.getRegexPatternList() == null) {
            return false;
         } else if (this.stringValueRule.getRegex() != null && this.compareRegex(this.stringValueRule.getRegex(), value)) {
            return true;
         } else {
            if (this.stringValueRule.getRegexNameList() != null) {
               for (String regexname : this.stringValueRule.getRegexNameList()) {
                  RegexpPolicy regexRule = this.stringValueRule.getPatternRule(regexname);
                  if (regexRule != null) {
                     Pattern pattern = regexRule.getPattern();
                     if (this.compareRegex(pattern, value)) {
                        return true;
                     }
                  }
               }
            }

            if (this.stringValueRule.getRegexPatternList() != null) {
               for (Pattern pattern : this.stringValueRule.getRegexPatternList()) {
                  if (this.compareRegex(pattern, value)) {
                     return true;
                  }
               }
            }

            throw new ValidationException(ValidatorErrorCode.ERROR_INPUT_PATTERN_NOT_MATCHED, new Object[]{result.getMaskedValue()}, result);
         }
      }
   }

   private boolean compareRegex(Pattern regex, String value) {
      return this.stringValueRule.getOperator().compare(value, regex);
   }

   private String getPattern() {
      StringBuilder sb = new StringBuilder();
      if (this.stringValueRule.getRegex() != null) {
         sb.append(this.stringValueRule.getRegex().toString()).append(", ");
      }

      if (this.stringValueRule.getRegexNameList() != null) {
         for (String regexname : this.stringValueRule.getRegexNameList()) {
            RegexpPolicy regexRule = this.stringValueRule.getPatternRule(regexname);
            if (regexRule != null) {
               sb.append(regexRule.getPattern().toString()).append(", ");
            }
         }
      }

      if (this.stringValueRule.getRegexPatternList() != null) {
         for (Pattern regexPattern : this.stringValueRule.getRegexPatternList()) {
            if (regexPattern != null) {
               sb.append(regexPattern.toString()).append(", ");
            }
         }
      }

      return sb.toString();
   }
}
