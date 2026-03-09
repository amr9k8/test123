package com.manageengine.idmf.fw.mfa.backupcode;

public class BackupVerificationCodeConstants {
   public static final String MFA_BACKUPCODE_EXPIRY_AGE_TIME_UNIT_MINS = "Minutes";
   public static final String MFA_BACKUPCODE_EXPIRY_AGE_TIME_UNIT_HOURS = "Hours";
   public static final String MFA_BACKUPCODE_EXPIRY_AGE_TIME_UNIT_DAYS = "Days";
   public static final String MFA_BVC_CHARS_I18N_KEY = "idm.mfa.backup.verification_code.allowed_chars";
   public static final String MFA_BVC_DEFAULT_CHARS = "abcdefghijklmnopqrstuvwxyz0123456789";
   public static final int MFA_BVC_MAX_CODES = 5;
   public static final int MFA_BVC_MAX_LENGTH = 12;
   public static final int MFA_BVC_DEFAULT_MIN_LENGTH = 8;
   public static final int MFA_BVC_DEFAULT_MAX_LENGTH = 32;
}
