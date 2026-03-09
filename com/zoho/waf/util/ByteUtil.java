package com.zoho.waf.util;

import java.util.logging.Logger;

public class ByteUtil {
   private static final Logger LOGGER = Logger.getLogger(ByteUtil.class.getName());
   public static final int BYTES_256 = 256;
   public static final int ONE_KB = 1024;
   public static final int ONE_MB = 1048576;
   public static final long ONE_GB = 1073741824L;
   public static final int TWO_KB = 2048;
   public static final int EIGHT_KB = 8192;
   public static final int SIXTY_FOUR_KB = 65536;
   public static final int ONE_HUNDRED_KB = 102400;
   public static final int FIVE_ONE_TWO_KB = 524288;
   public static final int TWO_FIFTY_SIX_KB = 262144;
   public static final int ONE_TWENTY_EIGHT_KB = 131072;
   public static final int ONE_AND_HALF_MB = 1572864;
   public static final int TWO_MB = 2097152;
   public static final int TEN_MB = 10485760;
   public static final int TWENTY_FIVE_MB = 26214400;
   public static final int THIRTY_TWO_MB = 33554432;
   public static final int ONE_HUNDRED_MB = 104857600;
   public static final int FIVE_TWELVE_MB = 536870912;
   public static final long TWO_GB_IN_BYTES = 2147483648L;
   public static final int SIZE_OF_BYTE = 1;
   public static final int SIZE_OF_SHORT = 2;
   public static final int SIZE_OF_INT = 4;
   public static final int SIZE_OF_LONG = 8;
   public static final byte[] DUMMY_BYTE = new byte[0];

   public static boolean getBoolean(byte b) {
      return b != 0;
   }

   public static byte getByte(byte[] b) {
      return getByte(b, 0);
   }

   public static byte getByte(byte[] b, int index) {
      return b[index];
   }

   public static byte[] getByteArray(byte[] b, int index, int len) {
      byte[] newB = new byte[len];
      System.arraycopy(b, index, newB, 0, len);
      return newB;
   }

   public static byte[] getByteArrayStartingWithLength(byte[] b) {
      return getByteArrayStartingWithLength(b, 0);
   }

   public static byte[] getByteArrayStartingWithLength(byte[] b, int index) {
      return getByteArray(b, index + 4, getInt(b, index));
   }

   public static int getInt(byte[] b) throws Exception {
      return getInt(b, 0);
   }

   public static int getInt(byte[] b, int index) {
      return (b[index] & 0xFF) << 24 | (b[index + 1] & 0xFF) << 16 | (b[index + 2] & 0xFF) << 8 | b[index + 3] & 0xFF;
   }

   public static byte[] getIntAsByteArray(int value) {
      byte[] b = new byte[4];
      putInt(b, 0, value);
      return b;
   }

   public static long getLong(byte[] b) {
      return getLong(b, 0);
   }

   public static long getLong(byte[] b, int index) {
      return (long)b[index] << 56
         | (b[index + 1] & 255L) << 48
         | (b[index + 2] & 255L) << 40
         | (b[index + 3] & 255L) << 32
         | (b[index + 4] & 255L) << 24
         | (b[index + 5] & 255L) << 16
         | (b[index + 6] & 255L) << 8
         | b[index + 7] & 255L;
   }

   public static short getShort(byte[] b) {
      return getShort(b, 0);
   }

   public static short getShort(byte[] b, int index) {
      return (short)(b[index] << 8 | b[index + 1] & 255);
   }

   public static String getString(byte[] b, int index, int len) {
      return new String(b, index, len);
   }

   public static String getStringStartingWithLength(byte[] b) {
      return getStringStartingWithLength(b, 0);
   }

   public static String getStringStartingWithLength(byte[] b, int index) {
      return getString(b, index + 4, getInt(b, index));
   }

   public static boolean isEmpty(byte[] bytes) {
      return bytes == null || bytes.length == 0;
   }

   public static boolean isJSON(byte[] msg) {
      return msg != null && msg.length > 0 ? isJSONByte(msg[0]) : false;
   }

   public static boolean isJSONByte(byte value) {
      return value == 123;
   }

   public static boolean isTrue(byte b) {
      return b == 1;
   }

   public static int putByte(byte[] b, int position, byte value) {
      b[position] = value;
      return position + 1;
   }

   public static int putByteArray(byte[] dest, int position, byte[] src) {
      System.arraycopy(src, 0, dest, position, src.length);
      return position + src.length;
   }

   public static int putByteArrayWithLength(byte[] dest, int position, byte[] src) {
      position = putInt(dest, position, src.length);
      System.arraycopy(src, 0, dest, position, src.length);
      return position + src.length;
   }

   public static int putInt(byte[] b, int position, int value) {
      for (int i = 24; i >= 0; i -= 8) {
         b[position] = (byte)(value >> i);
         position++;
      }

      return position;
   }

   public static int putLong(byte[] b, int position, long value) {
      for (int i = 56; i >= 0; i -= 8) {
         b[position] = (byte)(value >> i);
         position++;
      }

      return position;
   }

   public static int putShort(byte[] b, int position, int value) {
      for (int i = 8; i >= 0; i -= 8) {
         b[position] = (byte)(value >> i);
         position++;
      }

      return position;
   }

   public static int putString(byte[] b, int position, String value) {
      return putByteArray(b, position, value.getBytes());
   }

   public static int putStringWithLength(byte[] b, int position, String value) {
      position = putInt(b, position, value.length());
      return putByteArray(b, position, value.getBytes());
   }
}
