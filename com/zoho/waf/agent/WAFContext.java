package com.zoho.waf.agent;

public interface WAFContext {
   void set(Transaction var1);

   Transaction get();

   void clear();
}
