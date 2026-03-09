package com.zoho.waf.core.http;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.UploadedFileItem;
import com.zoho.waf.core.type.def.FormDataDefinition;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.type.def.HttpResponseDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.type.util.TypeInstanceUtil;
import com.zoho.waf.core.util.MultiPartFormData;
import com.zoho.waf.core.util.StreamUtil;
import com.zoho.waf.core.validator.ParsedObject;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.util.MapUtil;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import com.zoho.waf.util.format.JSONDataFormat;
import com.zoho.waf.util.json.JSONFactory;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import org.json.JSONObject;

public class HttpRequest implements HttpRequestDefinition {
   public static final String COMPONENT_NAME = "NAME";
   public static final String COMPONENT_VALUE = "VALUE";
   public static final Charset DEFAULT_BODY_CHARSET = StandardCharsets.ISO_8859_1;
   public static final String DEFAULT_REQUEST_METHOD = "GET";
   private Map<Component, ParsedObject> parsedObjects = new HashMap<>();
   private String scheme;
   private String serverName;
   private int serverPort;
   private String uri;
   private String path;
   private String queryString;
   private String remoteAddr;
   private String requestMethod = "GET";
   private Map<String, String[]> allParameterMap;
   private Map<String, String[]> parameterMap;
   private Map<String, String[]> queryParameterMap;
   private Map<String, String[]> bodyParameterMap;
   private Map<String, String[]> headerMap = new HashMap<>();
   private String contentType;
   private Object body;
   private String charEncoding;
   private MultiPartFormData multiPartFormatData;
   private Map<String, String> cookies = new HashMap<>();
   private Map<String, List<UploadedFileItem>> uploadedFiles = new HashMap<>();
   private HttpResponseDefinition response;
   private InputStream inpustream;

   public HttpRequest() {
   }

   public HttpRequest(DataFormat inputRO) throws IOException {
      this.serverName = inputRO.getString(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.DOMAIN.getName());
      this.uri = inputRO.getString(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.URI.getName());
      this.serverPort = WAFCommonUtil.toInt(inputRO.get(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.PORT.getName()));
      if (this.uri == null) {
         this.path = inputRO.getString("PATH");
      }

      if (inputRO.getString(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.METHOD.getName()) != null) {
         this.requestMethod = inputRO.getString(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.METHOD.getName());
      }

      Map<String, String[]> parameterMap = this.parseMapDataFormat(inputRO, HttpRequestDefinition.HTTP_REQUEST_COMPONENT.PARAM.getName());
      if (parameterMap != null) {
         this.setParameterMap(parameterMap);
      } else {
         this.setQueryParameterMap(this.parseMapDataFormat(inputRO, HttpRequestDefinition.HTTP_REQUEST_COMPONENT.QUERY_PARAM.getName()));
         this.setBodyParameterMap(this.parseMapDataFormat(inputRO, HttpRequestDefinition.HTTP_REQUEST_COMPONENT.BODY_PARAM.getName()));
      }

      this.headerMap = this.parseMapDataFormat(inputRO, HttpRequestDefinition.HTTP_REQUEST_COMPONENT.HEADER.getName());
      this.cookies = this.parseMapDataFormatToCookie(inputRO);
      this.body = this.getBody(inputRO);
      this.remoteAddr = inputRO.getString(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.REMOTE_IP.getName());
      this.scheme = inputRO.getString(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.SCHEME.getName());
   }

   protected Object getBody(DataFormat inputRO) throws IOException {
      DataFormat bodyDataFormat = inputRO.getFirstChildAsFormat(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.BODY.getName());
      if (bodyDataFormat != null) {
         Object bodyObject = TypeInstanceUtil.getInstance(bodyDataFormat);
         if (!(bodyObject instanceof Collection)) {
            return bodyObject;
         }

         MultiPartFormData multiPartFormatData = this.toMultiPartFormatData((Collection<FormDataDefinition>)bodyObject);
         this.setMultiPartFormatData(multiPartFormatData);
      } else {
         String bodyStr = inputRO.getString(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.BODY.getName());
         if (bodyStr == null) {
            return bodyStr;
         }

         if (WAFCommonUtil.isJSONObjectFormat(bodyStr)) {
            JSONObject bodyJson = JSONFactory.library().desJSONObject(bodyStr);
            DataFormat var7 = new JSONDataFormat(bodyJson);
            Object bodyObject = TypeInstanceUtil.getInstance(var7);
            if (!(bodyObject instanceof Collection)) {
               return bodyObject;
            }

            MultiPartFormData multiPartFormatData = this.toMultiPartFormatData((Collection<FormDataDefinition>)bodyObject);
            this.setMultiPartFormatData(multiPartFormatData);
         }
      }

      return null;
   }

