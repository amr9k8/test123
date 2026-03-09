package com.manageengine.ads.fw.oauth;

import com.manageengine.ads.fw.oauth.exception.OAuthException;
import java.util.Arrays;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

public class OAuthGrant {
   private String grantType;
   public static final String AUTHORIZATION_CODE = "authorization_code";
   public static final String REFRESH_TOKEN = "refresh_token";
   public static final String JWT_BEARER = "urn:ietf:params:oauth:grant-type:jwt-bearer";
   public static final String CLIENT_CREDENTIALS = "client_credentials";
   public static final JSONArray AUTHORIZATION_CODE_PARAMS = new JSONArray(Arrays.asList("client_id", "client_secret", "code", "redirect_uri", "scope"));
   public static final JSONArray REFRESH_TOKEN_PARAMS = new JSONArray(Arrays.asList("client_id", "client_secret", "refresh_token"));
   public static final JSONArray CLIENT_CREDENTIALS_PARAMS = new JSONArray(Arrays.asList("client_id", "client_secret", "scope"));
   public static final JSONArray JWT_BEARER_PARAMS = new JSONArray(Arrays.asList("assertion"));
   private static final JSONObject REQUIRED_PARAMS = new JSONObject(
      new JSONTokener(
         "{\"authorization_code\":"
            + AUTHORIZATION_CODE_PARAMS
            + ",\""
            + "refresh_token"
            + "\":"
            + REFRESH_TOKEN_PARAMS
            + ",\""
            + "urn:ietf:params:oauth:grant-type:jwt-bearer"
            + "\":"
            + JWT_BEARER_PARAMS
            + ",\""
            + "client_credentials"
            + "\":"
            + CLIENT_CREDENTIALS_PARAMS
            + "}"
      )
   );

   public OAuthGrant() {
   }

   public OAuthGrant(String grantType) {
      this.grantType = grantType;
   }

   public String getGrantType() throws OAuthException {
      if (this.grantType != null) {
         return this.grantType;
      } else {
         throw new OAuthException("Grant type is not set");
      }
   }

   public JSONArray getRequiredParams() throws OAuthException {
      if (REQUIRED_PARAMS.has(this.grantType)) {
         return REQUIRED_PARAMS.getJSONArray(this.grantType);
      } else {
         throw new OAuthException("Grant type is not supported");
      }
   }
}
