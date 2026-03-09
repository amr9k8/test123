package com.zoho.waf.agent.protection.policy;

import com.zoho.waf.agent.WAFAPITransaction;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.core.type.IP;
import com.zoho.waf.agent.error.ProtectionPolicyException;
import com.zoho.waf.agent.http.HttpAccessTracker;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.event.AppAPIAccessEvent;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.IPRule;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.action.Action;
import com.zoho.waf.core.validator.ValueValidator;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.util.constant.AppConstant;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WAFRemoteIPProtectionPolicyValidator extends WAFProtectionPolicyValidator {
   private static final Logger LOGGER = Logger.getLogger(WAFRemoteIPProtectionPolicyValidator.class.getName());
   private WAFRemoteIPProtectionPolicy remoteIPProtectionPolicy;

   public WAFRemoteIPProtectionPolicyValidator(
      WAFAgentProxy agentProxy, WAFRemoteIPProtectionPolicy remoteIPProtectionPolicy, HttpAccessTracker tracker, HttpAPIDefinition apiDefinition
   ) {
      super(agentProxy, tracker, apiDefinition);
      this.remoteIPProtectionPolicy = remoteIPProtectionPolicy;
   }

   @Override
   public void validate() throws ProtectionPolicyException {
      String remoteAddr = this.apiRequest.getRemoteAddr();
      IP ip = new IP(remoteAddr);
      if (!AppConstant.AGENT_SCOPED_URLS.isAgentUrl(this.apiRequest.getPath())) {
         if (!this.remoteIPProtectionPolicy.allowInternal() || !ip.isInternal()) {
            List<Rule> remoteIPProtectionRules = this.remoteIPProtectionPolicy.getPolicyRules();
            if (remoteIPProtectionRules != null) {
               Boolean result = null;

               for (Rule remoteIPProtectionRule : remoteIPProtectionRules) {
                  if (remoteIPProtectionRule.isEnabled() && !remoteIPProtectionRule.isExpired()) {
                     Boolean ipRuleResult = this.validateIPRule((IPRule)remoteIPProtectionRule, ip);
                     if (ipRuleResult != null) {
                        if (result == null) {
                           result = false;
                        }

                        result = ipRuleResult || result;
                        if (this.remoteIPProtectionPolicy.isSkipOthers() && result) {
                           break;
                        }
                     }
                  }
               }

               if (result != null && !result) {
                  this.doAction(ProtectionPolicyException.ProtectonPolicyErrorCode.NOT_AN_ALLOWED_IP, ip.toString(), Action.ACTION_TYPE.BLOCK, null, -1L);
               }
            }
         }
      }
   }

   private Boolean validateIPRule(IPRule remoteIPProtectionRule, IP ip) throws ProtectionPolicyException {
      Action ruleAction = remoteIPProtectionRule.getActions().get(0);
      if (remoteIPProtectionRule.isTOR() && ip.isTor()) {
         this.doAction(
            ProtectionPolicyException.ProtectonPolicyErrorCode.TOR_ACCESS,
            ip.toString(),
            ruleAction.getType(),
            remoteIPProtectionRule.getName(),
            remoteIPProtectionRule.getRuleAutoId()
         );
      }

      if (remoteIPProtectionRule.isMalicious() && ip.isMalicious()) {
         this.doAction(
            ProtectionPolicyException.ProtectonPolicyErrorCode.MALICIOUS_ACCESS,
            ip.toString(),
            ruleAction.getType(),
            remoteIPProtectionRule.getName(),
            remoteIPProtectionRule.getRuleAutoId()
         );
      }

      if (remoteIPProtectionRule.isProxy() && ip.isProxy()) {
         this.doAction(
            ProtectionPolicyException.ProtectonPolicyErrorCode.PROXY_ACCESS,
            ip.toString(),
            ruleAction.getType(),
            remoteIPProtectionRule.getName(),
            remoteIPProtectionRule.getRuleAutoId()
         );
      }

      if (remoteIPProtectionRule.isBot() && ip.isBot()) {
         this.doAction(
            ProtectionPolicyException.ProtectonPolicyErrorCode.BOT_ACCESS,
            ip.toString(),
            ruleAction.getType(),
            remoteIPProtectionRule.getName(),
            remoteIPProtectionRule.getRuleAutoId()
         );
      }

      if (remoteIPProtectionRule.isAnonymous() && ip.isAnonymous()) {
         this.doAction(
            ProtectionPolicyException.ProtectonPolicyErrorCode.ANONYMOUS_ACCESS,
            ip.toString(),
            ruleAction.getType(),
            remoteIPProtectionRule.getName(),
            remoteIPProtectionRule.getRuleAutoId()
         );
      }

      Boolean result = null;

      try {
         if ((result == null || result) && remoteIPProtectionRule.isInternal()) {
            result = ip.isInternal();
         }

         if (result == null || result) {
            if (remoteIPProtectionRule.getIPGroupID() != -1L) {
               result = this.agentProxy.getWAFPortal().ipGroupContains(remoteIPProtectionRule.getIPGroupID(), ip);
            } else if (remoteIPProtectionRule.getIP() != -1L) {
               result = remoteIPProtectionRule.getIP() == ip.getIPv4AsLong();
            } else if (remoteIPProtectionRule.getOperator() != null) {
               ValueValidator validator = new ValueValidator(remoteIPProtectionRule, ip);
               result = validator.validateInput();
            }
         }
      } catch (ParseException | RuleException | ValidationException var6) {
         throw new ProtectionPolicyException(ProtectionPolicyException.ProtectonPolicyErrorCode.PROTECTION_POLICY_VALIDATION_FAILED, var6);
      }

      if (result != null) {
         if (ruleAction.getType() == Action.ACTION_TYPE.ALLOW) {
            return result;
         }

         if (result) {
            this.doAction(
               ProtectionPolicyException.ProtectonPolicyErrorCode.BLACKLISTED_IP,
               ip.toString(),
               ruleAction.getType(),
               remoteIPProtectionRule.getName(),
               remoteIPProtectionRule.getRuleAutoId()
            );
         }
      }

      return null;
   }

   private void doAction(
      ProtectionPolicyException.ProtectonPolicyErrorCode errorCode, String remoteIP, Action.ACTION_TYPE actionType, String ruleName, long ruleID
   ) throws ProtectionPolicyException {
      String eventName = errorCode.toString();
      AppAPIAccessEvent apiAccessEvent = new AppAPIAccessEvent(eventName, this.apiRequest);
      if (actionType == Action.ACTION_TYPE.BLOCK) {
         if (!"learning".equals(this.remoteIPProtectionPolicy.getMode())) {
            LOGGER.log(
               Level.SEVERE,
               "Request blocked due to {0} with remote ip {1}.  Validated by policy {2}, with id {3} and rule {4} with id {5}",
               new Object[]{
                  eventName,
                  remoteIP,
                  this.remoteIPProtectionPolicy.getName(),
                  String.valueOf(this.remoteIPProtectionPolicy.getPolicyAutoId()),
                  ruleName,
                  String.valueOf(ruleID)
               }
            );
            WAFAPITransaction.getInstance().trackBlockedEvent(apiAccessEvent);
            throw new ProtectionPolicyException(errorCode);
         }

         LOGGER.log(
            Level.SEVERE,
            "Suspected request due to {0} with remote ip {1}. Validated by policy {2}, with id {3} and rule {4} with id {5}",
            new Object[]{
               eventName,
               remoteIP,
               this.remoteIPProtectionPolicy.getName(),
               String.valueOf(this.remoteIPProtectionPolicy.getPolicyAutoId()),
               ruleName,
               String.valueOf(ruleID)
            }
         );
         WAFAPITransaction.getInstance().trackSuspectedEvent(apiAccessEvent);
      } else if (actionType == Action.ACTION_TYPE.EVENT) {
         LOGGER.log(
            Level.SEVERE,
            "Suspected request due to {0} with remote ip {1}.  Validated by policy {2}, with id {3} and rule {4} with id {5}",
            new Object[]{
               eventName,
               remoteIP,
               this.remoteIPProtectionPolicy.getName(),
               String.valueOf(this.remoteIPProtectionPolicy.getPolicyAutoId()),
               ruleName,
               String.valueOf(ruleID)
            }
         );
         WAFAPITransaction.getInstance().trackSuspectedEvent(apiAccessEvent);
      }
   }
}