   protected MultiPartFormData toMultiPartFormatData(Collection<FormDataDefinition> formDatas) {
      Map<String, List<FormDataDefinition>> map = new HashMap<>();

      for (FormDataDefinition formData : formDatas) {
         map.computeIfAbsent(formData.getFieldName(), k -> {
            return new ArrayList<>();
         }).add(formData);
      }

      return new MultiPartFormData(map);
   }

   private Map<String, String[]> parseMapDataFormat(DataFormat ro, String str) {
      if (ro != null) {
         Map<String, String[]> map = new HashMap<>();
         Collection<DataFormat> itemRos = ro.getAllChildAsFormat(StringUtil.toLowerCase(str));
         if (itemRos != null) {
            for (DataFormat item : itemRos) {
               String value = item.getString("VALUE");
               String name = item.getString("NAME");
               if (!map.containsKey(name)) {
                  map.put(name, new String[0]);
               }

               String[] values = map.get(name);
               int size = values.length;
               String[] newValueArray = Arrays.copyOf(values, size + 1);
               newValueArray[size] = value;
               map.put(name, newValueArray);
            }

            return map;
         }
      }

      return null;
   }

   private Map<String, String> parseMapDataFormatToCookie(DataFormat ro) {
      if (ro == null) {
         return null;
      } else {
         Map<String, String> map = new HashMap<>();
         Collection<DataFormat> itemRos = ro.getAllChildAsFormat(StringUtil.toLowerCase(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.COOKIE.getName()));
         if (itemRos != null) {
            for (DataFormat item : itemRos) {
               String value = item.getString("VALUE");
               map.put(item.getString("NAME"), value);
            }
         }

         return map;
      }
   }

   protected void setUri(String uri) {
      this.uri = uri;
   }

   public void setParameterMap(Map<String, String[]> parameterMap) {
      this.parameterMap = parameterMap;
   }

   public void setQueryParameterMap(Map<String, String[]> parameterMap) {
      this.queryParameterMap = parameterMap;
   }

   public void setBodyParameterMap(Map<String, String[]> parameterMap) {
      this.bodyParameterMap = parameterMap;
   }

   @Override
   public String getURI() {
      return this.uri != null ? this.uri : this.path;
   }

   public void setMethod(String requestMethod) {
      this.requestMethod = requestMethod;
   }

   @Override
   public String getMethod() {
      return this.requestMethod;
   }

   public void setQueryString(String query) {
      this.queryString = query;
   }

   @Override
   public String getQueryString() {
      return this.queryString;
   }

   @Override
   public String getServerName() {
      return this.serverName;
   }

   public void setServerName(String serverName) {
      this.serverName = serverName;
   }

   public void addHeader(String name, String[] value) {
      if (this.headerMap == null) {
         this.headerMap = new HashMap<>();
      }

      String normalizedName = StringUtil.toLowerCase(name);
      this.headerMap.put(normalizedName, value);
   }

   public void addHeader(String name, String value) {
      if (this.headerMap == null) {
         this.headerMap = new HashMap<>();
      }

      String normalizedName = StringUtil.toLowerCase(name);
      if (!this.headerMap.containsKey(normalizedName)) {
         this.headerMap.put(normalizedName, new String[0]);
      }

      String[] values = this.headerMap.get(normalizedName);
      values = Arrays.copyOf(values, values.length + 1);
      values[values.length - 1] = value;
      this.headerMap.put(normalizedName, values);
   }

   @Override
   public Map<String, String[]> getParameterMap() {
      return this.parameterMap;
   }

