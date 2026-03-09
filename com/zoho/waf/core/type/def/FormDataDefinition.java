package com.zoho.waf.core.type.def;

import com.zoho.waf.core.type.Component;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public interface FormDataDefinition extends StringDefinition {
   Map<Integer, Component> COMPONENTS = Stream.of(FormDataDefinition.FORM_DATA_COMPONENT.values())
      .collect(Collectors.toMap(FormDataDefinition.FORM_DATA_COMPONENT::getIndex, Function.identity()));

   @Override
   default Map<Integer, Component> getComponents() {
      return COMPONENTS;
   }

   String getFieldName();

   String getHeader(String var1);

   Collection<String> getHeaders(String var1);

   Collection<String> getHeaderNames();

   String getFileName();

   String getContentType();

   Object getContent();

   InputStream getInputStream() throws IOException;

   public static enum FORM_DATA_COMPONENT implements Component {
      FIELD_NAME("field_name", 1),
      HEADER("header", 2),
      FILE_NAME("file_name", 3),
      CONTENT("content", 4);

      private String name;
      private int index;

      private FORM_DATA_COMPONENT(String name, int index) {
         this.name = name;
         this.index = index;
      }

      @Override
      public String getName() {
         return this.name;
      }

      @Override
      public int getIndex() {
         return this.index;
      }

      @Override
      public String getValue() {
         return this.name;
      }

      @Override
      public boolean isAllowedForLearn() {
         return true;
      }

      // $VF: synthetic method
      private static FormDataDefinition.FORM_DATA_COMPONENT[] $values() {
         return new FormDataDefinition.FORM_DATA_COMPONENT[]{FIELD_NAME, HEADER, FILE_NAME, CONTENT};
      }
   }
}
