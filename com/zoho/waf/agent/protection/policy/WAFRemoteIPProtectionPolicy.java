package com.zoho.waf.agent.protection.policy;

import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.logging.Logger;

public class WAFRemoteIPProtectionPolicy extends WAFProtectionPolicy {
   private static final Logger LOGGER = Logger.getLogger(WAFRemoteIPProtectionPolicy.class.getName());
   private static final String ALLOW_INTERNAL = "ALLOW_INTERNAL";
   private boolean allowInternal;

   public WAFRemoteIPProtectionPolicy(DataFormat data) throws RuleException {
      super(data);
      this.allowInternal = WAFCommonUtil.toBoolean(data.get("ALLOW_INTERNAL"));
   }

   boolean allowInternal() {
      return this.allowInternal;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      data.put("ALLOW_INTERNAL", this.allowInternal());
      return data;
   }
}
