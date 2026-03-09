package com.manageengine.idmf.fw.util;

public class TableNameConstants {
   public static final class AAAUSER {
      public static final String USER_ID = "USER_ID";
      public static final String TABLE = "AaaUser";
      public static final String USER_NAME = "USER_NAME";
      public static final String FIRST_NAME = "FIRST_NAME";
      public static final String LAST_NAME = "LAST_NAME";
      public static final String FULL_NAME = "FULL_NAME";
      public static final String MOBILE = "MOBILE";
      public static final String DISPLAY_NAME = "DISPLAY_NAME";
      public static final String COUNTRY = "COUNTRY";
      public static final String EMAIL = "EMAIL";
      public static final String CREATED_TIME = "CREATED_TIME";
      public static final String STATUS = "STATUS";
      public static final String LOGIN_NAME = "LOGIN_NAME";
      public static final String DEPARTMENT = "DEPARTMENT";
      public static final String ADDRESS = "ADDRESS";
      public static final String EMPLOYEE_ID = "EMPLOYEE_ID";
      public static final String TITLE = "TITLE";
      public static final String IS_DELETED = "IS_DELETED";
      public static final String LAST_UPDATED_TIME = "LAST_UPDATED_TIME";
      public static final String IS_USER_LICENSED = "IS_USER_LICENSED";
      public static final String ROLE = "ROLE";
      public static final String CREATED_BY = "CREATED_BY";
      public static final String PRIMARY_APP_CONFIG_ID = "PRIMARY_APP_CONFIG_ID";

      private AAAUSER() {
      }
   }

   public static class ADSAPPLICATIONATTRIBUTES {
      public static final String TABLE = "AdsApplicationAttributes";
      public static final String APP_INSTANCE_ID = "APP_INSTANCE_ID";
      public static final String ATTRIBUTE_ID = "ATTRIBUTE_ID";
      public static final String PARENT_ATTRIBUTE_ID = "PARENT_ATTRIBUTE_ID";
   }

   public static class ADSBUILTINATTRIBUTES {
      public static final String TABLE = "ADSBuiltInAttributes";
      public static final String APPLICATION_ATTRIBUTE_ID = "APPLICATION_ATTRIBUTE_ID";
      public static final String APP_ID = "APP_ID";
      public static final String ATTRIBUTE_NAME = "ATTRIBUTE_NAME";
      public static final String OBJECT_TYPE_ID = "OBJECT_TYPE_ID";
      public static final String DATA_TYPE = "DATATYPE";
      public static final String ATTRIBUTE_TABLE_NAME = "ATTRIBUTE_TABLE_NAME";
      public static final String ATTRIBUTE_COLUMN_NAME = "ATTRIBUTE_COLUMN_NAME";
      public static final String DISPLAY_NAME = "DISPLAY_NAME";
   }

   public static class FWACTIONS {
      public static final String TABLE = "FwActions";
      public static final String ACTION_ID = "ACTION_ID";
      public static final String ACTION_NAME = "ACTION_NAME";
   }

   public static class FWAPIMODEL {
      public static final String API_MODEL_ID = "API_MODEL_ID";
      public static final String API_MODEL_NAME = "API_MODEL_NAME";
      public static final String API_MODEL_HANDLER_CLASS = "API_MODEL_HANDLER_CLASS";
   }

   public static final class FWAPPCONFIGDETAILS {
      public static final String TABLE = "FwAppConfigDetails";
      public static final String APP_INSTANCE_ID = "APP_INSTANCE_ID";
      public static final String APP_INSTANCE_NAME = "APP_INSTANCE_NAME";
      public static final String DISPLAY_NAME = "DISPLAY_NAME";
      public static final String APP_ID = "APP_ID";
      public static final String SP_BIG_ICON = "SP_BIG_ICON";
      public static final String SP_SMALL_ICON = "SP_SMALL_ICON";
      public static final String IS_ENABLED = "IS_ENABLED";
      public static final String CREATED_TIME = "CREATED_TIME";
      public static final String CREATED_BY = "CREATED_BY";
      public static final String MODIFIED_TIME = "MODIFIED_TIME";
      public static final String MODULES = "MODULES";
      public static final String MODIFIED_BY = "MODIFIED_BY";
      public static final String PRIORITY = "PRIORITY";

      private FWAPPCONFIGDETAILS() {
      }
   }

   public static class FWAPPGROUPMEMBERDETAILS {
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final String FRONTLINK_OBJECT_ID = "FRONTLINK_OBJECT_ID";
      public static final String BACKLINK_OBJECT_ID = "BACKLINK_OBJECT_ID";
      public static final String IS_PRIMARY_GROUP = "IS_PRIMARY_GROUP";
   }

   public static class FWAPPGROUPS {
      public static final String GROUP_ID = "GROUP_ID";
      public static final String APP_INSTANCE_ID = "APP_INSTANCE_ID";
      public static final String GROUP_GUID = "GROUP_GUID";
      public static final String SAM_ACCOUNT_NAME = "SAM_ACCOUNT_NAME";
      public static final String GROUP_NAME = "GROUP_NAME";
      public static final String CREATED_TIME = "CREATED_TIME";
      public static final String CREATED_BY = "CREATED_BY";
      public static final String IS_DELETED = "IS_DELETED";
   }

   public static class FWAPPINSTANCEO365ACCMAPPING {
      public static final String MAPPING_ID = "MAPPING_ID";
      public static final String APP_INSTANCE_ID = "APP_INSTANCE_ID";
      public static final String O365_ACCOUNT_ID = "O365_ACCOUNT_ID";
   }

   public static class FWAPPLICATIONCATEGORY {
      public static final String TABLE = "FwApplicationsCategory";
   }

   public static class FWAPPLICATIONOBJECTTYPE {
      public static final String OBJECT_TYPE_ID = "OBJECT_TYPE_ID";
      public static final String OBJECT_TYPE_NAME = "OBJECT_TYPE_NAME";
      public static final String DISPLAY_NAME = "DISPLAY_NAME";
   }

   public static class FWAPPLICATIONOBJECTTYPEMAPPINGS {
      public static final String MAPPING_ID = "MAPPING_ID";
      public static final String APP_ID = "APP_ID";
      public static final String OBJECT_TYPE_ID = "OBJECT_TYPE_ID";
   }

   public final class FWAPPLICATIONPROPS {
      public static final String TABLE = "FwApplicationProps";
      public static final String APP_ID = "APP_ID";
      public static final int APP_ID_IDX = 1;
      public static final String SUPPORTED_MODULES_BIT = "SUPPORTED_MODULES_BIT";
      public static final int SUPPORTED_MODULES_BIT_IDX = 2;
      public static final String EXCLUDE_DOMAIN_NAME_BY_DEF = "EXCLUDE_DOMAIN_NAME_BY_DEF";
      public static final int EXCLUDE_DOMAIN_NAME_BY_DEF_IDX = 3;
      public static final String IS_CUSTOM_APP = "IS_CUSTOM_APP";
      public static final int IS_CUSTOM_APP_IDX = 4;
      public static final String DEF_APP_ATTRIB_LIST = "DEF_APP_ATTRIB_LIST";
      public static final int DEF_APP_ATTRIB_LIST_IDX = 5;
      public static final String FORM_FIELDS = "FORM_FIELDS";
      public static final int FORM_FIELDS_IDX = 6;

      private FWAPPLICATIONPROPS() {
      }
   }

   public final class FWAPPLICATIONS {
      public static final String TABLE = "FwApplications";
      public static final String APP_ID = "APP_ID";
      public static final String DISPLAY_NAME = "DISPLAY_NAME";
      public static final String APP_TYPE = "APP_TYPE";
      public static final String APP_NAME = "APP_NAME";
      public static final String DESCRIPTION = "DESCRIPTION";
      public static final String IMPL_CLASS = "IMPL_CLASS";
      public static final String CATEGORY_ID = "CATEGORY_ID";
      public static final String ATTRIBUTE_HANDLER_CLASS = "ATTRIBUTE_HANDLER_CLASS";
      public static final String SYNC_CLASS = "SYNC_CLASS";
      public static final String TAG_NAME = "TAG_NAME";
      public static final String IS_VISIBLE = "IS_VISIBLE";
      public static final String LOGO_CLASS = "LOGO_CLASS";
      public static final String MODIFICATION_PATH = "MODIFICATION_PATH";
      public static final String PRIORITY = "PRIORITY";
      public static final String CREATION_PATH = "CREATION_PATH";

      private FWAPPLICATIONS() {
      }
   }

   public final class FWAPPOAUTHCONFIGDETAILS {
      public static final String TABLE = "FwAppOAuthConfigDetails";
      public static final String APP_INSTANCE_ID = "APP_INSTANCE_ID";
      public static final int APP_CONFIG_ID_IDX = 1;
      public static final String OAUTH_CONFIG_IDENTIFIER = "OAUTH_CONFIG_IDENTIFIER";
      public static final int OAUTH_CONFIG_IDENTIFIER_IDX = 2;
      public static final String CLIENT_ID = "CLIENT_ID";
      public static final int CLIENT_ID_IDX = 3;
      public static final String CLIENT_SECRET = "CLIENT_SECRET";
      public static final int CLIENT_SECRET_IDX = 4;
      public static final String IDP_INITIATE_URL = "IDP_INITIATE_URL";
      public static final int IDP_INITIATE_URL_IDX = 5;
      public static final String IS_IDP_INITIATED_FLOW = "IS_IDP_INITIATED_FLOW";
      public static final int IS_IDP_INITIATED_FLOW_IDX = 6;
      public static final String ALGORITHM = "ALGORITHM";
      public static final int ALGORITHM_IDX = 7;
      public static final String ACCESS_TOKEN_LIFE_TIME = "ACCESS_TOKEN_LIFE_TIME";
      public static final int ACCESS_TOKEN_LIFE_TIME_IDX = 8;
      public static final String JWKS_URL = "JWKS_URL";
      public static final int JWKS_URL_IDX = 9;
      public static final String CLIENT_AUTHENTICATION_METHOD = "CLIENT_AUTHENTICATION_METHOD";
      public static final int CLIENT_AUTHENTICATION_METHOD_IDX = 10;
      public static final String IS_REFRESH_TOKEN_ENABLED = "IS_REFRESH_TOKEN_ENABLED";
      public static final int IS_REFRESH_TOKEN_ENABLED_IDX = 11;
      public static final String IMPLICIT_CONFIG_BITS = "IMPLICIT_CONFIG_BITS";
      public static final int IMPLICIT_CONFIG_BITS_IDX = 12;
      public static final String SCOPE = "SCOPE";
      public static final int SCOPE_IDX = 13;

      private FWAPPOAUTHCONFIGDETAILS() {
      }
   }

   public static class FWAPPOBJECTTYPE {
      public static final String TABLE = "FwAppObjectType";
      public static final String OBJECT_TYPE_ID = "OBJECT_TYPE_ID";
      public static final String OBJECT_TYPE_NAME = "OBJECT_TYPE_NAME";
      public static final String DISPLAY_NAME = "DISPLAY_NAME";
   }

