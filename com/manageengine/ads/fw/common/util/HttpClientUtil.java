package com.manageengine.ads.fw.common.util;

import com.manageengine.ads.fw.common.proxy.ProxyHandler;
import java.util.logging.Logger;
import org.apache.http.HttpHost;
import org.apache.http.auth.AuthScope;
import org.apache.http.auth.UsernamePasswordCredentials;
import org.apache.http.client.CredentialsProvider;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.impl.client.BasicCredentialsProvider;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClientBuilder;
import org.apache.http.impl.client.ProxyAuthenticationStrategy;
import org.apache.http.impl.conn.PoolingHttpClientConnectionManager;
import org.json.JSONObject;

public class HttpClientUtil {
   public static final String HTTP = "HTTP";
   public static final String HTTPS = "HTTPS";
   private static CloseableHttpClient httpClient = null;
   private static CloseableHttpClient httpClientWithProxy = null;
   private static PoolingHttpClientConnectionManager cm;
   private static RequestConfig rc;
   private static final Logger LOGGER = Logger.getLogger(HttpClientUtil.class.getName());

   public static void init() {
      rc = RequestConfig.custom().setConnectTimeout(5000).setSocketTimeout(5000).setStaleConnectionCheckEnabled(false).build();
      cm = new PoolingHttpClientConnectionManager();
      cm.setMaxTotal(100);
      cm.setDefaultMaxPerRoute(20);
      cm.setValidateAfterInactivity(500);
   }

   public static CloseableHttpClient getConcurrentHttpClient() {
      if (httpClient != null) {
         return httpClient;
      } else {
         HttpClientBuilder httpClientBuilder = HttpClientBuilder.create().setConnectionManager(cm).setDefaultRequestConfig(rc).useSystemProperties();
         httpClient = httpClientBuilder.build();
         return httpClient;
      }
   }

   public static CloseableHttpClient getConcurrentHttpClientWithProxy() {
      if (httpClientWithProxy != null) {
         return httpClientWithProxy;
      } else {
         JSONObject proxySettings = ProxyHandler.getProxySettings();
         String proxyHost = proxySettings.optString("SERVER_NAME", null);
         int proxyPort = proxySettings.optInt("PORT", -1);
         HttpClientBuilder httpClientBuilder = HttpClientBuilder.create().setConnectionManager(cm).setDefaultRequestConfig(rc).useSystemProperties();
         if (proxyHost != null && proxyPort != -1) {
            HttpHost proxy = new HttpHost(proxyHost, proxyPort);
            String proxyUserName = proxySettings.optString("USER_NAME", null);
            String proxyPassword = proxySettings.optString("PASSWORD", null);
            if (proxyUserName != null && proxyPassword != null) {
               CredentialsProvider credentialsProvider = new BasicCredentialsProvider();
               credentialsProvider.setCredentials(new AuthScope(proxyHost, proxyPort), new UsernamePasswordCredentials(proxyUserName, proxyPassword));
               httpClientBuilder.setDefaultCredentialsProvider(credentialsProvider);
            }

            httpClientBuilder.setProxy(proxy).setProxyAuthenticationStrategy(new ProxyAuthenticationStrategy());
         }

         httpClientWithProxy = httpClientBuilder.build();
         return httpClientWithProxy;
      }
   }

   public static void closeExpiredConnections() {
      cm.closeExpiredConnections();
   }

   public class DataCenter {
      public static final String US = "US";
      public static final String EU = "EU";
      public static final String IN = "IN";
      public static final String CN = "CN";
      public static final String AU = "AU";
      public static final String JP = "JP";
      public static final String CA = "CA";
      public static final String UK = "UK";
      public static final String SA = "SA";
   }
}
