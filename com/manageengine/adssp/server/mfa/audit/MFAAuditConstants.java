package com.manageengine.adssp.server.mfa.audit;

public interface MFAAuditConstants {
   int FAILURE_STATUS_TYPE = 0;
   int SUCCESS_STATUS_TYPE = 1;
   int USER_FAILURE_TYPE = 2;
   int AUTH_CONFIG_FAILURE_TYPE = 3;
   int MFA_ACCESS_INITIATED_TYPE = 4;
   int MFA_ACCESS_PARTIALLY_COMPLETED_TYPE = 5;
   int BLOCKING_NOT_CONSIDERED_USER_FAILURE_TYPE = 6;
   String SUCCESS_STATUS_MESSAGE = "adssp.common.text.success";
   String FAILURE_STATUS_MESSAGE = "adssp.common.text.failure";
   String INITIATED_STATUES_MESSAGE = "adssp.report.audit.mfa_initiated";
   String PARTIALLY_COMPLETED_STATUES_MESSAGE = "adssp.report.audit.mfa_partially_completed";
   String MFA_FAILURE_STATUES_MESSAGE = "adssp.report.audit.mfa_failed";
   String ENROLL = "Enroll";
   String DIS_ENROLL = "DisEnroll";
   String IDENTITY_VERIFICATION = "Identity Verification";
   String BACKUP_CODE_GEN = "Backup Code Generation";
   String BACKUP_CODE_VERIFICATION = "Backup Code Verification";
   String WINDOWS_AGENT = "WinAgent";
   String LINUX_AGENT = "LinuxAgent";
   String MAC_AGENT = "MACAgent";
   String VPN_AGENT = "RadiusApp_VPN";
   String ANDROID_MODE = "NApp_Android";
   String IOS_MODE = "NApp_IOS";
   String MOB_WEB_APP_MODE = "MWebApp";
   String DESKTOP = "Desktop";
   String PRODUCT_ENDPOINT = "PRODUCT";
   String MACHINE_ENDPOINT = "MACHINE";
   String VPN_ENDPOINT = "VPN";
   String OWA_ENDPOINT = "OWA";
   String SSO_APPLICATIONS = "SSO_APPLICATIONS";
   String DEFAULT_MODULE = "DEFAULT_MODULE";
   String MFA_ACCESS_MODULE_NAME = "MFA_ACCESS_MODULE_NAME";
   String RESET_PASSWORD = "RESET_PASSWORD";
   String UNLOCK_ACCOUNT = "UNLOCK_ACCOUNT";
   String LOGIN = "LOGIN";
   String ADMIN_AUTO_ENROLLMENT_CSV = "ADMIN_AUTO_ENROLLMENT_CSV";
   String ADMIN_AUTO_ENROLLMENT_DB = "ADMIN_AUTO_ENROLLMENT_DB";
   String SELF_ENROLLMENT = "SELF_ENROLLMENT";
   String SELF_DISENROLLMENT = "SELF_DISENROLLMENT";
   String ADMIN_ENROLLMENT_REPORT = "ADMIN_ENROLLMENT_REPORT";
   String ADMIN_DISENROLLMENT = "ADMIN_DISENROLLMENT";
   String SSP_MFA_ENDPOINT = "SSPMFAEndpoint";
   String ENDPOINT_ID = "ENDPOINT_ID";
   String ENDPOINT_NAME = "ENDPOINT_NAME";
   String MODULE_ID = "MODULE_ID";
   String ENDPOINT_MODULE_ID = "ENDPOINT_MODULE_ID";
   String ENROLLMENT_MODULE_ID = "ENROLLMENT_MODULE_ID";
   String MODULE_NAME = "MODULE_NAME";
   String MODULE_DISPLAY_NAME = "MODULE_DISPLAY_NAME";
   String ACCESS_MODE_DISPLAY_NAME = "ACCESS_MODE_DISPLAY_NAME";
   String ACCESS_MODE_NAME = "ACCESS_MODE_NAME";
   String SSP_MFA_AUDIT = "SSPMFAAudit";
   String SSP_MFA_ENROLLMENT_AUDIT = "SSPMFAEnrollmentAudit";
   String AUDIT_TYPE_ID = "AUDIT_TYPE_ID";
   String AUDIT_TYPE = "AUDIT_TYPE";
   String ACCESS_MODE_ID = "ACCESS_MODE_ID";
   String AUDIT_ID = "AUDIT_ID";
   String ACCESS_HOST_NAME = "ACCESS_HOST_NAME";
   String ACCESS_IP = "ACCESS_IP";
   String SSP_AUTHENTICATOR_AUDIT = "SSPAuthenticatorAudit";
   String AUTHENTICATOR_ID = "AUTHENTICATOR_ID";
   String BACKUP_CODE_USAGE_TYPE = "BACKUP_CODE_USAGE";
   String MFA_USAGE_TYPE = "MFA_USAGE";
   String MFA_ENROLLMENT_TYPE = "MFA_ENROLLMENT";
   String MFA_ACCESS_AUDIT_ID = "MFA_ACCESS_AUDIT_ID";
   String STATUS_TYPE = "STATUS_TYPE";
   String STATUS_MESSAGE = "STATUS_MESSAGE";
   String AUTHENTICATOR_CONFIG_NAME = "AUTHENTICATOR_CONFIG_NAME";
   String ENROLLMENT_AUDIT_TYPE_ID = "ENROLLMENT_AUDIT_TYPE_ID";
   String ENROLLMENT_ACCESS_MODE_ID = "ENROLLMENT_ACCESS_MODE_ID";
   String ENROLLMENT_AUDIT_MODULE_ID = "ENROLLMENT_AUDIT_MODULE_ID";
   String MFA_ENROLLMENT_AUDIT_TYPE_ID = "MFA_ENROLLMENT_AUDIT_TYPE_ID";
   String MFA_ENROLLMENT_MODULE_ID = "MFA_ENROLLMENT_MODULE_ID";
   String DIS_ENROLL_MODULE_NAME = "DIS_ENROLL_MODULE_NAME";
   String MIGRATE_IDVF_STATE = "MIGRATE_IDVF_STATE";
   String MIGRATE_IDVF_LAST_MIGRATED_TABLE_NAME = "MIGRATE_IDVF_LAST_MIGRATED_TABLE_NAME";
   String MIGRATE_IDVF_COMPLETED_AUDIT_ID = "MIGRATE_IDVF_COMPLETED_AUDIT_ID";

