package com.manageengine.idmf.fw.api.json;

public class IDMResources {
   public static enum ResourceType {
      DIRECTORY("directory", "DIRECTORY_NAME"),
      DIRECTORY_USER("directory-user"),
      ZOHO_DIRECTORY_USER("universal-directory-users"),
      ZOHO_DIRECTORY_GROUP("universal-directory-groups"),
      LICENSED_USER("licensed-user"),
      LICENSE_ALERT_DETAIL("license-alert-detail"),
      IAM_APP_TEMPLATE("iam-app-template"),
      IAM_APP_CATEGORY("iam-app-category"),
      IAM_APP("iam-app"),
      IDM_APP("idmapp"),
      IDM_APP_MODULE("idmapp-module"),
      IDM_APP_CONFIGURATION("idmapp-configuration"),
      IDM_APP_CATEGORY("idmapp-category"),
      IDM_APP_ACC_LINKING("idmapp-account-linking"),
      IDM_APP_SSO_CONFIGURATION("idmapp-sso-configuration"),
      IDM_APP_OAUTH_CONFIGURATION("idmapp-oauth-configuration"),
      IDM_APP_ADV_CONFIGURATION("idmapp-advanced-configuration"),
      IDM_APP_USER_PROVISIONING("idmapp-user-provisioning"),
      REPORT("report"),
      REPORT_GROUP("report-group"),
      REPORT_INPUT("report-input"),
      REPORT_FIELD("report-field"),
      DIRECTORY_TYPE("directory-type"),
      AZURE_AUTH_TOKEN("azure-auth-token"),
      GSUITE_AUTH_TOKEN("gsuite-auth-token"),
      SALESFORCE_AUTH_TOKEN("salesforce-auth-token"),
      ZENDESK_AUTH_TOKEN("zendesk-auth-token"),
      SLACK_AUTH_TOKEN("slack-auth-token"),
      SYNCED_USER("synced-user"),
      AZURE_DOMAIN("azure-domain"),
      GSUITE_DOMAIN("gsuite-domain"),
      ACTIVE_DIRECTORY_DOMAIN("active-directory-domain"),
      AZURE_USERS("azure-users"),
      GSUITE_USERS("gsuite-users"),
      SALESFORCE_USERS("salesforce-users"),
      SLACK_USERS("slack-users"),
      ZENDESK_USERS("zendesk-users"),
      ZOHO_USERS("zoho-users"),
      ACTIVE_DIRECTORY_USERS("active-directory-users"),
      MANAGE_AZURE_USERS("manage-azure-directory-users"),
      MANAGE_GSUITE_USERS("manage-gsuite-directory-users"),
      MANAGE_SALESFORCE_USERS("manage-salesforce-users"),
      MANAGE_SLACK_USERS("manage-slack-users"),
      MANAGE_ZENDESK_USERS("manage-zendesk-users"),
      MANAGE_ZOHO_USERS("manage-zoho-directory-users"),
      MANAGE_ACTIVE_DIRECTORY_USERS("manage-active-directory-users"),
      AGENT_LIST("agent-list"),
      APPLICATION_ACCESS_EVENT("application-access-event"),
      ADMIN_AUDIT_EVENT("admin-audit-event"),
      USER_LOGON_ACTIVITY("user-logon-activity"),
      LOGON_FAILURE("logon-failure"),
      LOGON_FAILURE_BASEDON_USER("logon-failure-basedon-user"),
      LOGON_ACTIVITY_BASEDON_IPADDRESS("logon-activity-basedon-ipaddress"),
      LOGON_ACTIVITY_BASEDON_DIRECTORY("logon-activity-basedon-directory"),
      LOGON_FAILURE_BAD_PASSWORD("logon-failure-bad-password"),
      LOGON_FAILURE_OAUTH_GRANT("logon-failure-oauth-grant"),
      INACTIVE_USER_REPORT("inactive-user"),
      SUSPENDED_USER_REPORT("disabled-user"),
      NEW_USER_REPORT("new-user"),
      DELETED_USER_REPORT("deleted-user"),
      APPLICATION_ASSIGNMENT_REPORT("assigned-application"),
      SAML_APP("saml-app"),
      IDM_AUTHNETICATION("idm-authentication"),
      IDM_AUTHENTICATOR_DETAIL("idm-authenticator-detail"),
      USER("user", "DISPLAY_NAME"),
      EXPORT("export-report"),
      LAYOUT("dashboard-layout"),
      TAB("dashboard-tab"),
      CONTAINER("dashboard-container"),
      IDM_AUTHENTICATOR("idm-authenticator"),
      COMPONENT("dashboard-component"),
      CHART("chart"),
      I18N_KEY("idm-prop-keys"),
      IDM_APP_USERS("idmapp-user-detail"),
      IDM_APP_POLICY_DETAILS("idmapp-policy-detail"),
      IDM_APP_GROUP_DETAILS("idmapp-group-detail"),
      IDM_APP_ASSIGMENT_MODULE("idmapp-assignment-module"),
      IDM_USER_CONFIG_APP("idm-userconfig-app"),
      CAP_MODEL("conditional-access/access-policy"),
      CA_FACTORS_MODEL("conditional-access/access-factors"),
      CA_FEATURES_MODEL("conditional-access/access-feature"),
      CAP_GENERAL_DETAILS("conditional-access/access-general-detail"),
      MFA_BACKUP_VERIFICATION_CODE("mfa/backup-verification-code");

      private final String resType;
      private final String dbName;
      private final String dbColumn;
      private final String dbCriteriaColumn;
      private final String dbCriteriaValue;
      private final String clientValueKey;

      private ResourceType(String resourceType) {
         this.resType = resourceType;
         this.dbName = null;
         this.dbColumn = null;
         this.dbCriteriaColumn = null;
         this.clientValueKey = null;
         this.dbCriteriaValue = null;
      }

      private ResourceType(String resourceType, String dbName, String dbColumn, String dbCriteriaColumn, String dbCriteriaValue) {
         this.resType = resourceType;
         this.dbName = dbName;
         this.dbColumn = dbColumn;
         this.dbCriteriaColumn = dbCriteriaColumn;
         this.dbCriteriaValue = dbCriteriaValue;
         this.clientValueKey = null;
      }

      private ResourceType(String resourceType, String dbName, String dbColumn, String dbCriteriaColumn, String dbCriteriaValue, String clientValueKey) {
         this.resType = resourceType;
         this.dbName = dbName;
         this.dbColumn = dbColumn;
         this.dbCriteriaColumn = dbCriteriaColumn;
         this.clientValueKey = clientValueKey;
         this.dbCriteriaValue = dbCriteriaValue;
      }

      private ResourceType(String resourceType, String clientValueKey) {
         this.resType = resourceType;
         this.clientValueKey = clientValueKey;
         this.dbColumn = null;
         this.dbCriteriaColumn = null;
         this.dbName = null;
         this.dbCriteriaValue = null;
      }

      public String getResType() {
         return this.resType;
      }

      public String getDBName() {
         return this.dbName;
      }

      public String getDBColumn() {
         return this.dbColumn;
      }

      public String getDBCriteriaColumn() {
         return this.dbCriteriaColumn;
      }

      public String getDBCriteriaValue() {
         return this.dbCriteriaValue;
      }

      public String getClientValueKey() {
         return this.clientValueKey;
      }
   }
}
