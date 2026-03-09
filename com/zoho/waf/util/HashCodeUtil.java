package com.zoho.waf.util;

public class HashCodeUtil {
   public static int hash(long v1, long v2) {
      return chain(hashCode(v1), v2);
   }

   public static int hash(long v1, long v2, long v3) {
      return chain(chain(chain(1, v1), v2), v3);
   }

   public static int hash(String v1, long v2) {
      return chain(chain(1, v1), v2);
   }

   public static int hash(String v1) {
      return chain(1, v1);
   }

   public static <E extends Enum<E>> int hash(Enum<E> v1) {
      return v1 != null ? v1.hashCode() : 0;
   }

   public static int hash(String v1, String v2) {
      return chain(chain(1, v1), v2);
   }

   public static int hash(String v1, long v2, long v3) {
      return chain(chain(chain(1, v1), v2), v3);
   }

   public static int hash(String v1, long v2, long v3, long v4) {
      return chain(chain(chain(chain(1, v1), v2), v3), v4);
   }

   public static int hash(String v1, long v2, String v3) {
      return chain(chain(chain(1, v1), v2), v3);
   }

   public static int hash(long v1, String v2, String v3) {
      return chain(chain(chain(1, v1), v2), v3);
   }

   public static int hash(String v1, String v2, String v3) {
      return chain(chain(chain(1, v1), v2), v3);
   }

   public static int hash(String v1, String v2, String v3, String v4) {
      return chain(chain(chain(chain(1, v1), v2), v3), v4);
   }

   public static int hash(String v1, String v2, String v3, String v4, String v5) {
      return chain(chain(chain(chain(chain(1, v1), v2), v3), v4), v5);
   }

   public static int hash(String v1, String v2, int v3) {
      return chain(chain(chain(1, v1), v2), v3);
   }

   public static int hash(String v1, String v2, long v3) {
      return chain(chain(chain(1, v1), v2), v3);
   }

   public static int hash(String v1, String v2, String v3, long v4) {
      return chain(chain(chain(chain(1, v1), v2), v3), v4);
   }

   public static int hash(String v1, String v2, String v3, int v4) {
      return chain(chain(chain(chain(1, v1), v2), v3), v4);
   }

   public static int hash(String v1, long v2, long v3, int v4) {
      return chain(chain(chain(chain(1, v1), v2), v3), v4);
   }

   public static int hash(String v1, long v2, long v3, String v4) {
      return chain(chain(chain(chain(1, v1), v2), v3), v4);
   }

   public static int hash(String v1, long v2, String v3, String v4) {
      return chain(chain(chain(chain(1, v1), v2), v3), v4);
   }

   public static int hash(String v1, String v2, String v3, int v4, long v5) {
      return chain(chain(chain(chain(chain(1, v1), v2), v3), v4), v5);
   }

   public static int hash(String v1, long v2, long v3, String v4, int v5) {
      return chain(chain(chain(chain(chain(1, v1), v2), v3), v4), v5);
   }

   public static int hash(String v1, long v2, String v3, String v4, String v5) {
      return chain(chain(chain(chain(chain(1, v1), v2), v3), v4), v5);
   }

   public static int hash(String v1, long v2, String v3, String v4, String v5, String v6) {
      return chain(chain(chain(chain(chain(chain(1, v1), v2), v3), v4), v5), v6);
   }

   public static int hash(
      long v1, String v2, String v3, String v4, String v5, String v6, String v7, String v8, String v9, String v10, String v11, int v12, int v13, int v14
   ) {
      return chain(
         chain(chain(chain(chain(chain(chain(chain(chain(chain(chain(chain(chain(chain(1, v1), v2), v3), v4), v5), v6), v7), v8), v9), v10), v11), v12), v13),
         v14
      );
   }

   public static int hash(String v1, long v2, String v3, int v4, String v5, String v6) {
      return chain(chain(chain(chain(chain(chain(1, v1), v2), v3), v4), v5), v6);
   }

   public static int hash(String v1, long v2, long v3, String v4, int v5, String v6) {
      return chain(chain(chain(chain(chain(chain(1, v1), v2), v3), v4), v5), v6);
   }

   public static int hash(int v1, int v2, int v3) {
      return chain(chain(chain(1, v1), v2), v3);
   }

   public static int hash(long v1, long v2, long v3, long v4, int v5, int v6) {
      return chain(chain(chain(chain(chain(chain(1, v1), v2), v3), v4), v5), v6);
   }

   public static int hash(String v1, long v2, long v3, long v4, int v5, String v6, int v7, String v8) {
      return chain(chain(chain(chain(chain(chain(chain(chain(1, v1), v2), v3), v4), v5), v6), v7), v8);
   }

   public static int hashCode(long value) {
      return (int)(value ^ value >>> 32);
   }

   private static int chain(int hash, String value) {
      return 31 * hash + (value == null ? 0 : value.hashCode());
   }

