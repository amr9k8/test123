package com.zoho.waf.core.validator;

import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleComponentSet;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.RuleSet;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.rule.action.Action;
import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.core.validator.error.ValidatorErrorCode;
import com.zoho.waf.util.MapAndSet;
import com.zoho.waf.util.error.GeneralException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RuleComponentSetValidator extends RuleSetValidator {
   private static final Logger LOGGER = Logger.getLogger(RuleComponentSetValidator.class.getName());
   private RuleComponentSet ruleComponentSet = (RuleComponentSet)this.rule;
   private TypeDefinition typeDef;

   public RuleComponentSetValidator(RuleSet ruleSet, Object input) {
      super(ruleSet, input);
   }

   public TypeDefinition getParsedObject() throws ParseException {
      if (this.input instanceof TypeDefinition) {
         this.typeDef = (TypeDefinition)this.input;
      }

      return this.typeDef;
   }

   @Override
   public boolean iterateRules() throws ValidationException, ParseException, RuleException {
      TypeDefinition typeDef = this.getParsedObject();
      Map<Integer, Component> components = typeDef.getComponents();
      Map<Rule, ValidationResult> activeRules = new HashMap<>();

      for (int i = 0; i < components.size(); i++) {
         Component component = components.get(i);
         Map<Rule, ValidationResult> newRules = this.getRules(component, typeDef);
         if (!activeRules.isEmpty()) {
            this.validateActiveRules(activeRules, component, typeDef);
         }

         if (newRules != null) {
            activeRules.putAll(newRules);
         }
      }

      label26:
      if (!activeRules.isEmpty()) {
         for (Entry<Rule, ValidationResult> ruleResultEntry : activeRules.entrySet()) {
            ValidationResult ruleResult = ruleResultEntry.getValue();
            this.result.addCollectionRuleResult(ruleResult);
            this.validateAction(ruleResultEntry.getKey(), ruleResult);
         }

         return true;
      } else if (!this.ruleComponentSet.isLearningModeEnabled()) {
         return false;
      } else {
         try {
            this.ruleComponentSet.update(this.getParsedObject());
            break label26;
         } catch (RuleException var7) {
            LOGGER.log(
               Level.SEVERE,
               "Rule learning failed at rule component set \"{0}\" rule iteration. Exception: {1}",
               new Object[]{this.ruleComponentSet.getName(), var7.getMessage()}
            );
            throw new ValidationException(ValidatorErrorCode.RULE_LEARNING_FAILED, var7);
         }
      }
   }

   @Override
   public Map<Rule, ValidationResult> validateComponent(Component component) throws ValidationException, ParseException {
      Map<Rule, ValidationResult> newRules = this.getRules(component, this.getParsedObject());
      return newRules != null ? newRules : Collections.emptyMap();
   }

   private void validateActiveRules(Map<Rule, ValidationResult> activeRules, Component component, TypeDefinition typeDef) throws ValidationException {
      Iterator<Entry<Rule, ValidationResult>> it = activeRules.entrySet().iterator();

      while (it.hasNext()) {
         try {
            Entry<Rule, ValidationResult> entry = it.next();
            ValueValidator validator = (ValueValidator)entry.getKey().getRuleEngineManager().getValidatorInstance(entry.getKey(), typeDef);
            ValidationResult result = validator.validateComponent(component);
            if (result != null) {
               if (result.isMatched()) {
                  activeRules.get(entry.getKey()).addComponentResult(component, result);
               } else {
                  it.remove();
               }
            }
         } catch (ValidationException var8) {
            throw var8;
         } catch (Throwable var9) {
            it.remove();
            LOGGER.log(Level.SEVERE, "Rule validation failed. Rule Id: " + this.rule.getRuleAutoId(), var9);
         }
      }
   }

   private Map<Rule, ValidationResult> getRules(Component component, TypeDefinition typeDef) throws ValidationException {
      Map<Rule, ValidationResult> activeRules = new HashMap<>();
      MapAndSet componentRules = this.ruleComponentSet.geComponentRule(component);
      if (componentRules != null) {
         ParsedObject parsedObject = typeDef.getParsedComponentValue(component);
         if (parsedObject.hasValue()) {
            Set<ValueRule> rulesList = (Set<ValueRule>)componentRules.getMapEntry(parsedObject.getValue());
            if (rulesList != null && !rulesList.isEmpty()) {
               typeDef.setValidatedComponentValue(component, parsedObject.getValue());

               for (ValueRule rule : rulesList) {
                  if (!rule.isExpired()) {
                     ValidationResult result = new ValidationResult(rule, true);
                     result.addComponentResult(component, new ValidationResult(rule.getComponentRule(component), true));
                     activeRules.put(rule, result);
                  }
               }
            }
         }

         Set<ValueRule> setRules = componentRules.getSet();
         validateRules(activeRules, setRules, component, typeDef);
      }

      return activeRules;
   }

   private static void validateRules(Map<Rule, ValidationResult> activeRules, Set<ValueRule> refRules, Component component, TypeDefinition typeDef) throws ValidationException {
      if (refRules != null) {
         for (ValueRule rule : refRules) {
            try {
               if (!rule.isExpired()) {
                  ValueValidator validator = (ValueValidator)rule.getRuleEngineManager().getValidatorInstance(rule, typeDef);
                  ValidationResult result = validator.validateComponent(component);
                  if (result != null && result.isMatched()) {
                     activeRules.computeIfAbsent(rule, k -> {
                        return new ValidationResult(rule, true);
                     }).addComponentResult(component, result);
                  }
               }
            } catch (ValidationException var8) {
               throw var8;
            } catch (Throwable var9) {
               LOGGER.log(Level.SEVERE, "Rule validation failed. Rule Id: " + rule.getRuleAutoId(), var9);
            }
         }
      }
   }

   public void validateAction(Rule rule, ValidationResult result) throws ValidationException {
      if (rule.getActions() != null) {
         List<Action> actions;
         if (result.isMatched()) {
            actions = rule.getTrueActions();
         } else {
            actions = rule.getFalseActions();
         }

         for (Action action : actions) {
            try {
               action.doAction(this.getParsedObject(), rule, result);
            } catch (GeneralException var7) {
               throw new ValidationException(ValidatorErrorCode.ERROR_VALIDATION_ACTION).setCause(var7);
            }
         }
      }
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getParsedObject() throws ParseException {
      return this.getParsedObject();
   }
}
