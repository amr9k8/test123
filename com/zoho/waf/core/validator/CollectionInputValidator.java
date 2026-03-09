package com.zoho.waf.core.validator;

import com.zoho.waf.core.condition.LogicalOperator;
import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.CollectionInputRule;
import com.zoho.waf.core.rule.RuleErrorCode;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.action.Action;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.core.validator.error.ValidatorErrorCode;
import com.zoho.waf.util.error.GeneralException;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CollectionInputValidator extends Validator {
   private static final Logger LOGGER = Logger.getLogger(CollectionInputValidator.class.getName());
   protected Object input;
   private Collection<?> collectionObject;
   private CollectionInputRule collectionInputRule;
   private int size = -1;

   public CollectionInputValidator(CollectionInputRule rule, Object input) {
      super(rule);
      this.collectionInputRule = rule;
      this.input = input;
   }

   public final int getCollectionSize() throws ParseException {
      if (this.size == -1) {
         this.size = this.computeCollectionSize();
      }

      return this.size;
   }

   protected int computeCollectionSize() throws ParseException {
      return this.getCollectionObject().size();
   }

   private void parse() throws ParseException {
      if (this.input instanceof Collection) {
         this.collectionObject = (Collection<?>)this.input;
      } else if (this.input instanceof Object[]) {
         this.collectionObject = Arrays.asList((Object[])this.input);
      } else if (this.collectionInputRule.getTransformer() != null) {
         this.collectionObject = (List)this.collectionInputRule.getTransformer().transform(this.input);
      }
   }

   protected Object getParsedObject() throws ParseException {
      return this.getCollectionObject();
   }

   public Collection<?> getCollectionObject() throws ParseException {
      if (this.collectionObject == null) {
         this.parse();
      }

      return this.collectionObject;
   }

   @Override
   public void validate() throws ValidationException, ParseException, RuleException {
      this.result = new ValidationResult(this.collectionInputRule, false);
      boolean isMatched = this.validateInput();
      if (isMatched) {
         if (this.result.getValidatedObject() == null) {
            this.result.setValidatedObject(this.getParsedObject());
         }

         this.result.setMatched(true);
      }

      super.validate();
   }

   private boolean validateInput() throws ValidationException, ParseException, RuleException {
      if (this.getParsedObject() == null) {
         LOGGER.log(Level.WARNING, "Collection is null : {0}", this.getParsedObject());
         throw new ParseException(ParseErrorCode.ERROR_INPUT_PARSING_FAILED);
      } else {
         Boolean isMatched = null;
         if (this.collectionInputRule.getMaxSize() != -1) {
            isMatched = this.validateProperties();
            if (!isMatched) {
               return isMatched;
            }
         }

         if (this.collectionInputRule.getItemRule() != null) {
            isMatched = this.iterateCollection();
         }

         if (isMatched == null) {
            LOGGER.log(Level.WARNING, "The Collection Input Rule is Invalid Rule : {0}", this.collectionInputRule);
            throw new RuleException(RuleErrorCode.INVALID_RULE);
         } else {
            return isMatched;
         }
      }
   }

   protected boolean iterateCollection() throws ValidationException, ParseException, RuleException {
      boolean isMatched = false;

      for (Object object : this.getCollectionObject()) {
         isMatched = this.validateObject(object);
         if (this.isValidMatch(isMatched)) {
            return isMatched;
         }
      }

      return isMatched;
   }

   private boolean validateProperties() throws ValidationException, ParseException {
      return this.getCollectionSize() <= this.collectionInputRule.getMaxSize();
   }

   protected boolean validateObject(Object input) throws ValidationException, ParseException, RuleException {
      ValidationResult objectResult = ValueValidator.validate(this.collectionInputRule.getItemRule(), input);
      this.result.addCollectionRuleResult(objectResult);
      return objectResult.isMatched();
   }

   boolean isValidMatch(boolean isMatched) {
      return LogicalOperator.AND.equals(this.rule.getLogicalOperator()) && !isMatched || LogicalOperator.OR.equals(this.rule.getLogicalOperator()) && isMatched;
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
