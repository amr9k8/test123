package com.zoho.waf.core.type.def;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.Property;
import com.zoho.waf.core.type.UploadedFileItem;
import com.zoho.waf.core.type.Useragent;
import com.zoho.waf.util.error.GeneralException;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public interface HttpRequestDefinition extends StringDefinition {
   Logger LOGGER = Logger.getLogger(HttpRequestDefinition.class.getName());
   boolean LEARN_ALLOWED = true;
   boolean LEARN_NOT_ALLOWED = false;
   Map<Integer, Component> COMPONENTS = Stream.of(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.values())
      .collect(Collectors.toMap(Component::getIndex, Function.identity()));

   @Override
   default Map<Integer, Component> getComponents() {
      if (COMPONENTS.isEmpty()) {
         for (HttpRequestDefinition.HTTP_REQUEST_COMPONENT component : HttpRequestDefinition.HTTP_REQUEST_COMPONENT.values()) {
            COMPONENTS.put(component.index, component);
         }
      }

      return COMPONENTS;
   }

   @Override
   default Map<String, Property> getProperties() {
      return PROPERTIES;
   }

   @Override
   default TypeDefinition.TYPE getType() {
      return TypeDefinition.TYPE.HTTP_REQUEST;
   }

   default String getURL() {
      return null;
   }

   String getURI();

   String getMethod();

   String getScheme();

   String getFragment();

   default String getParameter(String name) {
      if (this.getQueryParameterMap() != null) {
         String[] values = this.getQueryParameterMap().get(name);
         if (values != null) {
            return values[0];
         }
      }

      if (this.getBodyParameterMap() != null) {
         String[] values = this.getBodyParameterMap().get(name);
         if (values != null) {
            return values[0];
         }
      }

      return null;
   }

   Map<String, String[]> getParameterMap();

   Map<String, String[]> getHeaderMap();

   String getRemoteAddr();

   String getQueryString();

   default String getQueryParameter(String name) {
      Map<String, String[]> queryParameterMap = this.getQueryParameterMap();
      if (queryParameterMap != null) {
         String[] values = queryParameterMap.get(name);
         if (values != null) {
            return values[0];
         }
      }

      return null;
   }

   Map<String, String[]> getQueryParameterMap();

   String getServerName();

   int getServerPort();

   String getCharacterEncoding();

   Map<String, String[]> getBodyParameterMap();

   Map<String, String[]> getPathParameterMap();

   default String getBodyParameter(String name) {
      Map<String, String[]> bodyParameterMap = this.getBodyParameterMap();
      if (bodyParameterMap != null) {
         String[] values = bodyParameterMap.get(name);
         if (values != null) {
            return values[0];
         }
      }

      return null;
   }

   Object getRequestBody() throws IOException;

   int getContentLength();

   String getContentType();

   default String getReferer() {
      return this.getHeader("referer");
   }

   String getHeader(String var1);

   Map<String, String> getAllCookies();

   String getCookie(String var1);

   InputStream getInputStream() throws IOException;

   Map<String, List<UploadedFileItem>> getUploadedFiles() throws GeneralException;

   Map<String, List<FormDataDefinition>> getBodyParts() throws IOException;

   FormDataDefinition getBodyPart(String var1) throws IOException;

   HttpResponseDefinition getResponse();

   String[] getParameterValues(String var1);

   default Useragent getUserAgent() {
      return null;
   }

   public static enum HTTP_REQUEST_COMPONENT implements Component {
      DOMAIN("domain", false),
      URI("uri", true, true),
      METHOD("method", true, true),
      REMOTE_IP("remote_ip", false),
      QUERY_STRING("query_string", false),
      QUERY_PARAM("query_param", true),
      PORT("port", false),
      BODY_PARAM("body_param", true),
      BODY("body", false),
      FILE("file", true),
      PARAM("param", true),
      HEADER("header", true),
      COOKIE("cookie", false),
      RESPONSE("response", true),
      SCHEME("scheme", false),
      PATH_PARAM("path_param", false),
      PATH("path", false);

      private String value;
      private int index;
      private boolean allowedForLearn = false;
      private boolean isKeyComponent = false;

      private HTTP_REQUEST_COMPONENT(String name, boolean allowLearn) {
         this.value = name;
         this.index = this.ordinal();
         this.allowedForLearn = allowLearn;
      }

      private HTTP_REQUEST_COMPONENT(String name, boolean allowLearn, boolean isKeyComponent) {
         this(name, allowLearn);
         this.allowedForLearn = allowLearn;
         this.isKeyComponent = isKeyComponent;
      }

      @Override
      public boolean isAllowedForLearn() {
         return this.allowedForLearn;
      }

      @Override
      public String getValue() {
         return this.value;
      }

      @Override
      public int getIndex() {
         return this.index;
      }

      @Override
      public String getName() {
         return this.name();
      }

      // $VF: synthetic method
      private static HttpRequestDefinition.HTTP_REQUEST_COMPONENT[] $values() {
         return new HttpRequestDefinition.HTTP_REQUEST_COMPONENT[]{
            DOMAIN, URI, METHOD, REMOTE_IP, QUERY_STRING, QUERY_PARAM, PORT, BODY_PARAM, BODY, FILE, PARAM, HEADER, COOKIE, RESPONSE, SCHEME, PATH_PARAM, PATH
         };
      }
   }
}
