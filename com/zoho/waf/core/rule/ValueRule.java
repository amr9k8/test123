package com.zoho.waf.core.rule;

import com.zoho.waf.core.condition.OPERATOR;
import com.zoho.waf.core.rule.action.Action;
import com.zoho.waf.core.rule.transformer.Transformer;
import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.OperatorInterface;
import com.zoho.waf.core.type.Property;
import com.zoho.waf.core.type.ReferenceFormat;
import com.zoho.waf.core.type.def.StringDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.validator.ParsedObject;
import com.zoho.waf.util.HashCodeUtil;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import com.zoho.waf.util.tool.regex.RegexGenerator;
import com.zoho.waf.util.tool.regex.RegexPatternValidator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.ahocorasick.trie.Trie;
import org.ahocorasick.trie.Trie.TrieBuilder;

public class ValueRule extends Rule {
   private static final Logger LOGGER = Logger.getLogger(ValueRule.class.getName());
   private static final int DEFAULT_MAX_LENGTH = 100;
   private static final int DEFAULT_LEARNED_VALUE_LIST_LIMIT = 5;
   private static final String LEARNED_VALUE_LIST_LIMIT = "valuerule.learned.value.list.limit";
   private static final int MAX_LIST_LIMIT = 500;
   private static final int BLOCK_MODE_MAX_LIST_LIMIT = 50;
   private static final int MAX_REFERENCE_SIZE = 200;
   private static final int BLOCK_MODE_MAX_REFERENCE_SIZE = 100;
   private int minLength;
   private int maxLength;
   protected Map<Rule, Component> ruleToComponentMap;
   private Set<Component> ruleConfiguredComponents;
   protected OPERATOR operator;
   protected Object reference;
   protected ReferenceFormat referenceFormat;
   protected TypeDefinition.TYPE type;
   private Transformer transformer;
   protected int learnedValueListLimit = -1;
   protected Map<Rule, Property> ruleToPropertyMap;
   protected RuleSet customComponentsRule;
   private boolean ignoreCase;
   protected String unResolvedReference;

   public ValueRule(RuleEngineManager ruleEngineManager, Rule parent, String name, Object value, OPERATOR operator) throws RuleException {
      this(ruleEngineManager, parent, name, value);
      this.initOperator(operator);
      if (this.getOperator() != null) {
         this.checkAndInitReference(this.reference);
      }
   }

   public ValueRule(RuleEngineManager ruleEngineManager, Rule parent, String name, Object object) throws RuleException {
      super(ruleEngineManager, parent, name);
      if (object != null) {
         this.reference = object;
      }

      this.minLength = -1;
      this.initDefaultMaxLength();
   }

   public ValueRule(RuleEngineManager ruleEngineManager, Rule parent, String name, DataFormat data) throws RuleException {
      super(ruleEngineManager, parent, name, data);
   }

