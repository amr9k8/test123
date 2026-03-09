package com.zoho.waf.core.type.def;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.util.StringUtil;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public interface IndexValuePairDefinition extends StringDefinition {
   Map<Integer, Component> COMPONENTS = Stream.of(IndexValuePairDefinition.INDEX_VALUE_PAIR_COMPONENT.values())
      .collect(Collectors.toMap(IndexValuePairDefinition.INDEX_VALUE_PAIR_COMPONENT::getIndex, Function.identity()));

   int getIndex();

   @Override
   Object getValue();

   @Override
   default Map<Integer, Component> getComponents() {
      return COMPONENTS;
   }

   public static enum INDEX_VALUE_PAIR_COMPONENT implements Component {
      INDEX(false),
      VALUE(true);

      private boolean isLearnAllowed;

      private INDEX_VALUE_PAIR_COMPONENT(boolean isLearnAllowed) {
         this.isLearnAllowed = isLearnAllowed;
      }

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
         return this.isLearnAllowed;
      }

      @Override
      public String getName() {
         return this.name();
      }

      // $VF: synthetic method
      private static IndexValuePairDefinition.INDEX_VALUE_PAIR_COMPONENT[] $values() {
         return new IndexValuePairDefinition.INDEX_VALUE_PAIR_COMPONENT[]{INDEX, VALUE};
      }
   }
}
