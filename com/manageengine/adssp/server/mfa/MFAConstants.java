package com.manageengine.adssp.server.mfa;

import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import java.util.HashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public interface MFAConstants {
   String LOGIN_ID = "LOGIN_ID";
   String POLICY_ID = "POLICY_ID";
   String USER_LOGIN_ID = "USER_LOGIN_ID";
   String DOMAIN_USER_NAME = "DOMAIN_USER_NAME";
   String DOMAIN_NAME = "DOMAIN_NAME";
   String MACHINE_NAME = "MACHINE_NAME";
   String DOMAIN_DISPLAY_NAME = "DOMAIN_DISPLAY_NAME";
   String MFA_PROPS = "MFA_PROPS";
   String MFA_CLIENT_PROPS = "MFA_CLIENT_PROPS";
   String FACTOR_AUTH_FOR = "FACTOR_AUTH_FOR";
   String ANY_AUTH_FACT_VERIFIED = "ANY_AUTH_FACT_VERIFIED";
   String REDIRECT_TO = "REDIRECT_TO";
   String REDIRECT_TO_QUERY_PARAMS = "REDIRECT_TO_QUERY_PARAMS";
   String IS_FORM_SUBMIT = "IS_FORM_SUBMIT";
   String ERROR_API = "ERROR_API";
   String LOCALE = "LOCALE";
   String REDIRECT_ENROLL_URL = "REDIRECT_ENROLL_URL";
   String AUTH_FACTOR_TOKEN = "AUTH_FACTOR_TOKEN";
   String VERIFIED_FACTORS = "VERIFIED_FACTORS";
   String AUTHENTICATOR_ID = "AUTHENTICATOR_ID";
   String AUTHENTICATOR_NAME = "AUTHENTICATOR_NAME";
   String CURR_AUTH_PRIORITY = "CURR_AUTH_PRIORITY";
   String TIME = "TIME";
   String RESET = "RESET";
   String UNLOCK = "UNLOCK";
   String TWO_FACTOR = "TWOFACTOR";
   int VPN_SECURE_LINK = 2;
   int VPN_NATIVE_MODE = 1;
   String SHOW_DOMAIN_INFO = "SHOW_DOMAIN_INFO";
   String USER_WELCOME_NAME = "WELCOME_NAME";
   String CONFIG_ID = "CONFIG_ID";
   String MFA = "MFA";
   String ENROLLMENT = "ENROLLMENT";
   String VERIFICATION_CODE_LENGTH = "VERIFICATION_CODE_LENGTH";
   String MAIL = "MAIL";
   String MOBILE = "MOBILE";
   String ENROLLMENT_STATUS_UPDATE_SCHEDULER = "EnrollmentStatusUpdateScheduler";
   String DENY_DUPLICATE_EMAILID_ENROLLMENT = "DENY_DUPLICATE_EMAILID_ENROLLMENT";
   String DENY_DUPLICATE_MOBILENO_ENROLLMENT = "DENY_DUPLICATE_MOBILENO_ENROLLMENT";
   String CHOOSE_AUTH_COMPONENT = "authenticators/choose-authenticator";
   String FIDO_ENROLL_COMPONENT = "enroll-components/fido-enrollment";
   String SSP_MS_AUTH_TABLE = "SSPMicrosoftAuthenticator";
   String SSP_ZOHO_ONE_AUTH_TABLE = "SSPZohoOneAuthenticator";
   String SSP_CUSTOM_TOTP_AUTH_TABLE = "SSPCustomTOTPEnrollment";
   String SSP_AUTH_CONFIG_VS_POLICIES = "SSPAuthConfigVsPolicies";
   String SSP_CLAIMED_OTP_BUFFER = "SSPClaimedOTPBuffer";
   String SSP_VC_ENROLLMENT_TABLE = "SSPVerificationCodeEnrollment";
   String IS_LOCAL_USER_MFA = "IS_LOCAL_USER_MFA";
   String HIDE_CAPTCHA_EUL = "HIDE_CAPTCHA_EUL";
   Long CHOOSE_VERIFICATION_PAGE_CAPTCHA_BIT = 1L;
   Long BACKUP_CODE_VERIFICATION_PAGE_CAPTCHA_BIT = 2048L;
   String CHOOSE_VERIFICATION_PAGE = "CHOOSE_VERIFICATION_PAGE";
   String SQA_AUTHENTICATOR = "SQA_AUTHENTICATOR";
   String VC_AUTHENTICATIOR_PAGE = "VC_AUTHENTICATOR_PAGE";
   String RSA_AUTHENTICATIOR = "RSA_AUTHENTICATOR";
   String RADIUS_AUTHENTICATIOR = "RADIUS_AUTHENTICATOR";
   String TOTP_AUTHENTICATIOR = "TOTP_AUTHENTICATOR";
   String AD_SQA_AUTHENTICATIOR = "ADSQA_AUTHENTICATOR";
   String MICROSOFT_AUTHENTICATIOR = "MICROSOFT_AUTHENTICATOR";
   String ZOHO_ONE_AUTH_AUTHENTICATOR = "ZOHO_ONE_AUTH_AUTHENTICATOR";
   String BACKUP_CODE_VERIFICATION_AUTHENTICATOR = "BACKUP_CODE_VERIFICATION_AUTHENTICATOR";
   String CUSTOM_TOTP_AUTHENTICATIOR = "CUSTOM_TOTP_AUTHENTICATOR";
   String AZURE_NPS_MFA_AUTHENTICATIOR = "AZURE_NPS_MFA_AUTHENTICATOR";
   String ZOHOONEAUTH_AUTHENTICATOR = "ZohoOneAuthenticator";
   String FIDO_AUTHENTICATOR = "FIDO_AUTHENTICATOR";
   String SMARTCARD_AUTHENTICATOR = "SMARTCARD_AUTHENTICATOR";
   String VC_OTP_ATTEMPT_THRESHOLD_REACHED = "VC_OTP_ATTEMPT_THRESHOLD_REACHED";
   int VC_OTP_BAD_ATTEMPTS_THRESHOLD = 100;
   String ACTION_TYPE = "ACTION_TYPE";
   String AUTH_CONFIG_ID = "AUTH_CONFIG_ID";
   int ENROLL_ACTION = 1;
   int DIS_ENROLL_ACTION = 2;
   String WIN_TFA_PARAM = "isWinLogTFA";
   String MAC_TFA_PARAM = "isMACLogonTFA";
   String LINUX_TFA_PARAM = "isLinuxLogonTFA";
   String OWA_TFA_PARAM = "isOWALogonTFA";
   String OWA_HOST_NAME = "parent";
   String SYSTEM_MFA_KEY_PARAM = "key";
   String SYSTEM_MFA_USERNAME_PARAM = "userName";
   String SYSTEM_MFA_DOMAIN_PARAM = "domainName";
   String SYSTEM_MFA_USER_HASH_PARAM = "userhash";
   String SYSTEM_MFA_USER_PASSWORD_PARAM = "password";
   String SYSTEM_TYPE_WINDOWS = "Windows";
   String SYSTEM_TYPE_MAC = "macOS";
   String SYSTEM_TYPE_LINUX = "Linux";
   String SYSTEM_MFA_WINDOWS_UAC = "UAC";
   String SYSTEM_MFA_WINDOWS_UNLOCK = "UNLOCK";
   String SYSTEM_MFA_WINDOWS_RDP = "RDP";
   String SYSTEM_MFA_WINDOWS_RDP_CLIENT = "RDP_CLIENT";
   String SYSTEM_MFA_TYPE = "SYSTEM_MFA_TYPE";
   String IS_LOGON_AGENT_DEPRECATED_API = "IS_LOGON_AGENT_DEPRECATED_API";
   String SYSTEM_TYPE_OWA = "OWA";
   String IS_SYSTEM_MFA = "IS_SYSTEM_MFA";
   String IS_RADIUS_MFA = "IS_RADIUS_MFA";
   String SYSTEM_MFA_DEFAULT_EXPIRE_TIME = "SYSTEM_MFA_DEFAULT_EXPIRE_TIME";
   String SYSTEM_MFA_MACHINE_NAME = "machineName";
   String SYSTEM_MFA_MACHINE_DOMAIN_NAME = "machineDomainName";
   String SYSTEM_MFA_RESULT = "SYSTEM_MFA_RESULT";
   String SYSTEM_MFA_STATUS = "SYSTEM_MFA_STATUS";
   String SYSTEM_MFA_KEY = "SYSTEM_MFA_KEY";
   String MFA_USAGE_SCENARIO = "machineMFAUsageScenario";
   String SYSTEM_MFA_ERROR_MSG = "SYSTEM_MFA_ERROR_MSG";
   String SYSTEM_MFA_SUCCESS = "SUCCESS";
   String SYSTEM_MFA_FAILURE = "FAILURE";
   String OFFLINE_ENROLLMENT_DATA_ACCESS_TOKEN = "OFFLINE_ENROLLMENT_DATA_ACCESS_TOKEN";
   String WINLOGON_AUDIT_KEY = "adssp.reports.audit_report.user_attempts.type_windows_login_text";
   String WIN_UNLOCK_AUDIT_KEY = "adssp.reports.audit_report.user_attempts.type_windows_unlock_text";
   String WIN_UAC_AUDIT_KEY = "adssp.reports.audit_report.user_attempts.type_windows_uac_text";
   String WIN_RDP_AUDIT_KEY = "adssp.reports.audit_report.user_attempts.type_windows_rdp_text";
   String WIN_RDP_CLIENT_AUDIT_KEY = "adssp.reports.audit_report.user_attempts.type_windows_rdp_client_text";
   String MACLOGON_AUDIT_KEY = "adssp.reports.audit_report.user_attempts.type_mac_login_text";
   String LINUXLOGON_AUDIT_KEY = "adssp.reports.audit_report.user_attempts.type_linux_login_text";
   String OWALOGON_AUDIT_KEY = "adssp.reports.audit_report.user_attempts.type_owa_login_text";
   String[] AUTH_COMPONENTS = new String[]{
      "authenticators/sqa-authenticator",
      "authenticators/mail-authenticator",
      "authenticators/sms-authenticator",
      "authenticators/google-authenticator",
      "authenticators/microsoft-authenticator",
      "authenticators/zoho-one-auth-authenticator",
      "authenticators/duo-authenticator",
      "authenticators/rsa-authenticator",
      "authenticators/radius-authenticator",
      "authenticators/verify-qa",
      "authenticators/yubikey-authenticator",
      "authenticators/backup-verificationcode-authenticator",
      "authenticators/custom-totp-auth-authenticator",
      "authenticators/ad-authenticator",
      "authenticators/fido-authenticator"
   };
   String[] AUTH_PAGES = new String[]{
      "/jsp/mobile/mapp/passwordselfservice/accounts/SecurityQA.jsp",
      "/jsp/mobile/mapp/passwordselfservice/accounts/ChooseRecipient.jsp",
      "/jsp/mobile/mapp/passwordselfservice/accounts/ChooseRecipient.jsp",
      "/jsp/mobile/mapp/passwordselfservice/accounts/MobileAuthCode.jsp",
      "/jsp/mobile/mapp/passwordselfservice/accounts/MicrosoftAuthenticator.jsp",
      "/jsp/mobile/mapp/passwordselfservice/accounts/ZohoOneAuthenticator.jsp",
      "/jsp/mobile/mapp/passwordselfservice/accounts/DuoAuthenticator.jsp",
      "/jsp/mobile/mapp/passwordselfservice/accounts/RSAAuthenticator.jsp",
      "/jsp/mobile/mapp/passwordselfservice/accounts/RADIUSAuthenticator.jsp",
      "/jsp/mobile/mapp/passwordselfservice/accounts/ADSecurityQA.jsp",
      "/jsp/mobile/mapp/passwordselfservice/accounts/YubikeyAuthenticator.jsp",
      "/jsp/mobile/mapp/passwordselfservice/accounts/BackupVerificationCode.jsp",
      "/jsp/mobile/mapp/passwordselfservice/accounts/CustomTOTPAuthenticator.jsp",
      "/jsp/mobile/mapp/passwordselfservice/accounts/ADAuthenticator.jsp",
      "/jsp/mobile/mapp/passwordselfservice/accounts/FIDOAuthenticator.jsp"
   };
   String SSP_PARENT_AUTH_TABLE = "SSPAuthenticators";
   String SSP_ENROLLMENT_TABLE = "SSPEnrollmentSettings";
   String SSP_TFA_TABLE = "SSPTFAVerificationsSettings";
   String SSP_MFA_TABLE = "SSPMFASettings";
   String WIN_TFA_TABLE = "SSPWinTFAVerificationsSettings";
   String OWA_MFA_TABLE = "SSPOWAMFAVerificationsSettings";
   String SSO_APPS_MFA_TABLE = "SSPSSOAppsMFAVerificationsSettings";
   String OFFLINE_MACHINE_MFA_TABLE = "SSPOfflineMFAVerificationsSettings";
   String QA_AUTHENTICATOR = "SecurityQA";
   String MAIL_AUTHENTICATOR = "Mail Authentication";
   String GOOGLE_AUTHENTICATOR = "Mobile Authenticator";
   String DUO_AUTHENTICATOR = "Duo Authenticator";
   String RSA_AUTHENTICATOR = "RSA";
   int RSA_SDK_INTEGRATION = 1;
   int RSA_API_INTEGRATION = 2;
   String RADIUS_AUTHENTICATOR = "RADIUS";
   String PUSH_AUTHENTICATOR = "PUSH_NOTIFICATION_AUTH";
   String FINGERPRINT_AUTHENTICATOR = "FINGER_PRINT_AUTH";
   String QR_AUTHENTICATOR = "QR_CODE_AUTH";
   String TOTP_AUTHENTICATOR = "TOTP_AUTH";
   String SAML_AUTHENTICATOR = "SAML_IDP_AUTH";
   String AD_SQA_AUTHENTICATOR = "ADSecurityQA";
   String SMS_AUTHENTICATOR = "VerifyCodeSMS";
   String MS_AUTHENTICATOR = "MSAuthenticator";
   String YUBIKEY_AUTHENTICATOR = "YUBIKEY_AUTHENTICATOR";
   String CUSTOM_TOTP_AUTHENTICATOR = "CustomTOTPAuthenticator";
   String AZURE_NPS_MFA_AUTHENTICATOR = "AzureNPSMFA";
   String BACKUP_CODE_TFA_AUDIT_TYPE = "adssp.reports.audit_report.user_attempts.type_backup_code_login_text";
   String SUPRESS_MFA_BACKUP_FAILURE_AUDIT = "SUPRESS_MFA_BACKUP_FAILURE_AUDIT";
   String REMOVE = "REMOVE";
   String SUCCESS = "SUCCESS";
   String MACHINE_MFA_USAGE_SCENARIO = "MACHINE_MFA_USAGE_SCENARIO_MASK";
   String MACHINE_MFA_ENFORCE_ACTION = "MFA ENFORCE";
   String MACHINE_MFA_EXEMPT_ACTION = "MFA EXEMPT";
   String IS_MFA_ENFORCED = "IS_MFA_ENFORCED";
   String MFA_INSUFFICIENT_PRODUCT_LICENSE = "INSUFFICIENT_PRODUCT_LICENSE";
   String MFA_INSUFFICIENT_USER_LICENSE = "INSUFFICIENT_USER_LICENSE";
   String MFA_NOT_CONFIGURED = "MFA_NOT_CONFIGURED";
   String MFA_NOT_ENABLED_FOR_USAGE_SCENARIO = "MFA_NOT_ENABLED_FOR_USAGE_SCENARIO";
   String MFA_ACCOUNT_RESTRICTED = "ACCOUNT_RESTRICTED";
   String MFA_ACCOUNT_BLOCKED = "adssp.security.que.rp.ua.page.account.blocked";
   String ACCOUNT_BLOCKED_STATE_MSG = "adssp.security.que.rp.ua.page.account.blocked_state";
   String ACCOUNT_BLOCKED = "ACCOUNT_BLOCKED";
   String MFA_AD_UNREACHABLE = "AD_UNREACHABLE";
   String MFA_MACHINE_TRUSTED = "MACHINE_TRUSTED";
   String MFA_UNEXPECTED_ERROR = "UNEXPECTED_ERROR";
   String MFA_OFFLINE_DATA_ACCESS_TOKEN_EXPIRED = "DATA_ACCESS_TOKEN_EXPIRED";
   String EMFA_LICENSE_LIMIT_EXCEEDED = "EMFA_LICENSE_LIMIT_EXCEEDED";
   String EMFA_ADDON_NOT_PURCHASED = "EMFA_ADDON_NOT_PURCHASED";
   String EMFA_SCENARIO_INSUFFICIENT_LICENSE = "EMFA_SCENARIO_INSUFFICIENT_LICENSE";
   String IS_DEPRECATED_LOGON_AGENT = "isDeprecatedLogonAgent";
   String ERROR_TYPE_PARAM = "errorType";
   String MFA_TYPE_PARAM = "mfaType";
   String PRODUCT_ENDPOINT = "PRODUCT";
   String MACHINE_ENDPOINT = "MACHINE";
   String VPN_ENDPOINT = "VPN";
   String OWA_ENDPOINT = "OWA";
   String SSO_APPLICATIONS = "SSO_APPLICATIONS";
   String DEFAULT_MODULE = "DEFAULT_MODULE";
   String RESET_PASSWORD = "RESET_PASSWORD";
   String UNLOCK_ACCOUNT = "UNLOCK_ACCOUNT";
   String LOGIN = "LOGIN";
   String LOGON = "LOGON";
   String OFFLINE_LOGIN = "OFFLINE_LOGIN";
   String PASSWORD_FAILURE = "adssp.configuration.mfa.endpoint.vpn_mfa.arch_diag.label.primary_auth";
   String ENROLLMENT_FAILURE = "adssp.configuration.module.enrollment";
   String MFA_FAILURE = "adssp.general.mfa_failure";
   Integer MFA_BITVALUE = MFAConstants.BlockingModule.RP_MFA.getBitValue()
      + MFAConstants.BlockingModule.UA_MFA.getBitValue()
      + MFAConstants.BlockingModule.PORTAL_LOGIN_MFA.getBitValue()
      + MFAConstants.BlockingModule.CLOUD_APPLICATION_MFA.getBitValue()
      + MFAConstants.BlockingModule.EPMACHINE_MFA.getBitValue()
      + MFAConstants.BlockingModule.EPVPN_MFA.getBitValue()
      + MFAConstants.BlockingModule.EPOWA_MFA.getBitValue();
   String RESET_PASSWORD_MFA = "adssp.selfservice.enrollment.configured_modes.password_reset";
   String UNLOCK_MFA = "adssp.selfservice.enrollment.configured_modes.unlock_account";
   String APPLICATION_LOGIN_MFA = "adssp.configuration.mfa.endpoint.vpn_mfa.arch_diag.label.application_login";
   String SSO_LOGIN_MFA = "adssp.domain_user.link_acc.sso.link";
   String MACHINE_LOGIN_MFA = "adssp.admin.policies.gina_install.module_windows_tfa";
   String VPN_MFA = "adssp.configuration.mfa.endpoint.vpn_mfa.module_name";
   String OWA_MFA = "adssp.configuration.mfa.endpoint.owa_mfa.module_name";
   String MACHINE_PASSWORD_MFA = "adssp.configuration.mfa.endpoint.machine_password.module_name";
   String ATTEMPT_REACHED = "ATTEMPT_REACHED";
   String SSPBLOCKING_TABLE = "SSPBlocking";
   String BLOCKING_DURATION = "BLOCKING_DURATION";
   String UNBLOCK_MODE = "UNBLOCK_MODE";
   String BLOCKING_DISABLED_MODULES_BIT_MASK = "BLOCKING_DISABLED_MODULES_BIT_MASK";
   Integer TIMEOUT_UNBLOCK = 1;
   Integer ADMIN_UNBLOCK = 2;
   String RESET_ATTEMPTS = "RESET_ATTEMPTS";
   String MAX_ATTEMPTS = "MAX_ATTEMPTS";
   String SSPUSERPROPERTYMAP_TABLE = "SSPUserPropertyMap";
   String BLOCKING_STATUS = "BLOCKING_STATUS";
   String BLOCKED_DURING = "BLOCKED_DURING";
   String INVALID_ANS_TIME = "INVALID_ANS_TIME";
   String INVALID_ANS_COUNT = "INVALID_ANS_COUNT";
   HashMap<String, String> MFA_ERROR_CODES_MAP = new HashMap<>(
      Stream.of(
            new String[]{"INSUFFICIENT_USER_LICENSE", "MFA-011"},
            new String[]{"MFA_NOT_CONFIGURED", "MFA-012"},
            new String[]{"ACCOUNT_RESTRICTED", "MFA-013"},
            new String[]{"INSUFFICIENT_PRODUCT_LICENSE", "MFA-021"},
            new String[]{"AD_UNREACHABLE", "MFA-022"},
            new String[]{"MACHINE_TRUSTED", "MFA-014"},
            new String[]{"UNEXPECTED_ERROR", "MFA-015"},
            new String[]{"DATA_ACCESS_TOKEN_EXPIRED", "MFA-016"},
            new String[]{"EMFA_SCENARIO_INSUFFICIENT_LICENSE", "MFA-023"}
         )
         .collect(Collectors.toMap(data -> {
            return (String)data[0];
         }, data -> {
            return (String)data[1];
         }))
   );

   public static enum BlockingModule {
      NONE(0),
      RP_MFA(1),
      UA_MFA(2),
      PORTAL_LOGIN_MFA(4),
      CLOUD_APPLICATION_MFA(8),
      EPMACHINE_MFA(16),
      EPVPN_MFA(32),
      EPOWA_MFA(64),
      PASSWORD_AUTHENTICATION(128),
      ENROLLMENT(256);

      private final Integer bitValue;

      private BlockingModule(Integer moduleBitValue) {
         this.bitValue = moduleBitValue;
      }

      public Integer getBitValue() {
         return this.bitValue;
      }
   }

   public static final class MFAAccessModule {
      public static final int RESET_MODULE_ID = MFAUtil.getMFAAccessModuleId("RESET_PASSWORD", "PRODUCT");
      public static final int UNLOCK_MODULE_ID = MFAUtil.getMFAAccessModuleId("UNLOCK_ACCOUNT", "PRODUCT");
      public static final int PRODUCT_LOGIN_MODULE_ID = MFAUtil.getMFAAccessModuleId("LOGIN", "PRODUCT");
      public static final int SSO_LOGIN_MODULE_ID = MFAUtil.getMFAAccessModuleId("LOGIN", "SSO_APPLICATIONS");
      public static final int MACHINE_LOGIN_MODULE_ID = MFAUtil.getMFAAccessModuleId("LOGON", "MACHINE");
      public static final int OWA_LOGIN_MODULE_ID = MFAUtil.getMFAAccessModuleId("LOGIN", "OWA");
      public static final int VPN_LOGIN_MODULE_ID = MFAUtil.getMFAAccessModuleId("LOGIN", "VPN");
      public static final int OFFLINE_LOGIN_MODULE_ID = MFAUtil.getMFAAccessModuleId("OFFLINE_LOGIN", "MACHINE");
   }

   public static enum MachineMFAUsageScenario {
      LOGON(1),
      UNLOCK(2),
      RDP(4),
      UAC(8),
      RDP_CLIENT(16);

      private final int mfaBitValue;

      private MachineMFAUsageScenario(int mfaBitValue) {
         this.mfaBitValue = mfaBitValue;
      }

      public int getBitValue() {
         return this.mfaBitValue;
      }
   }

   public static class PolicyNotificationsTable {
      public static final String NOTIFICATION_ID = "NOTIFICATION_ID";
      public static final String NOTIFICATION_TYPE = "NOTIFICATION_TYPE";
      public static final String SUBJECT = "SUBJECT";
      public static final String MAIL_CONTENT = "MAIL_CONTENT";
      public static final String SEND_VIA = "SEND_VIA";
      public static final String ENABLED = "ENABLED";
   }

   public static final class SSPMFAEndpoint {
      public static final String TABLE = "SSPMFAEndpoint";
      public static final String ENDPOINT_ID = "ENDPOINT_ID";
      public static final String ENDPOINT_NAME = "ENDPOINT_NAME";
   }

   public static final class SSPMFAEndpointModule {
      public static final String TABLE = "SSPMFAEndpointModule";
      public static final String MODULE_ID = "MODULE_ID";
      public static final String MODULE_NAME = "MODULE_NAME";
      public static final String MODULE_DISPLAY_NAME = "MODULE_DISPLAY_NAME";
      public static final String ENDPOINT_ID = "ENDPOINT_ID";
   }
}
