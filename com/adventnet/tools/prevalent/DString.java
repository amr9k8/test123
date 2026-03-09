package com.adventnet.tools.prevalent;

public class DString {
   static final char[] b2c = new char[]{
      'A',
      'B',
      'C',
      'D',
      'E',
      'F',
      'G',
      'H',
      'I',
      'J',
      'K',
      'L',
      'M',
      'N',
      'O',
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
      'l',
      'm',
      'n',
      'o',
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
      '0',
      '1',
      '2',
      '3',
      '4',
      '5',
      '6',
      '7',
      '8',
      '9',
      '+',
      '/'
   };
   static final char pad = '=';
   static byte[] c2b = null;

   public static String decode(String s) {
      if (c2b == null) {
         c2b = new byte[256];
         byte b = 0;

         while (b < 64) {
            c2b[(byte)b2c[b]] = b++;
         }
      }

      byte[] nibble = new byte[4];
      char[] decode = new char[s.length()];
      int d = 0;
      int n = 0;

      for (int i = 0; i < s.length(); i++) {
         char c = s.charAt(i);
         nibble[n] = c2b[c];
         if (c == '=') {
            break;
         }

         switch (n) {
            case 0:
               n++;
               break;
            case 1: {
               byte b = (byte)(nibble[0] * 4 + nibble[1] / 16);
               decode[d++] = (char)b;
               n++;
               break;
            }
            case 2:
               byte var9 = (byte)((nibble[1] & 15) * 16 + nibble[2] / 4);
               decode[d++] = (char)var9;
               n++;
               break;
            default: {
               byte b = (byte)((nibble[2] & 3) * 64 + nibble[3]);
               decode[d++] = (char)b;
               n = 0;
            }
         }
      }

      return new String(decode, 0, d);
   }
}
