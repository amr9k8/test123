package com.adventnet.iam.security;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.Charset;
import java.security.Principal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.AsyncContext;
import javax.servlet.DispatcherType;
import javax.servlet.RequestDispatcher;
import javax.servlet.ServletContext;
import javax.servlet.ServletException;
import javax.servlet.ServletInputStream;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import javax.servlet.http.HttpUpgradeHandler;
import javax.servlet.http.Part;

public class APIRequestWrapper implements HttpServletRequest {
   private static final Logger LOGGER = Logger.getLogger(APIRequestWrapper.class.getName());
   private String url = null;
   private String requestMethod = "GET";
   private Map<String, String[]> parameterMap = null;
   private String remoteAddr = null;
   private String contextPath = "";
   private Map<String, Object> attributesMap = null;
   private Cookie[] cookies = null;
   private Map<String, List<String>> headerMap = null;
   private String charEncoding = null;
   private String contentType = null;
   private long contentLength = -1L;
   private InputStream inputstream;

   public APIRequestWrapper(String url, String contextPath, Map<String, String[]> parameterMap) {
      this.url = url;
      this.parameterMap = parameterMap;
      this.setAttribute("ZSEC_API_CONTEXT_PATH", contextPath);
   }

   public APIRequestWrapper(String url, String contextPath, Map<String, String[]> parameterMap, String remoteAddr) {
      this(url, contextPath, parameterMap);
      this.setRemoteAddr(remoteAddr);
   }

   public String getRequestURI() {
      return this.url;
   }

   public String getParameter(String param) {
      if (this.parameterMap != null) {
         String[] values = this.parameterMap.get(param);
         if (values != null) {
            return values[0];
         }
      }

      return null;
   }

   public Map<String, String[]> getParameterMap() {
      return this.parameterMap;
   }

   public Enumeration<String> getParameterNames() {
      if (this.parameterMap != null) {
         Set<String> paramNames = this.parameterMap.keySet();
         ArrayList<String> list = new ArrayList<>();
         list.addAll(paramNames);
         return Collections.enumeration(list);
      } else {
         return null;
      }
   }

   public String[] getParameterValues(String param) {
      return this.parameterMap != null ? this.parameterMap.get(param) : null;
   }

   public String getMethod() {
      return this.requestMethod;
   }

   public void setRemoteAddr(String addr) {
      if (SecurityUtil.isValid(addr) && IPUtil.isValidIP(addr)) {
         this.remoteAddr = addr;
      } else {
         throw new IAMSecurityException("Invalid IP Address");
      }
   }

   public String getRemoteAddr() {
      if (this.remoteAddr == null) {
         try {
            this.remoteAddr = InetAddress.getAllByName("localhost")[0].getHostAddress();
         } catch (UnknownHostException var2) {
            var2.printStackTrace();
         }
      }

      return this.remoteAddr;
   }

   public void setCookie(Cookie[] cookies) {
      this.cookies = cookies;
   }

   public void setHeader(String headerName, String headerValue) {
      if (this.headerMap == null) {
         this.headerMap = new HashMap<>();
      }

      if (this.headerMap.containsKey(headerName)) {
         this.headerMap.get(headerName).add(headerValue);
      } else {
         List<String> headers = new ArrayList<>();
         headers.add(headerValue);
         this.headerMap.put(headerName, headers);
      }
   }

   public String getContextPath() {
      return this.contextPath;
   }

   public Object getAttribute(String name) {
      return this.attributesMap != null ? this.attributesMap.get(name) : null;
   }

   public Enumeration<String> getAttributeNames() {
      if (this.attributesMap != null) {
         Set<String> attributeNames = this.attributesMap.keySet();
         ArrayList<String> list = new ArrayList<>();
         list.addAll(attributeNames);
         return Collections.enumeration(list);
      } else {
         return null;
      }
   }

   public void removeAttribute(String name) {
      if (this.attributesMap != null) {
         this.attributesMap.remove(name);
      }
   }

   public void setAttribute(String name, Object value) {
      if (this.attributesMap == null) {
         this.attributesMap = new HashMap<>();
      }

      this.attributesMap.put(name, value);
   }

   public String getCharacterEncoding() {
      if (this.charEncoding == null) {
         this.charEncoding = getCharsetFromContentType(this.getContentType());
      }

      return this.charEncoding;
   }

   public int getContentLength() {
      long length = this.getContentLengthLong();
      return length < 2147483647L ? (int)length : -1;
   }

   public String getContentType() {
      if (this.contentType == null) {
         this.contentType = this.getHeader("Content-Type");
      }

      return this.contentType;
   }

   public void setContentType(String type) {
      this.contentType = type;
   }

   public ServletInputStream getInputStream() throws IOException {
      return this.hasInputStream() ? new CachedServletInputStream(this.inputstream) : null;
   }

   public String getLocalAddr() {
      return null;
   }

   public String getLocalName() {
      return null;
   }

   public int getLocalPort() {
      return 0;
   }

   public Locale getLocale() {
      return null;
   }

   public Enumeration<Locale> getLocales() {
      return null;
   }

   public String getProtocol() {
      return null;
   }

   public BufferedReader getReader() throws IOException {
      return null;
   }

   public String getRealPath(String arg0) {
      return null;
   }

   public String getRemoteHost() {
      return null;
   }

   public int getRemotePort() {
      return 0;
   }

   public RequestDispatcher getRequestDispatcher(String arg0) {
      return null;
   }

   public String getScheme() {
      return null;
   }

   public String getServerName() {
      return null;
   }

