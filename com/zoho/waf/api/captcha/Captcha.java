package com.zoho.waf.api.captcha;

public class Captcha {
   private String captchaDigest;
   private String captchaString;
   private CaptchaProvider captchaProvider;

   public Captcha(String captchaDigest, String captchaString, CaptchaProvider captchaProvider) {
      this.captchaDigest = captchaDigest;
      this.captchaString = captchaString;
      this.captchaProvider = captchaProvider;
   }

   public String getCaptchaDigest() {
      return this.captchaDigest;
   }

   public String getCaptchaString() {
      return this.captchaString;
   }

   public CaptchaProvider getCaptchaProvider() {
      return this.captchaProvider;
   }
}
