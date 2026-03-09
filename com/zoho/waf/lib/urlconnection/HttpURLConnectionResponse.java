package com.zoho.waf.lib.urlconnection;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.def.HttpResponseDefinition;
import com.zoho.waf.core.util.StreamUtil;
import com.zoho.waf.core.validator.ParsedObject;
import com.zoho.waf.util.StringUtil;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.ProtocolException;
import java.net.URL;
import java.security.Permission;
import java.security.Principal;
import java.security.cert.Certificate;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLPeerUnverifiedException;

public class HttpURLConnectionResponse implements HttpResponseDefinition {
   private static final Logger LOGGER = Logger.getLogger(HttpURLConnectionResponse.class.getName());
   private HttpURLConnection connection;
   private InputStream responseStream;
   private Integer statusCode;
   private String charset;
   private String contentType;
   private long contentLength = -1L;
   private String locationHeader;
   private Map<String, String[]> headers;

   public HttpURLConnectionResponse(HttpURLConnection connection) {
      this.connection = connection;
   }

   @Override
   public int getStatus() {
      if (this.statusCode != null) {
         return this.statusCode;
      } else {
         try {
            this.statusCode = this.getStatusCode();
         } catch (Exception var2) {
            LOGGER.log(Level.WARNING, "Unexpected exception thrown when getting response status code. Exception: {0}", var2.getMessage());
            this.statusCode = -1;
         }

         return this.statusCode;
      }
   }

   public int getStatusCode() throws IOException {
      return this.connection.getResponseCode();
   }

   @Override
   public Map<String, String[]> getHeaders() {
      if (this.headers == null) {
         this.headers = new HashMap<>();

         for (Entry<String, List<String>> valueListEntry : this.connection.getHeaderFields().entrySet()) {
            if (valueListEntry.getKey() != null) {
               this.headers.put(StringUtil.toLowerCase(valueListEntry.getKey()), valueListEntry.getValue().toArray(new String[0]));
            }
         }
      }

      return this.headers;
   }

   @Override
   public void setHeader(String name, String value) {
      this.setHeader(name, value);
   }

   public void setHeader(String name, String... values) {
      if (this.headers == null) {
         this.headers = new HashMap<>();
      }

      this.headers.put(name, values);
   }

   @Override
   public void addHeader(String name, String value) {
      String[] headerValue = this.getHeader(name);
      if (headerValue == null) {
         this.setHeader(name, value);
      } else {
         this.setHeader(name, Stream.concat(Arrays.stream(headerValue), Arrays.stream(new String[]{value})).toArray(String[]::new));
      }
   }

   public String[] getHeader(String name) {
      return this.headers != null ? this.headers.get(name) : null;
   }

   @Override
   public void setCommitted(boolean commit) {
   }

   @Override
   public boolean isCommitted() {
      return false;
   }

   @Override
   public void setBody(Object body) {
      if (body instanceof InputStream) {
         this.responseStream = (InputStream)body;
      } else if (body instanceof String) {
         try {
            this.responseStream = new ByteArrayInputStream(((String)body).getBytes(this.getCharacterEncoding()));
         } catch (UnsupportedEncodingException var3) {
            LOGGER.log(Level.SEVERE, "Set validated response body failed", (Throwable)var3);
         }
      }
   }

   public InputStream getBody() throws IOException {
      return this.isErrorStatus() ? this.getErrorResponseStream() : this.getResponseStream();
   }

   private boolean isErrorStatus() {
      return this.getStatus() >= 400;
   }

   private InputStream getResponseStream() throws IOException {
      if (this.responseStream == null) {
         this.responseStream = this.connection.getInputStream();
      }

      return this.responseStream;
   }

   private InputStream getErrorResponseStream() {
      if (this.responseStream == null) {
         this.responseStream = this.connection.getErrorStream();
      }

      return this.responseStream;
   }

