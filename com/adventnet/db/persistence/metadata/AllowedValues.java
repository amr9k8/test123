package com.adventnet.db.persistence.metadata;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.zoho.mickey.api.DataTypeUtil;
import java.io.ByteArrayInputStream;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class AllowedValues implements Serializable, Cloneable {
   private static final long serialVersionUID = -6035310617471402605L;
   private AllowedValues.avTypes avType = AllowedValues.avTypes.UNASSIGNED;
   private boolean isValid = false;
   private Object fromVal;
   private Object toVal;
   private String tableName = null;
   private String columnName = null;
   private String dataType = null;
   private int maxSize = 0;
   private List valueList = null;
   private String patternStr = null;
   private Pattern pattern = null;

   @Override
   public Object clone() throws CloneNotSupportedException {
      AllowedValues copy = (AllowedValues)super.clone();
      if (this.valueList != null) {
         copy.valueList = new ArrayList(this.valueList);
      }

      return copy;
   }

   public Object getFromVal() {
      return this.fromVal;
   }

   public void setFromVal(Object fromVal) {
      this.avType = AllowedValues.avTypes.RANGE;
      this.fromVal = fromVal;
   }

   public Object getToVal() {
      return this.toVal;
   }

   public void setToVal(Object toVal) {
      this.avType = AllowedValues.avTypes.RANGE;
      this.toVal = toVal;
   }

   void setTableName(String tableName) {
      this.tableName = tableName;
   }

   void setColumnName(String columnName) {
      this.columnName = columnName;
   }

   void setDataType(String dataType) {
      this.dataType = dataType;
   }

   void setMaxSize(int maxSize) {
      this.maxSize = maxSize;
   }

   public List getValueList() {
      return this.valueList;
   }

   public void addValue(Object value) {
      if (this.avType != AllowedValues.avTypes.UNASSIGNED && this.avType != AllowedValues.avTypes.VALUES) {
         throw new IllegalArgumentException(
            "This AllowedValues object is of type [" + this.avType.name() + "] and hence addValue() method cannot be used on this object."
         );
      } else if (value == null) {
         throw new IllegalArgumentException("null cannot be an allowed value.");
      } else {
         if (this.valueList == null) {
            this.valueList = new ArrayList();
            this.avType = AllowedValues.avTypes.VALUES;
         }

         this.valueList.add(value);
         this.isValid = false;
      }
   }

   static void validateValueDataType(Object value, String dataType) {
      if (DataTypeUtil.isUDT(dataType)) {
         DataTypeManager.getDataTypeDefinition(dataType).getMeta().validate(value);
      } else {
         try {
            MetaDataUtil.validate(value, dataType);
         } catch (MetaDataException var3) {
            throw new IllegalArgumentException(
               "The given value \""
                  + value.toString()
                  + "\" is an instance of "
                  + value.getClass().getName()
                  + " and is not an value of \""
                  + dataType
                  + "\" dataType",
               var3
            );
         }
      }
   }

   void init() {
      if (this.dataType != null) {
         if (this.valueList != null) {
            for (int i = 0; i < this.valueList.size(); i++) {
               if ((this.dataType.equals("CHAR") || this.dataType.equals("NCHAR"))
                  && !(this.valueList.get(i) instanceof byte[])
                  && !(this.valueList.get(i) instanceof ByteArrayInputStream)) {
                  this.valueList.set(i, this.valueList.get(i).toString().toLowerCase(Locale.ENGLISH));
               } else if (this.valueList.get(i) instanceof String) {
                  try {
                     this.valueList.set(i, MetaDataUtil.convert((String)this.valueList.get(i), this.dataType));
                  } catch (MetaDataException var5) {
                     throw new IllegalArgumentException(var5.getMessage());
                  }
               }
            }
         } else if (this.fromVal != null || this.toVal != null) {
            if (this.fromVal != null && this.fromVal instanceof String) {
               try {
                  this.fromVal = MetaDataUtil.convert((String)this.fromVal, this.dataType);
               } catch (MetaDataException var4) {
                  throw new IllegalArgumentException(var4.getMessage());
               }
            }

            if (this.toVal != null && this.toVal instanceof String) {
               try {
                  this.toVal = MetaDataUtil.convert((String)this.toVal, this.dataType);
               } catch (MetaDataException var3) {
                  throw new IllegalArgumentException(var3.getMessage());
               }
            }
         }
      }
   }

   void validate() {
      if ((this.valueList == null || this.fromVal == null && this.toVal == null)
         && (this.valueList == null || this.pattern == null)
         && (this.fromVal == null && this.toVal == null || this.pattern == null)) {
         if (this.dataType == null) {
            throw new IllegalArgumentException("Set the dataType and then set AllowedValues");
         } else {
            try {
               if (this.dataType.equals("BLOB") || this.dataType.equals("SBLOB")) {
                  throw new IllegalArgumentException("Allowed-values not allowed for BLOB Types");
               } else if (DataTypeUtil.isEDT(this.dataType)) {
                  throw new IllegalArgumentException(this.dataType + " is not supported for AllowedValues");
               } else {
                  if (this.valueList != null) {
                     for (int i = 0; i < this.valueList.size(); i++) {
                        validateValueDataType(this.valueList.get(i), this.dataType);
                        if (this.dataType.equals("CHAR") || this.dataType.equals("NCHAR") || this.dataType.equals("SCHAR")) {
                           String value = this.valueList.get(i).toString();
                           if (this.maxSize > 0 && value.length() > this.maxSize) {
                              throw new IllegalArgumentException(
                                 "The size of the value \""
                                    + value
                                    + "\" in AllowedValues is greater than the max-size("
                                    + this.maxSize
                                    + ") of the column \""
                                    + this.columnName
                                    + "\" of table \""
                                    + this.tableName
                                    + "\""
                              );
                           }
                        }
                     }

                     for (int ix = 0; ix < this.valueList.size(); ix++) {
                        if (this.dataType.equals("CHAR") || this.dataType.equals("NCHAR")) {
                           this.valueList.set(ix, String.valueOf(this.valueList.get(ix)).toLowerCase(Locale.ENGLISH));
                        } else if (this.valueList.get(ix) instanceof String) {
                           this.valueList.set(ix, MetaDataUtil.convert(String.valueOf(this.valueList.get(ix)), this.dataType));
                        }
                     }
                  } else if (this.fromVal != null || this.toVal != null) {
                     if (this.fromVal != null) {
                        validateValueDataType(this.fromVal, this.dataType);
                        if (this.fromVal instanceof String) {
                           this.fromVal = MetaDataUtil.convert((String)this.fromVal, this.dataType);
                        }
                     }

                     if (this.toVal != null) {
                        validateValueDataType(this.toVal, this.dataType);
                        if (this.toVal instanceof String) {
                           this.toVal = MetaDataUtil.convert((String)this.toVal, this.dataType);
                        }
                     }

                     if (!this.dataType.equals("FLOAT")
                        && !this.dataType.equals("INTEGER")
                        && !this.dataType.equals("TINYINT")
                        && !this.dataType.equals("DOUBLE")
                        && !this.dataType.equals("BIGINT")
                        && !this.dataType.equals("DATE")
                        && !this.dataType.equals("DATETIME")
                        && !this.dataType.equals("TIME")
                        && !this.dataType.equals("TIMESTAMP")
                        && !this.dataType.equals("DECIMAL")) {
                        throw new IllegalArgumentException(
                           "The datatype \""
                              + this.dataType
                              + "\" specified for the column \""
                              + this.columnName
                              + "\" of table \""
                              + this.tableName
                              + "\" cannot have allowed values in a range"
                        );
                     }

                     if (this.fromVal != null && this.toVal != null) {
                        Comparable from = (Comparable)this.fromVal;
                        if (from.compareTo((Comparable)this.toVal) > 0) {
                           throw new IllegalArgumentException(
                              "The Fromvalue \""
                                 + this.fromVal.toString()
                                 + "\" is greater than Tovalue \""
                                 + this.toVal.toString()
                                 + "\" for the column \""
                                 + this.columnName
                                 + "\" of table \""
                                 + this.tableName
                                 + "\""
                           );
                        }
                     }
                  }
               }
            } catch (MetaDataException var3) {
               throw new IllegalArgumentException(var3.getMessage(), var3);
            }
         }
      } else {
         throw new IllegalArgumentException(
            "AllowedValues object cannot have valueList, pattern and from or to values together for the column \""
               + this.columnName
               + "\" of table \""
               + this.tableName
               + "\""
         );
      }
   }

   public void validateValue(Object value) {
      if (value != null) {
         if (this.valueList != null) {
            if (this.dataType.equals("CHAR") || this.dataType.equals("NCHAR")) {
               if (!this.valueList.contains(value.toString().toLowerCase(Locale.ENGLISH))) {
                  throw new IllegalArgumentException(
                     "The given value \""
                        + value
                        + "\" is not there in allowed values list for the column \""
                        + this.columnName
                        + "\" of table \""
                        + this.tableName
                        + "\""
                  );
               }
            } else if (this.dataType.equals("DECIMAL")) {
               BigDecimal bdval = (BigDecimal)value;
               boolean valueFound = false;

               for (Object valueInList : this.valueList) {
                  if (((BigDecimal)valueInList).compareTo(bdval) == 0) {
                     valueFound = true;
                     break;
                  }
               }

               if (!valueFound) {
                  throw new IllegalArgumentException(
                     "The given value \""
                        + value
                        + "\" is not there in allowed values list for the column \""
                        + this.columnName
                        + "\" of table \""
                        + this.tableName
                        + "\""
                  );
               }
            } else if (!this.valueList.contains(value)) {
               throw new IllegalArgumentException(
                  "The given value \""
                     + value
                     + "\" is not there in allowed values list for the column \""
                     + this.columnName
                     + "\" of table \""
                     + this.tableName
                     + "\""
               );
            }
         } else if (this.pattern != null) {
            Matcher match = this.pattern.matcher(value.toString());
            if (!match.matches()) {
               throw new IllegalArgumentException(
                  "The given value \""
                     + value
                     + "\" does not match with the valid pattern \""
                     + this.pattern
                     + "\" specified for the column \""
                     + this.columnName
                     + "\" of table \""
                     + this.tableName
                     + "\""
               );
            }
         } else {
            try {
               Comparable givenValue = (Comparable)value;
               if (this.fromVal != null) {
                  Comparable fromval = (Comparable)MetaDataUtil.convert(String.valueOf(this.fromVal), this.dataType);
                  if (fromval.compareTo(givenValue) > 0) {
                     throw new IllegalArgumentException(
                        "The given value \""
                           + value
                           + "\" is lesser than the from-value \""
                           + this.fromVal
                           + "\" in Allowed values range for the column \""
                           + this.columnName
                           + "\" of table \""
                           + this.tableName
                           + "\""
                     );
                  }
               }

               if (this.toVal != null) {
                  Comparable toval = (Comparable)MetaDataUtil.convert(String.valueOf(this.toVal), this.dataType);
                  if (toval.compareTo(givenValue) < 0) {
                     throw new IllegalArgumentException(
                        "The given value \""
                           + value
                           + "\" is greater than the to-value \""
                           + this.toVal
                           + "\" in Allowed values range for the column \""
                           + this.columnName
                           + "\" of table \""
                           + this.tableName
                           + "\""
                     );
                  }
               }
            } catch (MetaDataException var6) {
               throw new IllegalArgumentException(var6.getMessage(), var6);
            }
         }
      }
   }

   public void validateInput(Object value) {
      validateValueDataType(value, this.dataType);
      Object convertedValue = value;

      try {
         convertedValue = MetaDataUtil.convert(String.valueOf(convertedValue), this.dataType);
      } catch (MetaDataException var4) {
         throw new IllegalArgumentException(var4.getMessage(), var4);
      }

      if (DataTypeManager.isDataTypeSupported(this.dataType)) {
         DataTypeManager.getDataType(this.dataType).getMeta().validateValueForAllowedValues(this, convertedValue);
      } else {
         this.validateValue(convertedValue);
      }
   }

   public String getPattern() {
      return this.patternStr;
   }

   public void setPattern(String patternStr) {
      if (patternStr == null || patternStr.trim().length() == 0) {
         throw new IllegalArgumentException("AllowedPattern cannot be null/empty");
      } else if (this.avType != AllowedValues.avTypes.UNASSIGNED && this.avType != AllowedValues.avTypes.PATTERN) {
         throw new IllegalArgumentException(
            "This AllowedValues object is of type [" + this.avType.name() + "] and hence setPattern() method cannot be used on this object."
         );
      } else {
         this.avType = AllowedValues.avTypes.PATTERN;
         this.patternStr = patternStr;
         this.pattern = Pattern.compile(this.patternStr);
         this.isValid = false;
      }
   }

   @Override
   public String toString() {
      StringBuffer sb = new StringBuffer(40);
      if (this.valueList != null) {
         for (int i = 0; i < this.valueList.size(); i++) {
            sb.append("\n\t\t\t\t<value" + i + ">");
            sb.append(this.valueList.get(i));
            sb.append("</value" + i + ">");
         }
      }

      if (this.pattern != null) {
         sb.append("\n\t\t\t\t<pattern>" + this.pattern + "</pattern>");
      }

      if (this.fromVal != null && this.toVal != null) {
         sb.append("\n\t\t\t\t<from>");
         sb.append(this.fromVal);
         sb.append("</from>\n\t\t\t\t<to>");
         sb.append(this.toVal);
         sb.append("</to>");
      }

      sb.append("\n");
      return sb.toString();
   }

   public int getMaxSize() {
      return this.maxSize;
   }

   public JSONObject toJSON() throws JSONException {
      JSONObject jsonObject = new JSONObject();
      if (this.tableName != null && this.columnName != null) {
         jsonObject.put("tablename", this.tableName);
         jsonObject.put("columnname", this.columnName);
      }

      if (this.valueList != null) {
         JSONArray jsonArray = new JSONArray();

         for (Object value : this.valueList) {
            jsonArray.put(value);
         }

         jsonObject.put("valuelist", jsonArray);
      }

      if (this.pattern != null) {
         jsonObject.put("pattern", this.pattern);
      }

      if (this.fromVal != null) {
         jsonObject.put("fromval", this.fromVal);
      }

      if (this.toVal != null) {
         jsonObject.put("toval", this.toVal);
      }

      return jsonObject;
   }

   public String getColumnName() {
      return this.columnName;
   }

   public String getTableName() {
      return this.tableName;
   }

   @Override
   public boolean equals(Object obj) {
      if (obj == null) {
         return false;
      } else if (this == obj) {
         return this == obj;
      } else {
         AllowedValues alv = (AllowedValues)obj;
         if (this.valueList != null) {
            return this.valueList.equals(alv.valueList);
         } else if (this.fromVal != null || this.toVal != null) {
            boolean isEqual = true;
            if (this.fromVal != null) {
               isEqual &= this.fromVal.equals(alv.fromVal);
            }

            if (this.toVal != null) {
               isEqual &= this.toVal.equals(alv.toVal);
            }

            return isEqual;
         } else {
            return this.pattern != null ? this.pattern.equals(alv.pattern) : true;
         }
      }
   }

   @Override
   public int hashCode() {
      return super.hashCode();
   }

   private static enum avTypes {
      UNASSIGNED,
      VALUES,
      PATTERN,
      RANGE;
   }
}