   public int getServerPort() {
      return 0;
   }

   public boolean isSecure() {
      return false;
   }

   public void setCharacterEncoding(String enc) throws UnsupportedEncodingException {
      if (enc != null) {
         try {
            this.charEncoding = Charset.forName(enc).name();
         } catch (Exception var3) {
            LOGGER.log(Level.WARNING, "IAMSecurityException ErrorCode: {0} Error Message: {1}", new Object[]{"INVALID_CHARACTER_ENCODING", var3.getMessage()});
            throw new IAMSecurityException("INVALID_CHARACTER_ENCODING");
         }
      }
   }

   public String getAuthType() {
      return null;
   }

   public Cookie[] getCookies() {
      return this.cookies;
   }

   public long getDateHeader(String arg0) {
      return 0L;
   }

   public String getHeader(String headerName) {
      return this.headerMap != null && this.headerMap.containsKey(headerName) ? this.headerMap.get(headerName).get(0) : null;
   }

   private String getUniqueHeaderValue(String headerName) {
      if (this.headerMap != null) {
         List<String> headerValues = this.headerMap.get(headerName);
         if (headerValues != null) {
            if (headerValues.size() == 1) {
               return headerValues.get(0);
            }

            if (headerValues.size() > 1) {
               return null;
            }
         }
      }

      return null;
   }

   public Enumeration<String> getHeaderNames() {
      if (this.headerMap != null) {
         Set<String> paramNames = this.headerMap.keySet();
         ArrayList<String> list = new ArrayList<>();
         list.addAll(paramNames);
         return Collections.enumeration(list);
      } else {
         return null;
      }
   }

   public Enumeration<String> getHeaders(String headerName) {
      if (this.headerMap != null && this.headerMap.containsKey(headerName)) {
         List<String> headerValues = this.headerMap.get(headerName);
         return Collections.enumeration(headerValues);
      } else {
         return null;
      }
   }

   public int getIntHeader(String arg0) {
      return 0;
   }

   public String getPathInfo() {
      return null;
   }

   public String getPathTranslated() {
      return null;
   }

   public String getQueryString() {
      return null;
   }

   public String getRemoteUser() {
      return null;
   }

   public StringBuffer getRequestURL() {
      return null;
   }

   public String getRequestedSessionId() {
      return null;
   }

   public String getServletPath() {
      return this.url;
   }

   public HttpSession getSession() {
      return null;
   }

   public HttpSession getSession(boolean arg0) {
      return null;
   }

   public Principal getUserPrincipal() {
      return null;
   }

   public boolean isRequestedSessionIdFromCookie() {
      return false;
   }

   public boolean isRequestedSessionIdFromURL() {
      return false;
   }

   public boolean isRequestedSessionIdFromUrl() {
      return false;
   }

   public boolean isRequestedSessionIdValid() {
      return false;
   }

   public boolean isUserInRole(String arg0) {
      return false;
   }

   public void setMethod(String method) {
      if (SecurityUtil.isValid(method)) {
         this.requestMethod = method;
      }
   }

   public AsyncContext getAsyncContext() {
      return null;
   }

   public DispatcherType getDispatcherType() {
      return null;
   }

   public ServletContext getServletContext() {
      return null;
   }

   public boolean isAsyncStarted() {
      return false;
   }

   public boolean isAsyncSupported() {
      return false;
   }

   public AsyncContext startAsync() {
      return null;
   }

   public AsyncContext startAsync(ServletRequest arg0, ServletResponse arg1) {
      return null;
   }

   public boolean authenticate(HttpServletResponse arg0) throws IOException, ServletException {
      return false;
   }

   public Part getPart(String arg0) throws IOException, IllegalStateException, ServletException {
      return null;
   }

   public Collection<Part> getParts() throws IOException, IllegalStateException, ServletException {
      return null;
   }

   public void login(String arg0, String arg1) throws ServletException {
   }

   public void logout() throws ServletException {
   }

   public <T extends HttpUpgradeHandler> T upgrade(Class<T> httpUpgradeHandlerClass) throws IOException, ServletException {
      return null;
   }

   public String changeSessionId() {
      return null;
   }

   public long getContentLengthLong() {
      if (this.contentLength > -1L) {
         return this.contentLength;
      } else {
         String clH = this.getUniqueHeaderValue("Content-Length");

         try {
            this.contentLength = SecurityUtil.isValid(clH) ? Long.parseLong(clH) : -1L;
         } catch (NumberFormatException var3) {
            LOGGER.log(Level.WARNING, String.format("NumberFormateException occured for content-length header \"%s\"", clH), (Throwable)var3);
         }

         return this.contentLength;
      }
   }

   private static String getCharsetFromContentType(String contentType) {
      if (contentType == null) {
         return null;
      } else {
         int start = contentType.indexOf("charset=");
         if (start < 0) {
            return null;
         } else {
            String encoding = contentType.substring(start + 8);
            int end = encoding.indexOf(59);
            if (end >= 0) {
               encoding = encoding.substring(0, end);
            }

            encoding = encoding.trim();
            if (encoding.length() > 2 && encoding.startsWith("\"") && encoding.endsWith("\"")) {
               encoding = encoding.substring(1, encoding.length() - 1);
            }

            return encoding.trim();
         }
      }
   }

   public void setInputStream(byte[] streamAsBytes) {
      this.setInputStream(new ByteArrayInputStream(streamAsBytes));
   }

   public void setInputStream(InputStream inputstream) {
      this.inputstream = inputstream;
   }

   boolean hasInputStream() {
      return this.inputstream != null;
   }
}
