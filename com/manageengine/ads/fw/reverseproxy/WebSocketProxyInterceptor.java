package com.manageengine.ads.fw.reverseproxy;

import com.predic8.membrane.core.Router;
import com.predic8.membrane.core.exchange.Exchange;
import com.predic8.membrane.core.interceptor.AbstractInterceptor;
import com.predic8.membrane.core.interceptor.Outcome;
import com.predic8.membrane.core.util.URLUtil;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class WebSocketProxyInterceptor extends AbstractInterceptor {
   private String url;
   private String pathQuery;
   private Set<String> contexts = new HashSet<>();

   public void init(Router router) throws Exception {
      this.name = "Websocket interceptor";
      this.router = router;
   }

   public void init() throws Exception {
      this.pathQuery = this.url == null ? null : URLUtil.getPathQuery(this.getRouter().getUriFactory(), this.url);
   }

   public Outcome handleRequest(Exchange exc) throws Exception {
      if ("websocket".equalsIgnoreCase(exc.getRequest().getHeader().getFirstValue("Upgrade"))) {
         exc.setProperty("use-websocket", Boolean.TRUE);
         String requestURI = exc.getRequestURI();
         String originalRequestUri = exc.getOriginalRequestUri();
         String accessURL = this.getParamValue(originalRequestUri, "ACCESS_URL");
         boolean isContextMatchExists = false;
         String matchingContext = "";

         for (String context : this.contexts) {
            if (accessURL.startsWith(context + "/") || accessURL.startsWith(context + "?") || accessURL.equals(context)) {
               isContextMatchExists = true;
               matchingContext = context;
               break;
            }
         }

         if (isContextMatchExists) {
            exc.getRequest().setUri(matchingContext + requestURI);
            exc.setOriginalRequestUri(matchingContext + requestURI);
         }

         if (this.url != null) {
            exc.getRequest().setUri(this.pathQuery);
            exc.getDestinations().set(0, this.url);
         }
      }

      return Outcome.CONTINUE;
   }

   private String getParamValue(String url, String paramName) throws UnsupportedEncodingException {
      int i = url.indexOf("?");
      Map<String, String> paramsMap = new HashMap<>();
      if (i > -1) {
         String searchURL = url.substring(url.indexOf("?") + 1);
         String[] params = searchURL.split("&");

         for (String param : params) {
            String[] temp = param.split("=");
            paramsMap.put(temp[0], URLDecoder.decode(temp[1], "UTF-8"));
         }
      }

      return paramsMap.get(paramName) == null ? "" : paramsMap.get(paramName);
   }

   public void setContext(Map<String, String> productMap) {
      this.contexts.clear();

      for (String key : productMap.keySet()) {
         if (!key.equals("/")) {
            this.contexts.add(key);
         }
      }
   }

   public void addContext(String context) {
      this.contexts.add(context);
   }

   public void removeContext(String context) {
      this.contexts.remove(context);
   }
}
