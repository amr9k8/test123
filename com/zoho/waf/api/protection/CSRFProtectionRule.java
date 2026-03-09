package com.zoho.waf.api.protection;

import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class CSRFProtectionRule extends HttpAPIProtectionRule {
   private static final String VERIFICATION_ID_NAME = "VERIFICATION_ID_NAME";
   private static final String USER_SESSION = "USER_SESSION";
   private String verificationIDName = "_csrf_param";
   private boolean userSession = true;

   public CSRFProtectionRule(WAFApp app, DataFormat data) throws RuleException, APIException {
      super(app, data);
      this.verificationIDName = data.getString("VERIFICATION_ID_NAME");
      Object userSessionObj = data.get("USER_SESSION");
      if (userSessionObj != null) {
         this.userSession = userSessionObj instanceof Boolean ? (Boolean)userSessionObj : Boolean.parseBoolean((String)userSessionObj);
      }
   }

   @Override
   public void update(DataFormat data) throws RuleException, APIException {
      super.update(data);
      this.verificationIDName = data.getString("VERIFICATION_ID_NAME");
      this.userSession = WAFCommonUtil.toBoolean(true, data.get("USER_SESSION"));
   }

   public String getVerificationIDName() {
      return this.verificationIDName;
   }

   public boolean isUserSession() {
      return this.userSession;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat dataFormat = super.getData(formatter);
      dataFormat.put("VERIFICATION_ID_NAME", this.getVerificationIDName());
      if (!this.isUserSession()) {
         dataFormat.put("USER_SESSION", this.isUserSession());
      }

      return dataFormat;
   }
}
