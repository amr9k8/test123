package com.adventnet.tools.prevalent;

public final class Heraldry {
   public static final char[] basis_32 = new char[]{
      'A',
      'c',
      'x',
      'D',
      '9',
      'p',
      'G',
      '3',
      'u',
      'J',
      'K',
      'l',
      'f',
      'd',
      'n',
      'Z',
      'Q',
      'R',
      'S',
      'T',
      'y',
      'V',
      '7',
      'X',
      'z',
      'P',
      'a',
      'b',
      '1',
      'N',
      'e',
      'M'
   };
   public static final char[] REM_MAP = new char[]{'a', 'e', '5', 'z'};

   private Heraldry() {
   }

   public static String getString(String ss) {
      int len = ss.length();
      String str = null;
      char[] ch = null;
      if (len < 5) {
         ch = new char[5];

         for (int i = 0; i < len; i++) {
            ch[i] = ss.charAt(i);
         }

         int rem = 5 - len;

         for (int i = 0; i < rem; i++) {
            ch[len] = REM_MAP[i];
            len++;
         }

         str = new String(ch);
      } else if (len % 5 != 0) {
         int j = len % 5;
         int rem = 5 - j;
         ch = new char[len + rem];

         for (int i = 0; i < len; i++) {
            ch[i] = ss.charAt(i);
         }

         for (int i = 0; i < rem; i++) {
            ch[len] = REM_MAP[i];
            len++;
         }

         str = new String(ch);
      } else {
         str = ss;
      }

      return getString(str.toCharArray());
   }

   public static String getString(char[] octetString) {
      int outIndex = 0;
      int i = 0;
      char[] out = new char[((octetString.length - 1) / 5 + 1) * 8];
      int len = octetString.length;

      while (i + 5 <= len) {
         char[] ch = new char[5];

         for (int k = 0; k < 5; k++) {
            ch[k] = octetString[i];
            i++;
         }

         char[] dd = base32encode(ch);

         for (int l = 0; l < 8; l++) {
            out[outIndex] = dd[l];
            outIndex++;
         }
      }

      return new String(out);
   }

   private static char[] base32encode(char[] buf) {
      return new char[]{
         basis_32[buf[0] >> 3],
         basis_32[(buf[0] & 7) << 2 | buf[1] >> 6],
         basis_32[(buf[1] & '?') >> 1],
         basis_32[(buf[1] & 1) << 4 | buf[2] >> 4],
         basis_32[(buf[2] & 15) << 1 | buf[3] >> 7],
         basis_32[(buf[3] & 127) >> 2],
         basis_32[(buf[3] & 3) << 3 | buf[4] >> 5],
         basis_32[buf[4] & 31]
      };
   }
}
