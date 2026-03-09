package com.manageengine.ads.fw.common.credentials;

public class TableNameConstants {
   public static final String CREDENTIAL_TYPE = "TYPE";

   public static final class ADSAuthCredentialTypes {
      public static final String TABLE = "ADSAuthCredentialTypes";
      public static final String AUTH_TYPE_ID = "AUTH_TYPE_ID";
      public static final String HANDLER_CLASS = "HANDLER_CLASS";
      public static final String CONFIG_TABLE_NAME = "CONFIG_TABLE_NAME";
      public static final String AUTH_TYPE_NAME = "AUTH_TYPE_NAME";
   }

   public static final class ADSAuthCredentials {
      public static final String TABLE = "ADSAuthCredentials";
      public static final String AUTH_TYPE_ID = "AUTH_TYPE_ID";
      public static final String AUTH_CREDENTIAL_ID = "AUTH_CREDENTIAL_ID";
      public static final String AUTH_CREDENTIAL_NAME = "AUTH_CREDENTIAL_NAME";
      public static final String LINK_NAME = "LINK_NAME";
      public static final String DESCRIPTION = "DESCRIPTION";
      public static final String AUTH_CREDENTIAL_STATUS = "AUTH_CREDENTIAL_STATUS";
      public static final String IS_CREDENTIAL_ROTATABLE = "IS_CREDENTIAL_ROTATABLE";
      public static final String IS_VISIBLE = "IS_VISIBLE";
      public static final String LAST_UPDATED_TIME = "LAST_UPDATED_TIME";
      public static final String VALIDITY = "VALIDITY";
   }

   public static class ADSBasicAuthCredentials {
      public static final String TABLE = "ADSBasicAuthCredentials";
      public static final String AUTH_CREDENTIAL_ID = "AUTH_CREDENTIAL_ID";
      public static final String PASSWORD = "PASSWORD";
      public static final String USERNAME = "USERNAME";
   }

   public static final class ADSCredentialConsumers {
      public static final String TABLE = "ADSCredentialConsumers";
      public static final String CONSUMER_ID = "CONSUMER_ID";
      public static final String CONSUMER_NAME = "CONSUMER_NAME";
      public static final String CONSUMER_CREDENTIAL_IMPL = "CONSUMER_CREDENTIAL_IMPL";
   }

   public static final class ADSCredentialPermissionList {
      public static final String TABLE = "ADSCredentialPermissionList";
      public static final String PERMISSION_LIST_ID = "PERMISSION_LIST_ID";
      public static final String PERMISSION_NAME = "PERMISSION_NAME";
      public static final String PERMISSION_TYPE = "PERMISSION_TYPE";
   }

   public static final class ADSCredentialTFABuffer {
      public static final String TABLE = "ADSCredentialTFABuffer";
      public static final String TFA_BUFFER_ID = "TFA_BUFFER_ID";
      public static final String TFA_PROPS = "TFA_PROPS";
      public static final String TFA_REQUEST_STATUS = "TFA_REQUEST_STATUS";
      public static final String TFA_REQUEST_RESULT = "TFA_REQUEST_RESULT";
   }

   public static final class ADSCredentialTFAVerification {
      public static final String TABLE = "ADSCredentialTFAVerification";
      public static final String TFA_AUTH_ID = "TFA_AUTH_ID";
      public static final String TFA_AUTH_NAME = "TFA_AUTH_NAME";
      public static final String TFA_AUTH_IMPL = "TFA_AUTH_IMPL";
   }

   public static final class ADSCredentialValidatorRule {
      public static final String TABLE = "ADSCredentialValidatorRule";
      public static final String CREDENTIAL_VALIDATOR_ID = "CREDENTIAL_VALIDATOR_ID";
      public static final String CREDENTIAL_VALIDATOR_NAME = "CREDENTIAL_VALIDATOR_NAME";
      public static final String PERMISSION_VALIDATOR_IMPL = "PERMISSION_VALIDATOR_IMPL";
      public static final String PERMISSION_RULE = "PERMISSION_RULE";
   }

   public static final class ADSCredentialValidatorVSPermissionList {
      public static final String TABLE = "ADSCredentialValidatorVSPermissionList";
      public static final String VALIDATOR_PERMISSION_MAPPING_ID = "VALIDATOR_PERMISSION_MAPPING_ID";
      public static final String PERMISSION_LIST_ID = "PERMISSION_LIST_ID";
      public static final String CREDENTIAL_VALIDATOR_ID = "CREDENTIAL_VALIDATOR_ID";
   }

   public static final class ADSCredentials {
      public static final String TABLE = "ADSCredentials";
      public static final String CREDENTIAL_ID = "CREDENTIAL_ID";
      public static final String USER_NAME = "USER_NAME";
      public static final String PASSWORD = "PASSWORD";
      public static final String DOMAIN_NAME = "DOMAIN_NAME";
   }

   public static final class ADSCredentialsOauthClientDetails {
      public static final String TABLE = "ADSCredentialsOauthClientDetails";
      public static final String OAUTH_CREDENTIAL_CLIENT_ID = "OAUTH_CREDENTIAL_CLIENT_ID";
      public static final String CLIENT_ID = "CLIENT_ID";
      public static final String CLIENT_SECRET = "CLIENT_SECRET";
      public static final String IS_CUSTOM = "IS_CUSTOM";
      public static final String GRANT_TYPE = "GRANT_TYPE";
      public static final String CLIENT_AUTHENTICATION = "CLIENT_AUTHENTICATION";
   }

