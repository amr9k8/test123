package com.adventnet.iam.security;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.spec.MGF1ParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.CipherOutputStream;
import javax.crypto.IllegalBlockSizeException;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.crypto.spec.PSource.PSpecified;
import org.apache.commons.io.IOUtils;
import org.json.JSONObject;

public class EncryptUtil {
   private static final Logger LOGGER = Logger.getLogger(EncryptUtil.class.getName());
   static final String RSA = "RSA";
   static final int KEYSIZE_2048 = 2048;
   static final String RSA_ECB_OAEP = "RSA/ECB/OAEPWITHSHA-256ANDMGF1PADDING";
   static final String SHA_256 = "SHA-256";
   static final String MGF1 = "MGF1";
   static final String AES = "AES";
   static final int ENCRYPTMODE = 1;
   static final int DECRYPTMODE = 0;
   static final String BC = "BC";
   static final String AES_GCM_MODE = "AES/GCM/NoPadding";
   static final int GCM_TAG_LENGTH = 16;
   static final String BASE64_ENCODING = "Base64";
   private static final String UTF_8 = "UTF-8";
   static final String DEF_SERVER_KEY_ID = "3ff8ab8e30889ee7851eecad7809fea9";
   private static final byte[] PADDED_KEY_BYTES = Arrays.copyOf("bmserp".getBytes(Charset.forName("UTF-8")), 16);

   public static String encrypt(String data, byte[] encryptionKey) throws Exception {
      if (SecurityUtil.isValid(data)) {
         byte[] encryptedData = encryptData(data.getBytes("UTF-8"), encryptionKey);
         return new String(base64Encode(encryptedData), "UTF-8");
      } else {
         return null;
      }
   }

   public static byte[] encrypt(byte[] data, byte[] encryptionKey) throws Exception {
      byte[] encryptedData = encryptData(data, encryptionKey);
      return base64Encode(encryptedData);
   }

   public static String decrypt(String data, byte[] encryptionKey) throws Exception {
      if (SecurityUtil.isValid(data)) {
         byte[] decryptedData = decryptData(base64Decode(data), encryptionKey);
         return new String(decryptedData, "UTF-8");
      } else {
         return data;
      }
   }

   public static String decrypt(String data, String encryptionKey, String privateKey) throws Exception {
      byte[] encryptKey = decryptEncryptionKey(encryptionKey, privateKey);
      return decrypt(data, encryptKey);
   }

   public static byte[] decrypt(InputStream data, byte[] encryptionKey) throws Exception {
      return data != null ? decryptData(base64Decode(IOUtils.toByteArray(data)), encryptionKey) : null;
   }

   public static byte[] decrypt(InputStream data, String encryptionKey, String privateKey) throws Exception {
      byte[] encryptKey = decryptEncryptionKey(encryptionKey, privateKey);
      return decrypt(data, encryptKey);
   }

   public static byte[] decrypt(byte[] data, byte[] encryptionKey) throws Exception {
      return decryptData(base64Decode(data), encryptionKey);
   }

   private static byte[] encryptData(byte[] data, byte[] encryptionKey) throws Exception {
      byte[] key = Arrays.copyOfRange(encryptionKey, 0, 32);
      byte[] iv = Arrays.copyOfRange(encryptionKey, 32, encryptionKey.length);
      return encryptData(data, key, iv);
   }

   static byte[] encryptData(byte[] data, byte[] key, byte[] iv) throws Exception {
      Cipher cipher = getCipherInstance(key, iv, 1);
      return cipher.doFinal(data, 0, data.length);
   }

   private static byte[] decryptData(byte[] data, byte[] encryptionKey) throws Exception {
      byte[] key = Arrays.copyOfRange(encryptionKey, 0, 32);
      byte[] iv = Arrays.copyOfRange(encryptionKey, 32, encryptionKey.length);
      Cipher cipher = getCipherInstance(key, iv, 0);
      return cipher.doFinal(data, 0, data.length);
   }

   private static Cipher getCipherInstance(byte[] key, byte[] iv, int mode) throws Exception {
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      SecretKeySpec secretKeySpec = new SecretKeySpec(key, "AES");
      GCMParameterSpec gcmParameterSpec = new GCMParameterSpec(128, iv);
      if (mode == 1) {
         cipher.init(1, secretKeySpec, gcmParameterSpec);
      } else if (mode == 0) {
         cipher.init(2, secretKeySpec, gcmParameterSpec);
      }

      return cipher;
   }

