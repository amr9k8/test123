package com.manageengine.adssp.server.authentication;

import com.adventnet.authentication.util.AuthUtil;
import com.zoho.authentication.DefaultAuthHandler;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.mindrot.jbcrypt.BCrypt;

public class ADSSPAuthHandler extends DefaultAuthHandler {
   private static final Logger LOGGER = Logger.getLogger(ADSSPAuthHandler.class.getName());

   public String getHashedPassword(String password, String salt, String algorithm) {
      if (password == null) {
         throw new NullPointerException("password is marked non-null but is null");
      } else if (salt == null) {
         throw new NullPointerException("salt is marked non-null but is null");
      } else if (algorithm == null) {
         throw new NullPointerException("algorithm is marked non-null but is null");
      } else if (!algorithm.equalsIgnoreCase("SHA-512") && !algorithm.equalsIgnoreCase("SHA-1")) {
         return super.getHashedPassword(password, salt, algorithm);
      } else {
         byte[] password_ba = AuthUtil.convertToByteArray(password);
         byte[] salt_ba = AuthUtil.convertToByteArray(salt);

         try {
            MessageDigest md = MessageDigest.getInstance(algorithm);
            md.update(password_ba);
            md.update(salt_ba);
            byte[] cipher = md.digest();
            return algorithm.equalsIgnoreCase("SHA-1") ? getSSHADigest(cipher, salt_ba) : AuthUtil.convertToString(cipher);
         } catch (NoSuchAlgorithmException var8) {
            throw new IllegalArgumentException("Invalid algorithm :: " + algorithm, var8);
         }
      }
   }

   public String generateSalt(String algorithm) {
      return algorithm.equalsIgnoreCase("SHA-512") ? BCrypt.gensalt() : super.generateSalt(algorithm);
   }

   public static String getSSHADigest(byte[] pwdHashWithSalt, byte[] salt) {
      try {
         byte[] hashPlusSalt = new byte[pwdHashWithSalt.length + salt.length];
         System.arraycopy(pwdHashWithSalt, 0, hashPlusSalt, 0, pwdHashWithSalt.length);
         System.arraycopy(salt, 0, hashPlusSalt, pwdHashWithSalt.length, salt.length);
         return Base64.getEncoder().encodeToString(hashPlusSalt);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception in getSSHADigest method :: " + var3.getMessage(), (Throwable)var3);
         return "";
      }
   }
}
