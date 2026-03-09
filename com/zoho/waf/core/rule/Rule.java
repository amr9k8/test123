package com.zoho.waf.core.rule;

import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.core.condition.LogicalExpression;
import com.zoho.waf.core.condition.LogicalOperator;
import com.zoho.waf.core.condition.OPERATOR;
import com.zoho.waf.core.condition.parser.ExpressionParser;
import com.zoho.waf.core.condition.parser.StringExpressionParser;
import com.zoho.waf.core.condition.parser.error.ExpressionParseException;
import com.zoho.waf.core.rule.action.Action;
import com.zoho.waf.core.rule.action.error.ActionException;
import com.zoho.waf.core.type.OperatorInterface;
import com.zoho.waf.core.type.Property;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.date.DateFormat;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public class Rule implements Condition {
   private static final Logger LOGGER = Logger.getLogger(Rule.class.getName());
   public static final String RULE_AUTO_ID = "RULE_AUTO_ID";
   public static final String NAME = "NAME";
   private static final String TAG = "TAG";
   private static final String ENABLED = "ENABLED";
   private static final String MODE = "MODE";
   private static final String EXPRESSION = "EXPRESSION";
   private static final String ACTION = "ACTION";
   private static final String ATTACK = "ATTACK";
   private static final String EXPIRY_TIME = "EXPIRY_TIME";
   private static final String PRIORITY = "PRIORITY";
   protected Rule parent;
   protected long ruleAutoId = -1L;
   protected String name;
   protected String tag;
   private boolean enabled = true;
   protected Mode mode;
   private long expiryTime = -1L;
   private int priority = -1;
   private VALIDATION_MODE validationMode = VALIDATION_MODE.BLOCK;
   protected List<Action> actions;
   protected List<Action> trueActions;
   protected List<Action> falseActions;
   protected Map<String, Rule> tagToRuleMap;
   private String expression;
   private LogicalExpression logicalExpression;
   protected LogicalOperator logicalOperator;
   private RuleEngineManager ruleEngineManager;
   protected List<AttackMeta> attacks;

   public Rule(RuleEngineManager ruleEngineManager) throws RuleException {
      this.ruleEngineManager = ruleEngineManager;
      if (this.ruleEngineManager == null) {
         LOGGER.log(Level.SEVERE, "Rule Engine Manager Initialization failed for rule:{0}", this);
         throw new RuleException(RuleErrorCode.RULE_ENGINE_MANAGER_INITIALIZATION_FAILED);
      }
   }

   public Rule(RuleEngineManager ruleEngineManager, Rule parent, String name) throws RuleException {
      this(ruleEngineManager);
      this.parent = parent;
      this.name = name;
      this.mode = parent != null ? parent.getMode() : Mode.LEARNING;
   }

   public Rule(RuleEngineManager ruleEngineManager, Rule parent, String name, DataFormat data) throws RuleException {
      this(ruleEngineManager, parent, data);
      if (name != null) {
         this.name = name;
      }
   }

   public Rule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      this(ruleEngineManager);
      this.parent = parent;
      if (object != null) {
         this.initialize(object);
         this.initExpression();
      }
   }

   protected void initialize(DataFormat object) throws RuleException {
      this.ruleAutoId = WAFCommonUtil.toLong(object.get("RULE_AUTO_ID"));
      this.name = object.getString("NAME");
      this.tag = object.getString("TAG");
      Object enabled = object.get("ENABLED");
      this.enabled = WAFCommonUtil.isValid(enabled) ? WAFCommonUtil.toBoolean(enabled) : true;
      this.priority = WAFCommonUtil.toInt(object.get("PRIORITY"));
      Collection<DataFormat> actionROs = object.getAllChildAsFormat("ACTION");
      if (actionROs != null && !actionROs.isEmpty()) {
         this.actions = new ArrayList<>(actionROs.size());
         this.trueActions = new ArrayList<>();
         this.falseActions = new ArrayList<>();

         for (DataFormat actionRO : actionROs) {
            try {
               Action action = this.ruleEngineManager.getActionInstance(actionRO);
               this.addAction(action);
            } catch (ActionException var9) {
               LOGGER.log(
                  Level.SEVERE, "Action instansitate failed with exception. Rule Name: {0}, Exception {1}", new Object[]{this.getName(), var9.getMessage()}
               );
               throw new RuleException(RuleErrorCode.ACTION_INITIALIZATION_FAILED, var9);
            }
         }
      }

      String attackNamesAsString = object.getString("ATTACK");
      if (attackNamesAsString != null) {
         List<String> attackNames = StringUtil.splitToList(",", attackNamesAsString);
         this.attacks = new ArrayList<>(attackNames.size());

         for (String attackName : attackNames) {
            AttackMeta attackMeta = AttackMeta.getAttackMetaByName(attackName);
            if (attackMeta == null) {
               LOGGER.log(
                  Level.WARNING, "Attack Meta not found for name: {0}, Rule Name: {1}. so replacing with OTHERS", new Object[]{attackName, this.getName()}
               );
               attackMeta = AttackMeta.OTHERS;
            }

            if (!this.attacks.contains(attackMeta)) {
               this.attacks.add(attackMeta);
            }
         }
      }

      Object modeStr = object.get("MODE");
      if (modeStr != null) {
         this.mode = Mode.valueOf(StringUtil.toUpperCase(modeStr.toString()));
      }

      String expressionStr = object.getString("EXPRESSION");
      if (expressionStr != null) {
         this.expression = expressionStr;
      }

      Object expiryTime = object.get("EXPIRY_TIME");
      if (expiryTime != null) {
         this.expiryTime = DateFormat.yyyy_hyphen_MM_hyphen_dd_space_HH_colon_mm_colon_ss_dot_S.parse(String.valueOf(expiryTime));
      }
   }

   public Rule getPropertyRule(Property property) {
      return null;
   }

   public void setPropertyRule(Property property, Rule rule) {
   }

   private void initExpression() {
      if (this.expression != null) {
         if (this.expression.equals(LogicalOperator.AND.name())) {
            this.logicalOperator = LogicalOperator.AND;
         } else if (this.expression.equals(LogicalOperator.OR.name())) {
            this.logicalOperator = LogicalOperator.OR;
         } else {
            ExpressionParser parser = new StringExpressionParser(this.tagToRuleMap::get);

            try {
               this.logicalExpression = parser.parse(this.expression);
            } catch (ExpressionParseException var3) {
               throw new RuntimeException(RuleErrorCode.ERROR_RULE_EXPRESSION_INVALID.name(), var3);
            }
         }
      } else {
         this.logicalOperator = LogicalOperator.AND;
      }
   }

   public Rule getParent() {
      return this.parent;
   }

   public long getRuleAutoId() {
      return this.ruleAutoId;
   }

   public String getName() {
      return this.name;
   }

   public Mode getMode() {
      return this.mode;
   }

   public boolean isEnabled() {
      return this.enabled;
   }

   public boolean isExpired() {
      return this.expiryTime == -1L ? false : this.expiryTime < System.currentTimeMillis();
   }

   public LogicalExpression getLogicalExpression() {
      return this.logicalExpression;
   }

   public LogicalOperator getLogicalOperator() {
      return this.logicalOperator;
   }

   public boolean isLearningModeEnabled() {
      if (this.mode != null) {
         return Mode.LEARNING.equals(this.getMode());
      } else {
         return this.getParent() != null ? this.getParent().isLearningModeEnabled() : false;
      }
   }

   protected void addRule(Rule rule) {
      if (this.tagToRuleMap == null) {
         this.tagToRuleMap = new HashMap<>();
      }

      this.tagToRuleMap.put(rule.getTag(), rule);
   }

   public Rule getRuleByTag(String tagName) {
      return this.tagToRuleMap == null ? null : this.tagToRuleMap.get(tagName);
   }

   public Map<String, Rule> getTagToRuleMap() {
      return this.tagToRuleMap;
   }

   @Override
   public String getTag() {
      return this.tag != null ? this.tag : this.getName();
   }

   protected void setMode(Mode learning) {
      this.mode = learning;
   }

   @Override
   public Object getReference() {
      return null;
   }

   public OPERATOR getOperator() {
      return null;
   }

   protected void addAction(Action action) {
      this.actions.add(action);
      if (action.getMatchCriteria()) {
         this.trueActions.add(action);
      } else {
         this.falseActions.add(action);
      }
   }

   public List<Action> getActions() {
      return this.actions;
   }

   public List<AttackMeta> getAttacks() {
      return this.attacks;
   }

   public List<Action> getTrueActions() {
      return this.trueActions;
   }

   public List<Action> getFalseActions() {
      return this.falseActions;
   }

   public RuleEngineManager getRuleEngineManager() {
      return this.ruleEngineManager;
   }

   public long getExpiryTime() {
      return this.expiryTime;
   }

   public int getPriority() {
      return this.priority;
   }

   public VALIDATION_MODE getValidationMode() {
      return this.validationMode;
   }

   public void create() throws RuleException {
   }

   public void update(Object input) throws RuleException {
   }

   public DataFormat getData(FormatFactory formatter) {
      DataFormat object = formatter.newInstance();
      if (this.ruleAutoId != -1L) {
         object.put("RULE_AUTO_ID", this.ruleAutoId);
      }

      if (this.name != null) {
         object.put("NAME", this.name);
      }

      if (this.tag != null) {
         object.put("TAG", this.tag);
      }

      if (!this.enabled) {
         object.put("ENABLED", this.enabled);
      }

      if (this.mode != null) {
         object.put("MODE", this.mode);
      }

      if (this.expression != null) {
         object.put("EXPRESSION", this.expression);
      }

      if (this.actions != null) {
         object.putChildViaFormat("ACTION", this.actions.stream().map(action -> {
            return action.getData(formatter);
         }).collect(Collectors.toList()));
      }

      if (this.attacks != null && !this.attacks.isEmpty()) {
         String attacksAsString = this.attacks.stream().map(Enum::name).collect(Collectors.joining(","));
         object.put("ATTACK", attacksAsString);
      }

      if (this.expiryTime != -1L) {
         object.put("EXPIRY_TIME", DateFormat.yyyy_hyphen_MM_hyphen_dd_space_HH_colon_mm_colon_ss_dot_S.format(this.expiryTime));
      }

      if (this.getPriority() != -1) {
         object.put("PRIORITY", this.getPriority());
      }

      return object;
   }

   @Override
   public String toString() {
      return this.getData(FormatFactory.JSON).getOriginal().toString();
   }

   public boolean isEmptyRule() {
      return true;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public OperatorInterface getOperator() {
      return this.getOperator();
   }
}
