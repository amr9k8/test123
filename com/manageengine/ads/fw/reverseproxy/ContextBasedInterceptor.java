package com.manageengine.ads.fw.reverseproxy;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.ConnectionUtil;
import com.predic8.membrane.core.exchange.Exchange;
import com.predic8.membrane.core.http.Message;
import com.predic8.membrane.core.http.Response;
import com.predic8.membrane.core.interceptor.Outcome;
import com.predic8.membrane.core.ws.relocator.Relocator;
import java.io.IOException;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import org.apache.commons.lang3.StringEscapeUtils;

public class ContextBasedInterceptor extends ReverseProxyInterceptor {
   protected static final String HOST = "HOST";
   protected static final String PORT = "PORT";
   protected static final String SCHEME = "SCHEME";
   protected static final String ACCESSURL = "ACCESSURL";
   private static final String HOST_PORT = "HOST_PORT";
   protected Map<String, String> contextVSProduct;
   private Map<String, String> urlVSContext;
   protected Map<String, String> contextVSProductContext;
   protected ArrayList<String> contexts = new ArrayList<>();
   protected Boolean hasEmptyContext = false;

   public void setContextVSProduct(Map<String, String> productMap) {
      String emptyContextURL = null;
      this.contextVSProduct = productMap;
      this.contexts.clear();
      this.hasEmptyContext = false;

      for (String key : productMap.keySet()) {
         if (key.equals("/")) {
            this.hasEmptyContext = true;
            emptyContextURL = productMap.get(key);
         } else {
            this.contexts.add(key);
         }
      }

      if (this.hasEmptyContext) {
         productMap.put("", emptyContextURL);
      }
   }

   public void setContextVsProductContext(Map<String, String> contextVSProductContext) {
      this.contextVSProductContext = contextVSProductContext;
   }

   public void removeContext(String context) {
      this.contextVSProduct.remove(context);
      this.contexts.remove(context);
      this.contextVSProductContext.remove(context);
   }

   public void updateContext(String context, String url) {
      this.contextVSProduct.put(context, url);
   }

   public void setURLVSContext(Map<String, String> urlContextMap) {
      this.urlVSContext = urlContextMap;
   }

   public ContextBasedInterceptor() {
      this.name = "ContextBasedInterceptor";
      initSSLContext();
   }

