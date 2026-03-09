package com.zoho.waf.agent.protection.policy;

import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class WAFProtectionPolicy extends WAFPolicy {
   public static final String MODE = "MODE";
   public static final String PROTECTION_TYPE = "PROTECTION_TYPE";
   public static final String SKIP_OTHERS = "SKIP_OTHERS";
   private String mode;
   private WAFProtectionPolicy.PROTECTION_POLICY_TYPE protectionPolicyType;
   private boolean skipOthers;

   public WAFProtectionPolicy(DataFormat data) throws RuleException {
      super(data);
      this.mode = data.getString("MODE");
      this.protectionPolicyType = WAFProtectionPolicy.PROTECTION_POLICY_TYPE.valueOf(data.getString("PROTECTION_TYPE"));
      this.skipOthers = WAFCommonUtil.toBoolean(data.get("SKIP_OTHERS"));
   }

   public String getMode() {
      return this.mode;
   }

   public WAFProtectionPolicy.PROTECTION_POLICY_TYPE getProtectionPolicyType() {
      return this.protectionPolicyType;
   }

   public boolean isSkipOthers() {
      return this.skipOthers;
   }

   public static WAFProtectionPolicy getInstance(DataFormat dataFormat) throws RuleException {
      WAFProtectionPolicy.PROTECTION_POLICY_TYPE type = WAFProtectionPolicy.PROTECTION_POLICY_TYPE.valueOf(dataFormat.getString("PROTECTION_TYPE"));
      switch (type) {
         case REMOTE_IP:
            return new WAFRemoteIPProtectionPolicy(dataFormat);
         default:
            return null;
      }
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      data.put("MODE", this.getMode());
      data.put("PROTECTION_TYPE", this.getProtectionPolicyType().toString());
      data.put("SKIP_OTHERS", this.isSkipOthers());
      return data;
   }

   public static enum PROTECTION_POLICY_TYPE {
      AUTHENTICATION("AuthenticationPolicy"),
      AUTHORIZATION("AuthorizationPolicy"),
      CAPTCHA("CaptchaProtectionPolicy"),
      CORS("CORSAPIProtectionPolicy"),
      CSRF("CSRFProtectionPolicy"),
      METHOD("HttpMethodProtectionPolicy"),
      FRAMING("FramingProtectionPolicy"),
      HTTP_CACHE("HttpCacheProtectionPolicy"),
      HSTS("HSTSAPIProtectionPolicy"),
      MATRIX_PARAM("MatrixParamProtectionPolicy"),
      REMOTE_IP("RemoteIPProtectionPolicy"),
      SQL_INJECTION("SQLInjectionProtection"),
      PATH_TRAVERSAL("PathTraversalProtectionPolicy"),
      SSRF("SSRFProtection"),
      XSS("XSSProtection"),
      OS_COMMAND_INJECTION("CommandInjectionProtection"),
      CODE_INJECTION("CodeInjectionProtection"),
      RATE_LIMIT("RateLimitProtectionPolicy"),
      GEO_FENCE("GeoFenceProtectionPolicy");

      private String resourceName;

      private PROTECTION_POLICY_TYPE(String name) {
         this.resourceName = name;
      }

      public String getResourceName() {
         return this.resourceName;
      }

      // $VF: synthetic method
      private static WAFProtectionPolicy.PROTECTION_POLICY_TYPE[] $values() {
         return new WAFProtectionPolicy.PROTECTION_POLICY_TYPE[]{
            AUTHENTICATION,
            AUTHORIZATION,
            CAPTCHA,
            CORS,
            CSRF,
            METHOD,
            FRAMING,
            HTTP_CACHE,
            HSTS,
            MATRIX_PARAM,
            REMOTE_IP,
            SQL_INJECTION,
            PATH_TRAVERSAL,
            SSRF,
            XSS,
            OS_COMMAND_INJECTION,
            CODE_INJECTION,
            RATE_LIMIT,
            GEO_FENCE
         };
      }
   }
}
