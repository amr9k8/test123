package com.adventnet.tools.prevalent;

import java.util.StringTokenizer;

public final class MacComp {
   private static char[] CONTS = new char[]{
      'a',
      'b',
      'c',
      'd',
      'e',
      'f',
      'g',
      'h',
      'i',
      'j',
      'k',
      '[',
      'm',
      'n',
      '{',
      'p',
      'q',
      'r',
      's',
      't',
      'u',
      'v',
      'w',
      'x',
      'y',
      'z',
      '}',
      '=',
      '2',
      '3',
      '4',
      '5',
      '6',
      '7',
      '8',
      '9',
      'A',
      'B',
      'C',
      'D',
      'E',
      'F',
      'G',
      'H',
      ']',
      'J',
      'K',
      'L',
      'M',
      'N',
      '#',
      'P',
      'Q',
      'R',
      'S',
      'T',
      'U',
      'V',
      'W',
      'X',
      'Y',
      'Z',
      '?',
      '@'
   };
   private static MacComp comp = null;

   private MacComp() {
   }

   public static MacComp getInstance() {
      if (comp == null) {
         comp = new MacComp();
      }

      return comp;
   }

   private void printASCII() {
      for (int i = 0; i < 128; i++) {
         if (i % 16 == 0) {
         }
      }
   }

   private String getTheReminder(String str) {
      int j = str.length();
      StringBuffer strBuff = new StringBuffer();

      for (int i = 0; i < j; i++) {
         int n = this.getPos(str.charAt(i));
         strBuff.append(n);
         strBuff.append("*");
      }

      return strBuff.toString();
   }

   private int getPos(char c) {
      return String.copyValueOf(CONTS).indexOf(c);
   }

   private long getLongValue(String str) {
      int size = str.length();
      int diff = 12 - size;
      if (diff > 0) {
      }

      long l = 0L;
      StringTokenizer st = new StringTokenizer(str, "*");

      for (int i = 0; st.hasMoreTokens() && i < size; i++) {
         String temp = st.nextToken();
         long templong = (long)Math.pow(64.0, 7 - i);
         l += templong * Long.parseLong(temp);
      }

      return l;
   }

   public String getTheFinalValue(String s) {
      String macVal = this.getTheReminder(s);
      long lval = this.getLongValue(macVal);
      return Long.toHexString(lval);
   }

   public String getTheStringForProcess(String s) {
      String themac = s;
      int len = s.length();
      StringBuffer buf = new StringBuffer();

      for (int i = 0; i < 12 - len; i++) {
         themac = "0" + themac;
      }

      int length = themac.length();

      for (int j = 0; j < length; j += 2) {
         buf.append(themac.substring(j, j + 2));
         buf.append(":");
      }

      return buf.toString().substring(0, 17);
   }

   public static String processString(String m) {
      StringTokenizer st = new StringTokenizer(m, ":");
      int[] i = new int[st.countTokens()];
      int j = 0;

      while (st.hasMoreTokens()) {
         String str = st.nextToken();

         try {
            i[j++] = Integer.parseInt(str, 16);
         } catch (Exception var9) {
            var9.printStackTrace();
         }
      }

      int val1 = i[0] + i[2] + i[4];
      int val2 = i[1] + i[3] + i[5];
      String val3 = val1 + ":" + val2;
      int val = i[0] + i[2] + i[4] - i[1] - i[3] - i[5];
      if (val < 0) {
         val = Math.abs(val);
      }

      if (val > 255) {
         val /= 3;
      }

      return Integer.toHexString(val);
   }
}
