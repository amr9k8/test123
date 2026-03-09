package com.zoho.security.api;

import com.adventnet.iam.security.IAMSecurityException;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public class HttpConnection {
   private static final Logger LOGGER = Logger.getLogger(HttpConnection.class.getName());
   private String url;
   private String requestMethod = "GET";
   private int connectTimeout = 10000;
   private int readTimeout = 10000;
   private boolean followRedirect = true;
   private int maxRedirects = 3;
   private byte[] requestBody;
   private HashMap<String, List<String>> requestProperties = null;
   private boolean enablePostMethodRedirect = false;
   private int redirectionCount = 0;
   private HttpURLConnection connection = null;
   private String actualURL;
   public static final List<String> REQ_BODY_ALLOWED_METHODS = new ArrayList<>(Arrays.asList("POST", "PUT", "DELETE"));

   public HttpConnection(String url, String method) {
      this.url = url;
      this.actualURL = url;
      this.requestMethod = method;
   }

   public HttpConnection(String url, String method, int connectTimeout, int readTimeout) {
      this(url, method);
      this.connectTimeout = connectTimeout;
      this.readTimeout = readTimeout;
   }

   public void setConnectTimeout(int timeout) {
      this.connectTimeout = timeout;
   }

   public void setReadTimeout(int timeout) {
      this.readTimeout = timeout;
   }

   public void setRequestProperty(String key, String value) {
      if (this.requestProperties == null) {
         this.requestProperties = new HashMap<>();
      }

      List<String> headerValues = new ArrayList<>();
      headerValues.add(value);
      this.requestProperties.put(key, headerValues);
   }

   public void addRequestProperty(String key, String value) {
      if (this.requestProperties == null) {
         this.requestProperties = new HashMap<>();
      }

      if (this.requestProperties.containsKey(key)) {
         this.requestProperties.get(key).add(value);
      } else {
         List<String> headerValues = new ArrayList<>();
         headerValues.add(value);
         this.requestProperties.put(key, headerValues);
      }
   }

   public void setFollowRedirect(boolean redirect) {
      this.followRedirect = redirect;
   }

   public void setMaxRedirects(int maxRedirects) {
      this.maxRedirects = maxRedirects;
   }

   public void setRequestMethod(String method) {
      this.requestMethod = method;
   }

   public void setRequestBody(String reqBody) {
      this.requestBody = reqBody.getBytes();
   }

   public void setRequestBody(byte[] reqBody) {
      this.requestBody = reqBody;
   }

   public void setPostMethodRedirect(boolean postRedirect) {
      this.enablePostMethodRedirect = postRedirect;
   }

   public void connect() throws IOException {
      this.connection = (HttpURLConnection)new URL(this.url).openConnection();
      this.connection.setRequestMethod(this.requestMethod);
      this.connection.setConnectTimeout(this.connectTimeout);
      this.connection.setReadTimeout(this.readTimeout);
      this.connection.setInstanceFollowRedirects(this.followRedirect);
      this.connection.setInstanceFollowRedirects(false);
      if (this.requestProperties != null) {
         for (Entry<String, List<String>> entry : this.requestProperties.entrySet()) {
            String headerName = entry.getKey();

            for (String headerValue : entry.getValue()) {
               this.connection.addRequestProperty(headerName, headerValue);
            }
         }
      }

      if (this.requestBody != null && REQ_BODY_ALLOWED_METHODS.contains(this.requestMethod)) {
         this.connection.setDoOutput(true);
         this.connection.getOutputStream().write(this.requestBody);
      }

      if (this.followRedirect()) {
         if ("POST".equals(this.requestMethod) && this.enablePostMethodRedirect) {
            this.requestMethod = "POST";
         } else {
            this.requestMethod = "GET";
         }

         this.connect();
      }
   }

   private boolean followRedirect() throws IOException {
      if (!this.followRedirect) {
         return false;
      } else {
         int responseCode = this.connection.getResponseCode();
         if (responseCode >= 300 && responseCode <= 307 && responseCode != 306 && responseCode != 304) {
            this.redirectionCount++;
            if (this.redirectionCount > this.maxRedirects) {
               LOGGER.log(Level.SEVERE, "Redirect limit exceeded for this url : {0} & MaxRedirects : {1} ", new Object[]{this.actualURL, this.maxRedirects});
               throw new IAMSecurityException("URL_REDIRECT_LIMIT_EXCEEEDED");
            } else {
               String redirectStr = this.connection.getHeaderField("Location");
               if (redirectStr == null) {
                  return false;
               } else {
                  URL redirectURL;
                  if (!redirectStr.startsWith("http://") && !redirectStr.startsWith("https://")) {
                     redirectURL = new URL(this.connection.getURL(), redirectStr);
                  } else {
                     redirectURL = new URL(redirectStr);
                     if (!this.connection.getURL().getProtocol().equalsIgnoreCase(redirectURL.getProtocol())) {
                        LOGGER.log(
                           Level.SEVERE,
                           "URL redirection not allowed due to url protocol mismatch, actual url : {0}, redirect url : {1}",
                           new Object[]{this.actualURL, redirectStr}
                        );
                        throw new IAMSecurityException("INVALID_REDIRECT_URL");
                     }
                  }

                  this.disconnect();
                  this.url = redirectURL.toString();
                  return true;
               }
            }
         } else {
            return false;
         }
      }
   }

   public int getResponseCode() throws IOException {
      return this.connection.getResponseCode();
   }

   public InputStream getInputStream() throws IOException {
      return this.connection.getInputStream();
   }

   public InputStream getErrorStream() throws IOException {
      return this.connection.getErrorStream();
   }

   public Map<String, List<String>> getHeaderFields() {
      return this.connection.getHeaderFields();
   }

   public void disconnect() {
      this.connection.disconnect();
   }
}
