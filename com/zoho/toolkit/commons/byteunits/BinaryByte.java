package com.zoho.toolkit.commons.byteunits;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.text.DecimalFormat;
import java.text.NumberFormat;
import lombok.Generated;

public final class BinaryByte {
   private static final long B = 1L;
   private static final long KB = 1024L;
   private static final long MB = 1048576L;
   private static final long GB = 1073741824L;
   private static final long TB = 1099511627776L;
   private static final long PB = 1125899906842624L;
   private static final String[] UNITS = new String[]{"B", "KiB", "MiB", "GiB", "TiB", "PiB"};

   public static BigDecimal toBytes(long value, BinaryByteUnit byteUnit) {
      return toBytes(BigDecimal.valueOf(value), byteUnit);
   }

   public static BigDecimal toBytes(BigDecimal value, BinaryByteUnit byteUnit) {
      return BinaryByteUnit.BYTES == byteUnit ? value : value.multiply(convertToBigDecimal(byteUnit)).divide(BigDecimal.valueOf(1L));
   }

   public static BigDecimal toKibiBytes(long value, BinaryByteUnit byteUnit) {
      return toKibiBytes(BigDecimal.valueOf(value), byteUnit);
   }

   public static BigDecimal toKibiBytes(BigDecimal value, BinaryByteUnit byteUnit) {
      return BinaryByteUnit.KIBIBYTES == byteUnit ? value : value.multiply(convertToBigDecimal(byteUnit)).divide(BigDecimal.valueOf(1024L));
   }

   public static BigDecimal toMebiBytes(long value, BinaryByteUnit byteUnit) {
      return toMebiBytes(BigDecimal.valueOf(value), byteUnit);
   }

   public static BigDecimal toMebiBytes(BigDecimal value, BinaryByteUnit byteUnit) {
      return BinaryByteUnit.MEBIBYTES == byteUnit ? value : value.multiply(convertToBigDecimal(byteUnit)).divide(BigDecimal.valueOf(1048576L));
   }

   public static BigDecimal toGibiBytes(long value, BinaryByteUnit byteUnit) {
      return toGibiBytes(BigDecimal.valueOf(value), byteUnit);
   }

   public static BigDecimal toGibiBytes(BigDecimal value, BinaryByteUnit byteUnit) {
      return BinaryByteUnit.GIBIBYTES == byteUnit ? value : value.multiply(convertToBigDecimal(byteUnit)).divide(BigDecimal.valueOf(1073741824L));
   }

   public static BigDecimal toTebiBytes(long value, BinaryByteUnit byteUnit) {
      return toTebiBytes(BigDecimal.valueOf(value), byteUnit);
   }

   public static BigDecimal toTebiBytes(BigDecimal value, BinaryByteUnit byteUnit) {
      return BinaryByteUnit.TEBIBYTES == byteUnit ? value : value.multiply(convertToBigDecimal(byteUnit)).divide(BigDecimal.valueOf(1099511627776L));
   }

   public static BigDecimal toPebiBytes(long value, BinaryByteUnit byteUnit) {
      return toPebiBytes(BigDecimal.valueOf(value), byteUnit);
   }

   public static BigDecimal toPebiBytes(BigDecimal value, BinaryByteUnit byteUnit) {
      return BinaryByteUnit.PEBIBYTES == byteUnit ? value : value.multiply(convertToBigDecimal(byteUnit)).divide(BigDecimal.valueOf(1125899906842624L));
   }

   private static BigDecimal convertToBigDecimal(BinaryByteUnit byteunit) {
      switch (byteunit) {
         case BYTES:
            return BigDecimal.valueOf(1L);
         case KIBIBYTES:
            return BigDecimal.valueOf(1024L);
         case MEBIBYTES:
            return BigDecimal.valueOf(1048576L);
         case GIBIBYTES:
            return BigDecimal.valueOf(1073741824L);
         case TEBIBYTES:
            return BigDecimal.valueOf(1099511627776L);
         case PEBIBYTES:
            return BigDecimal.valueOf(1125899906842624L);
         default:
            throw new IllegalStateException("Unexpected value: " + byteunit);
      }
   }

   public static String bytesToPrettyString(BigDecimal bytes) {
      return format(bytes.longValue());
   }

   public static String bytesToPrettyString(BigInteger bytes) {
      return format(bytes.longValue());
   }

   public static String bytesToPrettyString(double bytes) {
      return format((long)bytes);
   }

   public static String bytesToPrettyString(long bytes) {
      return format(bytes);
   }

   public static String format(long bytes) {
      if (bytes < 0L) {
         throw new IllegalArgumentException("bytes < 0: " + bytes);
      } else {
         int unitIndex = 0;

         double count;
         for (count = bytes; count >= 1024.0 && unitIndex < UNITS.length - 1; unitIndex++) {
            count /= 1024.0;
         }

         return new DecimalFormat().format(count) + ' ' + UNITS[unitIndex];
      }
   }

   public static String format(BigDecimal bytes, BinaryByteUnit binaryByteUnit) {
      return format(bytes, new DecimalFormat(), binaryByteUnit);
   }

   public static String format(BigDecimal bytes, String pattern, BinaryByteUnit binaryByteUnit) {
      return format(bytes, new DecimalFormat(pattern), binaryByteUnit);
   }

   public static String format(BigDecimal bytes, NumberFormat format, BinaryByteUnit binaryByteUnit) {
      if (bytes.longValue() < 0L) {
         throw new IllegalArgumentException("byte value should not less than 0" + bytes);
      } else {
         return format.format(bytes) + ' ' + getBinaryByteUnit(binaryByteUnit);
      }
   }

   private static String getBinaryByteUnit(BinaryByteUnit binaryByteUnit) {
      switch (binaryByteUnit) {
         case BYTES:
            return "B";
         case KIBIBYTES:
            return "KiB";
         case MEBIBYTES:
            return "MiB";
         case GIBIBYTES:
            return "GiB";
         case TEBIBYTES:
            return "TiB";
         case PEBIBYTES:
            return "PiB";
         default:
            throw new IllegalArgumentException("Illegal byteunit used.");
      }
   }

   @Generated
   private BinaryByte() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
