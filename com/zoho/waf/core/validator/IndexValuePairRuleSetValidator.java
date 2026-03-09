package com.zoho.waf.core.validator;

import com.zoho.waf.core.condition.LogicalExpression;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.IndexValuePairRule;
import com.zoho.waf.core.rule.IndexValuePairRuleSet;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleErrorCode;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.RuleSet;
import com.zoho.waf.core.type.IndexValuePair;
import com.zoho.waf.core.type.def.IndexValuePairDefinition;
import com.zoho.waf.core.validator.error.ValidationException;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public class IndexValuePairRuleSetValidator extends RuleSetValidator {
   private static final Logger LOGGER = Logger.getLogger(IndexValuePairRuleSetValidator.class.getName());
   private IndexValuePairRuleSet indexValuePairRuleSet;
   private IndexValuePairDefinition indexValuePairDef;

   public IndexValuePairRuleSetValidator(RuleSet ruleSet, Object input) {
      super(ruleSet, input);
      this.indexValuePairRuleSet = (IndexValuePairRuleSet)ruleSet;
   }

   @Override
   protected void parse() throws ParseException {
      if (this.input instanceof IndexValuePairDefinition) {
         this.indexValuePairDef = (IndexValuePairDefinition)this.input;
      } else if (this.input instanceof Entry) {
         Entry<Object, Object> entry = (Entry<Object, Object>)this.input;
         this.indexValuePairDef = new IndexValuePair((Integer)entry.getKey(), entry.getValue());
      }
   }

   public IndexValuePairDefinition getParsedObject() throws ParseException {
      if (this.indexValuePairDef == null) {
         this.parse();
      }

      return this.indexValuePairDef;
   }

   @Override
   protected boolean iterateRules() throws ValidationException, ParseException, RuleException {
      LogicalExpression expression = this.indexValuePairRuleSet.getLogicalExpression();
      if (expression != null) {
         return super.iterateRules();
      } else if (this.indexValuePairRuleSet.getRules().isEmpty()) {
         LOGGER.log(Level.WARNING, "IndexValuePairRulset : {0} is Invalid ", this.ruleSet);
         throw new RuleException(RuleErrorCode.INVALID_RULE);
      } else {
         Integer index = this.getParsedObject().getIndex();
         IndexValuePairRule indexValueRule = this.indexValuePairRuleSet.getRule(index);
         return indexValueRule == null ? false : this.checkRule(indexValueRule);
      }
   }

   @Override
   protected boolean validateRule(Rule rule) throws ValidationException, ParseException, RuleException {
      IndexValuePairRule indexValueRule = (IndexValuePairRule)rule;
      if (indexValueRule.getValueRule() != null) {
         ValidationResult result = Validator.validate(indexValueRule.getValueRule(), this.indexValuePairDef.getValue());
         ValidationResult arrayResult = new ValidationResult(indexValueRule, true);
         this.getResult().addCollectionRuleResult(arrayResult);
         return result.isMatched();
      } else {
         return true;
      }
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getParsedObject() throws ParseException {
      return this.getParsedObject();
   }
}
