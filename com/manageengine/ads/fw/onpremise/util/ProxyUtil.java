package com.manageengine.ads.fw.onpremise.util;

import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.balancer.BalancerHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.net.URL;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;

public class ProxyUtil {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static StringBuffer getRequestURL(HttpServletRequest request) {
      String xForwardedFor = getForwardedHeaderValue(request);
      StringBuffer serverURL = new StringBuffer();
      String reqURI = request.getRequestURI() != null ? request.getRequestURI() : "";

      try {
         if (xForwardedFor != null) {
            String proxyProtocol = null;
            String proxyHost = null;
            String proxyPort = null;
            boolean isLBDirect = "true".equalsIgnoreCase(request.getHeader("LB_DIRECT"));
            boolean isRPDirect = "true".equalsIgnoreCase(request.getHeader("isReverseProxyDirect"));
            boolean requestFromLoadBalancer = request.getHeader("balancer") != null;
            boolean requestFromReverseProxy = CommonUtil.isRequestFromReverseProxy(request);
            logger.log(Level.INFO, "Request is considered forwarded : " + xForwardedFor + " isLBDirect:" + isLBDirect + " isRPDirect:" + isRPDirect);
            URL url = ADSObjectBuilder.getInstance().getProductDataProviderImpl().getProxyURL();
            if (url != null) {
               proxyProtocol = url.getProtocol();
               proxyHost = url.getHost();
               proxyPort = String.valueOf(url.getPort());
            }

            if (requestFromLoadBalancer && isLBDirect && FeatureUtil.isFeatureConfigured("LOAD_BALANCING")) {
               proxyProtocol = BalancerHandler.getConfig().optString("PROTOCOL", null);
               proxyHost = BalancerHandler.getConfig().optString("IP", null);
               proxyPort = BalancerHandler.getConfig().optString("PORT", null);
            }

            if (requestFromReverseProxy && isRPDirect) {
               String rpURL = request.getHeader("ReverseProxyURL");
               String rpProductContext = request.getHeader("ProductContext");
               if (requestFromReverseProxy && rpURL != null && !isLBDirect) {
                  URL rp = new URL(rpURL);
                  proxyProtocol = rp.getProtocol();
                  proxyHost = rp.getHost();
                  proxyPort = String.valueOf(rp.getPort());
                  if (rpProductContext != null) {
                     String ctx = request.getContextPath();
                     String path = reqURI.replaceFirst(ctx, "");
                     reqURI = rpProductContext + path;
                  }
               }
            }

            if (!StrUtil.isEmpty(proxyProtocol) && !StrUtil.isEmpty(proxyHost) && !StrUtil.isEmpty(proxyPort)) {
               serverURL.append(proxyProtocol).append("://").append(proxyHost).append(":").append(proxyPort).append(reqURI);
            }
         }

         if (StrUtil.isEmpty(serverURL.toString())) {
            serverURL = request.getRequestURL();
         }
      } catch (Exception var17) {
         logger.log(Level.INFO, "", (Throwable)var17);
         serverURL = request.getRequestURL();
      }

      logger.log(Level.INFO, "ProxyUtil.getRequestURL returning : ", serverURL.toString());
      return serverURL;
   }

   public static String getForwardedHeaderValue(HttpServletRequest request) {
      String value = null;

      try {
         value = request.getHeader("X-Forwarded-For");
         String remoteIPHeader = getCustomRemoteIpHeader();
         if (remoteIPHeader != null && (StrUtil.isEmpty(value) || "unknown".equalsIgnoreCase(value))) {
            value = request.getHeader(remoteIPHeader);
         }

         if (StrUtil.isEmpty(value) || "unknown".equalsIgnoreCase(value)) {
            value = request.getHeader("Proxy-Client-IP");
         }

         if (StrUtil.isEmpty(value) || "unknown".equalsIgnoreCase(value)) {
            value = request.getHeader("WL-Proxy-Client-IP");
         }

         if (StrUtil.isEmpty(value) || "unknown".equalsIgnoreCase(value)) {
            value = request.getHeader("HTTP_CLIENT_IP");
         }

         if (StrUtil.isEmpty(value) || "unknown".equalsIgnoreCase(value)) {
            value = request.getHeader("X_FORWARDED_FOR");
         }

         if (StrUtil.isEmpty(value) || "unknown".equalsIgnoreCase(value)) {
            value = request.getHeader("HTTP_X_FORWARDED_FOR");
         }

         if (StrUtil.isEmpty(value) || "unknown".equalsIgnoreCase(value)) {
            value = request.getHeader("HTTP_X_FORWARDED");
         }

         if (StrUtil.isEmpty(value) || "unknown".equalsIgnoreCase(value)) {
            value = request.getHeader("HTTP_X_CLUSTER_CLIENT_IP");
         }

         if (StrUtil.isEmpty(value) || "unknown".equalsIgnoreCase(value)) {
            value = request.getHeader("HTTP_FORWARDED_FOR");
         }

         if (StrUtil.isEmpty(value) || "unknown".equalsIgnoreCase(value)) {
            value = request.getHeader("HTTP_FORWARDED");
         }

         if (StrUtil.isEmpty(value) || "unknown".equalsIgnoreCase(value)) {
            value = request.getHeader("HTTP_VIA");
         }

         if (StrUtil.isEmpty(value) || "unknown".equalsIgnoreCase(value)) {
            value = request.getHeader("REMOTE_ADDR");
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "", (Throwable)var3);
      }

      return value;
   }

   public static String getCustomRemoteIpHeader() {
      return System.getProperty("adsf.remoteIpHeader");
   }

   public static URL getReqURL(HttpServletRequest request) {
      URL url = null;

      try {
         url = new URL(getRequestURL(request).toString());
         if (url.getPort() == -1) {
            String protocol = url.getProtocol();
            int port = protocol.equalsIgnoreCase("https") ? 443 : 80;
            url = new URL(url.getProtocol(), url.getHost(), port, url.getFile());
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
      }

      return url;
   }

   public static String getClientIpAddress(HttpServletRequest request) {
      String clientIp = getForwardedHeaderValue(request);
      if (clientIp == null || clientIp.length() == 0 || "unknown".equalsIgnoreCase(clientIp)) {
         clientIp = request.getRemoteAddr();
      }

      return new StringTokenizer(clientIp, ",").nextToken().trim();
   }

   public static boolean isForwardedRequest(HttpServletRequest request) {
      boolean isForwardedRequest = request.getHeader("X-Forwarded-For") != null
         || request.getHeader("Proxy-Client-IP") != null
         || request.getHeader("WL-Proxy-Client-IP") != null
         || request.getHeader("HTTP_X_FORWARDED_FOR") != null
         || request.getHeader("HTTP_X_FORWARDED") != null
         || request.getHeader("HTTP_X_CLUSTER_CLIENT_IP") != null
         || request.getHeader("HTTP_CLIENT_IP") != null
         || request.getHeader("HTTP_FORWARDED_FOR") != null
         || request.getHeader("HTTP_FORWARDED") != null
         || request.getHeader("HTTP_VIA") != null
         || request.getHeader("REMOTE_ADDR") != null;
      String remoteHostHeader = System.getProperty("adsf.remoteIpHeader");
      if (remoteHostHeader != null) {
         isForwardedRequest = isForwardedRequest || request.getHeader(remoteHostHeader) != null;
      }

      return isForwardedRequest;
   }
}