   private static int chain(int hash, long value) {
      return 31 * hash + hashCode(value);
   }

   private static int chain(int hash, int value) {
      return 31 * hash + value;
   }

   private static int chain(int hash, boolean value) {
      return 31 * hash + Boolean.hashCode(value);
   }

   private static int chain(int hash, double value) {
      return 31 * hash + Double.hashCode(value);
   }

   public static int hash(String v1, long v2, long v3, long v4, long v5, int v6, String v7, int v8, String v9) {
      return chain(chain(chain(chain(chain(chain(chain(chain(chain(1, v1), v2), v3), v4), v5), v6), v7), v8), v9);
   }

   public static int hash(long v1, long v2, long v3, int v4, long v5) {
      return chain(chain(chain(chain(chain(1, v1), v2), v3), v4), v5);
   }

   public static int hash(String v1, boolean v2, boolean v3, boolean v4, boolean v5) {
      return chain(chain(chain(chain(chain(1, v1), v2), v3), v4), v5);
   }

   public static int hash(int hash, boolean v1, boolean v2, boolean v3, boolean v4) {
      return chain(chain(chain(chain(hash, v1), v2), v3), v4);
   }

   public static int hash(int hash, String v1, boolean v2, boolean v3, boolean v4, boolean v5) {
      return chain(chain(chain(chain(chain(hash, v1), v2), v3), v4), v5);
   }

   public static int hash(double v1, double v2) {
      return chain(Double.hashCode(v1), v2);
   }

   public static int hash(String v1, String v2, String v3, int v4, int v5, String v6, int v7, int v8) {
      return chain(chain(chain(chain(chain(chain(chain(chain(chain(1, v1), v2), v3), v4), v5), v3), v7), v8), v6);
   }

   @Deprecated
   public static int hash(long... v) {
      if (v.length == 1) {
         return chain(1, v[0]);
      } else {
         int result = chain(1, v[0]);

         for (int i = 1; i < v.length; i++) {
            result = chain(result, v[i]);
         }

         return result;
      }
   }

   @Deprecated
   public static int hash(int... v) {
      if (v.length == 1) {
         return chain(1, v[0]);
      } else {
         int result = chain(1, v[0]);

         for (int i = 1; i < v.length; i++) {
            result = chain(result, v[i]);
         }

         return result;
      }
   }

   public static int hash(long v1, String v2) {
      return chain(chain(1, v1), v2);
   }

   public static int hashCode(Object value) {
      return value == null ? 0 : value.hashCode();
   }

   public static int hash(String v1, String v2, String v3, String v4, int v5) {
      return chain(hash(v2, v3, v4, v5), v1);
   }

   public static int hash(long v1, String v2, String v3, String v4, int v5, int v6, int v7, String v8, String v9, String v10, String v11, String v12) {
      return chain(chain(chain(chain(chain(chain(chain(chain(chain(chain(hash(v1, v2), v3), v4), v5), v6), v7), v8), v9), v10), v11), v12);
   }

   public static int hash(long v1, String v2, String v3, int v4, int v5, String v6, String v7, String v8, String v9, String v10, String v11, String v12) {
      return chain(chain(chain(chain(chain(chain(chain(chain(chain(chain(hash(v1, v2), v3), v4), v5), v6), v7), v8), v9), v10), v11), v12);
   }

   public static int hash(long v1, String v2, String v3, int v4, int v5, String v6, String v7, String v8, int v9) {
      return chain(chain(chain(chain(chain(chain(chain(hash(v1, v2), v3), v4), v5), v6), v7), v8), v9);
   }

   public static int hash(long v1, String v2, String v3, String v4, String v5, String v6, int v7, int v8, int v9) {
      return chain(chain(chain(chain(chain(chain(chain(hash(v1, v2), v3), v4), v5), v6), v7), v8), v9);
   }

   public static int hash(long v1, String v2, String v3, String v4, String v5, String v6, int v7, int v8, int v9, int v10) {
      return chain(chain(chain(chain(chain(chain(chain(chain(hash(v1, v2), v3), v4), v5), v6), v7), v8), v9), v10);
   }

   public static int hashCode(Object o1, Object o2) {
      return hash(o1 == null ? 0L : o1.hashCode(), o2 == null ? 0L : o2.hashCode());
   }

   public static int hashCode(Object o1, Object o2, Object o3) {
      return hash(o1 == null ? 0 : o1.hashCode(), o2 == null ? 0 : o2.hashCode(), o3 == null ? 0 : o3.hashCode());
   }

   public static int hash(String v1, String v2, String v3, String v4, String v5, String v6, long v7, long v8) {
      return chain(chain(chain(chain(chain(chain(chain(chain(1, v1), v2), v3), v4), v5), v6), v7), v8);
   }

   public static int hash(long v1, String v2, String v3, String v4, long v5, int v6, int v7) {
      return chain(chain(chain(chain(chain(chain(chain(1, v1), v2), v3), v4), v5), v6), v7);
   }
}
