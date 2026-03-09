package com.adventnet.sym.adsm.common.server.reports;

public class UserAccountControl {
   public static final int ADS_UF_SCRIPT = 1;
   public static final int ADS_UF_ACCOUNTDISABLE = 2;
   public static final int ADS_UF_HOMEDIR_REQUIRED = 8;
   public static final int ADS_UF_LOCKOUT = 16;
   public static final int ADS_UF_PASSWD_NOTREQD = 32;
   public static final int ADS_UF_PASSWD_CANT_CHANGE = 64;
   public static final int ADS_UF_ENCRYPTED_TEXT_PASSWORD_ALLOWED = 128;
   public static final int ADS_UF_TEMP_DUPLICATE_ACCOUNT = 256;
   public static final int ADS_UF_NORMAL_ACCOUNT = 512;
   public static final int ADS_UF_INTERDOMAIN_TRUST_ACCOUNT = 2048;
   public static final int ADS_UF_WORKSTATION_TRUST_ACCOUNT = 4096;
   public static final int ADS_UF_SERVER_TRUST_ACCOUNT = 8192;
   public static final int ADS_UF_DONT_EXPIRE_PASSWD = 65536;
   public static final int ADS_UF_MNS_LOGON_ACCOUNT = 131072;
   public static final int ADS_UF_SMARTCARD_REQUIRED = 262144;
   public static final int ADS_UF_TRUSTED_FOR_DELEGATION = 524288;
   public static final int ADS_UF_NOT_DELEGATED = 1048576;
   public static final int ADS_UF_USE_DES_KEY_ONLY = 2097152;
   public static final int ADS_UF_DONT_REQUIRE_PREAUTH = 4194304;
   public static final int ADS_UF_PASSWORD_EXPIRED = 8388608;
   public static final int ADS_UF_TRUSTED_TO_AUTHENTICATE_FOR_DELEGATION = 16777216;

   public static String getString(String s) {
      return s;
   }

   public static String getPasswordStatus(int val) {
      StringBuffer str = new StringBuffer();
      if ((val & 64) == 64) {
         str.append(getString("report.user.password_status.can_not_change_password"));
      }

      if ((val & 8388608) == 8388608) {
         if (str.length() > 0) {
            str.append(",");
         }

         str.append(getString("report.user.password_status.expired"));
      }

      if ((val & 65536) == 65536) {
         if (str.length() > 0) {
            str.append(",");
         }

         str.append(getString("report.user.password_status.never_expires"));
      }

      if (str.length() == 0) {
         str.append(getString("report.user.password_status.active"));
      }

      return str.toString();
   }

   public static String getAccountStatus(int val) {
      StringBuffer str = new StringBuffer();
      if ((val & 2) == 2) {
         if (str.length() > 0) {
            str.append(",");
         }

         str.append(getString("adssp.admin.common.text.disabled"));
      }

      if (str.length() == 0) {
         str.append(getString("adssp.admin.common.text.enabled"));
      }

      return str.toString();
   }

   public static String getSmartcardStatus(int val) {
      StringBuffer str = new StringBuffer();
      if ((val & 262144) != 262144) {
         str.append(getString("adssp.admin.common.text.disabled"));
      } else {
         str.append(getString("adssp.admin.common.text.enabled"));
      }

      return str.toString();
   }

   public static String delegationTrust(int val) {
      StringBuffer str = new StringBuffer();
      if ((val & 524288) == 524288) {
         str.append(getString("adssp.common.text.yes"));
      } else {
         str.append(getString("adssp.common.text.no"));
      }

      return str.toString();
   }
}