   @Override
   public Outcome handleRequest(Exchange exc) throws Exception {
      try {
         this.doAccessLogging(exc);
         if (exc.getRequest() == null) {
            return Outcome.CONTINUE;
         }

         String requestURI = exc.getRequest().getUri();
         String hostName = exc.getRequest().getHeader().getHost();
         if (requestURI.startsWith("@") || hostName.contains("@")) {
            logger.log(Level.INFO, "Request URI starts with '@', Request blocked to avoid SSRF attack");
            exc.block(exc.getRequest());
         }

         if (Boolean.parseBoolean(ObjectFactory.getServiceProperty("security.restrict_access_by_ip", "false"))
            && ConnectionUtil.isValidIP(hostName.split(":")[0])) {
            ADSResourceBundle rb = I18N.getInstance().getBundle();
            exc.setResponse(Response.forbidden(rb.getString("ads.common.error.access_denied")).build());
            return Outcome.RETURN;
         }

         exc.getRequest().getHeader().setValue("ReverseProxy", "true");
         if (StringUtil.isNullOrEmpty(exc.getRequest().getHeader().getFirstValue("ReverseProxyURL"))) {
            exc.getRequest()
               .getHeader()
               .setValue("ReverseProxyURL", this.getProtocol(exc) + "://" + exc.getOriginalHostHeaderHost() + ":" + exc.getHandler().getLocalPort());
         }

         exc.getRequest().getHeader().setValue("isContextBaseReverseProxyRequest", "true");
         exc.getRequest().getHeader().setValue("reverseProxyTagSet", ReverseProxyHandler.getReverseProxyTagSet().toString());
         exc.getRequest().getHeader().setValue("isReverseProxyDirect", this.isForwarded(exc));
         String referer = exc.getRequest().getHeader().getFirstValue("Referer");
         String targetString = (String)exc.getDestinations().get(0);
         HashMap<String, String> targetURLDetails = this.getURLDetails(targetString);
         int localPort = exc.getHandler().getLocalPort();
         String refererScheme = this.getProtocol(exc);
         exc.getRequest().getHeader().setValue("ReverseProxyScheme", refererScheme);
         String refererHost = localPort != 80 && localPort != 443 ? exc.getOriginalHostHeaderHost() + ":" + localPort : exc.getOriginalHostHeaderHost();
         String fullRefererHost = refererScheme + "://" + refererHost;

         for (String context : this.contexts) {
            if (requestURI.matches("([/]+STATE_ID/[0-9]+[" + context + "]*/.*)")) {
               requestURI = requestURI.replace(context, "");
               requestURI = requestURI.replace("//", "/");
            }
         }

         boolean isContextMatchExists = false;
         String matchingContext = "";
         if (referer != null && referer.contains("ignoreRouting=true")) {
            if (referer != null) {
               for (String contextx : this.contexts) {
                  String refererWithContext = fullRefererHost + contextx;
                  if (referer != null
                     && (referer.equals(refererWithContext) || referer.startsWith(refererWithContext + "/") || referer.startsWith(refererWithContext + "?"))) {
                     isContextMatchExists = true;
                     matchingContext = contextx;
                     break;
                  }
               }
            }
         } else {
            for (String contextxx : this.contexts) {
               if (requestURI.startsWith(contextxx + "/") || requestURI.startsWith(contextxx + "?") || requestURI.equals(contextxx)) {
                  isContextMatchExists = true;
                  matchingContext = contextxx;
                  break;
               }
            }
         }

         if (!isContextMatchExists) {
            if (!requestURI.contains("ignoreReferer") && !requestURI.contains("ADS_SECURITY_TOKEN")) {
               for (String contextxxx : this.contexts) {
                  String refererWithContext = fullRefererHost + contextxxx;
                  if (!isContextMatchExists
                     && referer != null
                     && (referer.equals(refererWithContext) || referer.startsWith(refererWithContext + "/") || referer.startsWith(refererWithContext + "?"))) {
                     exc.setResponse(Response.redirect(contextxxx + requestURI, false).build());
                     return Outcome.RETURN;
                  }
               }
            }

            if (!this.hasEmptyContext) {
               exc.setResponse(Response.badRequest().build());
               return Outcome.RETURN;
            }

            matchingContext = "";
         }

         requestURI = requestURI.replaceFirst(matchingContext, "");
         if (!requestURI.startsWith("/")) {
            requestURI = "/" + requestURI;
         }

         exc.getRequest().getHeader().add("ProductContext", matchingContext);
         exc.getRequest().setUri(requestURI);
         exc.setOriginalRequestUri(requestURI);
         String productTarget = this.contextVSProduct.get(matchingContext).toLowerCase();
         String targetContext = this.contextVSProductContext.get(matchingContext);
         if (targetContext != null && !requestURI.startsWith(targetContext)) {
            targetString = productTarget + targetContext + requestURI;
         } else {
            targetString = productTarget + requestURI;
         }

         targetURLDetails = this.getURLDetails(targetString);
         exc.getDestinations().set(0, targetString);
         String encodedHost = URLEncoder.encode(refererHost + "/", "utf-8");
         String fullEncodedHost = URLEncoder.encode(fullRefererHost, "utf-8");
         String replaceString = targetURLDetails.get("HOST");
         String fullReplaceString = targetURLDetails.get("ACCESSURL");
         boolean ignoreReplaceHost = this.getParamValue(requestURI, "ignoreReplaceHost").equals("true");
         if (requestURI.contains(encodedHost) && !ignoreReplaceHost) {
            String replacedRequestURI = requestURI.replaceAll("(?i)" + fullEncodedHost, URLEncoder.encode(fullReplaceString, "utf-8"));
            replacedRequestURI = replacedRequestURI.replaceAll("(?i)" + encodedHost, URLEncoder.encode(replaceString + "/", "utf-8"));
            replacedRequestURI = replacedRequestURI.replace(URLEncoder.encode(matchingContext + "/", "utf-8"), URLEncoder.encode("/", "utf-8"));
            replacedRequestURI = replacedRequestURI.replace(matchingContext + "/", "/");
            replacedRequestURI = replacedRequestURI.replace(URLEncoder.encode(matchingContext + "?", "utf-8"), URLEncoder.encode("?", "utf-8"));
            replacedRequestURI = replacedRequestURI.replace(matchingContext + "?", "?");
            targetString = targetString.replace(requestURI, replacedRequestURI);
            exc.getDestinations().set(0, targetString);
         }

         if (targetString.toLowerCase().startsWith("https")) {
            exc.setProperty("SSL_CONTEXT", sslContext);
         } else {
            exc.setProperty("SSL_CONTEXT", null);
         }

         if (referer != null) {
            referer = referer.replace(fullRefererHost, fullReplaceString);
            referer = referer.replace(refererHost, replaceString);
            referer = referer.replace(matchingContext + "/", "/");
            referer = referer.replace(matchingContext + "?", "?");
            exc.getRequest().getHeader().setValue("Referer", referer);
         }

         this.handleRequestCookie(exc);
         this.setClientRemoteIP(exc);
         String destination = exc.getRequest().getHeader().getFirstValue("Destination");
         if (destination == null) {
            return Outcome.CONTINUE;
         }

         if (!destination.contains("://")) {
            return Outcome.CONTINUE;
         }

         if (!this.isSameSchemeHostAndPort(this.getProtocol(exc) + "://" + exc.getRequest().getHeader().getHost(), destination)) {
            return Outcome.CONTINUE;
         }

         if (exc.getDestinations().isEmpty()) {
            exc.getRequest().getHeader().setValue("Destination", new URL(destination).getFile());
            return Outcome.CONTINUE;
         }

         exc.getRequest()
            .getHeader()
            .setValue(
               "Destination",
               Relocator.getNewLocation(
                  destination, targetURLDetails.get("SCHEME"), targetURLDetails.get("HOST"), Integer.parseInt(targetURLDetails.get("PORT"))
               )
            );
      } catch (Exception var21) {
         var21.printStackTrace();
         throw var21;
      }

      return Outcome.CONTINUE;
   }

