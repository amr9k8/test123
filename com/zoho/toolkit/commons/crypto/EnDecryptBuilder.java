package com.zoho.toolkit.commons.crypto;

import java.security.GeneralSecurityException;
import java.security.InvalidKeyException;
import java.security.spec.AlgorithmParameterSpec;
import java.util.Base64;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Function;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import lombok.Generated;

class EnDecryptBuilder {
   static final int DEFAULT_ITERATION_COUNT = 1024;
   private static final String SECRET_KEY_ALGORITHM = "PBKDF2WithHmacSHA1";
   private char[] key;
   private int saltSize = 20;
   private CipherGenerator cipherGenerator;
   private Function<byte[], String> encoder = bytes -> {
      return Base64.getEncoder().encodeToString(bytes);
   };
   private Function<String, byte[]> decoder = s -> {
      return Base64.getDecoder().decode(s);
   };

   public static EnDecryptBuilder newBuilder() {
      return new EnDecryptBuilder();
   }

   public EnDecryptBuilder randomKey() {
      return this.randomKey(20);
   }

   public EnDecryptBuilder randomKey(int keySize) {
      return this.key(Utils.randomChars(keySize));
   }

   public EnDecryptBuilder key(String key) {
      return this.key(key.toCharArray());
   }

   public EnDecryptBuilder key(char[] key) {
      this.key = key;
      return this;
   }

   public EnDecryptBuilder saltSize(int saltSize) {
      if (saltSize <= 0) {
         throw new IllegalArgumentException("Salt size should be greater than 0");
      } else {
         this.saltSize = saltSize;
         return this;
      }
   }

   public EnDecryptBuilder aes128IVSpecEncryption() {
      return this.aes128IVSpecEncryption(1024);
   }

   public EnDecryptBuilder aes128IVSpecEncryption(int iterationCount) {
      return this.aesIVSpecEncryption(iterationCount, 128);
   }

   public EnDecryptBuilder aes256IVSpecEncryption() {
      return this.aes256IVSpecEncryption(1024);
   }

   public EnDecryptBuilder aes256IVSpecEncryption(int iterationCount) {
      return this.aesIVSpecEncryption(iterationCount, 256);
   }

   private EnDecryptBuilder aesIVSpecEncryption(int iterationCount, int keyLength) {
      this.cipherGenerator = aesIVSpecCBCPaddedCipherFunction(iterationCount, keyLength);
      return this;
   }

   public EnDecryptBuilder aes128GCMEncryption() {
      return this.aes128GCMEncryption(1024);
   }

   public EnDecryptBuilder aes128GCMEncryption(int iterationCount) {
      return this.aesGCMEncryption(iterationCount, 128);
   }

   public EnDecryptBuilder aes256GCMEncryption() {
      return this.aes256GCMEncryption(1024);
   }

   public EnDecryptBuilder aes256GCMEncryption(int iterationCount) {
      return this.aesGCMEncryption(iterationCount, 256);
   }

   private EnDecryptBuilder aesGCMEncryption(int iterationCount, int keyLength) {
      this.cipherGenerator = aesGCMSpecNoPaddedCipherFunction(iterationCount, keyLength);
      return this;
   }

   public EnDecryptBuilder encoder(Function<byte[], String> encoder) {
      this.encoder = encoder;
      return this;
   }

   public EnDecryptBuilder decoder(Function<String, byte[]> decoder) {
      this.decoder = decoder;
      return this;
   }

   public EnDecrypt build() {
      Objects.requireNonNull(this.key, "Key should be provided");
      return new DefaultEnDecrypt(this.key, this.saltSize, this.encoder, this.decoder, this.cipherGenerator);
   }

   static CipherGenerator aesIVSpecCBCPaddedCipherFunction(int iterationCount, int keyLength) {
      return cipherGenerator("AES/CBC/PKCS5Padding", EnDecryptBuilder::ivParameterSpec, aesSecretKeySpecFunction(iterationCount, keyLength));
   }

   static CipherGenerator aesGCMSpecNoPaddedCipherFunction(int iterationCount, int keyLength) {
      return cipherGenerator("AES/GCM/NoPadding", EnDecryptBuilder::gcmParameterSpec, aesSecretKeySpecFunction(iterationCount, keyLength));
   }

   static IvParameterSpec ivParameterSpec(byte[] ivBlock) {
      return new IvParameterSpec(ivBlock);
   }

   static GCMParameterSpec gcmParameterSpec(byte[] block) {
      return new GCMParameterSpec(128, block);
   }

   static BiFunction<char[], byte[], SecretKeySpec> aesSecretKeySpecFunction(int iterationCount, int keyLength) {
      return (encryptionKey, saltBytes) -> {
         return secretKeySpec(encryptionKey, saltBytes, iterationCount, keyLength, "PBKDF2WithHmacSHA1", "AES");
      };
   }

   static SecretKeySpec secretKeySpec(
      char[] encryptionKey, byte[] saltBytes, int iterationCount, int keyLength, String secretKeyAlgorithm, String secretKeySpecAlgorithm
   ) {
      try {
         PBEKeySpec spec = new PBEKeySpec(encryptionKey, saltBytes, iterationCount, keyLength);
         SecretKey secretkey = SecretKeyFactory.getInstance(secretKeyAlgorithm).generateSecret(spec);
         return new SecretKeySpec(secretkey.getEncoded(), secretKeySpecAlgorithm);
      } catch (GeneralSecurityException var8) {
         throw checkForInvalidKeyException(var8);
      }
   }

   private static CipherGenerator cipherGenerator(
      String algorithm, Function<byte[], AlgorithmParameterSpec> parameterSpecFunction, BiFunction<char[], byte[], SecretKeySpec> secretKeySpecFunction
   ) {
      return (encryptMode, salt, key) -> {
         try {
            Cipher cipher = Cipher.getInstance(algorithm);
            byte[] iv = new byte[cipher.getBlockSize()];
            AlgorithmParameterSpec spec = parameterSpecFunction.apply(iv);
            SecretKeySpec keySpec = secretKeySpecFunction.apply(key, salt);
            cipher.init(encryptMode, keySpec, spec);
            return cipher;
         } catch (GeneralSecurityException var10) {
            throw checkForInvalidKeyException(var10);
         }
      };
   }

   private static RuntimeException checkForInvalidKeyException(GeneralSecurityException e) {
      return e instanceof InvalidKeyException && e.getMessage().contains("Illegal key size")
         ? new RuntimeException("Possible reason for exception: The jre used should contain unlimited strength jce jars", e)
         : new RuntimeException(e);
   }

   @Generated
   private EnDecryptBuilder() {
   }
}
