package com.zoho.waf.util;

import com.zoho.waf.core.type.def.TypeDefinition;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class Range<T extends Comparable<T>> {
   private final T lowerLimit;
   private T upperLimit;
   private final String relationalOperator;
   private String rangeNotation;
   private static final Logger LOGGER = Logger.getLogger(Range.class.getName());

   public Range(T lowerLimit, T upperLimit, String relationalOperator) {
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
         try {
            String dataType = this.lowerLimit != null ? this.lowerLimit.getClass().getSimpleName() : this.upperLimit.getClass().getSimpleName();
            if (!dataType.equals(value.getClass().getSimpleName())) {
               try {
                  value = RangeUtil.typeCastAsNumericType(value.toString(), TypeDefinition.TYPE.valueOf(StringUtil.toUpperCase(dataType)));
               } catch (Exception var4) {
                  LOGGER.log(Level.SEVERE, "Exception ocurred : {0}", new Object[]{var4.getMessage()});
                  return false;
               }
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
         } catch (Exception var5) {
            LOGGER.log(Level.SEVERE, "Exception ocurred in RangeCheck :: ", (Throwable)var5);
            throw var5;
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

   public void setUpperLimit(T upperLimit) {
      this.upperLimit = upperLimit;
   }
}
