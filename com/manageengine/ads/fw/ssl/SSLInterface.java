package com.manageengine.ads.fw.ssl;

public interface SSLInterface {
   void initalize(String var1, String var2, String var3, Boolean var4);

   boolean isSSLEnabled();

   boolean isKeystoreEncryptionEnabled();

   String getKeystoreFile();

   String getKeystorePass();

   String getKeystoreType();

   String getMaskedKeystorePass();

   void setSSLConfiguration();

   String getHTTPSPortConnectionSettings();

   void enableSSLConfiguration();

   boolean verifyKeystorePass();

   boolean setKeystoreMacro();

   boolean removeKeystoreMacro();

   String getEncryptedKeystorePass();

   void setEncryptedKeystorePass();

   void setKeystoreEncryptionStatus(boolean var1);

   boolean isKeystoreMacroRemoved();

   void setKeystoreMacroRemoveStatus(boolean var1);
}
