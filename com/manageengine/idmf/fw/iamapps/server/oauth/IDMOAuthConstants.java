package com.manageengine.idmf.fw.iamapps.server.oauth;

import java.util.Arrays;
import java.util.List;

public class IDMOAuthConstants {
   public static final String CLIENT_ID = "CLIENT_ID";
   public static final String CLIENT_SECRET = "CLIENT_SECRET";
   public static final String OAUTH_ALGORITHM = "ALGORITHM";
   public static final String OAUTH_REFRESH_TOKEN_ENABLED = "IS_REFRESH_TOKEN_ENABLED";
   public static final String OAUTH_ACCESS_TOKEN_LIFE_TIME = "ACCESS_TOKEN_LIFE_TIME";
   public static final String OAUTH_TOKEN_ENDPOINT_AUTH_METHOD = "CLIENT_AUTHENTICATION_METHOD";
   public static final String OAUTH_LOGIN_REDIRECT_URI = "LOGIN_REDIRECT_URI";
   public static final String OAUTH_LOGOUT_REDIRECT_URI = "LOGOUT_REDIRECT_URI";
   public static final String RANDOM_ALPHA_CAPS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
   public static final String RANDOM_ALPHA_SMALL = "abcdefghijklmnopqrstuvwxyz";
   public static final String RANDOM_NUMBERS = "0123456789";
   public static final String RANDOM_SPECIAL_CHAR = "-_";
   public static final String[] AUTHORIZE_ENDPOINT_REQUIRED_PARAMS = new String[]{"response_type", "client_id", "redirect_uri"};
   public static final String[] AUTHORIZED_REQUEST_PARAMS = new String[]{
      "response_type", "client_id", "redirect_uri", "scope", "nonce", "response_mode", "code_challenge", "code_challenge_method", "state"
   };
   public static final String[] TOKEN_GRANT_TYPES_ALLOWED = new String[]{"authorization_code", "refresh_token"};
   public static final String[] TOKEN_AUTHCODE_GRANT_TYPE = new String[]{"redirect_uri", "code"};
   public static final String[] TOKEN_REFRESH_TOKEN_GRANT_TYPE = new String[]{"refresh_token"};
   public static final List<String> RESPONSE_MODE_TYPES = Arrays.asList("query", "fragment", "form_post");
   public static final List<String> OAUTH_OPENID_SCOPES = Arrays.asList("email", "profile", "openid");
   public static final Long[] OAUTH_TOKEN_GRANT_TYPE_BITS = new Long[]{1L, 2L, 4L};
   public static final Long[] OAUTH_SCOPE_BITS = new Long[]{1L, 2L, 4L};
   public static final Long[] OAUTH_CLIENT_AUTH_MODE_BITS = new Long[]{
      IDMOAuthConstants.TokenConfiguredClientAuthType.CLIENT_SECRET,
      IDMOAuthConstants.TokenConfiguredClientAuthType.PRIVATE_KEY_JWT,
      IDMOAuthConstants.TokenConfiguredClientAuthType.NONE
   };
   public static final String OAUTH_KEY_ALGORITHM = "OAUTH_KEY_ALGORITHM";
   public static final String OAUTH_SCOPE = "OAUTH_SCOPE";
   public static final String OAUTH_SSO_LOGIN = "OAUTH_SSO_LOGIN";
   public static final String SCOPE = "SCOPE";
   public static final String[] OAUTH_CONFIG_PARAMS = new String[]{
      "OAUTH_CLIENT_SECRET",
      "OAUTH_CLIENT_ID",
      "IS_OAUTH_ENABLED",
      "OAUTH_KEY_ALGORITHM",
      "SELECTED_OAUTH_FLOW",
      "OAUTH_GRANT_TYPES",
      "REFRESH_TOKEN_STATUS",
      "SCOPE"
   };
   public static final String[] OAUTH_CONFIG_PROPS = new String[]{
      "CLIENT_ID",
      "CLIENT_SECRET",
      "ACCESS_TOKEN_LIFE_TIME",
      "IMPLICIT_CONFIG_BITS",
      "CLIENT_AUTHENTICATION_METHOD",
      "OAUTH_CONFIG_IDENTIFIER",
      "IDP_INITIATE_URL",
      "SP_INIT_LOGIN_URL",
      "IS_IDP_INITIATED_FLOW",
      "ACCESS_TOKEN_LIFE_TIME",
      "JWKS_URL",
      "IS_REFRESH_TOKEN_ENABLED",
      "TOKEN_ENDPOINT_KEY",
      "TOKEN_ENDPOINT_KID"
   };
   public static final String[] OAUTH_UPDATE_CONFIG_PROPS = new String[]{
      "IDP_INITIATE_URL", "SP_INIT_LOGIN_URL", "IS_IDP_INITIATED_FLOW", "ACCESS_TOKEN_LIFE_TIME", "JWKS_URL", "IS_REFRESH_TOKEN_ENABLED"
   };
   public static final String[] APP_CONFIG_PROPS = new String[]{
      "IDP_INITIATE_URL",
      "SP_INIT_LOGIN_URL",
      "IMPLICIT_CONFIG_BITS",
      "CLIENT_AUTHENTICATION_METHOD",
      "IS_IDP_INITIATED_FLOW",
      "ACCESS_TOKEN_LIFE_TIME",
      "JWKS_URL",
      "IS_REFRESH_TOKEN_ENABLED",
      "IS_PKCE_ENABLED",
      "OAUTH_CONFIG_IDENTIFIER",
      "LOGIN_REDIRECT_URI",
      "LOGOUT_REDIRECT_URI",
      "ALGORITHM",
      "SCOPE"
   };
   public static final String[] APP_CONFIG_CLIENT_PROPS = new String[]{
      "IDP_INITIATE_URL",
      "SP_INIT_LOGIN_URL",
      "IS_IDP_INITIATED_FLOW",
      "ACCESS_TOKEN_LIFE_TIME",
      "JWKS_URL",
      "CLIENT_AUTHENTICATION_METHOD",
      "IS_PKCE_ENABLED",
      "OAUTH_CONFIG_IDENTIFIER",
      "LOGIN_REDIRECT_URI",
      "LOGOUT_REDIRECT_URI",
      "SCOPE"
   };
   public static final String[] OAUTH_DEFAULT_REPLACEABLE_PROPS = new String[]{
      "ACCESS_TOKEN_LIFE_TIME",
      "CLIENT_AUTHENTICATION_METHOD",
      "IMPLICIT_CONFIG_BITS",
      "IS_REFRESH_TOKEN_ENABLED",
      "ALGORITHM",
      "IDP_INITIATE_URL",
      "SP_INIT_LOGIN_URL",
      "JWKS_URL"
   };
   public static final String OAUTH_REQUEST_COOKIE = "OAUTH_REQUEST_ID";
   public static final String SHA_256 = "SHA-256";
   public static final String OAUTH_ISSUER_PATH = "/sso/oauth/";
   public static final String OAUTH_ISSUER_LINK = "../sso/oauth/";
   public static final String OAUTH_RESP_ERROR_JSP_PATH = "OAUTH_RESP_ERROR_JSP_PATH";
   public static final String OAUTH_RESP_FORM_JSP_PATH = "OAUTH_RESP_FORM_JSP_PATH";
   public static final String ERROR_MESSAGE = "error_description";
   public static final String ERROR_STATUS_CODE = "ERROR_STATUS_CODE";
   public static final String ERROR = "error";
   public static final String OAUTH_IDP = "IDP";
   public static final String OAUTH_SP = "SP";
   public static final String CONTENT_TYPE = "Content-Type";
   public static final String ACCEPT = "Accept";
   public static final String RESPONSE_TYPE = "RESPONSE_TYPE";
   public static final String REDIRECT_URI = "REDIRECT_URI";
   public static final String NO_MESSAGE_FOUND = "No Message Found.";
   public static final String IAT = "iat";
   public static final String EXP = "exp";
   public static final String ISS = "iss";
   public static final String JTI = "jti";
   public static final String AUD = "aud";
   public static final String VER = "ver";
   public static final String AMR = "amr";
   public static final String CID = "cid";
   public static final String SCP = "scp";
   public static final String ISA = "isa";
   public static final String SUB = "sub";
   public static final String PREFERRED_USERNAME = "preferred_username";
   public static final String ALG = "alg";
   public static final String KID = "kid";
   public static final String TYPE = "type";
   public static final String AUTH_TIME = "auth_time";
   public static final String C_HASH = "c_hash";
   public static final String AT_HASH = "at_hash";
   public static final String NONCE = "nonce";
   public static final String USER_ID = "USER_ID";
   public static final String EMAIL_ID = "EMAIL_ID";
   public static final String NAME = "NAME";
   public static final String LARGE_AT_HASH = "AT_HASH";
   public static final String AUTH_CODE = "AUTH_CODE";
   public static final String LARGE_C_HASH = "C_HASH";
   public static final String LARGE_JTI = "JTI";
   public static final String MODULE_NAME = "OAUTH";
   public static final String OAUTH_SSO_INTERNAL_END_POINT_URL = "/IDMOAuthSSOAuthenticator";

