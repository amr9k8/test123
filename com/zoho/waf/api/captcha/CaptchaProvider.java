package com.zoho.waf.api.captcha;

import com.github.benmanes.caffeine.cache.Cache;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.util.HashUtil;
import com.zoho.waf.util.RandomUtil;
import com.zoho.waf.util.cache.CacheManager;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

public abstract class CaptchaProvider {
   private static final Logger LOGGER = Logger.getLogger(CaptchaProvider.class.getName());
   private static char[] captchaChars = new char[]{'a', 'b', 'c', 'd', 'e', '2', '3', '4', '5', '6', '7', '8', 'g', 'f', 'y', 'n', 'm', 'n', 'p', 'w', 'x'};
   static int len = captchaChars.length - 1;
   private static final int CACHE_SIZE = 1000;
   private static final int EXPIRY_IN_MINUTES = 5;
   private static Cache<String, Captcha> captchaCache = CacheManager.createCache("captchaCache", 1000L, 5L, TimeUnit.MINUTES);
   private static WAFAgentProxy wafAgentProxy;

   private static String getCaptchaString() {
      String captchaString = "";

      for (int i = 0; i < 6; i++) {
         captchaString = captchaString + captchaChars[RandomUtil.nextInt(len) + 1];
      }

      return captchaString;
   }

   private static CaptchaProvider getInstance(CaptchaProvider.CAPTCHA_PROVIDER captchaProvider) {
      switch (captchaProvider) {
         case JCAPTCHA:
            return new JCaptchaProvider();
         case RECAPTCHA:
            return new ReCaptchaProvider();
         default:
            return null;
      }
   }

   public static Captcha generateAndCacheCAPTCHA(CaptchaProvider.CAPTCHA_PROVIDER captchaProvider) {
      Captcha captcha = generateCAPTCHA(captchaProvider);
      captchaCache.put(captcha.getCaptchaDigest(), captcha);
      return captcha;
   }

   public static Captcha generateCAPTCHA(CaptchaProvider.CAPTCHA_PROVIDER captchaProvider) {
      String captchaString = getCaptchaString();
      String digest = HashUtil.getHash(captchaString + ":" + System.currentTimeMillis(), "0", HashUtil.HashType.SHA512);
      return new Captcha(digest, captchaString, getInstance(captchaProvider));
   }

   public static Captcha getCaptchaFromCache(String digest) {
      Captcha captcha = (Captcha)captchaCache.getIfPresent(digest);
      if (captcha != null) {
         return captcha;
      } else {
         LOGGER.log(Level.SEVERE, "Invalid Captcha Digest or captcha digest got expired");
         return null;
      }
   }

   public abstract Object getCaptchaImage(String var1);

   public abstract boolean verifyCaptcha(Captcha var1, String var2);

   public abstract CaptchaProvider.CAPTCHA_PROVIDER getType();

   protected static WAFAgentProxy getWAFAgentProxy() {
      return wafAgentProxy;
   }

   static {
      try {
         wafAgentProxy = WAFAgentProxy.getInstance();
      } catch (WAFAgentException var1) {
         LOGGER.log(Level.SEVERE, "Exception while fetching WAFAgentProxy:", (Throwable)var1);
      }
   }

   public static enum CAPTCHA_PROVIDER {
      RECAPTCHA,
      JCAPTCHA;

      // $VF: synthetic method
      private static CaptchaProvider.CAPTCHA_PROVIDER[] $values() {
         return new CaptchaProvider.CAPTCHA_PROVIDER[]{RECAPTCHA, JCAPTCHA};
      }
   }
}
