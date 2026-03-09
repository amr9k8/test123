package com.zoho.me.security.alert.common;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Authenticator;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URL;
import java.net.Proxy.Type;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Logger;
import javax.net.ssl.HttpsURLConnection;

public class Connector {
   private static Logger logger = Logger.getLogger(Connector.class.getName());
   private int status = -1;
   private String errorMsg = null;

   protected String getErrorMsg() {
      return this.errorMsg;
   }

   protected int getResponseCode() {
      return this.status;
   }

   protected String nonSecureConnect(String reqUrl, Properties headers, String method, Object payLoad) throws IOException {
      URL url = new URL(reqUrl);
      HttpURLConnection urlConn = (HttpURLConnection)url.openConnection();
      urlConn.setRequestMethod(method);
      urlConn.setAllowUserInteraction(false);
      urlConn.setDoOutput(true);
      if (headers != null) {
         for (String headerName : headers.stringPropertyNames()) {
            urlConn.setRequestProperty(headerName, headers.getProperty(headerName));
         }
      }

      if (payLoad != null) {
         OutputStreamWriter wr = new OutputStreamWriter(urlConn.getOutputStream());

         try {
            wr.write(payLoad.toString());
         } catch (Exception var14) {
            var14.printStackTrace();
         } finally {
            wr.flush();
         }
      }

      Map<String, List<String>> resHeader = urlConn.getHeaderFields();
      int remainingCalls = 100;
      if (resHeader != null && (resHeader.get("X-Rate-Limit-Remaining") != null || resHeader.get("X-RATELIMIT-REMAINING") != null)) {
         if (resHeader.get("X-Rate-Limit-Remaining") != null) {
            remainingCalls = Integer.parseInt(resHeader.get("X-Rate-Limit-Remaining").get(0));
         } else if (resHeader.get("X-RATELIMIT-REMAINING") != null) {
            remainingCalls = Integer.parseInt(resHeader.get("X-RATELIMIT-REMAINING").get(0));
         }
      }

      if (urlConn.getResponseCode() == 429 || urlConn.getResponseCode() == 403 || remainingCalls <= 5) {
         try {
            Thread.sleep(60000L);
         } catch (InterruptedException var13) {
            var13.printStackTrace();
         }
      }

      this.status = urlConn.getResponseCode();
      if (urlConn.getResponseCode() < 300) {
         return readFromStream(urlConn.getInputStream()).toString();
      } else {
         this.errorMsg = readFromStream(urlConn.getErrorStream()).toString();
         logger.info(urlConn.getResponseCode() + " -- Error while making request -- " + this.errorMsg);
         return null;
      }
   }

   public String secureConnect(String reqUrl, Properties headers, String method, Object payLoad, Properties proxyDetails) throws IOException {
      if (reqUrl.startsWith("http:")) {
         return this.nonSecureConnect(reqUrl, headers, method, payLoad);
      } else {
         URL url = new URL(reqUrl);
         HttpsURLConnection urlConn = null;
         if (isValidProxy(proxyDetails)) {
            Proxy proxy = new Proxy(Type.HTTP, new InetSocketAddress(proxyDetails.getProperty("host"), Integer.parseInt(proxyDetails.getProperty("port"))));
            String pwd = proxyDetails.getProperty("username") + ":" + proxyDetails.getProperty("password");
            String encodedUserPwd = Base64.getEncoder().encodeToString(pwd.getBytes(StandardCharsets.UTF_8));
            urlConn = (HttpsURLConnection)url.openConnection(proxy);
            urlConn.setRequestProperty("Proxy-Authorization", "Basic " + encodedUserPwd);
            Authenticator.setDefault(new ProxyAuthenticator(proxyDetails.getProperty("username"), proxyDetails.getProperty("password")));
         } else {
            urlConn = (HttpsURLConnection)url.openConnection();
         }

         urlConn.setRequestMethod(method);
         urlConn.setAllowUserInteraction(false);
         urlConn.setDoOutput(true);
         if (headers != null) {
            for (String headerName : headers.stringPropertyNames()) {
               urlConn.setRequestProperty(headerName, headers.getProperty(headerName));
            }
         }

         if (payLoad != null) {
            OutputStreamWriter wr = new OutputStreamWriter(urlConn.getOutputStream());

            try {
               wr.write(payLoad.toString());
            } catch (Exception var16) {
               var16.printStackTrace();
            } finally {
               wr.flush();
            }
         }

         Map<String, List<String>> resHeader = urlConn.getHeaderFields();
         int remainingCalls = 100;
         if (resHeader != null && (resHeader.get("X-Rate-Limit-Remaining") != null || resHeader.get("X-RATELIMIT-REMAINING") != null)) {
            if (resHeader.get("X-Rate-Limit-Remaining") != null) {
               remainingCalls = Integer.parseInt(resHeader.get("X-Rate-Limit-Remaining").get(0));
            } else if (resHeader.get("X-RATELIMIT-REMAINING") != null) {
               remainingCalls = Integer.parseInt(resHeader.get("X-RATELIMIT-REMAINING").get(0));
            }
         }

         if (urlConn.getResponseCode() == 429 || urlConn.getResponseCode() == 403 || remainingCalls <= 5) {
            try {
               Thread.sleep(60000L);
            } catch (InterruptedException var15) {
               var15.printStackTrace();
            }
         }

         this.status = urlConn.getResponseCode();
         if (urlConn.getResponseCode() < 300) {
            return readFromStream(urlConn.getInputStream()).toString();
         } else {
            this.errorMsg = readFromStream(urlConn.getErrorStream()).toString();
            logger.info(urlConn.getResponseCode() + " -- Error while making request -- " + this.errorMsg);
            return null;
         }
      }
   }

   public static StringBuffer readFromStream(InputStream ins) {
      BufferedReader in = null;
      StringBuffer sb = null;

      try {
         if (ins != null) {
            sb = new StringBuffer();
            in = new BufferedReader(new InputStreamReader(ins));
            String line = null;

            while ((line = in.readLine()) != null) {
               sb.append(line).append("\n");
            }
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      } finally {
         try {
            if (in != null) {
               in.close();
            }
         } catch (Exception var11) {
         }
      }

      return sb;
   }

   private static boolean isValidProxy(Properties proxyProp) {
      try {
         if (proxyProp == null) {
            return false;
         } else {
            return proxyProp.getProperty("host") == null || proxyProp.get("host").equals("") || proxyProp.get("host").equals(" ")
               ? false
               : Integer.parseInt(proxyProp.getProperty("port")) >= 0;
         }
      } catch (Exception var2) {
         return false;
      }
   }
}
