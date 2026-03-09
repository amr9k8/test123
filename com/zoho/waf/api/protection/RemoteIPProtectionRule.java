package com.zoho.waf.api.protection;

import com.zoho.waf.agent.WAFAgentRuleEngineManager;
import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleErrorCode;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.type.def.IPDefinition;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RemoteIPProtectionRule extends HttpAPIProtectionRule {
   private static final Logger LOGGER = Logger.getLogger(RemoteIPProtectionRule.class.getName());
   private static final String REMOTE_IP = "REMOTE_IP";
   private static final String BLOCK_TOR_ACCESS = "BLOCK_TOR_ACCESS";
   private static final String BLOCK_MALICIOUS = "BLOCK_MALICIOUS";
   private Rule remoteIpRule;
   private boolean blockTorAccess;
   private boolean isInternal;
   private boolean isBlockMalicious;

   public RemoteIPProtectionRule(WAFApp app, DataFormat ro) throws RuleException, APIException {
      super(app, ro);
      DataFormat ipRuleData = ro.getFirstChildAsFormat("REMOTE_IP");
      if (ipRuleData != null) {
         this.remoteIpRule = WAFAgentRuleEngineManager.getInstance().getRuleInstance(ipRuleData);
      }

      this.blockTorAccess = WAFCommonUtil.toBoolean(ro.get("BLOCK_TOR_ACCESS"));
      this.isInternal = WAFCommonUtil.toBoolean(ro.get(IPDefinition.IP_PROPERTY.INTERNAL.name()));
      this.isBlockMalicious = WAFCommonUtil.toBoolean(ro.get("BLOCK_MALICIOUS"));
      if ((this.remoteIpRule == null || this.remoteIpRule.isEmptyRule()) && !this.isBlockMalicious && !this.blockTorAccess && !this.isInternal) {
         LOGGER.log(
            Level.SEVERE,
            "Remote IP protectionRule \"{0}\" with rule auto ID \"{1}\" is empty",
            new Object[]{this.getName(), String.valueOf(this.getRuleAutoId())}
         );
         throw new RuleException(RuleErrorCode.RULE_INITIALIZATION_FAILED);
      }
   }

   public Rule getRemoteIPRule() {
      return this.remoteIpRule;
   }

   public boolean isBlockTorAccess() {
      return this.blockTorAccess;
   }

   public boolean isInternal() {
      return this.isInternal;
   }

   public boolean isBlockMalicious() {
      return this.isBlockMalicious;
   }

   @Override
   public void update(DataFormat data) throws RuleException, APIException {
      super.update(data);
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      if (this.getRemoteIPRule() != null) {
         data.putChildViaFormat("REMOTE_IP", this.getRemoteIPRule().getData(formatter));
      }

      if (this.blockTorAccess) {
         data.put("BLOCK_TOR_ACCESS", this.blockTorAccess);
      }

      if (this.isInternal) {
         data.put(IPDefinition.IP_PROPERTY.INTERNAL.name(), this.isInternal);
      }

      if (this.isBlockMalicious) {
         data.put("BLOCK_MALICIOUS", this.isBlockMalicious);
      }

      return data;
   }
}
