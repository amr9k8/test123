package com.zoho.toolkit.commons.crypto;

import java.io.InputStream;
import java.io.OutputStream;

abstract class AbstractEnDecrypt implements EnDecrypt {
   protected abstract char[] key();

   protected char[] getKey(String key) {
      return key == null ? this.key() : key.toCharArray();
   }

   protected char[] getKey(char[] key) {
      return key == null ? this.key() : key;
   }

   @Override
   public String encrypt(String content, String key) {
      return this.encrypt(content, this.getKey(key));
   }

   @Override
   public byte[] encrypt(byte[] content, String key) {
      return this.encrypt(content, this.getKey(key));
   }

   @Override
   public OutputStream encrypt(OutputStream outputStream, String key) {
      return this.encrypt(outputStream, this.getKey(key));
   }

   @Override
   public String decrypt(String encryptedContent, String key) {
      return this.decrypt(encryptedContent, this.getKey(key));
   }

   @Override
   public byte[] decrypt(byte[] encryptedContent, String key) {
      return this.decrypt(encryptedContent, this.getKey(key));
   }

   @Override
   public InputStream decrypt(InputStream encryptedStream, String key) {
      return this.decrypt(encryptedStream, this.getKey(key));
   }

   @Override
   public String encrypt(String content) {
      return this.encrypt(content, this.key());
   }

   @Override
   public byte[] encrypt(byte[] content) {
      return this.encrypt(content, this.key());
   }

   @Override
   public OutputStream encrypt(OutputStream outputStream) {
      return this.encrypt(outputStream, this.key());
   }

   @Override
   public String decrypt(String encryptedContent) {
      return this.decrypt(encryptedContent, this.key());
   }

   @Override
   public byte[] decrypt(byte[] encryptedContent) {
      return this.decrypt(encryptedContent, this.key());
   }

   @Override
   public InputStream decrypt(InputStream encryptedStream) {
      return this.decrypt(encryptedStream, this.key());
   }
}
