package com.zoho.waf.api.protection;

import com.zoho.waf.api.auth.AuthenticateAPI;
import com.zoho.waf.api.auth.AuthorizationProvider;
import com.zoho.waf.api.auth.AuthorizationProviderRegistry;
import com.zoho.waf.api.http.WAFAppHttpAPI;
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

public class AuthorizationValidator extends Validator {
   public static final Logger LOGGER = Logger.getLogger(AuthorizationValidator.class.getName());
   private AuthorizationRule authorizationRule;
   private AuthenticateAPI input;
   private WAFAppHttpAPI httpAPI;

   public AuthorizationValidator(Rule rule, Object input, WAFAppHttpAPI httpAPI) {
      super(rule);
      this.authorizationRule = (AuthorizationRule)rule;
      this.input = (AuthenticateAPI)input;
      this.httpAPI = httpAPI;
   }

   @Override
   public void validate() throws ValidationException, ParseException, RuleException {
      this.result = new ValidationResult(this.authorizationRule, false);
      AuthorizationProvider provider = AuthorizationProviderRegistry.getAuthorizationProvider(this.authorizationRule.getAuthorizationProvider());
      boolean isAuthorized = provider.authorize(this.authorizationRule, this.input, this.httpAPI);
      this.result.setMatched(isAuthorized);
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
