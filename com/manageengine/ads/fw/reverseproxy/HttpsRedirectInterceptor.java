package com.manageengine.ads.fw.reverseproxy;

import com.manageengine.ads.fw.util.XMLHandler;
import com.predic8.membrane.core.exchange.Exchange;
import com.predic8.membrane.core.http.Response;
import com.predic8.membrane.core.interceptor.AbstractInterceptor;
import com.predic8.membrane.core.interceptor.Outcome;

public class HttpsRedirectInterceptor extends AbstractInterceptor {
   private static Boolean isHttpDisbaled = null;

   public void init() throws Exception {
      this.name = "Https Redirect interceptor";
      XMLHandler serverXML = new XMLHandler("server.xml");
      isHttpDisbaled = serverXML.getConnectionSettings("name", "WebServer", "port") == null;
   }

   public Outcome handleRequest(Exchange exc) throws Exception {
      int localPort = exc.getHandler().getLocalPort();
      if (localPort == 80 && !isHttpDisbaled) {
         String targetString = "https://" + exc.getOriginalHostHeaderHost() + exc.getRequest().getUri();
         exc.setResponse(Response.redirect(targetString, false).build());
         return Outcome.RETURN;
      } else {
         return Outcome.CONTINUE;
      }
   }
}
