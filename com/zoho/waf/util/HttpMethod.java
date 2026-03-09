package com.zoho.waf.util;

public enum HttpMethod {
   GET,
   POST,
   PUT,
   PATCH,
   DELETE,
   OPTIONS,
   HEAD,
   TRACE;

   // $VF: synthetic method
   private static HttpMethod[] $values() {
      return new HttpMethod[]{GET, POST, PUT, PATCH, DELETE, OPTIONS, HEAD, TRACE};
   }
}
