package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.util;

import java.io.InputStream;
import java.math.BigInteger;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

public class CipherUtil {
   public static String getSSHADigest(String passwordStr) {
      try {
         byte[] password = passwordStr.getBytes();
         SecureRandom secureRandom = new SecureRandom();
         byte[] salt = new byte[4];
         secureRandom.nextBytes(salt);
         MessageDigest crypt = MessageDigest.getInstance("SHA-1");
         crypt.reset();
         crypt.update(password);
         crypt.update(salt);
         byte[] hash = crypt.digest();
         byte[] hashPlusSalt = new byte[hash.length + salt.length];
         System.arraycopy(hash, 0, hashPlusSalt, 0, hash.length);
         System.arraycopy(salt, 0, hashPlusSalt, hash.length, salt.length);
         return "{SSHA}" + Base64.getEncoder().encode(hashPlusSalt);
      } catch (Exception var81) {
         var81.printStackTrace();
         return passwordStr;
      }
   }

   public static String getMD5Sum(InputStream in) {
      DigestInputStream dis = null;

      try {
         MessageDigest md = MessageDigest.getInstance("MD5");
         dis = new DigestInputStream(in, md);
         byte[] data = new byte[dis.available()];
         dis.read(data);
         byte[] digest = md.digest();
         BigInteger number = new BigInteger(1, digest);
         String hashtext = number.toString(16);

         while (hashtext.length() < 32) {
            hashtext = "0" + hashtext;
         }

         return hashtext;
      } catch (Exception var18) {
         var18.printStackTrace();
      } finally {
         if (dis != null) {
            try {
               dis.close();
            } catch (Exception var17) {
               var17.printStackTrace();
            }
         }
      }

      return null;
   }
}
