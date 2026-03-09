package com.zoho.waf.plugin.servlet;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.api.WAFAppAPI;
import com.zoho.waf.api.auth.AuthenticateAPI;
import com.zoho.waf.api.auth.SessionToken;
import com.zoho.waf.api.auth.Token;
import com.zoho.waf.api.auth.UserPrincipal;
import com.zoho.waf.api.auth.WAFPrincipal;
import com.zoho.waf.api.http.WAFAppHttpAPI;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.UploadedFileItem;
import com.zoho.waf.core.type.def.FormDataDefinition;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.type.def.HttpResponseDefinition;
import com.zoho.waf.core.type.def.StringDefinition;
import com.zoho.waf.core.util.CoreFileUtil;
import com.zoho.waf.core.util.StreamUtil;
import com.zoho.waf.core.validator.ParsedObject;
import com.zoho.waf.util.HttpMethod;
import com.zoho.waf.util.HttpRequestUtil;
import com.zoho.waf.util.MapUtil;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.error.GeneralErrorCode;
import com.zoho.waf.util.error.GeneralException;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.security.Principal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.DispatcherType;
import javax.servlet.ServletException;
import javax.servlet.ServletInputStream;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletRequestWrapper;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;
import org.apache.commons.io.output.DeferredFileOutputStream;

public class WAFRequestWrapper extends HttpServletRequestWrapper implements HttpAPIDefinition, AuthenticateAPI {
   private static final Logger LOGGER = Logger.getLogger(WAFRequestWrapper.class.getName());
   private Map<Component, ParsedObject> parsedComponents;
   private Map<Component, Object> validatedComponents;
   private String uri;
   private String method;
   private Map<String, String[]> parsedParameterMap = null;
   private Map<String, String[]> parsedQueryParameterMap = null;
   private Map<String, String[]> parsedBodyParameterMap = null;
   private Map<String, List<UploadedFileItem>> parsedUploadedFiles = null;
   private Map<String, List<FormDataDefinition>> parsedPartMap = null;
   private Object body;
   private WAFResponseWrapper response;
   private transient DeferredFileOutputStream dfos;
   private byte[] cachedContent = null;
   private boolean tomcatParsing = false;
   private int inMemoryThreshold = 1048576;
   private final String characterEncoding;
   private final Charset charset;
   private Principal principal;
   private WAFAppHttpAPI associatedHttpAPI;
   private Token authenticatedToken;
   private Boolean isMultipartRequest = null;
   private boolean isBodyParsed = false;
   private boolean isHIPVerified;
   private Map<String, String[]> validatedParameterMap = null;
   private Map<String, String[]> validatedQueryParameterMap = null;
   private String validatedQueryString;
   protected Map<String, String[]> validatedBodyParameterMap = null;
   private Map<String, String[]> validatedHeaderMap;
   private Map<String, String> validatedCookie;
   private Map<String, List<UploadedFileItem>> validatedUploadedFiles = null;

   public WAFRequestWrapper(HttpServletRequest request) {
      super(request);
      this.characterEncoding = request.getCharacterEncoding();
      if (this.characterEncoding != null && Charset.isSupported(this.characterEncoding)) {
         this.charset = Charset.forName(this.characterEncoding);
      } else {
         LOGGER.log(Level.WARNING, "Invalid request character encoding {0}", this.characterEncoding);
         this.charset = null;
      }
   }

   public WAFRequestWrapper(HttpServletRequest request, HttpServletResponse response) {
      this(request);
      this.response = new WAFResponseWrapper(this, response);
      this.setParsedComponentValue(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.RESPONSE, new ParsedObject(response));
   }

   @Override
   public void setParsedComponentValue(Component component, ParsedObject componentValue) {
      if (this.parsedComponents == null) {
         this.parsedComponents = new HashMap<>();
      }

      this.parsedComponents.put(component, componentValue);
   }

   @Override
   public ParsedObject getParsedComponentValue(Component component) {
      if (component instanceof HttpRequestDefinition.HTTP_REQUEST_COMPONENT) {
         HttpRequestDefinition.HTTP_REQUEST_COMPONENT httpComponent = (HttpRequestDefinition.HTTP_REQUEST_COMPONENT)component;
         if (this.parsedComponents == null) {
            this.parsedComponents = new HashMap<>();
         }

         ParsedObject parsedComponentValue = this.parsedComponents.get(httpComponent);
         if (parsedComponentValue == null) {
            parsedComponentValue = this.getParsedComponentValue(httpComponent);
            this.parsedComponents.put(httpComponent, parsedComponentValue);
         }

         return parsedComponentValue;
      } else {
         return null;
      }
   }

