package com.manageengine.adssp.server.mfa.authenticators.constants;

public class FIDOConstants {
   public static final String FIDO_TYPES = "FIDO_TYPES";
   public static final String FIDO_TYPE = "FIDO_TYPE";
   public static final String PUBLICKEY_ALGORITHM_IDENTIFIERS = "PUBLICKEY_ALGORITHM_IDENTIFIERS";
   public static final String RELYING_PARTY_IDENTIFIER = "RELYING_PARTY_IDENTIFIER";
   public static final String RELYING_PARTY_NAME = "RELYING_PARTY_NAME";
   public static final String USER_NAME_PATTERN = "USER_NAME_PATTERN";
   public static final String USER_VERIFICATION_REQUIREMENT = "USER_VERIFICATION_REQUIREMENT";
   public static final String CREDENTIAL_CREATION_TIMEOUT = "CREDENTIAL_CREATION_TIMEOUT";
   public static final String ASSERTION_GENERATION_TIMEOUT = "ASSERTION_GENERATION_TIMEOUT";
   public static final String IS_PASSKEY_ALLOWED = "IS_PASSKEY_ALLOWED";
   public static final String MAXIMUM_ENROLLMENT_COUNT = "MAXIMUM_ENROLLMENT_COUNT";
   public static final String USER_ENROLLMENT_ID = "USER_ENROLLMENT_ID";
   public static final String FIDO_USER_ID = "FIDO_USER_ID";
   public static final String CREDENTIAL_ID = "CREDENTIAL_ID";
   public static final String FIDO_CREDENTIAL_ID = "FIDO_CREDENTIAL_ID";
   public static final String CREDENTIAL_NAME = "CREDENTIAL_NAME";
   public static final String PUBLIC_KEY = "PUBLIC_KEY";
   public static final String CURRENT_SIGNATURE_COUNTER = "CURRENT_SIGNATURE_COUNTER";
   public static final String TRANSPORT_TYPES = "TRANSPORT_TYPES";
   public static final String IS_BACKUP_ELIGIBLE = "IS_BACKUP_ELIGIBLE";
   public static final String IS_CURRENTLY_BACKEDUP = "IS_CURRENTLY_BACKEDUP";
   public static final String IS_USER_VERIFIED_CREDENTIAL = "IS_USER_VERIFIED_CREDENTIAL";
   public static final String IS_DISCOVERABLE_CREDENTIAL = "IS_DISCOVERABLE_CREDENTIAL";
   public static final String AUTHENTICATOR_ATTESTATION_GUID = "AUTHENTICATOR_ATTESTATION_GUID";
   public static final String CLIENT_USER_AGENT = "CLIENT_USER_AGENT";
   public static final String ENROLLED_TIME = "ENROLLED_TIME";
   public static final String ENROLLED_CLIENT_USER_AGENT = "ENROLLED_CLIENT_USER_AGENT";
   public static final String LAST_USED_TIME = "LAST_USED_TIME";
   public static final String LAST_USED_CLIENT_USER_AGENT = "LAST_USED_CLIENT_USER_AGENT";
   public static final String CONFIGURED_USER_VERIFICATION_REQUIREMENT_TEXT = "CONFIGURED_USER_VERIFICATION_REQUIREMENT_TEXT";
   public static final String CONFIGURED_FIDO_TYPES_TEXT = "CONFIGURED_FIDO_TYPES_TEXT";
   public static final String FIDO_AUTH_PROPS = "FIDO_AUTH_PROPS";
   public static final String USER_VERIFICATION = "USER_VERIFICATION";
   public static final String USERNAME_PREFIX = "USERNAME_PREFIX";
   public static final String USERNAME_INFIX = "USERNAME_INFIX";
   public static final String USERNAME_SUFFIX = "USERNAME_SUFFIX";
   public static final String CONFIGURED_USER_NAME_PATTERN = "CONFIGURED_USER_NAME_PATTERN";
   public static final String SUPPORTED_USER_PREFIX_SUFFIX = "SUPPORTED_USER_PREFIX_SUFFIX";
   public static final String SUPPORTED_USER_INFIX = "SUPPORTED_USER_INFIX";
   public static final String IS_SSL_ENABLED = "IS_SSL_ENABLED";
   public static final String PUBLICKEY_CREDENTIAL_REQUEST_OPTIONS = "PUBLICKEY_CREDENTIAL_REQUEST_OPTIONS";
   public static final String PUBLICKEY_CREDENTIAL_CREATION_OPTIONS = "PUBLICKEY_CREDENTIAL_CREATION_OPTIONS";
   public static final String FIDO_ENROLLMENT_RESPONSE = "FIDO_ENROLLMENT_RESPONSE";
   public static final String IS_ENROLLMENT_LIMIT_REACHED = "IS_ENROLLMENT_LIMIT_REACHED";
   public static final String FIDO_VERIFICATION_RESPONSE = "FIDO_VERIFICATION_RESPONSE";
   public static final String ENROLLED_CREDENTIALS = "ENROLLED_CREDENTIALS";
   public static final String ACCESS_URL_SERVER_NAME = "ACCESS_URL_SERVER_NAME";
   public static final String RESIDENT_KEY_OPTION = "RESIDENT_KEY_OPTION";
   public static final String PLATFORM = "PLATFORM";
   public static final String ROAMING = "ROAMING";
   public static final String MACHINE_MFA_CONCURRENT_ALLOWED_DEVICES_COUNT = "MACHINE_MFA_CONCURRENT_ALLOWED_DEVICES_COUNT";
   public static final String MACHINE_MFA_USER_PRESENCE_TIME_OUT = "MACHINE_MFA_USER_PRESENCE_TIME_OUT";
   public static final String CONCURRENT_ALLOWED_DEVICES_COUNT = "CONCURRENT_ALLOWED_DEVICES_COUNT";
   public static final String FIDO_SECURE_QR_STATE = "FIDO_SECURE_QR_STATE";
   public static final String IS_FIDO_SECURE_QR = "IS_FIDO_SECURE_QR";
   public static final String FIDO_SECURE_QR_AUTH_STATUS = "FIDO_SECURE_QR_AUTH_STATUS";
   public static final String TIME_OUT = "TIME_OUT";
   public static final String DEVICE_PLATFORM = "DEVICE_PLATFORM";
   public static final String SECURITY_KEY = "SECURITY_KEY";

