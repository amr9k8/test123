package com.adventnet.db.persistence.metadata;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.QueryConstants;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.internal.AppResources;
import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CharDataTypeMetaInfo implements DataTypeMetaInfo {
   private static final Logger OUT = Logger.getLogger(CharDataTypeMetaInfo.class.getName());

   @Override
   public void validate(Object value) {
   }

   @Override
   public void validate(Object value, int maxLength, int precision) throws DataAccessException {
      if (value instanceof String) {
         String val = (String)value;
         if (maxLength != -1 && val.length() > maxLength && (AppResources.VALIDATE_TEXTCOLUMN_MAXLENGTH || maxLength > 0 && maxLength < 256)) {
            DataAccessException dataAccessException = new DataAccessException(
               "The size of the value ["
                  + value
                  + "] of the column specified in the row is more than the maxLength ["
                  + new Integer(maxLength)
                  + "] of the column."
            );
            throw dataAccessException;
         }
      }

      if (!(value instanceof String)) {
         OUT.log(
            Level.WARNING,
            "The column is given a value that is instance of {2} that contradicts with CHAR specified in the data-dictionary",
            new Object[]{value.getClass().getName()}
         );
      }
   }

   @Override
   public Object convert(String value) {
      return value;
   }

   @Override
   public void validateCriteriaInput(Column column, Object value, int comparator, boolean caseSensitive) {
      if (value instanceof Column) {
         Column valueColumn = (Column)value;
         String valueDataType = valueColumn.getDataType();
         String columnDataType = column.getDataType();
         if (value instanceof DerivedColumn) {
            DerivedColumn dc = (DerivedColumn)value;
            SelectQuery query = (SelectQuery)dc.getSubQuery();
            Column selectColumn = query.getSelectColumns().get(0);
            valueDataType = selectColumn.getDataType();
         }

         if (column instanceof DerivedColumn) {
            DerivedColumn dc = (DerivedColumn)column;
            SelectQuery query = (SelectQuery)dc.getSubQuery();
            Column selectColumn = query.getSelectColumns().get(0);
            columnDataType = selectColumn.getDataType();
         }

         if (!valueDataType.equals("CHAR") && !valueDataType.equals("ZCHAR") || !columnDataType.equals("CHAR") && !columnDataType.equals("ZCHAR")) {
            throw new IllegalArgumentException(
               "Both the Column :: " + column + " and valueColumn :: " + valueColumn + " should be of same type in the criteria"
            );
         }
      } else {
         if (comparator == 8 || comparator == 9) {
            if (!(value instanceof Object[])) {
               throw new IllegalArgumentException(
                  "The criteria value for a CHAR column with a IN/NOT_IN comparator should be of instance Object[]/String[], but here it is "
                     + value.getClass().getName()
               );
            }

            for (Object obj : (Object[])value) {
               if (!(obj instanceof String)) {
                  throw new IllegalArgumentException(
                     "The criteria value for a CHAR column with a IN/NOT_IN comparator can be of instance Object[], but should contain only String values. But here it is "
                        + (null != obj ? obj.getClass().getName() : null)
                  );
               }
            }
         }

         if (value != null && !(value instanceof String) && !(value instanceof Object[])) {
            throw new IllegalArgumentException(
               "Invalid input \"" + value.getClass().getCanonicalName() + "\" received, which cannot be compared for CHAR Column :: " + column
            );
         }
      }
   }

   @Override
   public Object transformValueForCriteriaQuery(Column column, Object value, int comparator, boolean caseSensitive) {
      if (value != null && !(value instanceof Column) && (comparator == 8 || comparator == 9)) {
         if (value instanceof String) {
            String str = (String)value;
            if (str.startsWith("${") && str.endsWith("}")) {
               return value;
            }

            if (str.startsWith("(") && str.endsWith(")")) {
               str = str.substring(1, str.length() - 1);
               StringTokenizer tok = new StringTokenizer(str, ",");
               String[] vals = new String[tok.countTokens()];
               int i = 0;

               while (tok.hasMoreTokens()) {
                  vals[i++] = tok.nextToken();
               }

               value = vals;
            }
         }

         try {
            Array.getLength(value);
         } catch (Exception var9) {
            throw new IllegalArgumentException("Value for IN/NOT_IN comparator is not an array", var9);
         }
      }

      return value;
   }

   @Override
   public Object transformValueForCriteriaMatches(Column column, Object value, int comparator, boolean caseSensitive) {
      if (comparator == 8 || comparator == 9) {
         if (value instanceof String) {
            String str = (String)value;
            if (str.startsWith("${") && str.endsWith("}")) {
               return value;
            }

            if (str.startsWith("(") && str.endsWith(")")) {
               str = str.substring(1, str.length() - 1);
               StringTokenizer tok = new StringTokenizer(str, ",");
               String[] vals = new String[tok.countTokens()];
               int i = 0;

               while (tok.hasMoreTokens()) {
                  vals[i++] = tok.nextToken();
               }

               value = vals;
            }
         }

         try {
            Array.getLength(value);
         } catch (Exception var9) {
            throw new IllegalArgumentException("Value for IN/NOT_IN comparator is not an array", var9);
         }

         if (!caseSensitive) {
            Object[] oldValues = (Object[])value;
            String[] newValues = new String[oldValues.length];

            for (int i = 0; i < oldValues.length; i++) {
               newValues[i] = ((String)oldValues[i]).toUpperCase(Locale.ENGLISH);
            }

            value = newValues;
         }
      }

      if (AppResources.TRANSFORM_VALUE_FOR_CASEINSENSITIVITY.equalsIgnoreCase("true") && !caseSensitive && comparator != 2 && comparator != 3) {
         if (value instanceof Object[]) {
            Object[] values = (Object[])value;
            String[] rhsValue = new String[values.length];

            for (int i = 0; i < values.length; i++) {
               if (values[i] != null) {
                  rhsValue[i] = values[i].toString().toUpperCase(Locale.ENGLISH);
               }
            }

            value = rhsValue;
         } else if (value instanceof String) {
            value = value.toString().toUpperCase(Locale.ENGLISH);
         }
      }

      return value;
   }

   @Override
   public boolean matches(int comparator, Object lhsValue, Object rhsValue, boolean caseSensitive) {
      if (!(rhsValue instanceof String) && (!(rhsValue instanceof Object[]) || !(lhsValue instanceof String))) {
         throw new IllegalArgumentException(
            "Criteria "
               + this
               + ". Unknown type "
               + rhsValue.getClass().getCanonicalName()
               + " received, which cannot be compared : "
               + lhsValue.getClass().getName()
         );
      } else {
         return this.matches((String)lhsValue, rhsValue, comparator, caseSensitive);
      }
   }

   private boolean matches(String mapValue, Object rhsValue, int comparator, boolean caseSensitive) {
      boolean result = false;
      if (14 != comparator && 15 != comparator && 8 != comparator && 9 != comparator && 2 != comparator && 3 != comparator && rhsValue instanceof Object[]) {
         throw new IllegalArgumentException("Criteria ObjectValue String[] received, cannot use with QueryConstants " + QueryConstants.getString(comparator));
      } else {
         switch (comparator) {
            case 0:
               if (caseSensitive) {
                  result = mapValue.equals(rhsValue.toString());
               } else {
                  result = mapValue.equalsIgnoreCase(rhsValue.toString());
               }
               break;
            case 1:
               if (caseSensitive) {
                  result = !mapValue.equals(rhsValue.toString());
               } else {
                  result = !mapValue.equalsIgnoreCase(rhsValue.toString());
               }
            case 2:
            case 3:
            default:
               break;
            case 4:
               if (caseSensitive) {
                  result = mapValue.compareTo(String.valueOf(rhsValue)) >= 0;
               } else if (AppResources.TRANSFORM_VALUE_FOR_CASEINSENSITIVITY.equalsIgnoreCase("false")) {
                  result = mapValue.toUpperCase(Locale.ENGLISH).compareTo(String.valueOf(rhsValue).toUpperCase(Locale.ENGLISH)) >= 0;
               } else {
                  result = mapValue.toUpperCase(Locale.ENGLISH).compareTo(String.valueOf(rhsValue)) >= 0;
               }
               break;
            case 5:
               if (caseSensitive) {
                  result = mapValue.compareTo(String.valueOf(rhsValue)) > 0;
               } else if (AppResources.TRANSFORM_VALUE_FOR_CASEINSENSITIVITY.equalsIgnoreCase("false")) {
                  result = mapValue.toUpperCase(Locale.ENGLISH).compareTo(String.valueOf(rhsValue).toUpperCase(Locale.ENGLISH)) > 0;
               } else {
                  result = mapValue.toUpperCase(Locale.ENGLISH).compareTo(String.valueOf(rhsValue)) > 0;
               }
               break;
            case 6:
               if (caseSensitive) {
                  result = mapValue.compareTo(String.valueOf(rhsValue)) <= 0;
               } else if (AppResources.TRANSFORM_VALUE_FOR_CASEINSENSITIVITY.equalsIgnoreCase("false")) {
                  result = mapValue.toUpperCase(Locale.ENGLISH).compareTo(String.valueOf(rhsValue).toUpperCase(Locale.ENGLISH)) <= 0;
               } else {
                  result = mapValue.toUpperCase(Locale.ENGLISH).compareTo(String.valueOf(rhsValue)) <= 0;
               }
               break;
            case 7:
               if (caseSensitive) {
                  result = mapValue.compareTo(String.valueOf(rhsValue)) < 0;
               } else if (AppResources.TRANSFORM_VALUE_FOR_CASEINSENSITIVITY.equalsIgnoreCase("false")) {
                  result = mapValue.toUpperCase(Locale.ENGLISH).compareTo(String.valueOf(rhsValue).toUpperCase(Locale.ENGLISH)) < 0;
               } else {
                  result = mapValue.toUpperCase(Locale.ENGLISH).compareTo(String.valueOf(rhsValue)) < 0;
               }
               break;
            case 8:
               if (caseSensitive) {
                  result = Arrays.asList((Object[])rhsValue).contains(mapValue);
               } else if (AppResources.TRANSFORM_VALUE_FOR_CASEINSENSITIVITY.equalsIgnoreCase("false")) {
                  result = this.checkForCaseInsensitiveIn((Object[])rhsValue, mapValue);
               } else {
                  result = Arrays.asList((Object[])rhsValue).contains(mapValue.toUpperCase(Locale.ENGLISH));
               }
               break;
            case 9:
               if (caseSensitive) {
                  result = !Arrays.asList((Object[])rhsValue).contains(mapValue);
               } else if (AppResources.TRANSFORM_VALUE_FOR_CASEINSENSITIVITY.equalsIgnoreCase("false")) {
                  result = !this.checkForCaseInsensitiveIn((Object[])rhsValue, mapValue);
               } else {
                  result = !Arrays.asList((Object[])rhsValue).contains(mapValue.toUpperCase(Locale.ENGLISH));
               }
               break;
            case 10:
               if (caseSensitive) {
                  result = mapValue.startsWith(rhsValue.toString());
               } else if (AppResources.TRANSFORM_VALUE_FOR_CASEINSENSITIVITY.equalsIgnoreCase("false")) {
                  result = mapValue.toUpperCase(Locale.ENGLISH).startsWith(rhsValue.toString().toUpperCase(Locale.ENGLISH));
               } else {
                  result = mapValue.toUpperCase(Locale.ENGLISH).startsWith(rhsValue.toString());
               }
               break;
            case 11:
               if (caseSensitive) {
                  result = mapValue.endsWith(rhsValue.toString());
               } else if (AppResources.TRANSFORM_VALUE_FOR_CASEINSENSITIVITY.equalsIgnoreCase("false")) {
                  result = mapValue.toUpperCase(Locale.ENGLISH).endsWith(rhsValue.toString().toUpperCase(Locale.ENGLISH));
               } else {
                  result = mapValue.toUpperCase(Locale.ENGLISH).endsWith(rhsValue.toString());
               }
               break;
            case 12:
               if (caseSensitive) {
                  result = mapValue.contains(rhsValue.toString());
               } else if (AppResources.TRANSFORM_VALUE_FOR_CASEINSENSITIVITY.equalsIgnoreCase("false")) {
                  result = mapValue.toUpperCase(Locale.ENGLISH).contains(rhsValue.toString().toUpperCase(Locale.ENGLISH));
               } else {
                  result = mapValue.toUpperCase(Locale.ENGLISH).contains(rhsValue.toString());
               }
               break;
            case 13:
               if (caseSensitive) {
                  result = !mapValue.contains(rhsValue.toString());
               } else if (AppResources.TRANSFORM_VALUE_FOR_CASEINSENSITIVITY.equalsIgnoreCase("false")) {
                  result = !mapValue.toUpperCase(Locale.ENGLISH).contains(rhsValue.toString().toUpperCase(Locale.ENGLISH));
               } else {
                  result = !mapValue.toUpperCase(Locale.ENGLISH).contains(rhsValue.toString());
               }
               break;
            case 14:
               if (caseSensitive) {
                  result = this.checkForBetween(mapValue, rhsValue, comparator, true);
               } else {
                  result = this.checkForBetween(mapValue, rhsValue, comparator, false);
               }
               break;
            case 15:
               if (caseSensitive) {
                  result = !this.checkForBetween(mapValue, rhsValue, comparator, true);
               } else {
                  result = !this.checkForBetween(mapValue, rhsValue, comparator, false);
               }
         }

         return result;
      }
   }

   private boolean checkForBetween(String mapValue, Object value, int comparator, boolean isCaseSensitive) {
      String[] criValue = (String[])value;
      if (criValue.length != 2) {
         throw new IllegalArgumentException(
            "QueryConstants " + QueryConstants.getString(comparator) + " received, Criteria ObjectValue Array should have only two values"
         );
      } else {
         Arrays.sort((Object[])criValue);
         if (isCaseSensitive) {
            if (criValue[0].compareTo(mapValue) <= 0 && criValue[1].compareTo(mapValue) >= 0) {
               return true;
            }
         } else if (criValue[0].compareToIgnoreCase(mapValue) <= 0 && criValue[1].compareToIgnoreCase(mapValue) >= 0) {
            return true;
         }

         return false;
      }
   }

   private boolean checkForCaseInsensitiveIn(Object[] value, String mapValue) {
      for (int i = 0; i < value.length; i++) {
         if (value[i].toString().equalsIgnoreCase(mapValue)) {
            return true;
         }
      }

      return false;
   }

   @Override
   public boolean processCheckConstraint() {
      return true;
   }

   @Override
   public int getMaxLength(int maxLength) {
      if (maxLength == 0) {
         maxLength = 50;
      }

      return maxLength;
   }

   @Override
   public boolean isReferenceable() {
      return true;
   }

   @Override
   public List<String> referenceableTypes() {
      List<String> types = new ArrayList<>();
      types.add("CHAR");
      types.add("NCHAR");
      return types;
   }

   @Override
   public boolean isPartialIndexSupported() {
      return true;
   }

   @Override
   public Object[] createDataTypeArray(int length) {
      return new String[length];
   }
}
