package com.zoho.waf.api.captcha;

import com.octo.captcha.engine.image.gimpy.DefaultGimpyEngine;
import com.octo.captcha.image.gimpy.GimpyFactory;

public class JCaptchaProvider extends CaptchaProvider {
   private static int[] captchaImageDimensions;

   @Override
   public Object getCaptchaImage(String digest) {
      GimpyFactory gimpyFactory;
      if (captchaImageDimensions != null) {
         gimpyFactory = (GimpyFactory)new CustomCaptchaEngine(captchaImageDimensions).getImageCaptchaFactory();
      } else {
         gimpyFactory = (GimpyFactory)new DefaultGimpyEngine().getImageCaptchaFactory();
      }

      Captcha captcha = getCaptchaFromCache(digest);
      return captcha != null ? gimpyFactory.getWordToImage().getImage(captcha.getCaptchaString()) : null;
   }

   private static void setCaptchaImageDimensions(String captchaImageDimension) {
      if (captchaImageDimension != null) {
         String[] dimension = captchaImageDimension.split(",");
         captchaImageDimensions = new int[4];

         for (int i = 0; i < 4; i++) {
            captchaImageDimensions[i] = Integer.parseInt(dimension[i]);
         }
      }
   }

   @Override
   public boolean verifyCaptcha(Captcha captcha, String captchaText) {
      return captcha.getCaptchaString().equals(captchaText);
   }

   @Override
   public CaptchaProvider.CAPTCHA_PROVIDER getType() {
      return CaptchaProvider.CAPTCHA_PROVIDER.JCAPTCHA;
   }

   static {
      String captchaImageDimensions = getWAFAgentProxy().getCaptchaImageDimensions();
      setCaptchaImageDimensions(captchaImageDimensions);
   }
}
