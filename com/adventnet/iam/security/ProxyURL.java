package com.adventnet.iam.security;

import com.zoho.waf.util.StringUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import org.w3c.dom.Element;

public class ProxyURL {
   private static final Logger logger = Logger.getLogger(ProxyURL.class.getName());
   private String path = null;
   private String remotePath = null;
   private String remoteServer = null;
   private String serviceParams = null;
   private boolean pathRegex = false;
   private Pattern pathPattern = null;
   private Properties properties = null;
   private boolean allowCookie = true;
   private boolean allowHeaders = true;
   private boolean allowQuerystring = true;
   private boolean allowReqBody = true;
   private List<String> excludedHeaders;

   public ProxyURL() {
   }

   public ProxyURL(Element element, Properties properties) {
      this.pathRegex = "true".equals(element.getAttribute("path-regex"));
      this.setPath(element.getAttribute("path"));
      this.setRemotePath(element.getAttribute("remote-path"));
      this.setRemoteServer(element.getAttribute("remote-server"));
      this.setServiceParams(element.getAttribute("service-params"));
      this.setAllowCookie(!"false".equalsIgnoreCase(element.getAttribute("allow-cookie")));
      this.setAllowHeaders(!"false".equalsIgnoreCase(element.getAttribute("allow-headers")));
      this.setAllowQuerystring(!"false".equalsIgnoreCase(element.getAttribute("allow-querystring")));
      this.setAllowBody(!"false".equalsIgnoreCase(element.getAttribute("allow-body")));
      this.setExcludedHeaders(element.getAttribute("exclude-headers"));
      this.properties = properties;
      this.validate();
   }

   public void setPath(String path) {
      this.path = path;
      if (this.pathRegex) {
         this.pathPattern = Pattern.compile(path);
      }
   }

   public void setRemotePath(String remotePath) {
      logger.log(Level.FINE, "Remote path   = {0}", remotePath);
      if (remotePath != null && !"".equals(remotePath.trim())) {
         this.remotePath = remotePath;
      } else {
         this.remotePath = this.path;
      }

      if (!this.remotePath.startsWith("/")) {
         this.remotePath = "/" + this.remotePath;
      }
   }

   public void setRemoteServer(String remoteServer) {
      this.remoteServer = remoteServer;
   }

   public void setServiceParams(String serviceParams) {
      this.serviceParams = serviceParams;
   }

   public String getRemoteURL(HttpServletRequest request) {
      String urlstr = this.remoteServer;
      if (this.pathRegex) {
         String rp = this.remotePath;
         String uri = SecurityUtil.getRequestURI(request);
         uri = SecurityUtil.ignoreURIPrefixAndTrailingSlash(uri, SecurityFilterProperties.getInstance(request));
         Matcher m = SecurityUtil.getTimeLimitedPatternMatcher(this.pathPattern, uri);
         if (!m.matches()) {
            throw new IAMSecurityException("Path regext does not match : " + this.path);
         }

         int gcnt = m.groupCount();

         for (int i = 1; i <= gcnt; i++) {
            rp = rp.replace("$" + i, m.group(i));
         }

         urlstr = urlstr + rp;
      } else {
         urlstr = urlstr + this.remotePath;
      }

      if (this.allowQuerystring) {
         urlstr = addParams(urlstr, request.getQueryString());
      }

      return addParams(urlstr, this.serviceParams);
   }

   public Pattern getPathPattern() {
      return this.pathPattern;
   }

   public String getRemoteServer() {
      return this.remoteServer;
   }

   public String getPath() {
      return this.path;
   }

   public boolean isProxyURLInRegex() {
      return this.pathRegex;
   }

