package com.manageengine.ads.fw.oauth.token;

import com.manageengine.ads.fw.common.credentials.BaseCredential;
import com.manageengine.ads.fw.common.credentials.types.GoogleCertAuthCredential;
import com.manageengine.ads.fw.common.credentials.types.Oauth2Credentials;
import com.manageengine.ads.fw.common.util.AssertionUtil;
import com.manageengine.ads.fw.common.util.HttpUtil;
import com.manageengine.ads.fw.oauth.OAuthGrant;
import com.manageengine.ads.fw.oauth.environment.Environment;
import com.manageengine.ads.fw.oauth.exception.OAuthException;
import com.manageengine.ads.fw.oauth.util.OAuthUtil;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.text.MessageFormat;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONArray;
import org.json.JSONObject;

public class TokenRequest {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private String[] params = null;
   private Environment env;
   private BaseCredential authCred;
   private OAuthGrant grantType;
   private String redirect_uri = "https://identitymanager.manageengine.com/api/public/v1/oauth/redirect";
   private JSONObject additionalURLParams;
   private String scope = null;
   private JSONObject proxySetting = null;
   private String algorithm = "RS256";

   public TokenRequest(String envName, BaseCredential authCred, OAuthGrant grantType, String[] params) {
      this(Environment.getEnvironment(envName), authCred, grantType, params);
   }

   public TokenRequest(Environment env, BaseCredential authCred, OAuthGrant grantType, String[] params) {
      this.env = env;
      this.grantType = grantType;
      this.params = params;
      this.authCred = authCred;
   }

   private String getTokenUrl() {
      AssertionUtil.isNotNull(this.env);
      return MessageFormat.format(this.env.tokenProvider(), this.params);
   }

   private String getTokenUrlParameters() throws OAuthException, UnsupportedEncodingException {
      AssertionUtil.isNotNull(this.grantType);
      AssertionUtil.isNotNull(this.authCred);
      StringBuilder urlParameters = new StringBuilder();
      JSONArray requiredParams = this.grantType.getRequiredParams();
      urlParameters.append("grant_type=" + this.grantType.getGrantType());

      for (int i = 0; i < requiredParams.length(); i++) {
         urlParameters.append("&" + requiredParams.getString(i) + "=" + this.getParamValueByName(requiredParams.getString(i)));
      }

      return urlParameters.toString();
   }

   private String getParamValueByName(String paramName) throws OAuthException, UnsupportedEncodingException {
      switch (paramName) {
         case "client_id":
            return ((Oauth2Credentials)this.authCred).getClientKey();
         case "client_secret":
            return URLEncoder.encode(((Oauth2Credentials)this.authCred).getSecretKey(), "UTF-8");
         case "redirect_uri":
            return this.redirect_uri;
         case "code":
            return this.additionalURLParams != null && this.additionalURLParams.has("code") ? this.additionalURLParams.getString("code") : null;
         case "scope":
            return this.scope != null ? this.scope : this.env.mailScope();
         case "refresh_token":
            return this.additionalURLParams != null && this.additionalURLParams.has("refresh_token")
               ? this.additionalURLParams.getString("refresh_token")
               : null;
         case "assertion":
            return this.getAssertion();
         default:
            throw new OAuthException(paramName + " is not provided");
      }
   }

   private String getAssertion() throws OAuthException {
      Long now = System.currentTimeMillis() / 1000L;
      JSONObject payLoad = new JSONObject();
      payLoad.put("iss", ((GoogleCertAuthCredential)this.authCred).getClientEmail());
      payLoad.put("aud", this.env.tokenProvider());
      payLoad.put("iat", now);
      payLoad.put("exp", now + 3600L);
      payLoad.put("sub", this.additionalURLParams.getString("FROM_MAIL_ID"));
      payLoad.put("scope", this.env.mailScope());
      return this.signToken(payLoad, this.algorithm);
   }

   public String signToken(JSONObject payLoad, String algorithm) throws OAuthException {
      String tokenStr = null;

      try {
         String privateKeyStr = ((GoogleCertAuthCredential)this.authCred).getPrivateKey();
         privateKeyStr = privateKeyStr.replaceAll("-----END PRIVATE KEY-----", "").replaceAll("-----BEGIN PRIVATE KEY-----", "").replaceAll("\n", "").trim();
         byte[] data = Base64.decodeBase64(privateKeyStr.getBytes());
         KeyFactory keyFactory = KeyFactory.getInstance("RSA");
         PrivateKey privateKey = keyFactory.generatePrivate(new PKCS8EncodedKeySpec(data));
         JwtBuilder tokenBuilder = Jwts.builder();
         tokenBuilder.setPayload(payLoad.toString());
         tokenBuilder.setHeaderParam("alg", algorithm);
         tokenBuilder.setHeaderParam("kid", ((GoogleCertAuthCredential)this.authCred).getPrivateKeyId());
         tokenBuilder.setHeaderParam("type", "JWT");
         if (algorithm.equals("RS256")) {
            tokenBuilder.signWith(SignatureAlgorithm.RS256, privateKey);
         } else if (algorithm.equals("RS384")) {
            tokenBuilder.signWith(SignatureAlgorithm.RS384, privateKey);
         } else {
            if (!algorithm.equals("RS512")) {
               throw new Exception(algorithm + " algorithm not supported to generate JWT Token");
            }

            tokenBuilder.signWith(SignatureAlgorithm.RS512, privateKey);
         }

         return tokenBuilder.compact();
      } catch (Exception var9) {
         throw new OAuthException("Error occurred while signing JWT token");
      }
   }

   public Token getToken() throws OAuthException {
      JSONObject headers = new JSONObject();
      headers.put("Content-Type", "application/x-www-form-urlencoded");
      HttpUtil.HttpResult response = null;

      try {
         response = OAuthUtil.handleAPIRequest(this.getTokenUrl(), "POST", this.getTokenUrlParameters(), headers, this.proxySetting);
         if (response.isSuccess()) {
            return new Token(response.getContentAsJSONObject());
         } else {
            throw new OAuthException(this.parseError(response.getContentAsJSONObject()));
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception occured while getting OAuth token", (Throwable)var4);
         throw new OAuthException(var4.getMessage());
      }
   }

   private String parseError(JSONObject responseObject) {
      logger.log(Level.INFO, "Error while getting token: " + responseObject.getString("error_description"));
      return responseObject.getString("error");
   }

   public void setProxySetting(JSONObject proxySetting) {
      this.proxySetting = proxySetting;
   }

   public void setAdditionalURLParams(JSONObject additionalURLParams) {
      this.additionalURLParams = additionalURLParams;
   }

   public void setRedirectUri(String redirect_uri) {
      this.redirect_uri = redirect_uri;
   }

   public void setScope(String scope) {
      this.scope = scope;
   }

   public void setAlgorith(String algorithm) {
      this.algorithm = algorithm;
   }
}
