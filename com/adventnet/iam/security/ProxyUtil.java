package com.adventnet.iam.security;

import com.zoho.security.api.HttpConnection;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class ProxyUtil {
   static final Logger logger = Logger.getLogger(ProxyUtil.class.getName());

   public static void service(HttpServletRequest req, HttpServletResponse res, ProxyURL pu) throws ServletException, IOException {
      String urlstr = pu.getRemoteURL(req);
      doProxy(urlstr, req, res, pu);
   }

   public static void doProxy(String urlstr, HttpServletRequest req, HttpServletResponse res, ProxyURL proxyRule) throws IOException {
      if (req.getHeader("X-Proxied-for") != null) {
         throw new IAMSecurityException("Possible looping of proxy url " + req.getRequestURI());
      } else {
         HttpConnection conn = null;
         ByteArrayOutputStream bos = null;
         String method = req.getMethod();
         boolean isPatchRequest = false;
         if (isPatchRequest = "PATCH".equalsIgnoreCase(method)) {
            method = "POST";
         }

         try {
            conn = new HttpConnection(urlstr, method, SecurityFilterProperties.getProxyConnectionTimeOut(), SecurityFilterProperties.getProxyReadTimeOut());
            String remoteAddr = req.getRemoteAddr();
            SecurityFilterProperties filterProps = SecurityFilterProperties.getInstance(req);
            if (filterProps.isAuthenticationProviderConfigured()) {
               remoteAddr = filterProps.getAuthenticationProvider().getRemoteAddr(req, remoteAddr);
            }

            if (proxyRule.allowHeaders()) {
               copyRequestHeaders(req, conn, proxyRule.allowCookie(), proxyRule.getExcludedHeaders());
               if (proxyRule.allowCookie()) {
                  try {
                     conn.addRequestProperty("Z-SIGNED_REMOTE_USER_IP", SecurityUtil.generateSignature(remoteAddr, SecurityUtil.SystemAuthType.ISC));
                  } catch (Exception var15) {
                     logger.log(
                        Level.WARNING,
                        "SecurityProxy: Exception occurred while generating signature for remote IP. Exception Msg: {0}",
                        new Object[]{var15.getMessage()}
                     );
                  }
               }
            }

            if (isPatchRequest) {
               conn.setRequestProperty("X-Http-Method-Override", "PATCH");
            }

            conn.setFollowRedirect(filterProps.allowProxyURLRedirect());
            conn.setMaxRedirects(filterProps.getURLRedirectMaxLimit());
            conn.setPostMethodRedirect(filterProps.isEnabledPostMethodRedirect());
            if (proxyRule.allowCookie() || !IPUtil.isPrivateIP(remoteAddr)) {
               conn.addRequestProperty("X-Forwarded-For", remoteAddr);
               conn.addRequestProperty("X-Proxied-For", remoteAddr);
               conn.addRequestProperty("REMOTE_USER_IP", remoteAddr);
            }

            conn.setRequestProperty("ZSEC_PROXY_REQUEST", "true");
            if (proxyRule.allowReqBody() && HttpConnection.REQ_BODY_ALLOWED_METHODS.contains(method)) {
               bos = new ByteArrayOutputStream();
               copyStream(req.getInputStream(), bos);
               conn.setRequestBody(bos.toByteArray());
            }

            conn.connect();
            getResponse(conn, res);
         } catch (IAMSecurityException var16) {
            logger.log(Level.SEVERE, "Connection to proxy url failed : {0}, Exception : {1}", new Object[]{req.getRequestURI(), var16.getErrorCode()});
            throw new IAMSecurityException(var16.getErrorCode(), req.getRequestURI(), req.getRemoteAddr(), req.getHeader("Referer"));
         } finally {
            if (conn != null) {
               conn.disconnect();
            }

            if (bos != null) {
               bos.close();
            }
         }
      }
   }

   private static void copyRequestHeaders(HttpServletRequest req, HttpConnection conn, boolean copyCookie, List<String> excludedHeadersList) {
      boolean configuredExcludeHeaders = excludedHeadersList != null && excludedHeadersList.size() > 0;
      Enumeration<String> enm = req.getHeaderNames();

      while (enm.hasMoreElements()) {
         String hdr = enm.nextElement();
         if ((!configuredExcludeHeaders || !excludedHeadersList.contains(hdr))
            && (copyCookie || !"Cookie".equalsIgnoreCase(hdr) && !"host".equalsIgnoreCase(hdr))) {
            Enumeration<String> vals = req.getHeaders(hdr);

            while (vals.hasMoreElements()) {
               String val = vals.nextElement();
               if (val != null && !"ZSEC_PROXY_SERVER_NAME".equalsIgnoreCase(hdr) && !"ZSEC_PROXY_REQUEST".equalsIgnoreCase(hdr)) {
                  if ("host".equalsIgnoreCase(hdr)) {
                     conn.addRequestProperty("ZSEC_PROXY_SERVER_NAME", SecurityUtil.getServerName(req));

                     try {
                        String signature = SecurityUtil.sign();
                        conn.addRequestProperty("ZSEC_PROXY_SERVER_SIGNATURE", signature);
                     } catch (Exception var10) {
                        throw new IAMSecurityException("Unable to append iscsignature to the proxy url " + req.getRequestURI());
                     }
                  } else {
                     conn.addRequestProperty(hdr, val);
                     logger.log(Level.FINE, "Header name {0} value {1}", new Object[]{hdr, val});
                  }
               }
            }
         }
      }
   }

   private static void getResponse(HttpConnection conn, HttpServletResponse res) throws IOException {
      res.setStatus(conn.getResponseCode());
      Map<String, List<String>> map = conn.getHeaderFields();

      for (String headerName : map.keySet()) {
         if (headerName == null || !headerName.equalsIgnoreCase("transfer-encoding") && !headerName.equalsIgnoreCase("connection")) {
            for (String headerValue : map.get(headerName)) {
               res.addHeader(headerName, headerValue);
            }
         }
      }

      InputStream remoteIn = conn.getErrorStream();
      remoteIn = remoteIn == null ? conn.getInputStream() : remoteIn;
      if (remoteIn != null) {
         copyStream(remoteIn, res.getOutputStream());
      }
   }

   public static void copyStream(InputStream in, OutputStream out) throws IOException {
      int byteCount = 0;

      try {
         byte[] buf = new byte[4096];
         int bytesIn = 0;

         while ((bytesIn = in.read(buf)) != -1) {
            out.write(buf, 0, bytesIn);
            byteCount += bytesIn;
         }
      } catch (Exception var5) {
         logger.log(Level.WARNING, null, var5);
      }

      logger.log(Level.FINE, "Copied the bytes of size {0}", byteCount);
      out.flush();
   }

   public static boolean isProxyAPICall(HttpServletRequest request) {
      return false;
   }
}
