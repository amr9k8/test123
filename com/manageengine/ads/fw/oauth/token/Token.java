package com.manageengine.ads.fw.oauth.token;

import java.util.concurrent.TimeUnit;
import org.json.JSONObject;
import org.json.JSONPropertyName;

public class Token {
   private static final Integer FACTOR_OF_SAFETY = 600;
   private String accessToken = null;
   private String refreshToken = null;
   private long expiresIn = 0L;
   private long accessTokenExpiry = 0L;

   public Token(JSONObject token) {
      this.accessToken = token.optString("access_token", null);
      this.refreshToken = token.optString("refresh_token", null);
      this.expiresIn = token.optLong("expires_in");
      this.accessTokenExpiry = token.has("access_token_expiry")
         ? token.getLong("access_token_expiry")
         : System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(this.expiresIn - FACTOR_OF_SAFETY.intValue());
   }

   public Token(String accessToken, String refreshToken, Long accessTokenExpiry) {
      this.accessToken = accessToken;
      this.refreshToken = refreshToken;
      this.accessTokenExpiry = accessTokenExpiry;
   }

   @JSONPropertyName("access_token")
   public String getAccessToken() {
      return this.accessToken;
   }

   @JSONPropertyName("refresh_token")
   public String getRefreshToken() {
      return this.refreshToken;
   }

   public long getExpiresIn() {
      return this.expiresIn;
   }

   public boolean isValid() {
      return System.currentTimeMillis() < this.accessTokenExpiry;
   }

   @JSONPropertyName("access_token_expiry")
   public long getAccessTokenExpiry() {
      return this.accessTokenExpiry;
   }
}
