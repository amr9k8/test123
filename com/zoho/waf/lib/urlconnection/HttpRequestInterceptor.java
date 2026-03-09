package com.zoho.waf.lib.urlconnection;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFExecutor;
import com.zoho.waf.instrumentation.WAFInstrumentClassException;
import com.zoho.waf.lib.error.ResourceAccessException;
import com.zoho.waf.lib.urlconnection.error.URLConnectionException;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.Map;

public class HttpRequestInterceptor implements WAFExecutor {
   private static final ThreadLocal<Object> INTERCEPTED = new ThreadLocal<>();
   protected static String HTTP_REQUEST = "HttpRequest";

   @Override
   public void call(Map<String, Object> params) {
      Object req = params.get(HTTP_REQUEST);
      if (WAFAgentProxy.isInstanceInitialised()) {
         if (INTERCEPTED.get() != req) {
            INTERCEPTED.set(req);

            try {
               URL url = new URL(this.getRequestUrl(req));
               HttpURLConnectionRequest request = new HttpURLConnectionRequest(url);
               request.setMethod(this.getHttpMethod(req));
               HttpAccess httpAccess = new HttpAccess(request);
               httpAccess.before();
            } catch (URLConnectionException | ResourceAccessException | MalformedURLException | RuntimeException var9) {
               throw new WAFInstrumentClassException(var9);
            } finally {
               INTERCEPTED.remove();
            }
         }
      }
   }

   protected String getHttpMethod(Object req) {
      return null;
   }

   protected String getRequestUrl(Object req) {
      return null;
   }
}