   public static class FWAPPOBJECTTYPEACTIONMAPPINGS {
      public static final String MAPPING_ID = "MAPPING_ID";
      public static final String APP_OBJ_TYPE_MAPPING_ID = "APP_OBJ_TYPE_MAPPING_ID";
      public static final String ACTION_ID = "ACTION_ID";
      public static final String API_MODEL_ID = "API_MODEL_ID";
   }

   public final class FWAPPSAMLCONFIGDETAILS {
      public static final String TABLE = "FwAppSAMLConfigDetails";
      public static final String APP_INSTANCE_ID = "APP_INSTANCE_ID";
      public static final int APP_CONFIG_ID_IDX = 1;
      public static final String SAML_URL = "SAML_URL";
      public static final int SAML_URL_IDX = 2;
      public static final String LOGOUT_URL = "LOGOUT_URL";
      public static final int LOGOUT_URL_IDX = 3;
      public static final String ACS_URL = "ACS_URL";
      public static final int ACS_URL_IDX = 4;
      public static final String ENTITY_ID = "ENTITY_ID";
      public static final int ENTITY_ID_IDX = 5;
      public static final String RELAY_STATE = "RELAY_STATE";
      public static final int RELAY_STATE_IDX = 6;
      public static final String SHA_METHOD = "SHA_METHOD";
      public static final int SHA_METHOD_IDX = 7;
      public static final String SIGNED_SAML_RESPONSE = "SIGNED_SAML_RESPONSE";
      public static final int SIGNED_SAML_RESPONSE_IDX = 8;
      public static final String IS_IDP_INITIATED_FLOW = "IS_IDP_INITIATED_FLOW";
      public static final int IS_IDP_INITIATED_FLOW_IDX = 9;
      public static final String CONFIG_IDENTIFIER = "CONFIG_IDENTIFIER";
      public static final int CONFIG_IDENTIFIER_IDX = 10;
      public static final String SAML_PRIVATE_KEY = "SAML_PRIVATE_KEY";
      public static final int SAML_PRIVATE_KEY_IDX = 11;
      public static final String SAML_PRIVATE_KEY_256 = "SAML_PRIVATE_KEY_256";
      public static final int SAML_PRIVATE_KEY_256_IDX = 12;
      public static final String SAML_PUBLIC_KEY = "SAML_PUBLIC_KEY";
      public static final int SAML_PUBLIC_KEY_IDX = 13;
      public static final String SAML_PUBLIC_KEY_256 = "SAML_PUBLIC_KEY_256";
      public static final int SAML_PUBLIC_KEY_256_IDX = 14;
      public static final String SAML_RSA_CERTIFICATE = "SAML_RSA_CERTIFICATE";
      public static final int SAML_RSA_CERTIFICATE_IDX = 15;
      public static final String SAML_RSA_CERTIFICATE_256 = "SAML_RSA_CERTIFICATE_256";
      public static final int SAML_RSA_CERTIFICATE_256_IDX = 16;
      public static final String SAML_SHA_FINGERPRINT = "SAML_SHA_FINGERPRINT";
      public static final int SAML_SHA_FINGERPRINT_IDX = 17;
      public static final String SAML_SHA_FINGERPRINT_256 = "SAML_SHA_FINGERPRINT_256";
      public static final int SAML_SHA_FINGERPRINT_256_IDX = 18;
      public static final String CN_METHOD = "CN_METHOD";
      public static final int CN_METHOD_IDX = 19;

      private FWAPPSAMLCONFIGDETAILS() {
      }
   }

   public static class FWAUTHCREDENTIALS {
      public static final String AUTH_CRENDITIAL_ID = "AUTH_CRENDITIAL_ID";
      public static final String AUTH_TYPE_ID = "AUTH_TYPE_ID";
   }

   public static class FWAUTHCREDENTIALTYPES {
      public static final String AUTH_TYPE_ID = "AUTH_TYPE_ID";
      public static final String AUTH_TYPE_NAME = "AUTH_TYPE_NAME";
      public static final String CONFIG_TABLE_NAME = "CONFIG_TABLE_NAME";
      public static final String HANDLER_CLASS = "HANDLER_CLASS";
   }

   public static class FWCREDENTIALS {
      public static final String CREDENTIAL_ID = "CREDENTIAL_ID";
      public static final String USER_NAME = "USER_NAME";
      public static final String DOMAIN_NAME = "DOMAIN_NAME";
   }

   public static final class FWDISCOVEREDAADUSERDETAILS {
      public static final String TABLE = "FwDiscoveredAADUserDetails";
      public static final String USER_ID = "USER_ID";
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final String APP_INSTANCE_ID = "APP_INSTANCE_ID";
      public static final String OBJECT_ID = "OBJECT_ID";
      public static final int OBJECT_ID_IDX = 4;
      public static final String IDENTITY = "IDENTITY";
      public static final int IDENTITY_IDX = 5;
      public static final String FIRST_NAME = "FIRST_NAME";
      public static final int FIRST_NAME_IDX = 6;
      public static final String LAST_NAME = "LAST_NAME";
      public static final int LAST_NAME_IDX = 7;
      public static final String USER_PRINCIPAL_NAME = "USER_PRINCIPAL_NAME";
      public static final int USER_PRINCIPAL_NAME_IDX = 8;
      public static final String DISPLAY_NAME = "DISPLAY_NAME";
      public static final int DISPLAY_NAME_IDX = 9;
      public static final String USAGE_LOCATION = "USAGE_LOCATION";
      public static final int USAGE_LOCATION_IDX = 10;
      public static final String BLOCK_CREDENTIAL = "BLOCK_CREDENTIAL";
      public static final int BLOCK_CREDENTIAL_IDX = 11;
      public static final String ACCOUNT_ENABLED = "ACCOUNT_ENABLED";
      public static final int ACCOUNT_ENABLED_IDX = 12;
      public static final String OFFICE = "OFFICE";
      public static final int OFFICE_IDX = 13;
      public static final String PHONE_NUMBER = "PHONE_NUMBER";
      public static final int PHONE_NUMBER_IDX = 14;
      public static final String TITLE = "TITLE";
      public static final int TITLE_IDX = 15;
      public static final String STATE = "STATE";
      public static final int STATE_IDX = 16;
      public static final String MOBILE_PHONE = "MOBILE_PHONE";
      public static final int MOBILE_PHONE_IDX = 17;
      public static final String STREET_ADDRESS = "STREET_ADDRESS";
      public static final int STREET_ADDRESS_IDX = 18;
      public static final String CITY = "CITY";
      public static final int CITY_IDX = 19;
      public static final String COUNTRY = "COUNTRY";
      public static final int COUNTRY_IDX = 20;
      public static final String DEPARTMENT = "DEPARTMENT";
      public static final int DEPARTMENT_IDX = 21;
      public static final String LAST_PWD_CHANGE_TIME = "LAST_PWD_CHANGE_TIME";
      public static final int LAST_PWD_CHANGE_TIME_IDX = 22;
      public static final String PASSWORD_EXPIRY_DATE = "PASSWORD_EXPIRY_DATE";
      public static final int PASSWORD_EXPIRY_DATE_IDX = 23;
      public static final String DAYS_SINCE_PASSWORD_CHANGE = "DAYS_SINCE_PASSWORD_CHANGE";
      public static final int DAYS_SINCE_PASSWORD_CHANGE_IDX = 24;
      public static final String PWD_NEVER_EXPIRES = "PWD_NEVER_EXPIRES";
      public static final int PWD_NEVER_EXPIRES_IDX = 25;
      public static final String STRONG_PASSWORD_REQUIRED = "STRONG_PASSWORD_REQUIRED";
      public static final int STRONG_PASSWORD_REQUIRED_IDX = 26;
      public static final String LAST_DIR_SYNC_TIME = "LAST_DIR_SYNC_TIME";
      public static final int LAST_DIR_SYNC_TIME_IDX = 27;
      public static final String DAYS_SINCE_LAST_DIR_SYNC = "DAYS_SINCE_LAST_DIR_SYNC";
      public static final int DAYS_SINCE_LAST_DIR_SYNC_IDX = 28;
      public static final String POSTAL_CODE = "POSTAL_CODE";
      public static final int POSTAL_CODE_IDX = 29;
      public static final String ALTERNATE_MOBILE_PHONE = "ALTERNATE_MOBILE_PHONE";
      public static final int ALTERNATE_MOBILE_PHONE_IDX = 30;
      public static final String ALTERNATE_EMAIL_ADDRESS = "ALTERNATE_EMAIL_ADDRESS";
      public static final int ALTERNATE_EMAIL_ADDRESS_IDX = 31;
      public static final String FAX = "FAX";
      public static final int FAX_IDX = 32;
      public static final String IMMUTABLE_ID = "IMMUTABLE_ID";
      public static final int IMMUTABLE_ID_IDX = 33;
      public static final String IS_LICENSED = "IS_LICENSED";
      public static final int IS_LICENSED_IDX = 34;
      public static final String IS_BLACKBERRY_USER = "IS_BLACKBERRY_USER";
      public static final int IS_BLACKBERRY_USER_IDX = 35;
      public static final String IS_DELETED = "IS_DELETED";
      public static final int IS_DELETED_IDX = 36;
      public static final String MANAGED = "MANAGED";
      public static final int MANAGED_IDX = 37;
      public static final String DAYS_TO_EXPIRE = "DAYS_TO_EXPIRE";
      public static final int DAYS_TO_EXPIRE_IDX = 38;
      public static final String WHEN_CREATED = "WHEN_CREATED";
      public static final int WHEN_CREATED_IDX = 39;
      public static final String WHEN_MODIFIED = "WHEN_MODIFIED";
      public static final int WHEN_MODIFIED_IDX = 40;
      public static final String SOFT_DELETION_TIMESTAMP = "SOFT_DELETION_TIMESTAMP";
      public static final int SOFT_DELETION_TIMESTAMP_IDX = 41;
      public static final String DAYS_SINCE_CREATED = "DAYS_SINCE_CREATED";
      public static final int DAYS_SINCE_CREATED_IDX = 42;
      public static final String DAYS_SINCE_MODIFIED = "DAYS_SINCE_MODIFIED";
      public static final int DAYS_SINCE_MODIFIED_IDX = 43;
      public static final String DAYS_SINCE_DELETED = "DAYS_SINCE_DELETED";
      public static final int DAYS_SINCE_DELETED_IDX = 44;
      public static final String MANAGER = "MANAGER";
      public static final int MANAGER_IDX = 45;
      public static final String LICENSE_DETAILS = "LICENSE_DETAILS";
      public static final int LICENSE_DETAILS_IDX = 46;
      public static final String ACCOUNT_DISABLED = "ACCOUNT_DISABLED";
      public static final int ACCOUNT_DISABLED_IDX = 47;
      public static final String GROUP_COUNT = "GROUP_COUNT";
      public static final int GROUP_COUNT_IDX = 48;
      public static final String O365_DOMAIN_ID = "O365_DOMAIN_ID";
      public static final int O365_DOMAIN_ID_IDX = 49;
      public static final String O365_ACCOUNT_ID = "O365_ACCOUNT_ID";
      public static final int O365_ACCOUNT_ID_IDX = 50;
      public static final String RECIPIENT_TYPE_DETAILS = "RECIPIENT_TYPE_DETAILS";
      public static final int RECIPIENT_TYPE_DETAILS_IDX = 51;
      public static final String GUID = "GUID";
      public static final int GUID_IDX = 52;
      public static final String COMPANY = "COMPANY";
      public static final int COMPANY_IDX = 53;
      public static final String HOME_PHONE = "HOME_PHONE";
      public static final int HOME_PHONE_IDX = 54;
      public static final String INITIALS = "INITIALS";
      public static final int INITIALS_IDX = 55;
      public static final String IS_SOFT_DELETED_BY_REMOVE = "IS_SOFT_DELETED_BY_REMOVE";
      public static final int IS_SOFT_DELETED_BY_REMOVE_IDX = 56;
      public static final String OTHER_HOME_PHONE = "OTHER_HOME_PHONE";
      public static final int OTHER_HOME_PHONE_IDX = 57;
      public static final String OTHER_TELE_PHONE = "OTHER_TELE_PHONE";
      public static final int OTHER_TELE_PHONE_IDX = 58;
      public static final String SKU_ASSIGNED = "SKU_ASSIGNED";
      public static final int SKU_ASSIGNED_IDX = 59;
      public static final String WHEN_SOFT_DELETED = "WHEN_SOFT_DELETED";
      public static final int WHEN_SOFT_DELETED_IDX = 60;
      public static final String DIRECT_REPORTS = "DIRECT_REPORTS";
      public static final int DIRECT_REPORTS_IDX = 61;
      public static final String IS_SOFT_DELETED_BY_DISABLE = "IS_SOFT_DELETED_BY_DISABLE";
      public static final int IS_SOFT_DELETED_BY_DISABLE_IDX = 62;
      public static final String PREVIOUS_RECIPIENT_TYPE_DETAIL = "PREVIOUS_RECIPIENT_TYPE_DETAIL";
      public static final int PREVIOUS_RECIPIENT_TYPE_DETAIL_IDX = 63;
      public static final String USER_ACCOUNT_CONTROL = "USER_ACCOUNT_CONTROL";
      public static final int USER_ACCOUNT_CONTROL_IDX = 64;
      public static final String RECIPIENT_TYPE = "RECIPIENT_TYPE";
      public static final int RECIPIENT_TYPE_IDX = 65;
      public static final String EXCH_RECIPIENT_DETAILS = "EXCH_RECIPIENT_DETAILS";
      public static final int EXCH_RECIPIENT_DETAILS_IDX = 66;
      public static final String SIGNIN_NAME = "SIGNIN_NAME";
      public static final int SIGNIN_NAME_IDX = 67;
      public static final String LICENSE_SERVICE_DETAILS = "LICENSE_SERVICE_DETAILS";
      public static final int LICENSE_SERVICE_DETAILS_IDX = 68;
      public static final String CREATED_OBJECTS = "CREATED_OBJECTS";
      public static final int CREATED_OBJECTS_IDX = 69;
      public static final String PROXY_ADDRESSES = "PROXY_ADDRESSES";
      public static final int PROXY_ADDRESSES_IDX = 70;
      public static final String ERRORS = "ERRORS";
      public static final int ERRORS_IDX = 71;
      public static final String O365_USER_TYPE = "O365_USER_TYPE";
      public static final int O365_USER_TYPE_IDX = 72;
      public static final String DIR_SYNC_PROVISIONING_ERRORS = "DIR_SYNC_PROVISIONING_ERRORS";
      public static final int DIR_SYNC_PROVISIONING_ERRORS_IDX = 73;
      public static final String UPN_PREFIX = "UPN_PREFIX";
      public static final int UPN_PREFIX_IDX = 74;