   public ValueRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      this(ruleEngineManager, parent, null, object);
   }

   public ValueRule(RuleEngineManager ruleEngineManager) throws RuleException {
      super(ruleEngineManager);
      this.minLength = -1;
      this.initDefaultMaxLength();
   }

   public ValueRule(RuleEngineManager ruleEngineManager, Rule parent, String identifier) throws RuleException {
      super(ruleEngineManager, parent, identifier);
   }

   @Override
   protected void initialize(DataFormat data) throws RuleException {
      super.initialize(data);
      String typeStr = data.getString(ValueRule.DATA_FIELD_NAME.TYPE.name());
      if (typeStr != null) {
         this.type = TypeDefinition.TYPE.valueOf(StringUtil.toUpperCase(typeStr));
      }

      this.initOperator(data);
      if (this.getOperator() != null) {
         this.initReferenceFormat(data);
         this.ignoreCase = WAFCommonUtil.toBoolean(data.get(ValueRule.DATA_FIELD_NAME.IGNORE_CASE.name()));
         this.checkAndInitReference(data.get(ValueRule.DATA_FIELD_NAME.REFERENCE.name()));
      }

      Object minLengthObj = data.get(ValueRule.DATA_FIELD_NAME.MIN_LEN.name());
      if (WAFCommonUtil.isValid(minLengthObj)) {
         this.minLength = minLengthObj instanceof Integer ? (Integer)minLengthObj : Integer.parseInt((String)minLengthObj);
      } else {
         this.minLength = -1;
      }

      Object maxLengthObj = data.get(ValueRule.DATA_FIELD_NAME.MAX_LEN.name());
      if (WAFCommonUtil.isValid(maxLengthObj)) {
         this.maxLength = maxLengthObj instanceof Integer ? (Integer)maxLengthObj : Integer.parseInt((String)maxLengthObj);
         if (this.maxLength == -1) {
            this.initDefaultMaxLength();
         }
      } else {
         this.initDefaultMaxLength();
      }

      if (data.getFirstChildAsFormat(ValueRule.DATA_FIELD_NAME.TRANSFORMER.name()) != null) {
         this.transformer = this.getRuleEngineManager().getTransformerInstance(data.getFirstChildAsFormat(ValueRule.DATA_FIELD_NAME.TRANSFORMER.name()));
      }

      this.initComponentRules(data);
   }

   private void initDefaultMaxLength() {
      this.maxLength = this.getValidationMode() == VALIDATION_MODE.MATCH ? 100 : -1;
   }

   void checkAndInitReference(Object reference) throws RuleException {
      this.checkReference(reference);
      if (reference != null) {
         this.initReference(reference);
      }
   }

   void initReference(Object reference) throws RuleException {
      if (this.getReferenceFormat() == StringDefinition.STRING_REFERENCE_FORMAT.LIST) {
         this.initReferenceList(reference);
      } else if (this.referenceFormat == StringDefinition.STRING_REFERENCE_FORMAT.REGEX) {
         this.initRegex(reference);
      } else {
         String referenceAsString = reference instanceof String ? (String)reference : reference.toString();
         this.checkReferenceValue(referenceAsString);
         this.reference = this.isIgnoreCase() ? referenceAsString.toLowerCase() : referenceAsString;
      }
   }

   private void initRegex(Object reference) throws RuleException {
      Pattern pattern = this.getRuleEngineManager().getRegex(reference.toString());
      if (pattern != null) {
         this.unResolvedReference = reference.toString();
      }

      if (this.ignoreCase) {
         pattern = pattern != null ? Pattern.compile(pattern.pattern(), 2) : Pattern.compile((String)reference, 2);
      } else if (pattern == null) {
         pattern = Pattern.compile((String)reference);
      }

      this.checkPattern(pattern.pattern());
      this.reference = pattern;
   }

   private void checkPattern(String pattern) throws RuleException {
      switch (this.getValidationMode()) {
         case BLOCK:
         case MATCH:
         case MONITOR:
            RegexPatternValidator validator = new RegexPatternValidator(pattern);
            if (validator.isMatchesAllString()) {
               LOGGER.log(
                  Level.SEVERE,
                  "Reference regex pattern matches all string. Rule Name : {0}, Validation Mode: {1}, Operator: {2}, Regex Pattern: {3}",
                  new Object[]{this.getName(), this.getValidationMode(), this.getOperator(), pattern}
               );
               throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
            }
      }
   }

   protected void checkReference(Object reference) throws RuleException {
      if (this.operator.hasReference()) {
         if (!WAFCommonUtil.isValid(reference)) {
            LOGGER.log(
               Level.SEVERE, "Reference is must provided for given operator. Rule Name: {0}, Operator: {1}", new Object[]{this.getName(), this.getOperator()}
            );
            throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
         }
      } else if (!this.operator.hasReference() && reference != null) {
         LOGGER.log(
            Level.SEVERE, "Reference is must not provided for given operator. Rule Name: {0}, Operator: {1}", new Object[]{this.getName(), this.getOperator()}
         );
         throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
      }
   }

   private void initReferenceFormat(DataFormat data) throws RuleException {
      String formatAsString = data.getString(ValueRule.DATA_FIELD_NAME.REFERENCE_FORMAT.name());
      if (formatAsString != null) {
         ReferenceFormat format = this.getReferenceFormat(formatAsString);
         if (format == null) {
            LOGGER.log(Level.SEVERE, "Invalid rule reference format. Rule Name: {0}, Reference Format: {1}", new Object[]{this.getName(), formatAsString});
            throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE_FORMATE);
         }

         this.initReferenceFormat(format);
      }
   }

   private void initReferenceFormat(ReferenceFormat referenceFormat) throws RuleException {
      this.checkReferenceFormat(referenceFormat);
      if (referenceFormat != null) {
         this.referenceFormat = referenceFormat;
      }
   }

   protected void checkReferenceFormat(ReferenceFormat referenceFormat) throws RuleException {
      if (OPERATOR.IN != this.getOperator() && OPERATOR.NOT_IN != this.getOperator() && OPERATOR.PARALLEL_MATCH != this.getOperator()) {
         if ((OPERATOR.REGEX_MATCH == this.getOperator() || OPERATOR.REGEX_FIND == this.getOperator())
            && referenceFormat != StringDefinition.STRING_REFERENCE_FORMAT.REGEX) {
            LOGGER.log(
               Level.SEVERE,
               "Reference format regex only allowed for given operator. Rule Name: {0}, Operator: {1}, Reference Format: {2}",
               new Object[]{this.getName(), this.getOperator(), referenceFormat}
            );
            throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE_FORMATE);
         }
      } else if (referenceFormat != StringDefinition.STRING_REFERENCE_FORMAT.LIST) {
         LOGGER.log(
            Level.SEVERE,
            "Reference format list only allowed for given operator. Rule Name: {0}, Operator: {1}, Reference Format: {2}",
            new Object[]{this.getName(), this.getOperator(), referenceFormat}
         );
         throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE_FORMATE);
      }
   }

   protected ReferenceFormat getReferenceFormat(String format) {
      for (StringDefinition.STRING_REFERENCE_FORMAT referenceFormat : StringDefinition.STRING_REFERENCE_FORMAT.values()) {
         if (referenceFormat.getFormat().equalsIgnoreCase(format)) {
            return referenceFormat;
         }
      }

      return null;
   }

   private void initOperator(DataFormat data) throws RuleException {
      String operatorStr = data.getString(ValueRule.DATA_FIELD_NAME.OPERATOR.name());
      OPERATOR operator = OPERATOR.getOperator(operatorStr);
      if (operatorStr != null && operator == null) {
         LOGGER.log(Level.SEVERE, "Invalid rule operator. Rule Name: {0}, Operator: {1}", new Object[]{this.getName(), operatorStr});
         throw new RuleException(RuleErrorCode.INVALID_RULE_OPERATOR);
      } else {
         this.initOperator(operator);
      }
   }

   protected void initOperator(OPERATOR operator) throws RuleException {
      if (operator != null) {
         Set<OPERATOR> allowedOperators = null;
         switch (this.getValidationMode()) {
            case BLOCK:
               allowedOperators = AllowedOperators.getBlockOperators(this.getAssociatedType());
               if (allowedOperators != null && allowedOperators.contains(operator)) {
                  this.operator = operator;
                  if (this.getOperator() == OPERATOR.REGEX_MATCH || this.getOperator() == OPERATOR.REGEX_FIND) {
                     this.referenceFormat = StringDefinition.STRING_REFERENCE_FORMAT.REGEX;
                  }

                  return;
               } else {
                  LOGGER.log(
                     Level.SEVERE,
                     "Operator not in allowed operator list. Rule Name: {0}, Type: {1}, ValidationMode: {2}, Operator: {3}, Allowed Operators: {4}",
                     new Object[]{this.getName(), this.getAssociatedType(), this.getValidationMode(), operator, allowedOperators}
                  );
                  throw new RuleException(RuleErrorCode.INVALID_RULE_OPERATOR);
               }
            default:
               LOGGER.log(
                  Level.SEVERE,
                  "Invalid validation mode. Rule Name: {0}, Validation Mode: {1}, Operator: {2}",
                  new Object[]{this.getName(), this.getValidationMode(), operator}
               );
               throw new RuleException(RuleErrorCode.INVALID_RULE_OPERATOR);
         }
      }
   }

   protected final BooleanRule getBooleanPropertyRule(Property property, DataFormat data) throws RuleException {
      Object booleanObj = data.get(property.getName());
      if (WAFCommonUtil.isValid(booleanObj)) {
         BooleanRule booleanRule = new BooleanRule(this.getRuleEngineManager(), this, this.getName(), WAFCommonUtil.toBoolean(booleanObj));
         this.addPropertyRule(property, booleanRule);
         return booleanRule;
      } else {
         return null;
      }
   }

   protected final void putBooleanProperty(Property property, BooleanRule booleanObj, DataFormat data) {
      data.put(property.getName(), booleanObj.getReference());
   }

   protected final Rule addPropertyRule(Property property, DataFormat object) throws RuleException {
      Rule rule = this.getRuleEngineManager().getRuleInstance(this, object, property.getName(), property.isAllowedForLearn());
      if (rule != null) {
         this.addPropertyRule(property, rule);
      }

      return rule;
   }

   protected void addPropertyRule(Property property, Rule rule) {
      if (this.ruleToPropertyMap == null) {
         this.ruleToPropertyMap = new LinkedHashMap<>();
      }

      this.addRule(rule);
      this.ruleToPropertyMap.put(rule, property);
   }

   public final Property getPropertyByRule(Rule rule) {
      return this.ruleToPropertyMap == null ? null : this.ruleToPropertyMap.get(rule);
   }

   public Map<Rule, Property> getPropertyRules() {
      return this.ruleToPropertyMap;
   }

   protected void initComponentRules(DataFormat object) throws RuleException {
      if (object.getFirstChildAsFormat(ValueRule.DATA_FIELD_NAME.CUSTOM_COMPONENTS.name()) != null) {
         Rule rule = this.getRuleEngineManager().getRuleInstance(this, object, ValueRule.DATA_FIELD_NAME.CUSTOM_COMPONENTS.name(), false);
         if (rule != null) {
            this.customComponentsRule = (RuleSet)rule;
         }
      }
   }

   protected final Rule initComponentRule(Component component, DataFormat object) throws RuleException {
      Rule rule = this.getRuleEngineManager().getRuleInstance(this, object, component.getName(), component.isAllowedForLearn());
      if (rule != null) {
         this.addComponentRule(component, rule);
      }

      return rule;
   }

   protected final BooleanRule getBooleanComponentRule(Component component, DataFormat data) throws RuleException {
      Object booleanObj = data.get(component.getName());
      if (WAFCommonUtil.isValid(booleanObj)) {
         BooleanRule booleanRule = new BooleanRule(this.getRuleEngineManager(), this, this.getName(), WAFCommonUtil.toBoolean(booleanObj));
         this.addComponentRule(component, booleanRule);
         return booleanRule;
      } else {
         return null;
      }
   }

   protected final void putBooleanComponent(Component component, BooleanRule booleanObj, DataFormat data) {
      data.put(component.getName(), booleanObj.getReference());
   }

   protected void addComponentRule(Component component, Rule rule) {
      if (this.ruleToComponentMap == null) {
         this.ruleToComponentMap = new LinkedHashMap<>();
         this.ruleConfiguredComponents = new HashSet<>();
      }

      this.addRule(rule);
      this.ruleToComponentMap.put(rule, component);
      this.ruleConfiguredComponents.add(component);
   }

   public final Component getComponentByRule(Rule rule) {
      return this.ruleToComponentMap == null ? null : this.ruleToComponentMap.get(rule);
   }

   public Map<Rule, Component> getComponentRules() {
      return this.ruleToComponentMap;
   }

   public Set<Component> getRuleConfiguredComponents() {
      return this.ruleConfiguredComponents;
   }

   public void setComponentRule(Component component, Rule rule) {
   }

   public Rule getComponentRule(Component component) {
      return null;
   }

   protected void initReferenceList(Object reference) throws RuleException {
      List<String> referenceList = null;
      if (reference instanceof List) {
         referenceList = (List<String>)reference;
      } else {
         String refAsString = reference.toString();
         referenceList = this.getRuleEngineManager().getList(refAsString);
         if (referenceList == null) {
            referenceList = this.splitByComma(refAsString);
         } else {
            this.unResolvedReference = refAsString;
         }
      }

      this.checkReferenceList(referenceList);
      if (this.getOperator() == OPERATOR.PARALLEL_MATCH) {
         TrieBuilder trieBuilder = Trie.builder().onlyWholeWords();
         if (this.ignoreCase) {
            trieBuilder.ignoreCase();
         }

         this.reference = trieBuilder.addKeywords(referenceList).build();
      } else {
         if (this.ignoreCase) {
            List<String> igReferenceList = new ArrayList<>(referenceList.size());

            for (String eachReference : referenceList) {
               igReferenceList.add(eachReference.toLowerCase());
            }

            referenceList = igReferenceList;
         }

         this.reference = referenceList;
      }
   }

   protected List<String> splitByComma(String valueAsString) {
      String[] splitValues = valueAsString.split("(?<!\\\\),");
      List<String> result = new ArrayList<>(splitValues.length);

      for (String value : splitValues) {
         value = value.replace("\\,", ",");
         result.add(value);
      }

      return result;
   }

   protected void checkReferenceList(List<String> list) throws RuleException {
      int listSize = list.size();
      if (listSize == 0) {
         LOGGER.log(Level.SEVERE, "Reference list size is zero. Rule Name: {0}, Operator: {1}", new Object[]{this.getName(), this.getOperator()});
         throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
      } else {
         switch (this.getValidationMode()) {
            case BLOCK:
               if (listSize > 50) {
                  LOGGER.log(
                     Level.SEVERE,
                     "Reference list size is more than max limit {0}. Rule Name: {1}, Operator: {2}, List Size: {3}",
                     new Object[]{50, this.getName(), this.getOperator(), listSize}
                  );
                  throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
               }
               break;
            case MATCH:
            case MONITOR:
               if (listSize > 500) {
                  LOGGER.log(
                     Level.SEVERE,
                     "Reference list size is more than max limit {0}. Rule Name: {1}, Operator: {2}, List Size: {3}",
                     new Object[]{500, this.getName(), this.getOperator(), listSize}
                  );
                  throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
               }
         }

         for (String ref : list) {
            if (ref == null) {
               LOGGER.log(
                  Level.SEVERE,
                  "Reference list has null. Rule Name: {0}, Operator: {1}, List: {2}",
                  new Object[]{500, this.getName(), this.getOperator(), list}
               );
               throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
            }

            this.checkReferenceValue(ref);
         }
      }
   }

   protected void checkReferenceValue(String reference) throws RuleException {
      int size = reference.length();
      if (size == 0) {
         LOGGER.log(
            Level.SEVERE, "Reference size is zero. Rule Name: {0}, Operator: {1}, Reference Size: {2}", new Object[]{this.getName(), this.getOperator(), size}
         );
         throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
      } else {
         switch (this.getValidationMode()) {
            case BLOCK:
            case MATCH:
               if (size > 100) {
                  LOGGER.log(
                     Level.SEVERE,
                     "Reference size is more than max limit {0}. Rule Name: {1}, Operator: {2}, List Size: {3}",
                     new Object[]{100, this.getName(), this.getOperator(), size}
                  );
                  throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
               }
               break;
            case MONITOR:
               if (size > 200) {
                  LOGGER.log(
                     Level.SEVERE,
                     "Reference list size is more than max limit {0}. Rule Name: {1}, Operator: {2}, List Size: {3}",
                     new Object[]{200, this.getName(), this.getOperator(), size}
                  );
                  throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
               }
         }
      }
   }

   public Transformer getTransformer() {
      return this.transformer;
   }

   public int getMinLength() {
      return this.minLength;
   }

   public int getMaxLength() {
      return this.maxLength;
   }

   @Override
   public Object getReference() {
      return this.reference;
   }

   public String getValueRuleType() {
      return this.type != null ? this.type.name() : null;
   }

   public ReferenceFormat getReferenceFormat() {
      return this.referenceFormat;
   }

   @Override
   public OPERATOR getOperator() {
      return this.operator;
   }

   void setOperator(OPERATOR operator) {
      this.operator = operator;
   }

   public Object getValue() {
      return this.reference;
   }

   public TypeDefinition.TYPE getAssociatedType() {
      return TypeDefinition.TYPE.STRING;
   }

   @Override
   public void setPropertyRule(Property property, Rule rule) {
      this.addPropertyRule(property, rule);
   }

   @Override
   public Rule getPropertyRule(Property property) {
      return super.getPropertyRule(property);
   }

   public int getLearnedValueListLimit() {
      if (this.learnedValueListLimit == -1) {
         this.learnedValueListLimit = 5;
      }

      return this.learnedValueListLimit;
   }

   @Override
   public void create() throws RuleException {
      if (this.getReference() instanceof TypeDefinition) {
         TypeDefinition inputDef = (TypeDefinition)this.getReference();

         for (Property property : inputDef.getProperties().values()) {
            if (property.isAllowedForLearn()) {
               Object propertyObject = inputDef.getProperty(property);
               if (propertyObject != null) {
                  ValueRule propertyRule = (ValueRule)this.getRuleEngineManager().getRuleWithLearning(this, propertyObject);
                  this.setPropertyRule(property, propertyRule);
               }
            }
         }

         for (Component component : inputDef.getComponents().values()) {
            if (component.isAllowedForLearn()) {
               ParsedObject parsedComponentObj = inputDef.getParsedComponentValue(component);
               if (parsedComponentObj.hasValue()) {
                  ValueRule componentRule = (ValueRule)this.getRuleEngineManager().getRuleWithLearning(this, parsedComponentObj.getValue());
                  this.setComponentRule(component, componentRule);
               }
            }
         }
      } else if (this.getReference() instanceof String) {
         this.operator = OPERATOR.EQUAL_TO;
         String referenceAsString = (String)this.getReference();
         this.minLength = referenceAsString.length();
         this.maxLength = referenceAsString.length();
      }
   }

   @Override
   public void update(Object input) {
      if (input instanceof StringDefinition) {
         input = ((StringDefinition)input).getValue();
      }

      List<String> valueList = null;
      if (this.reference == null) {
         this.reference = input;
         this.updateLength((String)input);
      } else if (this.reference instanceof String) {
         if (this.operator == null || OPERATOR.EQUAL_TO == this.getOperator()) {
            valueList = new ArrayList<>();
            if (input instanceof List) {
               valueList.addAll((List)input);
            } else {
               String valueAsString = input.toString();
               this.addToValueList(valueList, valueAsString);
            }

            this.referenceFormat = StringDefinition.STRING_REFERENCE_FORMAT.LIST;
            this.operator = OPERATOR.IN;
            if (!valueList.contains(this.reference)) {
               valueList.add((String)this.reference);
            }

            this.reference = valueList;
         }
      } else if (this.reference instanceof List) {
         valueList = (List<String>)this.reference;
         if (input instanceof List) {
            for (String value : (List)input) {
               if (!valueList.contains(value)) {
                  this.addToValueList(valueList, value);
               }
            }
         } else {
            this.addToValueList(valueList, input.toString());
         }
      } else if (this.operator == OPERATOR.REGEX_MATCH && input instanceof String) {
         String valueAsString = input.toString();
         this.updateLength(valueAsString);
         RegexGenerator generator = new RegexGenerator(Arrays.asList(valueAsString), (Pattern)this.getReference());
         this.reference = Pattern.compile(generator.getRegex());
      }

      if (valueList != null && valueList.size() >= this.getLearnedValueListLimit() && this.getAssociatedType() == TypeDefinition.TYPE.STRING) {
         try {
            RegexGenerator generator = null;
            if (this.getOperator() != null && this.getOperator() == OPERATOR.REGEX_MATCH) {
               generator = new RegexGenerator(valueList, (Pattern)this.getReference());
            } else {
               generator = new RegexGenerator(valueList);
            }

            String generatedRegex = generator.getRegex();
            this.setReference(Pattern.compile(generatedRegex));
            this.referenceFormat = StringDefinition.STRING_REFERENCE_FORMAT.REGEX;
            this.setOperator(OPERATOR.REGEX_MATCH);
         } catch (Exception var6) {
            LOGGER.log(
               Level.SEVERE,
               "Regex generation for value rule failed with exception: {0}, Rule Name : {1} , value : {2} ",
               new Object[]{var6.getMessage(), this.getName(), valueList}
            );
         }

         this.resetList(valueList);
      }
   }

   private void addToValueList(List<String> valueList, String valueAsString) {
      this.updateLength(valueAsString);
      valueList.add(valueAsString);
   }

   private void updateLength(String valueAsString) {
      int length = valueAsString.length();
      if (this.minLength == -1) {
         this.minLength = length;
      } else if (length < this.minLength) {
         this.minLength = length;
      }

      if (this.maxLength == 100) {
         this.maxLength = length;
      } else if (length > this.maxLength) {
         this.maxLength = length;
      }
   }

   public static ValueRule mergeLearnedValueRules(List<ValueRule> learnedRules) throws RuleException {
      ValueRule mergedRule = (ValueRule)learnedRules.get(0).getRuleEngineManager().getRuleInstance(null, learnedRules.get(0).type, null);

      for (ValueRule learnedRule : learnedRules) {
         mergedRule.mergeValueRule(learnedRule);
      }

      return mergedRule;
   }

   public void mergeValueRule(ValueRule learnedRule) {
      if (learnedRule.getComponentRules() != null) {
         for (Entry<Rule, Component> entry : learnedRule.getComponentRules().entrySet()) {
            Component component = entry.getValue();
            if (component.isAllowedForLearn()) {
               ValueRule learnedComponentRule = (ValueRule)entry.getKey();
               ValueRule storedRule = (ValueRule)this.getComponentRule(component);
               if (storedRule != null) {
                  storedRule.mergeValueRule(learnedComponentRule);
               } else {
                  this.setComponentRule(component, learnedComponentRule);
               }
            }
         }
      }

      if (learnedRule.getPropertyRules() != null) {
         for (Entry<Rule, Property> propertyRule : learnedRule.getPropertyRules().entrySet()) {
            ValueRule learnedPropertyRule = (ValueRule)propertyRule.getKey();
            ValueRule storedPropertyRule = (ValueRule)this.getPropertyRule(propertyRule.getValue());
            if (storedPropertyRule != null) {
               storedPropertyRule.mergeValueRule(learnedPropertyRule);
            } else {
               this.setPropertyRule(propertyRule.getValue(), learnedPropertyRule);
            }
         }
      }

      if (learnedRule.reference != null) {
         OPERATOR learnedRuleOperator = learnedRule.operator;
         String referenceAsString = this.castToString(this.reference);
         String learnedRuleReferenceAsString = this.castToString(learnedRule.reference);
         Pattern referencePattern = this.castToPattern(this.reference);
         Pattern learnedRuleReferencePattern = this.castToPattern(learnedRule.reference);
         List<String> referenceList = this.castToList(this.reference);
         List<String> learnedRuleReferenceList = this.castToList(learnedRule.reference);
         switch (this.operator) {
            case EQUAL_TO:
               switch (learnedRuleOperator) {
                  case EQUAL_TO:
                     if (!referenceAsString.equals(learnedRuleReferenceAsString)) {
                        this.update(learnedRuleReferenceAsString);
                     }

                     return;
                  case CONTAINS:
                     this.update(learnedRuleReferenceList);
                     return;
                  case REGEX_MATCH:
                     if (!learnedRuleReferencePattern.matcher(referenceAsString).matches()) {
                        this.updateRegex(Arrays.asList(referenceAsString), learnedRuleReferencePattern);
                     }

                     return;
                  default:
                     return;
               }
            case CONTAINS:
               switch (learnedRuleOperator) {
                  case EQUAL_TO:
                     if (!referenceList.contains(learnedRuleReferenceAsString)) {
                        this.update(learnedRuleReferenceAsString);
                     }

                     return;
                  case CONTAINS:
                     if (!referenceList.equals(learnedRuleReferenceList)) {
                        this.update(learnedRuleReferenceList);
                     }

                     return;
                  case REGEX_MATCH:
                     this.updateRegex(referenceList, learnedRuleReferencePattern);
                     return;
                  default:
                     return;
               }
            case REGEX_MATCH:
               switch (learnedRuleOperator) {
                  case EQUAL_TO:
                     if (!referencePattern.matcher(learnedRuleReferenceAsString).matches()) {
                        this.updateRegex(Arrays.asList(learnedRuleReferenceAsString), referencePattern);
                     }
                     break;
                  case CONTAINS:
                     this.updateRegex(learnedRuleReferenceList, referencePattern);
                     break;
                  case REGEX_MATCH:
                     if (!referencePattern.pattern().equals(learnedRuleReferencePattern.pattern())) {
                        String[] patterns = new String[]{referencePattern.pattern(), learnedRuleReferencePattern.pattern()};
                        RegexGenerator regexGenerator = new RegexGenerator(patterns);
                        this.reference = Pattern.compile(regexGenerator.getRegexForPatterns());
                     }
               }
         }
      }
   }

   private Pattern castToPattern(Object reference) {
      return reference instanceof Pattern ? (Pattern)reference : null;
   }

   private String castToString(Object reference) {
      return reference instanceof String ? reference.toString() : null;
   }

   protected List castToList(Object reference) {
      return reference instanceof List ? (List)reference : null;
   }

   private void updateRegex(List<String> input, Pattern pattern) {
      RegexGenerator regexGenerator = new RegexGenerator(input, pattern);
      this.reference = Pattern.compile(regexGenerator.getRegex());
      this.setOperator(OPERATOR.REGEX_MATCH);
      this.referenceFormat = StringDefinition.STRING_REFERENCE_FORMAT.REGEX;
   }

   public void resetList(List<String> list) {
      if (list != null && list.size() > 0) {
         list.clear();
      }
   }

   protected void setReference(Object referenceObj) {
      this.reference = referenceObj;
   }

   public boolean isPatternRule() {
      return this.getOperator() == OPERATOR.REGEX_MATCH;
   }

   public boolean isSimpleRule() {
      return this.getOperator() == OPERATOR.EQUAL_TO && !this.isIgnoreCase();
   }

   public boolean isIgnoreCase() {
      return this.ignoreCase;
   }

   private String listToString(List list) {
      StringBuilder referenceAsCSV = new StringBuilder();

      for (int i = 0; i < list.size(); i++) {
         String referenceValue = list.get(i).toString();
         referenceValue = referenceValue.replace(",", "\\,");
         if (i > 0) {
            referenceAsCSV.append(",");
         }

         referenceAsCSV.append(referenceValue);
      }

      return referenceAsCSV.toString();
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      data.put(ValueRule.DATA_FIELD_NAME.TYPE.name(), this.getAssociatedType().name());
      if (this.getMinLength() != -1) {
         data.put(ValueRule.DATA_FIELD_NAME.MIN_LEN.name(), this.getMinLength());
      }

      if (this.getValidationMode() == VALIDATION_MODE.MATCH) {
         if (this.getMaxLength() != 100) {
            data.put(ValueRule.DATA_FIELD_NAME.MAX_LEN.name(), this.getMaxLength());
         }
      } else if (this.getMaxLength() != -1) {
         data.put(ValueRule.DATA_FIELD_NAME.MAX_LEN.name(), this.getMaxLength());
      }

      if (this.transformer != null) {
         data.putChildViaFormat(ValueRule.DATA_FIELD_NAME.TRANSFORMER.name(), this.transformer.getData(formatter));
      }

      if (this.reference != null) {
         if (this.unResolvedReference != null) {
            data.put(ValueRule.DATA_FIELD_NAME.REFERENCE.name(), this.unResolvedReference);
         } else if (this.getReferenceFormat() == StringDefinition.STRING_REFERENCE_FORMAT.LIST) {
            data.put(ValueRule.DATA_FIELD_NAME.REFERENCE.name(), this.listToString((List)this.reference));
         } else if (!(this.reference instanceof TypeDefinition)) {
            data.put(ValueRule.DATA_FIELD_NAME.REFERENCE.name(), this.reference);
         }
      }

      if (this.referenceFormat != null && this.operator != OPERATOR.PARALLEL_MATCH) {
         data.put(ValueRule.DATA_FIELD_NAME.REFERENCE_FORMAT.name(), this.referenceFormat);
      }

      if (this.operator != null) {
         data.put(ValueRule.DATA_FIELD_NAME.OPERATOR.name(), this.operator.name());
      }

      if (this.customComponentsRule != null) {
         data.putChildViaFormat(ValueRule.DATA_FIELD_NAME.CUSTOM_COMPONENTS.name(), this.customComponentsRule.getData(formatter));
      }

      if (this.ignoreCase) {
         data.put(ValueRule.DATA_FIELD_NAME.IGNORE_CASE.name(), this.ignoreCase);
      }

      return data;
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (obj == null) {
         return false;
      } else if (this.getClass() != obj.getClass()) {
         return false;
      } else {
         ValueRule other = (ValueRule)obj;
         if (this.getAssociatedType() != other.getAssociatedType()) {
            return false;
         } else {
            if (this.referenceFormat == null) {
               if (other.referenceFormat != null) {
                  return false;
               }
            } else if (this.getReferenceFormat() != other.getReferenceFormat()) {
               return false;
            }

            if (this.minLength == -1) {
               if (other.minLength != -1) {
                  return false;
               }
            } else if (this.minLength != other.minLength) {
               return false;
            }

            if (this.maxLength == -1) {
               if (other.maxLength != -1) {
                  return false;
               }
            } else if (this.maxLength != other.maxLength) {
               return false;
            }

            if (this.operator != other.operator) {
               return false;
            } else {
               if (this.operator != null) {
                  if (this.reference == null) {
                     if (other.reference != null) {
                        return false;
                     }
                  } else {
                     if (!this.reference.toString().equals(other.reference.toString())) {
                        return false;
                     }

                     if (other.reference instanceof Pattern && this.reference instanceof Pattern) {
                        String actualPattern = ((Pattern)other.reference).pattern();
                        String expectedPattern = ((Pattern)this.reference).pattern();
                        if (!actualPattern.equals(expectedPattern)) {
                           return false;
                        }
                     }
                  }
               }

               if (this.getComponentRules() != null) {
                  for (Entry<Rule, Component> entry : this.getComponentRules().entrySet()) {
                     Rule thisComponentRule = this.getComponentRule(entry.getValue());
                     if (thisComponentRule != null && !thisComponentRule.equals(other.getComponentRule(entry.getValue()))) {
                        return false;
                     }
                  }
               }

               return true;
            }
         }
      }
   }

   @Override
   public int hashCode() {
      return HashCodeUtil.hash(
         super.hashCode(),
         HashCodeUtil.hashCode(this.referenceFormat),
         HashCodeUtil.hashCode(this.maxLength),
         HashCodeUtil.hashCode(this.minLength),
         HashCodeUtil.hashCode(this.operator),
         HashCodeUtil.hashCode(this.reference),
         HashCodeUtil.hashCode(this.type),
         HashCodeUtil.hashCode(this.ruleToComponentMap)
      );
   }

   public RuleSet getCustomComponentsRule() {
      return this.customComponentsRule;
   }

   @Override
   public boolean isEmptyRule() {
      if (this.getAssociatedType().equals(TypeDefinition.TYPE.STRING)) {
         return this.operator == null;
      } else if (this.ruleToComponentMap != null && !this.ruleToComponentMap.isEmpty() || this.ruleToPropertyMap != null && !this.ruleToPropertyMap.isEmpty()) {
         if (this.ruleToComponentMap != null) {
            for (Entry<Rule, Component> componentRule : this.ruleToComponentMap.entrySet()) {
               if (componentRule.getKey().isEmptyRule()) {
                  return true;
               }
            }
         }

         if (this.ruleToPropertyMap != null) {
            for (Entry<Rule, Property> propertyRule : this.ruleToPropertyMap.entrySet()) {
               if (propertyRule.getKey().isEmptyRule()) {
                  return true;
               }
            }
         }

         return false;
      } else {
         return true;
      }
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public OperatorInterface getOperator() {
      return this.getOperator();
   }

   protected abstract static class AbstractBuilder<R extends ValueRule, B extends ValueRule.AbstractBuilder<R, B>> implements RuleBuilder<R, B> {
      protected R rule;

      protected AbstractBuilder(R rule) throws RuleException {
         this.rule = rule;
      }

      public B operator(OPERATOR operator) throws RuleException {
         return this.operator(operator, null);
      }

      public B operator(OPERATOR operator, Object reference) throws RuleException {
         return this.operator(operator, reference, null);
      }

      public B operator(OPERATOR operator, Object reference, StringDefinition.STRING_REFERENCE_FORMAT format) throws RuleException {
         this.rule.setOperator(operator);
         this.rule.initOperator(operator);
         if (format != null) {
            this.rule.referenceFormat = format;
         }

         if (operator != null) {
            this.rule.checkAndInitReference(reference);
         }

         return this.self();
      }

      public B action(Action action) {
         if (this.rule.actions == null) {
            this.rule.actions = new ArrayList<>();
            this.rule.trueActions = new ArrayList<>();
            this.rule.falseActions = new ArrayList<>();
         }

         this.rule.addAction(action);
         return this.self();
      }

      protected void addComponentRule(Component component, Rule componentRule) {
         this.rule.addComponentRule(component, componentRule);
      }

      protected void addPropertyRule(Property property, Rule propertyRule) {
         this.rule.addPropertyRule(property, propertyRule);
      }

      protected BooleanRule getBooleanPropertyRule(Property property, boolean booleanValue) throws RuleException {
         BooleanRule booleanRule = new BooleanRule(this.rule.getRuleEngineManager(), this.rule, this.rule.getName(), booleanValue);
         this.addPropertyRule(property, booleanRule);
         return booleanRule;
      }

      public R build() {
         return this.rule;
      }

      protected B self() {
         return (B)this;
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public Rule build() {
         return this.build();
      }
   }

   public static final class Builder extends ValueRule.AbstractBuilder<ValueRule, ValueRule.Builder> {
      public Builder(RuleEngineManager ruleEngineManager) throws RuleException {
         super(new ValueRule(ruleEngineManager));
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public ValueRule build() {
         return super.build();
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public ValueRule.AbstractBuilder action(Action var1) {
         return super.action(var1);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public ValueRule.AbstractBuilder operator(OPERATOR var1, Object var2, StringDefinition.STRING_REFERENCE_FORMAT var3) throws RuleException {
         return super.operator(var1, var2, var3);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public ValueRule.AbstractBuilder operator(OPERATOR var1, Object var2) throws RuleException {
         return super.operator(var1, var2);
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public ValueRule.AbstractBuilder operator(OPERATOR var1) throws RuleException {
         return super.operator(var1);
      }
   }

   private static enum DATA_FIELD_NAME {
      TYPE,
      OPERATOR,
      REFERENCE,
      REFERENCE_FORMAT,
      TRANSFORMER,
      MIN_LEN,
      MAX_LEN,
      CUSTOM_COMPONENTS,
      IGNORE_CASE;

      // $VF: synthetic method
      private static ValueRule.DATA_FIELD_NAME[] $values() {
         return new ValueRule.DATA_FIELD_NAME[]{TYPE, OPERATOR, REFERENCE, REFERENCE_FORMAT, TRANSFORMER, MIN_LEN, MAX_LEN, CUSTOM_COMPONENTS, IGNORE_CASE};
      }
   }
}
