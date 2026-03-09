package com.zoho.waf.core.rule;

import com.zoho.waf.core.rule.transformer.Transformer;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.Collection;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CollectionInputRule extends ValueRule {
   private static final Logger LOGGER = Logger.getLogger(CollectionInputRule.class.getName());
   public static final String ITEM = "ITEM";
   private static final String MAX_SIZE = "MAX_SIZE";
   private static final String RESOURCE_NAME = "wcollectioninputrule";
   private static final int DEFAULT_LIMIT = 10;
   protected int maxSize;
   protected Rule itemRule;

   public CollectionInputRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      super(ruleEngineManager, parent, object);
   }

   public CollectionInputRule(RuleEngineManager ruleEngineManager, Rule parent, String name, Object object) throws RuleException {
      super(ruleEngineManager, parent, name, object);
      this.initDefaultMaxSize();
   }

   @Override
   public void initialize(DataFormat data) throws RuleException {
      super.initialize(data);
      Object maxSizeObj = data.get("MAX_SIZE");
      if (WAFCommonUtil.isValid(maxSizeObj)) {
         this.maxSize = maxSizeObj instanceof Integer ? (Integer)maxSizeObj : Integer.parseInt((String)maxSizeObj);
      } else {
         this.initDefaultMaxSize();
      }

      DataFormat itemRO = data.getFirstChildAsFormat("ITEM");
      if (itemRO != null) {
         this.itemRule = this.getRuleEngineManager().getRuleInstance(this, itemRO);
      }

      if (this.getTransformer() != null && !this.getTransformer().getTransformerType().equals(Transformer.TRANSFORMER_TYPE.SPLIT)) {
         LOGGER.log(
            Level.SEVERE,
            "Invalid Transformer:{0} configured for collectionInputRule,  Only Split Transformers must be configured for Collection Input Rule ",
            new Object[]{this.getTransformer().getTransformerType()}
         );
         throw new RuleException(RuleErrorCode.INVALID_TRANSFORMER_TYPE);
      }
   }

   private void initDefaultMaxSize() {
      this.maxSize = this.getValidationMode() == VALIDATION_MODE.MATCH ? 10 : -1;
   }

   public int getMaxSize() {
      return this.maxSize;
   }

   public Rule getItemRule() {
      return this.itemRule;
   }

   @Override
   public TypeDefinition.TYPE getAssociatedType() {
      return TypeDefinition.TYPE.COLLECTION;
   }

   @Override
   public void create() throws RuleException {
      if (this.getReference() instanceof Collection) {
         Collection<?> collection = (Collection<?>)this.getReference();
         this.maxSize = collection.size();
         RuleSet policy = new RuleSet(this.getRuleEngineManager(), this, this.getName());
         policy.createAndUpdate(policy);
         this.itemRule = this.getRuleEngineManager().getRuleWithLearning(this, collection);
      }
   }

   @Override
   public void update(Object input) {
      if (this.getReference() instanceof Collection) {
         Collection<?> collection = (Collection<?>)this.getReference();
         if (this.maxSize < collection.size()) {
            this.maxSize = collection.size();
         }
      }
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = super.getData(formatter);
      if (this.getValidationMode() == VALIDATION_MODE.MATCH) {
         if (this.getMaxSize() != 10) {
            ro.put("MAX_SIZE", this.getMaxSize());
         }
      } else if (this.getMaxSize() != -1) {
         ro.put("MAX_SIZE", this.getMaxSize());
      }

      if (this.getItemRule() != null) {
         ro.putChildViaFormat("ITEM", this.getItemRule().getData(formatter));
      }

      return ro;
   }

   @Override
   public boolean isEmptyRule() {
      return this.itemRule == null || this.itemRule.isEmptyRule();
   }
}
