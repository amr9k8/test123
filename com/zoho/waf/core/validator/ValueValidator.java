package com.zoho.waf.core.validator;

import com.zoho.waf.core.condition.LogicalExpression;
import com.zoho.waf.core.condition.LogicalOperator;
import com.zoho.waf.core.condition.OPERATOR;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.KeyValuePairRule;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleErrorCode;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.RuleSet;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.rule.action.Action;
import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.Property;
import com.zoho.waf.core.type.Value;
import com.zoho.waf.core.type.def.StringDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.core.validator.error.ValidatorErrorCode;
import com.zoho.waf.util.MapUtil;
import com.zoho.waf.util.error.GeneralException;
import com.zoho.waf.util.wrapper.TimedPatternMatcherFactory;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.ahocorasick.trie.Trie;

public class ValueValidator extends Validator {
   private static final Logger LOGGER = Logger.getLogger(ValueValidator.class.getName());
   protected ValueRule valueRule;
   protected Object input;
   private StringDefinition value;

   public ValueValidator(ValueRule rule, Object input) {
      super(rule);
      this.valueRule = rule;
      this.input = input;
   }

   public ValueRule getRule() {
      return (ValueRule)super.getRule();
   }

   public Object getInput() {
      return this.input;
   }

   protected void parse() throws ParseException {
      if (this.input instanceof StringDefinition) {
         this.value = (StringDefinition)this.input;
      } else if (this.input instanceof String) {
         this.value = new Value((String)this.input);
      }
   }

   public TypeDefinition getParsedObject() throws ParseException {
      if (this.value == null) {
         this.parse();
      }

      return this.value;
   }

   @Override
   public void validate() throws ValidationException, ParseException, RuleException {
      boolean isMatched = this.validateInput();
      if (this.rule.isLearningModeEnabled() && !isMatched) {
         if (this.getParsedObject() != null) {
            ((ValueRule)this.rule).update(this.getParsedObject());
         }

         this.result.setMatched(true);
         this.result.setValidatedObject(this.getParsedObject());
      }

      super.validate();
   }

   public boolean validateInput() throws ValidationException, ParseException, RuleException {
      this.result = new ValidationResult(this, false);
      Boolean isMatched = null;
      LogicalExpression expression = this.rule.getLogicalExpression();
      if (expression != null) {
         isMatched = this.checkExpression(expression);
         if (!isMatched) {
            return false;
         }
      } else {
         if (MapUtil.isNotEmpty(this.valueRule.getPropertyRules()) || this.rule.isLearningModeEnabled()) {
            isMatched = this.validateProperties();
            if (!isMatched) {
               return false;
            }
         }

         if (MapUtil.isNotEmpty(this.valueRule.getComponentRules()) || this.rule.isLearningModeEnabled()) {
            isMatched = this.validateComponents();
            if (!isMatched) {
               return false;
            }
         }
      }

      if (this.rule.getOperator() != null) {
         isMatched = this.compare();
      }

      if (isMatched == null) {
         LOGGER.log(Level.WARNING, "The Value Rule : {0} is Empty ", this.valueRule);
         throw new RuleException(RuleErrorCode.INVALID_RULE);
      } else if (isMatched) {
         if (this.result.getValidatedObject() == null) {
            this.result.setValidatedObject(this.getParsedObject());
         }

         this.result.setMatched(true);
         return true;
      } else {
         return isMatched;
      }
   }

   private boolean validateProperties() throws ValidationException, ParseException, RuleException {
      if (this.getParsedObject() == null) {
         LOGGER.log(Level.WARNING, "Input is null", this.getParsedObject());
         throw new RuleException(RuleErrorCode.INVALID_RULE);
      } else {
         TypeDefinition input = this.getParsedObject();
         Map<String, Property> propertyMap = input.getProperties();
         Boolean isMatched = null;

         for (Property property : propertyMap.values()) {
            Rule propertyRule = this.rule.getPropertyRule(property);
            if (propertyRule != null) {
               ValidationResult propertyResult = Validator.validate(propertyRule, input.getProperty(property));
               if (propertyResult != null) {
                  isMatched = propertyResult.isMatched();
                  this.result.addPropertyResult(property, propertyResult);
                  if (!propertyResult.isMatched()) {
                     return propertyResult.isMatched();
                  }
               }
            } else if (this.rule.isLearningModeEnabled()) {
               Object propertyObject = input.getProperty(property);
               if (propertyObject != null) {
                  Rule var8 = (ValueRule)this.rule.getRuleEngineManager().getRuleWithLearning(this.rule, propertyObject);
                  this.rule.setPropertyRule(property, var8);
               }

               isMatched = true;
            }
         }

         if (isMatched == null) {
            LOGGER.log(Level.WARNING, "Property rules of following ValueRule : {0} cant be validated", this.valueRule);
            throw new RuleException(RuleErrorCode.INVALID_RULE);
         } else {
            return isMatched;
         }
      }
   }