      private FWDISCOVEREDAADUSERDETAILS() {
      }
   }

   public static class FWDISCOVEREDADGROUPDETAILS {
      public static final String GROUP_ID = "GROUP_ID";
      public static final String APP_INSTANCE_ID = "APP_INSTANCE_ID";
      public static final String OBJECT_GUID = "OBJECT_GUID";
      public static final String SAM_ACCOUNT_NAME = "SAM_ACCOUNT_NAME";
      public static final String GROUP_NAME = "GROUP_NAME";
      public static final String DISTINGUISHED_NAME = "DISTINGUISHED_NAME";
      public static final String OU_DN_NAME = "OU_DN_NAME";
      public static final String DESCRIPTION = "DESCRIPTION";
      public static final String EMAIL_ADDRESS = "EMAIL_ADDRESS";
      public static final String GROUP_TYPE = "GROUP_TYPE";
      public static final String GROUP_SCOPE = "GROUP_SCOPE";
      public static final String SID_STRING = "SID_STRING";
      public static final String MANAGER = "MANAGER";
      public static final String MANAGED_BY_DN = "MANAGED_BY_DN";
      public static final String OU_NAME = "OU_NAME";
      public static final String DOMAIN_NAME = "DOMAIN_NAME";
      public static final String OFFICE = "OFFICE";
      public static final String PAGER = "PAGER";
      public static final String FAX = "FAX";
   }

   public static class FWDISCOVEREDADUSERDETAILS {
      public static final String TABLE = "APFDiscADUserDetails";
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final String USER_ID = "USER_ID";
      public static final String APP_INSTANCE_ID = "APP_INSTANCE_ID";
      public static final String OBJECT_GUID = "OBJECT_GUID";
      public static final String COMMON_NAME = "COMMON_NAME";
      public static final String INITIAL = "INITIAL";
      public static final String DISTINGUISHED_NAME = "DISTINGUISHED_NAME";
      public static final String OU_DN_NAME = "OU_DN_NAME";
      public static final String DOMAIN_NAME = "DOMAIN_NAME";
      public static final String TRUSTED_FOREST_OR_DOMAIN_NAME = "TRUSTED_FOREST_OR_DOMAIN_NAME";
      public static final String LINKED_MASTER_ACCOUNT = "LINKED_MASTER_ACCOUNT";
      public static final String DOMAIN_CONTROLLER_NAME = "DOMAIN_CONTROLLER_NAME";
      public static final String OU_NAME = "OU_NAME";
      public static final String DISPLAY_NAME = "DISPLAY_NAME";
      public static final String DESCRIPTION = "DESCRIPTION";
      public static final String PROFILE_PATH = "PROFILE_PATH";
      public static final String HOME_DIRECTORY = "HOME_DIRECTORY";
      public static final String SCRIPT_PATH = "SCRIPT_PATH";
      public static final String SID_STRING = "SID_STRING";
      public static final String LOGON_NAME = "LOGON_NAME";
      public static final String PRIMARY_GROUP_ID = "PRIMARY_GROUP_ID";
      public static final String PASSWORD = "PASSWORD";
      public static final String PARENT = "PARENT";
      public static final String NOTES = "NOTES";
      public static final String CITY = "CITY";
      public static final String STATE_PROVINCE = "STATE_PROVINCE";
      public static final String COUNTRY_TWO_DIGIT_CODE = "COUNTRY_TWO_DIGIT_CODE";
      public static final String COMPANY = "COMPANY";
      public static final String ZIP_POSTAL_CODE = "ZIP_POSTAL_CODE";
      public static final String P_O_BOX = "P_O_BOX";
      public static final String MANAGER = "MANAGER";
      public static final String MANAGER_BY_DN = "MANAGER_BY_DN";
      public static final String IP_PHONE = "IP_PHONE";
      public static final String OFFICE = "OFFICE";
      public static final String PAGER = "PAGER";
      public static final String FAX = "FAX";
      public static final String HOME_PHONE = "HOME_PHONE";
      public static final String LAST_LOGON_TIME = "LAST_LOGON_TIME";
      public static final String LAST_LOGIN_TIMESTAMP = "LAST_LOGIN_TIMESTAMP";
      public static final String DAYS_SINCE_LAST_LOGON = "DAYS_SINCE_LAST_LOGON";
      public static final String LAST_LOGOFF_TIME = "LAST_LOGOFF_TIME";
      public static final String OBJECT_CLASS = "OBJECT_CLASS";
      public static final String LCS_ENABLED = "LCS_ENABLED";
      public static final String LCS_SPI_URI = "LCS_SPI_URI";
      public static final String MAIL_ALIAS = "MAIL_ALIAS";
      public static final String MAIL_BOX_STORE = "MAIL_BOX_STORE";
      public static final String EMPLOYEE_ID = "EMPLOYEE_ID";
      public static final String EMPLOYEE_NUMBER = "EMPLOYEE_NUMBER";
      public static final String WHEN_CHANGED = "WHEN_CHANGED";
      public static final String PSO_APPLIED = "PSO_APPLIED";
      public static final String PSO_RESULTANT = "PSO_RESULTANT";
      public static final String IS_DELETED = "IS_DELETED";
      public static final String PHOTO_FILE = "PHOTO_FILE";
      public static final String HOME_DRIVE = "HOME_DRIVE";
      public static final String JPEG_PHOTO = "JPEG_PHOTO";
      public static final String PHOTO_ATTR = "PHOTO_ATTR";
      public static final String THUMBNAIL_LOGO = "THUMBNAIL_LOGO";
   }

