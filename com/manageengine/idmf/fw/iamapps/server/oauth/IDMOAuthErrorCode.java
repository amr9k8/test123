package com.manageengine.idmf.fw.iamapps.server.oauth;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import java.text.MessageFormat;

public enum IDMOAuthErrorCode {
   INVALID_OAUTH_REQUEST("INVALID_OAUTH_REQUEST", "idmf.iamapps.sso.oauth.invalid_oauth_request"),
   INVALID_AUTHORIZE_REQUEST("INVALID_AUTHORIZE_REQUEST", "idmf.iamapps.sso.oauth.error.invalid_authorize_request"),
   INVALID_RESPONSE_MODE("INVALID_RESPONSE_MODE", "idmf.iamapps.sso.oauth.error.invalid_response_mode"),
   INVALID_ACCESSTOKEN_LIFETIME("INVALID_ACCESSTOKEN_LIFETIME", "idmf.iamapps.sso.oauth.error.invalid_accesstoken_lifetime"),
   NOT_REACHABLE_JWKS_URI("NOT_REACHABLE_JWKS_URI", "idmf.iamapps.sso.oauth.error.not_reachable_jwks_uri"),
   INVALID_JWKS("INVALID_JWKS", "idmf.iamapps.sso.oauth.error.invalid_jwks"),
   NO_KEY_FOUND_JWKS("NO_KEY_FOUND_JWKS", "idmf.iamapps.sso.oauth.error.no_key_found_jwks"),
   INVALID_CLIENT_AUTHENTICATION_REVOKE("INVALID_CLIENT_AUTHENTICATION_REVOKE", "idmf.iamapps.sso.oauth.error.invalid_client_authentication_revoke"),
   INVALID_CLIENT_ID_CS("INVALID_CLIENT_ID_CS", "idmf.iamapps.sso.oauth.error.invalid_client_id_cs"),
   INVALID_CLIENT_ID_CSP("INVALID_CLIENT_ID_CSP", "idmf.iamapps.sso.oauth.error.invalid_client_id_csp"),
   INVALID_CLIENT_ID_CSJ("INVALID_CLIENT_ID_CSJ", "idmf.iamapps.sso.oauth.error.invalid_client_id_csj"),
   INVALID_CLIENT_ID_CSB("INVALID_CLIENT_ID_CSB", "idmf.iamapps.sso.oauth.error.invalid_client_id_csb"),
   NOT_ENABLED_CS("NOT_ENABLED_CS", "idmf.iamapps.sso.oauth.error.not_enabled_cs"),
   NOT_ENABLED_PKCE("NOT_ENABLED_PKCE", "idmf.iamapps.sso.oauth.error.not_enabled_pkce"),
   NOT_ENABLED_PKJ("NOT_ENABLED_PKJ", "idmf.iamapps.sso.oauth.error.not_enabled_pkj"),
   NO_CLIENTSECRET_FOUND_CSB("NO_CLIENTSECRET_FOUND_CSB", "idmf.iamapps.sso.oauth.error.no_clientsecret_found_csb"),
   NO_CLIENTSECRET_FOUND_CSP("NO_CLIENTSECRET_FOUND_CSP", "idmf.iamapps.sso.oauth.error.no_clientsecret_found_csp"),
   CLIENT_SECRET_MISMATCH_CSB("CLIENT_SECRET_MISMATCH_CSB", "idmf.iamapps.sso.oauth.error.client_secret_mismatch_csb"),
   CLIENT_SECRET_MISMATCH_CSP("CLIENT_SECRET_MISMATCH_CSP", "idmf.iamapps.sso.oauth.error.client_secret_mismatch_csp"),
   INVALID_AUTHORIZATION_HEADER_CSB("INVALID_AUTHORIZATION_HEADER_CSB", "idmf.iamapps.sso.oauth.error.invalid_authorization_header_csb"),
   INVALID_CLIENT_CREDENTIAL_CSB("INVALID_CLIENT_CREDENTIAL_CSB", "idmf.iamapps.sso.oauth.error.invalid_client_credential_csb"),
   INVALID_CLIENT_ASSERTION("INVALID_CLIENT_ASSERTION", "idmf.iamapps.sso.oauth.error.invalid_client_assertion"),
   NO_CODE_CHALLENGE("NO_CODE_CHALLENGE", "idmf.iamapps.sso.oauth.error.no_code_challenge"),
   CODE_CHALLENGE_MISMATCH("CODE_CHALLENGE_MISMATCH", "idmf.iamapps.sso.oauth.error.code_challenge_mismatch"),
   INVALID_AUTHORIZATION_HEADER("INVALID_AUTHORIZATION_HEADER", "idmf.iamapps.sso.oauth.error.invalid_authorization_header"),
   INVALID_ACCESS_TOKEN("INVALID_ACCESS_TOKEN", "idmf.iamapps.sso.oauth.error.invalid_access_token"),
   USER_ACCESS_REVOKED("USER_ACCESS_REVOKED", "idmf.iamapps.sso.oauth.error.user_access_revoked"),
   MISSING_PARAMETERS_CODE("MISSING_PARAMETERS_CODE", "idmf.iamapps.sso.oauth.error.missing_parameters_code"),
   INVALID_AUTHORIZATION_CODE("INVALID_AUTHORIZATION_CODE", "idmf.iamapps.sso.oauth.error.invalid_authorization_code"),
   NOT_ENABLED_REFRESHTOKEN("NOT_ENABLED_REFRESHTOKEN", "idmf.iamapps.sso.oauth.error.not_enabled_refreshtoken"),
   MISSING_PARAMETERS_REFRESHTOKEN("MISSING_PARAMETERS_REFRESHTOKEN", "idmf.iamapps.sso.oauth.error.missing_parameters_refreshtoken"),
   INVALID_REFRESH_TOKEN("INVALID_REFRESH_TOKEN", "idmf.iamapps.sso.oauth.error.invalid_refresh_token"),
   INVALID_MISSING_PARAMETERS_AUTHORIZE("INVALID_MISSING_PARAMETERS_AUTHORIZE", "idmf.iamapps.sso.oauth.error.invalid_missing_parameters_authorize"),
   INVALID_CLIENT_ID("INVALID_CLIENT_ID", "idmf.iamapps.sso.oauth.error.invalid_client_id"),
   APP_NOT_ENABLED("APP_NOT_ENABLED", "idmf.iamapps.sso.oauth.error.app_not_enabled"),
   USER_NOT_ASSIGNED("USER_NOT_ASSIGNED", "idmf.iamapps.sso.oauth.error.user_not_assigned"),
   INVALID_REDIRECT_URI("INVALID_REDIRECT_URI", "idmf.iamapps.sso.oauth.error.invalid_redirect_uri"),
   SCOPE_NOT_LISTED("SCOPE_NOT_LISTED", "idmf.iamapps.sso.oauth.error.scope_not_listed"),
   INVALID_RESPONSE_TYPE("INVALID_RESPONSE_TYPE", "idmf.iamapps.sso.oauth.error.invalid_response_type"),
   DISABLED_RESPONSE_TYPE("DISABLED_RESPONSE_TYPE", "idmf.iamapps.sso.oauth.error.disabled_response_type"),
   INVALID_QUERY_RESPONSE_MODE("INVALID_QUERY_RESPONSE_MODE", "idmf.iamapps.sso.oauth.error.invalid_query_response_mode"),
   NO_GRANT_TYPE("NO_GRANT_TYPE", "idmf.iamapps.sso.oauth.error.no_grant_type"),
   INVALID_GRANT_TYPE("INVALID_GRANT_TYPE", "idmf.iamapps.sso.oauth.error.invalid_grant_type"),
   INVALID_CLIENT_AUTHENTICATION("INVALID_CLIENT_AUTHENTICATION", "idmf.iamapps.sso.oauth.error.invalid_client_authentication"),
   MULTIPLE_CLIENT_AUTHENTICATION("MULTIPLE_CLIENT_AUTHENTICATION", "idmf.iamapps.sso.oauth.error.multiple_client_authentication"),
   MISSING_PARAMS_REVOKE("MISSING_PARAMS_REVOKE", "idmf.iamapps.sso.oauth.error.missing_params_revoke"),
   INVALID_TOKEN_TYPE_REVOKE("INVALID_TOKEN_TYPE_REVOKE", "idmf.iamapps.sso.oauth.error.invalid_token_type_revoke"),
   SIGNATURE_VERIFICATION_FAILED_CSJ("SIGNATURE_VERIFICATION_FAILED_CSJ", "idmf.iamapps.sso.oauth.error.signature_verification_failed_csj"),
   SIGNATURE_VERIFICATION_FAILED_PKJ("SIGNATURE_VERIFICATION_FAILED_PKJ", "idmf.iamapps.sso.oauth.error.signature_verification_failed_pkj"),
   GET_NOT_SUPPORTED_TOKEN("GET_NOT_SUPPORTED_TOKEN", "idmf.iamapps.sso.oauth.error.get_not_supported_token"),
   GET_NOT_SUPPORTED_USERINFO("GET_NOT_SUPPORTED_USERINFO", "idmf.iamapps.sso.oauth.error.get_not_supported_userinfo"),
   INVALID_CALLBACK_URL("INVALID_CALLBACK_URL", "idmf.iamapps.sso.oauth.error.invalid_callback_url"),
   INVALID_KEY_ALGORITHM("INVALID_KEY_ALGORITHM", "idmf.iamapps.sso.oauth.error.invalid_key_algorithm"),
   ALGORITHM_NOT_FOUND("ALGORITHM_NOT_FOUND", "idmf.iamapps.sso.oauth.error.algorithm_not_found"),
   INVALID_HS_KEY_ALGORITHM("INVALID_HS_KEY_ALGORITHM", "idmf.iamapps.sso.oauth.error.invalid_hs_key_algorithm"),
   DUPLICATE_REDIRECT_URL("DUPLICATE_REDIRECT_URL", "idmf.iamapps.sso.oauth.error.duplicate_redirect_url"),
   GET_NOT_SUPPORTED_REVOKE("GET_NOT_SUPPORTED_REVOKE", "idmf.iamapps.sso.oauth.error.get_not_supported_revoke"),
   CODE_VERIFIER_NOT_FOUND("CODE_VERIFIER_NOT_FOUND", "idmf.iamapps.sso.oauth.error.invalid_pkce"),
   PKCE_ENABLE_FOR_NONE_AUTH("PKCE_ENABLE_FOR_NONE_AUTH", "idmf.iamapps.sso.oauth.error.pkce_enable_for_none_auth"),
   MISMATCH_TOKEN_REQUEST("MISMATCH_TOKEN_REQUEST", "idmf.iamapps.sso.oauth.error.mismatch_token_request"),
   CODE_VERIFIER_LENGTH("CODE_VERIFIER_LENGTH", "idmf.iamapps.sso.oauth.error.code_verifier_length"),
   OPENID_SCOPE_NOT_LISTED("OPENID_SCOPE_NOT_LISTED", "idmf.iamapps.sso.oauth.error.openid_scope_not_listed"),
   OPENID_SCOPE_REQUIRED("OPENID_SCOPE_REQUIRED", "idmf.iamapps.sso.oauth.error.openid_scope_required");

   private final String message;
   private final String i18nMsg;

   private IDMOAuthErrorCode(String message) {
      this.message = message;
      this.i18nMsg = null;
   }

   private IDMOAuthErrorCode(String message, String i18nMsg) {
      this.message = message;
      this.i18nMsg = i18nMsg;
   }

   public String getMessage() {
      return this.message;
   }

   public String getI18nMsg() throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      if (this.i18nMsg == null) {
         throw new Exception("No Message Found.");
      } else {
         return rb.getString(this.i18nMsg);
      }
   }

   public String getI18nMsgWithValue(String... value) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      if (this.i18nMsg == null) {
         throw new Exception("No Message Found.");
      } else {
         return MessageFormat.format(rb.getString(this.i18nMsg), value);
      }
   }
}
