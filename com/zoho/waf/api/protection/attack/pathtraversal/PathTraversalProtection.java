package com.zoho.waf.api.protection.attack.pathtraversal;

import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.api.protection.attack.HttpAPIAttackProtection;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleErrorCode;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.logging.Level;
import java.util.logging.Logger;

public class PathTraversalProtection extends HttpAPIAttackProtection {
   private static final Logger LOGGER = Logger.getLogger(PathTraversalProtection.class.getName());
   public static final String URI_INSPECT = "URI_INSPECT";
   public static final String URI_ATTACK_DETECTION_RULE = "URI_ATTACK_DETECTION_RULE";
   private boolean uriInspect = true;
   private Rule uriAttackDetectionRule;

   public PathTraversalProtection(WAFApp app, DataFormat data) throws RuleException, APIException {
      super(app, data);
      this.uriInspect = WAFCommonUtil.toBoolean(true, data.get("URI_INSPECT"));
      DataFormat attackDetectionRuleData = data.getFirstChildAsFormat("URI_ATTACK_DETECTION_RULE");
      if (attackDetectionRuleData == null && this.uriInspect) {
         LOGGER.log(Level.SEVERE, "URI Attack signature is missing");
         throw new RuleException(RuleErrorCode.INVALID_RULE);
      }
   }

   public boolean isUriInspectEnabled() {
      return this.uriInspect;
   }

   public Rule getURIAttackDetectionRule() {
      return this.uriAttackDetectionRule;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      if (!this.isUriInspectEnabled()) {
         data.put("URI_INSPECT", this.isUriInspectEnabled());
      }

      if (this.getURIAttackDetectionRule() != null) {
         data.putChildViaFormat("URI_ATTACK_DETECTION_RULE", this.getURIAttackDetectionRule().getData(formatter));
      }

      return data;
   }
}
