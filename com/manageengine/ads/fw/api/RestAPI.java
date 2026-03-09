package com.manageengine.ads.fw.api;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.authorization.authtoken.ADSAuthToken;
import com.manageengine.ads.fw.authorization.authtoken.ADSAuthTokenErrorHandler;
import com.manageengine.ads.fw.authorization.authtoken.ADSAuthTokenHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.ProductDataProvider;
import com.manageengine.ads.fw.util.StrUtil;
import java.net.URLEncoder;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class RestAPI extends com.manageengine.ads.fw.common.api.RestAPI implements RestAPIConstants {
   private static Logger out = Logger.getLogger("ADSLogger");
   protected String responseText = null;
   protected JSONObject responseHeaders = null;
   protected Integer readTimeout = null;
   private Long productId = null;
   private Properties requestHeaders;

   public RestAPI() {
   }

   public RestAPI(Long productId) {
      this.productId = productId;
   }

   public RestAPI(Integer readTimeout) {
      this.readTimeout = readTimeout;
   }

   public void execute(Long productId, String apiName) throws Exception {
      try {
         this.productId = productId;
         this.execute(RestAPIUtil.getAPIId(productId, apiName), new Properties());
      } catch (Exception var4) {
         throw new Exception(var4.getMessage());
      }
   }

   public void execute(Long productId, String apiName, Properties params) throws Exception {
      try {
         this.productId = productId;
         this.execute(RestAPIUtil.getAPIId(productId, apiName), params);
      } catch (Exception var5) {
         throw new Exception(var5.getMessage());
      }
   }

   public void execute(Long apiId, Properties params) throws Exception {
      try {
         StringBuilder url = new StringBuilder();
         url.append(RestAPIUtil.getAPIURL(apiId, this.productId));
         this.execute(apiId, url, params);
      } catch (Exception var4) {
         throw new Exception(var4.getMessage());
      }
   }

   public void execute(StringBuilder url, Properties params) throws Exception {
      try {
         this.responseText = RestAPIUtil.getConnectionResult(url.toString(), params, false);
      } catch (Exception var4) {
         out.log(Level.INFO, " ", (Throwable)var4);
         throw new Exception(var4.getMessage());
      }
   }

   public void execute(StringBuilder url, Properties params, Boolean isParamEncoded) throws Exception {
      try {
         this.responseText = RestAPIUtil.getConnectionResult(url.toString(), params, isParamEncoded);
      } catch (Exception var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
         throw new Exception(var5.getMessage());
      }
   }

   public void execute(Long apiId, StringBuilder url, Properties params) throws Exception {
      try {
         if (RestAPIUtil.isParameterAuthorized(apiId, params)) {
            StringBuilder paramsStr = new StringBuilder();
            ADSAuthToken token = null;
            JSONObject apiDetails = RestAPIUtil.getAPIDetails(apiId);
            String httpMethod = RestAPIUtil.getAPIRequestMethod(apiDetails);
            boolean isTokenHandshake = apiDetails.getBoolean("TOKEN_HANDSHAKE");
            boolean isExternalApi = apiDetails.getBoolean("IS_EXTERNAL_API");
            boolean isExcludedAPI = getTokenHandshakeExcludedAPIs().contains(apiDetails.optString("API_NAME", null));
            if (isTokenHandshake && !isExcludedAPI && RestAPIUtil.checkApiExists(this.productId, "GET_REFRESH_TOKEN")) {
               token = ADSAuthTokenHandler.fetchAccessToken(this.productId);
               this.requestHeaders = new Properties();
               this.requestHeaders.setProperty("Authorization", "FwToken " + URLEncoder.encode(token.getToken()));
            } else if (isExternalApi) {
               token = ADSAuthTokenHandler.getExternalApiAuthToken(this.productId, params.get("BEARER_SCOPE").toString());
               this.requestHeaders = new Properties();
               this.requestHeaders.setProperty("Authorization", "Bearer " + URLEncoder.encode(token.getToken()));
               if (params.get("BEARER_SCOPE") != null) {
                  params.remove("BEARER_SCOPE");
               }
            } else if (httpMethod.equalsIgnoreCase(com.manageengine.ads.fw.common.api.RestAPI.HTTPMethod.GET.toString())) {
               this.requestHeaders = new Properties();
               Properties var10000 = this.requestHeaders;
               StringBuilder var10002 = new StringBuilder().append("HANDSHAKE_KEY ");
               RestAPIKey.getInstance();
               var10000.setProperty("Authorization", var10002.append(URLEncoder.encode(RestAPIKey.getKey())).toString());
            } else {
               StringBuilder var10001 = new StringBuilder().append("&HANDSHAKE_KEY=");
               RestAPIKey.getInstance();
               paramsStr.append(var10001.append(URLEncoder.encode(RestAPIKey.getKey())).toString());
            }

            ProductDataProvider productDataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
            if (productDataProvider != null) {
               Properties additionalParams = productDataProvider.getAdditionalRestAPIParams(this.productId, apiId);
               if (additionalParams != null && !additionalParams.isEmpty()) {
                  params.putAll(additionalParams);
               }
            }

            Enumeration e = params.keys();

            while (e.hasMoreElements()) {
               String key = (String)e.nextElement();
               paramsStr.append("&" + key + "=" + params.get(key));
            }

            String productName = CommonUtil.getProductName();
            String appDN = CommonUtil.getApplicationDomainName();
            paramsStr.append("&PRODUCT_NAME=" + URLEncoder.encode(productName));
            if (AuthUtil.getUserCredential() != null) {
               Credential userCredential = AuthUtil.getUserCredential();
               String loginName = userCredential.getLoginName();
               String domainName = userCredential.getDomainName();
               String serviceName = userCredential.getServiceName();
               paramsStr.append("&userName=" + URLEncoder.encode(loginName));
               paramsStr.append("&domainName=" + URLEncoder.encode(domainName));
               paramsStr.append("&serviceName=" + URLEncoder.encode(serviceName));
               paramsStr.append("&isProductUser" + (domainName.equals(appDN) ? "=true" : "=false"));
            }

            this.responseText = RestAPIUtil.getConnectionResult(url.toString(), paramsStr.toString(), this.requestHeaders, httpMethod);
            if (isTokenHandshake && !isExcludedAPI) {
               if (ADSAuthTokenErrorHandler.isEquals("AT001", this.responseText)) {
                  ADSAuthTokenHandler.removeToken(token);
                  this.requestHeaders = new Properties();
                  this.requestHeaders
                     .setProperty("Authorization", "FwToken " + URLEncoder.encode(ADSAuthTokenHandler.fetchAccessToken(this.productId).getToken()));
                  this.responseText = RestAPIUtil.getConnectionResult(url.toString(), paramsStr.toString(), this.requestHeaders, httpMethod);
               } else if (ADSAuthTokenErrorHandler.isEquals("AT002", this.responseText) || ADSAuthTokenErrorHandler.isEquals("AT004", this.responseText)) {
                  throw new Exception(this.responseText);
               }
            }
         }
      } catch (Exception var18) {
         if (isHandshakeFailed(var18.getMessage())) {
            this.responseText = var18.getMessage();
         } else {
            throw new Exception(var18.getMessage(), var18);
         }
      }
   }

   public static Set<String> getTokenHandshakeExcludedAPIs() {
      Set<String> excludedAPIs = new HashSet<>();
      excludedAPIs.add("GET_REFRESH_TOKEN");
      excludedAPIs.add("GET_ACCESS_TOKEN");
      excludedAPIs.add("HSKEY_AUTHENTICATOR");
      return excludedAPIs;
   }

   public boolean isResponseAvailable() {
      return this.responseText != null && !this.responseText.equals("");
   }

   public boolean isCommunicationFailed() {
      JSONObject response = this.getResponseJSON();
      return response == null ? false : isHandshakeFailed(response.toString());
   }

   private static boolean isHandshakeFailed(String responseText) {
      try {
         JSONObject result = new JSONObject(responseText);
         return result.length() > 0 && result.has("ERROR_CODE") && result.optString("ERROR_CODE").equals("00000003");
      } catch (Exception var2) {
         out.log(Level.FINE, "Unable to check whether handshake is failed.", (Throwable)var2);
         return false;
      }
   }

   public String getResponseText() throws Exception {
      if (this.isResponseAvailable()) {
         JSONObject responseObj = null;

         try {
            responseObj = new JSONObject(this.responseText);
         } catch (Exception var3) {
            out.log(Level.FINE, var3.getMessage());
         }

         if (responseObj != null && responseObj.has("ERROR_CODE") && responseObj.has("STATUS_MESSAGE") && responseObj.has("SEVERITY")) {
            throw new Exception(this.responseText);
         }
      }

      return this.responseText;
   }

   public JSONObject getResponseJSON() {
      try {
         return new JSONObject(this.responseText);
      } catch (Exception var2) {
         out.log(Level.INFO, " ", (Throwable)var2);
         return null;
      }
   }

   public byte[] getConnectionData(Long productId, String apiName, Properties params) throws Exception {
      Long apiId = RestAPIUtil.getAPIId(productId, apiName);
      StringBuilder url = new StringBuilder(RestAPIUtil.getAPIURL(apiId));
      return this.getConnectionData(apiId, url, params);
   }

   public byte[] getConnectionData(Long apiId, StringBuilder url, Properties params) throws Exception {
      byte[] result = null;

      try {
         boolean includeHeaders = Boolean.parseBoolean(params.getProperty("includeHeaders"));
         if (!RestAPIUtil.isParameterAuthorized(apiId, params)) {
            return result;
         } else {
            StringBuilder paramsStr = new StringBuilder();
            Enumeration e = params.keys();

            while (e.hasMoreElements()) {
               String key = (String)e.nextElement();
               paramsStr.append("&" + key + "=" + params.get(key));
            }

            String productName = CommonUtil.getProductName();
            String appDN = CommonUtil.getApplicationDomainName();
            paramsStr.append("&PRODUCT_NAME=" + URLEncoder.encode(productName, "UTF-8"));
            StringBuilder var10001 = new StringBuilder().append("&HANDSHAKE_KEY=");
            RestAPIKey.getInstance();
            paramsStr.append(var10001.append(URLEncoder.encode(RestAPIKey.getKey(), "UTF-8")).toString());
            if (AuthUtil.getUserCredential() != null) {
               Credential userCredential = AuthUtil.getUserCredential();
               String loginName = userCredential.getLoginName();
               String domainName = userCredential.getDomainName();
               String serviceName = userCredential.getServiceName();
               paramsStr.append("&userName=" + URLEncoder.encode(loginName, "UTF-8"));
               paramsStr.append("&domainName=" + URLEncoder.encode(domainName, "UTF-8"));
               paramsStr.append("&serviceName=" + URLEncoder.encode(serviceName, "UTF-8"));
               paramsStr.append("&isProductUser" + (domainName.equals(appDN) ? "=true" : "=false"));
            }

            JSONObject connectionData = RestAPIUtil.getConnectionData(url.toString(), paramsStr.toString(), includeHeaders, this.readTimeout);
            if (includeHeaders) {
               this.responseHeaders = connectionData.getJSONObject("headers");
            }

            return (byte[])connectionData.get("data");
         }
      } catch (Exception var13) {
         throw new Exception(var13.getMessage());
      }
   }

   public JSONObject getResponseHeaders() {
      return this.responseHeaders;
   }

   public void setRequestHeaders(Properties headers) {
      this.requestHeaders = headers;
   }

   public static boolean setUserCredentialsForRestAPI(HttpServletRequest request, JSONObject filterParams) {
      String userName = request.getParameter("userName");
      String domainName = request.getParameter("domainName");
      String isProductUser = request.getParameter("isProductUser");
      if (!StrUtil.isEmpty(userName) && !StrUtil.isEmpty(domainName) && !StrUtil.isEmpty(isProductUser) && RestAPIUtil.isRestAPIRequest(request, filterParams)) {
         Properties properties = new Properties();
         properties.put("userName", userName);
         properties.put("domainName", domainName);
         if (request.getParameterMap().containsKey("serviceName")) {
            properties.put("serviceName", request.getParameter("serviceName"));
         }

         if (request.getParameterMap().containsKey("isProductUser")) {
            properties.put("isProductUser", request.getParameter("isProductUser"));
         }

         return setUserCredentials(properties);
      } else {
         return false;
      }
   }

   public static boolean setUserCredentials(Properties properties) {
      String userName = properties.getProperty("userName");
      String domainName = properties.getProperty("domainName");
      String serviceName = properties.getProperty("serviceName");
      String isProductUser = properties.getProperty("isProductUser");
      if (!StrUtil.isEmpty(userName) && !StrUtil.isEmpty(serviceName) && !StrUtil.isEmpty(isProductUser)) {
         if (Boolean.parseBoolean(isProductUser)) {
            domainName = CommonUtil.getApplicationDomainName();
         }

         Credential credential = ADSAuthTokenHandler.getADSAuthTokenInterface().constructCredential(userName, serviceName, domainName);
         if (!credential.isEmpty() && (AuthUtil.getUserCredential() == null || !AuthUtil.getUserCredential().getAccountId().equals(credential.getAccountId()))) {
            AuthUtil.setUserCredential(credential);
            return true;
         }
      }

      return false;
   }
}
