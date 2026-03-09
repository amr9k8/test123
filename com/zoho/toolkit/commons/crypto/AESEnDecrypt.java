package com.zoho.toolkit.commons.crypto;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.function.Supplier;
import org.jetbrains.annotations.ApiStatus.Internal;

public class AESEnDecrypt extends WrappedEnDecrypt {
   public AESEnDecrypt(char[] key, int keyLength) {
      this(key, keyLength, 65556);
   }

   public AESEnDecrypt(char[] key, int keyLength, int iterationCount) {
      super(key, 20, Utils::BASE16_ENCODE, Utils::BASE16_DECODE, EnDecryptBuilder.aesIVSpecCBCPaddedCipherFunction(iterationCount, keyLength));
   }

   @Internal
   public AESEnDecrypt(Supplier<char[]> keySupplier, int keyLength) {
      this(keySupplier, keyLength, 65556);
   }

   @Internal
   public AESEnDecrypt(Supplier<char[]> keySupplier, int keyLength, int iterationCount) {
      super(keySupplier, 20, Utils::BASE16_ENCODE, Utils::BASE16_DECODE, EnDecryptBuilder.aesIVSpecCBCPaddedCipherFunction(iterationCount, keyLength));
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public InputStream decrypt(InputStream var1, char[] var2) {
      return super.decrypt(var1, var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public byte[] decrypt(byte[] var1, char[] var2) {
      return super.decrypt(var1, var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public String decrypt(String var1, char[] var2) {
      return super.decrypt(var1, var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public OutputStream encrypt(OutputStream var1, char[] var2) {
      return super.encrypt(var1, var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public byte[] encrypt(byte[] var1, char[] var2) {
      return super.encrypt(var1, var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public String encrypt(String var1, char[] var2) {
      return super.encrypt(var1, var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public InputStream decrypt(InputStream var1) {
      return super.decrypt(var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public byte[] decrypt(byte[] var1) {
      return super.decrypt(var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public String decrypt(String var1) {
      return super.decrypt(var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public OutputStream encrypt(OutputStream var1) {
      return super.encrypt(var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public byte[] encrypt(byte[] var1) {
      return super.encrypt(var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public String encrypt(String var1) {
      return super.encrypt(var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public InputStream decrypt(InputStream var1, String var2) {
      return super.decrypt(var1, var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public byte[] decrypt(byte[] var1, String var2) {
      return super.decrypt(var1, var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public String decrypt(String var1, String var2) {
      return super.decrypt(var1, var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public OutputStream encrypt(OutputStream var1, String var2) {
      return super.encrypt(var1, var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public byte[] encrypt(byte[] var1, String var2) {
      return super.encrypt(var1, var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public String encrypt(String var1, String var2) {
      return super.encrypt(var1, var2);
   }
}
