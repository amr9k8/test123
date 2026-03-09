package com.manageengine.ads.fw.common.ssl;

import com.manageengine.ads.fw.common.proxy.ProxyHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URL;
import java.net.Proxy.Type;
import java.security.KeyManagementException;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.mail.internet.MimeUtility;
import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSession;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import org.json.JSONObject;

public class ADSURLConnection {
   private static final Logger LOGGER = Logger.getLogger(ADSURLConnection.class.getName());

   public static HttpURLConnection openADSURLConnection(String url) throws Exception {
      return openADSURLConnection(url, null);
   }

   public static HttpURLConnection openADSURLConnection(String url, Integer readTimeOutToSet) throws Exception {
      HttpURLConnection urlConnection = openURLConnectionWithProxy(new URL(url));
      return getADSURLConnection(urlConnection, readTimeOutToSet);
   }

   public static HttpURLConnection openADSURLConnection(String url, Integer readTimeOutToSet, String method) throws Exception {
      HttpURLConnection urlConnection = openURLConnectionWithProxy(new URL(url));
      return getADSURLConnection(urlConnection, readTimeOutToSet, method);
   }

   public static HttpURLConnection getADSURLConnection(HttpURLConnection urlConnection, Integer readTimeOutToSet) throws Exception {
      urlConnection.setDoOutput(true);
      urlConnection.setDoInput(true);
      urlConnection.setUseCaches(false);
      int readTimeOut = readTimeOutToSet != null && readTimeOutToSet > 0 && readTimeOutToSet <= 3600000 ? readTimeOutToSet : 75000;
      urlConnection.setReadTimeout(readTimeOut);
      urlConnection.setConnectTimeout(10000);
      urlConnection.setRequestProperty("Connection", "close");
      return urlConnection;
   }

   public static HttpURLConnection getADSURLConnection(HttpURLConnection urlConnection, Integer readTimeOutToSet, boolean isGet) throws Exception {
      urlConnection = getADSURLConnection(urlConnection, readTimeOutToSet);
      if (isGet) {
         urlConnection.setRequestMethod("GET");
      }

      return urlConnection;
   }

   public static HttpURLConnection getADSURLConnection(HttpURLConnection urlConnection, Integer readTimeOutToSet, String method) throws Exception {
      urlConnection = getADSURLConnection(urlConnection, readTimeOutToSet);
      urlConnection.setRequestMethod(method);
      return urlConnection;
   }

   public static HttpURLConnection openURLConnectionWithProxy(URL connectionURL) {
      HttpURLConnection urlConnection = null;

      try {
         JSONObject proxySettings = ProxyHandler.getProxySettings();
         if (proxySettings.has("USE_IN_RESTAPI") && proxySettings.getBoolean("USE_IN_RESTAPI")) {
            Proxy proxy = new Proxy(
               Type.HTTP, new InetSocketAddress((String)proxySettings.get("SERVER_NAME"), Integer.parseInt((String)proxySettings.get("PORT")))
            );
            urlConnection = (HttpURLConnection)connectionURL.openConnection(proxy);
            if (proxySettings.has("USER_NAME")) {
               String encodedUserPwd = MimeUtility.encodeText((String)proxySettings.get("USER_NAME") + ":" + (String)proxySettings.get("PASSWORD"));
               urlConnection.setRequestProperty("Proxy-Authorization", "Basic " + encodedUserPwd);
            }
         } else {
            urlConnection = (HttpURLConnection)connectionURL.openConnection();
         }

         setSSLValidationConfig(urlConnection);
      } catch (Exception var6) {
         try {
            urlConnection = (HttpURLConnection)connectionURL.openConnection();
            setSSLValidationConfig(urlConnection);
         } catch (Exception var5) {
            LOGGER.log(Level.SEVERE, "Exception in Creating URL Connections : {0}", var6.getMessage());
         }
      }

      return urlConnection;
   }

   public static TrustManager[] getADSTrustManager() {
      return new TrustManager[]{new X509TrustManager() {
         @Override
         public X509Certificate[] getAcceptedIssuers() {
            return null;
         }

         @Override
         public void checkClientTrusted(X509Certificate[] certs, String authType) {
         }

         @Override
         public void checkServerTrusted(X509Certificate[] certs, String authType) {
         }
      }};
   }

   public static HttpURLConnection openADSURLGetConnection(URL connectionURL) throws Exception {
      HttpURLConnection urlConnection = openURLConnectionWithProxy(connectionURL);
      return getADSURLConnection(urlConnection, null, true);
   }

   public static HttpURLConnection openADSURLGetConnectionWithoutProxy(URL connectionURL) throws Exception {
      HttpURLConnection urlConnection = (HttpURLConnection)connectionURL.openConnection();
      return getADSURLConnection(urlConnection, null, true);
   }

   public static HttpURLConnection openADSURLConnectionWithoutProxy(URL connectionURL) throws Exception {
      HttpURLConnection urlConnection = (HttpURLConnection)connectionURL.openConnection();
      return getADSURLConnection(urlConnection, null);
   }

   public static HttpURLConnection openADSURLConnectionWithProxy(URL connectionURL, boolean ignoreRestAPICheck) throws Exception {
      HttpURLConnection urlConnection = null;
      if (!ignoreRestAPICheck) {
         urlConnection = openURLConnectionWithProxy(connectionURL);
      } else {
         try {
            JSONObject proxySettings = ProxyHandler.getProxySettings();
            if (proxySettings != null && proxySettings.length() > 0) {
               Proxy proxy = new Proxy(
                  Type.HTTP, new InetSocketAddress((String)proxySettings.get("SERVER_NAME"), Integer.parseInt((String)proxySettings.get("PORT")))
               );
               urlConnection = (HttpURLConnection)connectionURL.openConnection(proxy);
               if (proxySettings.has("USER_NAME")) {
                  String encodedUserPwd = MimeUtility.encodeText((String)proxySettings.get("USER_NAME") + ":" + (String)proxySettings.get("PASSWORD"));
                  urlConnection.setRequestProperty("Proxy-Authorization", "Basic " + encodedUserPwd);
               }
            } else {
               urlConnection = (HttpURLConnection)connectionURL.openConnection();
            }

            setSSLValidationConfig(urlConnection);
         } catch (Exception var7) {
            try {
               urlConnection = (HttpURLConnection)connectionURL.openConnection();
               setSSLValidationConfig(urlConnection);
            } catch (Exception var6) {
               LOGGER.log(Level.SEVERE, "Exception in Creating URL Connections : {0}", var7.getMessage());
            }
         }
      }

      return getADSURLConnection(urlConnection, null);
   }

   public static void setSSLValidationConfig(HttpURLConnection urlConnection) throws NoSuchAlgorithmException, KeyManagementException {
      String isSSLValidationDisabled = ObjectFactory.getServiceProperty("restapi.disable_ssl_validation", "true");
      if (urlConnection instanceof HttpsURLConnection && (isSSLValidationDisabled == null || Boolean.parseBoolean(isSSLValidationDisabled))) {
         HttpsURLConnection httpsURLConnection = (HttpsURLConnection)urlConnection;
         SSLContext sc = SSLContext.getInstance("SSL");
         HostnameVerifier hostVerifier = new HostnameVerifier() {
            @Override
            public boolean verify(String urlHostName, SSLSession session) {
               return true;
            }
         };
         sc.init(null, getADSTrustManager(), new SecureRandom());
         httpsURLConnection.setSSLSocketFactory(sc.getSocketFactory());
         httpsURLConnection.setHostnameVerifier(hostVerifier);
      }
   }
}
