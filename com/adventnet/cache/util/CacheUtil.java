package com.adventnet.cache.util;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CacheUtil {
   private static final Logger LOG = Logger.getLogger(CacheUtil.class.getName());
   private static final char[] HEX = new char[]{'0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f'};
   private static MessageDigest md5Digest;

   public static long getDuration(int day, int hr, int minutes) {
      if (minutes <= 0 && hr <= 0 && day <= 0) {
         return -1L;
      } else {
         long retLong = 60000L;
         if (minutes > 0) {
            retLong *= minutes;
         }

         if (hr > 0) {
            retLong = retLong * hr * 60L;
         }

         if (day > 0) {
            retLong = retLong * day * 24L * 60L;
         }

         return retLong;
      }
   }

   public static String encodeAndEncryptString(String keyStr) {
      LOG.log(Level.FINE, "Inside encodeAndEncryptString == {0} ", keyStr);
      keyStr = encodeKey(keyStr);
      LOG.log(Level.FINE, "After encode== {0}", keyStr);
      return encryptString(keyStr);
   }

   public static String encryptString(String keyStr) {
      if (keyStr != null) {
         if (keyStr.length() < 250) {
            return keyStr;
         } else {
            try {
               LOG.log(Level.WARNING, "Key Length is more than 250. Give appropriate Key {0}", keyStr);
               long stTime = System.currentTimeMillis();
               byte[] keyBytes = md5Digest.digest(keyStr.getBytes());
               long endTime = System.currentTimeMillis();
               LOG.log(Level.SEVERE, "Time Taken to Encrypt " + (endTime - stTime));
               return getString(keyBytes);
            } catch (Exception var6) {
               LOG.log(Level.SEVERE, "Exception while Encrypting", (Throwable)var6);
               return keyStr;
            }
         }
      } else {
         return null;
      }
   }

   private static String encodeKey(String key) {
      try {
         return URLEncoder.encode(key, "UTF-8");
      } catch (UnsupportedEncodingException var2) {
         Logger.getLogger(CacheUtil.class.getName()).log(Level.SEVERE, null, var2);
         return key;
      }
   }

   private static String getString(byte[] input) {
      LOG.info("Inside getString method........");
      char[] toReturn = new char[input.length * 2];
      int i = 0;

      for (byte c : input) {
         int low = c & 15;
         int high = (c & 240) >> 4;
         toReturn[i++] = HEX[high];
         toReturn[i++] = HEX[low];
      }

      return new String(toReturn);
   }

   static {
      try {
         md5Digest = MessageDigest.getInstance("SHA256");
      } catch (Exception var1) {
         LOG.log(Level.SEVERE, "Exception while getting Instance", (Throwable)var1);
      }
   }
}
