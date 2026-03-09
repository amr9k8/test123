package com.zoho.toolkit.commons.crypto;

import java.io.InputStream;
import java.io.OutputStream;

public interface EnDecrypt {
   String encrypt(String var1);

   byte[] encrypt(byte[] var1);

   OutputStream encrypt(OutputStream var1);

   String decrypt(String var1);

   byte[] decrypt(byte[] var1);

   InputStream decrypt(InputStream var1);

   String encrypt(String var1, String var2);

   byte[] encrypt(byte[] var1, String var2);

   OutputStream encrypt(OutputStream var1, String var2);

   String decrypt(String var1, String var2);

   byte[] decrypt(byte[] var1, String var2);

   InputStream decrypt(InputStream var1, String var2);

   String encrypt(String var1, char[] var2);

   byte[] encrypt(byte[] var1, char[] var2);

   OutputStream encrypt(OutputStream var1, char[] var2);

   String decrypt(String var1, char[] var2);

   byte[] decrypt(byte[] var1, char[] var2);

   InputStream decrypt(InputStream var1, char[] var2);
}