   protected ParsedObject getParsedComponentValue(HttpRequestDefinition.HTTP_REQUEST_COMPONENT httpComponent) {
      return HttpRequestUtil.getParsedComponentValue(httpComponent, this);
   }

   @Override
   public void setValidatedComponentValue(Component component, Object value) {
      if (component instanceof HttpRequestDefinition.HTTP_REQUEST_COMPONENT) {
         HttpRequestDefinition.HTTP_REQUEST_COMPONENT httpComponent = (HttpRequestDefinition.HTTP_REQUEST_COMPONENT)component;
         switch (httpComponent) {
            case URI:
               this.uri = value instanceof StringDefinition ? (String)((StringDefinition)value).getValue() : (String)value;
               break;
            case METHOD:
               this.method = value instanceof StringDefinition ? (String)((StringDefinition)value).getValue() : (String)value;
               break;
            case PARAM:
               this.setValidatedParameterMap(value);
               break;
            case QUERY_PARAM:
               this.setValidatedQueryParameters(value);
               break;
            case HEADER:
               this.setValidatedHeaders(value);
               break;
            case BODY_PARAM:
               this.setValidatedBodyParameters(value);
               break;
            case BODY:
               this.setValidatedRequestBody(value);
               break;
            case COOKIE:
               this.setValidatedCookie(value);
               break;
            case RESPONSE:
               this.response = (WAFResponseWrapper)value;
         }

         if (this.validatedComponents == null) {
            this.validatedComponents = new HashMap<>();
         }

         this.validatedComponents.put(httpComponent, value);
      }
   }

   @Override
   public Object getValidatedComponentValue(Component component) {
      return HttpRequestUtil.getValidatedComponentValue(component, this);
   }

   @Override
   public String getFragment() {
      return null;
   }

   @Override
   public String getURI() {
      return this.uri != null ? this.uri : super.getRequestURI();
   }

   @Override
   public String getPath() {
      return HttpRequestUtil.getPath(this.getServletPath(), this.getPathInfo());
   }

   @Override
   public void setMethod(String method) {
      this.method = method;
   }

   @Override
   public String getMethod() {
      return this.method != null ? this.method : super.getMethod();
   }

   @Override
   public Map<String, String[]> getParsedParameterMap() {
      if (DispatcherType.REQUEST.equals(this.getDispatcherType()) && this.parsedParameterMap != null && this.parsedParameterMap.size() > 0) {
         return this.parsedParameterMap;
      } else {
         this.parsedParameterMap = HttpRequestUtil.removeEmptyParameterValues(super.getParameterMap());
         return this.parsedParameterMap;
      }
   }

   private void addParsedParam(String name, String value) {
      if (this.parsedParameterMap == null) {
         this.parsedParameterMap = new HashMap<>();
      }

      MapUtil.addToMap(this.parsedParameterMap, name, value);
   }

   @Override
   public void addValidatedParam(String paramName, String paramValue) {
      if (this.validatedParameterMap == null) {
         this.validatedParameterMap = new HashMap<>();
      }

      MapUtil.addToMap(this.validatedParameterMap, paramName, paramValue);
      if (this.getParsedQueryParameterMap().containsKey(paramName)) {
         if (this.validatedQueryParameterMap == null) {
            this.validatedQueryParameterMap = new HashMap<>();
         }

         MapUtil.addToMap(this.validatedQueryParameterMap, paramName, paramValue);
      }

      if (this.getParsedBodyParameterMap().containsKey(paramName)) {
         if (this.validatedBodyParameterMap == null) {
            this.validatedBodyParameterMap = new HashMap<>();
         }

         MapUtil.addToMap(this.validatedBodyParameterMap, paramName, paramValue);
      }
   }

   @Override
   public Map<String, String[]> getParameterMap() {
      return this.validatedParameterMap != null ? this.validatedParameterMap : Collections.emptyMap();
   }

   public void setValidatedParameterMap(Object value) {
      this.validatedParameterMap = WAFCommonUtil.toMap(value);
   }

   @Override
   public String[] getParameterValues(String paramName) {
      return this.validatedParameterMap != null ? this.validatedParameterMap.get(paramName) : null;
   }

