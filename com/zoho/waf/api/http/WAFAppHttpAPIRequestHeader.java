package com.zoho.waf.api.http;

import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.pii.PIIType;
import com.zoho.waf.util.format.DataFormat;
import java.util.Set;

public class WAFAppHttpAPIRequestHeader extends WAFAppHttpAPIComponent {
   public WAFAppHttpAPIRequestHeader(WAFApp app, DataFormat data) throws RuleException, APIException {
      super(app, data);
   }

   public WAFAppHttpAPIRequestHeader(String headerName, String[] headerValues) throws RuleException {
      super(headerName);
      this.initValueRule(headerValues);
   }

   public WAFAppHttpAPIRequestHeader(String headerName, String[] headerValues, Set<PIIType> piiTypes) throws RuleException {
      super(headerName, piiTypes);
      this.initValueRule(headerValues);
   }
}
