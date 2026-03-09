package com.zoho.waf.core.validator;

import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.ArrayRule;
import com.zoho.waf.core.rule.CollectionInputRule;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.type.IndexValuePair;
import com.zoho.waf.core.validator.error.ValidationException;
import java.util.Collection;

public class ArrayValidator extends CollectionInputValidator {
   private Object[] arrayObject = null;
   ArrayRule arrayCollectionRule;

   public ArrayValidator(CollectionInputRule rule, Object input) {
      super(rule, input);
      this.arrayCollectionRule = (ArrayRule)rule;
   }

   @Override
   protected void parse() throws ParseException {
      if (this.input instanceof Object[]) {
         this.arrayObject = (Object[])this.input;
      } else if (this.input instanceof Collection) {
         this.arrayObject = ((Collection)this.input).toArray();
      }
   }

   public Object[] getStringArray() throws ParseException {
      if (this.arrayObject == null) {
         this.parse();
      }

      return this.arrayObject;
   }

   @Override
   protected Object getParsedObject() throws ParseException {
      return this.getStringArray();
   }

   @Override
   protected int computeCollectionSize() throws ParseException {
      return this.getStringArray().length;
   }

   @Override
   protected boolean iterateCollection() throws ValidationException, ParseException, RuleException {
      boolean isMatched = false;

      for (int index = 0; index < this.getCollectionSize(); index++) {
         Object object = this.getObject(index);
         IndexValuePair entry = new IndexValuePair(index, object);
         isMatched = this.validateObject(entry);
         if (this.isValidMatch(isMatched)) {
            return isMatched;
         }
      }

      return isMatched;
   }

   protected Object getObject(Integer index) {
      return this.arrayObject[index];
   }
}
