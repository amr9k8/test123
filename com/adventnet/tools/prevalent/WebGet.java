package com.adventnet.tools.prevalent;

public final class WebGet {
   private static WebGet wget = null;

   private WebGet() {
   }

   public static WebGet getInstance() {
      if (wget == null) {
         wget = new WebGet();
      }

      return wget;
   }

   public String getValues(String str, String t) {
      String d = null;
      String a = null;
      ProcessGet pget = ProcessGet.getInstance();
      if (t.equals("WEB")) {
         d = str.substring(16, 20);
         a = str.substring(8, 12);
      }

      d = new StringBuffer(pget.getStringValue(d)).reverse().toString();
      a = pget.getStringValue(a);
      return d + "," + a;
   }
}