   @Override
   public Outcome handleResponse(Exchange exc) throws Exception {
      if (exc.getResponse() == null) {
         return Outcome.CONTINUE;
      } else {
         String requestURI = exc.getRequest().getUri();
         if (requestURI.isEmpty() || requestURI.equals("/")) {
            exc.getResponse().getHeader().setValue("Pragma", "no-cache");
            exc.getResponse().getHeader().setValue("Expires", "0");
            exc.getResponse().getHeader().setValue("Cache-Control", "no-store");
         }

         int responseCode = exc.getResponse().getStatusCode();
         if (responseCode == 302 || responseCode == 303) {
            String redirectLocation = exc.getResponse().getHeader().getFirstValue("Location");
            String unEscapedRedirectLocation = StringEscapeUtils.unescapeHtml4(redirectLocation);
            boolean isDirectAccessURL = this.getParamValue(unEscapedRedirectLocation, "isDirectAccessURL").equals("true");
            if (!isDirectAccessURL) {
               String productContext = exc.getRequest().getHeader().getFirstValue("ProductContext");
               redirectLocation = this.getReplacedString(redirectLocation, exc);
               String targetcontext = this.contextVSProductContext.get(productContext.equalsIgnoreCase("") ? "/" : productContext);
               if (redirectLocation.startsWith(targetcontext)) {
                  redirectLocation = redirectLocation.replaceFirst(targetcontext, "");
               }

               String contextPath = this.getContextPath((String)exc.getDestinations().get(0));
               if (targetcontext.equalsIgnoreCase(contextPath)) {
                  contextPath = "";
               }

               if (redirectLocation.toLowerCase().startsWith("http")) {
                  exc.getResponse().getHeader().setValue("Location", redirectLocation);
               } else {
                  if (!redirectLocation.startsWith("/") && !redirectLocation.contains(contextPath) && !productContext.equalsIgnoreCase(contextPath)) {
                     productContext = productContext + contextPath;
                  }

                  if (productContext != null && (!redirectLocation.contains(productContext) || productContext.equals(""))) {
                     if (redirectLocation.startsWith("/")) {
                        redirectLocation = productContext + redirectLocation;
                     } else {
                        redirectLocation = productContext + "/" + redirectLocation;
                     }

                     if (!redirectLocation.contains("ignoreReferer")) {
                        redirectLocation = redirectLocation + (redirectLocation.contains("?") ? "&" : "?") + "ignoreReferer=true";
                     }
                  }
               }
            } else {
               redirectLocation = unEscapedRedirectLocation.replaceAll("&isDirectAccessURL=true", "");
               redirectLocation = redirectLocation.replaceAll("\\?isDirectAccessURL=true&", "?");
               redirectLocation = redirectLocation.replaceAll("\\?isDirectAccessURL=true", "");
               if (!redirectLocation.contains("ignoreReferer")) {
                  redirectLocation = redirectLocation + (redirectLocation.contains("?") ? "&" : "?") + "ignoreReferer=true";
               }
            }

            exc.getResponse().getHeader().setValue("Location", redirectLocation);
         }

         this.handleResponseCookie(exc);
         this.replaceBody(exc);
         String location = exc.getResponse().getHeader().getFirstValue("Location");
         if (location == null) {
            return Outcome.CONTINUE;
         } else if (!location.contains("://")) {
            return Outcome.CONTINUE;
         } else if (!this.isSameSchemeHostAndPort(location, (String)exc.getDestinations().get(0))) {
            return Outcome.CONTINUE;
         } else if (exc.getOriginalHostHeaderHost() == null) {
            exc.getResponse().getHeader().setValue("Location", new URL(location).getFile());
            return Outcome.CONTINUE;
         } else {
            return Outcome.CONTINUE;
         }
      }
   }

