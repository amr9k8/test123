package com.zoho.waf.core.validator;

import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.CollectionInputRule;
import com.zoho.waf.core.rule.MapCollectionRule;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.type.KeyValuePair;
import com.zoho.waf.core.validator.error.ValidationException;
import java.util.Map;
import java.util.Set;

public class MapValidator extends CollectionInputValidator {
   private Map<Object, Object> map;
   MapCollectionRule mapCollectionRule;

   public MapValidator(CollectionInputRule rule, Object input) {
      super(rule, input);
      this.mapCollectionRule = (MapCollectionRule)rule;
   }

   @Override
   protected void parse() throws ParseException {
      if (this.input instanceof Map) {
         this.map = (Map<Object, Object>)this.input;
      }
   }

   @Override
   protected Object getParsedObject() throws ParseException {
      return this.getMap();
   }

   public Map<Object, Object> getMap() throws ParseException {
      if (this.map == null) {
         this.parse();
      }

      return this.map;
   }

   @Override
   protected int computeCollectionSize() throws ParseException {
      return this.getMap().size();
   }

   @Override
   protected boolean iterateCollection() throws ValidationException, ParseException, RuleException {
      boolean isMatched = false;
      if (this.getCollectionSize() > 0) {
         for (Object key : this.getKeys()) {
            Object object = this.getObject(key);
            KeyValuePair entry = new KeyValuePair(key, object);
            isMatched = this.validateObject(entry);
            if (this.isValidMatch(isMatched)) {
               return isMatched;
            }
         }
      }

      return isMatched;
   }

   protected Set<?> getKeys() {
      return this.map.keySet();
   }

   protected Object getObject(Object key) {
      return this.map.get(key);
   }
}
