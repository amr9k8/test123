package com.zoho.waf.core.type.def;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.Property;
import com.zoho.waf.core.validator.ParsedObject;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public interface DomainDefinition extends StringDefinition {
   Map<Integer, Component> COMPONENTS = Stream.of(DomainDefinition.DOMAIN_COMPONENT.values())
      .collect(Collectors.toMap(DomainDefinition.DOMAIN_COMPONENT::getIndex, Function.identity()));
   Map<String, Property> PROPERTIES = Stream.of(DomainDefinition.DOMAIN_PROPERTY.values())
      .collect(Collectors.toMap(DomainDefinition.DOMAIN_PROPERTY::getName, Function.identity()));

   @Override
   default Map<Integer, Component> getComponents() {
      return COMPONENTS;
   }

   @Override
   default Map<String, Property> getProperties() {
      return PROPERTIES;
   }

   String getTLD();

   String getSLD();

   String getLLD();

   boolean isInternal();

   boolean isTrusted();

   boolean isMalicious();

   @Override
   default TypeDefinition.TYPE getType() {
      return TypeDefinition.TYPE.DOMAIN;
   }

   @Override
   default Object getProperty(Property property) {
      if (property instanceof DomainDefinition.DOMAIN_PROPERTY) {
         DomainDefinition.DOMAIN_PROPERTY domainProperty = (DomainDefinition.DOMAIN_PROPERTY)property;
         switch (domainProperty) {
            case MALICIOUS:
               return this.isMalicious();
            case INTERNAL:
               return this.isInternal();
            case TRUSTED:
               return this.isTrusted();
         }
      }

      return StringDefinition.super.getProperty(property);
   }

   @Override
   default ParsedObject getParsedComponentValue(Component component) {
      if (component instanceof DomainDefinition.DOMAIN_COMPONENT) {
         Object object = null;
         if (DomainDefinition.DOMAIN_COMPONENT.TLD.equals(component)) {
            object = this.getTLD();
         } else if (DomainDefinition.DOMAIN_COMPONENT.SLD.equals(component)) {
            object = this.getSLD();
         } else if (DomainDefinition.DOMAIN_COMPONENT.LLD.equals(component)) {
            object = this.getLLD();
         }

         return new ParsedObject(object);
      } else {
         return null;
      }
   }

   public static enum DOMAIN_COMPONENT implements Component {
      TLD("tld", 0),
      SLD("sld", 1),
      LLD("lld", 2);

      private String value;
      private int index;

      private DOMAIN_COMPONENT(String name, int index) {
         this.value = name;
         this.index = index;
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
      public boolean isAllowedForLearn() {
         return false;
      }

      @Override
      public String getName() {
         return this.name();
      }

      // $VF: synthetic method
      private static DomainDefinition.DOMAIN_COMPONENT[] $values() {
         return new DomainDefinition.DOMAIN_COMPONENT[]{TLD, SLD, LLD};
      }
   }

   public static enum DOMAIN_PROPERTY implements Property {
      MALICIOUS("MALICIOUS"),
      INTERNAL("INTERNAL"),
      TRUSTED("TRUSTED");

      private String name;

      private DOMAIN_PROPERTY(String value) {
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
      private static DomainDefinition.DOMAIN_PROPERTY[] $values() {
         return new DomainDefinition.DOMAIN_PROPERTY[]{MALICIOUS, INTERNAL, TRUSTED};
      }
   }
}
