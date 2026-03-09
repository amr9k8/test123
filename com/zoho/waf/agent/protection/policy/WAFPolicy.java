package com.zoho.waf.agent.protection.policy;

import com.zoho.waf.agent.WAFAgentRuleEngineManager;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleEngineManager;
import com.zoho.waf.core.rule.RuleErrorCode;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WAFPolicy {
   private static final Logger LOGGER = Logger.getLogger(WAFPolicy.class.getName());
   public static final String POLICY_AUTO_ID = "POLICY_AUTO_ID";
   public static final String NAME = "NAME";
   public static final String ENABLED = "ENABLED";
   public static final String EXPIRY_TIME = "EXPIRY_TIME";
   public static final String COVERAGE = "COVERGAE";
   public static final String API_INCLUDE_LIST = "API_INCLUDE_LIST";
   public static final String API_EXCLUDE_LIST = "API_EXCLUDE_LIST";
   public static final String TYPE = "TYPE";
   private static final String RULE = "RULE";
   protected long policyAutoId = -1L;
   protected String name;
   protected WAFPolicy.POLICY_TYPE type;
   protected boolean enabled;
   protected long expiryTime;
   protected ArrayList<Rule> policyRules;
   protected List<String> apiIncludeList;
   protected List<String> apiExcludeList;

   public WAFPolicy(DataFormat data) throws RuleException {
      this.policyAutoId = WAFCommonUtil.toLong(data.get("POLICY_AUTO_ID"));
      this.name = data.getString("NAME");
      this.enabled = WAFCommonUtil.toBoolean(data.get("ENABLED"));
      this.expiryTime = WAFCommonUtil.toLong(data.get("EXPIRY_TIME"));
      String typeVal = data.getString("TYPE");
      this.type = WAFPolicy.POLICY_TYPE.valueOf(typeVal);
      Collection<DataFormat> protecionRulesData = data.getAllChildAsFormat("RULE");
      if (protecionRulesData != null) {
         this.policyRules = new ArrayList<>();
         RuleEngineManager ruleEngineManager = WAFAgentRuleEngineManager.getInstance();

         for (DataFormat protecionRuleData : protecionRulesData) {
            Rule policyRule = null;

            try {
               policyRule = ruleEngineManager.getRuleInstance(protecionRuleData);
            } catch (RuleException var9) {
               LOGGER.log(
                  Level.SEVERE,
                  "Rule initialization failed for rule \"{0}\" with id \"{1}\" in policy \"{2}\" with id {3} and exception {4}, throwing exception from here",
                  new Object[]{
                     protecionRuleData.getString("NAME"),
                     String.valueOf(protecionRuleData.getString("RULE_AUTO_ID")),
                     this.name,
                     String.valueOf(this.policyAutoId),
                     var9.getMessage()
                  }
               );
               throw var9;
            }

            if (policyRule.isEmptyRule()) {
               LOGGER.log(
                  Level.SEVERE,
                  "Rule intialization for rule \"{0}\" with id \"{1}\" in policy \"{2}\" with id \"{3}\", throwing exception from here",
                  new Object[]{policyRule.getName(), String.valueOf(policyRule.getRuleAutoId()), this.name, String.valueOf(this.policyAutoId)}
               );
               throw new RuleException(RuleErrorCode.RULE_INITIALIZATION_FAILED);
            }

            if (!WAFCommonUtil.isValid((Collection<?>)policyRule.getActions())) {
               LOGGER.log(
                  Level.SEVERE,
                  "Rule initialization failed for rule {0} with id \"{1}\" in policy \"{2}\" with id \"{3}\", throwing exception from here",
                  new Object[]{policyRule.getName(), String.valueOf(policyRule.getRuleAutoId()), this.name, String.valueOf(this.policyAutoId)}
               );
               throw new RuleException(RuleErrorCode.ACTION_INITIALIZATION_FAILED);
            }

            this.policyRules.add(policyRule);
         }

         Collections.sort(this.policyRules, Comparator.comparing(Rule::getPriority));
      }

      String apiIncludeListStr = data.getString("API_INCLUDE_LIST");
      if (apiIncludeListStr != null) {
         this.apiIncludeList = StringUtil.splitToList(',', apiIncludeListStr);
      }

      String apiExcludeListStr = data.getString("API_EXCLUDE_LIST");
      if (apiExcludeListStr != null) {
         this.apiExcludeList = StringUtil.splitToList(',', apiExcludeListStr);
      }
   }

   public long getPolicyAutoId() {
      return this.policyAutoId;
   }

   public String getName() {
      return this.name;
   }

   public boolean isEnabled() {
      return this.enabled;
   }

   public long getExpiryTime() {
      return this.expiryTime;
   }

   public WAFPolicy.POLICY_TYPE getType() {
      return this.type;
   }

   List<String> getAPIExcludeList() {
      return this.apiExcludeList;
   }

   List<String> getAPIIncludeList() {
      return this.apiIncludeList;
   }

   ArrayList<Rule> getPolicyRules() {
      return this.policyRules;
   }

   public boolean isExpired() {
      return this.expiryTime == -1L ? false : this.expiryTime < System.currentTimeMillis();
   }

   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      if (this.policyAutoId != -1L) {
         data.put("POLICY_AUTO_ID", this.policyAutoId);
      }

      data.put("NAME", this.getName());
      data.put("ENABLED", this.isEnabled());
      data.put("TYPE", this.getType().toString());
      if (this.getExpiryTime() != -1L) {
         data.put("EXPIRY_TIME", this.getExpiryTime());
      }

      if (this.policyRules != null) {
         Collection<DataFormat> ipRulesData = new ArrayList<>();

         for (Rule rule : this.policyRules) {
            ipRulesData.add(rule.getData(formatter));
         }

         data.putChildViaFormat("RULE", ipRulesData);
      }

      if (this.getAPIIncludeList() != null) {
         data.put("API_INCLUDE_LIST", StringUtil.joinToString(this.getAPIIncludeList()));
      }

      if (this.getAPIExcludeList() != null) {
         data.put("API_EXCLUDE_LIST", StringUtil.joinToString(this.getAPIExcludeList()));
      }

      return data;
   }

   public static enum POLICY_SCOPE_COVERAGE {
      INCLUDE_LIST,
      EXCLUDE_LIST;

      // $VF: synthetic method
      private static WAFPolicy.POLICY_SCOPE_COVERAGE[] $values() {
         return new WAFPolicy.POLICY_SCOPE_COVERAGE[]{INCLUDE_LIST, EXCLUDE_LIST};
      }
   }

   public static enum POLICY_TYPE {
      PORTAL,
      APP,
      API;

      // $VF: synthetic method
      private static WAFPolicy.POLICY_TYPE[] $values() {
         return new WAFPolicy.POLICY_TYPE[]{PORTAL, APP, API};
      }
   }
}
