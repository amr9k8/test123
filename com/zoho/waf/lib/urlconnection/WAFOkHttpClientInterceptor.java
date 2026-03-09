package com.zoho.waf.lib.urlconnection;

import com.zoho.waf.instrumentation.WAFInstrumentClassException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WAFOkHttpClientInterceptor extends HttpRequestInterceptor {
   private static final Logger LOGGER = Logger.getLogger(WAFOkHttpClientInterceptor.class.getName());
   private static final String REQUEST = "request";
   private static final String URL = "url";
   private static final String METHOD = "Method";

   @Override
   public void call(Map<String, Object> params) {
      Object call = params.get(HTTP_REQUEST);

      try {
         Method m = call.getClass().getMethod("request");
         m.setAccessible(true);
         Object req = m.invoke(call);
         params.put(HTTP_REQUEST, req);
      } catch (IllegalArgumentException | InvocationTargetException | NoSuchMethodException | SecurityException | IllegalAccessException var5) {
         throw new WAFInstrumentClassException(var5);
      }

      super.call(params);
   }

   @Override
   public String getHttpMethod(Object requestObject) {
      try {
         Method m = requestObject.getClass().getMethod("Method");
         m.setAccessible(true);
         return m.invoke(requestObject).toString();
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Unable to get request method. Exception :", (Throwable)var3);
         return null;
      }
   }

   @Override
   public String getRequestUrl(Object requestObject) {
      try {
         Method m = requestObject.getClass().getMethod("url");
         m.setAccessible(true);
         return m.invoke(requestObject).toString();
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Unable to get request url. Exception :", (Throwable)var3);
         return null;
      }
   }
}
