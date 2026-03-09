package com.zoho.waf.api.protection;

import com.zoho.waf.api.captcha.Captcha;
import com.zoho.waf.api.captcha.CaptchaProvider;
import com.zoho.waf.api.error.APIValidationErrorCode;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.type.HttpAPIDefinition;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CaptchaProtectionValidator extends APIProtectionValidator {
   private static final Logger LOGGER = Logger.getLogger(CaptchaProtectionValidator.class.getName());
   private HttpAPIDefinition request;

   public CaptchaProtectionValidator(CaptchaProtectionRule rule, HttpAPIDefinition apiDefinition) {
      super(rule, apiDefinition);
      this.request = apiDefinition;
   }

   @Override
   public boolean checkProtection() throws APIValidationException {
      String digest = this.request.getParameter("captcha_digest");
      if (digest == null) {
         LOGGER.log(
            Level.SEVERE,
            "captcha digest not found. Http API : {0}, Method : {1}, Remote IP : {2}",
            new Object[]{this.request.getPath(), this.request.getMethod(), this.request.getRemoteAddr()}
         );
         throw new APIValidationException(APIValidationErrorCode.CAPTCHA_DIGEST_NOT_FOUND);
      } else {
         Captcha captcha = CaptchaProvider.getCaptchaFromCache(digest);
         if (captcha != null) {
            CaptchaProvider captchaProvider = captcha.getCaptchaProvider();
            String userResponse = captchaProvider.getType().equals(CaptchaProvider.CAPTCHA_PROVIDER.RECAPTCHA)
               ? this.request.getParameter("g-recaptcha-response")
               : this.request.getParameter("captcha_text");
            return captchaProvider.verifyCaptcha(captcha, userResponse);
         } else {
            LOGGER.log(
               Level.SEVERE,
               "Invalid captcha digest:{0}. Http API : {1}, Method : {2}, Remote IP : {3}",
               new Object[]{digest, this.request.getPath(), this.request.getMethod(), this.request.getRemoteAddr()}
            );
            throw new APIValidationException(APIValidationErrorCode.INVALID_CAPTCHA_DIGEST);
         }
      }
   }
}