   @Override
   public String getParameter(String paramName) {
      String[] values = this.getParameterValues(paramName);
      return values != null ? values[0] : null;
   }

   public Enumeration<String> getParameterNames() {
      return this.getParameterMap() != null ? Collections.enumeration(this.getParameterMap().keySet()) : Collections.emptyEnumeration();
   }

   @Override
   public Map<String, String[]> getParsedQueryParameterMap() {
      if (this.parsedQueryParameterMap == null) {
         this.parsedQueryParameterMap = HttpRequestUtil.getQueryParameterMap(this.characterEncoding, super.getQueryString());
      }

      return this.parsedQueryParameterMap;
   }

   public void setValidatedQueryParameters(Object value) {
      this.validatedQueryParameterMap = WAFCommonUtil.toMap(value);
      if (this.validatedParameterMap == null) {
         this.validatedParameterMap = this.validatedQueryParameterMap;
      } else {
         this.validatedParameterMap.putAll(this.validatedQueryParameterMap);
      }
   }

   @Override
   public void addValidatedQueryParam(String paramName, String paramValue) {
      if (this.validatedQueryParameterMap == null) {
         this.validatedQueryParameterMap = new HashMap<>();
      }

      MapUtil.addToMap(this.validatedQueryParameterMap, paramName, paramValue);
      if (this.validatedParameterMap == null) {
         this.validatedParameterMap = new HashMap<>();
      }

      MapUtil.addToMap(this.validatedParameterMap, paramName, paramValue);
   }

   @Override
   public Map<String, String[]> getQueryParameterMap() {
      return (Map<String, String[]>)(this.validatedQueryParameterMap != null ? this.validatedQueryParameterMap : new HashMap<>());
   }

   @Override
   public String getQueryParameter(String paramName) {
      String[] values = this.getQueryParameterValues(paramName);
      return values != null ? values[0] : null;
   }

   @Override
   public String[] getQueryParameterValues(String paramName) {
      return this.validatedQueryParameterMap != null ? this.validatedQueryParameterMap.get(paramName) : null;
   }

   @Override
   public String getParsedQueryString() {
      return super.getQueryString();
   }

   @Override
   public String getQueryString() {
      if (this.validatedQueryString == null) {
         this.validatedQueryString = HttpRequestUtil.constructQueryString(this.getQueryParameterMap(), this.characterEncoding);
      }

      return this.validatedQueryString;
   }

   @Override
   public Map<String, String[]> getParsedBodyParameterMap() {
      if (this.parsedBodyParameterMap == null) {
         this.parsedBodyParameterMap = HttpRequestUtil.extractBodyParameters(this.getParsedQueryParameterMap(), this.getParsedParameterMap());
      }

      return this.parsedBodyParameterMap;
   }

   @Override
   public void addParsedBodyParam(String name, String value) {
      if (this.parsedBodyParameterMap == null) {
         this.parsedBodyParameterMap = new HashMap<>();
      }

      MapUtil.addToMap(this.parsedBodyParameterMap, name, value);
      this.addParsedParam(name, value);
   }

   public void setValidatedBodyParameters(Object value) {
      this.validatedBodyParameterMap = WAFCommonUtil.toMap(value);
      if (this.validatedParameterMap == null) {
         this.validatedParameterMap = this.validatedBodyParameterMap;
      } else {
         this.validatedParameterMap.putAll(this.validatedBodyParameterMap);
      }
   }

   @Override
   public void addValidatedBodyParam(String paramName, String paramValue) {
      if (this.validatedBodyParameterMap == null) {
         this.validatedBodyParameterMap = new HashMap<>();
      }

      MapUtil.addToMap(this.validatedBodyParameterMap, paramName, paramValue);
      if (this.validatedParameterMap == null) {
         this.validatedParameterMap = new HashMap<>();
      }

      MapUtil.addToMap(this.validatedParameterMap, paramName, paramValue);
   }

   @Override
   public Map<String, String[]> getBodyParameterMap() {
      return (Map<String, String[]>)(this.validatedBodyParameterMap != null ? this.validatedBodyParameterMap : new HashMap<>());
   }

   @Override
   public String getBodyParameter(String paramName) {
      String[] values = this.getBodyParameterValues(paramName);
      return values != null ? values[0] : null;
   }