   public static final class FWDISCOVEREDGSUITEUSERDETAILS {
      public static final String TABLE = "FwDiscoveredGSuiteUserDetails";
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final int UNIQUE_ID_IDX = 1;
      public static final String APP_INSTANCE_ID = "APP_INSTANCE_ID";
      public static final int DIRECTORY_ID_IDX = 3;
      public static final String KIND = "KIND";
      public static final int KIND_IDX = 4;
      public static final String USER_ID = "USER_ID";
      public static final int USER_ID_IDX = 5;
      public static final String ETAG = "ETAG";
      public static final int ETAG_IDX = 6;
      public static final String PRIMARY_EMAIL = "PRIMARY_EMAIL";
      public static final int PRIMARY_EMAIL_IDX = 7;
      public static final String GIVEN_NAME = "GIVEN_NAME";
      public static final int GIVEN_NAME_IDX = 8;
      public static final String FAMILY_NAME = "FAMILY_NAME";
      public static final int FAMILY_NAME_IDX = 9;
      public static final String FULL_NAME = "FULL_NAME";
      public static final int FULL_NAME_IDX = 10;
      public static final String IS_ADMIN = "IS_ADMIN";
      public static final int IS_ADMIN_IDX = 11;
      public static final String IS_DELEGATED_ADMIN = "IS_DELEGATED_ADMIN";
      public static final int IS_DELEGATED_ADMIN_IDX = 12;
      public static final String LAST_LOGIN_TIME = "LAST_LOGIN_TIME";
      public static final int LAST_LOGIN_TIME_IDX = 13;
      public static final String CREATION_TIME = "CREATION_TIME";
      public static final int CREATION_TIME_IDX = 14;
      public static final String DELETION_TIME = "DELETION_TIME";
      public static final int DELETION_TIME_IDX = 15;
      public static final String AGREED_TO_TOS = "AGREED_TO_TOS";
      public static final int AGREED_TO_TOS_IDX = 16;
      public static final String HASH_FUNCTION = "HASH_FUNCTION";
      public static final int HASH_FUNCTION_IDX = 17;
      public static final String SUSPENDED = "SUSPENDED";
      public static final int SUSPENDED_IDX = 18;
      public static final String SUSPENSION_REASON = "SUSPENSION_REASON";
      public static final int SUSPENSION_REASON_IDX = 19;
      public static final String ARCHIVED = "ARCHIVED";
      public static final int ARCHIVED_IDX = 20;
      public static final String CHANGE_PASSWORD_AT_NEXT_LOGIN = "CHANGE_PASSWORD_AT_NEXT_LOGIN";
      public static final int CHANGE_PASSWORD_AT_NEXT_LOGIN_IDX = 21;
      public static final String IP_WHITELISTED = "IP_WHITELISTED";
      public static final int IP_WHITELISTED_IDX = 22;
      public static final String GENDER_TYPE = "GENDER_TYPE";
      public static final int GENDER_TYPE_IDX = 23;
      public static final String CUSTOM_GENDER = "CUSTOM_GENDER";
      public static final int CUSTOM_GENDER_IDX = 24;
      public static final String ADDRESS_ME_AS = "ADDRESS_ME_AS";
      public static final int ADDRESS_ME_AS_IDX = 25;
      public static final String CUSTOMER_ID = "CUSTOMER_ID";
      public static final int CUSTOMER_ID_IDX = 26;
      public static final String ORG_UNIT_PATH = "ORG_UNIT_PATH";
      public static final int ORG_UNIT_PATH_IDX = 27;
      public static final String IS_MAILBOX_SETUP = "IS_MAILBOX_SETUP";
      public static final int IS_MAILBOX_SETUP_IDX = 28;
      public static final String IS_ENROLLED_IN_2SV = "IS_ENROLLED_IN_2SV";
      public static final int IS_ENROLLED_IN_2SV_IDX = 29;
      public static final String IS_ENFORCED_IN_2SV = "IS_ENFORCED_IN_2SV";
      public static final int IS_ENFORCED_IN_2SV_IDX = 30;
      public static final String INCLUDE_IN_GLOBAL_ADDRESS_LIST = "INCLUDE_IN_GLOBAL_ADDRESS_LIST";
      public static final int INCLUDE_IN_GLOBAL_ADDRESS_LIST_IDX = 31;
      public static final String THUMBNAIL_PHOTO_URL = "THUMBNAIL_PHOTO_URL";
      public static final int THUMBNAIL_PHOTO_URL_IDX = 32;
      public static final String THUMBNAIL_PHOTO_ETAG = "THUMBNAIL_PHOTO_ETAG";
      public static final int THUMBNAIL_PHOTO_ETAG_IDX = 33;
      public static final String RECOVERY_EMAIL = "RECOVERY_EMAIL";
      public static final int RECOVERY_EMAIL_IDX = 34;
      public static final String RECOVERY_PHONE = "RECOVERY_PHONE";
      public static final int RECOVERY_PHONE_IDX = 35;
      public static final String TITLE = "TITLE";
      public static final int TITLE_IDX = 36;
      public static final String DEPARTMENT = "DEPARTMENT";
      public static final int DEPARTMENT_IDX = 37;
      public static final String OU_ID = "OU_ID";
      public static final int OU_ID_IDX = 38;

      private FWDISCOVEREDGSUITEUSERDETAILS() {
      }
   }

   public final class FWDISCOVEREDSALESFORCEUSERDETAILS {
      public static final String TABLE = "FwDiscoveredSalesforceUserDetails";
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final int UNIQUE_ID_IDX = 1;
      public static final String APP_INSTANCE_ID = "APP_INSTANCE_ID";
      public static final int DIRECTORY_ID_IDX = 3;
      public static final String USER_ID = "USER_ID";
      public static final int USER_ID_IDX = 4;
      public static final String USERNAME = "USERNAME";
      public static final int USERNAME_IDX = 5;
      public static final String FIRST_NAME = "FIRST_NAME";
      public static final int FIRST_NAME_IDX = 6;
      public static final String LAST_NAME = "LAST_NAME";
      public static final int LAST_NAME_IDX = 7;
      public static final String FULL_NAME = "FULL_NAME";
      public static final int FULL_NAME_IDX = 8;
      public static final String COMMUNITY_NICK_NAME = "COMMUNITY_NICK_NAME";
      public static final int COMMUNITY_NICK_NAME_IDX = 9;
      public static final String COMPANY_NAME = "COMPANY_NAME";
      public static final int COMPANY_NAME_IDX = 10;
      public static final String DIVISION = "DIVISION";
      public static final int DIVISION_IDX = 11;
      public static final String DEPARTMENT = "DEPARTMENT";
      public static final int DEPARTMENT_IDX = 12;
      public static final String TITLE = "TITLE";
      public static final int TITLE_IDX = 13;
      public static final String ABOUT_ME = "ABOUT_ME";
      public static final int ABOUT_ME_IDX = 14;
      public static final String CONTACT_ID = "CONTACT_ID";
      public static final int CONTACT_ID_IDX = 15;
      public static final String ACCOUNT_ID = "ACCOUNT_ID";
      public static final int ACCOUNT_ID_IDX = 16;
      public static final String PROFILE_ID = "PROFILE_ID";
      public static final int PROFILE_ID_IDX = 17;
      public static final String USER_ROLE_ID = "USER_ROLE_ID";
      public static final int USER_ROLE_ID_IDX = 18;
      public static final String CALL_CENTER_ID = "CALL_CENTER_ID";
      public static final int CALL_CENTER_ID_IDX = 19;
      public static final String MANAGER_ID = "MANAGER_ID";
      public static final int MANAGER_ID_IDX = 20;
      public static final String INDIVIDUAL_ID = "INDIVIDUAL_ID";
      public static final int INDIVIDUAL_ID_IDX = 21;
      public static final String DELEGATED_APPROVER_ID = "DELEGATED_APPROVER_ID";
      public static final int DELEGATED_APPROVER_ID_IDX = 22;
      public static final String USER_TYPE = "USER_TYPE";
      public static final int USER_TYPE_IDX = 23;
      public static final String IS_ACTIVE = "IS_ACTIVE";
      public static final int IS_ACTIVE_IDX = 24;
      public static final String STREET = "STREET";
      public static final int STREET_IDX = 25;
      public static final String CITY = "CITY";
      public static final int CITY_IDX = 26;
      public static final String STATE = "STATE";
      public static final int STATE_IDX = 27;
      public static final String POSTAL_CODE = "POSTAL_CODE";
      public static final int POSTAL_CODE_IDX = 28;
      public static final String COUNTRY = "COUNTRY";
      public static final int COUNTRY_IDX = 29;
      public static final String LATITUDE = "LATITUDE";
      public static final int LATITUDE_IDX = 30;
      public static final String LONGITUDE = "LONGITUDE";
      public static final int LONGITUDE_IDX = 31;
      public static final String GEOCODE_ACCURACY = "GEOCODE_ACCURACY";
      public static final int GEOCODE_ACCURACY_IDX = 32;
      public static final String EMAIL = "EMAIL";
      public static final int EMAIL_IDX = 33;
      public static final String EMAIL_PREFERENCES_AUTO_BCC = "EMAIL_PREFERENCES_AUTO_BCC";
      public static final int EMAIL_PREFERENCES_AUTO_BCC_IDX = 34;
      public static final String EMAIL_PREFERENCES_AUTO_BCC_STAY_IN_TOUCH = "EMAIL_PREFERENCES_AUTO_BCC_STAY_IN_TOUCH";
      public static final int EMAIL_PREFERENCES_AUTO_BCC_STAY_IN_TOUCH_IDX = 35;
      public static final String EMAIL_PREFERENCES_STAY_IN_TOUCH_REMINDER = "EMAIL_PREFERENCES_STAY_IN_TOUCH_REMINDER";
      public static final int EMAIL_PREFERENCES_STAY_IN_TOUCH_REMINDER_IDX = 36;
      public static final String SENDER_EMAIL = "SENDER_EMAIL";
      public static final int SENDER_EMAIL_IDX = 37;
      public static final String SENDER_NAME = "SENDER_NAME";
      public static final int SENDER_NAME_IDX = 38;
      public static final String SIGNATURE = "SIGNATURE";
      public static final int SIGNATURE_IDX = 39;
      public static final String STAY_IN_TOUCH_NOTE = "STAY_IN_TOUCH_NOTE";
      public static final int STAY_IN_TOUCH_NOTE_IDX = 40;
      public static final String STAY_IN_TOUCH_SUBJECT = "STAY_IN_TOUCH_SUBJECT";
      public static final int STAY_IN_TOUCH_SUBJECT_IDX = 41;
      public static final String STAY_IN_TOUCH_SIGNATURE = "STAY_IN_TOUCH_SIGNATURE";
      public static final int STAY_IN_TOUCH_SIGNATURE_IDX = 42;
      public static final String PHONE = "PHONE";
      public static final int PHONE_IDX = 43;
      public static final String FAX = "FAX";
      public static final int FAX_IDX = 44;
      public static final String MOBILE_PHONE = "MOBILE_PHONE";
      public static final int MOBILE_PHONE_IDX = 45;
      public static final String ALIAS = "ALIAS";
      public static final int ALIAS_IDX = 46;
      public static final String BADGE_TEXT = "BADGE_TEXT";
      public static final int BADGE_TEXT_IDX = 47;
      public static final String EMPLOYEE_NUMBER = "EMPLOYEE_NUMBER";
      public static final int EMPLOYEE_NUMBER_IDX = 48;
      public static final String RECEIVES_INFO_EMAILS = "RECEIVES_INFO_EMAILS";
      public static final int RECEIVES_INFO_EMAILS_IDX = 49;
      public static final String RECEIVES_ADMIN_INFO_EMAILS = "RECEIVES_ADMIN_INFO_EMAILS";
      public static final int RECEIVES_ADMIN_INFO_EMAILS_IDX = 50;
      public static final String LAST_LOGIN_DATE = "LAST_LOGIN_DATE";
      public static final int LAST_LOGIN_DATE_IDX = 51;
      public static final String LAST_PASSWORD_CHANGE_DATE = "LAST_PASSWORD_CHANGE_DATE";
      public static final int LAST_PASSWORD_CHANGE_DATE_IDX = 52;
      public static final String CREATED_DATE = "CREATED_DATE";
      public static final int CREATED_DATE_IDX = 53;
      public static final String CREATED_BY_ID = "CREATED_BY_ID";
      public static final int CREATED_BY_ID_IDX = 54;
      public static final String LAST_MODIFIED_DATE = "LAST_MODIFIED_DATE";
      public static final int LAST_MODIFIED_DATE_IDX = 55;
      public static final String LAST_MODIFIED_BY_ID = "LAST_MODIFIED_BY_ID";
      public static final int LAST_MODIFIED_BY_ID_IDX = 56;
      public static final String LAST_VIEWED_DATE = "LAST_VIEWED_DATE";
      public static final int LAST_VIEWED_DATE_IDX = 57;
      public static final String LAST_REFERENCED_DATE = "LAST_REFERENCED_DATE";
      public static final int LAST_REFERENCED_DATE_IDX = 58;
      public static final String OFFLINE_TRIAL_EXPIRATION_DATE = "OFFLINE_TRIAL_EXPIRATION_DATE";
      public static final int OFFLINE_TRIAL_EXPIRATION_DATE_IDX = 59;
      public static final String OFFLINE_PDA_TRIAL_EXPIRATION_DATE = "OFFLINE_PDA_TRIAL_EXPIRATION_DATE";
      public static final int OFFLINE_PDA_TRIAL_EXPIRATION_DATE_IDX = 60;
      public static final String SYSTEM_MODSTAMP = "SYSTEM_MODSTAMP";
      public static final int SYSTEM_MODSTAMP_IDX = 61;
      public static final String EXTENSION = "EXTENSION";
      public static final int EXTENSION_IDX = 62;
      public static final String FEDERATION_IDENTIFIER = "FEDERATION_IDENTIFIER";
      public static final int FEDERATION_IDENTIFIER_IDX = 63;
      public static final String FULL_PHOTO_URL = "FULL_PHOTO_URL";
      public static final int FULL_PHOTO_URL_IDX = 64;
      public static final String SMALL_PHOTO_URL = "SMALL_PHOTO_URL";
      public static final int SMALL_PHOTO_URL_IDX = 65;
      public static final String MEDIUM_PHOTO_URL = "MEDIUM_PHOTO_URL";
      public static final int MEDIUM_PHOTO_URL_IDX = 66;
      public static final String BANNER_PHOTO_URL = "BANNER_PHOTO_URL";
      public static final int BANNER_PHOTO_URL_IDX = 67;
      public static final String SMALL_BANNER_PHOTO_URL = "SMALL_BANNER_PHOTO_URL";
      public static final int SMALL_BANNER_PHOTO_URL_IDX = 68;
      public static final String MEDIUM_BANNER_PHOTO_URL = "MEDIUM_BANNER_PHOTO_URL";
      public static final int MEDIUM_BANNER_PHOTO_URL_IDX = 69;
      public static final String TIMEZONE_SID_KEY = "TIMEZONE_SID_KEY";
      public static final int TIMEZONE_SID_KEY_IDX = 70;
      public static final String LOCALE_SID_KEY = "LOCALE_SID_KEY";
      public static final int LOCALE_SID_KEY_IDX = 71;
      public static final String LANGUAGE_LOCALE_KEY = "LANGUAGE_LOCALE_KEY";
      public static final int LANGUAGE_LOCALE_KEY_IDX = 72;
      public static final String EMAIL_ENCODING_KEY = "EMAIL_ENCODING_KEY";
      public static final int EMAIL_ENCODING_KEY_IDX = 73;
      public static final String IS_EXT_INDICATOR_VISIBLE = "IS_EXT_INDICATOR_VISIBLE";
      public static final int IS_EXT_INDICATOR_VISIBLE_IDX = 74;
      public static final String OUT_OF_OFFICE_MESSAGE = "OUT_OF_OFFICE_MESSAGE";
      public static final int OUT_OF_OFFICE_MESSAGE_IDX = 75;
      public static final String DIGEST_FREQUENCY = "DIGEST_FREQUENCY";
      public static final int DIGEST_FREQUENCY_IDX = 76;
      public static final String DEFAULT_GROUP_NOTIFICATION_FREQUENCY = "DEFAULT_GROUP_NOTIFICATION_FREQUENCY";
      public static final int DEFAULT_GROUP_NOTIFICATION_FREQUENCY_IDX = 77;
      public static final String JIGSAW_IMPORT_LIMIT_OVERRIDE = "JIGSAW_IMPORT_LIMIT_OVERRIDE";
      public static final int JIGSAW_IMPORT_LIMIT_OVERRIDE_IDX = 78;
      public static final String IS_PROFILE_PHOTO_ACTIVE = "IS_PROFILE_PHOTO_ACTIVE";
      public static final int IS_PROFILE_PHOTO_ACTIVE_IDX = 79;
      public static final String FORECAST_ENABLED = "FORECAST_ENABLED";
      public static final int FORECAST_ENABLED_IDX = 80;