   public Map<String, String[]> getAllParameterMap() {
      if (this.allParameterMap == null) {
         this.allParameterMap = new HashMap<>();
         if (this.parameterMap != null) {
            this.allParameterMap.putAll(this.parameterMap);
         }

         if (this.queryParameterMap != null) {
            this.queryParameterMap.forEach((k, values) -> {
               for (String v : values) {
                  MapUtil.addToMap(this.allParameterMap, k, v);
               }
            });
         }

         if (this.bodyParameterMap != null) {
            this.bodyParameterMap.forEach((k, values) -> {
               for (String v : values) {
                  MapUtil.addToMap(this.allParameterMap, k, v);
               }
            });
         }
      }

      return this.allParameterMap;
   }

   @Override
   public Map<String, String[]> getQueryParameterMap() {
      return this.queryParameterMap;
   }

   @Override
   public Map<String, String[]> getBodyParameterMap() {
      return this.bodyParameterMap;
   }

   public void setRemoteAddr(String remoteAddr) {
      this.remoteAddr = remoteAddr;
   }

   @Override
   public String getRemoteAddr() {
      return this.remoteAddr;
   }

   @Override
   public int getServerPort() {
      return this.serverPort;
   }

   @Override
   public String getHeader(String name) {
      if (this.headerMap != null) {
         String[] values = this.headerMap.get(name);
         if (values != null) {
            return values[0];
         }
      }

      return null;
   }

   @Override
   public Map<String, String> getAllCookies() {
      return this.cookies;
   }

   @Override
   public String getCookie(String cookieName) {
      return this.cookies.get(cookieName);
   }

   @Override
   public Map<String, String[]> getHeaderMap() {
      return this.headerMap;
   }

   public void setRequestBody(Object body) {
      this.body = body;
   }

   @Override
   public Object getRequestBody() throws IOException {
      return this.body;
   }

   public void setBodyParts(Collection<FormDataDefinition> parts) {
      this.setMultiPartFormatData(new MultiPartFormData(parts));
   }

   public void setBodyParts(Map<String, List<FormDataDefinition>> bodyParts) {
      this.setMultiPartFormatData(new MultiPartFormData(bodyParts));
   }

   public void addBodyParts(String fieldName, List<FormDataDefinition> formData) {
      if (this.multiPartFormatData == null) {
         this.setMultiPartFormatData(new MultiPartFormData());
      }

      this.multiPartFormatData.addFormData(fieldName, formData);
   }

   @Override
   public Map<String, List<FormDataDefinition>> getBodyParts() {
      return this.multiPartFormatData != null ? this.multiPartFormatData.getFormDataMap() : null;
   }

   public void setMultiPartFormatData(MultiPartFormData multiPartFormatData) {
      this.multiPartFormatData = multiPartFormatData;
      this.addHeader("Content-Type", "multipart/form-data; boundary=" + multiPartFormatData.getBoundary());
   }

   public MultiPartFormData getMultiPartFormData() {
      return this.multiPartFormatData;
   }

   @Override
   public FormDataDefinition getBodyPart(String name) throws IOException {
      if (this.getBodyParts() != null) {
         List<FormDataDefinition> parts = this.getBodyParts().get(name);
         if (parts != null) {
            return parts.get(0);
         }
      }

      return null;
   }

   public void setContentType(String contentType) {
      this.contentType = contentType;
   }

   @Override
   public String getContentType() {
      if (this.contentType == null) {
         this.contentType = this.getHeader("Content-Type");
      }

      return this.contentType;
   }

   @Override
   public String getScheme() {
      return this.scheme;
   }

   @Override
   public String getFragment() {
      return null;
   }

   @Override
   public String getCharacterEncoding() {
      if (this.charEncoding == null) {
         this.charEncoding = StreamUtil.getCharsetFromContentType(this.getContentType());
      }

      return this.charEncoding;
   }

   public void setResponse(HttpResponseDefinition response) {
      this.response = response;
   }

   @Override
   public HttpResponseDefinition getResponse() {
      return this.response;
   }

   @Override
   public Object getValue() {
      return null;
   }

   @Override
   public int getContentLength() {
      return 0;
   }

   @Override
   public InputStream getInputStream() throws IOException {
      if (this.inpustream != null) {
         return this.inpustream;
      } else {
         if (this.body != null && this.body instanceof String) {
            this.inpustream = new ByteArrayInputStream(((String)this.body).getBytes());
         }

         return this.inpustream;
      }
   }

