package com.zoho.waf.core.type.def;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.Property;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public interface DiskFileDefinition extends FileDefinition {
   Map<Integer, Component> COMPONENTS = Stream.of(DiskFileDefinition.DISK_FILE_COMPONENT.values())
      .collect(Collectors.toMap(DiskFileDefinition.DISK_FILE_COMPONENT::getIndex, Function.identity()));
   Map<String, Property> PROPERTIES = Stream.of(DiskFileDefinition.DISK_FILE_PROPERTY.values())
      .collect(Collectors.toMap(DiskFileDefinition.DISK_FILE_PROPERTY::getName, Function.identity()));

   @Override
   default Map<Integer, Component> getComponents() {
      return COMPONENTS;
   }

   @Override
   default Map<String, Property> getProperties() {
      return PROPERTIES;
   }

   DiskFileDefinition.ACCESS_TYPE getAccessType();

   String getDirectory();

   @Override
   default TypeDefinition.TYPE getType() {
      return TypeDefinition.TYPE.DISK_FILE;
   }

   public static enum ACCESS_TYPE {
      CREATE,
      READ,
      UPDATE;

      // $VF: synthetic method
      private static DiskFileDefinition.ACCESS_TYPE[] $values() {
         return new DiskFileDefinition.ACCESS_TYPE[]{CREATE, READ, UPDATE};
      }
   }

   public static enum DISK_FILE_COMPONENT implements Component {
      DIRECTORY("directory", 0);

      private String name;
      private int index;

      private DISK_FILE_COMPONENT(String name, int index) {
         this.name = name;
         this.index = index;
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
      private static DiskFileDefinition.DISK_FILE_COMPONENT[] $values() {
         return new DiskFileDefinition.DISK_FILE_COMPONENT[]{DIRECTORY};
      }
   }

   public static enum DISK_FILE_PROPERTY implements Property {
      READ("READ"),
      CREATE("CREATE"),
      UPDATE("UPDATE"),
      DELETE("DELETE");

      private String name;

      private DISK_FILE_PROPERTY(String name) {
         this.name = name;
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
      private static DiskFileDefinition.DISK_FILE_PROPERTY[] $values() {
         return new DiskFileDefinition.DISK_FILE_PROPERTY[]{READ, CREATE, UPDATE, DELETE};
      }
   }
}
