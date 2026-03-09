package com.zoho.toolkit.commons.byteunits;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.text.DecimalFormat;
import java.text.NumberFormat;
import lombok.Generated;

public final class DecimalByte {
   private static final long B = 1L;
   private static final long KB = 1000L;
   private static final long MB = 1000000L;
   private static final long GB = 1000000000L;
   private static final long TB = 1000000000000L;
   private static final long PB = 1000000000000000L;
   private static final String[] UNITS = new String[]{"B", "KB", "MB", "GB", "TB", "PB"};

   public static BigDecimal toBytes(long value, DecimalByteUnit byteUnit) {
      return toBytes(BigDecimal.valueOf(value), byteUnit);
   }

   public static BigDecimal toBytes(BigDecimal value, DecimalByteUnit byteUnit) {
      return DecimalByteUnit.BYTES == byteUnit ? value : value.multiply(convertToBigDecimal(byteUnit)).divide(BigDecimal.valueOf(1L));
   }

   public static BigDecimal toKiloBytes(long value, DecimalByteUnit byteUnit) {
      return toKiloBytes(BigDecimal.valueOf(value), byteUnit);
   }

   public static BigDecimal toKiloBytes(BigDecimal value, DecimalByteUnit byteUnit) {
      return DecimalByteUnit.KILOBYTES == byteUnit ? value : value.multiply(convertToBigDecimal(byteUnit)).divide(BigDecimal.valueOf(1000L));
   }

   public static BigDecimal toMegaBytes(long value, DecimalByteUnit byteUnit) {
      return toMegaBytes(BigDecimal.valueOf(value), byteUnit);
   }

   public static BigDecimal toMegaBytes(BigDecimal value, DecimalByteUnit byteUnit) {
      return DecimalByteUnit.MEGABYTES == byteUnit ? value : value.multiply(convertToBigDecimal(byteUnit)).divide(BigDecimal.valueOf(1000000L));
   }

   public static BigDecimal toGigaBytes(long value, DecimalByteUnit byteUnit) {
      return toGigaBytes(BigDecimal.valueOf(value), byteUnit);
   }

   public static BigDecimal toGigaBytes(BigDecimal value, DecimalByteUnit byteUnit) {
      return DecimalByteUnit.GIGABYTES == byteUnit ? value : value.multiply(convertToBigDecimal(byteUnit)).divide(BigDecimal.valueOf(1000000000L));
   }

   public static BigDecimal toTeraBytes(long value, DecimalByteUnit byteUnit) {
      return toTeraBytes(BigDecimal.valueOf(value), byteUnit);
   }

   public static BigDecimal toTeraBytes(BigDecimal value, DecimalByteUnit byteUnit) {
      return DecimalByteUnit.TERABYTES == byteUnit ? value : value.multiply(convertToBigDecimal(byteUnit)).divide(BigDecimal.valueOf(1000000000000L));
   }

   public static BigDecimal toPetaBytes(long value, DecimalByteUnit byteUnit) {
      return toPetaBytes(BigDecimal.valueOf(value), byteUnit);
   }

   public static BigDecimal toPetaBytes(BigDecimal value, DecimalByteUnit byteUnit) {
      return DecimalByteUnit.PETABYTES == byteUnit ? value : value.multiply(convertToBigDecimal(byteUnit)).divide(BigDecimal.valueOf(1000000000000000L));
   }

   private static BigDecimal convertToBigDecimal(DecimalByteUnit byteunit) {
      switch (byteunit) {
         case BYTES:
            return BigDecimal.valueOf(1L);
         case KILOBYTES:
            return BigDecimal.valueOf(1000L);
         case MEGABYTES:
            return BigDecimal.valueOf(1000000L);
         case GIGABYTES:
            return BigDecimal.valueOf(1000000000L);
         case TERABYTES:
            return BigDecimal.valueOf(1000000000000L);
         case PETABYTES:
            return BigDecimal.valueOf(1000000000000000L);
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
         for (count = bytes; count >= 1000.0 && unitIndex < UNITS.length - 1; unitIndex++) {
            count /= 1000.0;
         }

         return new DecimalFormat().format(count) + ' ' + UNITS[unitIndex];
      }
   }

   public static String format(BigDecimal bytes, DecimalByteUnit decimalByteUnit) {
      return format(bytes, new DecimalFormat(), decimalByteUnit);
   }

   public static String format(BigDecimal bytes, String pattern, DecimalByteUnit decimalByteUnit) {
      return format(bytes, new DecimalFormat(pattern), decimalByteUnit);
   }

   public static String format(BigDecimal bytes, NumberFormat format, DecimalByteUnit decimalByteUnit) {
      if (bytes.longValue() < 0L) {
         throw new IllegalArgumentException("byte value should not less than 0" + bytes);
      } else {
         return format.format(bytes) + ' ' + getDecimalByteUnit(decimalByteUnit);
      }
   }

   private static String getDecimalByteUnit(DecimalByteUnit decimalByteUnit) {
      switch (decimalByteUnit) {
         case BYTES:
            return "B";
         case KILOBYTES:
            return "KB";
         case MEGABYTES:
            return "MB";
         case GIGABYTES:
            return "GB";
         case TERABYTES:
            return "TB";
         case PETABYTES:
            return "PB";
         default:
            throw new IllegalArgumentException("Illegal byteunit used.");
      }
   }

   @Generated
   private DecimalByte() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
