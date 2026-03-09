package com.zoho.waf.lib.urlconnection;

import com.zoho.waf.core.http.HttpRequest;
import com.zoho.waf.lib.urlconnection.error.URLConnectionException;
import com.zoho.waf.lib.urlconnection.util.URLUtil;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URL;
import java.util.Map.Entry;

public class HttpURLConnectionRequest extends HttpRequest {
   private URL url;

   HttpURLConnectionRequest() throws URLConnectionException {
   }

   public HttpURLConnectionRequest(String url) throws URLConnectionException {
      this(URLUtil.parse(url));
   }

   public HttpURLConnectionRequest(URL context, String urlString) throws URLConnectionException {
      this(URLUtil.parse(context, urlString));
   }

   public HttpURLConnectionRequest(URL url) throws URLConnectionException {
      URLUtil.validateHttpScheme(url);
      this.url = url;
   }

   HttpURLConnectionRequest(HttpURLConnectionRequest requestContext, URL url, String method) throws URLConnectionException, IOException {
      this.setURL(url);
      if (requestContext != null) {
         if (method == null) {
            method = requestContext.getMethod();
         }

         for (Entry<String, String[]> headerEntry : requestContext.getHeaderMap().entrySet()) {
            this.addHeader(headerEntry.getKey(), headerEntry.getValue());
         }

         this.setRequestBody(requestContext.getRequestBody());
      }

      this.setMethod(method);
   }

   void setURL(URL url) {
      this.url = url;
   }

   public URL getConnectionURL() {
      return this.url;
   }

   @Override
   public String getURL() {
      return this.url.toString();
   }

   @Override
   public String getURI() {
      return this.url.getPath();
   }

   @Override
   public String getQueryString() {
      return this.url.getQuery();
   }

   @Override
   public String getServerName() {
      return this.url.getHost();
   }

   @Override
   public int getServerPort() {
      return this.url.getPort() == -1 ? this.url.getDefaultPort() : this.url.getPort();
   }

   public void setRequestBody(byte[] bytes) throws UnsupportedEncodingException {
      String characterEncoding = this.getCharacterEncoding();
      if (characterEncoding == null) {
         characterEncoding = DEFAULT_BODY_CHARSET.name();
      }

      super.setRequestBody(new String(bytes, characterEncoding));
   }

   @Override
   public String getScheme() {
      return this.url.getProtocol();
   }

   @Override
   public String getFragment() {
      return null;
   }

   @Override
   public Object getValue() {
      return null;
   }
}
