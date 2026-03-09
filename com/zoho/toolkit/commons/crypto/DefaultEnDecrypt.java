package com.zoho.toolkit.commons.crypto;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.function.Function;
import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.CipherOutputStream;
import lombok.Generated;

class DefaultEnDecrypt extends AbstractEnDecrypt {
   private final char[] key;
   private final int saltSize;
   private final Function<byte[], String> encoder;
   private final Function<String, byte[]> decoder;
   private final CipherGenerator cipherGenerator;

   @Override
   protected char[] key() {
      return this.key;
   }

   @Override
   public String encrypt(String content, char[] key) {
      byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
      byte[] encryptedBytes = this.encryptInternal(bytes, key);
      return this.encoder.apply(encryptedBytes);
   }

   @Override
   public byte[] encrypt(byte[] content, char[] key) {
      return this.encryptInternal(content, key);
   }

   private byte[] encryptInternal(byte[] content, char[] key) {
      key = this.getKey(key);
      byte[] salt = Utils.randomBytes(this.saltSize);
      Cipher cipher = this.cipherGenerator.getCipher(1, salt, key);
      byte[] encryptedContent = this.doFinal(cipher, content);
      return this.join(salt, encryptedContent);
   }

   @Override
   public OutputStream encrypt(OutputStream outputStream, char[] key) {
      key = this.getKey(key);
      byte[] salt = Utils.randomBytes(this.saltSize);
      this.writeSalt(outputStream, salt);
      Cipher cipher = this.cipherGenerator.getCipher(1, salt, key);
      return new CipherOutputStream(outputStream, cipher);
   }

   protected void writeSalt(OutputStream outputStream, byte[] salt) {
      this.writeBytes(outputStream, salt);
   }

   @Override
   public String decrypt(String encryptedContent, char[] key) {
      byte[] encryptedBytes = this.decoder.apply(encryptedContent);
      byte[] decryptedBytes = this.decryptInternal(encryptedBytes, key);
      return new String(decryptedBytes, StandardCharsets.UTF_8);
   }

   @Override
   public byte[] decrypt(byte[] encryptedContent, char[] key) {
      return this.decryptInternal(encryptedContent, key);
   }

   private byte[] decryptInternal(byte[] encryptedContent, char[] key) {
      key = this.getKey(key);
      byte[] salt = this.readSalt(encryptedContent);
      byte[] actualEncryptedContent = this.readEncryptedContent(encryptedContent);
      Cipher cipher = this.cipherGenerator.getCipher(2, salt, key);
      return this.doFinal(cipher, actualEncryptedContent);
   }

   protected byte[] readSalt(byte[] encryptedContent) {
      return Arrays.copyOf(encryptedContent, this.saltSize);
   }

   protected byte[] readEncryptedContent(byte[] encryptedContent) {
      return Arrays.copyOfRange(encryptedContent, this.saltSize, encryptedContent.length);
   }

   @Override
   public InputStream decrypt(InputStream encryptedStream, char[] key) {
      key = this.getKey(key);
      byte[] salt = this.readSalt(encryptedStream, this.saltSize);
      Cipher cipher = this.cipherGenerator.getCipher(2, salt, key);
      return new CipherInputStream(encryptedStream, cipher);
   }

   protected byte[] readSalt(InputStream encryptedStream, int saltSize) {
      byte[] salt = new byte[saltSize];
      this.readBytes(encryptedStream, salt);
      return salt;
   }

   private byte[] join(byte[] bytes1, byte[] bytes2) {
      byte[] bytes = new byte[bytes1.length + bytes2.length];
      System.arraycopy(bytes1, 0, bytes, 0, bytes1.length);
      System.arraycopy(bytes2, 0, bytes, bytes1.length, bytes2.length);
      return bytes;
   }

   private void readBytes(InputStream inputStream, byte[] bytes) {
      try {
         inputStream.read(bytes);
      } catch (IOException var4) {
         throw new UncheckedIOException(var4);
      }
   }

   private void writeBytes(OutputStream outputStream, byte[] bytes) {
      try {
         outputStream.write(bytes);
      } catch (IOException var4) {
         throw new UncheckedIOException(var4);
      }
   }

   private byte[] doFinal(Cipher cipher, byte[] content) {
      try {
         return cipher.doFinal(content);
      } catch (Exception var4) {
         throw new RuntimeException(var4);
      }
   }

   @Generated
   protected DefaultEnDecrypt(char[] key, int saltSize, Function<byte[], String> encoder, Function<String, byte[]> decoder, CipherGenerator cipherGenerator) {
      this.key = key;
      this.saltSize = saltSize;
      this.encoder = encoder;
      this.decoder = decoder;
      this.cipherGenerator = cipherGenerator;
   }
}
