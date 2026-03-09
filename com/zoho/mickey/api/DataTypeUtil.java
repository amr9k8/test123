package com.zoho.mickey.api;

import com.adventnet.db.persistence.metadata.DataTypeDefinition;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import java.util.Locale;
import java.util.Objects;
import lombok.NonNull;

public class DataTypeUtil {
   public static boolean isUDT(String dataType) {
      DataTypeDefinition dataDef = DataTypeManager.getDataTypeDefinition(dataType);
      return dataDef != null && dataDef.getMeta() != null;
   }

   public static boolean isEDT(String dataType) {
      return DataTypeManager.getDataTypeDefinition(dataType) != null && DataTypeManager.getDataTypeDefinition(dataType).getBaseType() != null;
   }

   public static boolean isUDT(int type) {
      return DataTypeManager.getDataTypeDefinition(type) != null && DataTypeManager.getDataTypeDefinition(type).getMeta() != null;
   }

   public static boolean isEDT(int type) {
      return DataTypeManager.getDataTypeDefinition(type) != null && DataTypeManager.getDataTypeDefinition(type).getBaseType() != null;
   }

   public static String getSQLTypeAsString(int sqlTypeVal) throws IllegalArgumentException {
      switch (sqlTypeVal) {
         case -16:
         case -9:
         case -1:
         case 1:
         case 12:
            return "CHAR";
         case -7:
         case 16:
            return "BOOLEAN";
         case -6:
            return "TINYINT";
         case -5:
            return "BIGINT";
         case -4:
         case -2:
         case 2004:
            return "BLOB";
         case 2:
         case 4:
         case 5:
            return "INTEGER";
         case 3:
            return "DECIMAL";
         case 6:
         case 7:
            return "FLOAT";
         case 8:
            return "DOUBLE";
         case 91:
            return "DATE";
         case 92:
            return "TIME";
         case 93:
            return "TIMESTAMP";
         default:
            if (DataTypeManager.isDataTypeSupported(sqlTypeVal)) {
               return getUserDefinedDataType(sqlTypeVal);
            } else {
               throw new IllegalArgumentException("Unknown type received: " + sqlTypeVal);
            }
      }
   }

   public static int getJavaSQLType(String dataType) {
      if (DataTypeManager.isDataTypeSupported(dataType)) {
         if (!isEDT(dataType)) {
            if (isUDT(dataType)) {
               return getUDTSQLType(dataType);
            }

            throw new IllegalArgumentException("Unknown data type :: " + dataType);
         }

         dataType = DataTypeManager.getDataTypeDefinition(dataType).getBaseType();
      }

      dataType = dataType.toUpperCase(Locale.ENGLISH);
      switch (dataType) {
         case "INTEGER":
            return 4;
         case "BIGINT":
            return -5;
         case "CHAR":
         case "SCHAR":
         case "NCHAR":
            return 12;
         case "BOOLEAN":
            return 16;
         case "FLOAT":
            return 6;
         case "DOUBLE":
            return 8;
         case "DECIMAL":
            return 3;
         case "DATE":
            return 91;
         case "TIME":
            return 92;
         case "TIMESTAMP":
         case "DATETIME":
            return 93;
         case "BLOB":
         case "SBLOB":
            return 2004;
         case "TINYINT":
            return -6;
         case "DCJSON":
            return 1111;
         default:
            throw new IllegalArgumentException("Unknown data type:" + dataType);
      }
   }

   private static int getUDTSQLType(String dataType) {
      if (dataType != null) {
         return DataTypeManager.getSQLType(dataType);
      } else {
         throw new IllegalArgumentException("Datatype cannot be null.");
      }
   }

   private static String getUserDefinedDataType(int sqlType) {
      for (String dataType : DataTypeManager.getDataTypes()) {
         int type = DataTypeManager.getSQLType(dataType);
         if (type == sqlType) {
            return dataType;
         }
      }

      return null;
   }

   public static boolean isDataTypeSupported(@NonNull String dataType) {
      Objects.requireNonNull(dataType, "dataType is marked non-null but is null");
      switch (dataType) {
         case "INTEGER":
         case "BIGINT":
         case "CHAR":
         case "SCHAR":
         case "NCHAR":
         case "BOOLEAN":
         case "FLOAT":
         case "DOUBLE":
         case "DECIMAL":
         case "DATE":
         case "TIME":
         case "TIMESTAMP":
         case "DATETIME":
         case "BLOB":
         case "SBLOB":
         case "TINYINT":
            return true;
         default:
            return DataTypeManager.isDataTypeSupported(dataType);
      }
   }
}
