package com.zoho.waf.core.type;

public interface Component {
   String getValue();

   int getIndex();

   boolean isAllowedForLearn();

   String getName();
}
