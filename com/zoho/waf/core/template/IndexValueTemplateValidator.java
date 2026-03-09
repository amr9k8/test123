package com.zoho.waf.core.template;

import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.template.error.TemplateValidationErrorCode;
import com.zoho.waf.core.template.error.TemplateValidationException;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.util.Range;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public abstract class IndexValueTemplateValidator extends TemplateValidator {
   private IndexValueTemplate indexValueTemplate = (IndexValueTemplate)this.template;
   private static final Logger LOGGER = Logger.getLogger(IndexValueTemplateValidator.class.getName());

   public IndexValueTemplateValidator(ValueRule rule, Object input) {
      super(rule, input);
   }

   @Override
   protected boolean compare() throws ValidationException, ParseException, RuleException {
      super.compare();
      Map<Range, TemplateComponent> indexMap = this.indexValueTemplate.getIndexMap();
      if (indexMap != null) {
         for (int i = 0; i < this.computeCollectionSize(); i++) {
            boolean rangeFound = false;

            for (Entry<Range, TemplateComponent> entry : indexMap.entrySet()) {
               if (entry.getKey().contains(i)) {
                  rangeFound = this.validateTemplateValue(this.getObject(i), entry.getValue().getValueRule());
                  break;
               }
            }

            if (!rangeFound) {
               LOGGER.log(Level.SEVERE, "Extra values:{0} found for Indexed Template:{1}", new Object[]{this.getObject(i), this.template.getTemplateName()});
               throw new TemplateValidationException(TemplateValidationErrorCode.TEMPLATE_EXTRA_VALUE_FOUND);
            }
         }
      } else if (this.indexValueTemplate.getHomogenousArrayRule() != null) {
         for (int i = 0; i < this.computeCollectionSize(); i++) {
            this.validateTemplateValue(this.getObject(i), this.indexValueTemplate.getHomogenousArrayRule());
         }
      }

      return true;
   }
}
