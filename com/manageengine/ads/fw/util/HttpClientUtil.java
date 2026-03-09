package com.manageengine.ads.fw.util;

import org.apache.http.client.config.RequestConfig;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClientBuilder;
import org.apache.http.impl.conn.PoolingHttpClientConnectionManager;

public class HttpClientUtil {
   private static CloseableHttpClient httpClient = null;
   private static PoolingHttpClientConnectionManager cm;

   public static void init() {
      RequestConfig rc = RequestConfig.custom().setConnectTimeout(5000).setSocketTimeout(5000).setStaleConnectionCheckEnabled(false).build();
      cm = new PoolingHttpClientConnectionManager();
      cm.setMaxTotal(100);
      cm.setDefaultMaxPerRoute(20);
      httpClient = HttpClientBuilder.create().setConnectionManager(cm).setDefaultRequestConfig(rc).build();
   }

   public static CloseableHttpClient getConcurrentHttpClient() {
      if (httpClient == null) {
         init();
      }

      return httpClient;
   }
}
