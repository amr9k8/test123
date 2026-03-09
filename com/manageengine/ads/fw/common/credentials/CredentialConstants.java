package com.manageengine.ads.fw.common.credentials;

import java.util.HashMap;
import java.util.Map;

public class CredentialConstants {
   public static final String CREDENTIAL_EXECUTION_IMPL = "CREDENTIAL_EXECUTION_IMPL";
   public static final String ACCESS_TOKEN = "ACCESS_TOKEN";
   public static final String ACCESS_TOKEN_EXPIRY_TIME = "ACCESS_TOKEN_EXPIRY_TIME";
   public static final String SCOPES = "SCOPES";
   public static final String INSTANCE_URL = "instance_url";
   public static final String INSTANCE_URL_KEY = "INSTANCE_URL";
   public static final String IS_SUCCESS = "IS_SUCCESS";
   public static final String AUTHENTICATION_SCHEME = "AUTHENTICATION_SCHEME";
   public static final String AUTHENTICATION_SCHEME_BASIC = "Basic";
   public static final String AUTHENTICATION_SCHEME_BEARER = "Bearer";
   public static final String MODULE_NAME = "MODULE_NAME";
   public static final String ERROR = "error";
   public static final String AUTH_DETAILS = "AUTH_DETAILS";
   public static final String AUTHORIZATION_URL = "AUTHORIZATION_URL";
   public static final String REDIRECT_URI = "REDIRECT_URI";
   public static final String EXPIRES_IN = "expires_in";
   public static final String ACTIVE = "active";
   public static final String SUBTYPE = "SUBTYPE";
   public static final String IS_TEMP = "IS_TEMP";
   public static final String IS_PERSIST = "IS_PERSIST";

   public static enum ADSOAuthType {
      CODE_GRANT(0, "CODE_GRANT"),
      CLIENT_CREDENTIALS(1, "CLIENT_CREDENTIALS"),
      PASSWORD_GRANT(2, "PASSWORD_GRANT"),
      REFRESH_TOKEN_GRANT(3, "REFRESH_TOKEN_GRANT");

      private final Integer oauthType;
      private final String oauthTypeName;
      private static final Map<Integer, CredentialConstants.ADSOAuthType> LOOKUP = new HashMap<>();

      private ADSOAuthType(Integer oauthType, String oauthTypeName) {
         this.oauthType = oauthType;
         this.oauthTypeName = oauthTypeName;
      }

      public Integer getOauthType() {
         return this.oauthType;
      }

      public String getOauthTypeName() {
         return this.oauthTypeName;
      }

      public static CredentialConstants.ADSOAuthType getOAuthType(Integer oauthType) throws Exception {
         CredentialConstants.ADSOAuthType adsoAuthType = LOOKUP.get(oauthType);
         if (adsoAuthType == null) {
            throw new Exception("No Type found");
         } else {
            return adsoAuthType;
         }
      }

      public static CredentialConstants.ADSOAuthType getOAuthType(String oauthTypeName) {
         if (oauthTypeName == null) {
            return CODE_GRANT;
         } else {
            switch (oauthTypeName) {
               case "CLIENT_CREDENTIALS":
                  return CLIENT_CREDENTIALS;
               case "PASSWORD_GRANT":
                  return PASSWORD_GRANT;
               case "REFRESH_TOKEN_GRANT":
                  return REFRESH_TOKEN_GRANT;
               default:
                  return CODE_GRANT;
            }
         }
      }

      @Override
      public String toString() {
         return this.getOauthTypeName();
      }

      static {
         for (CredentialConstants.ADSOAuthType oauthType : values()) {
            LOOKUP.put(oauthType.getOauthType(), oauthType);
         }
      }
   }

   public static enum CREDENTIAL_STATUS {
      ACTIVE(1L, "ACTIVE"),
      INACTIVE(2L, "INACTIVE");

      private static final Map<Long, CredentialConstants.CREDENTIAL_STATUS> LOOKUP = new HashMap<>();
      private Long statusType;
      private String credentialStatus;

      private CREDENTIAL_STATUS(Long statusType, String credentialStatus) {
         this.statusType = statusType;
         this.credentialStatus = credentialStatus;
      }

      public Long getStatusType() {
         return this.statusType;
      }

      public String getCredentialStatus() {
         return this.credentialStatus;
      }

      public static CredentialConstants.CREDENTIAL_STATUS getCredentialStatus(Long statusType) {
         return LOOKUP.get(statusType);
      }

      static {
         for (CredentialConstants.CREDENTIAL_STATUS credentialStatus : values()) {
            LOOKUP.put(credentialStatus.getStatusType(), credentialStatus);
         }
      }
   }

   public static class OAUTH_ACCESS_TOKEN_PAYLOAD {
      public static final String ACCESS_TOKEN = "access_token";
      public static final String TOKEN_EXPIRY_TIME = "exp";
      public static final String TOKEN = "token";
   }

   public static class OAUTH_REFRESH_TOKEN_PAYLOAD {
      public static final String REFRESH_TOKEN = "refresh_token";
   }

   public static class PAYLOAD {
      public static final String TOKEN_TYPE = "token_type";
      public static final String ACTIVE = "active";
   }

   public static enum PERMISSION_RULE {
      ALL(0, "ALL"),
      ANY(1, "ANY");

      private static final Map<Integer, CredentialConstants.PERMISSION_RULE> LOOKUP = new HashMap<>();
      private Integer permissionType;
      private String permissionRule;

      private PERMISSION_RULE(Integer permissionType, String permissionRule) {
         this.permissionType = permissionType;
         this.permissionRule = permissionRule;
      }

      public Integer getPermissionType() {
         return this.permissionType;
      }

      public String getPermissionRule() {
         return this.permissionRule;
      }

      public static CredentialConstants.PERMISSION_RULE getPermissionRule(int statusType) {
         return LOOKUP.get(statusType);
      }

      static {
         for (CredentialConstants.PERMISSION_RULE permissionRule : values()) {
            LOOKUP.put(permissionRule.getPermissionType(), permissionRule);
         }
      }
   }
}
