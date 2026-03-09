package com.manageengine.ads.fw.api;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.proxy.ProxyHandler;
import com.manageengine.ads.fw.common.ssl.ADSURLConnection;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.FileNotFoundException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.security.SecureRandom;
import java.text.MessageFormat;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.mail.internet.MimeUtility;
import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSession;
import org.apache.http.HttpHost;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPatch;
import org.apache.http.client.methods.HttpRequestBase;
import org.apache.http.conn.ssl.SSLConnectionSocketFactory;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClientBuilder;
import org.apache.http.ssl.SSLContexts;
import org.json.JSONArray;
import org.json.JSONObject;

public class CreatorV2API {
   private static Logger out = Logger.getLogger("ADSLogger");
   private JSONObject mandatoryParams = new JSONObject();
   private Boolean ignoreProxy = false;
   private static JSONObject deniedAccessState = new JSONObject();

   public CreatorV2API(String formPrivateLink, String reportPrivateLink, String ownerName, String applicationLinkName) throws Exception {
      this.setCreatorParams(formPrivateLink, reportPrivateLink, ownerName, applicationLinkName);
   }

   public CreatorV2API(String formPrivateLink, String reportPrivateLink, String ownerName, String applicationLinkName, Boolean ignoreProxy) throws Exception {
      this.setCreatorParams(formPrivateLink, reportPrivateLink, ownerName, applicationLinkName);
      this.ignoreProxy = ignoreProxy;
   }

   public CreatorV2API(String moduleName) {
      JSONObject creatorApiDetails = getCreatorDetails(moduleName);
      this.setCreatorParams(
         creatorApiDetails.optString("FORM_PRIVATE_LINK", null),
         creatorApiDetails.optString("REPORT_PRIVATE_LINK", null),
         creatorApiDetails.optString("OWNER_NAME", null),
         creatorApiDetails.optString("APP_LINK_NAME", null)
      );
   }

   private void setCreatorParams(String formPrivateLink, String reportPrivateLink, String ownerName, String applicationLinkName) {
      this.mandatoryParams.put("FORM_PRIVATE_LINK", formPrivateLink);
      this.mandatoryParams.put("REPORT_PRIVATE_LINK", reportPrivateLink);
      this.mandatoryParams.put("OWNER_NAME", ownerName);
      this.mandatoryParams.put("APP_LINK_NAME", applicationLinkName);
      deniedAccessState.put("RESPONSE_CODE", 404);
      deniedAccessState.put("RESPONSE_STR", "ads.creator.access.denied");
   }

   public JSONObject addRecord(String formLinkName, JSONObject parameters) {
      String creatorAPIURL = "https://creator.zoho.com/publishapi/v2/{0}/{1}/form/{2}?privatelink=" + this.mandatoryParams.optString("FORM_PRIVATE_LINK", null);
      String apiURL = MessageFormat.format(
         creatorAPIURL, this.mandatoryParams.optString("OWNER_NAME"), this.mandatoryParams.optString("APP_LINK_NAME"), formLinkName
      );
      JSONObject data = new JSONObject();
      data.put("data", parameters);
      out.log(Level.INFO, "CreatorV2API - Add Record Called");
      JSONObject responseObject = sendHttpRequest(apiURL, data.toString(), "POST");
      out.log(Level.INFO, "CreatorV2API - Add Record response : ");
      printLogResponse(responseObject);
      return responseObject;
   }

   public JSONObject updateRecord(String reportLinkName, JSONObject parameters, String criteria) throws Exception {
      String creatorAPIURL = "https://creator.zoho.com/publishapi/v2/{0}/{1}/report/{2}?privatelink="
         + this.mandatoryParams.optString("REPORT_PRIVATE_LINK", null);
      String apiURL = MessageFormat.format(
         creatorAPIURL, this.mandatoryParams.optString("OWNER_NAME"), this.mandatoryParams.optString("APP_LINK_NAME"), reportLinkName
      );
      JSONObject data = new JSONObject();
      data.put("criteria", "(" + criteria + ")");
      data.put("data", parameters);
      out.log(Level.INFO, "CreatorV2API - Update Record Called");
      JSONObject responseObject = sendHttpPatchRequest(apiURL, data.toString());
      out.log(Level.INFO, "CreatorV2API - Update Record response : ");
      printLogResponse(responseObject);
      return responseObject;
   }

