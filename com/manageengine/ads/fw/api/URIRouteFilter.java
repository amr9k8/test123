package com.manageengine.ads.fw.api;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class URIRouteFilter {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static boolean isRoutingRequired(ServletRequest servletrequest, ServletResponse servletresponse, FilterChain filterchain) throws IOException, ServletException {
      boolean isRoutingRequired = false;

      try {
         HttpServletRequest request = (HttpServletRequest)servletrequest;
         Boolean ignoreRouting = Boolean.parseBoolean(request.getParameter("ignoreRouting"));
         if (ignoreRouting) {
            return false;
         }

         HttpSession session = request.getSession();
         JSONObject refererProductMap = (JSONObject)session.getAttribute("refererProductMap");
         if (refererProductMap == null) {
            refererProductMap = new JSONObject();
            session.setAttribute("refererProductMap", refererProductMap);
         }

         String requestURI = request.getRequestURI();
         String fullURL = request.getQueryString() == null
            ? request.getRequestURL().toString()
            : request.getRequestURL().toString() + "?" + request.getQueryString();
         String referer = request.getHeader("Referer");
         if (!requestURI.contains("URIRouteAction") && referer != null) {
            String productId = null;
            if (refererProductMap.has(referer)) {
               productId = refererProductMap.optString(referer, null);
            } else if (referer.contains("isRoutingRequired") || referer.contains("URIRouteAction")) {
               String[] queryParams = new URI(referer).getQuery().split("&");

               for (String queryParam : queryParams) {
                  String[] param = queryParam.split("=");
                  if (param[0].equals("productId")) {
                     productId = param[1];
                     break;
                  }
               }
            }

            if (productId != null) {
               String url = "/URIRouteAction.do?productId=" + productId + "&url=" + URLEncoder.encode(requestURI, "UTF-8");
               if (requestURI.contains(".") && !requestURI.contains(".do")) {
                  url = url + "&isResource=true";
                  refererProductMap.put(fullURL, productId);
               }

               if (requestURI.contains(".do")) {
                  url = url + "&isAction=true";
               }

               request.setAttribute("routeURL", url);
               request.setAttribute("isForwardURL", "true");
               return true;
            }
         }
      } catch (Exception var18) {
         logger.log(Level.INFO, "Exception in URIRouteFilter :" + var18.getMessage());
      }

      return isRoutingRequired;
   }
}
