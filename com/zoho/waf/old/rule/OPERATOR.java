package com.zoho.waf.old.rule;

import com.zoho.waf.old.util.Range;
import com.zoho.waf.util.StringUtil;
import java.util.List;
import java.util.regex.Pattern;

public enum OPERATOR {
   CONTAINS("contains"),
   NOT_CONTAINS("not_contains", "!contains"),
   EQUALS("equals", "="),
   NOT_EQUALS("not_equals", "!="),
   STARTS_WITH("starts_with"),
   ENDS_WITH("ends_with"),
   RANGE("range"),
   GREATER_THAN("greater_than", ">"),
   LESS_THAN("less_than", "<"),
   GREATER_THAN_OR_EQUAL("greater_than_or_equal", ">="),
   LESS_THAN_OR_EQUAL("less_than_or_equal", "<="),
   HAS("has"),
   NOT_HAS("not_has", "!has"),
   IN("in"),
   NOT_IN("not_in_list", "!in"),
   BETWEEN("between"),
   NOT_BETWEEN("not_between", "!between"),
   REGEX_MATCHES("regex_matches", "@rx"),
   REGEX_FIND("regex_find"),
   SUBNET("subnet"),
   IS_INTERNAL("isInternal"),
   IS_TRUSTED("isTrusted");

   private String value;
   private String symbol;

   private OPERATOR(String value) {
      this.value = value;
      this.symbol = value;
   }

   private OPERATOR(String value, String symbol) {
      this.value = value;
      this.symbol = symbol;
   }

   public String getValue() {
      return this.value;
   }

   public String getSymbol() {
      return this.symbol;
   }

   public static OPERATOR getOperator(String name) {
      for (OPERATOR each : values()) {
         if (each.value.equals(name)) {
            return each;
         }
      }

      return null;
   }

   public boolean is(OPERATOR... ops) {
      for (OPERATOR each : ops) {
         if (each != null && each == this) {
            return true;
         }
      }

      return false;
   }

   public boolean compare(Object input, Object reference) {
      return this.compare(input, reference, false);
   }

   public boolean compare(Object input, Object reference, boolean insensitive) {
      if (input == null) {
         return this == NOT_HAS;
      } else if (this == HAS) {
         return true;
      } else if (reference instanceof List) {
         return this.checkInList((List)reference, input);
      } else if (input instanceof String) {
         return reference instanceof Pattern
            ? this.comparePattern((Pattern)reference, input.toString())
            : this.compareStrings(input.toString(), reference.toString(), insensitive);
      } else if (input instanceof Long || input instanceof Integer || input instanceof Short || input instanceof Float || input instanceof Double) {
         double inputValue = Double.parseDouble(input.toString());
         double referenceValue = Double.parseDouble(reference.toString());
         return this.compareNumbers(inputValue, referenceValue);
      } else if (input instanceof List) {
         List inputList = (List)input;
         return this.checkList(inputList, reference.toString());
      } else {
         switch (this) {
            case EQUALS:
               return input.equals(reference);
            case NOT_EQUALS:
               return !input.equals(reference);
            default:
               return this.compareStrings(input.toString(), reference.toString(), insensitive);
         }
      }
   }

   private boolean comparePattern(Pattern pattern, String input) {
      switch (this) {
         case REGEX_MATCHES:
            return pattern.matcher(input).matches();
         case REGEX_FIND:
            return pattern.matcher(input).find();
         default:
            return false;
      }
   }

   private boolean compareStrings(String input, String reference, boolean insensitive) {
      if (insensitive) {
         input = StringUtil.toLowerCase(input);
         reference = StringUtil.toLowerCase(reference);
      }

      switch (this) {
         case EQUALS:
            return input.equals(reference);
         case NOT_EQUALS:
            return !input.equals(reference);
         case REGEX_MATCHES:
         case REGEX_FIND:
         default:
            return false;
         case CONTAINS:
            return input.contains(reference);
         case NOT_CONTAINS:
            return !input.contains(reference);
         case STARTS_WITH:
            return input.startsWith(reference);
         case ENDS_WITH:
            return input.endsWith(reference);
      }
   }

   private boolean compareNumbers(double input, double reference) {
      switch (this) {
         case EQUALS:
            return input == reference;
         case NOT_EQUALS:
            return input != reference;
         case REGEX_MATCHES:
         case REGEX_FIND:
         case CONTAINS:
         case NOT_CONTAINS:
         case STARTS_WITH:
         case ENDS_WITH:
         default:
            return false;
         case LESS_THAN:
            return input < reference;
         case GREATER_THAN:
            return input > reference;
         case LESS_THAN_OR_EQUAL:
            return input <= reference;
         case GREATER_THAN_OR_EQUAL:
            return input >= reference;
      }
   }

   private boolean checkInList(List refList, Object input) {
      switch (this) {
         case EQUALS:
         case CONTAINS:
         case IN:
            return refList.contains(input);
         case NOT_EQUALS:
         case NOT_CONTAINS:
         case NOT_IN:
            return !refList.contains(input);
         case REGEX_MATCHES:
         case REGEX_FIND:
         case STARTS_WITH:
         case ENDS_WITH:
         case LESS_THAN:
         case GREATER_THAN:
         case LESS_THAN_OR_EQUAL:
         case GREATER_THAN_OR_EQUAL:
         default:
            for (Object value : refList) {
               boolean match = this.compare(input, value);
               if (match) {
                  return true;
               }
            }

            return false;
         case BETWEEN:
            return this.checkBetween(refList, input);
         case NOT_BETWEEN:
            return !this.checkBetween(refList, input);
      }
   }

   private boolean checkBetween(List refList, Object input) {
      Object fromObj = refList.get(0);
      Object toObj = refList.get(1);

      try {
         Double from = fromObj instanceof Double ? (Double)fromObj : Double.parseDouble(fromObj.toString());
         Double to = toObj instanceof Double ? (Double)toObj : Double.parseDouble(toObj.toString());
         Double in = input instanceof Double ? (Double)input : Double.parseDouble(input.toString());
         return from < in && in < to;
      } catch (Exception var8) {
         return false;
      }
   }

   private boolean checkList(List input, Object reference) {
      switch (this) {
         case EQUALS:
            return input.equals(reference);
         case NOT_EQUALS:
            return !input.equals(reference);
         case REGEX_MATCHES:
         case REGEX_FIND:
         default:
            return false;
         case CONTAINS:
            return input.contains(reference);
         case NOT_CONTAINS:
            return !input.contains(reference);
      }
   }

   public boolean checkRange(String input, Range range) {
      return range.contains(input);
   }

   // $VF: synthetic method
   private static OPERATOR[] $values() {
      return new OPERATOR[]{
         CONTAINS,
         NOT_CONTAINS,
         EQUALS,
         NOT_EQUALS,
         STARTS_WITH,
         ENDS_WITH,
         RANGE,
         GREATER_THAN,
         LESS_THAN,
         GREATER_THAN_OR_EQUAL,
         LESS_THAN_OR_EQUAL,
         HAS,
         NOT_HAS,
         IN,
         NOT_IN,
         BETWEEN,
         NOT_BETWEEN,
         REGEX_MATCHES,
         REGEX_FIND,
         SUBNET,
         IS_INTERNAL,
         IS_TRUSTED
      };
   }
}
