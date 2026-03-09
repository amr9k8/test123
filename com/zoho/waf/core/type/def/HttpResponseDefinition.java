package com.zoho.waf.core.type.def;

import com.zoho.waf.core.type.Component;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public interface HttpResponseDefinition extends StringDefinition {
   Map<Integer, Component> COMPONENTS = Stream.of(HttpResponseDefinition.HTTP_RESPONSE_COMPONENT.values())
      .collect(Collectors.toMap(Component::getIndex, Function.identity()));

   @Override
   default Map<Integer, Component> getComponents() {
      if (COMPONENTS.isEmpty()) {
         for (HttpResponseDefinition.HTTP_RESPONSE_COMPONENT component : HttpResponseDefinition.HTTP_RESPONSE_COMPONENT.values()) {
            COMPONENTS.put(component.index, component);
         }
      }

      return COMPONENTS;
   }

   void setContentType(String var1);

   int getStatus();

   void setStatus(int var1);

   void setBody(Object var1);

   PrintWriter getWriter() throws IOException;

   OutputStream getOutputStream() throws IOException;

   Object getBody() throws IOException;

   String getCharacterEncoding();

   String getContentType();

   long getContentLength();

   Map<String, String[]> getHeaders();

   void setHeader(String var1, String var2);

   void addHeader(String var1, String var2);

   void setCommitted(boolean var1);

   boolean isCommitted();

   @Override
   default Object getValidatedComponentValue(Component component) {
      if (component instanceof HttpResponseDefinition.HTTP_RESPONSE_COMPONENT) {
         HttpResponseDefinition.HTTP_RESPONSE_COMPONENT responseComponent = (HttpResponseDefinition.HTTP_RESPONSE_COMPONENT)component;
         switch (responseComponent) {
            case STATUS:
               return this.getStatus();
            case HEADER:
               return this.getHeaders();
            case BODY:
               try {
                  return this.getBody();
               } catch (IOException var4) {
               }
         }
      }

      return StringDefinition.super.getValidatedComponentValue(component);
   }

   public static enum HTTP_RESPONSE_COMPONENT implements Component {
      STATUS("status", 0, true),
      BODY("body", 1, false),
      HEADER("header", 2, true);

      private String value;
      private int index;
      private boolean allowedForLearn = false;

      private HTTP_RESPONSE_COMPONENT(String name, int index, boolean allowLearn) {
         this.value = name;
         this.index = index;
         this.allowedForLearn = allowLearn;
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
      private static HttpResponseDefinition.HTTP_RESPONSE_COMPONENT[] $values() {
         return new HttpResponseDefinition.HTTP_RESPONSE_COMPONENT[]{STATUS, BODY, HEADER};
      }
   }

   public static enum RESPONSE_STATUS {
      OK(200),
      BAD_REQUEST(400);

      private int value;

      private RESPONSE_STATUS(int responseCode) {
         this.value = responseCode;
      }

      public int getValue() {
         return this.value;
      }

      // $VF: synthetic method
      private static HttpResponseDefinition.RESPONSE_STATUS[] $values() {
         return new HttpResponseDefinition.RESPONSE_STATUS[]{OK, BAD_REQUEST};
      }
   }
}
