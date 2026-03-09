package com.zoho.waf.api.http;

import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.pii.PIIType;
import com.zoho.waf.util.format.DataFormat;
import java.util.Set;

public class WAFAppHttpAPIParam extends WAFAppHttpAPIComponent {
   public WAFAppHttpAPIParam(WAFApp app, DataFormat data) throws RuleException, APIException {
      super(app, data);
   }

   public WAFAppHttpAPIParam(String paramName, String[] paramValues) throws RuleException {
      super(paramName);
      this.initValueRule(paramValues);
   }

   public WAFAppHttpAPIParam(String paramName, String[] paramValues, Set<PIIType> piiTypes) throws RuleException {
      super(paramName, piiTypes);
      this.initValueRule(paramValues);
   }
}