      private FWDISCOVEREDSALESFORCEUSERDETAILS() {
      }
   }

   public final class FWDISCOVEREDSLACKUSERDETAILS {
      public static final String TABLE = "FwDiscoveredSlackUserDetails";
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final String DISCOVERED_UNIQUE_ID = "DISCOVERED_UNIQUE_ID";
      public static final String APP_INSTANCE_ID = "APP_INSTANCE_ID";
      public static final int UNIQUE_ID_IDX = 1;
      public static final String SYNC_ID = "SYNC_ID";
      public static final int SYNC_ID_IDX = 2;
      public static final String USER_ID = "USER_ID";
      public static final int USER_ID_IDX = 4;
      public static final String TEAM_ID = "TEAM_ID";
      public static final int TEAM_ID_IDX = 5;
      public static final String IS_DELETED = "IS_DELETED";
      public static final int IS_DELETED_IDX = 6;
      public static final String COLOR = "COLOR";
      public static final int COLOR_IDX = 7;
      public static final String USER_NAME = "USER_NAME";
      public static final int USER_NAME_IDX = 8;
      public static final String FULL_NAME = "FULL_NAME";
      public static final int FULL_NAME_IDX = 9;
      public static final String TIMEZONE = "TIMEZONE";
      public static final int TIMEZONE_IDX = 10;
      public static final String TIMEZONE_LABEL = "TIMEZONE_LABEL";
      public static final int TIMEZONE_LABEL_IDX = 11;
      public static final String TIMEZONE_OFFSET = "TIMEZONE_OFFSET";
      public static final int TIMEZONE_OFFSET_IDX = 12;
      public static final String WHAT_I_DO = "WHAT_I_DO";
      public static final int WHAT_I_DO_IDX = 13;
      public static final String PHONE_NUMBER = "PHONE_NUMBER";
      public static final int PHONE_NUMBER_IDX = 14;
      public static final String SKYPE = "SKYPE";
      public static final int SKYPE_IDX = 15;
      public static final String NORMALIZED_FULL_NAME = "NORMALIZED_FULL_NAME";
      public static final int NORMALIZED_FULL_NAME_IDX = 16;
      public static final String DISPLAY_NAME = "DISPLAY_NAME";
      public static final int DISPLAY_NAME_IDX = 17;
      public static final String NORMALIZED_DISPLAY_NAME = "NORMALIZED_DISPLAY_NAME";
      public static final int NORMALIZED_DISPLAY_NAME_IDX = 18;
      public static final String STATUS_TEXT = "STATUS_TEXT";
      public static final int STATUS_TEXT_IDX = 19;
      public static final String STATUS_EMOJI = "STATUS_EMOJI";
      public static final int STATUS_EMOJI_IDX = 20;
      public static final String STATUS_EXPIRED_DATE = "STATUS_EXPIRED_DATE";
      public static final int STATUS_EXPIRED_DATE_IDX = 21;
      public static final String AVATAR_HASH = "AVATAR_HASH";
      public static final int AVATAR_HASH_IDX = 22;
      public static final String IS_ALWAYS_ACTIVE = "IS_ALWAYS_ACTIVE";
      public static final int IS_ALWAYS_ACTIVE_IDX = 23;
      public static final String PRIMARY_IMAGE_URL = "PRIMARY_IMAGE_URL";
      public static final int PRIMARY_IMAGE_URL_IDX = 24;
      public static final String IS_CUSTOM_IMAGE = "IS_CUSTOM_IMAGE";
      public static final int IS_CUSTOM_IMAGE_IDX = 25;
      public static final String EMAIL = "EMAIL";
      public static final int EMAIL_IDX = 26;
      public static final String FIRST_NAME = "FIRST_NAME";
      public static final int FIRST_NAME_IDX = 27;
      public static final String LAST_NAME = "LAST_NAME";
      public static final int LAST_NAME_IDX = 28;
      public static final String CANONICAL_STATUS_TEXT = "CANONICAL_STATUS_TEXT";
      public static final int CANONICAL_STATUS_TEXT_IDX = 29;
      public static final String IS_ADMIN = "IS_ADMIN";
      public static final int IS_ADMIN_IDX = 30;
      public static final String IS_OWNER = "IS_OWNER";
      public static final int IS_OWNER_IDX = 31;
      public static final String IS_PRIMARY_OWNER = "IS_PRIMARY_OWNER";
      public static final int IS_PRIMARY_OWNER_IDX = 32;
      public static final String IS_RESTRICTED = "IS_RESTRICTED";
      public static final int IS_RESTRICTED_IDX = 33;
      public static final String IS_ULTRA_RESTRICTED = "IS_ULTRA_RESTRICTED";
      public static final int IS_ULTRA_RESTRICTED_IDX = 34;
      public static final String IS_BOT = "IS_BOT";
      public static final int IS_BOT_IDX = 35;
      public static final String IS_APP_USER = "IS_APP_USER";
      public static final int IS_APP_USER_IDX = 36;
      public static final String UPDATED_DATE = "UPDATED_DATE";
      public static final int UPDATED_DATE_IDX = 37;
      public static final String HAS_2FA = "HAS_2FA";
      public static final int HAS_2FA_IDX = 38;
      public static final String TWO_FACTOR_AUTH_TYPE = "TWO_FACTOR_AUTH_TYPE";
      public static final int TWO_FACTOR_AUTH_TYPE_IDX = 39;
      public static final String LOCALE = "LOCALE";
      public static final int LOCALE_IDX = 40;

      private FWDISCOVEREDSLACKUSERDETAILS() {
      }
   }

   public static final class FWDISCOVEREDUSERVSAAAUSER {
      public static final String MAPPING_ID = "MAPPING_ID";
      public static final String TABLE = "APFDiscUserVsAAAUser";
      public static final String AAA_USER_ID = "AAA_USER_ID";
      public static final String DISCOVERED_USER_ID = "DISCOVERED_USER_ID";
      public static final String APP_INSTANCE_ID = "APP_INSTANCE_ID";

      private FWDISCOVEREDUSERVSAAAUSER() {
      }
   }

   public static class FWDISCOVEREDUSERVSFWAPPGROUPS {
      public static final String MAPPING_ID = "MAPPING_ID";
      public static final String GROUP_ID = "GROUP_ID";
      public static final String DISCOVERED_GROUP_ID = "DISCOVERED_GROUP_ID";
      public static final String APP_INSTANCE_ID = "APP_INSTANCE_ID";
   }