   @Override
   public Map<String, String[]> getPathParameterMap() {
      Map<String, String[]> pathParameterMap = new HashMap<>();
      if (this.associatedHttpAPI.isPathPattern()) {
         String urlTemplate = this.associatedHttpAPI.getPath();
         List<String> nameList = StringUtil.splitToList("/", urlTemplate);
         List<String> valueList = StringUtil.splitToList("/", this.getPath());
         if (nameList.size() != valueList.size()) {
            return pathParameterMap;
         }

         int index = 0;

         for (String key : nameList) {
            if (key.contains("${")) {
               key = key.substring(2, key.length() - 1);
               String[] value = new String[]{valueList.get(index)};
               pathParameterMap.put(key, value);
            }

            index++;
         }
      }

      return pathParameterMap;
   }

   @Override
   public String[] getBodyParameterValues(String paramName) {
      return this.validatedBodyParameterMap != null ? this.validatedBodyParameterMap.get(paramName) : null;
   }

   @Override
   public Map<String, String[]> getParsedHeaderMap() {
      Enumeration<String> e = super.getHeaderNames();
      if (e == null) {
         return Collections.emptyMap();
      } else {
         Map<String, String[]> parsedHeaderMap = new HashMap<>();

         while (e.hasMoreElements()) {
            String key = e.nextElement();
            Enumeration<String> values = super.getHeaders(key);
            if (values != null) {
               List<String> headerValues = new ArrayList<>();

               while (values.hasMoreElements()) {
                  headerValues.add(values.nextElement().toString());
               }

               parsedHeaderMap.put(key, headerValues.toArray(new String[0]));
            }
         }

         return parsedHeaderMap;
      }
   }

   public void setValidatedHeaders(Object value) {
      this.validatedHeaderMap = WAFCommonUtil.toMap(value);
   }

   @Override
   public void addValidatedHeader(String headerName, String headerValue) {
      if (this.validatedHeaderMap == null) {
         this.validatedHeaderMap = new HashMap<>();
      }

      MapUtil.addToMap(this.validatedHeaderMap, headerName, headerValue);
   }

   @Override
   public boolean isValidatedHeader(String headerName) {
      return this.validatedHeaderMap == null ? false : this.validatedHeaderMap.containsKey(headerName);
   }

   @Override
   public Map<String, String[]> getHeaderMap() {
      return this.validatedHeaderMap != null ? this.validatedHeaderMap : Collections.emptyMap();
   }

   public Enumeration<String> getHeaders(String headerName) {
      if (headerName != null) {
         headerName = StringUtil.toLowerCase(headerName);
      }

      return this.validatedHeaderMap != null ? Collections.enumeration(Arrays.asList(this.validatedHeaderMap.get(headerName))) : Collections.emptyEnumeration();
   }

   @Override
   public String getHeader(String name) {
      if (name != null) {
         name = StringUtil.toLowerCase(name);
      }

      if (this.validatedHeaderMap != null) {
         return this.validatedHeaderMap.get(name) != null ? this.validatedHeaderMap.get(name)[0] : null;
      } else {
         return null;
      }
   }

   public Enumeration<String> getHeaderNames() {
      Map<String, String[]> headers = this.getHeaderMap();
      return headers != null ? Collections.enumeration(headers.keySet()) : Collections.emptyEnumeration();
   }

   @Override
   public Map<String, String> getParsedCookies() {
      Map<String, String> parsedcookies = new HashMap<>();
      Cookie[] allCookies = this.getCookies();
      if (allCookies != null) {
         for (Cookie cookie : allCookies) {
            parsedcookies.put(cookie.getName(), cookie.getValue());
         }
      }

      return parsedcookies;
   }

   public void setValidatedCookie(Object value) {
      if (value instanceof Map) {
         this.validatedCookie = (Map<String, String>)value;
      }
   }

   @Override
   public void addValidatedCookie(String cookieName, String cookieValue) {
      if (this.validatedCookie == null) {
         this.validatedCookie = new HashMap<>();
      }

      this.validatedCookie.put(cookieName, cookieValue);
   }

   @Override
   public boolean isValidatedCookie(String cookieName) {
      return this.validatedCookie == null ? false : this.validatedCookie.containsKey(cookieName);
   }

   @Override
   public Map<String, String> getAllCookies() {
      return this.validatedCookie != null ? this.validatedCookie : Collections.emptyMap();
   }

