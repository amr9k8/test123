package com.manageengine.ads.fw.common.api;

import com.manageengine.ads.fw.common.util.HttpClientUtil;
import java.lang.reflect.Method;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.http.NameValuePair;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.entity.UrlEncodedFormEntity;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.client.utils.URIBuilder;
import org.apache.http.entity.ContentType;
import org.apache.http.entity.StringEntity;
import org.apache.http.message.BasicNameValuePair;
import org.apache.http.util.EntityUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class AuthenticationUtil implements AuthenticationConstants {
   private static final Logger LOGGER = Logger.getLogger(AuthenticationUtil.class.getName());

   public static String getBasicAuth(String email, String password) throws Exception {
      return getBasicAuth(email + ":" + password);
   }

   public static String getBasicAuthUsingToken(String email, String token) throws Exception {
      return getBasicAuth(email + "/token:" + token);
   }

   public static String getBasicAuth(String login) throws Exception {
      Object encodedValue = null;
      Class<?> base64 = Class.forName("java.util.Base64");
      Method method = base64.getMethod("getEncoder");
      Object encoderObject = method.invoke(null);
      Method encodeMethod = encoderObject.getClass().getDeclaredMethod("encodeToString", byte[].class);
      encodedValue = encodeMethod.invoke(encoderObject, login.getBytes());
      return "Basic " + encodedValue.toString();
   }

   public static JSONObject getOAuthAccessTokenAuthBody(
      String grantType, String scope, String userName, String password, String clientId, String clientSecretId
   ) {
      JSONObject auth = new JSONObject();
      auth.put("grant_type", grantType);
      auth.put("scope", scope);
      if (userName != null) {
         auth.put("username", userName);
      }

      if (password != null) {
         auth.put("password", password);
      }

      auth.put("client_id", clientId);
      auth.put("client_secret", clientSecretId);
      return auth;
   }

   public static String getOAuth(
      String protocol, String host, String apiUrl, String grantType, String scope, String userName, String password, String clientId, String clientSecretId
   ) throws Exception {
      URL serverUrl = new URL(protocol, host, apiUrl);
      return getOAuth(serverUrl, getOAuthAccessTokenAuthBody(grantType, scope, userName, password, clientId, clientSecretId));
   }

   public static String getOAuth(
      String protocol,
      String host,
      int port,
      String apiUrl,
      String grantType,
      String scope,
      String userName,
      String password,
      String clientId,
      String clientSecretId
   ) throws Exception {
      URL serverUrl = new URL(protocol, host, port, apiUrl);
      return getOAuth(serverUrl, getOAuthAccessTokenAuthBody(grantType, scope, userName, password, clientId, clientSecretId));
   }

   public static String getOAuth(URL serverUrl, String grantType, String scope, String userName, String password, String clientId, String clientSecretId) throws Exception {
      return getOAuth(serverUrl, getOAuthAccessTokenAuthBody(grantType, scope, userName, password, clientId, clientSecretId));
   }

   public static String getOAuth(String protocol, String host, String apiUrl, JSONObject auth) throws Exception {
      URL serverUrl = new URL(protocol, host, apiUrl);
      return getOAuth(serverUrl, auth);
   }

   public static String getOAuth(String protocol, String host, int port, String apiUrl, JSONObject auth) throws Exception {
      URL serverUrl = new URL(protocol, host, port, apiUrl);
      return getOAuth(serverUrl, auth);
   }

   public static String getOAuth(URL serverUrl, JSONObject auth) throws Exception {
      String response = null;
      String token = null;

      try {
         HttpPost method = new HttpPost(serverUrl.toString());
         method.setConfig(RequestConfig.custom().setSocketTimeout(10000).build());
         method.setHeader("Content-Type", ContentType.APPLICATION_JSON.getMimeType());
         StringEntity authen = new StringEntity(auth.toString(), StandardCharsets.UTF_8);
         method.setEntity(authen);
         CloseableHttpResponse resp = HttpClientUtil.getConcurrentHttpClientWithProxy().execute(method);
         response = EntityUtils.toString(resp.getEntity());
         JSONObject jsonstring = new JSONObject(response);
         return jsonstring.has("error") ? null : "Bearer " + jsonstring.optString("access_token", null);
      } catch (Exception var8) {
         LOGGER.log(Level.WARNING, "Response in AuthenticationUtil.getOAuth method : {0}", response);
         LOGGER.log(Level.SEVERE, "Exception occured in AuthenticationUtil.getOAuth method : ", (Throwable)var8);
         throw var8;
      }
   }

   public static JSONArray getOAuthV2AccessTokenAuthBody(String refreshToken, String scope, String clientId, String clientSecretId, String redirectURI) {
      JSONArray auth = new JSONArray();
      JSONObject temp = new JSONObject();
      temp.put("KEY", "refresh_token");
      temp.put("VALUE", refreshToken);
      auth.put(temp);
      temp = new JSONObject();
      temp.put("KEY", "grant_type");
      temp.put("VALUE", "refresh_token");
      auth.put(temp);
      temp = new JSONObject();
      temp.put("KEY", "scope");
      temp.put("VALUE", scope);
      auth.put(temp);
      temp = new JSONObject();
      temp.put("KEY", "client_id");
      temp.put("VALUE", clientId);
      auth.put(temp);
      temp = new JSONObject();
      temp.put("KEY", "client_secret");
      temp.put("VALUE", clientSecretId);
      auth.put(temp);
      temp = new JSONObject();
      temp.put("KEY", "redirect_uri");
      temp.put("VALUE", redirectURI);
      auth.put(temp);
      return auth;
   }

   public static JSONArray getOAuthV2SelfClientAccessTokenAuthBody(String scope, String clientId, String clientSecretId) {
      JSONArray auth = new JSONArray();
      JSONObject temp = new JSONObject();
      temp.put("KEY", "grant_type");
      temp.put("VALUE", "client_credentials");
      auth.put(temp);
      temp = new JSONObject();
      temp.put("KEY", "scope");
      temp.put("VALUE", scope);
      auth.put(temp);
      temp = new JSONObject();
      temp.put("KEY", "client_id");
      temp.put("VALUE", clientId);
      auth.put(temp);
      temp = new JSONObject();
      temp.put("KEY", "client_secret");
      temp.put("VALUE", clientSecretId);
      auth.put(temp);
      return auth;
   }

   public static JSONArray getOAuthV2RefreshTokenAuthBody(String generateToken, String clientId, String clientSecretId, String redirectURI) {
      JSONArray auth = new JSONArray();
      JSONObject temp = new JSONObject();
      temp.put("KEY", "code");
      temp.put("VALUE", generateToken);
      auth.put(temp);
      temp = new JSONObject();
      temp.put("KEY", "grant_type");
      temp.put("VALUE", "authorization_code");
      auth.put(temp);
      temp = new JSONObject();
      temp.put("KEY", "client_id");
      temp.put("VALUE", clientId);
      auth.put(temp);
      temp = new JSONObject();
      temp.put("KEY", "client_secret");
      temp.put("VALUE", clientSecretId);
      auth.put(temp);
      temp = new JSONObject();
      temp.put("KEY", "redirect_uri");
      temp.put("VALUE", redirectURI);
      auth.put(temp);
      return auth;
   }

   public static String getZOAuthV2AccessToken(URL serverUrl, JSONArray auth, String password) throws Exception {
      return "Zoho-oauthtoken " + getOAuthV2(serverUrl, auth, password).optString("access_token");
   }

   public static String getZOAuthV2AccessToken(String protocol, String host, String apiUrl, JSONArray auth, String password) throws Exception {
      return "Zoho-oauthtoken " + getOAuthV2(protocol, host, apiUrl, auth, password).optString("access_token");
   }

   public static String getOAuthV2AccessToken(URL serverUrl, JSONArray auth, String password) throws Exception {
      return "Bearer " + getOAuthV2(serverUrl, auth, password).optString("access_token");
   }

   public static String getOAuthV2AccessToken(String protocol, String host, String apiUrl, JSONArray auth, String password) throws Exception {
      return "Bearer " + getOAuthV2(protocol, host, apiUrl, auth, password).optString("access_token");
   }

   public static JSONObject getOAuthV2(String protocol, String host, String apiUrl, JSONArray auth) throws Exception {
      URL serverUrl = new URL(protocol, host, apiUrl);
      return getOAuthV2(serverUrl, auth, null);
   }

   public static JSONObject getOAuthV2(String protocol, String host, String apiUrl, JSONArray auth, String password) throws Exception {
      URL serverUrl = new URL(protocol, host, apiUrl);
      return getOAuthV2(serverUrl, auth, password);
   }

   public static JSONObject getOAuthV2(String protocol, String host, int port, String apiUrl, JSONArray auth) throws Exception {
      URL serverUrl = new URL(protocol, host, port, apiUrl);
      return getOAuthV2(serverUrl, auth, null);
   }

   public static JSONObject getOAuthV2(URL serverUrl, JSONArray auth, String password) throws Exception {
      String response = null;
      JSONObject responseJSON = null;

      try {
         HttpPost method = new HttpPost(serverUrl.toString());
         method.setConfig(RequestConfig.custom().setSocketTimeout(10000).build());
         method.setHeader("Content-Type", ContentType.APPLICATION_JSON.getMimeType());
         URI uri = null;
         URIBuilder uriBuilder = new URIBuilder(method.getURI());

         for (int i = 0; i < auth.length(); i++) {
            JSONObject temp = auth.getJSONObject(i);
            uriBuilder.addParameter(temp.optString("KEY"), temp.optString("VALUE").replace("$PASSWORD", password != null ? password : ""));
         }

         uri = uriBuilder.build();
         method.setURI(uri);
         CloseableHttpResponse resp = HttpClientUtil.getConcurrentHttpClientWithProxy().execute(method);
         response = EntityUtils.toString(resp.getEntity());
         return new JSONObject(response);
      } catch (Exception var10) {
         LOGGER.log(Level.WARNING, "Response in AuthenticationUtil.getOAuthV2 method : {0}", response);
         LOGGER.log(Level.SEVERE, "Exception occured in AuthenticationUtil.getOAuthV2 method : ", (Throwable)var10);
         throw var10;
      }
   }

   public static boolean revokeRefreshToken(String protocol, String host, String apiUrl, String refreshToken) throws Exception {
      URL serverUrl = new URL(protocol, host, apiUrl);
      JSONObject auth = new JSONObject();
      auth.put("token", refreshToken);
      return revokeRefreshToken(serverUrl, auth);
   }

   public static boolean revokeRefreshToken(String protocol, String host, String apiUrl, JSONObject auth) throws Exception {
      URL serverUrl = new URL(protocol, host, apiUrl);
      return revokeRefreshToken(serverUrl, auth);
   }

   public static boolean revokeRefreshToken(String protocol, String host, int port, String apiUrl, String refreshToken) throws Exception {
      URL serverUrl = new URL(protocol, host, port, apiUrl);
      JSONObject auth = new JSONObject();
      auth.put("token", refreshToken);
      return revokeRefreshToken(serverUrl, auth);
   }

   public static boolean revokeRefreshToken(String protocol, String host, int port, String apiUrl, JSONObject auth) throws Exception {
      URL serverUrl = new URL(protocol, host, port, apiUrl);
      return revokeRefreshToken(serverUrl, auth);
   }

   public static boolean revokeRefreshToken(URL serverUrl, JSONObject auth) throws Exception {
      String response = null;
      boolean status = false;

      try {
         HttpPost method = new HttpPost(serverUrl.toString());
         method.setConfig(RequestConfig.custom().setSocketTimeout(10000).build());
         method.setHeader("Content-Type", "application/x-www-form-urlencoded; charset=utf-8");
         method.setEntity(getBodyEntity(auth));
         CloseableHttpResponse resp = HttpClientUtil.getConcurrentHttpClientWithProxy().execute(method);
         response = EntityUtils.toString(resp.getEntity());
         LOGGER.log(Level.INFO, "Response in AuthenticationUtil.getOAuth revokeRefreshToken : {0}", response);
         JSONObject responseJSON = new JSONObject(response);
         return responseJSON.optString("status").equalsIgnoreCase("SUCCESS");
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occured in AuthenticationUtil.revokeRefreshToken method : ", (Throwable)var7);
         throw var7;
      }
   }

   public static UrlEncodedFormEntity getBodyEntity(JSONObject auth) throws Exception {
      ArrayList<NameValuePair> params = new ArrayList<>();

      for (String key : auth.keySet()) {
         params.add(new BasicNameValuePair(key, auth.opt(key).toString()));
      }

      return new UrlEncodedFormEntity(params, "UTF-8");
   }

   public static String getARJWTAuth(String protocol, String host, int port, String apiUrl, String userName, String password) throws Exception {
      String token = null;

      try {
         URL serverUrl = new URL(protocol, host, port, apiUrl);
         HttpPost method = new HttpPost(serverUrl.toString());
         method.setHeader("Content-Type", ContentType.APPLICATION_FORM_URLENCODED.getMimeType());
         List<NameValuePair> nvps = new ArrayList<>();
         nvps.add(new BasicNameValuePair("username", userName));
         nvps.add(new BasicNameValuePair("password", password));
         method.setEntity(new UrlEncodedFormEntity(nvps, StandardCharsets.UTF_8));
         CloseableHttpResponse resp = HttpClientUtil.getConcurrentHttpClientWithProxy().execute(method);
         token = EntityUtils.toString(resp.getEntity());
      } catch (Exception var11) {
         LOGGER.log(Level.WARNING, "Response in AuthenticationUtil.getARJWTAuth method : {0}", token);
         LOGGER.log(Level.SEVERE, "Exception occured in AuthenticationUtil.getARJWTAuth method : ", (Throwable)var11);
         throw var11;
      }

      return "AR-JWT " + token;
   }
}
