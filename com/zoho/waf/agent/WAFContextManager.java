package com.zoho.waf.agent;

public class WAFContextManager {
   private static WAFContext context;

   public static WAFContext getInstance() {
      if (context == null) {
         context = new ThreadLocalContext();
      }

      return context;
   }
}
