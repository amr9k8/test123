package com.zoho.waf.core.template;

import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.template.error.TemplateValidationErrorCode;
import com.zoho.waf.core.template.error.TemplateValidationException;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.util.StringOrPatternKeyMap;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;

public abstract class KeyValueTemplateValidator extends TemplateValidator {
   private KeyValueTemplate keyValueTemplate = (KeyValueTemplate)this.template;
   private static final Logger LOGGER = Logger.getLogger(KeyValueTemplateValidator.class.getName());

   public KeyValueTemplateValidator(ValueRule rule, Object input) {
      super(rule, input);
   }

   @Override
   protected boolean compare() throws ValidationException, ParseException, RuleException {
      super.compare();
      TreeSet<String> mandatoryKeys = new TreeSet<>();
      StringOrPatternKeyMap<String, TemplateComponent> keyValueMap = this.keyValueTemplate.getKeyValueMap();

      for (String key : this.getKeys()) {
         TemplateComponent component;
         if ((component = keyValueMap.get(key)) == null) {
            LOGGER.log(Level.SEVERE, "Extra key for Template:{0},key:{1}", new Object[]{this.template.getTemplateName(), key});
            throw new TemplateValidationException(TemplateValidationErrorCode.TEMPLATE_EXTRA_KEY);
         }

         this.validateTemplateValue(this.getObject(key), component.getValueRule());
         if (component.isMandatory()) {
            mandatoryKeys.add(key);
         }
      }

      if (this.keyValueTemplate.getMandatoryKeys() != null && !mandatoryKeys.equals(this.keyValueTemplate.getMandatoryKeys())) {
         LOGGER.log(Level.SEVERE, "Missing mandatory key for {0} Template", this.template.getTemplateName());
         throw new TemplateValidationException(TemplateValidationErrorCode.TEMPLATE_MISSING_MANDATOR_KEY);
      } else {
         return true;
      }
   }

   protected abstract Set<String> getKeys();
}
