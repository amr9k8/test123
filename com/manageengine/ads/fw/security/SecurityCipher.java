package com.manageengine.ads.fw.security;

public interface SecurityCipher {
   String encrypt(String var1) throws Exception;

   String encrypt(String var1, String var2) throws Exception;

   String decrypt(String var1) throws Exception;

   String decrypt(String var1, String var2) throws Exception;
}
