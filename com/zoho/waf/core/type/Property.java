package com.zoho.waf.core.type;

import com.zoho.waf.core.type.def.TypeDefinition;

public interface Property {
   String getName();

   TypeDefinition.TYPE getPropertyType();

   default boolean isAllowedForLearn() {
      return false;
   }
}
