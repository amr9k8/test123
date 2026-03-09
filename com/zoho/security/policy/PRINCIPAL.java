package com.zoho.security.policy;

import com.zoho.waf.util.StringUtil;
import java.util.logging.Level;
import java.util.logging.Logger;

public enum PRINCIPAL {
   USER("user"),
   PORTAL_USER("puser"),
   ROLE("role"),
   GROUP("group");

   private static final Logger LOGGER = Logger.getLogger(PRINCIPAL.class.getName());
   private String value = null;

   private PRINCIPAL(String value) {
      this.value = value;
   }

   public String getValue() {
      return this.value;
   }

   public static PRINCIPAL valueOfString(String value) {
      PRINCIPAL requested = null;

      try {
         requested = valueOf(StringUtil.toUpperCase(value));
      } catch (IllegalArgumentException var4) {
         LOGGER.log(Level.WARNING, "Invalid principal value : {0}", value);
      }

      if (requested == null) {
         byte var3 = -1;
         switch (value.hashCode()) {
            case 107033659:
               if (value.equals("puser")) {
                  var3 = 0;
               }
            default:
               switch (var3) {
                  case 0:
                     return PORTAL_USER;
               }
         }
      }

      return requested;
   }
}
