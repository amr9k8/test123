package com.zoho.waf.old.util;

import com.zoho.waf.old.TYPE;
import com.zoho.waf.util.StringUtil;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class Range<T extends Comparable<T>> {
   private final T lowerLimit;
   private final T upperLimit;
   private final String relationalOperator;
   private String rangeNotation;
   private final String dataType;
   private static final Logger LOGGER = Logger.getLogger(Range.class.getName());

   public Range(T lowerLimit, T upperLimit, String relationalOperator) {
      this.lowerLimit = lowerLimit;
      this.upperLimit = upperLimit;
      this.relationalOperator = relationalOperator;
      this.dataType = lowerLimit != null ? lowerLimit.getClass().getSimpleName() : upperLimit.getClass().getSimpleName();
   }

   public static <T extends Comparable<T>> Range<?> createRange(T lowerLimit, T upperLimit, String relationalOperator) {
      return new Range(lowerLimit, upperLimit, relationalOperator);
   }

   public <T extends Comparable<T>> boolean contains(T value) {
      return this.contains(value, value.getClass().getSimpleName());
   }

   public <T extends Comparable<T>> boolean contains(T value, String valueDataType) {
      if (value == null) {
         return false;
      } else {
         try {
            if (!this.dataType.equals(valueDataType)) {
               value = RangeUtil.typeCastAsNumericType(value.toString(), TYPE.valueOf(StringUtil.toUpperCase(this.dataType)));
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
         } catch (Exception var4) {
            LOGGER.log(Level.SEVERE, "Exception ocurred in RangeCheck :: ", (Throwable)var4);
            throw var4;
         }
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
}