   private void replaceBody(Exchange exc) throws IOException, Exception {
      if (!exc.getResponse().isImage()) {
         String contentDisposition = exc.getResponse().getHeader().getFirstValue("content-disposition");
         contentDisposition = contentDisposition != null ? contentDisposition.toLowerCase() : "";
         if (!contentDisposition.contains("attachment") && !contentDisposition.contains("inline")) {
            Message res = exc.getResponse();
            String responseString = res.getBodyAsStringDecoded();
            String oldResponseString = responseString;
            String context = exc.getRequest().getHeader().getFirstValue("ProductContext");
            if (responseString.contains("initializeMainView(window")) {
               int commaCount = 0;
               int subStringlen = 0;
               int pattenMatchIndex = responseString.indexOf("initializeMainView(window");
               int startIndex = 0;

               for (int i = pattenMatchIndex; commaCount < 3; i++) {
                  if (responseString.charAt(i) == ',') {
                     if (++commaCount == 2) {
                        startIndex = subStringlen + 1;
                     }
                  }

                  subStringlen++;
               }

               responseString = responseString.substring(0, pattenMatchIndex + startIndex)
                  + "\""
                  + context
                  + "\""
                  + responseString.substring(pattenMatchIndex + subStringlen - 1, responseString.length());
               res.setBodyContent(responseString.getBytes(res.getCharset()));
            }

            String requestURI = exc.getRequestURI();
            String requestPath = requestURI.split("\\?")[0];
            if (!requestPath.contains(".") || requestPath.contains(".do")) {
               responseString = this.getReplacedString(responseString, exc);
               responseString = this.replaceMetaRefresh(responseString);
               if (!oldResponseString.equals(responseString)) {
                  res.setBodyContent(responseString.getBytes(res.getCharset()));
               }
            }
         }
      }
   }