   public static class AuthorizeEndpointParams {
      public static final String CLIENT_ID = "client_id";
      public static final String CLIENT_SECRET = "client_secret";
      public static final String REDIRECT_URI = "redirect_uri";
      public static final String RESPONSE_TYPE = "response_type";
      public static final String SCOPE = "scope";
      public static final String NONCE = "nonce";
      public static final String RESPONSE_MODE = "response_mode";
      public static final String CODE_CHALLENGE = "code_challenge";
      public static final String CODE_CHALLENGE_METHOD = "code_challenge_method";
      public static final String STATE = "state";
   }

   public static class ClientAuthMethod {
      public static final String CLIENT_SECRET_BASIC = "client_secret_basic";
      public static final String CLIENT_SECRET_POST = "client_secret_post";
      public static final String CLIENT_SECRET_JWT = "client_secret_jwt";
      public static final String PRIVATE_KEY_JWT = "private_key_jwt";
      public static final String NONE = "none";
   }

   public static class CodeChallengeMethod {
      public static final String PLAIN = "plain";
      public static final String S256 = "S256";
   }

   public static class GrantType {
      public static final String AUTHORIZATION_CODE = "authorization_code";
      public static final String REFRESH_TOKEN = "refresh_token";
   }

   class Key {
      public static final String ALG = "alg";
      public static final String KID = "kid";
      public static final String TYPE = "TYPE";
   }

