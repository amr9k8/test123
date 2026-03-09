package com.zoho.waf.core.type.def;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.Domain;
import com.zoho.waf.core.type.Property;
import com.zoho.waf.core.validator.ParsedObject;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public interface UrlDefinition extends StringDefinition {
   Map<Integer, Component> COMPONENTS = Stream.of(UrlDefinition.URL_COMPONENTS.values())
      .collect(Collectors.toMap(UrlDefinition.URL_COMPONENTS::getIndex, Function.identity()));
   Map<String, Property> PROPERTIES = Stream.of(UrlDefinition.URL_PROPERTY.values())
      .collect(Collectors.toMap(UrlDefinition.URL_PROPERTY::getName, Function.identity()));

   @Override
   default Map<Integer, Component> getComponents() {
      return COMPONENTS;
   }

   @Override
   default TypeDefinition.TYPE getType() {
      return TypeDefinition.TYPE.URL;
   }

   @Override
   default ParsedObject getParsedComponentValue(Component component) {
      if (component instanceof UrlDefinition.URL_COMPONENTS) {
         UrlDefinition.URL_COMPONENTS urlComponent = (UrlDefinition.URL_COMPONENTS)component;
         ParsedObject parsedObject = null;
         if (parsedObject == null) {
            Object obj = null;
            switch (urlComponent) {
               case SCHEME:
                  obj = this.getScheme();
                  break;
               case DOMAIN:
                  obj = this.getDomain();
                  break;
               case PORT:
                  obj = this.getPort();
                  break;
               case PATH:
                  obj = this.getPath();
                  break;
               case QUERY_STRING:
                  obj = this.getQueryString();
                  break;
               case FRAGMENT:
                  obj = this.getFragment();
            }

            parsedObject = new ParsedObject(obj);
         }

         return parsedObject;
      } else {
         return null;
      }
   }

   String getScheme();

   Domain getDomain();

   int getPort();

   String[] getQueryString(String var1);

   String getPath();

   Map<String, String[]> getQueryString();

   String getFragment();

   @Override
   default Map<String, Property> getProperties() {
      return PROPERTIES;
   }

   boolean isInternal();

   boolean isTrusted();

   boolean isMalicious();

   @Override
   default Object getProperty(Property property) {
      if (property instanceof UrlDefinition.URL_PROPERTY) {
         UrlDefinition.URL_PROPERTY ipProperty = (UrlDefinition.URL_PROPERTY)property;
         switch (ipProperty) {
            case MALICIOUS:
               return this.isMalicious();
         }
      }

      return StringDefinition.super.getProperty(property);
   }

   public static enum URL_COMPONENTS implements Component {
      SCHEME("scheme", 1),
      DOMAIN("domain", 2),
      PORT("port", 3),
      PATH("path", 4),
      QUERY_STRING("query_string", 5),
      FRAGMENT("fragment", 6);

      private String name;
      private int index;

      private URL_COMPONENTS(String name, int index) {
         this.name = name;
         this.index = index;
      }

      @Override
      public String getValue() {
         return this.name;
      }

      @Override
      public int getIndex() {
         return this.index;
      }

      @Override
      public boolean isAllowedForLearn() {
         return true;
      }

      @Override
      public String getName() {
         return this.name();
      }

      // $VF: synthetic method
      private static UrlDefinition.URL_COMPONENTS[] $values() {
         return new UrlDefinition.URL_COMPONENTS[]{SCHEME, DOMAIN, PORT, PATH, QUERY_STRING, FRAGMENT};
      }
   }

   public static enum URL_PROPERTY implements Property {
      MALICIOUS("MALICIOUS");

      private String name;

      private URL_PROPERTY(String value) {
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
      private static UrlDefinition.URL_PROPERTY[] $values() {
         return new UrlDefinition.URL_PROPERTY[]{MALICIOUS};
      }
   }
}
