package com.manageengine.ads.fw.common.util;

import com.manageengine.ads.fw.common.ssl.ADSURLConnection;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.mail.internet.MimeUtility;
import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSession;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.io.IOUtils;
import org.apache.http.Header;
import org.apache.http.HttpEntity;
import org.apache.http.HttpHost;
import org.apache.http.HttpResponse;
import org.apache.http.NameValuePair;
import org.apache.http.client.HttpClient;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.entity.UrlEncodedFormEntity;
import org.apache.http.client.methods.HttpDelete;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPatch;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.client.methods.HttpPut;
import org.apache.http.client.methods.HttpRequestBase;
import org.apache.http.conn.ssl.SSLConnectionSocketFactory;
import org.apache.http.entity.ContentType;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.HttpClientBuilder;
import org.apache.http.message.BasicNameValuePair;
import org.apache.http.ssl.SSLContexts;
import org.apache.http.util.EntityUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class HttpUtil {
   private static final Logger LOGGER = Logger.getLogger(HttpUtil.class.getName());
   public static final String UTF8 = "UTF-8";
   private static final int CLIENT_TIMEOUT = 10000;
   private static HttpClient httpClient;

   public static String constructUrl(String path, String... paramKeyAndValues) throws UnsupportedEncodingException {
      StringBuilder urlBuilder = new StringBuilder(path);
      if (path.indexOf(63) == -1 && paramKeyAndValues.length > 0) {
         urlBuilder.append('?');
      } else if (paramKeyAndValues.length > 0) {
         urlBuilder.append('&');
      }

      boolean isKey = true;
      String del = "";
      String sep = "";

      for (String keyOrValue : paramKeyAndValues) {
         urlBuilder.append(isKey ? del : sep).append(URLEncoder.encode(keyOrValue, "UTF-8"));
         del = "&";
         sep = "=";
         isKey = !isKey;
      }

      return urlBuilder.toString();
   }

   private static synchronized HttpClient getProxyClient() {
      if (httpClient == null) {
         RequestConfig config = RequestConfig.custom().setConnectTimeout(10000).setConnectionRequestTimeout(10000).setSocketTimeout(10000).build();
         httpClient = HttpClientBuilder.create().setDefaultRequestConfig(config).useSystemProperties().build();
      }

      return httpClient;
   }

   public static HttpClient getHttpClientWithProxy(HttpRequestBase request, JSONObject proxySettings) throws Exception {
      RequestConfig requestConfig = null;
      HttpClient httpClient = null;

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
            requestConfig = RequestConfig.custom().setProxy(proxy).setSocketTimeout(10000).setConnectTimeout(10000).setConnectionRequestTimeout(10000).build();
         } else {
            requestConfig = RequestConfig.custom().setSocketTimeout(10000).setConnectTimeout(10000).setConnectionRequestTimeout(10000).build();
         }

         httpClient = HttpClientBuilder.create().setDefaultRequestConfig(requestConfig).setSSLSocketFactory(socketFactory).build();
         request.setConfig(requestConfig);
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception in HttpUtil.getHttpClientWithProxy()", (Throwable)var12);
      }

      return httpClient;
   }

   public static HttpUtil.HttpResult getHttpResponse(HttpRequestBase request) throws IOException {
      return getHttpResponse(request, getProxyClient());
   }

   public static HttpUtil.HttpResult getHttpResponse(HttpRequestBase request, HttpClient client) throws IOException {
      JSONObject headers = new JSONObject();
      String content = null;
      ContentType contentType = null;
      HttpResponse response = client.execute(request);
      int status = response.getStatusLine().getStatusCode();
      HttpEntity entity = response.getEntity();

      for (Header header : response.getAllHeaders()) {
         headers.put(header.getName(), header.getValue());
      }

      if (entity != null) {
         content = IOUtils.toString(entity.getContent());
         contentType = ContentType.get(entity);
         EntityUtils.consumeQuietly(response.getEntity());
      }

      return new HttpUtil.HttpResult(status, content, contentType != null ? contentType.toString() : ContentType.APPLICATION_JSON.toString(), headers);
   }

   public static HttpUtil.HttpResult getHttpResponseStream(HttpRequestBase request) throws IOException {
      return getHttpResponseStream(request, getProxyClient());
   }

   public static HttpUtil.HttpResult getHttpResponseStream(HttpRequestBase request, HttpClient client) throws IOException {
      JSONObject headers = new JSONObject();
      InputStream contentStream = null;
      ContentType contentType = null;
      HttpResponse response = client.execute(request);
      int status = response.getStatusLine().getStatusCode();
      HttpEntity entity = response.getEntity();

      for (Header header : response.getAllHeaders()) {
         headers.put(header.getName(), header.getValue());
      }

      if (entity != null) {
         contentStream = entity.getContent();
         contentType = ContentType.get(entity);
      }

      return new HttpUtil.HttpResult(status, contentStream, contentType != null ? contentType.toString() : ContentType.APPLICATION_JSON.toString(), headers);
   }

   public static HttpUtil.HttpResult postHttpResponse(String path, String... paramKeyAndValues) throws Exception {
      return postHttpResponse(path, new JSONObject(), "UTF-8", paramKeyAndValues);
   }

   public static HttpUtil.HttpResult postHttpResponse(String path, JSONObject headerProperties, String charSet, String... paramKeyAndValues) throws Exception {
      HttpPost postMethod = new HttpPost(path);
      ArrayList<NameValuePair> postParameters = new ArrayList<>();

      for (int i = 0; i < paramKeyAndValues.length; i += 2) {
         postParameters.add(new BasicNameValuePair(paramKeyAndValues[i], paramKeyAndValues[i + 1]));
      }

      if (charSet != null) {
         postMethod.setEntity(new UrlEncodedFormEntity(postParameters, charSet));
      } else {
         postMethod.setEntity(new UrlEncodedFormEntity(postParameters));
      }

      Iterator<String> headerItr = headerProperties.keys();

      while (headerItr.hasNext()) {
         String headerKey = headerItr.next();
         postMethod.setHeader(headerKey, headerProperties.getString(headerKey));
      }

      return getHttpResponse(postMethod);
   }

   public static HttpRequestBase getHttpRequestBase(String method, String requestEntity) throws Exception {
      return getHttpRequestBase(method, new StringEntity(requestEntity));
   }

   public static HttpRequestBase getHttpRequestBase(String method, HttpEntity requestEntity) throws Exception {
      switch (method) {
         case "DELETE":
            return new HttpDelete();
         case "POST":
            HttpPost httpPost = new HttpPost();
            if (requestEntity != null) {
               httpPost.setEntity(requestEntity);
            }

            return httpPost;
         case "PATCH":
            HttpPatch httpPatch = new HttpPatch();
            if (requestEntity != null) {
               httpPatch.setEntity(requestEntity);
            }

            return httpPatch;
         case "PUT":
            HttpPut httpPut = new HttpPut();
            if (requestEntity != null) {
               httpPut.setEntity(requestEntity);
            }

            return httpPut;
         default:
            return new HttpGet();
      }
   }

   public static HttpRequestBase getHttpRequestBase(String method, JSONObject requestEntity) throws Exception {
      return getHttpRequestBase(method, requestEntity == null ? null : requestEntity.toString());
   }

   public static HttpUtil.HttpResult processHttpRequest(String apiUrl, String method, JSONObject headerProperties, JSONObject requestEntity) throws Exception {
      return processHttpRequest(apiUrl, method, headerProperties, new StringEntity(requestEntity.toString()));
   }

   public static HttpUtil.HttpResult processHttpRequest(String apiUrl, String method, JSONObject headerProperties, HttpEntity requestEntity) throws Exception {
      HttpRequestBase httpRequestBase = getHttpRequestBase(method, requestEntity);
      httpRequestBase.setURI(URI.create(apiUrl));
      if (headerProperties != null) {
         Iterator<?> iterator = headerProperties.keys();

         while (iterator.hasNext()) {
            String key = (String)iterator.next();
            httpRequestBase.addHeader(key, headerProperties.getString(key));
         }
      }

      return getHttpResponse(httpRequestBase);
   }

   public static Map<String, List<String>> splitQuery(URL url) throws UnsupportedEncodingException {
      Map<String, List<String>> query_pairs = new LinkedHashMap<>();
      String[] pairs = url.getQuery().split("&");

      for (String pair : pairs) {
         int idx = pair.indexOf("=");
         String key = idx > 0 ? URLDecoder.decode(pair.substring(0, idx), "UTF-8") : pair;
         if (!query_pairs.containsKey(key)) {
            query_pairs.put(key, new LinkedList<>());
         }

         String value = idx > 0 && pair.length() > idx + 1 ? URLDecoder.decode(pair.substring(idx + 1), "UTF-8") : null;
         query_pairs.get(key).add(value);
      }

      return query_pairs;
   }

   public static String getUserAgentInfo(HttpServletRequest request) {
      return request.getHeader("User-Agent");
   }

   public static class HttpResult {
      private String content;
      private final int status;
      private final String contentType;
      private final JSONObject headers;
      private final InputStream contentStream;

      public HttpResult(int status, String content, String contentType) {
         this.content = content;
         this.status = status;
         this.contentType = contentType;
         this.headers = new JSONObject();
         this.contentStream = null;
      }

      public HttpResult(int status, String content, String contentType, JSONObject headers) {
         this.content = content;
         this.status = status;
         this.contentType = contentType;
         this.headers = headers;
         this.contentStream = null;
      }

      public HttpResult(int status, InputStream contentStream, String contentType, JSONObject headers) {
         this.contentStream = contentStream;
         this.status = status;
         this.contentType = contentType;
         this.headers = headers;
      }

      @Override
      public String toString() {
         return "status:" + this.status + ",content:" + this.content;
      }

      public String getContent() {
         return this.content;
      }

      public void setContent(String content) {
         this.content = content;
      }

      public InputStream getContentStream() {
         return this.contentStream;
      }

      public JSONObject getContentAsJSONObject() {
         JSONObject ret = null;

         try {
            ret = new JSONObject(this.content);
         } catch (Exception var3) {
         }

         return ret;
      }

      public JSONArray getContentAsJSONArray() {
         JSONArray ret = null;

         try {
            ret = new JSONArray(this.content);
         } catch (Exception var3) {
         }

         return ret;
      }

      public String getContentType() {
         return this.contentType;
      }

      public int getStatus() {
         return this.status;
      }

      public boolean isSuccess() {
         return this.status >= 200 && this.status < 300;
      }

      public boolean isContentTypeJSON() {
         return this.contentType.equalsIgnoreCase(ContentType.APPLICATION_JSON.toString());
      }

      public boolean isContentTypeHTML() {
         return this.contentType.equalsIgnoreCase(ContentType.TEXT_HTML.toString());
      }

      public JSONObject getHeaders() {
         return this.headers;
      }
   }
}