   public JSONObject viewRecords(String reportLinkName, String criteria) throws Exception {
      String creatorAPIURL = "https://creator.zoho.com/publishapi/v2/{0}/{1}/report/{2}?privatelink="
         + this.mandatoryParams.optString("REPORT_PRIVATE_LINK", null);
      String apiURL = MessageFormat.format(
         creatorAPIURL, this.mandatoryParams.optString("OWNER_NAME"), this.mandatoryParams.optString("APP_LINK_NAME"), reportLinkName
      );
      if (criteria != null) {
         apiURL = apiURL + "&criteria=" + URLEncoder.encode(criteria);
      }

      out.log(Level.INFO, "CreatorV2API - View Records Called");
      JSONObject responseObject = sendHttpRequest(apiURL, null, "GET");
      out.log(Level.INFO, "CreatorV2API - View Record response : ");
      printLogResponse(responseObject);
      return responseObject;
   }

   public JSONArray getAllRecords(String reportModuleName) throws Exception {
      int maxRetry = 3;
      int retryAfter = 5000;
      int retryCount = 0;
      int incrementalCount = 200;
      int from = 1;
      int responseCode = 0;
      int factor = 2;
      JSONArray records = new JSONArray();
      JSONObject responseString = new JSONObject();
      responseString.put("message", "ads.creator.access.denied");
      deniedAccessState.put("RESPONSE_STR", responseString);
      JSONObject responseStr = new JSONObject();

      do {
         retryCount = 0;
         retryAfter = 5000;
         String creatorAPIURL = "https://creator.zoho.com/publishapi/v2/{0}/{1}/report/{2}?privatelink="
            + this.mandatoryParams.optString("REPORT_PRIVATE_LINK", null)
            + "&from="
            + from;
         String apiURL = MessageFormat.format(
            creatorAPIURL, this.mandatoryParams.optString("OWNER_NAME"), this.mandatoryParams.optString("APP_LINK_NAME"), reportModuleName
         );
         out.log(Level.INFO, "CreatorV2API - get Records Called");

         while (retryCount < maxRetry) {
            responseStr = new JSONObject();
            JSONObject responseObject = sendHttpRequest(apiURL, null, "GET", this.ignoreProxy);
            out.log(Level.INFO, "CreatorV2API - get Records response for data stats from: " + from);
            responseCode = responseObject.optInt("RESPONSE_CODE", 0);
            printLogResponse(responseObject);
            if (responseObject.optString("RESPONSE_STR", null) != null && (responseCode == 200 || responseCode == 404)) {
               responseStr = new JSONObject(responseObject.get("RESPONSE_STR").toString());
            }

            if (responseCode == 200) {
               JSONUtil.concatJSONArray(records, responseStr.optJSONArray("data", new JSONArray()));
               from += incrementalCount;
               break;
            }

            if (responseCode == 404 && (responseCode != 404 || !responseStr.has("code") || responseStr.get("code").equals(3100))) {
               out.log(Level.INFO, "Skipping retry for error code " + responseCode);
               break;
            }

            out.log(Level.INFO, "Response Code::" + responseCode + "Retry Count :: " + ++retryCount + " Retry after  :: " + retryAfter);
            if (responseCode == 429) {
               Thread.sleep(60000L);
            } else {
               Thread.sleep(retryAfter);
               retryAfter = factor * retryAfter;
            }
         }
      } while (responseCode == 200 && retryCount < maxRetry);

      if (maxRetry <= retryCount) {
         String errorMessage = "";
         if (responseStr.has("message")) {
            errorMessage = responseStr.get("message").toString();
         } else if (responseStr.has("description")) {
            errorMessage = responseStr.get("description").toString();
         }

         throw new Exception(errorMessage);
      } else {
         return records;
      }
   }

   public JSONObject deleteRecord(String reportLinkName, String criteria) throws Exception {
      String creatorAPIURL = "https://creator.zoho.com/publishapi/v2/{0}/{1}/report/{2}?privatelink="
         + this.mandatoryParams.optString("REPORT_PRIVATE_LINK", null);
      String apiURL = MessageFormat.format(
         creatorAPIURL, this.mandatoryParams.optString("OWNER_NAME"), this.mandatoryParams.optString("APP_LINK_NAME"), reportLinkName
      );
      JSONObject data = new JSONObject();
      data.put("criteria", "(" + criteria + ")");
      out.log(Level.INFO, "CreatorV2API - Delete Record Called");
      JSONObject responseObject = sendHttpRequest(apiURL, data.toString(), "DELETE");
      out.log(Level.INFO, "CreatorV2API - Delete Record response : ");
      printLogResponse(responseObject);
      return responseObject;
   }

   public static String processURL(String apiURL, String methodName) {
      return processURL(apiURL, methodName, null);
   }