   public final class FWDISCOVEREDZENDESKUSERDETAILS {
      public static final String TABLE = "FwDiscoveredZendeskUserDetails";
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final int UNIQUE_ID_IDX = 1;
      public static final String SYNC_ID = "SYNC_ID";
      public static final int SYNC_ID_IDX = 2;
      public static final String APP_INSTANCE_ID = "APP_INSTANCE_ID";
      public static final int DIRECTORY_ID_IDX = 3;
      public static final String USER_ID = "USER_ID";
      public static final int USER_ID_IDX = 4;
      public static final String USER_URL = "USER_URL";
      public static final int USER_URL_IDX = 5;
      public static final String USER_NAME = "USER_NAME";
      public static final int USER_NAME_IDX = 6;
      public static final String EMAIL = "EMAIL";
      public static final int EMAIL_IDX = 7;
      public static final String CREATED_DATE = "CREATED_DATE";
      public static final int CREATED_DATE_IDX = 8;
      public static final String UPDATED_DATE = "UPDATED_DATE";
      public static final int UPDATED_DATE_IDX = 9;
      public static final String TIME_ZONE = "TIME_ZONE";
      public static final int TIME_ZONE_IDX = 10;
      public static final String IANA_TIME_ZONE = "IANA_TIME_ZONE";
      public static final int IANA_TIME_ZONE_IDX = 11;
      public static final String PHONE = "PHONE";
      public static final int PHONE_IDX = 12;
      public static final String IS_PHONE_NUMBER_SHARED = "IS_PHONE_NUMBER_SHARED";
      public static final int IS_PHONE_NUMBER_SHARED_IDX = 13;
      public static final String PHOTO_URL = "PHOTO_URL";
      public static final int PHOTO_URL_IDX = 14;
      public static final String LOCALE_ID = "LOCALE_ID";
      public static final int LOCALE_ID_IDX = 15;
      public static final String LOCALE = "LOCALE";
      public static final int LOCALE_IDX = 16;
      public static final String ORGANIZATION_ID = "ORGANIZATION_ID";
      public static final int ORGANIZATION_ID_IDX = 17;
      public static final String ROLE = "ROLE";
      public static final int ROLE_IDX = 18;
      public static final String IS_VERIFIED = "IS_VERIFIED";
      public static final int IS_VERIFIED_IDX = 19;
      public static final String EXTERNAL_ID = "EXTERNAL_ID";
      public static final int EXTERNAL_ID_IDX = 20;
      public static final String TAGS = "TAGS";
      public static final int TAGS_IDX = 21;
      public static final String ALIAS = "ALIAS";
      public static final int ALIAS_IDX = 22;
      public static final String IS_ACTIVE = "IS_ACTIVE";
      public static final int IS_ACTIVE_IDX = 23;
      public static final String SHARED = "SHARED";
      public static final int SHARED_IDX = 24;
      public static final String SHARED_AGENT = "SHARED_AGENT";
      public static final int SHARED_AGENT_IDX = 25;
      public static final String LAST_LOGIN_DATE = "LAST_LOGIN_DATE";
      public static final int LAST_LOGIN_DATE_IDX = 26;
      public static final String IS_TWO_FACTOR_AUTH_ENABLED = "IS_TWO_FACTOR_AUTH_ENABLED";
      public static final int IS_TWO_FACTOR_AUTH_ENABLED_IDX = 27;
      public static final String SIGNATURE = "SIGNATURE";
      public static final int SIGNATURE_IDX = 28;
      public static final String DETAILS = "DETAILS";
      public static final int DETAILS_IDX = 29;
      public static final String NOTES = "NOTES";
      public static final int NOTES_IDX = 30;
      public static final String ROLE_TYPE = "ROLE_TYPE";
      public static final int ROLE_TYPE_IDX = 31;
      public static final String CUSTOM_ROLE_ID = "CUSTOM_ROLE_ID";
      public static final int CUSTOM_ROLE_ID_IDX = 32;
      public static final String IS_MODERATOR = "IS_MODERATOR";
      public static final int IS_MODERATOR_IDX = 33;
      public static final String TICKET_RESTRICTION = "TICKET_RESTRICTION";
      public static final int TICKET_RESTRICTION_IDX = 34;
      public static final String ONLY_PRIVATE_COMMENTS = "ONLY_PRIVATE_COMMENTS";
      public static final int ONLY_PRIVATE_COMMENTS_IDX = 35;
      public static final String IS_AGENT_RESTRICTED = "IS_AGENT_RESTRICTED";
      public static final int IS_AGENT_RESTRICTED_IDX = 36;
      public static final String IS_SUSPENDED = "IS_SUSPENDED";
      public static final int IS_SUSPENDED_IDX = 37;
      public static final String IS_CHAT_ONLY_AGENT = "IS_CHAT_ONLY_AGENT";
      public static final int IS_CHAT_ONLY_AGENT_IDX = 38;
      public static final String DEFAULT_GROUP_ID = "DEFAULT_GROUP_ID";
      public static final int DEFAULT_GROUP_ID_IDX = 39;
      public static final String IS_CSV_REPORT_ACCESSIBLE = "IS_CSV_REPORT_ACCESSIBLE";
      public static final int IS_CSV_REPORT_ACCESSIBLE_IDX = 40;

      private FWDISCOVEREDZENDESKUSERDETAILS() {
      }
   }

   public final class FWDISCOVEREDZOHODIRECTORYUSERDETAILS {
      public static final String TABLE = "APFDiscZohoUserDetails";
      public static final String USER_ID = "USER_ID";
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final int USER_ID_IDX = 1;
      public static final String SYNC_ID = "SYNC_ID";
      public static final int SYNC_ID_IDX = 2;
      public static final String APP_INSTANCE_ID = "APP_INSTANCE_ID";
      public static final int DIRECTORY_ID_IDX = 3;
      public static final String ZUID = "ZUID";
      public static final int ZUID_IDX = 4;
      public static final String FIRST_NAME = "FIRST_NAME";
      public static final int FIRST_NAME_IDX = 5;
      public static final String LAST_NAME = "LAST_NAME";
      public static final int LAST_NAME_IDX = 6;
      public static final String FULL_NAME = "FULL_NAME";
      public static final int FULL_NAME_IDX = 7;
      public static final String LOGIN_NAME = "LOGIN_NAME";
      public static final int LOGIN_NAME_IDX = 8;
      public static final String DISPLAY_NAME = "DISPLAY_NAME";
      public static final int DISPLAY_NAME_IDX = 9;
      public static final String GENDER = "GENDER";
      public static final int GENDER_IDX = 10;
      public static final String PRIMARY_EMAIL = "PRIMARY_EMAIL";
      public static final int PRIMARY_EMAIL_IDX = 11;
      public static final String MOBILE_NUMBER = "MOBILE_NUMBER";
      public static final int MOBILE_NUMBER_IDX = 12;
      public static final String IDP = "IDP";
      public static final int IDP_IDX = 13;
      public static final String IS_INVITED = "IS_INVITED";
      public static final int IS_INVITED_IDX = 14;
      public static final String USER_ROLE = "USER_ROLE";
      public static final int USER_ROLE_IDX = 15;
      public static final String USER_STATUS = "USER_STATUS";
      public static final int USER_STATUS_IDX = 16;
      public static final String USER_REAL_STATUS = "USER_REAL_STATUS";
      public static final int USER_REAL_STATUS_IDX = 17;
      public static final String GROUPS_COUNT = "GROUPS_COUNT";
      public static final int GROUPS_COUNT_IDX = 18;
      public static final String VERIFIED_EMAIL = "VERIFIED_EMAIL";
      public static final int VERIFIED_EMAIL_IDX = 19;
      public static final String VERIFIED_PRIMARY_EMAIL = "VERIFIED_PRIMARY_EMAIL";
      public static final int VERIFIED_PRIMARY_EMAIL_IDX = 20;
      public static final String DISPLAY_ID = "DISPLAY_ID";
      public static final int DISPLAY_ID_IDX = 21;
      public static final String SKYPE_ID = "SKYPE_ID";
      public static final int SKYPE_ID_IDX = 22;
      public static final String CONTACT_EMAIL = "CONTACT_EMAIL";
      public static final int CONTACT_EMAIL_IDX = 23;
      public static final String CONTACT_MOBILE = "CONTACT_MOBILE";
      public static final int CONTACT_MOBILE_IDX = 24;
      public static final String COUNTRY = "COUNTRY";
      public static final int COUNTRY_IDX = 25;
      public static final String LANGUAGE = "LANGUAGE";
      public static final int LANGUAGE_IDX = 26;
      public static final String DATE_OF_BIRTH = "DATE_OF_BIRTH";
      public static final int DATE_OF_BIRTH_IDX = 27;
      public static final String LAST_MODIFIED_TIME = "LAST_MODIFIED_TIME";
      public static final int LAST_MODIFIED_TIME_IDX = 28;
      public static final String REGISTERED_TIME = "REGISTERED_TIME";
      public static final int REGISTERED_TIME_IDX = 29;
      public static final String LAST_LOGIN_TIME = "LAST_LOGIN_TIME";
      public static final int LAST_LOGIN_TIME_IDX = 30;
      public static final String LOCALE = "LOCALE";
      public static final int LOCALE_IDX = 31;
      public static final String TIME_ZONE = "TIME_ZONE";
      public static final int TIME_ZONE_IDX = 32;

      private FWDISCOVEREDZOHODIRECTORYUSERDETAILS() {
      }
   }

   public static class FWDOMAINAUTHCREDENTIALS {
      public static final String AUTH_CREDITIAL_ID = "AUTH_CREDITIAL_ID";
      public static final String CREDENTIAL_ID = "CREDENTIAL_ID";
   }

   public static class FWKEYBASEDAUTHCREDENTIALS {
      public static final String AUTH_CREDITIAL_ID = "AUTH_CREDITIAL_ID";
      public static final String AUTH_TOKEN = "AUTH_TOKEN";
   }

   public static class FWOAUTH2AUTHCREDENTIALS {
      public static final String AUTH_CREDITIAL_ID = "AUTH_CREDITIAL_ID";
      public static final String CLIENT_KEY = "CLIENT_KEY";
      public static final String SECRET_KEY = "SECRET_KEY";
   }

   public final class FWOAUTHPROPS {
      public static final String TABLE = "FwOAuthProps";
      public static final String APP_ID = "APP_ID";
      public static final int APP_ID_IDX = 1;
      public static final String DEFAULT_CLIENT_AUTHENTICATION_METHOD = "DEFAULT_CLIENT_AUTHENTICATION_METHOD";
      public static final int DEFAULT_CLIENT_AUTHENTICATION_METHOD_IDX = 2;
      public static final String DEFAULT_IS_REFRESH_TOKEN_ENABLED = "DEFAULT_IS_REFRESH_TOKEN_ENABLED";
      public static final int DEFAULT_IS_REFRESH_TOKEN_ENABLED_IDX = 3;
      public static final String DEFAULT_IMPLICIT_CONFIG_BITS = "DEFAULT_IMPLICIT_CONFIG_BITS";
      public static final int DEFAULT_IMPLICIT_CONFIG_BITS_IDX = 4;
      public static final String DEFAULT_ACCESS_TOKEN_LIFE_TIME = "DEFAULT_ACCESS_TOKEN_LIFE_TIME";
      public static final int DEFAULT_ACCESS_TOKEN_LIFE_TIME_IDX = 5;
      public static final String DEFAULT_IDP_INITIATE_URL = "DEFAULT_IDP_INITIATE_URL";
      public static final int DEFAULT_IDP_INITIATE_URL_IDX = 6;
      public static final String DEFAULT_JWKS_URL = "DEFAULT_JWKS_URL";
      public static final int DEFAULT_JWKS_URL_IDX = 7;
      public static final String DEFAULT_ALGORITHM = "DEFAULT_ALGORITHM";
      public static final int DEFAULT_ALGORITHM_IDX = 8;
      public static final String DEFAULT_DIR_ATTRIB_MAPPING = "DEFAULT_DIR_ATTRIB_MAPPING";
      public static final int DEFAULT_DIR_ATTRIB_MAPPING_IDX = 9;
      public static final String DEFAULT_APP_ATTRIB_MAPPING = "DEFAULT_APP_ATTRIB_MAPPING";
      public static final int DEFAULT_APP_ATTRIB_MAPPING_IDX = 10;

