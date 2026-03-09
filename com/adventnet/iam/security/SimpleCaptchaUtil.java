package com.adventnet.iam.security;

import com.octo.captcha.engine.image.gimpy.DefaultGimpyEngine;
import com.octo.captcha.image.gimpy.GimpyFactory;
import com.zoho.security.cache.RedisCacheAPI;
import com.zoho.security.util.HashUtil;
import java.io.IOException;
import java.util.Random;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.imageio.ImageIO;
import javax.servlet.ServletException;
import javax.servlet.ServletOutputStream;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class SimpleCaptchaUtil {
   private static final Logger LOGGER = Logger.getLogger(SimpleCaptchaUtil.class.getName());
   private static final Random RANDOM_GENERATOR = new Random();
   private static char[] captchars = new char[]{'a', 'b', 'c', 'd', 'e', '2', '3', '4', '5', '6', '7', '8', 'g', 'f', 'y', 'n', 'm', 'n', 'p', 'w', 'x'};
   private static GimpyFactory gimpyFactory = null;

   public static String getCaptchaString() {
      int len = captchars.length - 1;
      String hipCode = "";

      for (int i = 0; i < 6; i++) {
         hipCode = hipCode + captchars[RANDOM_GENERATOR.nextInt(len) + 1];
      }

      return hipCode;
   }

   public static String generateCAPTCHA(HttpServletRequest request) {
      String captcha = getCaptchaString();
      String digest = HashUtil.SHA512(captcha + ":" + System.currentTimeMillis());
      SecurityFilterProperties secFilterProps = SecurityFilterProperties.getInstance(request);
      if (secFilterProps != null && secFilterProps.getCaptchaCache() != null) {
         RedisCacheAPI.setDataWithExpireTime(digest, captcha, 300L, secFilterProps.getCaptchaCache());
      } else {
         LOGGER.log(Level.FINE, "Store the digest and captcha value in local LRUCacheMap since Redis cache is not enabled");
         InMemCacheAccessInfo.HIP_CACHE.put(digest, captcha);
      }

      return digest;
   }

   public static void renderCAPTCHA(HttpServletRequest request, HttpServletResponse response, String captchaStr) throws ServletException, IOException {
      response.setDateHeader("Expires", 0L);
      response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
      response.setHeader("Pragma", "no-cache");
      response.setHeader("Cross-Origin-Embedder-Policy", "require-corp");
      response.setHeader("Cross-Origin-Resource-Policy", "same-origin");
      response.setContentType("image/jpeg");
      ServletOutputStream out = response.getOutputStream();
      if (gimpyFactory == null) {
         int[] captchaImageDimensions = SecurityFilterProperties.getInstance(request).getCaptchaImageDimensions();
         if (captchaImageDimensions != null) {
            gimpyFactory = (GimpyFactory)new CustomCaptchaEngine(captchaImageDimensions).getImageCaptchaFactory();
         } else {
            gimpyFactory = (GimpyFactory)new DefaultGimpyEngine().getImageCaptchaFactory();
         }
      }

      ImageIO.setCacheDirectory(SecurityFilterProperties.getTempFileUploadDir());
      ImageIO.write(gimpyFactory.getWordToImage().getImage(captchaStr), "jpg", out);
   }

   public static boolean verifyCAPTCHA(HttpServletRequest request, String digest, String captcha) {
      boolean verified = false;
      SecurityFilterProperties secFilterProps = SecurityFilterProperties.getInstance(request);
      if (digest != null && captcha != null) {
         if (secFilterProps != null && secFilterProps.getCaptchaCache() != null) {
            String storedCaptcha = RedisCacheAPI.getData(digest, secFilterProps.getCaptchaCache());
            if (storedCaptcha == null) {
               LOGGER.log(Level.WARNING, "Invalid captcha digest or the captcha digest gets expired");
            }

            verified = captcha.equals(storedCaptcha);
            RedisCacheAPI.removeData(digest, secFilterProps.getCaptchaCache());
         } else {
            LOGGER.log(Level.FINE, "Retrieve captcha string for the digest from local LRUCacheMap since Redis cache is not enabled");
            LRUCacheMap<String, String> hipCodeMap = InMemCacheAccessInfo.HIP_CACHE;
            if (hipCodeMap.containsKey(digest)) {
               verified = captcha.equals(hipCodeMap.get(digest));
               hipCodeMap.remove(digest);
            }
         }
      }

      return verified;
   }

   public static boolean deleteCAPTCHA(HttpServletRequest request, String digest) {
      boolean result = false;
      SecurityFilterProperties secFilterProps = SecurityFilterProperties.getInstance(request);
      if (digest != null) {
         if (secFilterProps != null && secFilterProps.getCaptchaCache() != null) {
            RedisCacheAPI.removeData(digest, secFilterProps.getCaptchaCache());
            result = true;
         } else {
            LOGGER.log(Level.FINE, "Clear the digest from local LRUCacheMap since Redis cache is not enabled");
            InMemCacheAccessInfo.HIP_CACHE.remove(digest);
            result = true;
         }
      }

      return result;
   }
}
