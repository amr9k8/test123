package com.manageengine.adssp.server.domain;

public interface DomainConstants {
   String DOMAIN_LIST = "DOMAIN_LIST";
   String SELECTED_DOMAIN = "SELECTED_DOMAIN";
   String[] PWD_POLICY_ATTRIB_LIST = new String[]{
      "minPwdAge", "maxPwdAge", "minPwdlength", "pwdHistoryLength", "pwdProperties", "lockoutDuration", "lockoutThreshold"
   };
   String[] PWD_POLICY_COLUMN_NAMES = new String[]{
      "MIN_PWD_AGE", "MAX_PWD_AGE", "MIN_PWD_LENGTH", "PWD_HISTORY_LENGTH", "PWD_PROPS", "LOCK_OUT_DURATION", "LOCK_OUT_THRESHOLD"
   };
   String[] PSO_ATTRIB_LIST = new String[]{
      "msDS-MinimumPasswordAge",
      "msDS-MaximumPasswordAge",
      "msDS-MinimumPasswordLength",
      "msDS-PasswordHistoryLength",
      "msDS-PasswordComplexityEnabled",
      "msDS-LockoutDuration",
      "msDS-LockoutThreshold"
   };
   String[] PSO_COLUMN_NAMES = new String[]{
      "MIN_PWD_AGE", "MAX_PWD_AGE", "MIN_PWD_LENGTH", "PWD_HISTORY_LENGTH", "PWD_COMPLEXITY", "LOCK_OUT_DURATION", "LOCK_OUT_THRESHOLD"
   };
   String[] DEF_SECONDARY_ATTRIBUTES = new String[]{"mail", "mobile", "otherMobile"};
   String ROOT_DOMAIN_NAMING_CONTEXT = "ROOT_DOMAIN_NAMING_CONTEXT";
   String OU_DISTINGUISHED_NAME = "OU_DISTINGUISHED_NAME";
   String DOMAIN_CONFIG_TABLE_NAME = "ADSMDomainConfiguration";
   String IS_DEFAULT_DOMAIN = "IS_DEFAULT_DOMAIN";
   String DOMAIN_NAME = "DOMAIN_NAME";
   String DOMAIN_DNS_NAME = "DOMAIN_DNS_NAME";
   String ADSSP_DOMAIN = "ADSelfService Plus Authentication";
   String LOCAL_USER_DOMAIN = "localusers.domain";
   String LOCAL_USER_DOMAIN_DISPLAY_NAME_KEY = "adssp.common.text.adssp.local_user_authentication";
   String ADSS_DOMAIN_DISPLAY_NAME_KEY = "adssp.common.text.adssp_authentication";
   String DOMAIN_DISPLAY_NAME = "DOMAIN_DISPLAY_NAME";
   String DOMAIN_GENERAL_DETAILS_TABLE = "ADSMDomainGeneralDetails";
}
