package com.manageengine.ads.fw.ssl;

import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.util.logging.Logger;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.TrustManager;

public class ADSURLConnection {
   private static Logger logger = Logger.getLogger("ADSLogger");
   public static final int DEFAULT = 0;
   public static final int OVERRIDE = 1;

   public static TrustManager[] getADSTrustManager() {
      return com.manageengine.ads.fw.common.ssl.ADSURLConnection.getADSTrustManager();
   }

   public static URLConnection openURLConnection(String url) throws Exception {
      URL connectionURL = new URL(url);
      return getURLConnection(connectionURL, 0);
   }

   public static HttpURLConnection openURLConnectionWithProxy(URL connectionURL) {
      return com.manageengine.ads.fw.common.ssl.ADSURLConnection.openURLConnectionWithProxy(connectionURL);
   }

   public static HttpURLConnection openADSURLConnection(String url) throws Exception {
      return com.manageengine.ads.fw.common.ssl.ADSURLConnection.openADSURLConnection(url);
   }

   public static HttpURLConnection openADSURLConnection(String url, Integer readTimeOutToSet) throws Exception {
      return com.manageengine.ads.fw.common.ssl.ADSURLConnection.openADSURLConnection(url, readTimeOutToSet);
   }

   public static HttpURLConnection openADSURLGetConnection(URL connectionURL) throws Exception {
      return com.manageengine.ads.fw.common.ssl.ADSURLConnection.openADSURLGetConnection(connectionURL);
   }

   private static URLConnection getURLConnection(URL url, int type) throws Exception {
      URLConnection urlConnection = url.openConnection();
      urlConnection.setDoOutput(true);
      urlConnection.setDoInput(true);
      urlConnection.setUseCaches(false);
      urlConnection.setReadTimeout(75000);
      urlConnection.setConnectTimeout(10000);
      urlConnection.setRequestProperty("Connection", "close");
      if (url.getProtocol().equalsIgnoreCase("HTTPS")) {
         ((HttpsURLConnection)urlConnection).setHostnameVerifier(new HostVerifier());
         if (type == 1) {
            ((HttpsURLConnection)urlConnection).setSSLSocketFactory(TrustStoreUtil.getADSSSLSocketFactory());
         }
      }

      return urlConnection;
   }
}
