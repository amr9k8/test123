package com.zoho.waf.core.type.def;

import com.zoho.waf.core.type.Component;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public interface UploadedFileDefinition extends FileDefinition {
   Map<Integer, Component> COMPONENTS = Stream.concat(
         Stream.of(FileDefinition.FILE_COMPONENT.values()), Stream.of(UploadedFileDefinition.UPLOADED_FILE_COMPONENT.values())
      )
      .collect(Collectors.toMap(Component::getIndex, Function.identity()));

   @Override
   default Map<Integer, Component> getComponents() {
      return COMPONENTS;
   }

   @Override
   default TypeDefinition.TYPE getType() {
      return TypeDefinition.TYPE.UPLOADED_FILE;
   }

   String getDetectedContentType();

   String getUploadContentType();

   public static enum UPLOADED_FILE_COMPONENT implements Component {
      DETECTED_CONTENT_TYPE("detected_content_type", 0),
      UPLOAD_CONTENT_TYPE("upload_content_type", 1);

      private String name;
      private int index;

      private UPLOADED_FILE_COMPONENT(String name, int index) {
         this.name = name;
         this.index = FileDefinition.FILE_COMPONENT.values().length + index + 1;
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
         return true;
      }

      // $VF: synthetic method
      private static UploadedFileDefinition.UPLOADED_FILE_COMPONENT[] $values() {
         return new UploadedFileDefinition.UPLOADED_FILE_COMPONENT[]{DETECTED_CONTENT_TYPE, UPLOAD_CONTENT_TYPE};
      }
   }
}
