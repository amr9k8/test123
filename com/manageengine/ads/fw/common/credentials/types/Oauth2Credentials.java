package com.manageengine.ads.fw.common.credentials.types;

import com.manageengine.ads.fw.common.credentials.BaseCredential;
import org.json.JSONException;
import org.json.JSONObject;

public class Oauth2Credentials extends BaseCredential {
   public static final String DEFAULT_TYPE = "OAUTH2";
   protected Long oauthClientDetailsId;
   protected String clientKey;
   protected String secretKey;
   protected String accessToken;
   protected String refreshToken;
   protected Long accessTokenExpirationTime;
   protected Long refreshTokenExpirationTime;
   protected String scope;
   protected String username;
   protected String password;
   protected Boolean isCustomCredential;

   public String getClientKey() {
      return this.clientKey;
   }

   public void setClientKey(String clientKey) {
      this.clientKey = clientKey;
   }

   public String getSecretKey() {
      return this.secretKey;
   }

   public void setSecretKey(String secretKey) {
      this.secretKey = secretKey;
   }

   public String getAccessToken() {
      return this.accessToken;
   }

   public void setAccessToken(String accessToken) {
      this.accessToken = accessToken;
   }

   public String getRefreshToken() {
      return this.refreshToken;
   }

   public void setRefreshToken(String refreshToken) {
      this.refreshToken = refreshToken;
   }

   public Long getAccessTokenExpirationTime() {
      return this.accessTokenExpirationTime;
   }

   public void setAccessTokenExpirationTime(Long accessTokenExpirationTime) {
      this.accessTokenExpirationTime = accessTokenExpirationTime;
   }

   public Long getRefreshTokenExpirationTime() {
      return this.refreshTokenExpirationTime;
   }

   public void setRefreshTokenExpirationTime(Long refreshTokenExpirationTime) {
      this.refreshTokenExpirationTime = refreshTokenExpirationTime;
   }

   public void setScope(String scope) {
      this.scope = scope;
   }

   public String getScope() {
      return this.scope;
   }

   public void setUsername(String username) {
      this.username = username;
   }

   public String getUsername() {
      return this.username;
   }

   public void setPassword(String password) {
      this.password = password;
   }

   public String getPassword() {
      return this.password;
   }

   public void setOauthClientDetailsId(Long oauthClientDetailsId) {
      this.oauthClientDetailsId = oauthClientDetailsId;
   }

   public Long getOauthClientDetailsId() {
      return this.oauthClientDetailsId;
   }

   public void setIsCustomCredential(Boolean isCustomCredential) {
      this.isCustomCredential = isCustomCredential;
   }

   public Boolean getIsCustomCredential() {
      return this.isCustomCredential;
   }

   @Override
   public JSONObject credentialJson(boolean hidePassword) throws JSONException {
      JSONObject credentialJson = new JSONObject();
      credentialJson.put("TYPE", "OAUTH2");
      credentialJson.put("CLIENT_KEY", this.getClientKey());
      credentialJson.put("USERNAME", this.getUsername());
      credentialJson.put("ACCESS_KEY", this.getClientKey());
      credentialJson.put("ACCESS_TOKEN", this.getAccessToken());
      credentialJson.put("ACCESS_TOKEN_EXPIRATION_TIME", this.getAccessTokenExpirationTime());
      credentialJson.put("REFRESH_TOKEN", this.getRefreshToken());
      credentialJson.put("AUTHENTICATION_SCHEME", "Bearer");
      if (!hidePassword) {
         credentialJson.put("PASSWORD", this.getPassword());
         credentialJson.put("SECRET_KEY", this.getSecretKey());
      }

      return credentialJson;
   }

   @Override
   public JSONObject getMinimalCredentialObject() {
      JSONObject credentialJson = new JSONObject();
      credentialJson.put("TYPE", "OAUTH2");
      if (this.getIsCustomCredential()) {
         credentialJson.put("CLIENT_KEY", this.getClientKey());
         credentialJson.put("ACCESS_KEY", this.getClientKey());
      }

      credentialJson.put("USERNAME", this.username);
      credentialJson.put("AUTH_CREDENTIAL_NAME", this.authCredName);
      credentialJson.put("DESCRIPTION", this.description);
      return credentialJson;
   }

   @Override
   public String getAuthorizationToken() {
      return this.getAccessToken();
   }

   @Override
   public boolean hasExpiry() {
      return this.getRefreshTokenExpirationTime() != null;
   }

   @Override
   public Long getExpiry() {
      return this.getRefreshTokenExpirationTime();
   }
}
