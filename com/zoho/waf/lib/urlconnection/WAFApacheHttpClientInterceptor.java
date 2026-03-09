package com.zoho.waf.lib.urlconnection;

import java.lang.reflect.Method;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WAFApacheHttpClientInterceptor extends HttpRequestInterceptor {
   private static final String GET_URI = "getURI";
   private static final String ORG_APPACHE_COMMONS = "org.apache.commons";
   private static final String GET_NAME = "getName";
   private static final String GET_METHOD = "getMethod";
   private static final Logger LOGGER = Logger.getLogger(WAFApacheHttpClientInterceptor.class.getName());

   @Override
   public String getRequestUrl(Object requestObject) {
      try {
         Method getURI = requestObject.getClass().getMethod("getURI");
         getURI.setAccessible(true);
         return getURI.invoke(requestObject).toString();
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Unable to get request uri. Exception :", (Throwable)var3);
         return null;
      }
   }

   @Override
   public String getHttpMethod(Object requestObject) {
      try {
         Class<?> clz = requestObject.getClass();
         Method m = clz.getMethod(clz.getName().startsWith("org.apache.commons") ? "getName" : "getMethod");
         m.setAccessible(true);
         return m.invoke(requestObject).toString();
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Unable to get request method. Exception :", (Throwable)var4);
         return null;
      }
   }
}