   public static byte[] generateEncryptionKey() {
      byte[] key = getAESKey();
      byte[] iv = getAESGCMIV();
      byte[] keyIv = new byte[key.length + iv.length];
      ByteBuffer buffer = ByteBuffer.wrap(keyIv);
      buffer.put(key);
      buffer.put(iv);
      return buffer.array();
   }

   public static byte[] appendTimeToEncryptionKey(byte[] keyIv) {
      byte[] wafEncryption = new byte[9 + keyIv.length];
      ByteBuffer buffer = ByteBuffer.wrap(wafEncryption);
      buffer.putLong(System.currentTimeMillis());
      buffer.put((byte)45);
      buffer.put(keyIv);
      return buffer.array();
   }

   public static byte[] getAESKey() {
      SecureRandom secureRandom = new SecureRandom();
      byte[] bytes = new byte[32];
      secureRandom.nextBytes(bytes);
      return bytes;
   }

   public static byte[] getAESGCMIV() {
      SecureRandom secureRandom = new SecureRandom();
      byte[] bytes = new byte[12];
      secureRandom.nextBytes(bytes);
      return bytes;
   }

   public static String encryptEncryptionKey(byte[] encryptionKey, String publicKeyStr) throws Exception {
      byte[] publicKeyBytes = base64Decode(publicKeyStr);
      X509EncodedKeySpec keySpec = new X509EncodedKeySpec(publicKeyBytes);
      KeyFactory keyFactory = KeyFactory.getInstance("RSA");
      PublicKey publicKey = keyFactory.generatePublic(keySpec);
      Cipher encryptCipher = Cipher.getInstance("RSA/ECB/OAEPWITHSHA-256ANDMGF1PADDING");
      OAEPParameterSpec oaepParams = new OAEPParameterSpec("SHA-256", "MGF1", new MGF1ParameterSpec("SHA-256"), PSpecified.DEFAULT);
      encryptCipher.init(1, publicKey, oaepParams);
      byte[] encryptedBytes = encryptCipher.doFinal(encryptionKey);
      return base64EncodeToString(encryptedBytes);
   }

   public static byte[] decryptEncryptionKey(String encryptionKey, String privateKeyStr) throws Exception {
      byte[] privateKeyBytes = base64Decode(privateKeyStr);
      PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(privateKeyBytes);
      KeyFactory kf = KeyFactory.getInstance("RSA");
      PrivateKey privateKey = kf.generatePrivate(spec);
      Cipher decryptCipher = Cipher.getInstance("RSA/ECB/OAEPWITHSHA-256ANDMGF1PADDING");
      OAEPParameterSpec oaepParams = new OAEPParameterSpec("SHA-256", "MGF1", new MGF1ParameterSpec("SHA-256"), PSpecified.DEFAULT);
      decryptCipher.init(2, privateKey, oaepParams);
      return decryptCipher.doFinal(base64Decode(encryptionKey));
   }

   static byte[] checkValidityAndGetEncryptionKey(byte[] encryptionKey, boolean isEnablePayloadEncryptionKeyTimeout, long keyExpiryTime) {
      if (isEnablePayloadEncryptionKeyTimeout) {
         int delimiterIndex = 8;
         if (encryptionKey[delimiterIndex] != 45) {
            LOGGER.log(Level.SEVERE, "Could not verify waf encryption key validity as time is missing.");
            throw new IAMSecurityException("INVALID_PAYLOAD_ENCRYPTION_KEY");
         }

         byte[] generatedTime = Arrays.copyOfRange(encryptionKey, 0, delimiterIndex);
         long generatedTimeAsLong = ByteBuffer.wrap(generatedTime).getLong();
         long diffTime = Math.abs(System.currentTimeMillis() - generatedTimeAsLong);
         if (diffTime > keyExpiryTime) {
            LOGGER.log(
               Level.SEVERE,
               "WAF Encryption key is expired. Generated Time : \"{0}\" Expiry Time : \"{1}\" Diff Time : \"{2}\"",
               new Object[]{generatedTimeAsLong, keyExpiryTime, diffTime}
            );
            throw new IAMSecurityException("PAYLOAD_ENCRYPTION_KEY_EXPIRED");
         }

         encryptionKey = Arrays.copyOfRange(encryptionKey, delimiterIndex + 1, encryptionKey.length);
      }

      return encryptionKey;
   }