   public static enum MigrationProcessStatus {
      YET_TO_START("YET_TO_START"),
      STARTED("STARTED"),
      COMPLETED("COMPLETED");

      String statusMessage;

      private MigrationProcessStatus(String statusMessage) {
         this.statusMessage = statusMessage;
      }

      public String getStatusMessage() {
         return this.statusMessage;
      }
   }

   public static final class SSPAuthenticatorAudit {
      public static final String TABLE = "SSPAuthenticatorAudit";
      public static final String AUTH_AUDIT_ID = "AUTH_AUDIT_ID";
      public static final String AUDIT_ID = "AUDIT_ID";
      public static final String AUTHENTICATOR_ID = "AUTHENTICATOR_ID";
      public static final String AUTHENTICATOR_CONFIG_NAME = "AUTHENTICATOR_CONFIG_NAME";
      public static final String TIME = "TIME";
      public static final String ACCESS_MODE_ID = "ACCESS_MODE_ID";
      public static final String ACCESS_IP = "ACCESS_IP";
      public static final String ACCESS_HOST_NAME = "ACCESS_HOST_NAME";
      public static final String USER_AGENT = "USER_AGENT";
      public static final String STATUS_TYPE = "STATUS_TYPE";
      public static final String STATUS_MESSAGE = "STATUS_MESSAGE";
   }

