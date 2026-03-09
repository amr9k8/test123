package com.zoho.waf.api.http;

import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.format.DataFormat;
import java.util.regex.Pattern;

public class WAFAppAPIPathParam extends WAFAppHttpAPIComponent {
   public WAFAppAPIPathParam(WAFApp app, DataFormat data) throws RuleException, APIException {
      super(app, data);
   }

   public WAFAppAPIPathParam(String pathParamName, Pattern pathParamPattern) {
      super(pathParamName);
      if (pathParamPattern != null) {
         this.nameRegexReference = pathParamPattern.toString();
         this.namePattern = pathParamPattern;
         this.isPattern = true;
      }
   }
}
