package com.manageengine.ads.fw.captcha;

import java.security.SecureRandom;
import nl.captcha.text.producer.TextProducer;

public class CaptchaTextProducer implements TextProducer {
   private SecureRandom generator = new SecureRandom();
   private static final int DEFAULT_LENGTH = 5;
   public static String renderedText;
   private String captchatext;
   private int len;

   public CaptchaTextProducer(String text) {
      this.len = 5;
      this.captchatext = text;
   }

   public CaptchaTextProducer(int length, String text) {
      this.len = length;
      this.captchatext = text;
   }

   public String getText() {
      int car = this.captchatext.length() - 1;
      String finaltext = "";

      for (int i = 0; i < this.len; i++) {
         finaltext = finaltext + this.captchatext.charAt(this.generator.nextInt(car) + 1);
      }

      renderedText = finaltext;
      return finaltext;
   }
}
