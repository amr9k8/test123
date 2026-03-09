package com.adventnet.tools.prevalent;

public final class ProcessGet {
   private static ProcessGet pget = null;

   private ProcessGet() {
   }

   public static ProcessGet getInstance() {
      if (pget == null) {
         pget = new ProcessGet();
      }

      return pget;
   }

   public String getStringValue(String str) {
      String returnStr = EString.decode(str);
      return this.processString(returnStr).toString();
   }

   private StringBuffer processString(String str) {
      StringBuffer returnStrBuff = new StringBuffer();
      int i = 0;

      while (i < str.length()) {
         returnStrBuff.append((char)(~(~str.charAt(i++) - 5)));
      }

      return returnStrBuff;
   }
}