      private FWOAUTHPROPS() {
      }
   }

   public static class FWRESTAPIURLCOMMONPARAMS {
      public static final String TABLE = "FwRestApiUrlCommonParams";
      public static final String REST_API_URL_PARAM_ID = "REST_API_URL_PARAM_ID";
      public static final String REST_API_URL_ID = "REST_API_URL_ID";
      public static final String PARAM_NAME = "PARAM_NAME";
      public static final String PARAM_VALUE = "PARAM_VALUE";
      public static final String PARAM_VALUE_TYPE = "PARAM_VALUE_TYPE";
      public static final String PARAM_TYPE = "PARAM_TYPE";
   }

   public static class FWRESTAPIURLPATHPARAMS {
      public static final String TABLE = "FwRestApiUrlPathParams";
      public static final String REST_API_URL_PATH_PARAM_ID = "REST_API_URL_PATH_PARAM_ID";
      public static final String REST_API_URL_PATH_ID = "REST_API_URL_PATH_ID";
      public static final String PATH_PARAM_NAME = "PATH_PARAM_NAME";
      public static final String PATH_PARAM_VALUE = "PATH_PARAM_VALUE";
      public static final String PATH_PARAM_TYPE = "PATH_PARAM_TYPE";
      public static final String PATH_PARAM_VALUE_TYPE = "PATH_PARAM_VALUE_TYPE";
   }

   public static class FWRESTAPIURLPATHS {
      public static final String TABLE = "FwRestApiUrlPaths";
      public static final String REST_API_URL_PATH_ID = "REST_API_URL_PATH_ID";
      public static final String API_OBJ_TYPE_ACTION_ID = "API_OBJ_TYPE_ACTION_ID";
      public static final String REST_API_URL_ID = "REST_API_URL_ID";
      public static final String REST_API_URL_PATH_NAME = "REST_API_URL_PATH_NAME";
      public static final String REST_API_URL_PATH_METHOD = "REST_API_URL_PATH_METHOD";
      public static final String REST_API_URL_PATH = "REST_API_URL_PATH";
      public static final String RESPONSE_TYPE = "RESPONSE_TYPE";
      public static final String PERMISSIONS = "PERMISSIONS";
      public static final String API_ORDER = "API_ORDER";
   }

   public static class FWRESTAPIURLS {
      public static final String TABLE = "FwRestApiUrls";
      public static final String REST_API_URL_ID = "REST_API_URL_ID";
      public static final String REST_API_URL_NAME = "REST_API_URL_NAME";
      public static final String REST_API_URL_ENDPOINT = "REST_API_URL_ENDPOINT";
   }

   public final class FWSAMLPROPS {
      public static final String TABLE = "FwSAMLProps";
      public static final String APP_ID = "APP_ID";
      public static final int APP_ID_IDX = 1;
      public static final String DEFAULT_SAML_URL = "DEFAULT_SAML_URL";
      public static final int DEFAULT_SAML_URL_IDX = 2;
      public static final String DEFAULT_LOGOUT_URL = "DEFAULT_LOGOUT_URL";
      public static final int DEFAULT_LOGOUT_URL_IDX = 3;
      public static final String DEFAULT_ACS_URL = "DEFAULT_ACS_URL";
      public static final int DEFAULT_ACS_URL_IDX = 4;
      public static final String DEFAULT_ENTITY_ID = "DEFAULT_ENTITY_ID";
      public static final int DEFAULT_ENTITY_ID_IDX = 5;
      public static final String SHA_METHOD = "SHA_METHOD";
      public static final int SHA_METHOD_IDX = 6;
      public static final String IS_FORMATTED_FINGERPRINT = "IS_FORMATTED_FINGERPRINT";
      public static final int IS_FORMATTED_FINGERPRINT_IDX = 7;
      public static final String SIGNED_SAML_RESPONSE = "SIGNED_SAML_RESPONSE";
      public static final int SIGNED_SAML_RESPONSE_IDX = 8;
      public static final String IS_IDP_INITIATED_FLOW = "IS_IDP_INITIATED_FLOW";
      public static final int IS_IDP_INITIATED_FLOW_IDX = 9;
      public static final String ATTRIB_REQ_SAML_RESPONSE = "ATTRIB_REQ_SAML_RESPONSE";
      public static final int ATTRIB_REQ_SAML_RESPONSE_IDX = 10;
      public static final String DEFAULT_DIR_ATTRIB_MAPPING = "DEFAULT_DIR_ATTRIB_MAPPING";
      public static final int DEFAULT_DIR_ATTRIB_MAPPING_IDX = 11;
      public static final String CN_METHOD = "CN_METHOD";
      public static final int CN_METHOD_IDX = 12;

      private FWSAMLPROPS() {
      }
   }

   public final class FWSCIMCONFIG {
      public static final String TABLE = "FwSCIMConfig";
      public static final String APP_INSTANCE_ID = "APP_INSTANCE_ID";
      public static final int APP_CONFIG_ID_IDX = 1;
      public static final String SUPPORTED_SCIM_OPERATIONS_BIT = "SUPPORTED_SCIM_OPERATIONS_BIT";
      public static final int SUPPORTED_SCIM_OPERATIONS_BIT_IDX = 2;
      public static final String IS_SCIM_ENABLED = "IS_SCIM_ENABLED";
      public static final int IS_SCIM_ENABLED_IDX = 3;
      public static final String IS_SCIM_VERIFIED = "IS_SCIM_VERIFIED";
      public static final int IS_SCIM_VERIFIED_IDX = 4;
      public static final String ENABLED_SCIM_OPERATIONS_BIT = "ENABLED_SCIM_OPERATIONS_BIT";
      public static final int ENABLED_SCIM_OPERATIONS_BIT_IDX = 5;
      public static final String SCIM_API_URL = "SCIM_API_URL";
      public static final int SCIM_API_URL_IDX = 6;
      public static final String SCIM_VERSION = "SCIM_VERSION";
      public static final int SCIM_VERSION_IDX = 7;
      public static final String AUTH_METHOD_TYPE = "AUTH_METHOD_TYPE";
      public static final int AUTH_METHOD_TYPE_IDX = 8;
      public static final String CONTENT_TYPE = "CONTENT_TYPE";
      public static final int CONTENT_TYPE_IDX = 9;
      public static final String SCIM_DEFAULT_ATTRIBUTE = "SCIM_DEFAULT_ATTRIBUTE";
      public static final int SCIM_DEFAULT_ATTRIBUTE_IDX = 10;

      private FWSCIMCONFIG() {
      }
   }

   public final class FWSCIMPROPS {
      public static final String TABLE = "FwSCIMProps";
      public static final String APP_ID = "APP_ID";
      public static final int APP_ID_IDX = 1;
      public static final String SUPPORTED_SCIM_OPERATIONS_BIT = "SUPPORTED_SCIM_OPERATIONS_BIT";
      public static final int SUPPORTED_SCIM_OPERATIONS_BIT_IDX = 2;
      public static final String DEFAULT_SCIM_API_URL = "DEFAULT_SCIM_API_URL";
      public static final int DEFAULT_SCIM_API_URL_IDX = 3;
      public static final String DEFAULT_SCIM_VERSION = "DEFAULT_SCIM_VERSION";
      public static final int DEFAULT_SCIM_VERSION_IDX = 4;
      public static final String DEFAULT_AUTH_METHOD_TYPE = "DEFAULT_AUTH_METHOD_TYPE";
      public static final int DEFAULT_AUTH_METHOD_TYPE_IDX = 5;
      public static final String DEFAULT_CONTENT_TYPE = "DEFAULT_CONTENT_TYPE";
      public static final int DEFAULT_CONTENT_TYPE_IDX = 6;
      public static final String DEFAULT_SCIM_DEFAULT_ATTRIBUTE = "DEFAULT_SCIM_DEFAULT_ATTRIBUTE";
      public static final int DEFAULT_SCIM_DEFAULT_ATTRIBUTE_IDX = 7;
      public static final String DEFAULT_DIR_ATTRIB_MAPPING = "DEFAULT_DIR_ATTRIB_MAPPING";
      public static final int DEFAULT_DIR_ATTRIB_MAPPING_IDX = 8;

      private FWSCIMPROPS() {
      }
   }

   public static class FWSSHAUTHCREDENTIALS {
      public static final String AUTH_CREDITIAL_ID = "AUTH_CREDITIAL_ID";
      public static final String USERNAME = "USERNAME";
      public static final String PASSWORD = "PASSWORD";
      public static final String PORT = "PORT";
   }

   public static class FWUSERSOURCEMAPPINGS {
      public static final String MAPPING_ID = "MAPPING_ID";
      public static final String USER_ID = "USER_ID";
      public static final String APP_INSTANCE_ID = "APP_INSTANCE_ID";
      public static final String IS_PRIMARY = "IS_PRIMARY";
   }

   public static class IDMAPPLICATIONMODULEMAPPINGS {
      public static final String MAPPING_ID = "MAPPING_ID";
      public static final String APP_ID = "APP_ID";
      public static final String MODULE_ID = "MODULE_ID";
      public static final String PRIORITY = "PRIORITY";
      public static final String TABLE = "IDMApplicationModuleMappings";
   }

   public static class IDMAPPLICATIONMODULES {
      public static final String MODULE_ID = "MODULE_ID";
      public static final String TABLE = "IDMApplicationModules";
      public static final String MODULE_NAME = "MODULE_NAME";
      public static final String MODULE_DISPLAY_NAME = "MODULE_DISPLAY_NAME";
      public static final String MODULE_COMPONENT_PATH = "MODULE_COMPONENT_PATH";
      public static final String IMPL_CLASS = "IMPL_CLASS";
      public static final String MODULE_BIT = "MODULE_BIT";
      public static final String MODULE_PRIORITY = "MODULE_PRIORITY";
      public static final String ENFORCE_AUTO_LINKING = "ENFORCE_AUTO_LINKING";
      public static final String PROPS_TABLE_NAME = "PROPS_TABLE_NAME";
   }

