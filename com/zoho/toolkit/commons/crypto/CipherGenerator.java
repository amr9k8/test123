package com.zoho.toolkit.commons.crypto;

import javax.crypto.Cipher;

@FunctionalInterface
interface CipherGenerator {
   Cipher getCipher(int var1, byte[] var2, char[] var3);
}
