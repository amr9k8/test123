package com.zoho.security.util;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.security.NoSuchAlgorithmException;
import java.security.NoSuchProviderException;
import java.security.SecureRandom;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CommonUtil {
   private static final Logger LOGGER = Logger.getLogger(CommonUtil.class.getName());
   private static final int BUFFER_SIZE = 1024;
   public static SecureRandom secureRandom = null;

   public static String convertFileToString(File file) throws IOException {
      int length = 0;
      StringBuilder content = new StringBuilder();
      char[] buffer = new char[1024];
      BufferedReader reader = null;

      try {
         reader = new BufferedReader(new FileReader(file));

         while ((length = reader.read(buffer)) != -1) {
            content.append(String.valueOf(buffer, 0, length));
         }
      } catch (IOException var13) {
         LOGGER.log(Level.SEVERE, "Exception occured while reading File -  {0}", var13.getMessage());
         throw var13;
      } finally {
         try {
            reader.close();
         } catch (IOException var12) {
            LOGGER.log(Level.SEVERE, "Unable to close Buffer reader");
            throw var12;
         }
      }

      return content.toString().trim();
   }

   public static int getSecureRandomNumber() {
      return secureRandom != null ? secureRandom.nextInt(99999) : 0;
   }

   static {
      try {
         secureRandom = SecureRandom.getInstance("SHA1PRNG", "SUN");
      } catch (NoSuchProviderException | NoSuchAlgorithmException var1) {
         LOGGER.log(Level.SEVERE, "Exception occurred while creating securerandom instance , exception  : ", (Throwable)var1);
      }
   }
}
