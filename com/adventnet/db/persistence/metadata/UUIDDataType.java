package com.adventnet.db.persistence.metadata;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Function;
import com.adventnet.ds.query.Operation;
import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class UUIDDataType implements DataTypeMetaInfo {
   @Override
   public void validate(Object value, int maxLength, int precision) {
      this.validate(value);
   }

   @Override
   public void validate(Object value) {
      if (value != null) {
         if (value.getClass().isArray() && (value.getClass().getSimpleName().equals("String[]") || value.getClass().getSimpleName().equals("UUID[]"))) {
            int length = Array.getLength(value);

            for (int i = 0; i < length; i++) {
               this.validate(Array.get(value, i));
            }
         } else if (value instanceof String) {
            String str = String.valueOf(value);
            String pattern = "[0-9A-Fa-f]{8}-([0-9A-Fa-f]{4}-){3}[0-9A-Fa-f]{12}";
            if (!str.matches(pattern)) {
               throw new IllegalArgumentException("Value is not in UUID format");
            }

            UUID.fromString(str);
         } else {
            if (value instanceof Function) {
               throw new IllegalArgumentException("UUID is not supported for Functions");
            }

            if (value instanceof Operation) {
               throw new IllegalArgumentException("UUID is not supported for Operations");
            }

            if (value instanceof Column) {
               return;
            }

            if (!(value instanceof UUID)) {
               throw new IllegalArgumentException("The value for UUID type column should be of String type or UUID type");
            }
         }
      }
   }

   @Override
   public Object convert(String value) {
      return UUID.fromString(value);
   }

   @Override
   public void validateCriteriaInput(Column column, Object value, int comparator, boolean caseSensitive) {
      List<Integer> compList = new ArrayList<>();
      compList.add(0);
      compList.add(1);
      compList.add(14);
      compList.add(15);
      compList.add(8);
      compList.add(9);
      compList.add(4);
      compList.add(5);
      compList.add(6);
      compList.add(7);
      if (!compList.contains(comparator)) {
         throw new IllegalArgumentException("Comparator is not supported");
      } else if (column instanceof Function) {
         throw new IllegalArgumentException("UUID Column is not supported for Functions");
      } else if (column instanceof Operation) {
         throw new IllegalArgumentException("UUID Column is not supported for Operations");
      } else {
         this.validate(value);
      }
   }

   @Override
   public boolean matches(int comparator, Object lhsValue, Object rhsValue, boolean caseSensitive) {
      if (lhsValue == null) {
         throw new IllegalArgumentException("lhsValue should'nt be null");
      } else if (rhsValue == null) {
         throw new IllegalArgumentException("rhsValue should'nt be null");
      } else {
         UUID rhsVal = null;
         UUID startVal = null;
         UUID endVal = null;
         if (comparator != 14 && comparator != 15) {
            if (comparator != 9 && comparator != 8) {
               rhsVal = UUID.fromString(rhsValue.toString());
            } else if (!rhsValue.getClass().isArray()) {
               throw new IllegalArgumentException("rhsValue should be an array for comparator: " + comparator);
            }
         } else {
            if (!rhsValue.getClass().isArray()) {
               throw new IllegalArgumentException("rhsValue should be an array for comparator: " + comparator);
            }

            Object[] rhsVals = (Object[])rhsValue;
            startVal = UUID.fromString(rhsVals[0].toString());
            endVal = UUID.fromString(rhsVals[1].toString());
         }

         UUID lhsVal = UUID.fromString(lhsValue.toString());
         switch (comparator) {
            case 0:
               return lhsVal.compareTo(rhsVal) == 0;
            case 1:
               return lhsVal.compareTo(rhsVal) != 0;
            case 2:
            case 3:
            case 10:
            case 11:
            case 12:
            case 13:
            default:
               throw new IllegalArgumentException("For UUID ,matches is not supported for " + comparator);
            case 4:
               return lhsVal.compareTo(rhsVal) == 1 || lhsVal.compareTo(rhsVal) == 0;
            case 5:
               return lhsVal.compareTo(rhsVal) == 1;
            case 6:
               return lhsVal.compareTo(rhsVal) == -1 || lhsVal.compareTo(rhsVal) == 0;
            case 7:
               return lhsVal.compareTo(rhsVal) == -1;
            case 8:
               for (Object rhsObjectx : (Object[])rhsValue) {
                  if (UUID.fromString(rhsObjectx.toString()).compareTo(lhsVal) == 0) {
                     return true;
                  }
               }

               return false;
            case 9:
               for (Object rhsObject : (Object[])rhsValue) {
                  if (UUID.fromString(rhsObject.toString()).compareTo(lhsVal) == 0) {
                     return false;
                  }
               }

               return true;
            case 14:
               if (lhsVal.compareTo(startVal) == 0 && lhsVal.compareTo(endVal) == -1) {
                  return true;
               } else if (lhsVal.compareTo(startVal) == 1 && lhsVal.compareTo(endVal) == -1) {
                  return true;
               } else {
                  if (lhsVal.compareTo(startVal) == 1 && lhsVal.compareTo(endVal) == 0) {
                     return true;
                  }

                  return false;
               }
            case 15:
               return lhsVal.compareTo(startVal) == 1 && lhsVal.compareTo(endVal) == 1
                  ? true
                  : lhsVal.compareTo(startVal) == -1 && lhsVal.compareTo(endVal) == -1;
         }
      }
   }

   @Override
   public boolean isEncrypted() {
      return true;
   }

   @Override
   public boolean processInput() {
      return true;
   }

   @Override
   public boolean processCheckConstraint() {
      return false;
   }

   @Override
   public int getMaxLength(int maxLength) {
      return maxLength;
   }

   @Override
   public int getPrecision(int precision) {
      return precision;
   }

   @Override
   public boolean matches(int comparator, Object lhsValue, Object rhsValue) {
      return false;
   }

   @Override
   public void validateAllowedValues(AllowedValues allowedValue) {
      throw new IllegalArgumentException("Allowed Values are not supported for column type UUID");
   }

   @Override
   public void validateValueForAllowedValues(AllowedValues allowedValue, Object value) {
      throw new IllegalArgumentException("Allowed Values are not supported for column type UUID");
   }

   @Override
   public Object getValueHolder() {
      return null;
   }

   @Override
   public boolean isReferenceable() {
      return true;
   }

   @Override
   public List<String> referenceableTypes() {
      return null;
   }

   @Override
   public boolean isPartialIndexSupported() {
      return false;
   }

   @Override
   public Object[] createDataTypeArray(int length) {
      return new UUID[length];
   }
}
