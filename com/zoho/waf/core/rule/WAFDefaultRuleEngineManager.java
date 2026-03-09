package com.zoho.waf.core.rule;

import com.zoho.waf.core.template.Template;
import com.zoho.waf.core.type.IP;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public final class WAFDefaultRuleEngineManager extends RuleEngineManager {
   private static final Logger LOGGER = Logger.getLogger(WAFDefaultRuleEngineManager.class.getName());
   private static final WAFDefaultRuleEngineManager WAF_DEFAULT_RULE_ENGINE_MANAGER;

   @Override
   public Pattern getRegex(String regexName) {
      return null;
   }

   public static WAFDefaultRuleEngineManager getInstance() throws RuleException {
      if (WAF_DEFAULT_RULE_ENGINE_MANAGER == null) {
         throw new RuleException(RuleErrorCode.RULE_ENGINE_MANAGER_INITIALIZATION_FAILED);
      } else {
         return WAF_DEFAULT_RULE_ENGINE_MANAGER;
      }
   }

   @Override
   public List<String> getList(String key) {
      return null;
   }

   @Override
   public Template getTemplate(String templateName) {
      return null;
   }

   @Override
   public boolean ipGroupContains(long groupID, IP ip) {
      return false;
   }

   static {
      WAFDefaultRuleEngineManager serverRuleEngineManager = null;

      try {
         serverRuleEngineManager = new WAFDefaultRuleEngineManager();
      } catch (Throwable var2) {
         LOGGER.log(Level.SEVERE, "Exception while loading the DefaultRuleEngineManager :{0}", var2);
      }

      WAF_DEFAULT_RULE_ENGINE_MANAGER = serverRuleEngineManager;
   }
}
