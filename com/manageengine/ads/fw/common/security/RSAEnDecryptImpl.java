package com.manageengine.ads.fw.common.security;

import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.crypto.Cipher;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONObject;

@Deprecated
public class RSAEnDecryptImpl implements ADSAsymmetricEnDecrypt {
   private static final Logger LOGGER = Logger.getLogger(RSAEnDecryptImpl.class.getName());
   private static final String RSA_ALGORITHM = "RSA";
   private int keyLength = 2048;

   @Override
   public void init(JSONObject specifiction) throws Exception {
      this.setKeyLength(specifiction.getInt("KEY_LENGTH"));
   }

   private void setKeyLength(int keyLength) {
      this.keyLength = keyLength;
   }

   private int getKeyLength() {
      return this.keyLength;
   }

   @Override
   public String encrypt(String publicKey, String plainText) {
      String cipherText = null;

      try {
         Cipher cipher = Cipher.getInstance("RSA");
         X509EncodedKeySpec spec = new X509EncodedKeySpec(Base64.decodeBase64(publicKey));
         KeyFactory keyFactory = KeyFactory.getInstance("RSA");
         cipher.init(1, keyFactory.generatePublic(spec));
         cipherText = Base64.encodeBase64URLSafeString(cipher.doFinal(plainText.getBytes("UTF-8")));
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in RSA Encryption: ", (Throwable)var7);
      }

      return cipherText;
   }

   @Override
   public String decrypt(String privateKey, String cipherText) {
      String plainText = null;

      try {
         Cipher cipher = Cipher.getInstance("RSA");
         PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(Base64.decodeBase64(privateKey));
         KeyFactory keyFactory = KeyFactory.getInstance("RSA");
         cipher.init(2, keyFactory.generatePrivate(spec));
         plainText = new String(cipher.doFinal(Base64.decodeBase64(cipherText)), "UTF-8");
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in RSA Decryption: ", (Throwable)var7);
      }

      return plainText;
   }

   @Override
   public JSONObject createAsymmetricKeys() {
      JSONObject asymmetricKeys = new JSONObject();

      try {
         KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA");
         keyGen.initialize(this.getKeyLength());
         KeyPair keyPair = keyGen.generateKeyPair();
         asymmetricKeys.put("PUBLIC_KEY", Base64.encodeBase64String(keyPair.getPublic().getEncoded()));
         asymmetricKeys.put("PRIVATE_KEY", Base64.encodeBase64String(keyPair.getPrivate().getEncoded()));
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while generating RSA Asymmetric Keys: ", (Throwable)var4);
      }

      return asymmetricKeys;
   }
}
