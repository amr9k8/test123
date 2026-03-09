package com.zoho.waf.core.type.def;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.util.StringUtil;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public interface KeyValuePairDefinition extends StringDefinition {
   Map<Integer, Component> COMPONENTS = Stream.of(KeyValuePairDefinition.KEY_VALUE_PAIR_COMPONENT.values())
      .collect(Collectors.toMap(KeyValuePairDefinition.KEY_VALUE_PAIR_COMPONENT::getIndex, Function.identity()));

   @Override
   default Map<Integer, Component> getComponents() {
      return COMPONENTS;
   }

   Object getKey();

   @Override
   Object getValue();

   public static enum KEY_VALUE_PAIR_COMPONENT implements Component {
      KEY,
      VALUE;

      @Override
      public String getValue() {
         return StringUtil.toLowerCase(this.name());
      }

      @Override
      public int getIndex() {
         return this.ordinal();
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
      private static KeyValuePairDefinition.KEY_VALUE_PAIR_COMPONENT[] $values() {
         return new KeyValuePairDefinition.KEY_VALUE_PAIR_COMPONENT[]{KEY, VALUE};
      }
   }
}
