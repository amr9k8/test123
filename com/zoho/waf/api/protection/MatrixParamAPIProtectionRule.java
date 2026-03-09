package com.zoho.waf.api.protection;

import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class MatrixParamAPIProtectionRule extends HttpAPIProtectionRule {
   private static final String RESOURCE_NAME = "PathParamProtectionRule";
   private static final String BLOCK_ENCODED_URI = "BLOCK_ENCODED_URI";
   private boolean isBlockEncodedURI = true;

   public MatrixParamAPIProtectionRule(WAFApp app, DataFormat data) throws RuleException, APIException {
      super(app, data);
      if (data.get("BLOCK_ENCODED_URI") != null) {
         this.isBlockEncodedURI = WAFCommonUtil.toBoolean(data.get("BLOCK_ENCODED_URI"));
      }
   }

   @Override
   public void update(DataFormat data) throws RuleException, APIException {
      super.update(data);
      this.isBlockEncodedURI = WAFCommonUtil.toBoolean(true, data.get("BLOCK_ENCODED_URI"));
   }

   public boolean isBlockEncodedURI() {
      return this.isBlockEncodedURI;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      if (!this.isBlockEncodedURI()) {
         data.put("BLOCK_ENCODED_URI", this.isBlockEncodedURI());
      }

      return data;
   }
}
