package com.zoho.waf.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class NumericUtil {
   public static BigDecimal getPercent(long value, long reference) {
      BigDecimal countDecimal = new BigDecimal(value * 100L);
      BigDecimal limitDecimal = new BigDecimal(reference);
      return countDecimal.divide(limitDecimal, 2, RoundingMode.CEILING);
   }

   public static int getPercentAsInt(long value, long reference) {
      return getPercent(value, reference).intValue();
   }

   public static long gcd(long x, long y) {
      return y == 0L ? x : gcd(y, x % y);
   }

   public static long gcd(long[] array) {
      return gcd(array, array.length);
   }

   public static long gcd(long[] array, long length) {
      long result = array[0];

      for (int i = 1; i < length; i++) {
         result = gcd(result, array[i]);
      }

      return result;
   }
}
