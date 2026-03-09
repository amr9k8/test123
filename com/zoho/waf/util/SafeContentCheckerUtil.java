package com.zoho.waf.util;

public class SafeContentCheckerUtil {
   private static final char[] REPLACEMENT = new char[]{'�'};

   public static String getSafeString(String input) {
      SafeContentCheckerUtil.StringOutput buffer = new SafeContentCheckerUtil.StringOutput();
      if (isInvalid(input)) {
         filter(input.toCharArray(), 0, input.length(), buffer);
         input = buffer.toString();
      }

      return input;
   }

   private static boolean isInvalid(String value) {
      char[] ch = value.toCharArray();
      int i = 0;

      while (i < ch.length) {
         int c = Character.codePointAt(ch, i);
         if (isInvalid(c)) {
            return true;
         }

         i += Character.charCount(c);
      }

      return false;
   }

   protected static boolean isInvalid(int ch) {
      if (ch >= 32) {
         if (ch < 57344) {
            return ch > 55295;
         } else {
            return ch < 65536 ? ch > 65533 : ch > 1114111;
         }
      } else {
         return ch != 9 && ch != 10 && ch != 13;
      }
   }

   private static void filter(char[] ch, int start, int length, SafeContentCheckerUtil.StringOutput output) {
      int end = start + length;
      int i = start;

      while (i < end) {
         int c = Character.codePointAt(ch, i, end);
         int j = i + Character.charCount(c);
         if (isInvalid(c)) {
            if (i > start) {
               output.write(ch, start, i - start);
            }

            output.write(REPLACEMENT, 0, REPLACEMENT.length);
            start = j;
         }

         i = j;
      }

      output.write(ch, start, end - start);
   }

   public static class StringOutput {
      private final StringBuilder builder = new StringBuilder();

      public void write(char[] ch, int start, int length) {
         this.builder.append(ch, start, length);
      }

      @Override
      public String toString() {
         return this.builder.toString();
      }
   }
}
