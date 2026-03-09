package com.zoho.mickey;

import com.zoho.conf.Configuration;

public class MEHelper {
   private static boolean isReadOnly = Boolean.valueOf(Configuration.getString("readonly.mode"));

   public static boolean isServerReadOnly() {
      return isReadOnly;
   }
}
