package com.adventnet.tools.prevalent;

public final class AString {
   public static final char[] alphabet = new char[]{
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
      '+',
      '/'
   };

   private AString() {
   }

   public static String getString(String s) {
      return getString(s.getBytes());
   }

   public static String getString(byte[] octetString) {
      char[] out = new char[((octetString.length - 1) / 3 + 1) * 4];
      int outIndex = 0;
      int i = 0;

      while (i + 3 <= octetString.length) {
         int bits24 = (octetString[i++] & 255) << 16;
         bits24 |= (octetString[i++] & 255) << 8;
         bits24 |= (octetString[i++] & 255) << 0;
         int bits6 = (bits24 & 16515072) >> 18;
         out[outIndex++] = alphabet[bits6];
         bits6 = (bits24 & 258048) >> 12;
         out[outIndex++] = alphabet[bits6];
         bits6 = (bits24 & 4032) >> 6;
         out[outIndex++] = alphabet[bits6];
         bits6 = bits24 & 63;
         out[outIndex++] = alphabet[bits6];
      }

      if (octetString.length - i == 2) {
         int bits24 = (octetString[i] & 255) << 16;
         bits24 |= (octetString[i + 1] & 255) << 8;
         int bits6 = (bits24 & 16515072) >> 18;
         out[outIndex++] = alphabet[bits6];
         bits6 = (bits24 & 258048) >> 12;
         out[outIndex++] = alphabet[bits6];
         bits6 = (bits24 & 4032) >> 6;
         out[outIndex++] = alphabet[bits6];
         out[outIndex++] = '1';
      } else if (octetString.length - i == 1) {
         int bits24 = (octetString[i] & 255) << 16;
         int bits6 = (bits24 & 16515072) >> 18;
         out[outIndex++] = alphabet[bits6];
         bits6 = (bits24 & 258048) >> 12;
         out[outIndex++] = alphabet[bits6];
         out[outIndex++] = '1';
         out[outIndex++] = '1';
      }

      return new String(out);
   }
}