   @Override
   public String getContentType() {
      if (this.contentType == null) {
         this.contentType = this.getHeaderValue("content-type");
      }

      return this.contentType;
   }

   @Override
   public String getCharacterEncoding() {
      if (this.charset == null) {
         String contentType = this.getContentType();
         if (contentType != null) {
            this.charset = StreamUtil.getCharsetFromContentType(contentType);
            if (this.charset == null) {
               this.charset = HttpURLConnectionRequest.DEFAULT_BODY_CHARSET.name();
            }
         }
      }

      return this.charset;
   }

   @Override
   public long getContentLength() {
      if (this.contentLength == -1L) {
         String contentLengthAsString = this.getHeaderValue("content-length");
         if (contentLengthAsString != null) {
            return Long.parseLong(contentLengthAsString);
         }
      }

      return -1L;
   }

   public String getLocationHeader() {
      if (this.locationHeader == null) {
         this.locationHeader = this.getHeaderValue("location");
      }

      return this.locationHeader;
   }

   private String getHeaderValue(String headerName) {
      Map<String, String[]> headers = this.getHeaders();
      if (headers != null) {
         String[] headerValue = headers.get(headerName);
         if (headerValue != null) {
            return headers.get(headerName)[0];
         }
      }

      return null;
   }

   public HttpURLConnection getConnection() {
      return (HttpURLConnection)(this.connection instanceof HttpsURLConnection
         ? new HttpURLConnectionResponse.HttpsUrlConnectionWrapper()
         : new HttpURLConnectionResponse.HttpUrlConnectionWrapper());
   }

   @Override
   public Object getValue() {
      return null;
   }

   @Override
   public void setParsedComponentValue(Component component, ParsedObject componentValue) {
   }

   @Override
   public void setValidatedComponentValue(Component component, Object value) {
      if (component instanceof HttpResponseDefinition.HTTP_RESPONSE_COMPONENT) {
         HttpResponseDefinition.HTTP_RESPONSE_COMPONENT responseComponent = (HttpResponseDefinition.HTTP_RESPONSE_COMPONENT)component;
         switch (responseComponent) {
            case STATUS:
               this.setStatus((Integer)value);
               break;
            case HEADER:
               this.headers = (Map<String, String[]>)value;
               break;
            case BODY:
               this.setBody(value);
         }
      }
   }

   @Override
   public ParsedObject getParsedComponentValue(Component component) {
      if (component instanceof HttpResponseDefinition.HTTP_RESPONSE_COMPONENT) {
         HttpResponseDefinition.HTTP_RESPONSE_COMPONENT responseComponent = (HttpResponseDefinition.HTTP_RESPONSE_COMPONENT)component;
         Object value = null;
         switch (responseComponent) {
            case STATUS:
               value = this.getStatus();
               break;
            case HEADER:
               value = this.getHeaders();
               break;
            case BODY:
               try {
                  value = this.getBody();
               } catch (IOException var5) {
               }
         }

         return new ParsedObject(value);
      } else {
         return null;
      }
   }

   @Override
   public void setContentType(String responseType) {
   }

   @Override
   public void setStatus(int status) {
   }

   @Override
   public PrintWriter getWriter() throws IOException {
      return null;
   }