   public static String processURL(String apiURL, String methodName, JSONObject data) {
      deniedAccessState.put("RESPONSE_CODE", 404);
      deniedAccessState.put("RESPONSE_STR", "ads.creator.access.denied");
      String params = data != null ? data.toString() : null;
      new JSONObject();
      JSONObject responseObject;
      if (methodName.equals("PATCH")) {
         responseObject = sendHttpPatchRequest(apiURL, params);
      } else {
         responseObject = sendHttpRequest(apiURL, params, methodName);
      }

      out.log(Level.INFO, "CreatorV2API - process URL response : ");
      printLogResponse(responseObject);
      return responseObject.optString("RESPONSE_STR", null);
   }

   private static JSONObject sendHttpRequest(String serverUrl, String params, String methodName) {
      return sendHttpRequest(serverUrl, params, methodName, false);
   }

   private static JSONObject sendHttpRequest(String serverUrl, String params, String methodName, Boolean ignoreProxy) {
      JSONObject postResponse = new JSONObject();
      DataOutputStream dos = null;
      BufferedReader rd = null;
      HttpURLConnection connection = null;

      JSONObject e;
      try {
         if (!Boolean.parseBoolean(System.getProperty("DENY_INTERNET_ACCESS"))) {
            URL url = new URL(serverUrl);
            if (ignoreProxy) {
               connection = ADSURLConnection.openADSURLConnectionWithoutProxy(url);
            } else {
               connection = ADSURLConnection.openADSURLConnectionWithProxy(url, true);
            }

            connection.setDoInput(true);
            connection.setRequestMethod(methodName);
            connection.setRequestProperty("Content-type", "application/json");
            if (!methodName.equals("GET")) {
               connection.setDoOutput(true);
               dos = new DataOutputStream(connection.getOutputStream());
               dos.writeBytes(params);
               dos.flush();
            }

            new StringBuilder();
            String response = null;
            int responseCode = connection.getResponseCode();
            if (responseCode == 200) {
               rd = new BufferedReader(new InputStreamReader(connection.getInputStream()));
            } else {
               rd = new BufferedReader(new InputStreamReader(connection.getErrorStream()));
            }

            StringBuilder responseBuilder = new StringBuilder();

            String inputLine;
            while ((inputLine = rd.readLine()) != null) {
               responseBuilder.append(inputLine);
            }

            rd.close();
            response = responseBuilder.toString();
            postResponse.put("RESPONSE_CODE", responseCode);
            postResponse.put("RESPONSE_STR", response);
            return postResponse;
         }

         e = deniedAccessState;
      } catch (Exception var22) {
         out.log(Level.INFO, "Exception in CreatorV2API.sendHttpRequest()", (Throwable)var22);
         return postResponse;
      } finally {
         try {
            if (dos != null) {
               dos.close();
            }

            if (rd != null) {
               rd.close();
            }

            connection.disconnect();
         } catch (Exception var21) {
            out.log(Level.INFO, "Exception in CreatorV2API.sendHttpRequest()", (Throwable)var21);
         }
      }

      return e;
   }

   private static JSONObject sendHttpPatchRequest(String serverUrl, String params) {
      JSONObject responseObject = new JSONObject();
      BufferedReader rd = null;

      JSONObject httpResponse;
      try {
         if (Boolean.parseBoolean(System.getProperty("DENY_INTERNET_ACCESS"))) {
            return deniedAccessState;
         }

         CloseableHttpClient httpClient = null;
         StringBuffer result = new StringBuffer();
         String line = "";
         StringEntity stringEntity = new StringEntity(params);
         HttpPatch httpPatch = new HttpPatch(serverUrl);
         httpPatch.setHeader("Content-Type", "application/json");
         httpPatch.setEntity(stringEntity);
         JSONObject proxySettings = ProxyHandler.getProxySettings();
         httpClient = getHttpClientWithProxy(httpPatch, proxySettings);
         if (httpClient != null) {
            CloseableHttpResponse httpResponsex = httpClient.execute(httpPatch);
            if (httpResponsex.getEntity() != null) {
               rd = new BufferedReader(new InputStreamReader(httpResponsex.getEntity().getContent()));

               while ((line = rd.readLine()) != null) {
                  result.append(line);
               }

               rd.close();
            }

            responseObject.put("RESPONSE_CODE", httpResponsex.getStatusLine().getStatusCode());
            responseObject.put("RESPONSE_STR", result.toString());
            return responseObject;
         }

         out.log(Level.INFO, "CreatorV2API - Proxy connection cannot be established");
         httpResponse = responseObject;
      } catch (FileNotFoundException var25) {
         out.log(Level.INFO, "Exception occurred in sendHttpPatchRequest : FileNotFoundException");
         return responseObject;
      } catch (Exception var26) {
         out.log(Level.INFO, "Exception in CreatorV2API.sendHttpPatchRequest()", (Throwable)var26);
         return responseObject;
      } finally {
         try {
            if (rd != null) {
               rd.close();
            }
         } catch (Exception var24) {
            out.log(Level.INFO, "Exception in CreatorV2API.sendHttpPatchRequest()", (Throwable)var24);
         }
      }

      return httpResponse;
   }

