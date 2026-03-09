package com.manageengine.ads.fw.ssl;

import com.manageengine.ads.fw.common.util.CommonUtil;

public final class SSLConstants {
   public static boolean isFIPSModeEnabled = CommonUtil.isFIPSModeEnabled();
   public static final String DEFAULT_KEYSTORE_PASSWORD = "adventnet";
   public static final String DEFAULT_KEYSTORE_DIR = "conf";
   public static final String DEFAULT_JKS_KEYSTORE_FILE = "ssl.jks";
   static final String DEFAULT_BCFKS_KEYSTORE_FILE = "ssl.bcfks";
   public static final String DEFAULT_KEYSTORE_FILE = isFIPSModeEnabled ? "ssl.bcfks" : "ssl.jks";
   public static final String DEFAULT_PFX_STORE_FILE = "server.p12";
   public static final String DEFAULT_BCFKS_STORE_FILE = "server.bcfks";
   public static final String DEFAULT_STORE_FILE = isFIPSModeEnabled ? "server.bcfks" : "server.p12";
   public static final String DEFAULT_CERTIFICATE_DIR = com.manageengine.ads.fw.util.CommonUtil.getProductParamValue("CERTIFICATE_DIR", "certificates");
   static final String KEY_PASS = "KEY_PASS";
   static final String ALIAS = "ALIAS";
   static final String KEYSTORE_ENTRY_TABLE = "ADSKeystoreEntry";
   public static final String SERVER_HOME = System.getProperty("server.home");
   static final String DEFAULT_PRIVATE_KEY_ALGORITHM = "DES-EDE3-CBC";
   static final String DEFAULT_CERTIFICATE_PATH_ALGORITHM = "PKIX";
   public static final String PFX_STORE_TYPE = "PKCS12";
   public static final String BCFKS_STORE_TYPE = "BCFKS";
   public static final String DEFAULT_KEYSTORE_TYPE = isFIPSModeEnabled ? "BCFKS" : "PKCS12";
   static final String DEFAULT_KEY_PAIR_ALGORITHM = "RSA";
   public static final String DEFAULT_CIPHERS = "TLS_ECDHE_RSA_WITH_AES_128_CBC_SHA256,TLS_ECDHE_RSA_WITH_AES_128_CBC_SHA,TLS_ECDHE_RSA_WITH_AES_256_CBC_SHA384,TLS_ECDHE_RSA_WITH_AES_256_CBC_SHA,TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256,TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256,TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384,TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384";
   public static final String DEFAULT_FIPS_CIPHERS = "TLS_ECDHE_RSA_WITH_AES_128_CBC_SHA256,TLS_ECDHE_RSA_WITH_AES_128_CBC_SHA,TLS_ECDHE_RSA_WITH_AES_256_CBC_SHA,TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256,TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256,TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384,TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384";
   static final String DER_EXT = ".der";
   static final String CER_EXT = ".cer";
   static final String CRT_EXT = ".crt";
   static final String PFX_EXT = ".pfx";
   static final String P12_EXT = ".p12";
   static final String P7B_EXT = ".p7b";
   static final String PEM_EXT = ".pem";
   public static final String CSR_EXT = ".csr";
   static final String JKS_EXT = ".jks";
   static final String BCFKS_EXT = ".bcfks";
   static final String DEFAULT_STORE_FILE_EXT = isFIPSModeEnabled ? ".bcfks" : ".p12";
   public static final String SERVER_AUTHENTICATION_OID = "1.3.6.1.5.5.7.3.1";
   public static final String[] ALLOWED_CERTIFICATE_TYPES = isFIPSModeEnabled
      ? new String[]{"cer", "crt", "p7b", "pem", "der", "keystore"}
      : new String[]{"cer", "crt", "p7b", "pfx", "pem", "p12", "der", "jks", "keystore"};
   public static final int REQUIRED_PASSWORD_LENGTH = isFIPSModeEnabled ? 14 : 0;
   public static final String DEFAULT_PROTOCOLS = "TLSv1,TLSv1.1,TLSv1.2";
   public static final String DEFAULT_FIPS_PROTOCOLS = "TLSv1.2";

   private SSLConstants() {
   }
}
