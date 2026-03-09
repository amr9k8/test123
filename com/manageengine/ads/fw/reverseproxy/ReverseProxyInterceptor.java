package com.manageengine.ads.fw.reverseproxy;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.onpremise.util.ProxyUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.ConnectionUtil;
import com.manageengine.ads.fw.util.IntegrationUtil;
import com.predic8.membrane.core.config.security.SSLParser;
import com.predic8.membrane.core.exchange.Exchange;
import com.predic8.membrane.core.http.HeaderField;
import com.predic8.membrane.core.http.HeaderName;
import com.predic8.membrane.core.http.Message;
import com.predic8.membrane.core.http.Request;
import com.predic8.membrane.core.http.Response;
import com.predic8.membrane.core.interceptor.AbstractInterceptor;
import com.predic8.membrane.core.interceptor.Outcome;
import com.predic8.membrane.core.rules.AbstractServiceProxy;
import com.predic8.membrane.core.rules.Rule;
import com.predic8.membrane.core.transport.ssl.StaticSSLContext;
import com.predic8.membrane.core.ws.relocator.Relocator;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.MalformedURLException;
import java.net.Socket;
import java.net.URI;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.security.SecureRandom;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509ExtendedTrustManager;
import org.apache.commons.lang3.StringEscapeUtils;
import org.apache.commons.lang3.StringUtils;
import org.htmlparser.Parser;
import org.htmlparser.Tag;
import org.htmlparser.filters.TagNameFilter;
import org.htmlparser.util.NodeList;
import org.htmlparser.util.SimpleNodeIterator;

public class ReverseProxyInterceptor extends AbstractInterceptor {
   protected static Logger logger = Logger.getLogger("ADSLogger");
   protected static Logger reverseProxyAccessLogger = Logger.getLogger("ReverseProxyAccessLog");
   protected static StaticSSLContext sslContext = null;
   private String target;
   private String targetHost;
   private int targetPort;
   private String targetProtocol;
   private HashMap<String, HashMap<String, String>> urlMap = null;

   public void setURLMap(HashMap<String, HashMap<String, String>> urlMap) {
      this.urlMap = urlMap;
   }

   public void setTarget(String target) {
      this.target = target;

      try {
         URL targetURL = new URL(target);
         this.targetHost = targetURL.getHost();
         this.targetPort = targetURL.getPort();
         this.targetProtocol = targetURL.getProtocol();
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception in ReverseProxyInterceptor:setTarget()");
      }
   }

   public ReverseProxyInterceptor() {
      this.name = "Reverse Proxy";
      initSSLContext();
   }

