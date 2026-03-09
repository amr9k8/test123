package com.manageengine.adssp.server.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;

public class UserAccountControlUtil {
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
   public static final int[] ACCOUNT_ENABLED_UAC_VALS = new int[]{512, 66048};
   public static final long[] ACCOUNT_NEVER_EXPIRES_VALS = new long[]{0L, Long.MAX_VALUE};

   public static String getAccountStatus(int val) {
      StringBuffer str = new StringBuffer();
      if ((val & 2) == 2) {
         if (str.length() > 0) {
            str.append(",");
         }

         str.append("adssp.admin.common.text.disabled");
      }

      if (str.length() == 0) {
         str.append("adssp.admin.common.text.enabled");
      }

      return str.toString();
   }

   public static String getSmartcardStatus(int val) {
      StringBuffer str = new StringBuffer();
      if ((val & 262144) != 262144) {
         str.append("adssp.admin.common.text.disabled");
      } else {
         str.append("adssp.admin.common.text.enabled");
      }

      return str.toString();
   }

   public static String delegationTrust(int val) {
      StringBuffer str = new StringBuffer();
      if ((val & 524288) == 524288) {
         str.append("adssp.common.text.yes");
      } else {
         str.append("adssp.common.text.no");
      }

      return str.toString();
   }

   public static Criteria getCriteriaForEnabledUsers(String usersTableName) {
      Criteria criteria = new Criteria(Column.getColumn(usersTableName, "USER_ACCOUNT_CONTROL"), ACCOUNT_ENABLED_UAC_VALS, 8);
      Column bitwiseANDFunc = Column.createFunction("AND_OPERATOR", new Object[]{Column.getColumn(usersTableName, "USER_ACCOUNT_CONTROL"), 2});
      bitwiseANDFunc.setType(-5);
      return criteria.or(new Criteria(bitwiseANDFunc, 2, 1));
   }

   public static Criteria getCriteriaForDisabledUsers(String usersTableName) {
      Column bitwiseANDFunc = Column.createFunction("AND_OPERATOR", new Object[]{Column.getColumn(usersTableName, "USER_ACCOUNT_CONTROL"), 2});
      bitwiseANDFunc.setType(-5);
      return new Criteria(bitwiseANDFunc, 2, 0);
   }

   public static Criteria getCriteriaForUnExpiredUsers(String usersTableName) {
      Long curTime = com.adventnet.sym.adsm.common.server.util.CommonUtil.getFileTimeFromSystemTime(System.currentTimeMillis());
      Criteria criteria = new Criteria(Column.getColumn(usersTableName, "ACCOUNT_EXPIRY_DATE"), ACCOUNT_NEVER_EXPIRES_VALS, 8);
      return criteria.or(new Criteria(Column.getColumn(usersTableName, "ACCOUNT_EXPIRY_DATE"), curTime, 4));
   }
}
