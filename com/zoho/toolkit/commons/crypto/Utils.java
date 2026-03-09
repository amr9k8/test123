package com.zoho.toolkit.commons.crypto;

import java.security.SecureRandom;
import lombok.Generated;

final class Utils {
   private static final ThreadLocal<SecureRandom> RANDOM_THREAD_LOCAL = ThreadLocal.withInitial(SecureRandom::new);
   private static final char[] HEX = new char[]{'0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f'};

   public static char[] randomChars(int size) {
      SecureRandom random = RANDOM_THREAD_LOCAL.get();
      char[] chars = new char[size];

      for (int i = 0; i < size; i++) {
         chars[i] = (char)Math.abs(random.nextInt());
      }

      return chars;
   }

   public static byte[] randomBytes(int size) {
      SecureRandom random = RANDOM_THREAD_LOCAL.get();
      byte[] bytes = new byte[size];
      random.nextBytes(bytes);
      return bytes;
   }

   public static byte[] charsToBytes(char[] chars) {
      byte[] bytes = new byte[chars.length * 2];
      int j = 0;

      for (char v : chars) {
         bytes[j++] = (byte)(0xFF & v >> '\b');
         bytes[j++] = (byte)(255 & v);
      }

      return bytes;
   }

   public static char[] bytesToChars(byte[] bytes) {
      char[] chars = new char[bytes.length / 2];
      int i = 0;

      for (int j = 0; i < chars.length; i++) {
         int low = (255 & bytes[j++]) << 8;
         int high = 255 & bytes[j++];
         int value = low | high;
         chars[i] = (char)value;
      }

      return chars;
   }

   public static String BASE16_ENCODE(byte[] input) {
      char[] b16 = new char[input.length * 2];
      int i = 0;

      for (byte c : input) {
         int low = c & 15;
         int high = (c & 240) >> 4;
         b16[i++] = HEX[high];
         b16[i++] = HEX[low];
      }

      return new String(b16);
   }

   public static byte[] BASE16_DECODE(String b16str) {
      int len = b16str.length();
      byte[] out = new byte[len / 2];
      int j = 0;

      for (int i = 0; i < len; i += 2) {
         int c1 = INT(b16str.charAt(i));
         int c2 = INT(b16str.charAt(i + 1));
         int bt = c1 << 4 | c2;
         out[j++] = (byte)bt;
      }

      return out;
   }

   private static int INT(char c) {
      return Integer.decode("0x" + c);
   }

   @Generated
   private Utils() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