   protected boolean validateComponents() throws ValidationException, ParseException, RuleException {
      if (this.getParsedObject() == null) {
         LOGGER.log(Level.WARNING, "Input is null", this.getParsedObject());
         throw new RuleException(RuleErrorCode.INVALID_RULE);
      } else {
         Boolean isMatched = null;
         TypeDefinition input = this.getParsedObject();
         Map<Integer, Component> componentMap = input.getComponents();

         for (Component component : componentMap.values()) {
            ValidationResult componentResult = this.validateComponent(input, component);
            if (componentResult != null) {
               this.result.addComponentResult(component, componentResult);
               isMatched = componentResult.isMatched();
               if (this.isValidMatch(isMatched)) {
                  return isMatched;
               }
            } else if (this.rule.isLearningModeEnabled()) {
               isMatched = true;
            }
         }

         if (this.getRule().getCustomComponentsRule() != null
            && (
               isMatched == null
                  || LogicalOperator.AND.equals(this.rule.getLogicalOperator()) && isMatched
                  || LogicalOperator.OR.equals(this.rule.getLogicalOperator()) && !isMatched
            )) {
            isMatched = this.validateCustomComponents();
         }

         if (isMatched == null) {
            LOGGER.log(Level.WARNING, "Component rules of following ValueRule : {0} cant be validated", this.valueRule);
            throw new RuleException(RuleErrorCode.INVALID_RULE);
         } else {
            return isMatched;
         }
      }
   }

   protected boolean validateCustomComponents() throws ValidationException, ParseException, RuleException {
      Boolean isMatched = null;
      RuleSet policy = this.getRule().getCustomComponentsRule();
      StringDefinition inputDef = (StringDefinition)this.input;

      for (Rule rule : policy.getRules()) {
         KeyValuePairRule pairRule = (KeyValuePairRule)rule;
         String key = pairRule.getKey();
         Object value = inputDef.getCustomComponent(key);
         ValidationResult customComponentResult = Validator.validate(pairRule.getValueRule(), value);
         if (customComponentResult != null) {
            this.result.addCustomComponentResult(key, customComponentResult);
            isMatched = customComponentResult.isMatched();
            if (this.isValidMatch(isMatched)) {
               return isMatched;
            }
         }
      }

      if (isMatched == null) {
         LOGGER.log(Level.WARNING, "Custom Component rules of following ValueRule : {0} cant be validated", this.valueRule);
         throw new RuleException(RuleErrorCode.INVALID_RULE);
      } else {
         return isMatched;
      }
   }

   boolean isValidMatch(boolean isMatched) {
      return LogicalOperator.AND.equals(this.rule.getLogicalOperator()) && !isMatched || LogicalOperator.OR.equals(this.rule.getLogicalOperator()) && isMatched;
   }

   public final ValidationResult validateComponent(Component component) throws ValidationException, ParseException, RuleException {
      if (!(this.getParsedObject() instanceof TypeDefinition)) {
         return null;
      } else {
         TypeDefinition inputDef = this.getParsedObject();
         return this.validateComponent(inputDef, component);
      }
   }

