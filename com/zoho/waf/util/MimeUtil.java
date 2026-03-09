package com.zoho.waf.util;

import com.zoho.waf.core.type.def.TypeDefinition;

public final class MimeUtil {
   public static String getMimeType(TypeDefinition.TYPE type) {
      switch (type) {
         case JSONARRAY:
         case JSONOBJECT:
            return "application/json";
         case STRING:
            return "text/plain";
         case BLOB:
         default:
            return "application/octet-stream";
      }
   }
}
