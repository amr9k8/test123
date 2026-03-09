package com.zoho.waf.core.validator;

import com.zoho.waf.core.parser.CsvParser;
import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.CSVRule;
import com.zoho.waf.core.rule.CollectionInputRule;
import com.zoho.waf.core.rule.KeyValuePairRule;
import com.zoho.waf.core.rule.KeyValuePairRuleSet;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.validator.error.ValidationException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class CSVValidator extends CollectionInputValidator {
   private CSVRule csvRule;
   List<String[]> records;

   public CSVValidator(CollectionInputRule rule, Object input) {
      super(rule, input);
      this.csvRule = (CSVRule)rule;
   }

   @Override
   protected void parse() throws ParseException {
      if (this.input instanceof String) {
         try {
            CsvParser csvParser = (CsvParser)this.rule.getRuleEngineManager().getParserInstance(TypeDefinition.TYPE.CSV, (String)this.input).parse();
            this.records = csvParser.getRecords();
         } catch (Exception var2) {
            throw new ParseException(ParseErrorCode.ERROR_INPUT_PARSING_FAILED).setCause(var2);
         }
      }
   }

   private List<String[]> getRecords() throws ParseException {
      if (this.records == null) {
         this.parse();
      }

      return this.records;
   }

   @Override
   protected int computeCollectionSize() throws ParseException {
      return this.getRecords().size();
   }

   @Override
   public Object getParsedObject() throws ParseException {
      return this.getRecords();
   }

   @Override
   protected boolean iterateCollection() throws ValidationException, ParseException, RuleException {
      if (this.getRecords() != null && !this.records.isEmpty()) {
         List<ValueRule> valueRules = null;
         Set<KeyValuePairRule> keyValueRules = new HashSet<>();
         KeyValuePairRuleSet keyValuePairPolicy = null;
         if (this.csvRule.getItemRule() instanceof KeyValuePairRule) {
            keyValueRules.add((KeyValuePairRule)this.csvRule.getItemRule());
         } else {
            keyValuePairPolicy = (KeyValuePairRuleSet)this.csvRule.getItemRule();
            keyValueRules.addAll(keyValuePairPolicy.getDynamicRules());
         }

         valueRules = this.findMatchedValueRules(keyValuePairPolicy, keyValueRules);
         if (valueRules.size() != this.records.get(0).length) {
            return false;
         }

         for (int i = 1; i < this.records.size(); i++) {
            for (int j = 0; j < valueRules.size(); j++) {
               if (!Validator.validate(valueRules.get(j), this.records.get(i)[j]).isMatched()) {
                  return false;
               }
            }
         }
      }

      return true;
   }

   private List<ValueRule> findMatchedValueRules(KeyValuePairRuleSet keyValuePairPolicy, Set<KeyValuePairRule> keyValueRules) throws ValidationException, ParseException, RuleException {
      List<ValueRule> valueRules = new ArrayList<>();
      String[] headerList = this.records.get(0);

      for (int i = 0; i < headerList.length; i++) {
         if (keyValuePairPolicy != null && keyValuePairPolicy.getRule(headerList[i]) != null) {
            KeyValuePairRule keyValueRule = keyValuePairPolicy.getRule(headerList[i]);
            valueRules.add((ValueRule)keyValueRule.getValueRule());
         } else {
            for (KeyValuePairRule keyValueRule : keyValueRules) {
               if (Validator.validate(keyValueRule.getKeyRule(), headerList[i]).isMatched()) {
                  valueRules.add((ValueRule)keyValueRule.getValueRule());
                  break;
               }
            }
         }
      }

      return valueRules;
   }
}
