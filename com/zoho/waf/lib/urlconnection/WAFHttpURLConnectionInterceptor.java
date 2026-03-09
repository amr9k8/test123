package com.zoho.waf.lib.urlconnection;

import java.net.HttpURLConnection;

public class WAFHttpURLConnectionInterceptor extends HttpRequestInterceptor {
   @Override
   public String getRequestUrl(Object connectionObject) {
      HttpURLConnection connection = (HttpURLConnection)connectionObject;
      return connection.getURL().toString();
   }

   @Override
   public String getHttpMethod(Object connectionObject) {
      HttpURLConnection connection = (HttpURLConnection)connectionObject;
      return connection.getRequestMethod().toString();
   }
}
