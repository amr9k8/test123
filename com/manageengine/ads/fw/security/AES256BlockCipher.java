package com.manageengine.ads.fw.security;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.AlgorithmParameters;
import java.security.InvalidAlgorithmParameterException;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.security.spec.InvalidKeySpecException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.crypto.BadPaddingException;
import javax.crypto.Cipher;
import javax.crypto.IllegalBlockSizeException;
import javax.crypto.NoSuchPaddingException;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import org.apache.commons.codec.binary.Base64;

public class AES256BlockCipher implements SecurityCipher {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static final String ALGO_TAGV1 = "tagv0001";

   @Override
   public String encrypt(String plainText) throws Exception {
      throw new UnsupportedOperationException("Encryption without salt is not supported");
   }

   @Override
   public String encrypt(String plainText, String salt) throws Exception {
      if (!Base64.isBase64(salt) || salt.getBytes().length == 16) {
         salt = new String(Base64.encodeBase64(salt.getBytes()));
      }

      SecretKeySpec secret = new SecretKeySpec(Base64.decodeBase64(salt), "AES");
      Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
      cipher.init(1, secret);
      AlgorithmParameters params = cipher.getParameters();
      byte[] ivBytes = params.getParameterSpec(IvParameterSpec.class).getIV();
      byte[] encryptedTextBytes = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
      byte[] buffer = new byte[ivBytes.length + encryptedTextBytes.length];
      System.arraycopy(ivBytes, 0, buffer, 0, ivBytes.length);
      System.arraycopy(encryptedTextBytes, 0, buffer, ivBytes.length, encryptedTextBytes.length);
      return "tagv0001" + new String(Base64.encodeBase64(buffer));
   }

   @Override
   public String decrypt(String cipherText) throws Exception {
      throw new UnsupportedOperationException("Decryption without salt is not supported");
   }

   @Override
   public String decrypt(String cipherText, String salt) throws Exception {
      String var3 = cipherText.substring(0, "tagv0001".length());
      byte var4 = -1;
      switch (var3.hashCode()) {
         case -744664547:
            if (var3.equals("tagv0001")) {
               var4 = 0;
            }
         default:
            switch (var4) {
               case 0:
                  cipherText = cipherText.substring("tagv0001".length());
                  Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
                  ByteBuffer buffer = ByteBuffer.wrap(Base64.decodeBase64(cipherText));
                  byte[] ivBytes = new byte[cipher.getBlockSize()];
                  buffer.get(ivBytes, 0, ivBytes.length);
                  byte[] encryptedTextBytes = new byte[buffer.capacity() - ivBytes.length];
                  buffer.get(encryptedTextBytes);
                  if (!Base64.isBase64(salt) || salt.getBytes().length == 16) {
                     salt = new String(Base64.encodeBase64(salt.getBytes()));
                  }

                  SecretKeySpec secret = new SecretKeySpec(Base64.decodeBase64(salt), "AES");
                  cipher.init(2, secret, new IvParameterSpec(ivBytes));
                  byte[] decryptedTextBytes = cipher.doFinal(encryptedTextBytes);
                  return new String(decryptedTextBytes);
               default:
                  return decryptUsingOldAlgorithm(cipherText, salt);
            }
      }
   }

   protected static String decryptUsingOldAlgorithm(String cipherText, String salt) throws NoSuchAlgorithmException, NoSuchPaddingException, InvalidKeySpecException, InvalidKeyException, InvalidAlgorithmParameterException, IllegalBlockSizeException, BadPaddingException {
      out.log(Level.INFO, "Trying with old pbkdf2 key for compatibility, this does not have algo tag");
      Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
      ByteBuffer buffer = ByteBuffer.wrap(Base64.decodeBase64(cipherText));
      byte[] saltBytes = new byte[20];
      buffer.get(saltBytes, 0, saltBytes.length);
      byte[] ivBytes = new byte[cipher.getBlockSize()];
      buffer.get(ivBytes, 0, ivBytes.length);
      byte[] encryptedTextBytes = new byte[buffer.capacity() - saltBytes.length - ivBytes.length];
      buffer.get(encryptedTextBytes);
      SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
      PBEKeySpec spec = new PBEKeySpec(salt.toCharArray(), saltBytes, 65556, 256);
      SecretKey secretKey = factory.generateSecret(spec);
      SecretKeySpec secret = new SecretKeySpec(secretKey.getEncoded(), "AES");
      cipher.init(2, secret, new IvParameterSpec(ivBytes));
      byte[] decryptedTextBytes = cipher.doFinal(encryptedTextBytes);
      return new String(decryptedTextBytes);
   }
}
