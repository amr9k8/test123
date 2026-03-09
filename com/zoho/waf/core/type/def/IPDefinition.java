package com.zoho.waf.core.type.def;

import com.zoho.waf.core.type.Property;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public interface IPDefinition extends StringDefinition {
   Map<String, Property> PROPERTIES = Stream.of(IPDefinition.IP_PROPERTY.values())
      .collect(Collectors.toMap(IPDefinition.IP_PROPERTY::getName, Function.identity()));

   @Override
   default Map<String, Property> getProperties() {
      return PROPERTIES;
   }

   boolean isInternal();

   boolean isBot();

   boolean isTor();

   boolean isMalicious();

   boolean isProxy();

   @Override
   default Object getProperty(Property property) {
      if (property instanceof IPDefinition.IP_PROPERTY) {
         IPDefinition.IP_PROPERTY ipProperty = (IPDefinition.IP_PROPERTY)property;
         switch (ipProperty) {
            case MALICIOUS:
               return this.isMalicious();
            case TOR:
               return this.isTor();
            case PROXY:
               return this.isProxy();
            case ANONYMOUS:
               return this.isProxy() || this.isTor();
            case INTERNAL:
               return this.isInternal();
         }
      }

      return StringDefinition.super.getProperty(property);
   }

   @Override
   default TypeDefinition.TYPE getType() {
      return TypeDefinition.TYPE.IP;
   }

   public static enum IP_PROPERTY implements Property {
      MALICIOUS("MALICIOUS"),
      TOR("TOR"),
      PROXY("PROXY"),
      ANONYMOUS("ANONYMOUS"),
      INTERNAL("INTERNAL"),
      TRUSTED("TRUSTED"),
      BOT("BOT");

      private String name;
      private TypeDefinition.TYPE type;

      private IP_PROPERTY(String name) {
         this.name = name;
         this.type = TypeDefinition.TYPE.BOOLEAN;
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
      private static IPDefinition.IP_PROPERTY[] $values() {
         return new IPDefinition.IP_PROPERTY[]{MALICIOUS, TOR, PROXY, ANONYMOUS, INTERNAL, TRUSTED, BOT};
      }
   }
}
