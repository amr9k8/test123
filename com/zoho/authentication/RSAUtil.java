package com.zoho.authentication;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.math.BigInteger;
import java.security.InvalidKeyException;
import java.security.Key;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPrivateKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.logging.Logger;
import javax.crypto.BadPaddingException;
import javax.crypto.Cipher;
import javax.crypto.IllegalBlockSizeException;
import javax.crypto.NoSuchPaddingException;

public class RSAUtil {
   private static final Logger LOGGER = Logger.getLogger(RSAUtil.class.getName());
   private static String publicKey = null;
   private static PrivateKey privateKey = null;

   public static void init() throws NoSuchAlgorithmException, Exception {
      KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
      kpg.initialize(2048);
      KeyPair keyPair = kpg.generateKeyPair();
      byte[] pub = keyPair.getPublic().getEncoded();
      publicKey = Base64.getEncoder().encodeToString(pub);
      privateKey = keyPair.getPrivate();
   }

   public static String getPublicKey() {
      return publicKey;
   }

   public static PublicKey getPublicKey(String base64PublicKey) {
      PublicKey publicKey = null;

      try {
         X509EncodedKeySpec keySpec = new X509EncodedKeySpec(Base64.getDecoder().decode(base64PublicKey.getBytes()));
         KeyFactory keyFactory = KeyFactory.getInstance("RSA");
         return keyFactory.generatePublic(keySpec);
      } catch (Exception var4) {
         LOGGER.severe("couldn't get PublicKey from the given string ");
         return publicKey;
      }
   }

   private static PrivateKey getPrivateKey(String base64PrivateKey) {
      PrivateKey privateKey = null;
      PKCS8EncodedKeySpec keySpec = new PKCS8EncodedKeySpec(Base64.getDecoder().decode(base64PrivateKey.getBytes()));
      KeyFactory keyFactory = null;

      try {
         keyFactory = KeyFactory.getInstance("RSA");
         privateKey = keyFactory.generatePrivate(keySpec);
      } catch (Exception var5) {
         LOGGER.severe("couldn't get PrivateKey from the given string ");
      }

      return privateKey;
   }

   public static String getPrivateKey() {
      return Base64.getEncoder().encodeToString(privateKey.getEncoded());
   }

   public static void saveKeyToFile(String fileName, BigInteger modulus, BigInteger exponent) throws IOException {
      try (ObjectOutputStream ObjOutputStream = new ObjectOutputStream(new BufferedOutputStream(new FileOutputStream(fileName)))) {
         ObjOutputStream.writeObject(modulus);
         ObjOutputStream.writeObject(exponent);
      } catch (Exception var16) {
         LOGGER.severe("Unable save Key to a file " + var16.getCause().getMessage());
      }
   }

   public static Key readKeyFromFile(String keyFileName) throws IOException {
      Key key = null;

      try (
         InputStream inputStream = new FileInputStream(keyFileName);
         ObjectInputStream objectInputStream = new ObjectInputStream(new BufferedInputStream(inputStream));
      ) {
         BigInteger modulus = (BigInteger)objectInputStream.readObject();
         BigInteger exponent = (BigInteger)objectInputStream.readObject();
         KeyFactory keyFactory = KeyFactory.getInstance("RSA");
         if (keyFileName.startsWith("public")) {
            key = keyFactory.generatePublic(new RSAPublicKeySpec(modulus, exponent));
         } else {
            key = keyFactory.generatePrivate(new RSAPrivateKeySpec(modulus, exponent));
         }
      } catch (Exception var36) {
         LOGGER.severe("Unable to read Key file " + var36.getCause().getMessage());
      }

      return key;
   }

   public static String encrypt(String data) {
      try {
         return encrypt(data, getPublicKey());
      } catch (Exception var2) {
         LOGGER.severe("encryption failed with Message:" + var2.getMessage());
         return data;
      }
   }

   public static String encrypt(String data, String publicKey) {
      try {
         Cipher cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding");
         cipher.init(1, getPublicKey(publicKey));
         return new String(cipher.doFinal(data.getBytes()), "UTF-8");
      } catch (Exception var3) {
         LOGGER.severe("encryption failed with Message:" + var3.getMessage());
         return data;
      }
   }

   public static String decrypt(byte[] data, String privateKey) throws NoSuchPaddingException, NoSuchAlgorithmException, InvalidKeyException, BadPaddingException, IllegalBlockSizeException {
      Cipher cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding");
      cipher.init(2, getPrivateKey(privateKey));
      return new String(cipher.doFinal(data));
   }

   public static String decrypt(String data) {
      try {
         return decrypt(Base64.getDecoder().decode(data.getBytes()), getPrivateKey());
      } catch (Exception var2) {
         LOGGER.severe("decryption failed with Message:" + var2.getMessage());
         return data;
      }
   }

   static {
      try {
         init();
      } catch (Exception var1) {
         LOGGER.warning("couldn't initiaze RSA keypair. " + var1.getMessage());
      }
   }
}
