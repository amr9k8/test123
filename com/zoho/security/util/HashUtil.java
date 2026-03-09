package com.zoho.security.util;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.codec.binary.Hex;
import redis.clients.jedis.util.MurmurHash;

public class HashUtil {
   private static final Logger LOGGER = Logger.getLogger(HashUtil.class.getName());
   public static final char[] HEX = new char[]{'0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f'};
   public static final String ENCODING = "UTF-8";

   public static String SHA512(String plaintext) {
      return hash(plaintext, null, "SHA512");
   }

   public static String hash(String plaintext, String salt, String algorithm) {
      try {
         byte[] p = plaintext.getBytes("UTF-8");
         MessageDigest md = null;
         if ("SHA512".equals(algorithm)) {
            md = MessageDigest.getInstance("SHA-512");
         } else {
            md = MessageDigest.getInstance("MD5");
         }

         md.reset();
         md.update(p);
         if (salt != null) {
            byte[] s = salt.getBytes("UTF-8");
            md.update(s);
         }

         byte[] digest = md.digest();
         return BASE16_ENCODE(digest);
      } catch (Exception var6) {
         LOGGER.log(Level.WARNING, "Exception occurred while generating Hash Value : {0}", (Throwable)var6);
         return plaintext;
      }
   }

   public static Long murmurHash(String plaintext) {
      return MurmurHash.hash64A(plaintext.getBytes(), 0);
   }

   public static String BASE16_ENCODE(byte[] input) {
      char[] b16 = new char[input.length * 2];
      int i = 0;

      for (byte c : input) {
         int low = c & 15;
         int high = (c & 240) >> 4;
         b16[i++] = HEX[high];
         b16[i++] = HEX[low];
      }

      return new String(b16);
   }

   public static String computeHash(InputStream inputStream) throws NoSuchAlgorithmException, IOException {
      MessageDigest md = MessageDigest.getInstance("SHA-256");
      byte[] buffer = new byte[1024];
      int bytesRead = 0;

      while ((bytesRead = inputStream.read(buffer, 0, 1024)) > -1) {
         md.update(buffer, 0, bytesRead);
      }

      return Hex.encodeHexString(md.digest());
   }
}
