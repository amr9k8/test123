package com.zoho.waf.core.template;

import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.template.error.TemplateValidationErrorCode;
import com.zoho.waf.core.template.error.TemplateValidationException;
import com.zoho.waf.core.validator.ValidationResult;
import com.zoho.waf.core.validator.Validator;
import com.zoho.waf.core.validator.ValueValidator;
import com.zoho.waf.core.validator.error.ValidationException;
import java.util.logging.Level;
import java.util.logging.Logger;

public abstract class TemplateValidator extends ValueValidator {
   public Template template = this.valueRule.getRuleEngineManager().getTemplate(this.valueRule.getReference().toString());
   private static final Logger LOGGER = Logger.getLogger(TemplateValidator.class.getName());

   public TemplateValidator(ValueRule rule, Object input) {
      super(rule, input);
   }

   @Override
   protected boolean compare() throws ValidationException, ParseException, RuleException {
      if (this.computeCollectionSize() > this.template.getMaxSize()) {
         LOGGER.log(Level.SEVERE, "Extra values found for Indexed Template:{0}", this.template.getTemplateName());
         throw new TemplateValidationException(TemplateValidationErrorCode.TEMPLATE_EXTRA_VALUE_FOUND);
      } else {
         return true;
      }
   }

   protected boolean validateTemplateValue(Object object, Rule rule) throws TemplateValidationException, RuleException {
      if (rule != null) {
         ValidationResult result;
         try {
            result = Validator.validate(rule, object);
         } catch (ParseException var5) {
            LOGGER.log(
               Level.SEVERE, "Template value Parsing failed. Template Name:{0}, Input Object:{1}", new Object[]{this.template.getTemplateName(), object}
            );
            throw new TemplateValidationException(TemplateValidationErrorCode.TEMPLATE_COMPONENT_VALUE_PARSING_FAILED, var5);
         } catch (ValidationException var6) {
            LOGGER.log(
               Level.SEVERE, "Template value Validation failed. Template Name:{0}, Input Object:{1}", new Object[]{this.template.getTemplateName(), object}
            );
            throw new TemplateValidationException(TemplateValidationErrorCode.TEMPLATE_COMPONENT_INVALID_VALUE, var6);
         }

         if (!result.isMatched()) {
            LOGGER.log(Level.SEVERE, "Invalid Template Value. Template Name:{0}, Input Object:{1}", new Object[]{this.template.getTemplateName(), object});
            throw new TemplateValidationException(TemplateValidationErrorCode.TEMPLATE_COMPONENT_INVALID_VALUE);
         }
      }

      return true;
   }

   public Template getTemplate() {
      return this.template;
   }

   protected abstract int computeCollectionSize() throws ParseException;

   protected abstract Object getObject(Object var1);
}
