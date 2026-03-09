package com.zoho.waf.util;

import com.zoho.waf.core.type.def.TypeDefinition;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Stack;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RangeUtil {
   public static final Pattern BOUND_PATTERN = Pattern.compile("(([+-]?\\d*\\.?\\d+)\\-([+-]?\\d*\\.?\\d+))");
   private static final Pattern CONDITIONAL_PATTERN = Pattern.compile("((<=|>=|<|>)?([+-]?\\d*\\.?\\d+))");
   private static final Logger LOGGER = Logger.getLogger(RangeUtil.class.getName());

   public static <T extends Comparable<T>> Range<?> createRange(String rangeStr, TypeDefinition.TYPE dataType) {
      Matcher m;
      if ((m = BOUND_PATTERN.matcher(rangeStr)).matches()) {
         T lowerLimit = typeCastAsNumericType(m.group(2), dataType);
         T upperLimit = typeCastAsNumericType(m.group(3), dataType);
         return Range.createRange(lowerLimit, upperLimit, null);
      } else {
         if ((m = CONDITIONAL_PATTERN.matcher(rangeStr)).matches()) {
            T lowerOrUpperLimit = typeCastAsNumericType(m.group(3), dataType);
            String relationalOperator = m.group(2);
            if (relationalOperator == null) {
               relationalOperator = "==";
            }

            if ("==".equals(relationalOperator)) {
               return Range.createRange(lowerOrUpperLimit, lowerOrUpperLimit, relationalOperator);
            }

            if ("<".equals(relationalOperator)) {
               return Range.createRange(null, lowerOrUpperLimit, relationalOperator);
            }

            if (">".equals(relationalOperator)) {
               return Range.createRange(lowerOrUpperLimit, null, relationalOperator);
            }

            if ("<=".equals(relationalOperator)) {
               return Range.createRange(null, lowerOrUpperLimit, relationalOperator);
            }

            if (">=".equals(relationalOperator)) {
               return Range.createRange(lowerOrUpperLimit, null, relationalOperator);
            }
         }

         return null;
      }
   }

   public static <T extends Comparable<T>> T typeCastAsNumericType(String value, TypeDefinition.TYPE dataType) {
      switch (dataType) {
         case BIGINT:
            return (T)(new BigInteger(value));
         case DOUBLE:
            return (T)Double.valueOf(value);
         case FLOAT:
            return (T)Float.valueOf(value);
         case INT:
            return (T)Integer.valueOf(value);
         case LONG:
            return (T)Long.valueOf(value);
         case SHORT:
            return (T)Short.valueOf(value);
         default:
            return null;
      }
   }

   public static Range createFixedRangeForInteger(String attributeName, String attributeValue, int defaultRangeExtension, boolean isMandatory) {
      if (WAFCommonUtil.isValid(attributeValue)) {
         Range tempRange = createRange(attributeValue, TypeDefinition.TYPE.INT);
         int expectedLowerLimit = isMandatory ? 1 : 0;
         int lowerLimitOfFixedRange = 0;
         int upperLimitOfFixedRange = 0;
         if (tempRange.getLowerLimit() == null) {
            upperLimitOfFixedRange = "<=".equals(tempRange.getRelationalOperator())
               ? (Integer)tempRange.getUpperLimit()
               : (Integer)tempRange.getUpperLimit() - 1;
            if (upperLimitOfFixedRange < expectedLowerLimit) {
               LOGGER.log(
                  Level.SEVERE,
                  " \"{0}\" = \"{1}\" is invalid , it should be <=X , (where X >= {2}) ",
                  new Object[]{attributeName, attributeValue, expectedLowerLimit}
               );
            }

            return defineStrictIntegerRange(attributeName, attributeValue, expectedLowerLimit, upperLimitOfFixedRange);
         } else if (tempRange.getUpperLimit() == null) {
            lowerLimitOfFixedRange = ">=".equals(tempRange.getRelationalOperator())
               ? (Integer)tempRange.getLowerLimit()
               : (Integer)tempRange.getLowerLimit() + 1;
            upperLimitOfFixedRange = lowerLimitOfFixedRange > Integer.MAX_VALUE - defaultRangeExtension
               ? Integer.MAX_VALUE
               : lowerLimitOfFixedRange + defaultRangeExtension;
            if (lowerLimitOfFixedRange < expectedLowerLimit) {
               LOGGER.log(
                  Level.SEVERE,
                  " \"{0}\" = \"{1}\" is invalid ,  it should be >=X , (where X>= {2}) ",
                  new Object[]{attributeName, attributeValue, expectedLowerLimit}
               );
            }

            return defineStrictIntegerRange(attributeName, attributeValue, lowerLimitOfFixedRange, upperLimitOfFixedRange);
         } else {
            lowerLimitOfFixedRange = (Integer)tempRange.getLowerLimit();
            upperLimitOfFixedRange = (Integer)tempRange.getUpperLimit();
            if (upperLimitOfFixedRange < 0
               || lowerLimitOfFixedRange < 0
               || upperLimitOfFixedRange < lowerLimitOfFixedRange
               || lowerLimitOfFixedRange < expectedLowerLimit) {
               LOGGER.log(
                  Level.SEVERE,
                  " \"{0}\" = \"{1}\" is invalid  , for a valid {0} = \"X-Y\"  (or)  {0} = \"X\" ,  X>= {2} and X < Y ",
                  new Object[]{attributeName, attributeValue, expectedLowerLimit}
               );
            }

            return tempRange;
         }
      } else {
         attributeValue = isMandatory ? "1-1" : "0-1";
         return createRange(attributeValue, TypeDefinition.TYPE.INT);
      }
   }

   private static Range defineStrictIntegerRange(String attributeName, String attributeValue, int minBoundary, int maxBoundary) {
      if (minBoundary < 0 || maxBoundary < 0) {
         LOGGER.log(
            Level.SEVERE,
            " \"{0}\" = \"{1}\" is invalid , Range is translated in the negative number range , it is an invalid configuration ",
            new Object[]{attributeName, attributeValue}
         );
      }

      return Range.createRange(minBoundary, maxBoundary, null);
   }

   public static List<Range<?>> removeOverlappingRange(List<Range<?>> rangeList) {
      if (rangeList.size() <= 0) {
         return null;
      } else {
         Stack<Range> stack = new Stack<>();
         Collections.sort(rangeList, new Comparator<Range>() {
            public int compare(Range i1, Range i2) {
               return (Integer)i1.getLowerLimit() - (Integer)i2.getLowerLimit();
            }

            // $VF: synthetic method
            // $VF: bridge method
            @Override
            public int compare(Object var1, Object var2) {
               return this.compare((Range)var1, (Range)var2);
            }
         });
         stack.push(rangeList.get(0));

         for (int i = 1; i < rangeList.size(); i++) {
            Range top = stack.peek();
            if ((Integer)top.getUpperLimit() < (Integer)rangeList.get(i).getLowerLimit()) {
               stack.push(rangeList.get(i));
            } else if ((Integer)top.getUpperLimit() < (Integer)rangeList.get(i).getUpperLimit()) {
               top.setUpperLimit(rangeList.get(i).getUpperLimit());
               stack.pop();
               stack.push(top);
            }
         }

         List<Range<?>> mergedList = new ArrayList<>();

         while (!stack.isEmpty()) {
            mergedList.add(stack.pop());
         }

         return mergedList;
      }
   }

   public static String convertRangeToString(List<Range<?>> ranges) {
      StringBuilder sb = new StringBuilder();

      for (Range range : ranges) {
         sb.append(range.getLowerLimit())
            .append(range.getRelationalOperator() != null ? range.getRelationalOperator() != null : "-")
            .append(range.getUpperLimit())
            .append(",");
      }

      return sb.substring(0, sb.length() - 1);
   }
}
