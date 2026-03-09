package com.zoho.security.api;

import com.zoho.security.util.RangeUtil;
import java.util.HashMap;
import java.util.Map;

public final class Range<T extends Comparable<T>> {
   private final T lowerLimit;
   private final T upperLimit;
   private final String relationalOperator;
   private String rangeNotation;
   private static Map<Class<?>, String> classNameCache = new HashMap<>();

   private Range(T lowerLimit, T upperLimit, String relationalOperator) {
      this.lowerLimit = lowerLimit;
      this.upperLimit = upperLimit;
      this.relationalOperator = relationalOperator;
   }

   public static <T extends Comparable<T>> Range<?> createRange(T lowerLimit, T upperLimit, String relationalOperator) {
      return new Range(lowerLimit, upperLimit, relationalOperator);
   }

   public <T extends Comparable<T>> boolean contains(T value) {
      if (value == null) {
         return false;
      } else {
         String dataType = this.lowerLimit != null ? getSimpleClassName(this.lowerLimit.getClass()) : getSimpleClassName(this.upperLimit.getClass());
         if (!dataType.equals(getSimpleClassName(value.getClass()))) {
            value = RangeUtil.typeCastAsNumericType(value.toString(), dataType);
         }

         if (this.relationalOperator != null) {
            if (this.lowerLimit == null) {
               return "<".equals(this.relationalOperator) ? value.compareTo(this.upperLimit) < 0 : value.compareTo(this.upperLimit) <= 0;
            }

            if (this.upperLimit == null) {
               return ">".equals(this.relationalOperator) ? value.compareTo(this.lowerLimit) > 0 : value.compareTo(this.lowerLimit) >= 0;
            }
         }

         return value.compareTo(this.lowerLimit) >= 0 && value.compareTo(this.upperLimit) <= 0;
      }
   }

   public T getLowerLimit() {
      return this.lowerLimit;
   }

   public T getUpperLimit() {
      return this.upperLimit;
   }

   public String getRelationalOperator() {
      return this.relationalOperator;
   }

   public void setRangeNotation(String rangeNotation) {
      this.rangeNotation = rangeNotation;
   }

   public String getRangeNotation() {
      return this.rangeNotation;
   }

   @Override
   public String toString() {
      return "Range :: lowerLimit: \""
         + this.lowerLimit
         + "\", upperLimit: \""
         + this.upperLimit
         + "\", relationalOperator: \""
         + this.relationalOperator
         + "\".";
   }

   private static String getSimpleClassName(Class<?> clazz) {
      String simpleName = classNameCache.get(clazz);
      if (simpleName == null) {
         simpleName = clazz.getSimpleName();
         classNameCache.put(clazz, simpleName);
      }

      return simpleName;
   }
}
