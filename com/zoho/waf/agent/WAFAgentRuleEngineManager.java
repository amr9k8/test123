package com.zoho.waf.agent;

import com.zoho.waf.agent.attack_indicators.AttackIndicatorList;
import com.zoho.waf.agent.core.parser.DomainParser;
import com.zoho.waf.agent.core.parser.IPParser;
import com.zoho.waf.agent.core.rule.action.EventAction;
import com.zoho.waf.core.parser.Parser;
import com.zoho.waf.core.rule.DomainRule;
import com.zoho.waf.core.rule.IPRule;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleEngineManager;
import com.zoho.waf.core.rule.RuleErrorCode;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.RuleManager;
import com.zoho.waf.core.rule.action.Action;
import com.zoho.waf.core.rule.action.AllowAction;
import com.zoho.waf.core.rule.action.BlockAction;
import com.zoho.waf.core.rule.action.CaptchaAction;
import com.zoho.waf.core.rule.action.error.ActionException;
import com.zoho.waf.core.template.Template;
import com.zoho.waf.core.type.IP;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.validator.DomainValidator;
import com.zoho.waf.core.validator.IPValidator;
import com.zoho.waf.core.validator.Validator;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.format.DataFormat;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public class WAFAgentRuleEngineManager extends RuleEngineManager {
   private static final Logger LOGGER = Logger.getLogger(WAFAgentRuleEngineManager.class.getName());
   private WAFAgentProxy wafAgentProxy;
   private static final Map<TypeDefinition.TYPE, WAFAgentRuleEngineManager.AGENT_MANAGER> AGENT_TYPE_MANAGER = new HashMap<>();
   private static WAFAgentRuleEngineManager wafAgentRuleEngineManager;

   private WAFAgentRuleEngineManager(WAFAgentProxy wafAgentProxy) {
      this.wafAgentProxy = wafAgentProxy;
   }

   public static void init(WAFAgentProxy wafAgentProxy) throws RuleException {
      if (wafAgentRuleEngineManager == null) {
         WAFAgentRuleEngineManager agentRuleEngineManager = null;

         try {
            agentRuleEngineManager = new WAFAgentRuleEngineManager(wafAgentProxy);
         } catch (Throwable var3) {
            LOGGER.log(Level.SEVERE, "Exception while loading the WAFAgentRuleEngineManager :{0}", var3);
         }

         wafAgentRuleEngineManager = agentRuleEngineManager;
      } else {
         LOGGER.log(Level.SEVERE, "Agent Rule Engine Manager can be initialized only once");
         throw new RuleException(RuleErrorCode.RULE_ENGINE_MANAGER_ALREADY_INITIALIZED);
      }
   }

   @Override
   protected RuleManager getRuleManager(TypeDefinition.TYPE type) {
      WAFAgentRuleEngineManager.AGENT_MANAGER agentManager = AGENT_TYPE_MANAGER.get(type);
      return (RuleManager)(agentManager != null ? agentManager : super.getRuleManager(type));
   }

   @Override
   public Action getActionInstance(DataFormat actionRO) throws ActionException, RuleException {
      String type = actionRO.getString("TYPE");
      if (type != null) {
         Action.ACTION_TYPE typeObj = Action.ACTION_TYPE.valueOf(StringUtil.toUpperCase(type));
         switch (typeObj) {
            case ALLOW:
               return new AllowAction(actionRO);
            case BLOCK:
               return new BlockAction(actionRO);
            case CAPTCHA:
               return new CaptchaAction(actionRO);
            case EVENT:
               return new EventAction(this.wafAgentProxy, actionRO);
         }
      }

      return super.getActionInstance(actionRO);
   }

   @Override
   public Pattern getRegex(String key) {
      Pattern pattern = this.wafAgentProxy.getWAFAppRegex(key);
      if (pattern == null) {
         pattern = this.wafAgentProxy.getWAFPortalRegex(key);
      }

      return pattern;
   }

   @Override
   public List<String> getList(String key) {
      if (this.wafAgentProxy.isAttackIndicatorListsEnabled()) {
         AttackIndicatorList attackIndicatorList = this.wafAgentProxy.getAttackIndicatorLists().get(key);
         if (attackIndicatorList != null) {
            return attackIndicatorList.getAttackIndicators();
         }
      }

      return null;
   }

   public static WAFAgentRuleEngineManager getInstance() throws RuleException {
      if (wafAgentRuleEngineManager == null) {
         throw new RuleException(RuleErrorCode.RULE_ENGINE_MANAGER_INITIALIZATION_FAILED);
      } else {
         return wafAgentRuleEngineManager;
      }
   }

   @Override
   public Template getTemplate(String templateName) {
      return this.wafAgentProxy.getWAFApp().getTemplate(templateName);
   }

   @Override
   public boolean ipGroupContains(long groupID, IP ip) throws RuleException {
      Boolean result = this.wafAgentProxy.getWAFPortal().ipGroupContains(groupID, ip);
      return result != null ? result : false;
   }

   @Override
   public boolean hasIPGroup(long groupID) {
      return this.wafAgentProxy.getWAFPortal().hasGroup(groupID);
   }

   static {
      for (WAFAgentRuleEngineManager.AGENT_MANAGER manager : WAFAgentRuleEngineManager.AGENT_MANAGER.values()) {
         AGENT_TYPE_MANAGER.put(manager.getType(), manager);
      }
   }

   private static enum AGENT_MANAGER implements RuleManager {
      IP(TypeDefinition.TYPE.IP, IPRule.class, IPValidator.class, IPParser.class),
      DOMAIN(TypeDefinition.TYPE.DOMAIN, DomainRule.class, DomainValidator.class, DomainParser.class);

      private TypeDefinition.TYPE type;
      private Class<? extends Rule> rule;
      private Class<? extends Validator> validator;
      private Class<? extends Parser> parser;

      private AGENT_MANAGER(TypeDefinition.TYPE type, Class<? extends Rule> rule, Class<? extends Validator> validator, Class<? extends Parser> parser) {
         this.type = type;
         this.rule = rule;
         this.validator = validator;
         this.parser = parser;
      }

      private AGENT_MANAGER(TypeDefinition.TYPE type, Class<? extends Rule> rule, Class<? extends Validator> validator) {
         this.type = type;
         this.rule = rule;
         this.validator = validator;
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

      @Override
      public Class<? extends Parser> getParser() {
         return this.parser;
      }

      // $VF: synthetic method
      private static WAFAgentRuleEngineManager.AGENT_MANAGER[] $values() {
         return new WAFAgentRuleEngineManager.AGENT_MANAGER[]{IP, DOMAIN};
      }
   }
}
