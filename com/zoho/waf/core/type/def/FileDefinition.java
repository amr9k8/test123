package com.zoho.waf.core.type.def;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.Property;
import java.io.IOException;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public interface FileDefinition extends StringDefinition {
   Map<Integer, Component> COMPONENTS = Stream.of(FileDefinition.FILE_COMPONENT.values())
      .collect(Collectors.toMap(FileDefinition.FILE_COMPONENT::getIndex, Function.identity()));
   Map<String, Property> PROPERTIES = Stream.of(FileDefinition.FILE_PROPERTY.values())
      .collect(Collectors.toMap(FileDefinition.FILE_PROPERTY::getName, Function.identity()));

   @Override
   default Map<Integer, Component> getComponents() {
      return COMPONENTS;
   }

   @Override
   default TypeDefinition.TYPE getType() {
      return TypeDefinition.TYPE.FILE;
   }

   String getFileName();

   String getFileExtension();

   Object getContent() throws IOException;

   String getHash();

   @Override
   default Map<String, Property> getProperties() {
      return PROPERTIES;
   }

   boolean isMalicious();

   @Override
   default Object getProperty(Property property) {
      if (property instanceof FileDefinition.FILE_PROPERTY) {
         FileDefinition.FILE_PROPERTY ipProperty = (FileDefinition.FILE_PROPERTY)property;
         switch (ipProperty) {
            case MALICIOUS:
               return this.isMalicious();
         }
      }

      return StringDefinition.super.getProperty(property);
   }

   public static enum FILE_COMPONENT implements Component {
      FILE_NAME("file_name", 0, true),
      FILE_EXTENSION("file_extension", 1, true),
      CONTENT("content", 2, false),
      HASH("hash", 3, false);

      private String name;
      private int index;
      private boolean allowedForLearn;

      private FILE_COMPONENT(String name, int index, boolean allowedForLearn) {
         this.name = name;
         this.index = index;
         this.allowedForLearn = allowedForLearn;
      }

      @Override
      public String getName() {
         return this.name();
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
         return this.allowedForLearn;
      }

      // $VF: synthetic method
      private static FileDefinition.FILE_COMPONENT[] $values() {
         return new FileDefinition.FILE_COMPONENT[]{FILE_NAME, FILE_EXTENSION, CONTENT, HASH};
      }
   }

   public static enum FILE_PROPERTY implements Property {
      MALICIOUS("MALICIOUS");

      private String name;

      private FILE_PROPERTY(String value) {
         this.name = value;
      }

      @Override
      public String getName() {
         return this.name;
      }

      @Override
      public TypeDefinition.TYPE getPropertyType() {
         return TypeDefinition.TYPE.BOOLEAN;
      }

      // $VF: synthetic method
      private static FileDefinition.FILE_PROPERTY[] $values() {
         return new FileDefinition.FILE_PROPERTY[]{MALICIOUS};
      }
   }
}