   public static enum AttestationConveyancePreference {
      NONE("none"),
      INDIRECT("indirect"),
      DIRECT("direct"),
      ENTERPRISE("enterprise");

      private String attestationConveyancePreference;

      private AttestationConveyancePreference(String attestationConveyancePreference) {
         this.attestationConveyancePreference = attestationConveyancePreference;
      }

      public String getStringValue() {
         return this.attestationConveyancePreference;
      }
   }

   public static enum AuthenticatorAttachment {
      DEVICE_PLATFORM("device-platform"),
      SECURITY_KEY("security-key"),
      BOTH("both");

      private String authenticatorAttachmentType;

      private AuthenticatorAttachment(String authenticatorAttachmentType) {
         this.authenticatorAttachmentType = authenticatorAttachmentType;
      }

      public String getStringValue() {
         return this.authenticatorAttachmentType;
      }
   }

   public static enum ResidentKeyRequirement {
      DISCOURAGED("discouraged"),
      PREFERRED("preferred"),
      REQUIRED("required");

      private String residentKeyRequirement;

      private ResidentKeyRequirement(String residentKeyRequirement) {
         this.residentKeyRequirement = residentKeyRequirement;
      }

      public String getStringValue() {
         return this.residentKeyRequirement;
      }
   }

   public static enum SecureQRState {
      LINK_GENERATED("link_generated"),
      LINK_ACCESSED("link_accessed"),
      VERIFICATION_SUCCEEDED("verification_succeeded"),
      VERIFICATION_FAILED("verification_failed");

      private String secureQRState;

      private SecureQRState(String secureQRState) {
         this.secureQRState = secureQRState;
      }

      public String getStringValue() {
         return this.secureQRState;
      }
   }

   public static enum UserVerificationRequirement {
      DISCOURAGED("discouraged"),
      PREFERRED("preferred"),
      REQUIRED("required");

      private String userVerificationRequirement;

      private UserVerificationRequirement(String userVerificationRequirement) {
         this.userVerificationRequirement = userVerificationRequirement;
      }

      public String getStringValue() {
         return this.userVerificationRequirement;
      }
   }
}