   private ValidationResult validateComponent(TypeDefinition inputDef, Component component) throws ValidationException, ParseException, RuleException {
      Rule componentRule = this.getRule().getComponentRule(component);
      if (componentRule != null) {
         return this.validateComponent(inputDef, component, componentRule);
      } else {
         if (this.rule.isLearningModeEnabled() && component.isAllowedForLearn()) {
            ParsedObject parsedObject = inputDef.getParsedComponentValue(component);
            if (parsedObject.hasValue()) {
               componentRule = this.rule.getRuleEngineManager().getRuleWithLearning(this.rule, parsedObject.getValue());
               this.getRule().setComponentRule(component, componentRule);
            }
         }

         return null;
      }
   }

   private ValidationResult validateComponent(TypeDefinition inputDef, Component component, Rule componentRule) throws ValidationException, ParseException, RuleException {
      ParsedObject parsedObject = inputDef.getParsedComponentValue(component);
      Validator validator = componentRule.getRuleEngineManager().getValidatorInstance(componentRule, parsedObject.getValue());
      validator.validate();
      ValidationResult result = validator.getResult();
      if (result.isMatched()) {
         if (validator instanceof ValueValidator) {
            ValueValidator valueValidator = (ValueValidator)validator;
            if (valueValidator.getParsedObject() != null) {
               parsedObject.merge(valueValidator.getParsedObject());
            }

            inputDef.setParsedComponentValue(component, parsedObject);
         }

         inputDef.setValidatedComponentValue(component, result.getValidatedObject());
      }

      return validator.getResult();
   }

