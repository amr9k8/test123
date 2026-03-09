package com.manageengine.ads.fw.oauth;

import com.manageengine.ads.fw.common.credentials.BaseCredential;
import com.manageengine.ads.fw.common.credentials.types.Oauth2Credentials;
import com.manageengine.ads.fw.oauth.environment.Environment;
import java.text.MessageFormat;
import java.util.Iterator;
import org.json.JSONObject;

public class AuthRequestIBuilder {
   private String response_type = "code";
   private String redirect_uri = "https://identitymanager.manageengine.com/api/public/v1/oauth/redirect";
   private String prompt = "consent";
   Environment env;
   private String[] params = null;
   private JSONObject additionalURLParams;
   protected OAuthState state = new OAuthState();
   private BaseCredential baseCred;
   private String scope;
   private String appendToScope = null;

   public AuthRequestIBuilder(String envName, BaseCredential baseCred, String[] params) {
      this.params = params;
      if (envName != null && baseCred != null) {
         this.env = Environment.getEnvironment(envName);
         this.params = params;
         this.baseCred = baseCred;
         this.scope = this.env.mailScope();
      } else {
         throw new NullPointerException("Environment or appDetails missing");
      }
   }

   public String getAuthUrl() throws NullPointerException {
      if (this.env != null) {
         return MessageFormat.format(this.env.loginUrl(), this.params);
      } else {
         throw new NullPointerException("Environment is not set");
      }
   }

   public String getAuthUrlParameters() {
      StringBuilder urlParameters = new StringBuilder();
      String additionalParams = this.getAdditionalURLParams();
      urlParameters.append("client_id=" + ((Oauth2Credentials)this.baseCred).getClientKey());
      urlParameters.append("&response_type=" + this.response_type);
      urlParameters.append("&scope=" + (this.appendToScope != null ? this.scope + " " + this.appendToScope : this.scope));
      urlParameters.append("&redirect_uri=" + this.redirect_uri);
      urlParameters.append("&prompt=" + this.prompt);

      try {
         urlParameters.append("&state=" + this.state.toEncryptedState());
      } catch (Exception var4) {
         urlParameters.append("&state=" + this.state.getParam());
      }

      if (additionalParams != null) {
         urlParameters.append(additionalParams);
      }

      return urlParameters.toString();
   }

   public void setScope(String scope) {
      this.scope = scope;
   }

   @Override
   public String toString() {
      return this.getAuthUrl() + "?" + this.getAuthUrlParameters();
   }

   private String getAdditionalURLParams() {
      if (this.additionalURLParams != null && this.additionalURLParams.length() > 0) {
         StringBuilder urlParams = new StringBuilder();
         Iterator additionalURLParamsKeys = this.additionalURLParams.keys();

         while (additionalURLParamsKeys.hasNext()) {
            urlParams.append("&");
            String key = (String)additionalURLParamsKeys.next();
            urlParams.append(key + "=" + this.additionalURLParams.getString(key));
         }

         return urlParams.toString();
      } else {
         return null;
      }
   }

   public void setRedirectUri(String redirect_uri) {
      this.redirect_uri = redirect_uri;
   }

   public void setResponseType(String response_type) {
      this.response_type = response_type;
   }

   public void setPrompt(String prompt) {
      this.prompt = prompt;
   }

   public void setState(OAuthState state) {
      this.state = state;
   }

   public void setAdditionalURLParams(JSONObject additionalURLParams) {
      this.additionalURLParams = additionalURLParams;
   }

   public void appendToScope(String appendToScope) {
      this.appendToScope = appendToScope;
   }
}
