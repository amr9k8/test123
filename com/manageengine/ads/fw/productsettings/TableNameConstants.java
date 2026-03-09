package com.manageengine.ads.fw.productsettings;

public class TableNameConstants {
   public final class ADSCipherSuites {
      public static final String TABLE = "ADSCipherSuites";
      public static final String CIPHER_ID = "CIPHER_ID";
      public static final String CIPHER_NAME = "CIPHER_NAME";
      public static final String IS_FIPS_COMPLIANT = "IS_FIPS_COMPLIANT";
   }

   public final class ADSConnectionSecurity {
      public static final String TABLE = "ADSConnectionSecurity";
      public static final String CONNECTION_SECURITY_ID = "CONNECTION_SECURITY_ID";
      public static final String NAME = "NAME";
      public static final String IS_FIPS_COMPLIANT = "IS_FIPS_COMPLIANT";
   }

   public final class ADSConnectionSecurityVersionVsCipher {
      public static final String TABLE = "ADSConnectionSecurityVersionVsCipher";
      public static final String CIPHER_ID = "CIPHER_ID";
      public static final String VERSION_ID = "VERSION_ID";
   }

   public final class ADSConnectionSecurityVersions {
      public static final String TABLE = "ADSConnectionSecurityVersions";
      public static final String CONNECTION_SECURITY_ID = "CONNECTION_SECURITY_ID";
      public static final String VERSION_NAME = "VERSION_NAME";
      public static final String VERSION_ID = "VERSION_ID";
      public static final String PRIORITY = "PRIORITY";
      public static final String IS_FIPS_COMPLIANT = "IS_FIPS_COMPLIANT";
   }

   public final class ADSMailSettingsVsConnectionSecurityVersions {
      public static final String TABLE = "ADSMailSettingsVsConnectionSecurityVersions";
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final String MAIL_SETTINGS_ID = "MAIL_SETTINGS_ID";
      public static final String VERSION_ID = "VERSION_ID";
   }

   public final class ADSProductAccessURL {
      public static final String TABLE = "ADSProductAccessURL";
      public static final String PRODUCT_ID = "PRODUCT_ID";
      public static final String PROTOCOL = "PROTOCOL";
      public static final String SERVER_NAME = "SERVER_NAME";
      public static final String CONTEXT = "CONTEXT";
      public static final String PORT = "PORT";
   }

   public final class ADSSecurityResponseHeaders {
      public static final String TABLE = "ADSSecurityResponseHeaders";
      public static final String HEADER_NAME = "HEADER_NAME";
      public static final String HEADER_DISPLAY_NAME = "HEADER_DISPLAY_NAME";
      public static final String HEADER_FORMAT = "HEADER_FORMAT";
      public static final String IS_DEFAULT_HEADER = "IS_DEFAULT_HEADER";
      public static final String DEFAULT_VALUE = "DEFAULT_VALUE";
   }
}