   public static final class ADSCredentialsOauthClientState {
      public static final String TABLE = "ADSCredentialsOauthClientState";
      public static final String STATE = "STATE";
      public static final String STATE_ID = "STATE_ID";
      public static final String TIMESTAMP = "TIMESTAMP";
      public static final String IS_AUTHORIZED = "IS_AUTHORIZED";
      public static final String AUTH_DETAILS = "AUTH_DETAILS";
      public static final String OAUTH_CREDENTIAL_CLIENT_ID = "OAUTH_CREDENTIAL_CLIENT_ID";
   }

   public static final class ADSCredentialsOauthScopes {
      public static final String TABLE = "ADSCredentialsOauthScopes";
      public static final String SCOPE_ID = "SCOPE_ID";
      public static final String SCOPES = "SCOPES";
   }

   public static final class ADSCredentialsRotationProps {
      public static final String TABLE = "ADSCredentialsRotationProps";
      public static final String AUTH_CREDENTIAL_ID = "AUTH_CREDENTIAL_ID";
      public static final String MODULE_PROPS = "MODULE_PROPS";
      public static final String FREQUENCY = "FREQUENCY";
   }

   public static final class ADSDomainAuthCredentials {
      public static final String TABLE = "ADSDomainAuthCredentials";
      public static final String AUTH_CREDENTIAL_ID = "AUTH_CREDENTIAL_ID";
      public static final String CREDENTIAL_ID = "CREDENTIAL_ID";
   }

   public static final class ADSGoogleCertAuthCredentials {
      public static final String TABLE = "ADSGoogleCertAuthCredentials";
      public static final String AUTH_CREDENTIAL_ID = "AUTH_CREDENTIAL_ID";
      public static final String PRIVATE_KEY_ID = "PRIVATE_KEY_ID";
      public static final String PRIVATE_KEY = "PRIVATE_KEY";
      public static final String CLIENT_EMAIL = "CLIENT_EMAIL";
      public static final String CLIENT_ID = "CLIENT_ID";
   }

   public static class ADSIMWorkflowRESTTokenCredentials {
      public static final String TABLE = "ADSIMWorkflowRESTTokenCredentials";
      public static final String AUTH_CREDENTIAL_ID = "AUTH_CREDENTIAL_ID";
      public static final String AUTH_TOKEN = "AUTH_TOKEN";
      public static final String HELP = "HELP";
      public static final String HOST = "HOST";
      public static final String PROTOCOL = "PROTOCOL";
      public static final String PORT = "PORT";
   }

   public static final class ADSKeyBasedAuthCredentials {
      public static final String TABLE = "ADSKeyBasedAuthCredentials";
      public static final String AUTH_CREDENTIAL_ID = "AUTH_CREDENTIAL_ID";
      public static final String AUTH_TOKEN = "AUTH_TOKEN";
   }

   public static final class ADSOAuth2AuthCredentials {
      public static final String TABLE = "ADSOAuth2AuthCredentials";
      public static final String AUTH_CREDENTIAL_ID = "AUTH_CREDENTIAL_ID";
      public static final String OAUTH_CREDENTIAL_CLIENT_ID = "OAUTH_CREDENTIAL_CLIENT_ID";
      public static final String CLIENT_KEY = "CLIENT_KEY";
      public static final String SECRET_KEY = "SECRET_KEY";
      public static final String ACCESS_TOKEN = "ACCESS_TOKEN";
      public static final String REFRESH_TOKEN = "REFRESH_TOKEN";
      public static final String ACCESS_TOKEN_EXPIRATION_TIME = "ACCESS_TOKEN_EXPIRATION_TIME";
      public static final String REFRESH_TOKEN_EXPIRATION_TIME = "REFRESH_TOKEN_EXPIRATION_TIME";
      public static final String USERNAME = "USERNAME";
      public static final String PASSWORD = "PASSWORD";
   }

   public static final class ADSOAuthClientVsScopeMapping {
      public static final String TABLE = "ADSOAuthClientVsScopeMapping";
      public static final String CLIENT_SCOPE_MAPPING_ID = "CLIENT_SCOPE_MAPPING_ID";
      public static final String OAUTH_CREDENTIAL_CLIENT_ID = "OAUTH_CREDENTIAL_CLIENT_ID";
      public static final String SCOPE_ID = "SCOPE_ID";
   }

   public static class ADSSNMPAuthCredentials {
      public static final String TABLE = "ADSSNMPAuthCredentials";
      public static final String AUTH_CREDENTIAL_ID = "AUTH_CREDENTIAL_ID";
      public static final String PORT = "PORT";
      public static final String TRANSPORT_PROTOCOL = "TRANSPORT_PROTOCOL";
      public static final String VERSION = "VERSION";
      public static final String USERNAME_OR_COMMUNITY = "USERNAME_OR_COMMUNITY";
      public static final String ENGINE_ID = "ENGINE_ID";
      public static final String SECURITY_LEVEL = "SECURITY_LEVEL";
      public static final String AUTH_PROTOCOL = "AUTH_PROTOCOL";
      public static final String AUTH_PHRASE = "AUTH_PHRASE";
      public static final String PRIV_PROTOCOL = "PRIV_PROTOCOL";
      public static final String PRIV_PHRASE = "PRIV_PHRASE";
   }

   public static final class ADSSSHAuthCredentials {
      public static final String TABLE = "ADSSSHAuthCredentials";
      public static final String AUTH_CREDENTIAL_ID = "AUTH_CREDENTIAL_ID";
      public static final String TYPE = "TYPE";
      public static final String TYPE_PASSWORD = "PASSWORD";
      public static final String TYPE_PRIVATE_KEY = "PRIVATE_KEY";
      public static final String AUTH_CHALLENGE = "AUTH_CHALLENGE";
      public static final String PASSPHRASE = "PASSPHRASE";
      public static final String PORT = "PORT";
      public static final String USERNAME = "USERNAME";
   }
}
