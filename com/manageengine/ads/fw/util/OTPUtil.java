package com.manageengine.ads.fw.util;

import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.apache.commons.codec.binary.Base64;

public class OTPUtil {
   private static Logger logger = Logger.getLogger(OTPUtil.class.getName());
   public static final Long[] DIGITS_POWER = new Long[]{
      1L,
      10L,
      100L,
      1000L,
      10000L,
      100000L,
      1000000L,
      10000000L,
      100000000L,
      1000000000L,
      10000000000L,
      100000000000L,
      1000000000000L,
      10000000000000L,
      100000000000000L,
      1000000000000000L,
      10000000000000000L
   };

   private static long getOTP(String algorithm, byte[] timeBytes, byte[] secretKey, int otpLength) {
      try {
         Mac hmac = Mac.getInstance(algorithm);
         SecretKeySpec macKey = new SecretKeySpec(secretKey, hmac.getAlgorithm());
         hmac.init(macKey);
         byte[] hash = hmac.doFinal(timeBytes);
         new String(Base64.encodeBase64(hmac.doFinal(timeBytes)));
         int offset = hash[hash.length - 1] & 15;
         long truncatedHash = hash[offset] & 127;
         int position = otpLength + 2;

         for (int i = 1; i < 4; i++) {
            truncatedHash <<= position;
            truncatedHash |= hash[offset + i] & 255;
         }

         return truncatedHash % DIGITS_POWER[otpLength];
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "OTPUtil :: getOTP : failed in generating OTP" + var13.getMessage(), (Throwable)var13);
         return 0L;
      }
   }

   public static long generateOTP(byte[] timeBytes, String algorithm, String secretkey, int otpLength) throws NoSuchAlgorithmException, InvalidKeyException {
      try {
         byte[] secretKey = new byte[32];
         int iterator = 0;

         for (String s : secretkey.split(",")) {
            secretKey[iterator++] = (byte)Integer.parseInt(s);
         }

         return getOTP(algorithm, timeBytes, secretKey, otpLength);
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "OTPUtil :: generateOTP : Exception - " + var10.getMessage(), (Throwable)var10);
         return 0L;
      }
   }

   public static String generateOTP(byte[] timeBytes, String algorithm, byte[] secretKey, int otpLength) throws NoSuchAlgorithmException, InvalidKeyException {
      try {
         String otp = String.valueOf(getOTP(algorithm, timeBytes, secretKey, otpLength));

         while (otp.length() < otpLength) {
            otp = "0" + otp;
         }

         return otp;
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "OTPUtil :: generateOTP : Exception - " + var5.getMessage(), (Throwable)var5);
         return "";
      }
   }
}
