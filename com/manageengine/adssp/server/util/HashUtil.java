package com.manageengine.adssp.server.util;

import com.adventnet.authentication.util.AuthUtil;
import java.io.BufferedInputStream;
import java.math.BigInteger;
import java.security.MessageDigest;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.mindrot.jbcrypt.BCrypt;

public class HashUtil {
   public static Logger logger = Logger.getLogger(HashUtil.class.getName());
   public static final String BCRYPT = "bcrypt";
   public static final String SHA256 = "SHA-256";
   public static final int BCRYPT_DEFAULT_WORKFACTOR = 12;

   public static String generateSalt(String algorithm) {
      int workLoad = -1;
      if ("bcrypt".equals(algorithm)) {
         workLoad = 12;
      }

      return generateSalt(algorithm, workLoad);
   }

   public static String generateSalt(String algorithm, int workLoad) {
      return "bcrypt".equals(algorithm) ? BCrypt.gensalt(workLoad) : StringUtil.generateRandomString(20);
   }

   public static String getHashValue(String plainText, String salt, String algorithm) {
      return AuthUtil.getEncryptedPassword(plainText, salt, algorithm);
   }

   public static String getHexEncodedString(byte[] hash) {
      BigInteger number = new BigInteger(1, hash);
      StringBuilder hexString = new StringBuilder(number.toString(16));

      while (hexString.length() < 64) {
         hexString.insert(0, '0');
      }

      return hexString.toString();
   }

   public static String getHashValue(byte[] bytes, String algorithm) {
      try {
         MessageDigest digest = MessageDigest.getInstance(algorithm);
         byte[] hash = digest.digest(bytes);
         return getHexEncodedString(hash);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, ":: Exception in the  getHashValue ::" + var4.getMessage(), (Throwable)var4);
         return "";
      }
   }

   public static String getHashValue(BufferedInputStream bufferedInputStream, String algorithm) {
      try {
         MessageDigest digest = MessageDigest.getInstance(algorithm);
         byte[] byteArray = new byte[1024];
         int bytesCount = 0;

         while ((bytesCount = bufferedInputStream.read(byteArray)) != -1) {
            digest.update(byteArray, 0, bytesCount);
         }

         return getHexEncodedString(digest.digest());
      } catch (Exception var5) {
         logger.log(Level.SEVERE, ":: Exception in the getHashValue:: " + var5.getMessage(), (Throwable)var5);
         return "";
      }
   }
}
