package com.zoho.waf.api.http;

import com.zoho.waf.agent.WAFAgentRuleEngineManager;
import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.core.rule.RuleEngineManager;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.pii.PIIType;
import com.zoho.waf.util.format.DataFormat;
import java.util.Set;

public class WAFAppHttpAPICookie extends WAFAppHttpAPIComponent {
   public WAFAppHttpAPICookie(WAFApp app, DataFormat data) throws RuleException, APIException {
      super(app, data);
   }

   public WAFAppHttpAPICookie(String cookieName, String cookieValue) throws RuleException {
      super(cookieName);
      this.initValueRule(cookieValue);
   }

   public WAFAppHttpAPICookie(String cookieName, String cookieValue, Set<PIIType> piiTypes) throws RuleException {
      super(cookieName, piiTypes);
      this.initValueRule(cookieValue);
   }

   private void initValueRule(String cookieValue) throws RuleException {
      if (cookieValue != null) {
         if (this.valueRule == null) {
            RuleEngineManager ruleEngineManager = WAFAgentRuleEngineManager.getInstance();
            this.valueRule = ruleEngineManager.getRuleWithLearning(null, this.name, cookieValue);
         } else {
            this.valueRule.update(cookieValue);
         }
      }
   }
}
