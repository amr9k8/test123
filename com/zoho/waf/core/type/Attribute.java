package com.zoho.waf.core.type;

import java.util.Collection;

public interface Attribute {
   String getName();

   ReferenceFormat getAcceptReferenceFormat();

   default Collection<Object> getAcceptReferenceValues() {
      return null;
   }
}
