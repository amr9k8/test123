package com.manageengine.ads.fw.security;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.security.SecurityFileUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.security.DigestInputStream;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.spec.AlgorithmParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.apache.commons.codec.binary.Base64;

public class CipherUtil {
   private static Logger logger = Logger.getLogger("ADSLogger");
   public static final String ADS_ENCRYPT_DECRYPT = "ADS_ENCRYPT_DECRYPT";
   private static SecretKeySpec secretKey;
   private static AlgorithmParameterSpec paramSpec;
   private static String password;

   public static String encrypt(String plainText) throws Exception {
      return encrypt(plainText, "ADS_ENCRYPT_DECRYPT");
   }

   public static String encrypt(String plainText, String salt) throws Exception {
      if (!plainText.isEmpty()) {
         SecurityCipher securityCipher = ADSObjectBuilder.getInstance().getEncryptionProvider();
         String secretKey = SecretHandler.getSecret(salt);
         return secretKey != null ? securityCipher.encrypt(plainText, secretKey) : null;
      } else {
         return plainText;
      }
   }

   public static String decrypt(String cipherText) throws Exception {
      return decrypt(cipherText, "ADS_ENCRYPT_DECRYPT");
   }

   public static String decrypt(String cipherText, String salt) throws Exception {
      if (!cipherText.isEmpty()) {
         password = SecretHandler.getSecret(salt);
         SecurityCipher securityCipher = ADSObjectBuilder.getInstance().getEncryptionProvider();

         try {
            return password != null ? securityCipher.decrypt(cipherText, password) : null;
         } catch (Exception var8) {
            logger.log(Level.INFO, "Decryption failed for " + salt + " due to this error :" + var8.getMessage());
            logger.log(Level.INFO, "Try decrypt using old secret key.");
            String oldEncryptionKey = getLastEncryptionKey(salt);
            password = oldEncryptionKey != null ? oldEncryptionKey : password;
            if (password.length() == 16) {
               logger.log(Level.INFO, "Trying using old decrypt method ");
               Cipher decryptionCipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
               secretKey = new SecretKeySpec(password.getBytes(), "AES");
               paramSpec = new IvParameterSpec(password.getBytes());
               decryptionCipher.init(2, secretKey, paramSpec);
               byte[] decodedData = Base64.decodeBase64(cipherText.getBytes());
               byte[] decryptedData = decryptionCipher.doFinal(decodedData);
               return new String(decryptedData);
            } else {
               return securityCipher.decrypt(cipherText, password);
            }
         }
      } else {
         return cipherText;
      }
   }

   private static String getLastEncryptionKey(String key) {
      String secretValue = null;

      try {
         String tableName = "ADSSecretKeysHistory";
         Criteria criteria = new Criteria(Column.getColumn(tableName, "SECRET_KEY"), key, 0);
         secretValue = (String)DBUtil.getFirstRow(tableName, "LAST_UPDATE_TIME", criteria, false).get("SECRET_VALUE");
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in getLastEncryptionKey()" + var4.getMessage());
      }

      return secretValue;
   }

   public static String getSHA2Sum(File file) throws IOException, BaseStatusCode {
      return getSHA2Sum(file, false);
   }

   public static String getSHA2Sum(File file, boolean skipHomeDirectoryWhitelistCheck) throws IOException, BaseStatusCode {
      if (!skipHomeDirectoryWhitelistCheck) {
         file = SecurityFileUtil.getFile(file.getPath(), System.getProperty("server.home") + File.separator);
      }

      InputStream in = null;

      try {
         in = new FileInputStream(file);
         return getSHA2Sum(in);
      } catch (Exception var13) {
         var13.printStackTrace();
      } finally {
         if (in != null) {
            try {
               in.close();
            } catch (Exception var12) {
               var12.printStackTrace();
            }
         }
      }

      return null;
   }

   public static String getSHA2Sum(InputStream in) {
      DigestInputStream dis = null;

      try {
         MessageDigest md = MessageDigest.getInstance("SHA-256");
         dis = new DigestInputStream(in, md);
         byte[] data = new byte[dis.available()];
         dis.read(data);
         byte[] digest = md.digest();
         BigInteger number = new BigInteger(1, digest);
         String hashtext = number.toString(16);

         while (hashtext.length() < 64) {
            hashtext = "0" + hashtext;
         }

         return hashtext;
      } catch (Exception var17) {
         var17.printStackTrace();
      } finally {
         if (dis != null) {
            try {
               dis.close();
            } catch (Exception var16) {
               var16.printStackTrace();
            }
         }
      }

      return null;
   }

   public static String getSHA512Hash(String input) throws Exception {
      MessageDigest md = MessageDigest.getInstance("SHA-512");
      byte[] messageDigest = md.digest(input.getBytes());
      BigInteger no = new BigInteger(1, messageDigest);
      String hashtext = no.toString(16);
      StringBuilder hashStringBuilder = new StringBuilder(hashtext);

      while (hashStringBuilder.length() < 2) {
         hashStringBuilder.insert(0, "0");
      }

      return hashStringBuilder.toString();
   }

   public static String getHmacSHA256Hash(String message, String key) throws Exception {
      Mac sha256HMAC = Mac.getInstance("HmacSHA256");
      SecretKeySpec secret_key = new SecretKeySpec(key.getBytes("UTF-8"), "HmacSHA256");
      sha256HMAC.init(secret_key);
      return Base64.encodeBase64String(sha256HMAC.doFinal(message.getBytes("UTF-8")));
   }

   public static PublicKey getPublicKey(String fileName) throws Exception {
      FileInputStream inputStream = null;
      PublicKey publicKey = null;

      try {
         String keyFilePath = System.getProperty("server.home") + File.separator + "conf" + File.separator + fileName;
         inputStream = new FileInputStream(keyFilePath);
         byte[] encodedPublicKey = new byte[inputStream.available()];
         inputStream.read(encodedPublicKey);
         X509EncodedKeySpec keySpec = new X509EncodedKeySpec(encodedPublicKey);
         KeyFactory keyFactory = KeyFactory.getInstance("RSA");
         publicKey = keyFactory.generatePublic(keySpec);
      } finally {
         if (inputStream != null) {
            inputStream.close();
         }
      }

      return publicKey;
   }
}