   @Override
   public Map<String, List<UploadedFileItem>> getUploadedFiles() throws ValidationException {
      return this.uploadedFiles;
   }

   public void setUploadedFiles(Map<String, List<UploadedFileItem>> uploadedFiles) {
      this.uploadedFiles = uploadedFiles;
   }

   @Override
   public void setParsedComponentValue(Component component, ParsedObject componentValue) {
      this.parsedObjects.put(component, componentValue);
   }

   @Override
   public ParsedObject getParsedComponentValue(Component component) {
      if (component instanceof HttpRequestDefinition.HTTP_REQUEST_COMPONENT) {
         HttpRequestDefinition.HTTP_REQUEST_COMPONENT requestComponent = (HttpRequestDefinition.HTTP_REQUEST_COMPONENT)component;
         ParsedObject parsedObject = this.parsedObjects.get(requestComponent);
         if (parsedObject == null) {
            Object value = null;
            switch (requestComponent) {
               case DOMAIN:
                  value = this.getServerName();
                  break;
               case URI:
                  value = this.getURI();
                  break;
               case METHOD:
                  value = this.getMethod();
                  break;
               case QUERY_STRING:
                  value = this.getQueryString();
                  break;
               case QUERY_PARAM:
                  value = this.getQueryParameterMap();
                  break;
               case REMOTE_IP:
                  value = this.getRemoteAddr();
                  break;
               case HEADER:
                  value = this.getHeaderMap();
                  break;
               case RESPONSE:
                  value = this.getResponse();
                  break;
               case BODY_PARAM:
                  value = this.getBodyParameterMap();
                  break;
               case BODY:
                  try {
                     value = this.getRequestBody();
                  } catch (IOException var7) {
                     LOGGER.log(Level.WARNING, "Exception while getting body component : ", (Throwable)var7);
                     value = null;
                  }
                  break;
               case PARAM:
                  value = this.getAllParameterMap();
                  break;
               case FILE:
                  try {
                     value = this.getUploadedFiles();
                  } catch (ValidationException var6) {
                     LOGGER.log(Level.WARNING, "Exception : ", (Throwable)var6);
                     value = null;
                  }
            }

            parsedObject = new ParsedObject(value);
            this.parsedObjects.put(requestComponent, parsedObject);
         }

         return parsedObject;
      } else {
         return null;
      }
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat dataformat = formatter.newInstance();
      dataformat.put("TYPE", TypeDefinition.TYPE.HTTP_REQUEST);
      dataformat.put(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.DOMAIN.getName(), this.getServerName());
      dataformat.put(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.URI.getName(), this.uri);
      if (this.path != null) {
         dataformat.put("PATH", this.path);
      }

      dataformat.put(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.METHOD.getName(), this.getMethod());
      if (this.getParameterMap() != null) {
         dataformat.putChildViaFormat(
            HttpRequestDefinition.HTTP_REQUEST_COMPONENT.PARAM.getName(), MapUtil.getMapAsDataFormatCollection(this.getParameterMap())
         );
      } else {
         if (this.getQueryParameterMap() != null) {
            dataformat.putChildViaFormat(
               HttpRequestDefinition.HTTP_REQUEST_COMPONENT.QUERY_PARAM.getName(), MapUtil.getMapAsDataFormatCollection(this.getQueryParameterMap())
            );
         }

         if (this.getBodyParameterMap() != null) {
            dataformat.putChildViaFormat(
               HttpRequestDefinition.HTTP_REQUEST_COMPONENT.BODY_PARAM.getName(), MapUtil.getMapAsDataFormatCollection(this.getBodyParameterMap())
            );
         }
      }

      dataformat.put(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.REMOTE_IP.getName(), this.getRemoteAddr());
      dataformat.put(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.PORT.getName(), this.getServerPort());
      if (this.getHeaderMap() != null) {
         dataformat.putChildViaFormat(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.HEADER.getName(), MapUtil.getMapAsDataFormatCollection(this.getHeaderMap()));
      }

      dataformat.put(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.QUERY_STRING.getName(), this.getQueryString());
      return dataformat;
   }

   @Override
   public String[] getParameterValues(String name) {
      return this.parameterMap != null ? this.parameterMap.get(name) : null;
   }

   @Override
   public Map<String, String[]> getPathParameterMap() {
      return null;
   }
}
