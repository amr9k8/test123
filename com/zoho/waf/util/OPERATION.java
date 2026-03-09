package com.zoho.waf.util;

import com.zoho.security.api.wrapper.PatternMatcherWrapper;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public enum OPERATION {
   EQUALS("=", 0),
   NOT_EQUALS("!=", 1),
   CONTAINS("contains", 2),
   STARTSWITH("startswith", 3),
   ENDSWITH("endswith", 4),
   NOT_CONTAINS("notcontains", 5),
   IN("in", 11),
   NOT_IN("notin", 12),
   REGEX_FIND("regex.find", 20),
   REGEX_MATCHES("regex.matches", 21),
   LESS_THAN("<", 50),
   GREATER_THAN(">", 51),
   LESS_THAN_OR_EQUAL("<=", 52),
   GREATER_THAN_OR_EQUAL(">=", 53),
   IS_NULL("is.null", 61);

   private static final Logger LOGGER = Logger.getLogger(OPERATION.class.getName());
   private String value = null;
   private int index = 0;

   private OPERATION(String value, int index) {
      this.value = value;
      this.index = index;
   }

   public String getValue() {
      return this.value;
   }

   public int getIndex() {
      return this.index;
   }

   public boolean matches(String input, String reference, PatternMatcherWrapper referenceAsPattern, List<String> list, long numericValue) {
      if (input == null) {
         return false;
      } else {
         long inputValue = -1L;
         if (numericValue != -1L) {
            inputValue = Long.parseLong(input);
         }

         switch (this) {
            case EQUALS:
               return input.equals(reference);
            case NOT_EQUALS:
               return !input.equals(reference);
            case CONTAINS:
               return input.contains(reference);
            case NOT_CONTAINS:
               return !input.contains(reference);
            case STARTSWITH:
               return input.startsWith(reference);
            case ENDSWITH:
               return input.endsWith(reference);
            case IN:
               return list.contains(input);
            case NOT_IN:
               return !list.contains(input);
            case REGEX_MATCHES:
               if (referenceAsPattern == null) {
                  return false;
               } else {
                  try {
                     return referenceAsPattern.matches(input);
                  } catch (Exception var11) {
                     LOGGER.log(
                        Level.WARNING,
                        "Exception occurred while matching regex.Pattern : {0}, Input : {1}, Message : {2}",
                        new Object[]{referenceAsPattern.getPattern(), input, var11.getMessage()}
                     );
                     return false;
                  }
               }
            case REGEX_FIND:
               if (referenceAsPattern == null) {
                  return false;
               } else {
                  try {
                     return referenceAsPattern.find(input);
                  } catch (Exception var10) {
                     LOGGER.log(
                        Level.WARNING,
                        "Exception occurred while finding regex.Pattern : {0}, Input : {1}, Message : {2}",
                        new Object[]{referenceAsPattern.getPattern(), input, var10.getMessage()}
                     );
                     return false;
                  }
               }
            case LESS_THAN:
               if (numericValue == -1L) {
                  return false;
               }

               return this.compare(inputValue, numericValue);
            case GREATER_THAN:
               if (numericValue == -1L) {
                  return false;
               }

               return this.compare(inputValue, numericValue);
            case LESS_THAN_OR_EQUAL:
               if (numericValue == -1L) {
                  return false;
               }

               return this.compare(inputValue, numericValue);
            case GREATER_THAN_OR_EQUAL:
               if (numericValue == -1L) {
                  return false;
               }

               return this.compare(inputValue, numericValue);
            default:
               return false;
         }
      }
   }

   public boolean matches(String input, String reference) {
      PatternMatcherWrapper operationAsPattern = null;
      if (this.equals(REGEX_FIND) || this.equals(REGEX_MATCHES)) {
         try {
            operationAsPattern = new PatternMatcherWrapper(reference, 5000, 1000000);
         } catch (Exception var5) {
            LOGGER.log(
               Level.SEVERE,
               "Execption occurred while creating and compiling the secure pattern. Pattern : {0}, Message : {1}",
               new Object[]{reference, var5.getMessage()}
            );
         }
      }

      return this.matches(input, reference, operationAsPattern, null, -1L);
   }

   public boolean compare(long input, long reference) {
      if (input == -1L) {
         return false;
      } else {
         switch (this) {
            case LESS_THAN:
               return input < reference;
            case GREATER_THAN:
               return input > reference;
            case LESS_THAN_OR_EQUAL:
               return input <= reference;
            case GREATER_THAN_OR_EQUAL:
               return input >= reference;
            default:
               return false;
         }
      }
   }

   public boolean isPatternBasedOperation() {
      return this.getIndex() > 19 && this.getIndex() < 30;
   }

   public boolean isListBasedOperation() {
      return this.getIndex() > 10 && this.getIndex() < 20;
   }

   public boolean isNumericalBased() {
      return this.getIndex() > 49 && this.getIndex() < 60;
   }

   public static OPERATION getOperation(int index) {
      if (index < 10) {
         switch (index) {
            case 0:
               return EQUALS;
            case 1:
               return NOT_EQUALS;
            case 2:
               return CONTAINS;
            case 3:
               return STARTSWITH;
            case 4:
               return ENDSWITH;
            case 5:
               return NOT_CONTAINS;
         }
      } else if (index > 10 && index < 20) {
         switch (index) {
            case 11:
               return IN;
            case 12:
               return NOT_IN;
         }
      } else if (index < 50) {
         switch (index) {
            case 20:
               return REGEX_FIND;
            case 21:
               return REGEX_MATCHES;
         }
      } else {
         switch (index) {
            case 50:
               return LESS_THAN;
            case 51:
               return GREATER_THAN;
            case 52:
               return LESS_THAN_OR_EQUAL;
            case 53:
               return GREATER_THAN_OR_EQUAL;
            case 54:
            case 55:
            case 56:
            case 57:
            case 58:
            case 59:
            case 60:
            default:
               break;
            case 61:
               return IS_NULL;
         }
      }

      return null;
   }

   // $VF: synthetic method
   private static OPERATION[] $values() {
      return new OPERATION[]{
         EQUALS,
         NOT_EQUALS,
         CONTAINS,
         STARTSWITH,
         ENDSWITH,
         NOT_CONTAINS,
         IN,
         NOT_IN,
         REGEX_FIND,
         REGEX_MATCHES,
         LESS_THAN,
         GREATER_THAN,
         LESS_THAN_OR_EQUAL,
         GREATER_THAN_OR_EQUAL,
         IS_NULL
      };
   }
}
