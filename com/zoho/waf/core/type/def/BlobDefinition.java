package com.zoho.waf.core.type.def;

import com.zoho.waf.core.type.Property;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public interface BlobDefinition extends TypeDefinition {
   Map<String, Property> PROPERTIES = Stream.of(BlobDefinition.BLOB_PROPERTY.values())
      .collect(Collectors.toMap(BlobDefinition.BLOB_PROPERTY::getName, Function.identity()));

   @Override
   default Map<String, Property> getProperties() {
      return PROPERTIES;
   }

   public static enum BLOB_PROPERTY implements Property {
      VIRUS("VIRUS", TypeDefinition.TYPE.BOOLEAN),
      MAX_SIZE("MAX_SIZE", TypeDefinition.TYPE.LONG),
      MIME_TYPE("MIME_TYPE", TypeDefinition.TYPE.STRING);

      private final String name;
      private final TypeDefinition.TYPE type;

      private BLOB_PROPERTY(String name, TypeDefinition.TYPE type) {
         this.name = name;
         this.type = type;
      }

      @Override
      public String getName() {
         return this.name;
      }

      @Override
      public TypeDefinition.TYPE getPropertyType() {
         return this.type;
      }

      // $VF: synthetic method
      private static BlobDefinition.BLOB_PROPERTY[] $values() {
         return new BlobDefinition.BLOB_PROPERTY[]{VIRUS, MAX_SIZE, MIME_TYPE};
      }
   }
}
