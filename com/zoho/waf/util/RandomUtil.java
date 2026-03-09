package com.zoho.waf.util;

import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.LongStream;

public class RandomUtil {
   public static int getSecondsRandom() {
      return ThreadLocalRandom.current().nextInt(59);
   }

   public static long getRandomOfLength(int length) {
      double min = Math.pow(10.0, length - 1);
      double rem = min * 9.0;
      double rand = ThreadLocalRandom.current().nextDouble();
      double val = min + rand * rem;
      return (long)val;
   }

   public static int nextInt(int bound) {
      return ThreadLocalRandom.current().nextInt(bound);
   }

   public static int nextInt() {
      return ThreadLocalRandom.current().nextInt();
   }

   public static LongStream nextLong(int streamSize, long upperBound, long lowerBound) {
      return ThreadLocalRandom.current().longs(streamSize, upperBound, lowerBound);
   }

   public static int getRandomNumber(int min, int max) {
      return ThreadLocalRandom.current().nextInt(max - min) + min;
   }

   public static String getRandomString() {
      double dd = ThreadLocalRandom.current().nextDouble();
      String rand = Double.toHexString(dd);
      return rand.substring(4, rand.length() - 2);
   }
}