   @Override
   public String getCookie(String name) {
      return this.validatedCookie != null ? this.validatedCookie.get(name) : null;
   }

   @Override
   public Map<String, List<UploadedFileItem>> getParsedUploadedFiles() throws GeneralException {
      if (this.isMultiPartRequest() && this.parsedUploadedFiles == null) {
         try {
            this.initBodyParts();
         } catch (ServletException var2) {
            LOGGER.log(Level.SEVERE, "Multipart parsing error", (Throwable)var2);
            throw new GeneralException(GeneralErrorCode.UNKNOWN_ERROR, var2);
         } catch (IOException var3) {
            LOGGER.log(Level.SEVERE, "Multipart parsing error", (Throwable)var3);
            throw new GeneralException(GeneralErrorCode.IOEXCEPTION, var3);
         }
      }

      return this.parsedUploadedFiles;
   }

   private void initBodyParts() throws ServletException, IOException, GeneralException {
      Collection<Part> parts = super.getParts();
      if (parts != null) {
         for (Part part : parts) {
            WAFPartFormData wafPartFormData = new WAFPartFormData(part);
            if (wafPartFormData.getFileName() != null) {
               File location = CoreFileUtil.getWAFFileUploadTempDirectory();
               File file = new File(location, "WAF_" + System.currentTimeMillis() + ".tmp");
               part.write(file.getAbsolutePath());
               part.delete();
               UploadedFileItem fileItem = new UploadedFileItem(wafPartFormData, file);
               this.addParsedUploadedFile(wafPartFormData.getFieldName(), fileItem);
            }
         }
      }
   }

   @Override
   public void addParsedUploadedFile(String fieldName, UploadedFileItem file) {
      if (this.parsedUploadedFiles == null) {
         this.parsedUploadedFiles = new HashMap<>();
      }

      List<UploadedFileItem> fileList = this.parsedUploadedFiles.get(fieldName);
      if (fileList == null) {
         fileList = new ArrayList<>();
         this.parsedUploadedFiles.put(fieldName, fileList);
      }

      fileList.add(file);
   }

   @Override
   public void addValidatedUploadedFile(String fieldName, UploadedFileItem file) {
      if (this.validatedUploadedFiles == null) {
         this.validatedUploadedFiles = new HashMap<>();
      }

      List<UploadedFileItem> fileList = this.validatedUploadedFiles.get(fieldName);
      if (fileList == null) {
         fileList = new ArrayList<>();
         this.validatedUploadedFiles.put(fieldName, fileList);
      }

      fileList.add(file);
   }

   @Override
   public Map<String, List<UploadedFileItem>> getUploadedFiles() throws GeneralException {
      return this.validatedUploadedFiles;
   }

   @Override
   public Map<String, List<FormDataDefinition>> getBodyParts() throws IOException {
      return this.parsedPartMap != null ? this.parsedPartMap : null;
   }

   @Override
   public FormDataDefinition getBodyPart(String name) throws IOException {
      return null;
   }

   @Override
   public boolean isMultiPartRequest() {
      if (this.isMultipartRequest == null) {
         String contentType = this.getContentType();
         if (contentType != null && contentType.startsWith("multipart/form-data")) {
            this.isMultipartRequest = true;
         } else {
            this.isMultipartRequest = false;
         }
      }

      return this.isMultipartRequest;
   }

   @Override
   public String getContentType() {
      return super.getContentType();
   }

   @Override
   public String getRemoteAddr() {
      try {
         return WAFAgentProxy.getInstance().switchIP(super.getRemoteAddr(), this);
      } catch (WAFAgentException var2) {
         LOGGER.log(Level.SEVERE, "Proxy IP check and switching failed with exception : ", (Throwable)var2);
         return super.getRemoteAddr();
      }
   }

   @Override
   public int getServerPort() {
      return super.getServerPort();
   }

   @Override
   public Object getRequestBody() throws IOException {
      this.isBodyParsed = true;
      CachedBodyServletInputStream stream = null;
      if (this.getContentType() != null && !this.getContentType().startsWith("application/x-www-form-urlencoded")) {
         try {
            stream = (CachedBodyServletInputStream)this.getInputStream();
            String cachedStr = stream.getInMemoryDataAsString(this.getCharacterEncoding());
            if (cachedStr != null) {
               return cachedStr;
            }
         } catch (IOException var3) {
            LOGGER.log(Level.SEVERE, "IO Exception : {0}", var3.getMessage());
            throw var3;
         }
      }

      return stream;
   }

