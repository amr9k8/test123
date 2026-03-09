package com.zoho.waf.api.protection;

import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.captcha.CaptchaProvider;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class CaptchaProtectionRule extends HttpAPIProtectionRule {
   private static final String CAPTCHA_PROVIDER_NAME = "CAPTCHA_PROVIDER_NAME";
   private CaptchaProvider.CAPTCHA_PROVIDER captchaProviderName;

   public CaptchaProtectionRule(WAFApp app, DataFormat data) throws RuleException, APIException {
      super(app, data);
      String captchaProviderName = data.getString("CAPTCHA_PROVIDER_NAME");
      if (captchaProviderName != null) {
         this.captchaProviderName = CaptchaProvider.CAPTCHA_PROVIDER.valueOf(captchaProviderName);
      }
   }

   @Override
   public void update(DataFormat data) throws RuleException, APIException {
      super.update(data);
      String captchaProviderName = data.getString("CAPTCHA_PROVIDER_NAME");
      if (captchaProviderName != null) {
         this.captchaProviderName = CaptchaProvider.CAPTCHA_PROVIDER.valueOf(captchaProviderName);
      } else {
         this.captchaProviderName = null;
      }
   }

   public CaptchaProvider.CAPTCHA_PROVIDER getCaptchaProviderName() {
      return this.captchaProviderName;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = super.getData(formatter);
      ro.put("CAPTCHA_PROVIDER_NAME", this.captchaProviderName);
      return ro;
   }
}