   public Outcome handleRequest(Exchange exc) throws Exception {
      this.doAccessLogging(exc);
      if (exc.getRequest() == null) {
         return Outcome.CONTINUE;
      } else {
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
         } else {
            exc.getRequest().getHeader().setValue("ReverseProxy", "true");
            exc.getRequest()
               .getHeader()
               .setValue("ReverseProxyURL", this.getProtocol(exc) + "://" + exc.getOriginalHostHeaderHost() + ":" + exc.getHandler().getLocalPort());
            exc.getRequest().getHeader().setValue("isReverseProxyDirect", this.isForwarded(exc));
            exc.getRequest().getHeader().setValue("reverseProxyTagSet", ReverseProxyHandler.getReverseProxyTagSet().toString());
            this.handleRequestCookie(exc);
            this.setClientRemoteIP(exc);
            int localPort = exc.getHandler().getLocalPort();
            String refererScheme = this.getProtocol(exc);
            exc.getRequest().getHeader().setValue("ReverseProxyScheme", refererScheme);
            String refererHost = localPort != 80 && localPort != 443 ? exc.getOriginalHostHeaderHost() + ":" + localPort : exc.getOriginalHostHeaderHost();
            String fullRefererHost = refererScheme + "://" + refererHost;
            String targetString = this.target + requestURI;
            exc.getDestinations().set(0, targetString);
            String referer = exc.getRequest().getHeader().getFirstValue("Referer");
            String encodedHost = URLEncoder.encode(refererHost, "utf-8");
            String fullEncodedHost = URLEncoder.encode(fullRefererHost, "utf-8");
            String replaceString = this.targetHost;
            String fullReplaceString = this.targetProtocol + "://" + this.targetHost;
            if (this.targetPort != 80 && this.targetPort != 443) {
               replaceString = replaceString + ":" + this.targetPort;
               fullReplaceString = fullReplaceString + ":" + this.targetPort;
            }

            if (requestURI.contains(encodedHost)) {
               String replacedRequestURI = requestURI.replaceAll("(?i)" + fullEncodedHost, URLEncoder.encode(fullReplaceString, "utf-8"));
               replacedRequestURI = replacedRequestURI.replaceAll("(?i)" + encodedHost, URLEncoder.encode(replaceString, "utf-8"));
               targetString = targetString.replace(requestURI, replacedRequestURI);
               exc.getDestinations().set(0, targetString);
            }

            if (referer != null) {
               referer = referer.replace(fullRefererHost, fullReplaceString);
               exc.getRequest().getHeader().setValue("Referer", referer);
            }

            if (this.targetProtocol.toLowerCase().equals("https")) {
               exc.setProperty("SSL_CONTEXT", sslContext);
            } else {
               exc.setProperty("SSL_CONTEXT", null);
            }

            String destination = exc.getRequest().getHeader().getFirstValue("Destination");
            if (destination == null) {
               return Outcome.CONTINUE;
            } else if (!destination.contains("://")) {
               return Outcome.CONTINUE;
            } else if (!this.isSameSchemeHostAndPort(this.getProtocol(exc) + "://" + exc.getRequest().getHeader().getHost(), destination)) {
               return Outcome.CONTINUE;
            } else if (exc.getDestinations().isEmpty()) {
               exc.getRequest().getHeader().setValue("Destination", new URL(destination).getFile());
               return Outcome.CONTINUE;
            } else {
               exc.getRequest()
                  .getHeader()
                  .setValue("Destination", Relocator.getNewLocation(destination, this.targetProtocol, this.targetHost, this.targetPort));
               return Outcome.CONTINUE;
            }
         }
      }
   }

   protected void doAccessLogging(Exchange exc) {
      try {
         if (exc == null || exc.getRequest() == null) {
            reverseProxyAccessLogger.log(Level.INFO, "", exc);
            return;
         }

         Request request = exc.getRequest();
         StringBuilder logInfo = new StringBuilder()
            .append(new URI(request.getUri()).getPath())
            .append(" HTTP/")
            .append(request.getVersion())
            .append(" ")
            .append(request.getMethod())
            .append(" Remote Addr ")
            .append(exc.getRemoteAddr())
            .append(" Remote IP : ")
            .append(exc.getRemoteAddrIp())
            .append(" Host Header : ")
            .append(exc.getOriginalHostHeader())
            .append(" User Agent :")
            .append(request.getHeader().getUserAgent());
         reverseProxyAccessLogger.log(Level.INFO, logInfo.toString());
      } catch (Exception var4) {
         reverseProxyAccessLogger.log(Level.INFO, "Error in logging" + var4.getMessage());
      }
   }

   public void handleAbort(Exchange exchange) {
      if (exchange.getResponse().getStatusCode() == 502) {
         Response response = Response.serverUnavailable("").build();
         response.setBodyContent(new String("").getBytes());
         exchange.setResponse(response);
      }

      super.handleAbort(exchange);
   }

   public Outcome handleResponse(Exchange exc) throws Exception {
      if (exc.getResponse() == null) {
         return Outcome.CONTINUE;
      } else {
         this.handleResponseCookie(exc);
         this.replaceBody(exc);
         String location = exc.getResponse().getHeader().getFirstValue("Location");
         if (location == null) {
            return Outcome.CONTINUE;
         } else {
            int responseCode = exc.getResponse().getStatusCode();
            if (responseCode == 302 || responseCode == 303) {
               String redirectLocation = exc.getResponse().getHeader().getFirstValue("Location");
               String unEscapedRedirectLocation = StringEscapeUtils.unescapeHtml4(redirectLocation);
               boolean isDirectAccessURL = this.getParamValue(unEscapedRedirectLocation, "isDirectAccessURL").equals("true");
               if (!isDirectAccessURL) {
                  location = this.getReplacedString(redirectLocation, exc);
               } else {
                  redirectLocation = unEscapedRedirectLocation.replaceAll("&isDirectAccessURL=true", "");
                  redirectLocation = redirectLocation.replaceAll("\\?isDirectAccessURL=true&", "?");
                  redirectLocation = redirectLocation.replaceAll("\\?isDirectAccessURL=true", "");
                  location = redirectLocation;
               }

               exc.getResponse().getHeader().setValue("Location", location);
            }

            if (!location.contains("://")) {
               return Outcome.CONTINUE;
            } else if (!this.isSameSchemeHostAndPort(location, (String)exc.getDestinations().get(0))) {
               return Outcome.CONTINUE;
            } else if (exc.getOriginalHostHeaderHost() == null) {
               exc.getResponse().getHeader().setValue("Location", new URL(location).getFile());
               return Outcome.CONTINUE;
            } else {
               exc.getResponse()
                  .getHeader()
                  .setValue("Location", Relocator.getNewLocation(location, this.getProtocol(exc), exc.getOriginalHostHeaderHost(), this.getPort(exc)));
               return Outcome.CONTINUE;
            }
         }
      }
   }

   protected boolean isSameSchemeHostAndPort(String location2, String location) throws MalformedURLException {
      try {
         if (!location.startsWith("/") && !location2.startsWith("/")) {
            URL loc2 = new URL(location2);
            URL loc1 = new URL(location);
            if (loc2.getProtocol() != null && !loc2.getProtocol().equals(loc1.getProtocol())) {
               return false;
            } else if (loc2.getHost() != null && !loc2.getHost().equals(loc1.getHost())) {
               return false;
            } else {
               int loc2Port = loc2.getPort() == -1 ? loc2.getDefaultPort() : loc2.getPort();
               int loc1Port = loc1.getPort() == -1 ? loc1.getDefaultPort() : loc1.getPort();
               return loc2Port == loc1Port;
            }
         } else {
            return false;
         }
      } catch (MalformedURLException var7) {
         logger.log(Level.INFO, "", (Throwable)var7);
         return false;
      }
   }

   protected int getPort(Exchange exc) {
      return exc.getHandler().getLocalPort();
   }

   protected String getProtocol(Exchange exc) {
      Rule r = exc.getRule();
      return r != null && r instanceof AbstractServiceProxy && ((AbstractServiceProxy)r).getSslInboundContext() != null ? "https" : "http";
   }

   private void replaceBody(Exchange exc) throws IOException, Exception {
      if (!exc.getResponse().isImage()) {
         String contentDisposition = exc.getResponse().getHeader().getFirstValue("content-disposition");
         contentDisposition = contentDisposition != null ? contentDisposition.toLowerCase() : "";
         if (!contentDisposition.contains("attachment") && !contentDisposition.contains("inline")) {
            String requestURI = exc.getRequestURI();
            String requestPath = requestURI.split("\\?")[0];
            if (!requestPath.contains(".") || requestPath.contains(".do")) {
               Message res = exc.getResponse();
               String responseString = res.getBodyAsStringDecoded();
               responseString = this.getReplacedString(responseString, exc);
               responseString = this.replaceMetaRefresh(responseString);
               if (!responseString.equals(responseString)) {
                  res.setBodyContent(responseString.getBytes(res.getCharset()));
               }
            }
         }
      }
   }

   private String getReplacedString(String sourceString, Exchange exc) {
      String replaceString = exc.getOriginalHostHeaderHost() + ":" + exc.getHandler().getLocalPort();
      String fullReplaceString = this.getProtocol(exc) + "://" + replaceString;
      sourceString = sourceString.replaceAll("(?i)" + this.target, fullReplaceString);
      sourceString = sourceString.replaceAll("(?i)" + this.targetHost + ":" + this.targetPort, replaceString);
      String encodedFullReplaceString = CommonUtil.encodeJavaScript(fullReplaceString).replace("\\", "\\\\");
      sourceString = sourceString.replaceAll("(?i)" + CommonUtil.encodeJavaScript(this.target).replace("\\", "\\\\"), encodedFullReplaceString);
      if (this.targetPort == 443 || this.targetPort == 80) {
         sourceString = sourceString.replaceAll("://" + this.targetHost + "/", "://" + replaceString + "/");
      }

      if (this.urlMap != null) {
         for (String urlMapKey : this.urlMap.keySet()) {
            HashMap urlMapValue = this.urlMap.get(urlMapKey);
            replaceString = urlMapValue.get("PROTOCOL") + "://" + exc.getOriginalHostHeaderHost() + ":" + urlMapValue.get("PORT");
            sourceString = sourceString.replaceAll("(?i)" + urlMapKey, replaceString.toLowerCase());
            String encodedReplaceString = CommonUtil.encodeJavaScript(replaceString).toLowerCase().replace("\\", "\\\\");
            String encodedSearchString = CommonUtil.encodeJavaScript(urlMapKey).replace("\\", "\\\\");
            sourceString = sourceString.replaceAll("(?i)" + encodedSearchString, encodedReplaceString);
         }
      }

      return sourceString;
   }

   protected String getParamValue(String url, String paramName) throws UnsupportedEncodingException {
      int i = url.indexOf("?");
      Map<String, String> paramsMap = new HashMap<>();
      if (i > -1) {
         String searchURL = url.substring(url.indexOf("?") + 1);
         String[] params = searchURL.split("&");

         for (String param : params) {
            String[] temp = param.split("=");
            paramsMap.put(temp[0], temp.length > 1 ? URLDecoder.decode(temp[1], "UTF-8") : "");
         }
      }

      return paramsMap.get(paramName) == null ? "" : paramsMap.get(paramName);
   }

   protected String replaceMetaRefresh(String data) {
      try {
         Pattern regexPattern = Pattern.compile("HTTP-EQUIV=\"Refresh\"|HTTP-EQUIV=Refresh", 2);
         Matcher matcher = regexPattern.matcher(data);
         if (matcher.find()) {
            Parser parser = new Parser(data);
            NodeList nodeList = parser.parse(new TagNameFilter("META"));
            String actualText = null;
            String toBeReplacedText = null;
            SimpleNodeIterator iterator = nodeList.elements();

            while (iterator.hasMoreNodes()) {
               Tag tag = (Tag)iterator.nextNode();
               String httpEquiv = tag.getAttribute("HTTP-EQUIV");
               if (httpEquiv.equalsIgnoreCase("refresh")) {
                  actualText = tag.toHtml();
                  String content = tag.getAttribute("CONTENT");
                  String url = content.split("=")[1];
                  toBeReplacedText = "<script> window.location.href=\"" + url + "\"; </script>";
               }
            }

            if (actualText != null) {
               data = data.replace(actualText, toBeReplacedText);
            }
         }
      } catch (Exception var13) {
         logger.log(Level.INFO, "Exception in ReverseProxyInterceptor.replaceMetaRefresh()" + var13.getMessage());
      }

      return data;
   }

   protected void setClientRemoteIP(Exchange exc) {
      String clientUUIDCookie = exc.getRequest().getHeader().getFirstCookie("CLIENT_UNIQUE_ID");
      String clientUUIDHeader = exc.getRequest().getHeader().getFirstValue("CLIENT_UNIQUE_ID");
      String clientUUID = clientUUIDHeader != null ? clientUUIDHeader : clientUUIDCookie;
      if (clientUUID != null && CommonUtil.isParentProductIntegrated() && !ReverseProxyHandler.rpClientIPMap.containsKey(clientUUID)) {
         String rpClientIp = ReverseProxyHandler.getRPClientIP(clientUUID);
         if (!StringUtil.isNullOrEmpty(rpClientIp)) {
            ReverseProxyHandler.setRPClientIP(clientUUID, rpClientIp);
            return;
         }
      }

      if (clientUUIDCookie == null || !ReverseProxyHandler.rpClientIPMap.containsKey(clientUUIDCookie)) {
         clientUUIDCookie = UUID.randomUUID().toString();
         exc.getRequest().getHeader().setValue("CLIENT_UNIQUE_ID", clientUUIDCookie);
         ReverseProxyHandler.setRPClientIP(clientUUIDCookie, exc.getRemoteAddrIp());
      }
   }

   protected void handleResponseCookie(Exchange exc) {
      List<HeaderField> cookieHeaders = exc.getResponse().getHeader().getValues(new HeaderName("Set-Cookie"));
      String clientUUID = exc.getRequest().getHeader().getFirstCookie("CLIENT_UNIQUE_ID");
      if (clientUUID == null || !ReverseProxyHandler.rpClientIPMap.containsKey(clientUUID)) {
         clientUUID = UUID.randomUUID().toString();
         HeaderField headerField = null;
         if (this.getProtocol(exc).equalsIgnoreCase("HTTPS")) {
            headerField = new HeaderField(new HeaderName("Set-Cookie"), "CLIENT_UNIQUE_ID=" + clientUUID + "; Path=/; SameSite=Strict; Secure; HttpOnly");
         } else {
            headerField = new HeaderField(new HeaderName("Set-Cookie"), "CLIENT_UNIQUE_ID=" + clientUUID + "; Path=/; SameSite=Strict; HttpOnly");
         }

         exc.getResponse().getHeader().add(headerField);
         ReverseProxyHandler.setRPClientIP(clientUUID, exc.getRemoteAddrIp());
      }

      if (!cookieHeaders.isEmpty()) {
         boolean isIntegratedRPProductsConfiguredHttps = ReverseProxyHandler.areIntegratedProductsConfiguredHttps();
         boolean isIntegratedProductsUsingHttps = IntegrationUtil.areIntegratedProductsUsingHttps(true);

         for (HeaderField cookie : cookieHeaders) {
            String finalCookie = cookie.getValue();
            String[] cookieValues = cookie.getValue().split(";");

            for (int i = 0; i < cookieValues.length; i++) {
               String cookieValue = cookieValues[i];
               String lowerCaseValue = cookieValue.toLowerCase().trim();
               if (lowerCaseValue.startsWith("path") && !lowerCaseValue.equals("path=/")) {
                  String[] pathValue = cookieValue.split("=");
                  String contextString = pathValue[1].substring(1);
                  finalCookie = finalCookie.replace(cookieValue, "path=/");
                  finalCookie = finalCookie.replace(cookieValues[0], contextString + "__" + cookieValues[0]);
               }
            }

            boolean isSecure = StringUtils.containsIgnoreCase(finalCookie, "secure");
            boolean isHttps = this.getProtocol(exc).equalsIgnoreCase("HTTPS");
            boolean isSharedCookie = CommonUtil.isSharedCookie(cookieValues[0].split("=")[0]);
            boolean isSecureCookieEnable = CommonUtil.isSecureCookieEnabled();
            if (!isSecure && isSecureCookieEnable && isHttps && isIntegratedProductsUsingHttps && isIntegratedRPProductsConfiguredHttps && isSharedCookie) {
               finalCookie = finalCookie + "; secure; ";
            }

            cookie.setValue(finalCookie);
         }
      }
   }

   protected void handleRequestCookie(Exchange exc) {
      String cookieString = exc.getRequest().getHeader().getFirstValue("Cookie");
      String targetString = (String)exc.getDestinations().get(0);
      if (cookieString != null) {
         String[] cookies = cookieString.split(";");
         String finalCookieString = "";
         HashMap<String, String> cookieMap = new HashMap<>();

         for (int i = 0; i < cookies.length; i++) {
            String[] keyValue = cookies[i].trim().split("=", 2);
            String value = keyValue.length > 1 ? keyValue[1] : "";
            if (keyValue[0].contains("__")) {
               String[] pathValue = keyValue[0].split("__");
               if (targetString.contains("/" + pathValue[0])) {
                  cookieMap.put(pathValue[1], value);
               }
            } else if (!cookieMap.containsKey(keyValue[0])) {
               cookieMap.put(keyValue[0], value);
            }
         }

         for (String key : cookieMap.keySet()) {
            finalCookieString = finalCookieString + key + "=" + cookieMap.get(key) + ";";
         }

         exc.getRequest().getHeader().setValue("Cookie", finalCookieString);
      }
   }

   protected static void initSSLContext() {
      if (sslContext == null) {
         String trustAllCertificates = ObjectFactory.getServiceProperty("fw.reverse_proxy_trustall_certs", "true");
         if (trustAllCertificates != null && !Boolean.parseBoolean(trustAllCertificates)) {
            sslContext = new StaticSSLContext(new SSLParser(), null, null);
         } else {
            SSLContext sc = trustAllCertificates();
            sslContext = new StaticSSLContext(new SSLParser(), sc);
         }
      }
   }

   protected static SSLContext trustAllCertificates() {
      SSLContext sc = null;

      try {
         sc = SSLContext.getInstance("TLS");
         sc.init(null, getADSTrustManager(), new SecureRandom());
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return sc;
   }

   protected static TrustManager[] getADSTrustManager() {
      return new TrustManager[]{new X509ExtendedTrustManager() {
         @Override
         public X509Certificate[] getAcceptedIssuers() {
            return null;
         }

         @Override
         public void checkServerTrusted(X509Certificate[] arg0, String arg1) throws CertificateException {
         }

         @Override
         public void checkClientTrusted(X509Certificate[] arg0, String arg1) throws CertificateException {
         }

         @Override
         public void checkServerTrusted(X509Certificate[] arg0, String arg1, SSLEngine arg2) throws CertificateException {
         }

         @Override
         public void checkServerTrusted(X509Certificate[] arg0, String arg1, Socket arg2) throws CertificateException {
         }

         @Override
         public void checkClientTrusted(X509Certificate[] arg0, String arg1, SSLEngine arg2) throws CertificateException {
         }

         @Override
         public void checkClientTrusted(X509Certificate[] arg0, String arg1, Socket arg2) throws CertificateException {
         }
      }};
   }

   public String isForwarded(Exchange exc) {
      String val = "false";

      try {
         String headerVal = exc.getRequest().getHeader().getXForwardedFor();
         if (headerVal == null) {
            headerVal = exc.getRequest().getHeader().getFirstValue(ProxyUtil.getCustomRemoteIpHeader());
         }

         if (headerVal == null || headerVal.equalsIgnoreCase(exc.getRemoteAddrIp())) {
            val = "true";
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "");
      }

      return val;
   }
}