   public static class LargeClientAuthMethod {
      public static final String CLIENT_SECRET = "Client Secret";
      public static final String PRIVATE_KEY_JWT = "Private key JWT";
      public static final String NONE = "none";
   }

   public static class LargeResponseType {
      public static final String CODE = "Code";
      public static final String TOKEN = "Token";
      public static final String ID_TOKEN = "ID_Token";
   }

   public static class OAuthEndpoint {
      public static final String AUTHORIZE = "authorize";
      public static final String TOKEN = "token";
      public static final String USERINFO = "userinfo";
      public static final String KEYS = "keys";
      public static final String REVOKE = "revoke";
      public static final String WELL_KNOWN_CONFIGURATION = ".well-known/openid-configuration";
      public static final String IDP_INITIATION = "idpinit";
      public static final String WELL_KNOWN_CONFIGURATION_PATH_PREFIX = ".well-known";
      public static final String WELL_KNOWN_CONFIGURATION_COMMON_PATH = "common";
   }

   public static class OAuthKeyAlgorithm {
      public static final String HS256 = "HS256";
      public static final String RS256 = "RS256";
      public static final String RS384 = "RS384";
      public static final String RS512 = "RS512";
   }

   public static class OauthIdpDetails {
      public static final String OAUTH_CLIENT_ID = "OAUTH_CLIENT_ID";
      public static final String OAUTH_CLIENT_SECRET = "OAUTH_CLIENT_SECRET";
      public static final String OAUTH_ISSUER = "OAUTH_ISSUER";
      public static final String OAUTH_CONFIG_IDENTIFIER = "OAUTH_CONFIG_IDENTIFIER";
      public static final String OAUTH_AUTHORIZATION_ENDPOINT = "OAUTH_AUTHORIZATION_ENDPOINT";
      public static final String OAUTH_TOKEN_ENDPOINT = "OAUTH_TOKEN_ENDPOINT";
      public static final String OAUTH_USER_ENDPOINT = "OAUTH_USER_ENDPOINT";
      public static final String OAUTH_KEY_ENDPOINT = "OAUTH_KEY_ENDPOINT";
      public static final String OAUTH_TOKEN_REVOKE_ENDPOINT = "OAUTH_TOKEN_REVOKE_ENDPOINT";
      public static final String WELL_KNOWN_CONFIGURATION_LINK = "WELL_KNOWN_CONFIGURATION_LINK";
      public static final String WELL_KNOWN_CONFIGURATION_URL = "WELL_KNOWN_CONFIGURATION_URL";
   }