   public static final class SSPMFAAccessMode {
      public static final String TABLE = "SSPMFAAccessMode";
      public static final String ACCESS_MODE_ID = "ACCESS_MODE_ID";
      public static final String ACCESS_MODE_NAME = "ACCESS_MODE_NAME";
      public static final String ACCESS_MODE_DISPLAY_NAME = "ACCESS_MODE_DISPLAY_NAME";
   }

   public static final class SSPMFAAuditTable {
      public static final String TABLE = "SSPMFAAudit";
      public static final String AUDIT_ID = "AUDIT_ID";
      public static final String NAME = "NAME";
      public static final String DOMAIN_NAME = "DOMAIN_NAME";
      public static final String POLICY_NAME = "POLICY_NAME";
      public static final String AUDIT_TYPE_ID = "AUDIT_TYPE_ID";
      public static final String ENDPOINT_MODULE_ID = "ENDPOINT_MODULE_ID";
      public static final String ACCESS_MODE_ID = "ACCESS_MODE_ID";
      public static final String TIME = "TIME";
      public static final String ACCESS_IP = "ACCESS_IP";
      public static final String ACCESS_HOST_NAME = "ACCESS_HOST_NAME";
      public static final String USER_AGENT = "USER_AGENT";
      public static final String STATUS_TYPE = "STATUS_TYPE";
      public static final String STATUS_MESSAGE = "STATUS_MESSAGE";
   }

   public static final class SSPMFAAuditType {
      public static final String TABLE = "SSPMFAAuditType";
      public static final String AUDIT_TYPE_ID = "AUDIT_TYPE_ID";
      public static final String AUDIT_TYPE = "AUDIT_TYPE";
      public static final String AUDIT_TYPE_DISPLAY_NAME = "AUDIT_TYPE_DISPLAY_NAME";
   }

   public static final class SSPMFAEndpointModule {
      public static final String TABLE = "SSPMFAEndpointModule";
      public static final String MODULE_ID = "MODULE_ID";
      public static final String MODULE_NAME = "MODULE_NAME";
      public static final String MODULE_DISPLAY_NAME = "MODULE_DISPLAY_NAME";
      public static final String ENDPOINT_ID = "ENDPOINT_ID";
   }

   public static final class SSPMFAEnrollmentAudit {
      public static final String TABLE = "SSPMFAEnrollmentAudit";
      public static final String AUDIT_ID = "AUDIT_ID";
      public static final String NAME = "NAME";
      public static final String DOMAIN_NAME = "DOMAIN_NAME";
      public static final String ENROLLED_BY = "ENROLLED_BY";
      public static final String ENROLLED_BY_DOMAIN_NAME = "ENROLLED_BY_DOMAIN_NAME";
      public static final String POLICY_NAME = "POLICY_NAME";
      public static final String AUDIT_TYPE_ID = "AUDIT_TYPE_ID";
      public static final String MODULE_ID = "MODULE_ID";
      public static final String AUTHENTICATOR_ID = "AUTHENTICATOR_ID";
      public static final String AUTHENTICATOR_CONFIG_NAME = "AUTHENTICATOR_CONFIG_NAME";
      public static final String ACCESS_MODE_ID = "ACCESS_MODE_ID";
      public static final String TIME = "TIME";
      public static final String ACCESS_IP = "ACCESS_IP";
      public static final String ACCESS_HOST_NAME = "ACCESS_HOST_NAME";
      public static final String USER_AGENT = "USER_AGENT";
      public static final String SCHEDULE_NAME = "SCHEDULE_NAME";
      public static final String STATUS_TYPE = "STATUS_TYPE";
      public static final String STATUS_MESSAGE = "STATUS_MESSAGE";
   }

   public static final class SSPMFAEnrollmentAuditModule {
      public static final String TABLE = "SSPMFAEnrollmentAuditModule";
      public static final String MODULE_ID = "MODULE_ID";
      public static final String MODULE_NAME = "MODULE_NAME";
      public static final String MODULE_DISPLAY_NAME = "MODULE_DISPLAY_NAME";
      public static final String ENDPOINT_ID = "ENDPOINT_ID";
   }
}
