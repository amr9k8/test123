package com.adventnet.iam.security;

import javax.servlet.http.HttpServletRequest;

public interface EncryptionProvider {
   String getProviderName();

   String getEncryptionPublicKey(HttpServletRequest var1, EncryptionProtectionRule var2, String var3);

   String decrypt(HttpServletRequest var1, EncryptionProtectionRule var2, String var3, String var4) throws Exception;
}