   public static class ResponseMode {
      public static final String QUERY = "query";
      public static final String FORM_POST = "form_post";
      public static final String FRAGMENT = "fragment";
   }

   public static class ResponseType {
      public static final String CODE = "code";
      public static final String TOKEN = "token";
      public static final String ID_TOKEN = "id_token";
   }

   public static class ResponseTypeBit {
      public static final Long CODE = 1L;
      public static final Long TOKEN = 2L;
      public static final Long ID_TOKEN = 4L;
   }

   public static class Scope {
      public static final String OPENID = "openid";
      public static final String EMAIL = "email";
      public static final String PROFILE = "profile";
      public static final String PHONE = "phone";
      public static final String ADDRESS_SCOPE = "address";
      public static final String NONE = "none";
      public static final String OFFLINE_ACCESS = "offline_access";
   }

   public static class ScopeBits {
      public static final Long NONE = 0L;
      public static final Long OPENID = 1L;
      public static final Long EMAIL = 2L;
      public static final Long PROFILE = 4L;
   }

   public static class SubjectTypesSupported {
      public static final String PUBLIC = "public";
   }

   public static class Token {
      public static final String AUTHORIZATION_CODE = "AUTHORIZATION_CODE";
      public static final String ACCESS_TOKEN = "ACCESS_TOKEN";
      public static final String ID_TOKEN = "ID_TOKEN";
      public static final String REFRESH_TOKEN = "REFRESH_TOKEN";
   }

   public static class TokenClientAuthType {
      public static final Long CLIENT_SECRET_BASIC = 1L;
      public static final Long CLIENT_SECRET_POST = 2L;
      public static final Long CLIENT_SECRET_JWT = 4L;
   }

   public static class TokenConfiguredClientAuthType {
      public static final Long CLIENT_SECRET = 1L;
      public static final Long PRIVATE_KEY_JWT = 2L;
      public static final Long NONE = 4L;
   }

   public static class TokenEndpointParams {
      public static final String CLIENT_ID = "client_id";
      public static final String CLIENT_SECRET = "client_secret";
      public static final String REDIRECT_URI = "redirect_uri";
      public static final String GRANT_TYPE = "grant_type";
      public static final String CODE_VERIFIER = "code_verifier";
      public static final String CLIENT_ASSERTION = "client_assertion";
      public static final String CLIENT_ASSERTION_TYPE = "client_assertion_type";
      public static final String CODE = "code";
      public static final String REFRESH_TOKEN = "refresh_token";
   }

   public static class TokenRevokeEndpointParams {
      public static final String TOKEN = "token";
      public static final String TOKEN_TYPE_HINT = "token_type_hint";
      public static final String TOKEN_TYPE_ACCESS_TOKEN = "access_token";
      public static final String TOKEN_TYPE_REFRESH_TOKEN = "refresh_token";
   }

   public static class User {
      public static final String EMAIL = "email";
      public static final String NAME = "name";
      public static final String SUB = "sub";
      public static final String UID = "uid";
   }

   public static class WellKnownConfiguration {
      public static final String ISSUER = "issuer";
      public static final String AUTHORIZATION_ENDPOINT = "authorization_endpoint";
      public static final String TOKEN_ENDPOINT = "token_endpoint";
      public static final String USER_ENDPOINT = "userinfo_endpoint";
      public static final String TOKEN_REVOKE_ENDPOINT = "revocation_endpoint";
      public static final String JWKS_URI = "jwks_uri";
      public static final String RESPONSE_TYPES_SUPPORTED = "response_types_supported";
      public static final String RESPONSE_MODES_SUPPORTED = "response_modes_supported";
      public static final String GRANT_TYPES_SUPPORTED = "grant_types_supported";
      public static final String ID_TOKEN_SIGNING_ALG_VALUES_SUPPORTED = "id_token_signing_alg_values_supported";
      public static final String SCOPES_SUPPORTED = "scopes_supported";
      public static final String TOKEN_ENDPOINT_AUTH_METHODS_SUPPORTED = "token_endpoint_auth_methods_supported";
      public static final String SUBJECT_TYPES_SUPPORTED = "subject_types_supported";
      public static final String CODE_CHALLENGE_METHODS_SUPPORTED = "code_challenge_methods_supported";
   }
}
