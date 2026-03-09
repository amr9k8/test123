package com.zoho.authentication.apache.httpclient;

public class NTLMEngineException extends Exception {
   private static final long serialVersionUID = 6027981323731768824L;
   private static final int FIRST_VALID_CHAR = 32;

   static String clean(String message) {
      char[] chars = message.toCharArray();
      int i = 0;

      while (i < chars.length && chars[i] >= ' ') {
         i++;
      }

      if (i == chars.length) {
         return message;
      } else {
         StringBuilder builder = new StringBuilder(chars.length * 2);

         for (int var6 = 0; var6 < chars.length; var6++) {
            char ch = chars[var6];
            if (ch < ' ') {
               builder.append("[0x");
               String hexString = Integer.toHexString(var6);
               if (hexString.length() == 1) {
                  builder.append("0");
               }

               builder.append(hexString);
               builder.append("]");
            } else {
               builder.append(ch);
            }
         }

         return builder.toString();
      }
   }

   public NTLMEngineException() {
   }

   public NTLMEngineException(String message) {
      super(clean(message));
   }

   public NTLMEngineException(String message, Throwable cause) {
      super(clean(message));
      this.initCause(cause);
   }
}
