package com.zoho.waf.core.type;

import java.util.List;

public interface OperatorInterface {
   String getValue();

   String getSymbol();

   default List<? extends ReferenceFormat> getAcceptReferenceFormats() {
      return null;
   }
}
