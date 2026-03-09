package com.zoho.waf.core.rule.action;

import com.zoho.waf.api.captcha.Captcha;
import com.zoho.waf.api.captcha.CaptchaProvider;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.type.def.HttpResponseDefinition;
import com.zoho.waf.core.validator.ValidationResult;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.core.validator.error.ValidatorErrorCode;
import com.zoho.waf.util.error.GeneralException;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.io.IOException;

public class CaptchaAction extends Action {
   private static final String CAPTCHA_PROVIDER_NAME = "CAPTCHA_PROVIDER_NAME";
   private CaptchaProvider.CAPTCHA_PROVIDER captchaProviderName;

   public CaptchaAction(DataFormat ro) {
      super(ro);
      String captchaProviderName = ro.getString("CAPTCHA_PROVIDER_NAME");
      if (captchaProviderName != null) {
         this.captchaProviderName = CaptchaProvider.CAPTCHA_PROVIDER.valueOf(captchaProviderName);
      }
   }

   @Override
   public void doAction(Object input, Rule rule, ValidationResult result) throws GeneralException {
      if (input instanceof HttpRequestDefinition) {
         HttpRequestDefinition request = (HttpRequestDefinition)input;
         Captcha captcha = CaptchaProvider.generateAndCacheCAPTCHA(this.captchaProviderName);
         HttpResponseDefinition response = request.getResponse();

         try {
            response.setContentType("text/plain");
            response.getWriter().println(captcha.getCaptchaDigest());
         } catch (IOException var8) {
            throw new ValidationException(ValidatorErrorCode.CAPTCHA_ACTION_FAILED).setCause(var8);
         }
      } else {
         throw new ValidationException(ValidatorErrorCode.CAPTCHA_ACTION_FAILED);
      }
   }

   public CaptchaProvider.CAPTCHA_PROVIDER getCaptchaProviderName() {
      return this.captchaProviderName;
   }

   @Override
   public Action.ACTION_TYPE getType() {
      return Action.ACTION_TYPE.CAPTCHA;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = super.getData(formatter);
      ro.put("CAPTCHA_PROVIDER_NAME", this.captchaProviderName);
      return ro;
   }
}
