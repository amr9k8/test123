package com.zoho.mickey.crypto;

import com.zoho.framework.utils.crypto.CryptoUtil;
import com.zoho.mickey.exception.PasswordException;
import java.util.Properties;
import java.util.logging.Logger;

public class DefaultDBPasswordProvider implements DBPasswordProvider {
   private static final Logger LOGGER = Logger.getLogger(DefaultDBPasswordProvider.class.getName());

   @Override
   public String getPassword(Object context) throws PasswordException {
      String password = null;
      if (context == null) {
         return null;
      } else {
         int algo = 2;
         String cryptTag = null;
         if (context instanceof Properties) {
            Properties pwProps = (Properties)context;
            password = pwProps.getProperty("password");
            if (pwProps.getProperty("algorithm") != null) {
               algo = Integer.parseInt(pwProps.getProperty("algorithm"));
            }

            if (pwProps.getProperty("CryptTag") != null) {
               cryptTag = pwProps.getProperty("CryptTag");
            }
         } else {
            if (!(context instanceof String)) {
               throw new PasswordException("Unknown context for getPassword()!! Only Database Properties (or) String can be given. ");
            }

            password = (String)context;
         }

         try {
            return cryptTag != null ? CryptoUtil.decrypt(password, algo, cryptTag) : CryptoUtil.decrypt(password, algo);
         } catch (Exception var6) {
            LOGGER.info("Decryption Failed! " + var6.getMessage());
            return password;
         }
      }
   }

   @Override
   public String getEncryptedPassword(String plainTextPassword) throws PasswordException {
      if (plainTextPassword != null && !plainTextPassword.trim().isEmpty()) {
         try {
            return CryptoUtil.encrypt(plainTextPassword, 2);
         } catch (Exception var3) {
            throw new IllegalArgumentException(var3.getMessage(), var3);
         }
      } else {
         return "";
      }
   }
}
