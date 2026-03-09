package com.zoho.waf.api.protection;

import com.zoho.waf.api.auth.AuthenticateAPI;
import com.zoho.waf.api.auth.AuthenticationProvider;
import com.zoho.waf.api.auth.AuthenticationProviderRegistry;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.action.Action;
import com.zoho.waf.core.validator.ValidationResult;
import com.zoho.waf.core.validator.Validator;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.core.validator.error.ValidatorErrorCode;
import com.zoho.waf.util.error.GeneralException;
import java.util.List;
import java.util.logging.Logger;

public class AuthenticationValidator extends Validator {
   public static final Logger LOGGER = Logger.getLogger(AuthenticationValidator.class.getName());
   private AuthenticationRule authenticationRule;
   private AuthenticateAPI input;

   public AuthenticationValidator(Rule rule, Object input) {
      super(rule);
      this.authenticationRule = (AuthenticationRule)rule;
      this.input = (AuthenticateAPI)input;
   }

   @Override
   public void validate() throws ValidationException, ParseException, RuleException {
      this.result = new ValidationResult(this.authenticationRule, false);
      AuthenticationProvider provider = AuthenticationProviderRegistry.getAuthenticationProvider(this.authenticationRule.getAuthenticationProvider());
      boolean isMatched = provider.authenticate(this.authenticationRule, this.input);
      if (isMatched || AuthenticationRule.AUTH_MODE.REQUIRED != this.authenticationRule.getAuthMode()) {
         this.result.setMatched(true);
      }

      super.validate();
   }

   @Override
   public void validateAction() throws ValidationException {
      if (this.rule.getActions() != null) {
         List<Action> actions;
         if (this.result.isMatched()) {
            actions = this.rule.getTrueActions();
         } else {
            actions = this.rule.getFalseActions();
         }

         for (Action action : actions) {
            try {
               action.doAction(this.input, this.rule, this.result);
            } catch (GeneralException var5) {
               throw new ValidationException(ValidatorErrorCode.ERROR_VALIDATION_ACTION).setCause(var5);
            }
         }
      }
   }
}
