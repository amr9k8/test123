package com.zoho.tools;

import java.nio.ByteBuffer;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

public class AES256Util {
   private static final Logger LOGGER = Logger.getLogger(AES256Util.class.getName());
   private static final String ENCODING = "UTF-8";
   private static final char[] HEX = new char[]{'0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f'};
   private static int bit = 256;

   public static String encrypt(String plainText, String cryptKey) {
      try {
         SecureRandom random = new SecureRandom();
         byte[] bytes = new byte[20];
         random.nextBytes(bytes);
         SecretKeyFactory KeyFactory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1");
         PBEKeySpec spec = new PBEKeySpec(cryptKey.toCharArray(), bytes, 65556, bit);
         SecretKey secretkey = KeyFactory.generateSecret(spec);
         SecretKeySpec skc = new SecretKeySpec(secretkey.getEncoded(), "AES");
         Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
         byte[] iv = new byte[cipher.getBlockSize()];
         IvParameterSpec ivpa = new IvParameterSpec(iv);
         cipher.init(1, skc, ivpa);
         byte[] cleartext = plainText.getBytes("UTF-8");
         byte[] ciphertext = cipher.doFinal(cleartext);
         byte[] saltcipher = new byte[bytes.length + ciphertext.length];
         System.arraycopy(bytes, 0, saltcipher, 0, bytes.length);
         System.arraycopy(ciphertext, 0, saltcipher, bytes.length, ciphertext.length);
         return BASE16_ENCODE(saltcipher);
      } catch (InvalidKeySpecException | NoSuchAlgorithmException var14) {
         LOGGER.log(Level.SEVERE, "Key generation failed " + var14.getMessage(), (Throwable)var14);
      } catch (Exception var15) {
         LOGGER.log(Level.WARNING, "Encryption failed" + var15.getMessage(), (Throwable)var15);
      }

      return plainText;
   }

   public static String decrypt(String cipherText, String cryptKey) {
      try {
         byte[] saltBytes = new byte[20];
         ByteBuffer saltbuffer = ByteBuffer.wrap(BASE16_DECODE(cipherText));
         saltbuffer.get(saltBytes, 0, saltBytes.length);
         byte[] cipherbytes = new byte[saltbuffer.capacity() - saltBytes.length];
         saltbuffer.get(cipherbytes);
         SecretKeyFactory KeyFactory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1");
         PBEKeySpec spec = new PBEKeySpec(cryptKey.toCharArray(), saltBytes, 65556, bit);
         SecretKey secretkey = KeyFactory.generateSecret(spec);
         SecretKeySpec skc = new SecretKeySpec(secretkey.getEncoded(), "AES");
         Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
         byte[] iv = new byte[cipher.getBlockSize()];
         IvParameterSpec ivpa = new IvParameterSpec(iv);
         cipher.init(2, skc, ivpa);
         byte[] decryptbytes = cipher.doFinal(cipherbytes);
         return B2S(decryptbytes);
      } catch (InvalidKeySpecException | NoSuchAlgorithmException var13) {
         LOGGER.log(Level.SEVERE, "Key generation failed" + var13.getMessage(), (Throwable)var13);
      } catch (Exception var14) {
         LOGGER.log(Level.WARNING, "Decryption failed" + var14.getMessage(), (Throwable)var14);
      }

      return cipherText;
   }

   private static String B2S(byte[] bytes) {
      return new String(bytes);
   }

   private static String BASE16_ENCODE(byte[] input) {
      char[] b16 = new char[input.length * 2];
      int i = 0;

      for (byte c : input) {
         int low = c & 15;
         int high = (c & 240) >> 4;
         b16[i++] = HEX[high];
         b16[i++] = HEX[low];
      }

      return new String(b16);
   }

   private static byte[] BASE16_DECODE(String b16str) {
      int len = b16str.length();
      byte[] out = new byte[len / 2];
      int j = 0;

      for (int i = 0; i < len; i += 2) {
         int c1 = INT(b16str.charAt(i));
         int c2 = INT(b16str.charAt(i + 1));
         int bt = c1 << 4 | c2;
         out[j++] = (byte)bt;
      }

      return out;
   }

   private static int INT(char c) {
      return Integer.decode("0x" + c);
   }
}
