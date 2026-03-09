package com.zoho.waf.api.protection;

import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class HSTSAPIProtectionRule extends HttpAPIProtectionRule {
   private static final String HSTS_REDIRECT = "HSTS_REDIRECT";
   private boolean isHSTSRedirect = false;

   public HSTSAPIProtectionRule(WAFApp app, DataFormat object) throws RuleException, APIException {
      super(app, object);
      this.isHSTSRedirect = WAFCommonUtil.toBoolean(object.get("HSTS_REDIRECT"));
   }

   @Override
   public void update(DataFormat data) throws RuleException, APIException {
      super.update(data);
      this.isHSTSRedirect = WAFCommonUtil.toBoolean(data.get("HSTS_REDIRECT"));
   }

   public boolean isHSTSRedirect() {
      return this.isHSTSRedirect;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat dataFormat = super.getData(formatter);
      if (this.isHSTSRedirect()) {
         dataFormat.put("HSTS_REDIRECT", this.isHSTSRedirect());
      }

      return dataFormat;
   }
}
