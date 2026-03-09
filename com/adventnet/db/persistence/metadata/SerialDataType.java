package com.adventnet.db.persistence.metadata;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.InsertQueryImpl;
import com.adventnet.ds.query.QueryConstants;
import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.List;

public class SerialDataType implements DataTypeMetaInfo {
   @Override
   public Object convert(String value) {
      return value == null ? null : Long.valueOf(value.toString());
   }

   @Override
   public void validateCriteriaInput(Column column, Object value, int comparator, boolean caseSensitive) {
      if (null != value) {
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
            throw new IllegalArgumentException("Comparator " + comparator + " is not supported for SERIAL datatype.");
         } else if (value != QueryConstants.PREPARED_STMT_CONST) {
            if (value.getClass().isArray()) {
               int length = Array.getLength(value);

               for (int i = 0; i < length; i++) {
                  this.validate(Array.get(value, i));
               }
            } else {
               this.validateValue(value);
            }
         }
      }
   }

   public void validateValue(Object value) {
      if (!(value instanceof Column)) {
         if (!(value instanceof Long) && !(value instanceof Integer)) {
            try {
               Long.valueOf(value.toString());
            } catch (Exception var3) {
               throw new IllegalArgumentException("Unable to convert given value " + value + " to long type.");
            }
         }
      }
   }

   @Override
   public boolean matches(int comparator, Object lhsValue, Object rhsValue, boolean caseSensitive) {
      if (lhsValue == null) {
         throw new IllegalArgumentException("lhsValue shouldn't be null");
      } else if (rhsValue == null) {
         throw new IllegalArgumentException("rhsValue shouldn't be null");
      } else {
         long rhsVal = 0L;
         long startVal = 0L;
         long endVal = 0L;
         if (comparator != 14 && comparator != 15) {
            if (comparator != 9 && comparator != 8) {
               rhsVal = Long.valueOf(rhsValue.toString());
            } else if (!rhsValue.getClass().isArray()) {
               throw new IllegalArgumentException("rhsValue should be an array for comparator: " + comparator);
            }
         } else {
            if (!rhsValue.getClass().isArray()) {
               throw new IllegalArgumentException("rhsValue should be an array for comparator: " + comparator);
            }

            Object[] rhsVals = (Object[])rhsValue;
            startVal = Long.valueOf(rhsVals[0].toString());
            endVal = Long.valueOf(rhsVals[1].toString());
         }

         long lhsVal = Long.valueOf(lhsValue.toString());
         switch (comparator) {
            case 0:
               return lhsVal == rhsVal;
            case 1:
               return lhsVal != rhsVal;
            case 2:
            case 3:
            case 10:
            case 11:
            case 12:
            case 13:
            default:
               throw new IllegalArgumentException("For SERIAL ,matches is not supported for " + comparator);
            case 4:
               return lhsVal >= rhsVal;
            case 5:
               return lhsVal > rhsVal;
            case 6:
               return lhsVal <= rhsVal;
            case 7:
               return lhsVal < rhsVal;
            case 8:
               for (Object rhsObjectx : (Object[])rhsValue) {
                  if (Long.valueOf(rhsObjectx.toString()) == lhsVal) {
                     return true;
                  }
               }

               return false;
            case 9:
               for (Object rhsObject : (Object[])rhsValue) {
                  if (Long.valueOf(rhsObject.toString()) == lhsVal) {
                     return false;
                  }
               }

               return true;
            case 14:
               return startVal <= lhsVal && lhsVal <= endVal;
            case 15:
               return startVal > lhsVal || lhsVal > endVal;
         }
      }
   }

   @Override
   public boolean isEncrypted() {
      return false;
   }

   @Override
   public boolean processInput() {
      return false;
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
   public Object getValueHolder() {
      return new SerialDataType.SerialValueHolder();
   }

   @Override
   public List<String> referenceableTypes() {
      List<String> dataTypes = new ArrayList<>();
      dataTypes.add("BIGINT");
      return dataTypes;
   }

   @Override
   public void validate(Object value, int maxLength, int precision) {
      if (value != null && !(value instanceof SerialDataType.SerialValueHolder)) {
         throw new IllegalArgumentException("Values for SERIAL datatype column are autogenerated.So, values cannot be set.");
      }
   }

   @Override
   public void validateAllowedValues(AllowedValues allowedValue) {
      throw new IllegalArgumentException("Allowed values not supported for Serial DataType!");
   }

   @Override
   public void validateValueForAllowedValues(AllowedValues allowedValue, Object value) {
      throw new IllegalArgumentException("Allowed values not supported for Serial DataType!");
   }

   @Override
   public Object[] createDataTypeArray(int length) {
      return new Long[length];
   }

   @Override
   public void validateInsertQuery(InsertQueryImpl.Condition condition, Object value) {
      if (condition != null) {
         throw new IllegalArgumentException("On duplicate key consition is not supported for Serial datatype.");
      }
   }

   public class SerialValueHolder {
   }
}