   @Override
   protected String getReplacedString(String sourceString, Exchange exc) {
      String replaceString = exc.getOriginalHostHeaderHost() + ":" + exc.getHandler().getLocalPort();
      String fullReplaceString = this.getProtocol(exc) + "://" + replaceString;

      for (String productContext : this.contextVSProduct.keySet()) {
         String fullHost = this.contextVSProduct.get(productContext);
         String targetContext = this.contextVSProductContext.get(productContext);
         String[] hostSplit = fullHost.split("://");
         String hostScheme = hostSplit[0];
         String host = hostSplit[1];
         sourceString = sourceString.replaceAll("(?i)" + fullHost + targetContext, fullReplaceString + productContext);
         sourceString = sourceString.replaceAll("(?i)" + host + targetContext, replaceString + productContext);
         sourceString = sourceString.replaceAll("(?i)" + fullHost, fullReplaceString + productContext);
         sourceString = sourceString.replaceAll("(?i)" + host, replaceString + productContext);
         if (host.endsWith(":443") || host.endsWith(":80")) {
            String hostPart = host.split(":")[0];
            sourceString = sourceString.replaceAll(hostScheme + "://" + hostPart + targetContext + "/", fullReplaceString + "/");
            sourceString = sourceString.replaceAll(hostScheme + "://" + hostPart + "/", fullReplaceString + "/");
         }

         String encodedFullReplaceString = CommonUtil.encodeJavaScript(fullReplaceString + productContext).replace("\\", "\\\\");
         sourceString = sourceString.replaceAll("(?i)" + CommonUtil.encodeJavaScript(fullHost + targetContext).replace("\\", "\\\\"), encodedFullReplaceString);
         sourceString = sourceString.replaceAll("(?i)" + CommonUtil.encodeJavaScript(fullHost).replace("\\", "\\\\"), encodedFullReplaceString);
         if (host.endsWith(":443") || host.endsWith(":80")) {
            String hostPart = host.split(":")[0];
            sourceString = sourceString.replaceAll(
               CommonUtil.encodeJavaScript(hostScheme + "://" + hostPart + targetContext).replace("\\", "\\\\"), encodedFullReplaceString
            );
            sourceString = sourceString.replaceAll(CommonUtil.encodeJavaScript(hostScheme + "://" + hostPart).replace("\\", "\\\\"), encodedFullReplaceString);
         }
      }

      for (String fullHostx : this.urlVSContext.keySet()) {
         String productContext = this.urlVSContext.get(fullHostx);
         String targetContextx = this.contextVSProductContext.get(productContext);
         String[] hostSplitx = fullHostx.split("://");
         String hostSchemex = hostSplitx[0];
         String hostx = hostSplitx[1];
         sourceString = sourceString.replaceAll("(?i)" + fullHostx + targetContextx, fullReplaceString + productContext);
         sourceString = sourceString.replaceAll("(?i)" + hostx + targetContextx, replaceString + productContext);
         sourceString = sourceString.replaceAll("(?i)" + fullHostx, fullReplaceString + productContext);
         sourceString = sourceString.replaceAll("(?i)" + hostx, replaceString + productContext);
         if (hostx.endsWith(":443") || hostx.endsWith(":80")) {
            String hostPart = hostx.split(":")[0];
            sourceString = sourceString.replaceAll(hostSchemex + "://" + hostPart + targetContextx + "/", fullReplaceString + "/");
            sourceString = sourceString.replaceAll(hostSchemex + "://" + hostPart + "/", fullReplaceString + "/");
         }
      }

      return sourceString;
   }

   private String getContextPath(String urlString) {
      String result = "";

      try {
         String path = new URL(urlString).getPath();
         int contextIndex = path.indexOf("/", 1);
         if (contextIndex > 0) {
            result = path.substring(0, contextIndex);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return result;
   }

   protected HashMap<String, String> getURLDetails(String urlString) {
      HashMap<String, String> result = new HashMap<>();

      try {
         URL url = new URL(urlString);
         result.put("HOST", url.getHost().toLowerCase());
         result.put("PORT", "" + url.getPort());
         result.put("SCHEME", url.getProtocol());
         String accessURL = result.get("SCHEME") + "://" + result.get("HOST");
         String hostPort = result.get("HOST");
         if (url.getPort() != url.getDefaultPort()) {
            accessURL = accessURL + ":" + result.get("PORT");
            hostPort = hostPort + ":" + result.get("PORT");
         }

         result.put("ACCESSURL", accessURL);
         result.put("HOST_PORT", hostPort);
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return result;
   }
}