   public void validate() {
      if (this.path != null && this.remoteServer != null && !"".equals(this.path.trim()) && !"".equals(this.remoteServer.trim())) {
         if (this.remoteServer.startsWith("$")) {
            String key = this.remoteServer.substring(1);
            String value = this.getPropertyValue(key);
            if (value == null || "".equals(value.trim())) {
               logger.log(
                  Level.SEVERE,
                  "Invalid proxy configuration :: The remote server security-property ''{0}'' is not configured or not yet loaded in proxy url ''{1}''",
                  new Object[]{key, this.path}
               );
               throw new IAMSecurityException("INVALID_CONFIGURATION");
            }

            this.remoteServer = value;
         }

         int startLoc = this.remotePath.indexOf("${");
         if (startLoc > -1) {
            int endLoc = this.remotePath.substring(startLoc).indexOf(125);
            if (endLoc == -1) {
               logger.log(
                  Level.SEVERE,
                  "Invalid proxy configuration :: security/system property reference is not valid in remote-path: {0}, proxy url: {1}",
                  new Object[]{this.remotePath, this.path}
               );
               throw new IAMSecurityException("INVALID_CONFIGURATION");
            }

            endLoc += startLoc;
            String propName = this.remotePath.substring(startLoc + 2, endLoc);
            String propValue = null;
            if (!"url.static.version".equals(propName)) {
               logger.log(
                  Level.SEVERE,
                  "Invalid proxy configuration :: Unknown property specified in remote-path:{0}, proxy url : {1}",
                  new Object[]{this.remotePath, this.path}
               );
               throw new IAMSecurityException("INVALID_CONFIGURATION");
            }

            propValue = this.getPropertyValue(propName);
            if (propValue == null || "".equals(propValue.trim())) {
               logger.log(
                  Level.SEVERE,
                  "Invalid proxy configuration :: security/system property ''{0}'' specified in remote-path ''{1}'' is not configured or not yet loaded, proxy url :{2}",
                  new Object[]{propName, this.remotePath, this.path}
               );
               throw new IAMSecurityException("INVALID_CONFIGURATION");
            }

            this.remotePath = this.remotePath.substring(0, startLoc) + propValue + this.remotePath.substring(endLoc + 1);
         }
      } else {
         throw new IAMSecurityException("path and remote-server are mandatory for proxy element");
      }
   }

   private String getPropertyValue(String propertyName) {
      String propValue = this.properties.getProperty(propertyName);
      return propValue == null ? System.getProperty(propertyName) : propValue;
   }

   public static String addParams(String url, String params) {
      if (params != null && !"".equals(params.trim())) {
         if (url == null) {
            url = "";
         }

         StringBuilder sb = new StringBuilder(url);
         if (url.indexOf(38) == -1 && url.indexOf(63) == -1) {
            sb.append('?');
         } else {
            sb.append('&');
         }

         return sb.append(params).toString();
      } else {
         return url;
      }
   }

   public boolean allowCookie() {
      return this.allowCookie;
   }

   public void setAllowCookie(boolean cookie) {
      this.allowCookie = cookie;
   }

   public boolean allowHeaders() {
      return this.allowHeaders;
   }

   public void setAllowHeaders(boolean headers) {
      this.allowHeaders = headers;
   }

   public boolean allowQuerystring() {
      return this.allowQuerystring;
   }

   public void setAllowQuerystring(boolean queryString) {
      this.allowQuerystring = queryString;
   }

   public boolean allowReqBody() {
      return this.allowReqBody;
   }

   public void setAllowBody(boolean body) {
      this.allowReqBody = body;
   }

   private void setExcludedHeaders(String excludeHeaderNames) {
      if (SecurityUtil.isValid(excludeHeaderNames)) {
         this.excludedHeaders = new ArrayList<>();
         String[] headerNameList = excludeHeaderNames.split(",");

         for (String headerName : headerNameList) {
            this.excludedHeaders.add(StringUtil.toLowerCase(headerName));
         }
      }
   }

   public List<String> getExcludedHeaders() {
      return this.excludedHeaders;
   }

   public String getRemotePath() {
      return this.remotePath;
   }

   public String getServiceParams() {
      return this.serviceParams;
   }

   @Override
   public String toString() {
      return "Path = " + this.path + " remote-path = " + this.remotePath + " remote-server = " + this.remoteServer + " service-params = " + this.serviceParams;
   }
}