   private boolean checkExpression(LogicalExpression expression) throws ValidationException, ParseException, RuleException {
      LogicalOperator logicalOperator = expression.getLogicalOperator();
      if (logicalOperator == null) {
         ValueRule conditionRule = (ValueRule)expression.getCondition();
         Component component = this.getRule().getComponentByRule(conditionRule);
         Property property = null;
         if (component != null) {
            if (!(this.getParsedObject() instanceof TypeDefinition)) {
               return true;
            }

            ValidationResult componentResult = this.validateComponent(this.getParsedObject(), component, conditionRule);
            this.result.addComponentResult(component, componentResult);
            return componentResult.isMatched();
         }

         if ((property = this.getRule().getPropertyByRule(conditionRule)) != null) {
            if (!(this.getParsedObject() instanceof TypeDefinition)) {
               return true;
            }

            TypeDefinition inputDef = this.getParsedObject();
            ValidationResult propertyResult = Validator.validate(conditionRule, inputDef.getProperty(property));
            this.result.addPropertyResult(property, propertyResult);
            return propertyResult.isMatched();
         }
      } else {
         boolean lMatch = this.checkExpression(expression.getLeftExpr());
         if (LogicalOperator.AND.equals(logicalOperator) && !lMatch || LogicalOperator.OR.equals(logicalOperator) && lMatch) {
            return lMatch;
         }

         boolean rMatch = this.checkExpression(expression.getRightExpr());
         switch (logicalOperator) {
            case AND:
               return lMatch && rMatch;
            case OR:
               return lMatch || rMatch;
         }
      }

      LOGGER.log(Level.WARNING, "Expression : {0} of following ValueRule : {1} is Invalid", new Object[]{this.valueRule.getLogicalExpression(), this.valueRule});
      throw new RuleException(RuleErrorCode.INVALID_RULE);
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
               action.doAction(this.getParsedObject(), this.rule, this.result);
            } catch (GeneralException var5) {
               throw new ValidationException(ValidatorErrorCode.ERROR_VALIDATION_ACTION).setCause(var5);
            }
         }
      }
   }

   protected boolean compare() throws ValidationException, ParseException, RuleException {
      StringDefinition stringDef = (StringDefinition)this.getParsedObject();
      if (stringDef == null) {
         return OPERATOR.NOT_HAS == this.rule.getOperator();
      } else if (OPERATOR.NOT_HAS == this.rule.getOperator()) {
         return false;
      } else {
         Boolean isMatched = null;
         Object inputValue = stringDef.getValue();
         Object reference = this.rule.getReference();
         boolean isIgnoreCase = this.valueRule.isIgnoreCase();
         String refAsString = null;
         if (reference instanceof String) {
            refAsString = (String)reference;
         }

         switch (this.rule.getOperator()) {
            case EQUAL_TO:
               if (isIgnoreCase) {
                  isMatched = inputValue.toString().equalsIgnoreCase(refAsString);
               } else {
                  isMatched = inputValue.equals(reference);
               }
               break;
            case NOT_EQUAL:
               if (isIgnoreCase) {
                  isMatched = !inputValue.toString().equalsIgnoreCase(refAsString);
               } else {
                  isMatched = !inputValue.equals(reference);
               }
               break;
            case CONTAINS:
               if (inputValue instanceof String) {
                  String inputAsString = inputValue.toString();
                  if (isIgnoreCase) {
                     inputAsString = inputAsString.toLowerCase();
                  }

                  isMatched = inputAsString.contains(refAsString);
               }
               break;
            case NOT_CONTAINS:
               if (inputValue instanceof String) {
                  String inputAsString = inputValue.toString();
                  if (isIgnoreCase) {
                     inputAsString = inputAsString.toLowerCase();
                  }

                  isMatched = !inputAsString.contains(refAsString);
               }
               break;
            case REGEX_MATCH:
               Pattern matchPattern = (Pattern)reference;

               try {
                  isMatched = TimedPatternMatcherFactory.matcher(matchPattern, inputValue.toString()).matches();
                  break;
               } catch (Exception var11) {
                  LOGGER.log(Level.FINE, "Regex Match Failed with Exception : ", var11.getMessage());
                  throw new RuleException(RuleErrorCode.INVALID_RULE, var11);
               }
            case REGEX_FIND:
               Pattern findPattern = (Pattern)reference;

               try {
                  isMatched = TimedPatternMatcherFactory.matcher(findPattern, inputValue.toString()).find();
                  break;
               } catch (Exception var10) {
                  LOGGER.log(Level.FINE, "Regex Find failed with Exception : ", var10.getMessage());
                  throw new RuleException(RuleErrorCode.INVALID_RULE, var10);
               }
            case IS_EMPTY:
               isMatched = inputValue.toString().isEmpty();
               break;
            case HAS:
            case IS_VALID:
               isMatched = !inputValue.toString().isEmpty();
               break;
            case STARTS_WITH:
               isMatched = inputValue.toString().regionMatches(isIgnoreCase, 0, refAsString, 0, refAsString.length());
               break;
            case ENDS_WITH:
               if (inputValue instanceof String) {
                  String inputAsString = inputValue.toString();
                  isMatched = inputAsString.regionMatches(isIgnoreCase, inputAsString.length() - refAsString.length(), refAsString, 0, refAsString.length());
               }
               break;
            case IN:
               isMatched = this.valueInReference(inputValue, reference, isIgnoreCase);
               break;
            case NOT_IN:
               isMatched = !this.valueInReference(inputValue, reference, isIgnoreCase);
               break;
            case PARALLEL_MATCH:
               isMatched = ((Trie)reference).containsMatch(inputValue.toString());
         }

         if (isMatched == null) {
            LOGGER.log(Level.WARNING, "Operator : {0} of following ValueRule : {1} are invalid ", new Object[]{this.valueRule.getOperator(), this.valueRule});
            throw new RuleException(RuleErrorCode.INVALID_RULE);
         } else {
            return isMatched;
         }
      }
   }

   protected boolean valueInReference(Object inputValue, Object reference, boolean isIgnoreCase) throws RuleException {
      String inputAsString = inputValue.toString();
      if (isIgnoreCase) {
         inputAsString = inputAsString.toLowerCase();
      }

      if (this.valueRule.getReferenceFormat() == StringDefinition.STRING_REFERENCE_FORMAT.LIST) {
         return this.valueInReferenceList(reference, inputAsString);
      } else {
         LOGGER.log(
            Level.WARNING, "ReferenceFormat : {0} of following ValueRule : {1} are invalid ", new Object[]{this.valueRule.getReferenceFormat(), this.valueRule}
         );
         throw new RuleException(RuleErrorCode.INVALID_RULE);
      }
   }

   protected boolean valueInReferenceList(Object reference, String inputAsString) throws RuleException {
      return ((List)reference).contains(inputAsString);
   }

   protected Comparable getInputForRangeCheck() throws ValidationException, ParseException {
      return (Comparable)this.getParsedObject();
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Rule getRule() {
      return this.getRule();
   }
}
