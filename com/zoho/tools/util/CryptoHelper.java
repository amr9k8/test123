package com.zoho.tools.util;

import com.zoho.tools.AES256Util;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CryptoHelper {
   private static final Logger LOGGER = Logger.getLogger(CryptoHelper.class.getName());
   private static String encryptionKey;

   public static void initialize(String encryptionKey) {
      CryptoHelper.encryptionKey = encryptionKey;
   }

   public static boolean isEncrypted(String password) {
      checkInitialized();

      try {
         String pass = AES256Util.decrypt(password, encryptionKey);
         return !pass.equals(password);
      } catch (Exception var2) {
         LOGGER.log(Level.WARNING, "Exception occurred while checking whether password is encrypted.", (Throwable)var2);
         return false;
      }
   }

   public static boolean isInitialized() {
      return encryptionKey != null && !encryptionKey.isEmpty();
   }

   private static void checkInitialized() {
      if (!isInitialized()) {
         throw new IllegalStateException("CryptoUtil is not initialized");
      }
   }

   public static String encrypt(String password) {
      checkInitialized();
      return password != null && !password.isEmpty() ? AES256Util.encrypt(password, encryptionKey) : password;
   }

   public static String decrypt(String password) {
      checkInitialized();
      return password != null && !password.isEmpty() ? AES256Util.decrypt(password, encryptionKey) : password;
   }
}
