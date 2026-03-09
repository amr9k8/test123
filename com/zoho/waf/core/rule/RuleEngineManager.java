package com.zoho.waf.core.rule;

import com.zoho.waf.core.condition.OPERATOR;
import com.zoho.waf.core.parser.DomainParser;
import com.zoho.waf.core.parser.Parser;
import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.action.Action;
import com.zoho.waf.core.rule.action.RuleAction;
import com.zoho.waf.core.rule.action.error.ActionException;
import com.zoho.waf.core.rule.transformer.SplitTransformer;
import com.zoho.waf.core.rule.transformer.Transformer;
import com.zoho.waf.core.template.JSONArrayTemplateValidator;
import com.zoho.waf.core.template.JSONObjectTemplateValidator;
import com.zoho.waf.core.template.PropertiesTemplateValidator;
import com.zoho.waf.core.template.Template;
import com.zoho.waf.core.type.IP;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.util.TypeDiscovery;
import com.zoho.waf.core.validator.ArrayValidator;
import com.zoho.waf.core.validator.BlobValidator;
import com.zoho.waf.core.validator.BooleanValidator;
import com.zoho.waf.core.validator.CollectionInputValidator;
import com.zoho.waf.core.validator.DomainValidator;
import com.zoho.waf.core.validator.HttpRequestValidator;
import com.zoho.waf.core.validator.HttpResponseValidator;
import com.zoho.waf.core.validator.IndexValuePairRuleSetValidator;
import com.zoho.waf.core.validator.IndexValuePairValidator;
import com.zoho.waf.core.validator.KeyValuePairRuleSetValidator;
import com.zoho.waf.core.validator.KeyValuePairValidator;
import com.zoho.waf.core.validator.MapValidator;
import com.zoho.waf.core.validator.NumericValidator;
import com.zoho.waf.core.validator.RuleComponentSetValidator;
import com.zoho.waf.core.validator.RuleSetValidator;
import com.zoho.waf.core.validator.Validator;
import com.zoho.waf.core.validator.ValueValidator;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.format.DataFormat;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public abstract class RuleEngineManager {
   private static final Logger LOGGER = Logger.getLogger(RuleEngineManager.class.getName());
   private static final Map<TypeDefinition.TYPE, RuleEngineManager.RULE_MANAGER> RULE_ENGINE_MANAGER = new HashMap<>();

   public Rule getRuleInstance(DataFormat dataFormat) throws RuleException {
      return this.getRuleInstance(null, dataFormat);
   }

   public Rule getRuleInstance(Rule parent, DataFormat dataFormat) throws RuleException {
      String type = dataFormat.getString("TYPE");
      if (type != null) {
         TypeDefinition.TYPE typeObj = TypeDefinition.TYPE.valueOf(TypeDefinition.TYPE.class, StringUtil.toUpperCase(type));
         return this.getRuleInstance(parent, typeObj, dataFormat);
      } else {
         return null;
      }
   }

   public Rule getRuleInstance(Rule parent, TypeDefinition.TYPE type, DataFormat dataFormat) throws RuleException {
      RuleManager ruleManager = this.getRuleManager(type);
      Class<? extends Rule> classOfRule = null;
      if (ruleManager != null) {
         classOfRule = ruleManager.getRule();
      }

      if (classOfRule == null) {
         LOGGER.log(Level.SEVERE, "No rule class found for given rule type. Rule Type: {0}", type);
         throw new RuleException(RuleErrorCode.RULE_INITIALIZATION_FAILED);
      } else {
         try {
            Rule rule = classOfRule.getDeclaredConstructor(RuleEngineManager.class, Rule.class, DataFormat.class).newInstance(this, parent, dataFormat);
            if (rule.isEmptyRule()) {
               LOGGER.log(Level.SEVERE, "Empty rule not allowed. Rule: {0}", dataFormat.getOriginal());
               throw new RuleException(RuleErrorCode.INVALID_RULE);
            } else {
               return rule;
            }
         } catch (ReflectiveOperationException var7) {
            LOGGER.log(Level.SEVERE, "Rule instance creation failed. Rule Type: {0}", type);
            throw new RuleException(RuleErrorCode.RULE_INITIALIZATION_FAILED, (Throwable)(var7.getCause() != null ? var7.getCause() : var7));
         }
      }
   }

   public Rule getRuleWithLearning(Rule parent, Object value) {
      return this.getRuleWithLearning(parent, parent != null ? parent.getName() : null, value);
   }

   public Rule getRuleWithLearning(Rule parent, String name, Object value) {
      Object object = TypeDiscovery.getTypeObject(value);
      TypeDefinition.TYPE type = TypeDiscovery.objectToType(object);
      Class<? extends Rule> classOfRule = null;
      RuleManager ruleManager = this.getRuleManager(type);
      if (ruleManager != null) {
         classOfRule = ruleManager.getRule();
      }

      if (classOfRule == null) {
         LOGGER.log(Level.SEVERE, "No rule class found for given rule type. Rule Type: {0}", type);
         throw new RuntimeException(RuleErrorCode.RULE_INITIALIZATION_FAILED.getMessage());
      } else {
         try {
            if (RuleSet.class.isAssignableFrom(classOfRule)) {
               RuleSet policy = (RuleSet)classOfRule.getDeclaredConstructor(RuleEngineManager.class, Rule.class, String.class).newInstance(this, parent, name);
               policy.setMode(Mode.LEARNING);
               policy.createAndUpdate(object);
               return policy;
            } else {
               Rule rule = classOfRule.getDeclaredConstructor(RuleEngineManager.class, Rule.class, String.class, Object.class)
                  .newInstance(this, parent, name, object);
               rule.setMode(Mode.LEARNING);
               rule.create();
               return rule;
            }
         } catch (Exception var9) {
            throw new RuntimeException(var9);
         }
      }
   }

   public Rule getRuleInstance(Rule parent, DataFormat object, String key, boolean isLearnAllowed) throws RuleException {
      DataFormat representationObject = object.getFirstChildAsFormat(key);
      Rule rule = null;
      if (representationObject != null) {
         rule = this.getRuleInstance(parent, representationObject);
      } else {
         String identifier = this.getRuleId(key, object);
         if (identifier != null) {
            rule = new ValueRule(this, parent, identifier);
         }
      }

      if (rule != null) {
         if (rule.getMode() == null) {
            if (!isLearnAllowed) {
               rule.setMode(Mode.CONTROL);
            }
         } else if (rule.getMode() == Mode.LEARNING && !isLearnAllowed) {
            rule.setMode(Mode.CONTROL);
         }
      }

      return rule;
   }

   private String getRuleId(String key, DataFormat object) {
      Object id = object.get(this.getNameByID(key));
      return id != null && id instanceof Long ? Long.toString((Long)id) : null;
   }

   public String getNameByID(String name) {
      return name + "_RULE_ID";
   }

   public Validator getValidatorInstance(Rule rule, Object input) throws RuleException {
      if (rule == null) {
         LOGGER.log(Level.SEVERE, "Null Rule passed");
         throw new RuleException(RuleErrorCode.ERROR_VALIDATOR_NOT_FOUND);
      } else {
         if (rule instanceof CollectionInputRule) {
            CollectionInputRule collectionInputRule = (CollectionInputRule)rule;
            TypeDefinition.TYPE type = collectionInputRule.getAssociatedType();
            if (type != null) {
               if (OPERATOR.TEMPLATE_MATCH.equals(collectionInputRule.getOperator())) {
                  return this.newTemplateValidatorInstance(type, ValueRule.class, collectionInputRule, input);
               }

               return this.newValidatorInstance(type, CollectionInputRule.class, rule, input);
            }
         } else if (rule instanceof ValueRule) {
            ValueRule valueRule = (ValueRule)rule;
            TypeDefinition.TYPE type = valueRule.getAssociatedType();
            if (type != null) {
               return this.newValidatorInstance(type, ValueRule.class, rule, input);
            }
         } else {
            if (rule instanceof RuleSet) {
               RuleSet ruleset = (RuleSet)rule;
               return this.getRuleSetValidatorInstance(ruleset, input);
            }

            if (rule instanceof BlobRule) {
               return new BlobValidator(rule, input);
            }
         }

         LOGGER.log(Level.SEVERE, "Validator not found for the Rule Class: {0}", rule.getClass().getTypeName());
         throw new RuleException(RuleErrorCode.ERROR_VALIDATOR_NOT_FOUND);
      }
   }

   public RuleSetValidator getRuleSetValidatorInstance(RuleSet ruleset, Object input) throws RuleException {
      TypeDefinition.TYPE type = ruleset.getRuleSetType();
      if (type != null) {
         return (RuleSetValidator)this.newValidatorInstance(type, RuleSet.class, ruleset, input);
      } else {
         LOGGER.log(Level.SEVERE, "Rule Set Validator not found for the Rule Set Class: {0}", ruleset.getClass().getTypeName());
         throw new RuleException(RuleErrorCode.ERROR_VALIDATOR_NOT_FOUND);
      }
   }

   private Validator newTemplateValidatorInstance(TypeDefinition.TYPE type, Class<?> ruleClass, ValueRule rule, Object input) throws RuleException {
      switch (type) {
         case JSONOBJECT:
            return new JSONObjectTemplateValidator(rule, input);
         case JSONARRAY:
            return new JSONArrayTemplateValidator(rule, input);
         case PROPERTIES:
            return new PropertiesTemplateValidator(rule, input);
         default:
            LOGGER.log(Level.SEVERE, " Template Validator not found for the type: {0}", type);
            throw new RuleException(RuleErrorCode.TEMPLATE_VALIDATOR_NOT_FOUND);
      }
   }

   private Validator newValidatorInstance(TypeDefinition.TYPE type, Class<?> ruleClass, Rule rule, Object input) throws RuleException {
      RuleManager ruleManager = this.getRuleManager(type);
      Class<? extends Validator> classOfRule = null;
      if (ruleManager != null) {
         classOfRule = ruleManager.getValidator();
      }

      if (classOfRule == null) {
         LOGGER.log(Level.SEVERE, "No validator found for given type. Rule Type: {0}", type);
         throw new RuleException(RuleErrorCode.VALIDATOR_INITIALIZATION_FAILED);
      } else {
         try {
            return classOfRule.getDeclaredConstructor(ruleClass, Object.class).newInstance(rule, input);
         } catch (ReflectiveOperationException var8) {
            LOGGER.log(Level.SEVERE, "Validator initialization failed. Rule Type: {0}", type);
            throw new RuleException(RuleErrorCode.VALIDATOR_INITIALIZATION_FAILED, (Throwable)(var8.getCause() != null ? var8.getCause() : var8));
         }
      }
   }

   protected RuleManager getRuleManager(TypeDefinition.TYPE type) {
      return RULE_ENGINE_MANAGER.containsKey(type) ? RULE_ENGINE_MANAGER.get(type) : null;
   }

   public Parser getParserInstance(TypeDefinition.TYPE type, String input) throws ParseException {
      RuleManager ruleManager = this.getRuleManager(type);
      Class<? extends Parser> classOfParser = null;
      if (ruleManager != null) {
         classOfParser = ruleManager.getParser();
      }

      try {
         if (classOfParser != null) {
            return classOfParser.getDeclaredConstructor(String.class).newInstance(input);
         } else {
            LOGGER.log(Level.SEVERE, "Parser is not found for the type:{0}", type);
            throw new ParseException(ParseErrorCode.PARSER_INITIALIZATION_FAILED);
         }
      } catch (ReflectiveOperationException var6) {
         LOGGER.log(Level.SEVERE, "Parser is not found for the type:{0}", type);
         throw new ParseException(ParseErrorCode.PARSER_INITIALIZATION_FAILED, (Throwable)(var6.getCause() != null ? var6.getCause() : var6));
      }
   }

   public Action getActionInstance(DataFormat actionRO) throws ActionException, RuleException {
      String type = actionRO.getString("TYPE");
      if (type != null) {
         Action.ACTION_TYPE typeObj = Action.ACTION_TYPE.valueOf(StringUtil.toUpperCase(type));
         switch (typeObj) {
            case EVENT:
            case COUNT:
            case RULE:
               return new RuleAction(this, actionRO);
         }
      }

      LOGGER.log(Level.SEVERE, "Invalid Action Type:{0} for WAFAgentRuleEngineManager", type);
      throw new ActionException(RuleErrorCode.INVALID_ACTION_TYPE);
   }

   public abstract Pattern getRegex(String var1);

   public abstract List<String> getList(String var1);

   public Transformer getTransformerInstance(DataFormat object) throws RuleException {
      String typeAsString = object.getString("TRANSFORMER_TYPE");
      if (typeAsString != null) {
         Transformer.TRANSFORMER_TYPE type = Transformer.TRANSFORMER_TYPE.valueOf(StringUtil.toUpperCase(typeAsString));
         switch (type) {
            case SPLIT:
               return new SplitTransformer(object);
         }
      }

      LOGGER.log(Level.SEVERE, "Invalid Trans formerType:{0} for WAFAgentRuleEngineManager", typeAsString);
      throw new RuleException(RuleErrorCode.INVALID_TRANSFORMER_TYPE);
   }

   public abstract Template getTemplate(String var1);

   public abstract boolean ipGroupContains(long var1, IP var3) throws RuleException;

   public boolean hasIPGroup(long groupID) {
      return false;
   }

   static {
      for (RuleEngineManager.RULE_MANAGER manager : RuleEngineManager.RULE_MANAGER.values()) {
         RULE_ENGINE_MANAGER.put(manager.getType(), manager);
      }
   }

   private static enum RULE_MANAGER implements RuleManager {
      COLLECTION(TypeDefinition.TYPE.COLLECTION, CollectionInputRule.class, CollectionInputValidator.class),
      MAP(TypeDefinition.TYPE.MAP, MapCollectionRule.class, MapValidator.class),
      ARRAY(TypeDefinition.TYPE.ARRAY, ArrayRule.class, ArrayValidator.class),
      STRING(TypeDefinition.TYPE.STRING, ValueRule.class, ValueValidator.class),
      HTTP_REQUEST(TypeDefinition.TYPE.HTTP_REQUEST, HttpRequestRule.class, HttpRequestValidator.class),
      HTTP_RESPONSE(TypeDefinition.TYPE.HTTP_RESPONSE, HttpResponseRule.class, HttpResponseValidator.class),
      KEY_VALUE_PAIR(TypeDefinition.TYPE.KEY_VALUE_PAIR, KeyValuePairRule.class, KeyValuePairValidator.class),
      INDEX_VALUE_PAIR(TypeDefinition.TYPE.INDEX_VALUE_PAIR, IndexValuePairRule.class, IndexValuePairValidator.class),
      BOOLEAN(TypeDefinition.TYPE.BOOLEAN, null, BooleanValidator.class),
      DOUBLE(TypeDefinition.TYPE.DOUBLE, NumericRule.class, NumericValidator.class),
      FLOAT(TypeDefinition.TYPE.FLOAT, NumericRule.class, NumericValidator.class),
      INT(TypeDefinition.TYPE.INT, NumericRule.class, NumericValidator.class),
      LONG(TypeDefinition.TYPE.LONG, NumericRule.class, NumericValidator.class),
      SHORT(TypeDefinition.TYPE.SHORT, NumericRule.class, NumericValidator.class),
      DOMAIN(TypeDefinition.TYPE.DOMAIN, DomainRule.class, DomainValidator.class, DomainParser.class),
      RULESET(TypeDefinition.TYPE.RULESET, RuleSet.class, RuleSetValidator.class),
      KEY_VALUE_PAIR_SET(TypeDefinition.TYPE.KEY_VALUE_PAIR_SET, KeyValuePairRuleSet.class, KeyValuePairRuleSetValidator.class),
      INDEX_VALUE_PAIR_SET(TypeDefinition.TYPE.INDEX_VALUE_PAIR_SET, IndexValuePairRuleSet.class, IndexValuePairRuleSetValidator.class),
      RULE_COMPONENT_SET(TypeDefinition.TYPE.RULE_COMPONENT_SET, RuleComponentSet.class, RuleComponentSetValidator.class);

      private TypeDefinition.TYPE type;
      private Class<? extends Rule> rule;
      private Class<? extends Validator> validator;
      private Class<? extends Parser> parser;

      private RULE_MANAGER(TypeDefinition.TYPE type, Class<? extends Rule> rule, Class<? extends Validator> validator, Class<? extends Parser> parser) {
         this.type = type;
         this.rule = rule;
         this.validator = validator;
         this.parser = parser;
      }

      private RULE_MANAGER(TypeDefinition.TYPE type, Class<? extends Rule> rule, Class<? extends Validator> validator) {
         this.type = type;
         this.rule = rule;
         this.validator = validator;
      }

      @Override
      public Class<? extends Parser> getParser() {
         return this.parser;
      }

      @Override
      public TypeDefinition.TYPE getType() {
         return this.type;
      }

      @Override
      public Class<? extends Rule> getRule() {
         return this.rule;
      }

      @Override
      public Class<? extends Validator> getValidator() {
         return this.validator;
      }

      // $VF: synthetic method
      private static RuleEngineManager.RULE_MANAGER[] $values() {
         return new RuleEngineManager.RULE_MANAGER[]{
            COLLECTION,
            MAP,
            ARRAY,
            STRING,
            HTTP_REQUEST,
            HTTP_RESPONSE,
            KEY_VALUE_PAIR,
            INDEX_VALUE_PAIR,
            BOOLEAN,
            DOUBLE,
            FLOAT,
            INT,
            LONG,
            SHORT,
            DOMAIN,
            RULESET,
            KEY_VALUE_PAIR_SET,
            INDEX_VALUE_PAIR_SET,
            RULE_COMPONENT_SET
         };
      }
   }
}