   static String base64EncodeToString(byte[] data) {
      return Base64.getEncoder().encodeToString(data);
   }

   static byte[] base64Encode(byte[] data) {
      return Base64.getEncoder().encode(data);
   }

   static byte[] base64Decode(byte[] data) {
      return Base64.getDecoder().decode(data);
   }

   static byte[] base64Decode(String data) {
      return Base64.getDecoder().decode(data);
   }

   public static Object[] encryptFilestream(BufferedOutputStream out, String publicKey) throws Exception {
      byte[] key = getAESKey();
      byte[] iv = getAESGCMIV();
      byte[] keyIv = new byte[key.length + iv.length];
      ByteBuffer buffer = ByteBuffer.wrap(keyIv);
      buffer.put(key);
      buffer.put(iv);
      keyIv = buffer.array();
      String encryptedKeyIv = encryptEncryptionKey(keyIv, publicKey);
      return new Object[]{encryptedKeyIv, encryptFilestream(out, key, iv)};
   }

   static OutputStream encryptFilestream(BufferedOutputStream out, byte[] key, byte[] iv) throws Exception {
      Cipher encryptCipher = getCipherInstance(key, iv, 1);
      OutputStream eos = Base64.getEncoder().wrap(out);
      return new CipherOutputStream(eos, encryptCipher);
   }

   static InputStream decryptFilestream(BufferedInputStream in, byte[] decryptedKeyIv) throws Exception {
      byte[] key = Arrays.copyOfRange(decryptedKeyIv, 0, 32);
      byte[] iv = Arrays.copyOfRange(decryptedKeyIv, 32, decryptedKeyIv.length);
      return decryptFilestream(in, key, iv);
   }

   static InputStream decryptFilestream(BufferedInputStream in, byte[] key, byte[] iv) throws Exception {
      InputStream dis = Base64.getDecoder().wrap(in);
      Cipher decryptCipher = getCipherInstance(key, iv, 0);
      InputStream cis = new CipherInputStream(dis, decryptCipher);
      return cis;
   }

   public static JSONObject generateKeyPair(String algorithm, int keySize) throws Exception {
      KeyPairGenerator kpGen = KeyPairGenerator.getInstance(algorithm);
      kpGen.initialize(keySize);
      KeyPair rsaKeyPair = kpGen.generateKeyPair();
      String privateKey = Base64.getEncoder().encodeToString(rsaKeyPair.getPrivate().getEncoded());
      String publicKey = Base64.getEncoder().encodeToString(rsaKeyPair.getPublic().getEncoded());
      algorithm = algorithm + "_" + keySize;
      JSONObject keyPairObject = new JSONObject();
      keyPairObject.put("publickey", publicKey);
      keyPairObject.put("privatekey", privateKey);
      keyPairObject.put("algorithm", algorithm);
      return keyPairObject;
   }

   public static String checkAndDecrypt(String val) throws Exception {
      try {
         return SecurityUtil.isValid(val) ? decrypt(val) : val;
      } catch (IllegalBlockSizeException var2) {
         return val;
      }
   }

   public static String decrypt(String s) throws Exception {
      Pattern p = Pattern.compile("\\p{XDigit}\\p{XDigit}");
      byte[] encryptedBytes = null;
      Matcher m = p.matcher(s);
      if (s.length() / 2 == 0) {
         encryptedBytes = new byte[s.length()];
      } else {
         encryptedBytes = new byte[s.length() / 2];
      }

      int k = 0;

      while (m.find()) {
         encryptedBytes[k++] = (byte)Integer.parseInt(m.group(), 16);
      }

      SecretKeySpec skeySpec = new SecretKeySpec(PADDED_KEY_BYTES, "AES");
      Cipher cipher = Cipher.getInstance("AES");
      cipher.init(2, skeySpec);
      return new String(cipher.doFinal(encryptedBytes), "UTF-8");
   }
}