   private static CloseableHttpClient getHttpClientWithProxy(HttpRequestBase request, JSONObject proxySettings) throws Exception {
      RequestConfig requestConfig = null;
      CloseableHttpClient httpClient = null;

      try {
         SSLContext sslContext = SSLContexts.createDefault();
         sslContext.init(null, ADSURLConnection.getADSTrustManager(), new SecureRandom());
         HostnameVerifier hostVerifier = new HostnameVerifier() {
            @Override
            public boolean verify(String urlHostName, SSLSession session) {
               return true;
            }
         };
         SSLConnectionSocketFactory socketFactory = new SSLConnectionSocketFactory(sslContext, hostVerifier);
         if (proxySettings != null && proxySettings.length() > 0) {
            String serverName = (String)proxySettings.get("SERVER_NAME");
            int serverPort = Integer.parseInt((String)proxySettings.get("PORT"));
            if (proxySettings.has("USER_NAME")) {
               String username = (String)proxySettings.get("USER_NAME");
               String password = (String)proxySettings.get("PASSWORD");
               String encodedUserPwd = MimeUtility.encodeText(username + ":" + password);
               request.setHeader("Proxy-Authorization", "Basic " + encodedUserPwd);
            }

            HttpHost proxy = new HttpHost(serverName, serverPort);
            requestConfig = RequestConfig.custom().setProxy(proxy).setSocketTimeout(20000).setConnectTimeout(20000).setConnectionRequestTimeout(20000).build();
            httpClient = HttpClientBuilder.create().setDefaultRequestConfig(requestConfig).setSSLSocketFactory(socketFactory).build();
         } else {
            requestConfig = RequestConfig.custom().setSocketTimeout(20000).setConnectTimeout(20000).setConnectionRequestTimeout(20000).build();
            httpClient = HttpClientBuilder.create().setDefaultRequestConfig(requestConfig).setSSLSocketFactory(socketFactory).build();
         }

         request.setConfig(requestConfig);
      } catch (Exception var12) {
         out.log(Level.INFO, "Exception in CreatorV2API.getHttpClientWithProxy()", (Throwable)var12);
      }

      return httpClient;
   }

   public static JSONObject getCreatorDetails(String module) {
      JSONObject creatorDetails = new JSONObject();

      try {
         Long productId = CommonUtil.getProductId();
         Criteria criteria = new Criteria(new Column("ADSCreatorV2Details", "PRODUCT_ID"), productId, 0);
         criteria = criteria.and(new Criteria(new Column("ADSCreatorV2Details", "MODULE_NAME"), module, 0));
         DataObject dataObject = CommonUtil.getPersistence().get("ADSCreatorV2Details", criteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSCreatorV2Details");
            creatorDetails.put("OWNER_NAME", (String)row.get("OWNER_NAME"));
            creatorDetails.put("APP_LINK_NAME", (String)row.get("APP_LINK_NAME"));
            creatorDetails.put("FORM_PRIVATE_LINK", (String)row.get("FORM_PRIVATE_LINK"));
            creatorDetails.put("REPORT_PRIVATE_LINK", (String)row.get("REPORT_PRIVATE_LINK"));
         }
      } catch (Exception var6) {
         out.log(Level.INFO, "Exception in CreatorV2API.getCreatorDetails()", (Throwable)var6);
      }

      return creatorDetails;
   }

   private static void printLogResponse(JSONObject responseObject) {
      try {
         out.log(Level.INFO, "Response Code : " + responseObject.optInt("RESPONSE_CODE", 0));
         if (responseObject.optString("RESPONSE_STR", null) != null) {
            JSONObject creatorResponse = new JSONObject(responseObject.optString("RESPONSE_STR", null));
            int code = creatorResponse.optInt("code", 0);
            if (code == 3000) {
               out.log(Level.INFO, "Response Message : Creator URL processed successfully");
            } else {
               out.log(Level.INFO, "Response Message : " + responseObject.optString("RESPONSE_STR", null));
            }
         } else {
            out.log(Level.INFO, "Response Message : Response object is empty");
         }
      } catch (Exception var3) {
         out.log(Level.INFO, "Error while logging creator response", (Throwable)var3);
         out.log(Level.INFO, "Response object : " + responseObject);
      }
   }
}
