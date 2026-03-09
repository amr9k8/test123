package com.manageengine.adssp.server.security;

import com.adventnet.iam.security.SecurityUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.idmf.fw.util.IDMThreadLocal;
import java.security.KeyPair;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpSession;
import org.apache.commons.codec.binary.Base64;

public class ClientEncryptionHandler {
   private static Logger logger = Logger.getLogger(ClientEncryptionHandler.class.getName());
   public static final String PII_CLIENT_ENCRYPTION_KEYPAIR = "PII_CLIENT_ENCRYPTION_KEYPAIR";
   public static final String PII_CLIENT_ENCRYPTION_PUBLIC_KEY = "PII_CLIENT_ENCRYPTION_PUBLIC_KEY";
   public static final String PII_CLIENT_ENCRYPTION_AES_KEY = "PII_CLIENT_ENCRYPTION_AES_KEY";
   public static final int RSA_CIPHER_TEXT_MAX_LENGTH = 344;

   public static Boolean isEnabled(Boolean initialize) throws Exception {
      Boolean isClientEncryptionEnabled = false;

      try {
         HttpSession session = (SecurityUtil.getCurrentRequest() != null ? SecurityUtil.getCurrentRequest() : IDMThreadLocal.getCurrentRequest()).getSession();
         if (session.getAttribute("PII_CLIENT_ENCRYPTION_ENABLED") != null && session.getAttribute("PII_CLIENT_ENCRYPTION_KEYPAIR") != null) {
            isClientEncryptionEnabled = Boolean.valueOf(String.valueOf(session.getAttribute("PII_CLIENT_ENCRYPTION_ENABLED")));
         } else if (initialize) {
            isClientEncryptionEnabled = Boolean.valueOf(CommonUtil.getProductParamValue("PII_CLIENT_ENCRYPTION_ENABLED"));
            if (isClientEncryptionEnabled) {
               KeyPair pair = SecurityHandler.generateKeyPair("RSA", 2048);
               session.setAttribute("PII_CLIENT_ENCRYPTION_KEYPAIR", pair);
               String aesKey = Base64.encodeBase64String(SecurityHandler.generateRandom(16));
               session.setAttribute("PII_CLIENT_ENCRYPTION_AES_KEY", aesKey);
            }

            session.setAttribute("PII_CLIENT_ENCRYPTION_ENABLED", isClientEncryptionEnabled);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception occurred while decrypting the encrypted data - IsEnabled():", var5.getMessage());
      }

      return isClientEncryptionEnabled;
   }

   public static String getPublicKey() throws Exception {
      try {
         HttpSession session = (SecurityUtil.getCurrentRequest() != null ? SecurityUtil.getCurrentRequest() : IDMThreadLocal.getCurrentRequest()).getSession();
         KeyPair pair = (KeyPair)session.getAttribute("PII_CLIENT_ENCRYPTION_KEYPAIR");
         if (pair != null) {
            RSAPublicKey publicKey = (RSAPublicKey)pair.getPublic();
            return Base64.encodeBase64String(publicKey.getEncoded());
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception occurred - getPiiClientEncryptionPublicKey():", var3.getMessage());
      }

      return null;
   }

   public static String getAESSecretKey() {
      try {
         HttpSession session = (SecurityUtil.getCurrentRequest() != null ? SecurityUtil.getCurrentRequest() : IDMThreadLocal.getCurrentRequest()).getSession();
         String secretKey = (String)session.getAttribute("PII_CLIENT_ENCRYPTION_AES_KEY");
         return secretKey != null ? secretKey : null;
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception occurred - getAESSecretKey():", var2.getMessage());
         return null;
      }
   }

   public static String getPlainText(String cipherText) throws Exception {
      return getPlainText(cipherText, false);
   }

   public static String getPlainText(String cipherText, boolean isAESEncrypted) throws Exception {
      try {
         if (!StringUtil.isEmpty(cipherText) && isEnabled(false)) {
            HttpSession session = (SecurityUtil.getCurrentRequest() != null ? SecurityUtil.getCurrentRequest() : IDMThreadLocal.getCurrentRequest())
               .getSession();
            if (cipherText.length() <= 344 && !isAESEncrypted) {
               KeyPair pair = (KeyPair)session.getAttribute("PII_CLIENT_ENCRYPTION_KEYPAIR");
               cipherText = SecurityHandler.decryptMessageUsingPrivateKey((RSAPrivateKey)pair.getPrivate(), Base64.decodeBase64(cipherText));
               logger.log(Level.INFO, "getPlainText() - Encrypted sensitive param was decrypted successfully with RSA.");
            } else {
               String aesKey = (String)session.getAttribute("PII_CLIENT_ENCRYPTION_AES_KEY");
               cipherText = SecurityHandler.decryptAESCipher(aesKey, cipherText);
               logger.log(Level.INFO, "getPlainText() - Encrypted sensitive param was decrypted successfully with AES.");
            }
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "getPlainText() - cipher decryption process failed  -", var4.getMessage());
      }

      return cipherText;
   }
}