   public ServletInputStream getInputStream() throws IOException {
      Object body = this.getValidatedBody();
      if (body != null) {
         return new CachedBodyServletInputStream((String)body, this.getCharacterEncoding());
      } else {
         if (this.dfos == null) {
            InputStream requestInputStream = super.getInputStream();
            StreamUtil.copy(requestInputStream, this.getOutputStream(), true, new byte[8192]);
         }

         return this.getCachedInputStream();
      }
   }

   private ServletInputStream getCachedInputStream() throws IOException {
      if (this.dfos != null) {
         if (!this.isInMemory()) {
            return new CachedBodyServletInputStream(new FileInputStream(this.dfos.getFile()));
         } else {
            if (this.cachedContent == null) {
               this.cachedContent = this.dfos.getData();
            }

            return new CachedBodyServletInputStream(this.cachedContent);
         }
      } else {
         return super.getInputStream();
      }
   }

   public OutputStream getOutputStream() {
      if (this.dfos == null) {
         File outputFile = CoreFileUtil.getWAFStreamProcessingTempFile("wafupload");
         this.dfos = new DeferredFileOutputStream(this.inMemoryThreshold, outputFile);
      }

      return this.dfos;
   }

   public boolean isInMemory() {
      return this.cachedContent != null ? true : this.dfos.isInMemory();
   }

   public void setValidatedRequestBody(Object body) {
      this.body = body;
   }

   public Object getValidatedBody() {
      return this.body;
   }

   @Override
   public HttpResponseDefinition getResponse() {
      return this.response;
   }

   @Override
   public Object getValue() {
      return this;
   }

   @Override
   public void clean() {
      HttpRequestUtil.cleanUpTempFiles(this.parsedUploadedFiles, this.dfos);
   }

   @Override
   public boolean isAuthenticated() {
      return false;
   }

   @Override
   public void setUserPrincipal(Principal principal) {
      this.principal = principal;
      if (principal instanceof WAFPrincipal) {
         WAFPrincipal wafPrincipal = (WAFPrincipal)principal;
         this.authenticatedToken = wafPrincipal.getToken();
      }
   }

   @Override
   public Principal getUserPrincipal() {
      return this.principal == null ? super.getUserPrincipal() : this.principal;
   }

   @Override
   public WAFAppAPI getAppAPI() {
      return this.associatedHttpAPI;
   }

   @Override
   public void setAppAPI(WAFAppAPI appAPI) {
      this.associatedHttpAPI = (WAFAppHttpAPI)appAPI;
   }

   @Override
   public WAFPrincipal getRemoteUserPrincipal() {
      return (WAFPrincipal)this.principal;
   }

   @Override
   public boolean isWebHttpAPI() {
      return this.authenticatedToken != null ? this.authenticatedToken instanceof SessionToken : false;
   }

   @Override
   public long getContentLengthFromHeader() {
      return super.getContentLength();
   }

   @Override
   public Token getAuthenticatedToken() {
      return this.authenticatedToken;
   }

   @Override
   public boolean isWriteAPI() {
      return !HttpMethod.GET.name().equals(this.getMethod()) && !HttpMethod.HEAD.name().equals(this.getMethod());
   }

   @Override
   public void setHIPVerified(boolean isHIPVerified) {
      this.isHIPVerified = isHIPVerified;
   }

   @Override
   public boolean isHIPVerified() {
      return this.isHIPVerified;
   }

   @Override
   public boolean isUserAuthorized(String role) {
      UserPrincipal userPrincipal = (UserPrincipal)this.principal;
      List<String> roles = userPrincipal.getRoles();
      return roles != null && roles.contains(role);
   }

   @Override
   public void setTraceId(String traceId) {
      super.setAttribute("trace_id", traceId);
   }

   @Override
   public void setClientId(String clientId) {
      super.setAttribute("waf_client_id", clientId);
   }

   @Override
   public boolean isQueryParamValidated(String paramName) {
      return this.validatedQueryParameterMap != null ? this.validatedQueryParameterMap.containsKey(paramName) : false;
   }

   @Override
   public boolean isBodyParamValidated(String paramName) {
      return this.validatedBodyParameterMap != null ? this.validatedBodyParameterMap.containsKey(paramName) : false;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public InputStream getInputStream() throws IOException {
      return this.getInputStream();
   }
}
