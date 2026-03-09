package com.manageengine.ads.fw.security;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.AlgorithmParameters;
import java.security.SecureRandom;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.crypto.BadPaddingException;
import javax.crypto.Cipher;
import javax.crypto.IllegalBlockSizeException;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import org.apache.commons.codec.binary.Base64;

@Deprecated
public class AES128BlockCipher implements SecurityCipher {
   private static Logger out = Logger.getLogger("ADSLogger");
   public static final String ADS_ENDECRYPT_SALT = "ADS_ENDECRYPT_SALT";

   @Override
   public String encrypt(String plainText) throws Exception {
      return this.encrypt(plainText, "ADS_ENDECRYPT_SALT");
   }

   @Override
   public String encrypt(String plainText, String salt) throws Exception {
      String cipherString = plainText;

      try {
         SecureRandom random = new SecureRandom();
         byte[] bytes = new byte[20];
         random.nextBytes(bytes);
         SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1");
         PBEKeySpec spec = new PBEKeySpec(salt.toCharArray(), bytes, 65556, 128);
         SecretKey secretKey = factory.generateSecret(spec);
         SecretKeySpec secret = new SecretKeySpec(secretKey.getEncoded(), "AES");
         Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
         cipher.init(1, secret);
         AlgorithmParameters params = cipher.getParameters();
         byte[] ivBytes = params.getParameterSpec(IvParameterSpec.class).getIV();
         byte[] encryptedTextBytes = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
         byte[] buffer = new byte[bytes.length + ivBytes.length + encryptedTextBytes.length];
         System.arraycopy(bytes, 0, buffer, 0, bytes.length);
         System.arraycopy(ivBytes, 0, buffer, bytes.length, ivBytes.length);
         System.arraycopy(encryptedTextBytes, 0, buffer, bytes.length + ivBytes.length, encryptedTextBytes.length);
         cipherString = new String(Base64.encodeBase64(buffer));
      } catch (Exception var15) {
         out.log(Level.INFO, "AES Encryption failed: ", (Throwable)var15);
      }

      return cipherString;
   }

   @Override
   public String decrypt(String cipherText) throws Exception {
      return this.decrypt(cipherText, "ADS_ENDECRYPT_SALT");
   }

   @Override
   public String decrypt(String cipherText, String salt) throws Exception {
      String plainText = cipherText;

      try {
         Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
         ByteBuffer buffer = ByteBuffer.wrap(Base64.decodeBase64(cipherText));
         byte[] saltBytes = new byte[20];
         buffer.get(saltBytes, 0, saltBytes.length);
         byte[] ivBytes1 = new byte[cipher.getBlockSize()];
         buffer.get(ivBytes1, 0, ivBytes1.length);
         byte[] encryptedTextBytes = new byte[buffer.capacity() - saltBytes.length - ivBytes1.length];
         buffer.get(encryptedTextBytes);
         SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1");
         PBEKeySpec spec = new PBEKeySpec("ADS_ENDECRYPT_SALT".toCharArray(), saltBytes, 65556, 128);
         SecretKey secretKey = factory.generateSecret(spec);
         SecretKeySpec secret = new SecretKeySpec(secretKey.getEncoded(), "AES");
         cipher.init(2, secret, new IvParameterSpec(ivBytes1));
         byte[] decryptedTextBytes = null;

         try {
            decryptedTextBytes = cipher.doFinal(encryptedTextBytes);
         } catch (IllegalBlockSizeException var15) {
            var15.printStackTrace();
         } catch (BadPaddingException var16) {
            var16.printStackTrace();
         }

         plainText = new String(decryptedTextBytes);
      } catch (Exception var17) {
         out.log(Level.INFO, "AES Decryption failed: ", (Throwable)var17);
      }

      return plainText;
   }
}