   public static class IDMAPPLICATIONSCHEDULER {
      public static final String TABLE = "IDMApplicationScheduler";
      public static final String SCHEDULER_CONFIG_ID = "SCHEDULER_CONFIG_ID";
      public static final String APP_INSTANCE_ID = "APP_INSTANCE_ID";
      public static final String SYNC_TYPE = "SYNC_TYPE";
      public static final String AUDIT_ID = "AUDIT_ID";
   }

   public final class IDMAPPLICATIONSCHEDULERCONFIG {
      public static final String TABLE = "IDMApplicationSchedulerConfig";
      public static final String SCHEDULER_CONFIG_ID = "SCHEDULER_CONFIG_ID";
      public static final int SCHEDULER_CONFIG_ID_IDX = 1;
      public static final String SCHEDULER_NAME = "SCHEDULER_NAME";
      public static final int SCHEDULER_NAME_IDX = 2;
      public static final String SCHEDULER_CLASS_NAME = "SCHEDULER_CLASS_NAME";
      public static final int SCHEDULER_CLASS_NAME_IDX = 3;
      public static final String SCHEDULER_TYPE = "SCHEDULER_TYPE";
      public static final int SCHEDULER_TYPE_IDX = 4;

      private IDMAPPLICATIONSCHEDULERCONFIG() {
      }
   }

   public static class IDMAPPLICATIONUIFIELDMAPPINGS {
      public static final String MAPPING_ID = "MAPPING_ID";
      public static final String TABLE = "IDMApplicationUIFieldMappings";
      public static final String APP_ID = "APP_ID";
      public static final String FORM_FIELD = "FORM_FIELD";
      public static final String MODULE_ID = "MODULE_ID";
      public static final String FIELD_ID = "FIELD_ID";
      public static final String ORDER_ID = "ORDER_ID";
   }

   public final class IDMAPPLICATIONUIFIELDS {
      public static final String TABLE = "IDMApplicationUIFields";
      public static final String FIELD_ID = "FIELD_ID";
      public static final int FIELD_ID_IDX = 1;
      public static final String FIELD_NAME = "FIELD_NAME";
      public static final int FIELD_NAME_IDX = 2;
      public static final String FIELD_DISPLAY_NAME = "FIELD_DISPLAY_NAME";
      public static final int FIELD_DISPLAY_NAME_IDX = 3;
      public static final String FIELD_TYPE = "FIELD_TYPE";
      public static final int FIELD_TYPE_IDX = 4;
      public static final String FIELD_VALUE = "FIELD_VALUE";
      public static final int FIELD_VALUE_IDX = 5;

      private IDMAPPLICATIONUIFIELDS() {
      }
   }

   public static class IDMBUILTINATTRIBUTES {
      public static final String TABLE = "IDMBuiltInAttributes";
      public static final String APPLICATION_ATTRIBUTE_ID = "APPLICATION_ATTRIBUTE_ID";
      public static final String APP_ID = "APP_ID";
      public static final String ATTRIBUTE_NAME = "ATTRIBUTE_NAME";
      public static final String OBJECT_TYPE_ID = "OBJECT_TYPE_ID";
      public static final String DATA_TYPE = "DATA_TYPE";
      public static final String TABLE_NAME = "TABLE_NAME";
      public static final String COLUMN_NAME = "COLUMN_NAME";
      public static final String DISPLAY_NAME = "DISPLAY_NAME";

      private IDMBUILTINATTRIBUTES() {
      }
   }

   public final class IDMFDIRECTORYSCHEDULER {
      public static final String TABLE = "IDMFDirectoryScheduler";
      public static final String SCHEDULER_CONFIG_ID = "SCHEDULER_CONFIG_ID";
      public static final String APP_INSTANCE_ID = "APP_INSTANCE_ID";
      public static final String SYNC_TYPE = "SYNC_TYPE";
      public static final String AUDIT_ID = "AUDIT_ID";

      private IDMFDIRECTORYSCHEDULER() {
      }
   }

   public static class IDMFGSUITEDOMAINS {
      public static final String TABLE = "IDMFGSuiteDomains";
      public static final String GSUITE_DOMAIN_ID = "GSUITE_DOMAIN_ID";
      public static final int GSUITE_DOMAIN_ID_IDX = 1;
      public static final String SYNC_ID = "SYNC_ID";
      public static final int SYNC_ID_IDX = 2;
      public static final String DIRECTORY_ID = "DIRECTORY_ID";
      public static final int DIRECTORY_ID_IDX = 3;
      public static final String KIND = "KIND";
      public static final int KIND_IDX = 4;
      public static final String E_TAG = "E_TAG";
      public static final int E_TAG_IDX = 5;
      public static final String DOMAIN_NAME = "DOMAIN_NAME";
      public static final int DOMAIN_NAME_IDX = 6;
      public static final String DOMAIN_ALIASES = "DOMAIN_ALIASES";
      public static final int DOMAIN_ALIASES_IDX = 7;
      public static final String IS_PRIMARY = "IS_PRIMARY";
      public static final int IS_PRIMARY_IDX = 8;
      public static final String IS_VERIFIED = "IS_VERIFIED";
      public static final int IS_VERIFIED_IDX = 9;
      public static final String CREATION_TIME = "CREATION_TIME";
      public static final int CREATION_TIME_IDX = 10;

      private IDMFGSUITEDOMAINS() {
      }
   }

   public static class IDMFGSUITEOUDETAILS {
      public static final String TABLE = "IDMFGSuiteOUDetails";
      public static final String ORG_UNIT_ID = "ORG_UNIT_ID";
      public static final int ORG_UNIT_ID_IDX = 1;
      public static final String SYNC_ID = "SYNC_ID";
      public static final int SYNC_ID_IDX = 2;
      public static final String DIRECTORY_ID = "DIRECTORY_ID";
      public static final int DIRECTORY_ID_IDX = 3;
      public static final String OU_NAME = "OU_NAME";
      public static final int OU_NAME_IDX = 4;
      public static final String DESCRIPTION = "DESCRIPTION";
      public static final int DESCRIPTION_IDX = 5;
      public static final String OU_ID = "OU_ID";
      public static final int OU_ID_IDX = 6;
      public static final String OU_PATH = "OU_PATH";
      public static final int OU_PATH_IDX = 7;
      public static final String ETAG = "ETAG";
      public static final int ETAG_IDX = 8;
      public static final String PARENT_OU_ID = "PARENT_OU_ID";
      public static final int PARENT_OU_ID_IDX = 9;
      public static final String IS_ROOT_OU = "IS_ROOT_OU";
      public static final int IS_ROOT_OU_IDX = 10;

      private IDMFGSUITEOUDETAILS() {
      }
   }

   public static class IDMSCHEDULERONFIG {
      public static final String SCHEDULER_CONFIG_ID = "SCHEDULER_CONFIG_ID";
      public static final String SCHEDULER_NAME = "SCHEDULER_NAME";
      public static final String SCHEDULER_CLASS_NAME = "SCHEDULER_CLASS_NAME";
      public static final String SCHEDULER_TYPE = "SCHEDULER_TYPE";
   }

   public static class IDMUSERAPPLICATIONMAPPINGS {
      public static final String APP_MAPPING_ID = "APP_MAPPING_ID";
      public static final String USER_ID = "USER_ID";
      public static final String APP_INSTANCE_ID = "APP_INSTANCE_ID";
      public static final String ASSIGNED_BY = "ASSIGNED_BY";
      public static final String ASSIGNED_TIME = "ASSIGNED_TIME";
   }

   public static class O365ACCOUNTCONFIG {
      public static final String O365_ACCOUNT_ID = "O365_ACCOUNT_ID";
      public static final String O365_ACCOUNT = "O365_ACCOUNT";
      public static final String PASSWORD = "PASSWORD";
      public static final String EXCHANGE_URI = "EXCHANGE_URI";
      public static final String IS_DEFAULT_ACCOUNT = "IS_DEFAULT_ACCOUNT";
      public static final String ACCOUNT_STATUS = "ACCOUNT_STATUS";
      public static final String LICENSE_STATUS = "LICENSE_STATUS";
      public static final String AZURE_AD_APP_STATUS = "AZURE_AD_APP_STATUS";
      public static final String REST_API_AUTH_ENABLED = "REST_API_AUTH_ENABLED";
      public static final String AZURE_ENVIRONMENT = "AZURE_ENVIRONMENT";
      public static final String IS_MFA_ENABLED = "IS_MFA_ENABLED";
      public static final String IS_FEDERATED_DOMAIN = "IS_FEDERATED_DOMAIN";
   }

   public static class O365DOMAINS {
      public static final String DOMAIN_ID = "DOMAIN_ID LONG";
      public static final String O365_ACCOUNT_ID = "O365_ACCOUNT_ID";
      public static final String DOMAIN_NAME = "DOMAIN_NAME";
      public static final String DOMAIN_DN = "DOMAIN_DN";
      public static final String AUTHENTICATION = "AUTHENTICATION";
      public static final String STATUS = "STATUS";
      public static final String PWD_POLICY = "PWD_POLICY";
      public static final String EXPIRE_DAYS = "EXPIRE_DAYS";
      public static final String IS_INITIAL = "IS_INITIAL";
   }

   public static class O365RESTAPIDETAILS {
      public static final String O365_ACCOUNT_ID = "O365_ACCOUNT_ID";
      public static final String APPLICATION_NAME = "APPLICATION_NAME";
      public static final String APPLICATION_ID = "APPLICATION_ID";
      public static final String APPLICATION_URI = "APPLICATION_URI";
      public static final String APPLICATION_REPLY_URLS = "APPLICATION_REPLY_URLS";
      public static final String APPLICATION_SECRET = "APPLICATION_SECRET";
      public static final String APPLICATION_PROPERTIES = "APPLICATION_PROPERTIES";
      public static final String EXTENDED_PROPERTIES = "EXTENDED_PROPERTIES";
   }

   public static class O365SERVICEVSLICENSEUSERS {
      public static final String HASH_ID = "HASH_ID";
      public static final String O365_ACCOUNT_ID = "O365_ACCOUNT_ID";
      public static final String OBJECT_ID = "OBJECT_ID";
      public static final String DISPLAY_NAME = "DISPLAY_NAME";
      public static final String LICENSE = "LICENSE";
      public static final String INTUNE_O365 = "INTUNE_O365";
      public static final String YAMMER_ENTERPRISE = "YAMMER_ENTERPRISE";
      public static final String RMS_S_ENTERPRISE = "RMS_S_ENTERPRISE";
      public static final String OFFICE_SUBSCRIPTION = "OFFICE_SUBSCRIPTION";
      public static final String MCOSTANDARD = "MCOSTANDARD";
      public static final String SHAREPOINTWAC = "SHAREPOINTWAC";
      public static final String EXCHANGE_S_ENTERPRISE = "EXCHANGE_S_ENTERPRISE";
      public static final String SWAY = "SWAY";
      public static final String DAYS_TO_EXPIRE = "DAYS_TO_EXPIRE";
      public static final String STATUS = "STATUS";
   }

   public static class OTHERMODELEXAMPLE {
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final String APP_OBJ_TYPE_ACTION_ID = "APP_OBJ_TYPE_ACTION_ID";
      public static final String NAME = "NAME";
   }
}
