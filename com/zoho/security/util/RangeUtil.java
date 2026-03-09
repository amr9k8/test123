package com.zoho.security.util;

import com.adventnet.iam.security.IAMSecurityException;
import com.adventnet.iam.security.SecurityRequestWrapper;
import com.adventnet.iam.security.SecurityUtil;
import com.zoho.security.api.Range;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RangeUtil {
   private static final Pattern BOUND_PATTERN = Pattern.compile("(([+-]?\\d*\\.?\\d+)\\-([+-]?\\d*\\.?\\d+))");
   private static final Pattern CONDITIONAL_PATTERN = Pattern.compile("((<=|>=|<|>)?([+-]?\\d*\\.?\\d+))");
   private static final Logger LOGGER = Logger.getLogger(SecurityRequestWrapper.class.getName());

   public static <T extends Comparable<T>> Range<?> createRange(String rangeStr, String dataType) throws IAMSecurityException {
      rangeStr = rangeStr.trim();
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

         throw new IAMSecurityException("Invalid Range configuration :: Unsupported format " + rangeStr);
      }
   }

   public static <T extends Comparable<T>> T typeCastAsNumericType(String value, String dataType) {
      switch (dataType) {
         case "short":
         case "Short":
            return (T)Short.valueOf(value);
         case "int":
         case "Integer":
            return (T)Integer.valueOf(value);
         case "long":
         case "Long":
            return (T)Long.valueOf(value);
         case "float":
         case "Float":
            return (T)Float.valueOf(value);
         case "double":
         case "Double":
            return (T)Double.valueOf(value);
         default:
            throw new IAMSecurityException("Data type: \"" + dataType + "\" is not a numeric type. Range is only supported for numeric types");
      }
   }

   public static Range createFixedRangeForInteger(String attributeName, String attributeValue, int defaultRangeExtension, boolean isMandatory) {
      if (SecurityUtil.isValid(attributeValue)) {
         Range tempRange = createRange(attributeValue, "int");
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
               throw new IAMSecurityException("INVALID_CONFIGURATION");
            } else {
               return defineStrictIntegerRange(attributeName, attributeValue, expectedLowerLimit, upperLimitOfFixedRange);
            }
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
               throw new IAMSecurityException("INVALID_CONFIGURATION");
            } else {
               return defineStrictIntegerRange(attributeName, attributeValue, lowerLimitOfFixedRange, upperLimitOfFixedRange);
            }
         } else {
            lowerLimitOfFixedRange = (Integer)tempRange.getLowerLimit();
            upperLimitOfFixedRange = (Integer)tempRange.getUpperLimit();
            if (upperLimitOfFixedRange >= 0
               && lowerLimitOfFixedRange >= 0
               && upperLimitOfFixedRange >= lowerLimitOfFixedRange
               && lowerLimitOfFixedRange >= expectedLowerLimit) {
               return tempRange;
            } else {
               LOGGER.log(
                  Level.SEVERE,
                  " \"{0}\" = \"{1}\" is invalid  , for a valid {0} = \"X-Y\"  (or)  {0} = \"X\" ,  X>= {2} and X < Y ",
                  new Object[]{attributeName, attributeValue, expectedLowerLimit}
               );
               throw new IAMSecurityException("INVALID_CONFIGURATION");
            }
         }
      } else {
         attributeValue = isMandatory ? "1-1" : "0-1";
         return createRange(attributeValue, "int");
      }
   }

   private static Range defineStrictIntegerRange(String attributeName, String attributeValue, int minBoundary, int maxBoundary) {
      if (minBoundary >= 0 && maxBoundary >= 0) {
         return Range.createRange(minBoundary, maxBoundary, null);
      } else {
         LOGGER.log(
            Level.SEVERE,
            " \"{0}\" = \"{1}\" is invalid , Range is translated in the negative number range , it is an invalid configuration ",
            new Object[]{attributeName, attributeValue}
         );
         throw new IAMSecurityException("INVALID_CONFIGURATION");
      }
   }
}