   @Override
   public OutputStream getOutputStream() throws IOException {
      return null;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getBody() throws IOException {
      return this.getBody();
   }

   class HttpUrlConnectionWrapper extends HttpURLConnection {
      protected HttpUrlConnectionWrapper() {
         super(null);
      }

      @Override
      public void addRequestProperty(String key, String value) {
         HttpURLConnectionResponse.this.connection.addRequestProperty(key, value);
      }

      @Override
      public void connect() throws IOException {
         HttpURLConnectionResponse.this.connection.connect();
      }

      @Override
      public void disconnect() {
         HttpURLConnectionResponse.this.connection.disconnect();
      }

      @Override
      public boolean usingProxy() {
         return HttpURLConnectionResponse.this.connection.usingProxy();
      }

      @Override
      public boolean getAllowUserInteraction() {
         return HttpURLConnectionResponse.this.connection.getAllowUserInteraction();
      }

      @Override
      public int getConnectTimeout() {
         return HttpURLConnectionResponse.this.connection.getConnectTimeout();
      }

      @Override
      public Object getContent() throws IOException {
         return HttpURLConnectionResponse.this.connection.getContent();
      }

      @Override
      public Object getContent(Class[] classes) throws IOException {
         return HttpURLConnectionResponse.this.connection.getContent(classes);
      }

      @Override
      public String getContentEncoding() {
         return HttpURLConnectionResponse.this.connection.getContentEncoding();
      }

      @Override
      public int getContentLength() {
         return HttpURLConnectionResponse.this.connection.getContentLength();
      }

      @Override
      public long getContentLengthLong() {
         return HttpURLConnectionResponse.this.connection.getContentLengthLong();
      }

      @Override
      public String getContentType() {
         return HttpURLConnectionResponse.this.connection.getContentType();
      }

      @Override
      public long getDate() {
         return HttpURLConnectionResponse.this.connection.getDate();
      }

      @Override
      public boolean getDefaultUseCaches() {
         return HttpURLConnectionResponse.this.connection.getDefaultUseCaches();
      }

      @Override
      public boolean getDoInput() {
         return HttpURLConnectionResponse.this.connection.getDoInput();
      }

      @Override
      public boolean getDoOutput() {
         return HttpURLConnectionResponse.this.connection.getDoOutput();
      }

      @Override
      public InputStream getErrorStream() {
         return HttpURLConnectionResponse.this.getErrorResponseStream();
      }

      @Override
      public long getExpiration() {
         return HttpURLConnectionResponse.this.connection.getExpiration();
      }

      @Override
      public String getHeaderField(int n) {
         return HttpURLConnectionResponse.this.connection.getHeaderField(n);
      }

      @Override
      public String getHeaderField(String name) {
         return HttpURLConnectionResponse.this.connection.getHeaderField(name);
      }

      @Override
      public long getHeaderFieldDate(String name, long defaultValue) {
         return HttpURLConnectionResponse.this.connection.getHeaderFieldDate(name, defaultValue);
      }

      @Override
      public int getHeaderFieldInt(String name, int defaultValue) {
         return HttpURLConnectionResponse.this.connection.getHeaderFieldInt(name, defaultValue);
      }

      @Override
      public String getHeaderFieldKey(int n) {
         return HttpURLConnectionResponse.this.connection.getHeaderFieldKey(n);
      }

      @Override
      public long getHeaderFieldLong(String name, long defaultValue) {
         return HttpURLConnectionResponse.this.connection.getHeaderFieldLong(name, defaultValue);
      }

      @Override
      public Map<String, List<String>> getHeaderFields() {
         return HttpURLConnectionResponse.this.connection.getHeaderFields();
      }

      @Override
      public long getIfModifiedSince() {
         return HttpURLConnectionResponse.this.connection.getIfModifiedSince();
      }

      @Override
      public InputStream getInputStream() throws IOException {
         return HttpURLConnectionResponse.this.getResponseStream();
      }

      @Override
      public boolean getInstanceFollowRedirects() {
         return HttpURLConnectionResponse.this.connection.getInstanceFollowRedirects();
      }

      @Override
      public OutputStream getOutputStream() throws IOException {
         return HttpURLConnectionResponse.this.connection.getOutputStream();
      }

      @Override
      public long getLastModified() {
         return HttpURLConnectionResponse.this.connection.getLastModified();
      }

      @Override
      public Permission getPermission() throws IOException {
         return HttpURLConnectionResponse.this.connection.getPermission();
      }

      @Override
      public int getReadTimeout() {
         return HttpURLConnectionResponse.this.connection.getReadTimeout();
      }

      @Override
      public String getRequestMethod() {
         return HttpURLConnectionResponse.this.connection.getRequestMethod();
      }

      @Override
      public Map<String, List<String>> getRequestProperties() {
         return HttpURLConnectionResponse.this.connection.getRequestProperties();
      }

      @Override
      public String getRequestProperty(String key) {
         return HttpURLConnectionResponse.this.connection.getRequestProperty(key);
      }

      @Override
      public int getResponseCode() throws IOException {
         return HttpURLConnectionResponse.this.connection.getResponseCode();
      }

      @Override
      public String getResponseMessage() throws IOException {
         return HttpURLConnectionResponse.this.connection.getResponseMessage();
      }

      @Override
      public URL getURL() {
         return HttpURLConnectionResponse.this.connection.getURL();
      }

      @Override
      public boolean getUseCaches() {
         return HttpURLConnectionResponse.this.connection.getUseCaches();
      }

      @Override
      public void setAllowUserInteraction(boolean allowuserinteraction) {
         HttpURLConnectionResponse.this.connection.setAllowUserInteraction(allowuserinteraction);
      }

      @Override
      public void setChunkedStreamingMode(int chunklen) {
         HttpURLConnectionResponse.this.connection.setChunkedStreamingMode(chunklen);
      }

      @Override
      public void setConnectTimeout(int timeout) {
         HttpURLConnectionResponse.this.connection.setConnectTimeout(timeout);
      }

      @Override
      public void setDefaultUseCaches(boolean defaultusecaches) {
         HttpURLConnectionResponse.this.connection.setDefaultUseCaches(defaultusecaches);
      }

      @Override
      public void setDoInput(boolean doinput) {
         HttpURLConnectionResponse.this.connection.setDoInput(doinput);
      }

      @Override
      public void setDoOutput(boolean dooutput) {
         HttpURLConnectionResponse.this.connection.setDoOutput(dooutput);
      }

      @Override
      public void setFixedLengthStreamingMode(int contentLength) {
         HttpURLConnectionResponse.this.connection.setFixedLengthStreamingMode(contentLength);
      }

      @Override
      public void setFixedLengthStreamingMode(long contentLength) {
         HttpURLConnectionResponse.this.connection.setFixedLengthStreamingMode(contentLength);
      }

      @Override
      public void setIfModifiedSince(long ifmodifiedsince) {
         HttpURLConnectionResponse.this.connection.setIfModifiedSince(ifmodifiedsince);
      }

      @Override
      public void setInstanceFollowRedirects(boolean followRedirects) {
         HttpURLConnectionResponse.this.connection.setInstanceFollowRedirects(followRedirects);
      }

      @Override
      public void setReadTimeout(int timeout) {
         HttpURLConnectionResponse.this.connection.setReadTimeout(timeout);
      }

      @Override
      public void setRequestMethod(String method) throws ProtocolException {
         HttpURLConnectionResponse.this.connection.setRequestMethod(method);
      }

      @Override
      public void setRequestProperty(String key, String value) {
         HttpURLConnectionResponse.this.connection.setRequestProperty(key, value);
      }

      @Override
      public void setUseCaches(boolean usecaches) {
         HttpURLConnectionResponse.this.connection.setUseCaches(usecaches);
      }
   }

   class HttpsUrlConnectionWrapper extends HttpsURLConnection {
      HttpsURLConnection httpsConnection = (HttpsURLConnection)HttpURLConnectionResponse.this.connection;

      protected HttpsUrlConnectionWrapper() {
         super(null);
      }

      @Override
      public void addRequestProperty(String key, String value) {
         HttpURLConnectionResponse.this.connection.addRequestProperty(key, value);
      }

      @Override
      public void connect() throws IOException {
         HttpURLConnectionResponse.this.connection.connect();
      }

      @Override
      public void disconnect() {
         HttpURLConnectionResponse.this.connection.disconnect();
      }

      @Override
      public boolean usingProxy() {
         return HttpURLConnectionResponse.this.connection.usingProxy();
      }

      @Override
      public boolean getAllowUserInteraction() {
         return HttpURLConnectionResponse.this.connection.getAllowUserInteraction();
      }

      @Override
      public int getConnectTimeout() {
         return HttpURLConnectionResponse.this.connection.getConnectTimeout();
      }

      @Override
      public Object getContent() throws IOException {
         return HttpURLConnectionResponse.this.connection.getContent();
      }

      @Override
      public Object getContent(Class[] classes) throws IOException {
         return HttpURLConnectionResponse.this.connection.getContent(classes);
      }

      @Override
      public String getContentEncoding() {
         return HttpURLConnectionResponse.this.connection.getContentEncoding();
      }

      @Override
      public int getContentLength() {
         return HttpURLConnectionResponse.this.connection.getContentLength();
      }

      @Override
      public long getContentLengthLong() {
         return HttpURLConnectionResponse.this.connection.getContentLengthLong();
      }

      @Override
      public String getContentType() {
         return HttpURLConnectionResponse.this.connection.getContentType();
      }

      @Override
      public long getDate() {
         return HttpURLConnectionResponse.this.connection.getDate();
      }

      @Override
      public boolean getDefaultUseCaches() {
         return HttpURLConnectionResponse.this.connection.getDefaultUseCaches();
      }

      @Override
      public boolean getDoInput() {
         return HttpURLConnectionResponse.this.connection.getDoInput();
      }

      @Override
      public boolean getDoOutput() {
         return HttpURLConnectionResponse.this.connection.getDoOutput();
      }

      @Override
      public InputStream getErrorStream() {
         return HttpURLConnectionResponse.this.getErrorResponseStream();
      }

      @Override
      public long getExpiration() {
         return HttpURLConnectionResponse.this.connection.getExpiration();
      }

      @Override
      public String getHeaderField(int n) {
         return HttpURLConnectionResponse.this.connection.getHeaderField(n);
      }

      @Override
      public String getHeaderField(String name) {
         return HttpURLConnectionResponse.this.connection.getHeaderField(name);
      }

      @Override
      public long getHeaderFieldDate(String name, long defaultValue) {
         return HttpURLConnectionResponse.this.connection.getHeaderFieldDate(name, defaultValue);
      }

      @Override
      public int getHeaderFieldInt(String name, int defaultValue) {
         return HttpURLConnectionResponse.this.connection.getHeaderFieldInt(name, defaultValue);
      }

      @Override
      public String getHeaderFieldKey(int n) {
         return HttpURLConnectionResponse.this.connection.getHeaderFieldKey(n);
      }

      @Override
      public long getHeaderFieldLong(String name, long defaultValue) {
         return HttpURLConnectionResponse.this.connection.getHeaderFieldLong(name, defaultValue);
      }

      @Override
      public Map<String, List<String>> getHeaderFields() {
         return HttpURLConnectionResponse.this.connection.getHeaderFields();
      }

      @Override
      public long getIfModifiedSince() {
         return HttpURLConnectionResponse.this.connection.getIfModifiedSince();
      }

      @Override
      public InputStream getInputStream() throws IOException {
         return HttpURLConnectionResponse.this.getResponseStream();
      }

      @Override
      public boolean getInstanceFollowRedirects() {
         return HttpURLConnectionResponse.this.connection.getInstanceFollowRedirects();
      }

      @Override
      public OutputStream getOutputStream() throws IOException {
         return HttpURLConnectionResponse.this.connection.getOutputStream();
      }

      @Override
      public long getLastModified() {
         return HttpURLConnectionResponse.this.connection.getLastModified();
      }

      @Override
      public Permission getPermission() throws IOException {
         return HttpURLConnectionResponse.this.connection.getPermission();
      }

      @Override
      public int getReadTimeout() {
         return HttpURLConnectionResponse.this.connection.getReadTimeout();
      }

      @Override
      public String getRequestMethod() {
         return HttpURLConnectionResponse.this.connection.getRequestMethod();
      }

      @Override
      public Map<String, List<String>> getRequestProperties() {
         return HttpURLConnectionResponse.this.connection.getRequestProperties();
      }

      @Override
      public String getRequestProperty(String key) {
         return HttpURLConnectionResponse.this.connection.getRequestProperty(key);
      }

      @Override
      public int getResponseCode() throws IOException {
         return HttpURLConnectionResponse.this.connection.getResponseCode();
      }

      @Override
      public String getResponseMessage() throws IOException {
         return HttpURLConnectionResponse.this.connection.getResponseMessage();
      }

      @Override
      public URL getURL() {
         return HttpURLConnectionResponse.this.connection.getURL();
      }

      @Override
      public boolean getUseCaches() {
         return HttpURLConnectionResponse.this.connection.getUseCaches();
      }

      @Override
      public void setAllowUserInteraction(boolean allowuserinteraction) {
         HttpURLConnectionResponse.this.connection.setAllowUserInteraction(allowuserinteraction);
      }

      @Override
      public void setChunkedStreamingMode(int chunklen) {
         HttpURLConnectionResponse.this.connection.setChunkedStreamingMode(chunklen);
      }

      @Override
      public void setConnectTimeout(int timeout) {
         HttpURLConnectionResponse.this.connection.setConnectTimeout(timeout);
      }

      @Override
      public void setDefaultUseCaches(boolean defaultusecaches) {
         HttpURLConnectionResponse.this.connection.setDefaultUseCaches(defaultusecaches);
      }

      @Override
      public void setDoInput(boolean doinput) {
         HttpURLConnectionResponse.this.connection.setDoInput(doinput);
      }

      @Override
      public void setDoOutput(boolean dooutput) {
         HttpURLConnectionResponse.this.connection.setDoOutput(dooutput);
      }

      @Override
      public void setFixedLengthStreamingMode(int contentLength) {
         HttpURLConnectionResponse.this.connection.setFixedLengthStreamingMode(contentLength);
      }

      @Override
      public void setFixedLengthStreamingMode(long contentLength) {
         HttpURLConnectionResponse.this.connection.setFixedLengthStreamingMode(contentLength);
      }

      @Override
      public void setIfModifiedSince(long ifmodifiedsince) {
         HttpURLConnectionResponse.this.connection.setIfModifiedSince(ifmodifiedsince);
      }

      @Override
      public void setInstanceFollowRedirects(boolean followRedirects) {
         HttpURLConnectionResponse.this.connection.setInstanceFollowRedirects(followRedirects);
      }

      @Override
      public void setReadTimeout(int timeout) {
         HttpURLConnectionResponse.this.connection.setReadTimeout(timeout);
      }

      @Override
      public void setRequestMethod(String method) throws ProtocolException {
         HttpURLConnectionResponse.this.connection.setRequestMethod(method);
      }

      @Override
      public void setRequestProperty(String key, String value) {
         HttpURLConnectionResponse.this.connection.setRequestProperty(key, value);
      }

      @Override
      public void setUseCaches(boolean usecaches) {
         HttpURLConnectionResponse.this.connection.setUseCaches(usecaches);
      }

      @Override
      public String getCipherSuite() {
         return this.httpsConnection.getCipherSuite();
      }

      @Override
      public Certificate[] getLocalCertificates() {
         return this.httpsConnection.getLocalCertificates();
      }

      @Override
      public Certificate[] getServerCertificates() throws SSLPeerUnverifiedException {
         return this.httpsConnection.getServerCertificates();
      }

      @Override
      public Principal getPeerPrincipal() throws SSLPeerUnverifiedException {
         return this.httpsConnection.getPeerPrincipal();
      }

      @Override
      public Principal getLocalPrincipal() {
         return this.httpsConnection.getLocalPrincipal();
      }
   }
}
