package com.adventnet.db.persistence.metadata.util;

import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.extended.CustomAttributeValidator;
import com.adventnet.db.persistence.metadata.extended.PiiValueHandler;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.persistence.internal.AppResources;
import com.zoho.conf.Configuration;
import com.zoho.mickey.api.DataTypeUtil;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.net.URL;
import java.sql.Date;
import java.sql.Time;
import java.sql.Timestamp;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MetaDataUtil {
   private static MetaDataInfo metaDataInfo = null;
   private static final Logger OUT = Logger.getLogger(MetaDataUtil.class.getName());
   private static Properties templateNameVsTemplate = new Properties();
   private static String server_home = AppResources.SERVER_HOME;
   public static final int DBOBJECT_NAMELENGTH = Configuration.getInteger("dbobject.namelength", 50);
   public static final int DB_CONSTRAINT_NAME_LENGTH = 60;
   private static HashMap<String, CustomAttributeValidator> customAttrVsValidator = new HashMap<>();
   private static PiiValueHandler piiValueHandler = null;

   private MetaDataUtil() {
   }

   public static void dump() throws MetaDataException {
      metaDataInfo.dump();
   }

   /** @deprecated */
   public static DataDictionary loadDataDictionary(URL url) throws MetaDataException {
      return metaDataInfo.loadDataDictionary(url);
   }

   /** @deprecated */
   public static DataDictionary loadDataDictionary(URL url, boolean createTable) throws MetaDataException {
      return metaDataInfo.loadDataDictionary(url, createTable);
   }

   public static void addDataDictionaryConfiguration(DataDictionary dd) throws MetaDataException {
      metaDataInfo.addDataDictionaryConfiguration(dd);
   }

   public static DataDictionary loadDataDictionary(URL url, boolean createTables, String moduleName) throws MetaDataException {
      return metaDataInfo.loadDataDictionary(url, createTables, moduleName);
   }

   public static void addTableDefinition(String moduleName, TableDefinition td) throws MetaDataException {
      metaDataInfo.addTableDefinition(moduleName, td);
   }

   public static String getModuleNameOfTable(String tableName) throws MetaDataException {
      return metaDataInfo.getModuleNameOfTable(tableName);
   }

   /** @deprecated */
   public static Enumeration getAllTableDefinitions() throws MetaDataException {
      return metaDataInfo.getAllTableDefinitions();
   }

   public static List getTableDefinitions() throws MetaDataException {
      return metaDataInfo.getTableDefinitions();
   }

   public static List<String> getTableNamesInDefinedOrder() throws MetaDataException {
      return metaDataInfo.getTableNamesInDefinedOrder();
   }

   public static TableDefinition getTableDefinitionByName(String tableName) throws MetaDataException {
      return metaDataInfo.getTableDefinitionByName(tableName);
   }

   public static ForeignKeyDefinition getForeignKeyDefinitionByName(String fkName) throws MetaDataException {
      return metaDataInfo.getForeignKeyDefinitionByName(fkName);
   }

   public static void removeDataDictionaryConfiguration(String moduleName) throws MetaDataException {
      metaDataInfo.removeDataDictionaryConfiguration(moduleName);
   }

   public static void removeTableDefinition(String tableName) throws MetaDataException {
      metaDataInfo.removeTableDefinition(tableName);
   }

   public static String[] getAllDataDictionarNames() throws MetaDataException {
      return metaDataInfo.getAllDataDictionarNames();
   }

   public static Set getAllModuleNames() {
      return metaDataInfo.getAllModuleNames();
   }

   public static DataDictionary getDataDictionary(String moduleName) throws MetaDataException {
      return metaDataInfo.getDataDictionary(moduleName);
   }

   public static List getAllRelatedTableDefinitions(String tableName) throws MetaDataException {
      return metaDataInfo.getAllRelatedTableDefinitions(tableName);
   }

   public static List getForeignKeys(String tableName1, String tableName2) throws MetaDataException {
      return metaDataInfo.getForeignKeys(tableName1, tableName2);
   }

   public static List getReferringForeignKeyDefinitions(String tableName) throws MetaDataException {
      return metaDataInfo.getReferringForeignKeyDefinitions(tableName);
   }

   public static List getReferringForeignKeyDefinitions(String tableName, String columnName) throws MetaDataException {
      return metaDataInfo.getReferringForeignKeyDefinitions(tableName, columnName);
   }

   /** @deprecated */
   public static Object convertToCorrespondingDataType(String value, String dataType) {
      try {
         return convert(value, dataType);
      } catch (MetaDataException var3) {
         throw new IllegalArgumentException(var3.getMessage());
      }
   }

   public static String getDefinedTableName(String tableName) throws MetaDataException {
      return metaDataInfo.getDefinedTableName(tableName);
   }

   public static String getDefinedTableNameByDisplayName(String displayName) throws MetaDataException {
      return metaDataInfo.getDefinedTableNameByDisplayName(displayName);
   }

   public static String getDefinedColumnName(String tableName, String columnName) throws MetaDataException {
      return metaDataInfo.getDefinedColumnName(tableName, columnName);
   }

   public static void validateArray(Object[] arrayValue, int type) throws MetaDataException {
      validateArray(arrayValue, getSQLTypeAsString(type));
   }

   public static void validateArray(Object[] arrayValue, String dataType) {
      if (arrayValue != null) {
         if (DataTypeManager.getDataTypeDefinition(dataType) != null) {
            String baseType = DataTypeManager.getDataTypeDefinition(dataType).getBaseType();
            if (baseType != null) {
               dataType = baseType;
            }
         }

         int length = arrayValue.length;

         for (int i = 0; i < length; i++) {
            try {
               validate(arrayValue[i], dataType);
            } catch (MetaDataException var5) {
               throw new IllegalArgumentException(var5.getMessage(), var5);
            }
         }
      }
   }

   public static void validate(Object value, int type) throws MetaDataException {
      validate(value, getSQLTypeAsString(type));
   }

   public static void validate(Object value, String dataType) throws MetaDataException {
      if (value != null) {
         Object retVal = value;
         if (value instanceof String) {
            retVal = convert(String.valueOf(value), dataType);
         }

         if (DataTypeManager.getDataTypeDefinition(dataType) != null) {
            String baseType = DataTypeManager.getDataTypeDefinition(dataType).getBaseType();
            if (baseType == null) {
               if (DataTypeManager.getDataTypeDefinition(dataType).getMeta() != null) {
                  DataTypeManager.getDataTypeDefinition(dataType).getMeta().validate(retVal);
                  return;
               }

               throw new MetaDataException("Unknown data type: " + dataType);
            }

            dataType = baseType;
         }

         if (!dataType.equals("CHAR") && !dataType.equals("NCHAR") && !dataType.equals("SCHAR")) {
            if (dataType.equals("TINYINT")) {
               if (!(retVal instanceof Integer)) {
                  throw new MetaDataException(
                     "Illegal value specified for an INTEGER / TINYINT column: "
                        + value
                        + " Given : "
                        + value.getClass().getName()
                        + " Expected : "
                        + Integer.class.getName()
                  );
               }

               if (retVal instanceof Integer && !Configuration.getString("ignore.tinyint.validation", "false").equalsIgnoreCase("true")) {
                  int intValue = (Integer)retVal;
                  if (intValue < 0 || intValue > 127) {
                     throw new MetaDataException("TINYINT value out of range. Given value : " + value);
                  }
               }
            } else if (dataType.equals("INTEGER")) {
               if (retVal instanceof Long) {
                  if ((Long)retVal >= -2147483648L && (Long)retVal <= 2147483647L) {
                     return;
                  }

                  throw new MetaDataException("INTEGER value out of range. Given value : " + value);
               }

               if (!(retVal instanceof Integer)) {
                  throw new MetaDataException(
                     "Illegal value specified for an INTEGER / TINYINT column: "
                        + value
                        + " Given : "
                        + value.getClass().getName()
                        + " Expected : "
                        + Integer.class.getName()
                  );
               }
            } else {
               if (dataType.equals("BIGINT")) {
                  if (!(retVal instanceof Long) && !(retVal instanceof Integer)) {
                     throw new MetaDataException(
                        "Illegal value specified for BIGINT column: "
                           + value
                           + " Given : "
                           + value.getClass().getName()
                           + " Expected : "
                           + Long.class.getName()
                     );
                  }

                  return;
               }

               if (dataType.equals("FLOAT")) {
                  if (!(retVal instanceof Double) && !(retVal instanceof BigDecimal)) {
                     if (!(retVal instanceof Float) && !(retVal instanceof Integer) && !(retVal instanceof Long)) {
                        throw new MetaDataException(
                           "Illegal value specified for float column: "
                              + value
                              + " Given : "
                              + value.getClass().getName()
                              + " Expected : "
                              + Float.class.getName()
                        );
                     }
                  } else {
                     OUT.log(
                        Level.WARNING,
                        "Illegal value specified for float column: "
                           + value
                           + " Given : "
                           + value.getClass().getName()
                           + " Expected : "
                           + Float.class.getName()
                     );
                  }
               } else if (dataType.equals("DOUBLE")) {
                  if (retVal instanceof BigDecimal) {
                     OUT.log(
                        Level.WARNING,
                        "Illegal value specified for float column: "
                           + value
                           + " Given : "
                           + value.getClass().getName()
                           + " Expected : "
                           + Float.class.getName()
                     );
                  } else if (!(retVal instanceof Double) && !(retVal instanceof Float) && !(retVal instanceof Integer) && !(retVal instanceof Long)) {
                     throw new MetaDataException(
                        "Illegal value specified for double column: "
                           + value
                           + " Given : "
                           + value.getClass().getName()
                           + " Expected : "
                           + Double.class.getName()
                     );
                  }
               } else if (dataType.equals("DECIMAL")) {
                  if (!(retVal instanceof BigDecimal)
                     && !(retVal instanceof Double)
                     && !(retVal instanceof Float)
                     && !(retVal instanceof Integer)
                     && !(retVal instanceof Long)) {
                     throw new MetaDataException(
                        "Illegal value specified for decimal column: "
                           + value
                           + " Given : "
                           + value.getClass().getName()
                           + " Expected : "
                           + BigDecimal.class.getName()
                     );
                  }
               } else if (dataType.equals("BOOLEAN")) {
                  if (retVal instanceof Long) {
                     long val = (Long)retVal;
                     if (val != 0L && val != 1L) {
                        throw new MetaDataException(
                           "Illegal value specified for boolean column: "
                              + value
                              + " Given : "
                              + value.getClass().getName()
                              + " Expected : "
                              + Boolean.class.getName()
                        );
                     }

                     retVal = convert(String.valueOf(value), dataType);
                  } else if (retVal instanceof Integer) {
                     int val = (Integer)retVal;
                     if (val != 0 && val != 1) {
                        throw new MetaDataException(
                           "Illegal value specified for boolean column: "
                              + value
                              + " Given : "
                              + value.getClass().getName()
                              + " Expected : "
                              + Boolean.class.getName()
                        );
                     }

                     retVal = convert(String.valueOf(value), dataType);
                  } else if (!(retVal instanceof Boolean)) {
                     throw new MetaDataException(
                        "Illegal value specified for boolean column: "
                           + value
                           + " Given : "
                           + value.getClass().getName()
                           + " Expected : "
                           + Boolean.class.getName()
                     );
                  }
               } else if (dataType.equals("DATE")) {
                  if (!(retVal instanceof Date) && (retVal instanceof Time || retVal instanceof Timestamp || !(retVal instanceof java.util.Date))) {
                     throw new MetaDataException(
                        "Illegal value specified for date column: " + value + " Given : " + value.getClass().getName() + " Expected : " + Date.class.getName()
                     );
                  }
               } else if (dataType.equals("TIME")) {
                  if (!(retVal instanceof Time)) {
                     throw new MetaDataException(
                        "Illegal value specified for time column: " + value + " Given : " + value.getClass().getName() + " Expected : " + Time.class.getName()
                     );
                  }
               } else if (!dataType.equals("TIMESTAMP") && !dataType.equals("DATETIME")) {
                  if (!dataType.equals("BLOB") && !dataType.equals("SBLOB")) {
                     throw new MetaDataException("Unknown data type: " + dataType);
                  }

                  if (!(retVal instanceof ByteArrayInputStream) && !(retVal instanceof byte[])) {
                     throw new MetaDataException(
                        "Illegal value specified for Blob/SBlob column: "
                           + value
                           + " Given : "
                           + value.getClass().getName()
                           + " Expected : "
                           + ByteArrayInputStream.class.getName()
                     );
                  }
               } else if (!(retVal instanceof Timestamp)) {
                  throw new MetaDataException(
                     "Illegal value specified for DATETIME/TIMESTAMP column: "
                        + value
                        + " Given : "
                        + value.getClass().getName()
                        + " Expected : "
                        + Timestamp.class.getName()
                  );
               }
            }
         } else {
            if (retVal instanceof ByteArrayInputStream || retVal instanceof byte[]) {
               throw new MetaDataException(
                  "Illegal value specified for Character column: " + value + " Given : " + value.getClass().getName() + " Expected : " + String.class.getName()
               );
            }

            if (retVal instanceof String) {
               return;
            }

            retVal = convert(String.valueOf(value), dataType);
         }
      }
   }

   public static Object[] convertArray(String[] arrayValue, int type) {
      return convertArray(arrayValue, getSQLTypeAsString(type));
   }

   public static Object[] convertArray(String[] arrayValue, String dataType) {
      if (arrayValue == null) {
         return null;
      } else {
         if (DataTypeManager.getDataTypeDefinition(dataType) != null) {
            String baseType = DataTypeManager.getDataTypeDefinition(dataType).getBaseType();
            if (baseType != null) {
               dataType = baseType;
            }
         }

         int length = arrayValue.length;
         Object[] newArrayValue = createDataTypeArray(length, dataType);

         for (int i = 0; i < length; i++) {
            try {
               newArrayValue[i] = convert(arrayValue[i], dataType);
            } catch (MetaDataException var6) {
               throw new IllegalArgumentException(var6.getMessage(), var6);
            }
         }

         return newArrayValue;
      }
   }

   private static Object[] createDataTypeArray(int length, String dataType) {
      Object[] value = null;
      String var3 = dataType.toUpperCase(Locale.ENGLISH);
      switch (var3) {
         case "INTEGER":
         case "TINYINT":
            value = new Integer[length];
            break;
         case "BIGINT":
            value = new Long[length];
            break;
         case "CHAR":
         case "NCHAR":
         case "SCHAR":
         case "VARCHAR":
         case "LONGVARCHAR":
            value = new String[length];
            break;
         case "BOOLEAN":
            value = new Boolean[length];
            break;
         case "FLOAT":
            value = new Float[length];
            break;
         case "DOUBLE":
            value = new Double[length];
            break;
         case "DECIMAL":
            value = new BigDecimal[length];
            break;
         case "DATE":
            value = new Date[length];
            break;
         case "TIME":
            value = new Time[length];
            break;
         case "TIMESTAMP":
         case "DATETIME":
            value = new Timestamp[length];
            break;
         default:
            if (DataTypeUtil.isUDT(dataType)) {
               value = DataTypeManager.getDataTypeDefinition(dataType).getMeta().createDataTypeArray(length);
            } else {
               value = new Object[length];
            }
      }

      return value;
   }

   public static Object convert(Object value, int type) throws MetaDataException {
      return convert(value, getSQLTypeAsString(type));
   }

   public static Object convert(Object obVal, String dataType) throws MetaDataException {
      if (obVal == null) {
         return null;
      } else {
         if (DataTypeManager.getDataTypeDefinition(dataType) != null) {
            String baseType = DataTypeManager.getDataTypeDefinition(dataType).getBaseType();
            if (baseType == null) {
               if (DataTypeManager.getDataTypeDefinition(dataType).getMeta() != null) {
                  return DataTypeManager.getDataTypeDefinition(dataType).getMeta().convert(obVal.toString());
               }

               throw new MetaDataException("Unknown data type: " + dataType);
            }

            dataType = baseType;
         }

         String value = obVal.toString();
         Object retVal;
         if (value.startsWith("${") && value.indexOf("}", 2) == value.length() - 1) {
            retVal = value;
         } else if (!dataType.equals("CHAR") && !dataType.equals("NCHAR") && !dataType.equals("SCHAR")) {
            if (dataType.equals("INTEGER") || dataType.equals("TINYINT")) {
               try {
                  retVal = Integer.decode(value);
               } catch (NumberFormatException var16) {
                  throw new MetaDataException("Illegal value specified for an INTEGER / TINYINT column: " + value, var16);
               }
            } else if (dataType.equals("BIGINT")) {
               try {
                  retVal = Long.decode(value);
               } catch (NumberFormatException var15) {
                  throw new MetaDataException("Illegal value specified for a BIGINT column: " + value, var15);
               }
            } else if (dataType.equals("DECIMAL")) {
               try {
                  retVal = new BigDecimal(value);
               } catch (NumberFormatException var14) {
                  throw new MetaDataException("Illegal value specified for a DECIMAL column: " + value, var14);
               }
            } else if (dataType.equals("BOOLEAN")) {
               if (!value.trim().equalsIgnoreCase("true")
                  && !value.trim().equalsIgnoreCase("false")
                  && !value.trim().equalsIgnoreCase("t")
                  && !value.trim().equalsIgnoreCase("f")
                  && !value.trim().equalsIgnoreCase("0")
                  && !value.trim().equalsIgnoreCase("1")
                  && !value.equals("null")) {
                  throw new MetaDataException("Illegal value specified for a BOOLEAN column: " + value);
               }

               if (value.trim().equalsIgnoreCase("0") || value.trim().equalsIgnoreCase("f")) {
                  retVal = Boolean.FALSE;
               } else if (!value.trim().equalsIgnoreCase("1") && !value.trim().equalsIgnoreCase("t")) {
                  retVal = value.equals("1") ? true : Boolean.valueOf(value);
               } else {
                  retVal = Boolean.TRUE;
               }
            } else if (dataType.equals("FLOAT")) {
               try {
                  retVal = new Float(value);
               } catch (NumberFormatException var13) {
                  throw new MetaDataException("Illegal value specified for a FLOAT column: " + value, var13);
               }
            } else if (dataType.equals("DOUBLE")) {
               try {
                  retVal = new Double(value);
               } catch (NumberFormatException var12) {
                  throw new MetaDataException("Illegal value specified for a DOUBLE column: " + value, var12);
               }
            } else if (dataType.equals("DATE")) {
               try {
                  retVal = new Date(Long.parseLong(value));
               } catch (NumberFormatException var11) {
                  try {
                     retVal = Date.valueOf(value);
                  } catch (IllegalArgumentException var10) {
                     OUT.log(Level.FINER, "Invalid default value specified for Date column.\n It has to be either a 'long' value or a yyyy-mm-dd value");
                     throw new MetaDataException("Illegal value specified for a Date column: " + value, var11);
                  }
               }
            } else if (dataType.equals("TIME")) {
               try {
                  retVal = new Time(Long.parseLong(value));
               } catch (NumberFormatException var9) {
                  try {
                     retVal = Time.valueOf(value);
                  } catch (IllegalArgumentException var8) {
                     OUT.log(Level.FINER, "Invalid default value specified for TIME column.\n It has to be either a 'long' value or a hh:mm:ss value");
                     throw new MetaDataException("Illegal value specified for a TIME column: " + value, var9);
                  }
               }
            } else if (!dataType.equals("TIMESTAMP") && !dataType.equals("DATETIME")) {
               if (!dataType.equals("BLOB") && !dataType.equals("SBLOB")) {
                  throw new MetaDataException("Unknown data type: " + dataType);
               }

               retVal = new ByteArrayInputStream(String.valueOf(value).getBytes());
            } else {
               try {
                  retVal = new Timestamp(Long.parseLong(value));
                  if (Long.parseLong(value) == 0L) {
                     OUT.log(
                        Level.FINE,
                        "ZERO is an invalid value to timestamp which is internally converted to 0000-00-00 00:00:00 by database. Instead we are converting to '1970-01-01 05:30:00'"
                     );
                  } else if (Long.parseLong(value) < 1000L) {
                     throw new MetaDataException("TIMESTAMP value out of range. Given value : " + value);
                  }
               } catch (NumberFormatException var7) {
                  try {
                     retVal = Timestamp.valueOf(value);
                  } catch (IllegalArgumentException var6) {
                     OUT.log(
                        Level.FINER,
                        "Invalid default value specified for TIMESTAMP column.\n It has to be either a 'long' value or a yyyy-mm-dd hh:mm:ss.fffffffff value"
                     );
                     throw new MetaDataException("Illegal value specified for a TIMESTAMP column: " + value, var7);
                  }
               }

               if (dataType.equals("DATETIME")) {
                  ((Timestamp)retVal).setNanos(0);
               }
            }
         } else {
            if (obVal instanceof ByteArrayInputStream || obVal instanceof byte[]) {
               throw new MetaDataException(
                  "Illegal value specified for Character column: " + value + " Given : " + value.getClass().getName() + " Expected : " + String.class.getName()
               );
            }

            retVal = String.valueOf(value);
         }

         return retVal;
      }
   }

   public static Object convertArray(Object value, String dataType) throws MetaDataException {
      if (DataTypeManager.getDataTypeDefinition(dataType) != null) {
         String baseType = DataTypeManager.getDataTypeDefinition(dataType).getBaseType();
         if (baseType != null) {
            dataType = baseType;
         }
      }

      if (!dataType.equals("INTEGER") && !dataType.equals("TINYINT")) {
         if (dataType.equals("BIGINT")) {
            if (value instanceof long[]) {
               long[] values = (long[])value;
               Long[] temp = new Long[values.length];

               for (int i = 0; i < values.length; i++) {
                  try {
                     temp[i] = new Long(values[i]);
                  } catch (NumberFormatException var10) {
                     throw new MetaDataException("Illegal value specified for a BIGINT column: " + values[i], var10);
                  }
               }

               return temp;
            }

            if (!(value instanceof Long[])) {
               Object[] values = (Object[])value;
               Long[] temp = new Long[values.length];

               for (int i = 0; i < values.length; i++) {
                  if (values[i] != null) {
                     String valStr = values[i].toString();
                     if (valStr.startsWith("${") && valStr.endsWith("}")) {
                        return values;
                     }

                     try {
                        temp[i] = new Long(values[i].toString());
                     } catch (NumberFormatException var11) {
                        throw new MetaDataException("Illegal value specified for a BIGINT column: " + values[i], var11);
                     }
                  }
               }

               return temp;
            }
         } else if (dataType.equals("FLOAT")) {
            if (value instanceof float[]) {
               float[] values = (float[])value;
               Float[] temp = new Float[values.length];

               for (int ix = 0; ix < values.length; ix++) {
                  try {
                     temp[ix] = new Float(values[ix]);
                  } catch (NumberFormatException var12) {
                     throw new MetaDataException("Illegal value specified for a FLOAT column: " + values[ix], var12);
                  }
               }

               return temp;
            }

            if (!(value instanceof Float[])) {
               Object[] values = (Object[])value;
               Float[] temp = new Float[values.length];

               for (int ix = 0; ix < values.length; ix++) {
                  if (values[ix] != null) {
                     String valStr = values[ix].toString();
                     if (valStr.startsWith("${") && valStr.endsWith("}")) {
                        return values;
                     }

                     try {
                        temp[ix] = new Float(values[ix].toString());
                     } catch (NumberFormatException var13) {
                        throw new MetaDataException("Illegal value specified for a FLOAT column: " + values[ix], var13);
                     }
                  }
               }

               return temp;
            }
         } else if (dataType.equals("DOUBLE")) {
            if (value instanceof double[]) {
               double[] values = (double[])value;
               Double[] temp = new Double[values.length];

               for (int ixx = 0; ixx < values.length; ixx++) {
                  try {
                     temp[ixx] = new Double(values[ixx]);
                  } catch (NumberFormatException var14) {
                     throw new MetaDataException("Illegal value specified for a DOUBLE column: " + values[ixx], var14);
                  }
               }

               return temp;
            }

            if (!(value instanceof Double[])) {
               Object[] values = (Object[])value;
               Double[] temp = new Double[values.length];

               for (int ixx = 0; ixx < values.length; ixx++) {
                  if (values[ixx] != null) {
                     String valStr = values[ixx].toString();
                     if (valStr.startsWith("${") && valStr.endsWith("}")) {
                        return values;
                     }

                     try {
                        temp[ixx] = new Double(values[ixx].toString());
                     } catch (NumberFormatException var15) {
                        throw new MetaDataException("Illegal value specified for a DOUBLE column: " + values[ixx], var15);
                     }
                  }
               }

               return temp;
            }
         } else if (dataType.equals("BOOLEAN")) {
            if (value instanceof boolean[]) {
               boolean[] values = (boolean[])value;
               Boolean[] temp = new Boolean[values.length];

               for (int ixxx = 0; ixxx < values.length; ixxx++) {
                  try {
                     temp[ixxx] = values[ixxx];
                  } catch (NumberFormatException var16) {
                     throw new MetaDataException("Illegal value specified for a BOOLEAN column: " + values[ixxx], var16);
                  }
               }

               return temp;
            }

            if (!(value instanceof Boolean[])) {
               Object[] values = (Object[])value;
               Boolean[] temp = new Boolean[values.length];

               for (int ixxx = 0; ixxx < values.length; ixxx++) {
                  if (values[ixxx] != null) {
                     String valStr = values[ixxx].toString();
                     if (valStr.startsWith("${") && valStr.endsWith("}")) {
                        return values;
                     }

                     if (!valStr.trim().equalsIgnoreCase("true")
                        && !valStr.trim().equalsIgnoreCase("false")
                        && !valStr.trim().equalsIgnoreCase("t")
                        && !valStr.trim().equalsIgnoreCase("f")
                        && !valStr.trim().equalsIgnoreCase("0")
                        && !valStr.trim().equalsIgnoreCase("1")
                        && !valStr.equals("null")) {
                        throw new MetaDataException("Illegal value specified for a BOOLEAN column: " + value);
                     }

                     try {
                        if (valStr.trim().equalsIgnoreCase("0") || valStr.trim().equalsIgnoreCase("f")) {
                           temp[ixxx] = Boolean.FALSE;
                        } else if (!valStr.trim().equalsIgnoreCase("1") && !valStr.trim().equalsIgnoreCase("t")) {
                           temp[ixxx] = valStr.equals("1") ? true : Boolean.valueOf(valStr);
                        } else {
                           temp[ixxx] = Boolean.TRUE;
                        }
                     } catch (NumberFormatException var26) {
                        throw new MetaDataException("Illegal value specified for a BOOLEAN column: " + values[ixxx], var26);
                     }
                  }
               }

               return temp;
            }
         } else if (dataType.equals("DECIMAL")) {
            if (!(value instanceof BigDecimal[])) {
               Object[] values = (Object[])value;
               BigDecimal[] temp = new BigDecimal[values.length];

               for (int ixxxx = 0; ixxxx < values.length; ixxxx++) {
                  if (values[ixxxx] != null) {
                     String valStrx = values[ixxxx].toString();
                     if (valStrx.startsWith("${") && valStrx.endsWith("}")) {
                        return values;
                     }

                     try {
                        temp[ixxxx] = new BigDecimal(values[ixxxx].toString());
                     } catch (NumberFormatException var17) {
                        throw new MetaDataException("Illegal value specified for a DECIMAL column: " + values[ixxxx], var17);
                     }
                  }
               }

               return temp;
            }
         } else {
            if (dataType.equals("DATE")) {
               Object[] values = (Object[])value;
               SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
               Date[] temp = new Date[values.length];

               for (int ixxxxx = 0; ixxxxx < values.length; ixxxxx++) {
                  if (values[ixxxxx] != null) {
                     String valueStr = values[ixxxxx].toString();
                     if (valueStr.startsWith("${") && valueStr.endsWith("}")) {
                        return values;
                     }

                     String valStrx = null;
                     if (values[ixxxxx] instanceof java.util.Date) {
                        valStrx = sdf.format(values[ixxxxx]);
                     } else {
                        valStrx = values[ixxxxx].toString();
                     }

                     try {
                        temp[ixxxxx] = new Date(sdf.parse(valStrx).getTime());
                     } catch (ParseException var19) {
                        try {
                           temp[ixxxxx] = Date.valueOf(valStrx);
                        } catch (IllegalArgumentException var18) {
                           OUT.log(Level.FINER, "Invalid default value specified for Date column.\n It has to be either a 'long' value or a yyyy-mm-dd value");
                           throw new MetaDataException("Illegal value specified for a Date column: " + value, var18);
                        }
                     }
                  } else {
                     temp[ixxxxx] = null;
                  }
               }

               return temp;
            }

            if (dataType.equals("TIME")) {
               Object[] values = (Object[])value;
               SimpleDateFormat sdf = new SimpleDateFormat("HH:mm:ss");
               Time[] temp = new Time[values.length];

               for (int ixxxxxx = 0; ixxxxxx < values.length; ixxxxxx++) {
                  if (values[ixxxxxx] != null) {
                     String valStrx = values[ixxxxxx].toString();
                     if (valStrx.startsWith("${") && valStrx.endsWith("}")) {
                        return values;
                     }

                     try {
                        temp[ixxxxxx] = new Time(sdf.parse(values[ixxxxxx].toString()).getTime());
                     } catch (ParseException var21) {
                        try {
                           temp[ixxxxxx] = Time.valueOf(values[ixxxxxx].toString());
                        } catch (IllegalArgumentException var20) {
                           OUT.log(Level.FINER, "Invalid default value specified for TIME column.\n It has to be either a 'long' value or a hh:mm:ss value");
                           throw new MetaDataException("Illegal value specified for a TIME column: " + value, var20);
                        }
                     }
                  } else {
                     temp[ixxxxxx] = null;
                  }
               }

               return temp;
            }

            if (dataType.equals("TIMESTAMP") || dataType.equals("DATETIME")) {
               Object[] values = (Object[])value;
               SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS");
               Timestamp[] temp = new Timestamp[values.length];

               for (int ixxxxxxx = 0; ixxxxxxx < values.length; ixxxxxxx++) {
                  if (values[ixxxxxxx] != null) {
                     String valStrx = values[ixxxxxxx].toString();
                     if (valStrx.startsWith("${") && valStrx.endsWith("}")) {
                        return values;
                     }

                     try {
                        temp[ixxxxxxx] = new Timestamp(sdf.parse(values[ixxxxxxx].toString()).getTime());
                     } catch (ParseException var23) {
                        try {
                           temp[ixxxxxxx] = Timestamp.valueOf(values[ixxxxxxx].toString());
                        } catch (IllegalArgumentException var22) {
                           OUT.log(
                              Level.FINER,
                              "Invalid default value specified for TIMESTAMP column.\n It has to be either a 'long' value or a yyyy-mm-dd hh:mm:ss.fffffffff value"
                           );
                           throw new MetaDataException("Illegal value specified for a TIMESTAMP column: " + value, var22);
                        }
                     }
                  } else {
                     temp[ixxxxxxx] = null;
                  }
               }

               return temp;
            }
         }
      } else {
         if (value instanceof int[]) {
            int[] values = (int[])value;
            Integer[] temp = new Integer[values.length];

            for (int ixxxxxxxx = 0; ixxxxxxxx < values.length; ixxxxxxxx++) {
               try {
                  temp[ixxxxxxxx] = new Integer(values[ixxxxxxxx]);
               } catch (NumberFormatException var24) {
                  throw new MetaDataException("Illegal value specified for an INTEGER column: " + values[ixxxxxxxx], var24);
               }
            }

            return temp;
         }

         if (!(value instanceof Integer[])) {
            Object[] values = (Object[])value;
            Integer[] temp = new Integer[values.length];

            for (int ixxxxxxxx = 0; ixxxxxxxx < values.length; ixxxxxxxx++) {
               if (values[ixxxxxxxx] != null) {
                  String valStrx = values[ixxxxxxxx].toString();
                  if (valStrx.startsWith("${") && valStrx.endsWith("}")) {
                     return values;
                  }

                  try {
                     temp[ixxxxxxxx] = new Integer(values[ixxxxxxxx].toString());
                  } catch (NumberFormatException var25) {
                     throw new MetaDataException("Illegal value specified for an INTEGER column: " + values[ixxxxxxxx], var25);
                  }
               }
            }

            return temp;
         }
      }

      return value;
   }

   public static void alterTableDefinition(AlterTableQuery alterTableQuery) throws MetaDataException {
      metaDataInfo.alterTableDefinition(alterTableQuery);
   }

   public static String getMasterTableName(String tableName1, String tableName2) throws MetaDataException {
      if (metaDataInfo.getReferringTableNames(tableName1).contains(tableName2)) {
         return tableName1;
      } else if (metaDataInfo.getReferringTableNames(tableName2).contains(tableName1)) {
         return tableName2;
      } else {
         throw new MetaDataException("No relation found between the TableNames [" + tableName1 + "] and [" + tableName2 + "]");
      }
   }

   public static String getSlaveTableName(String tableName1, String tableName2) throws MetaDataException {
      if (metaDataInfo.getReferringTableNames(tableName1).contains(tableName2)) {
         return tableName2;
      } else if (metaDataInfo.getReferringTableNames(tableName2).contains(tableName1)) {
         return tableName1;
      } else {
         throw new MetaDataException("No relation found between the TableNames [" + tableName1 + "] and [" + tableName2 + "]");
      }
   }

   public static List getMasterTableNames(String tableName) throws MetaDataException {
      TableDefinition tabDef = metaDataInfo.getTableDefinitionByName(tableName);
      List fkList = tabDef.getForeignKeyList();
      return getTableNames(fkList, true);
   }

   public static List getSlaveTableNames(String tableName) throws MetaDataException {
      List fkList = metaDataInfo.getReferringForeignKeyDefinitions(tableName);
      return getTableNames(fkList, false);
   }

   private static List getTableNames(List fkList, boolean isMaster) throws MetaDataException {
      List tableNames = new ArrayList();

      for (int i = 0; fkList != null && i < fkList.size(); i++) {
         ForeignKeyDefinition fkDef = (ForeignKeyDefinition)fkList.get(i);
         String tableName = null;
         if (isMaster) {
            tableName = fkDef.getMasterTableName();
         } else {
            tableName = fkDef.getSlaveTableName();
         }

         if (!tableNames.contains(tableName)) {
            tableNames.add(tableName);
         }
      }

      return tableNames;
   }

   public static String getTemplate(String templateName) {
      return templateNameVsTemplate.getProperty(templateName);
   }

   public static void loadSchemaTemplates(String moduleName) throws IOException, MetaDataException {
      Properties tempTemplates = new Properties();
      String fileName = server_home + "/conf/" + moduleName + "/" + PersistenceInitializer.getConfigurationValue("DBName") + "/SchemaTemplates.conf";
      File file = new File(fileName);
      if (file.exists()) {
         FileInputStream fis = null;

         try {
            fis = new FileInputStream(file);
            tempTemplates.load(fis);
         } finally {
            if (fis != null) {
               fis.close();
            }
         }
      }

      if (templateNameVsTemplate.size() != 0) {
         for (String key : tempTemplates.keySet()) {
            if (templateNameVsTemplate.getProperty(key) != null) {
               throw new MetaDataException("Already a template [" + key + "] with this name exists in one of the SchemaTemplates.conf");
            }
         }
      }

      templateNameVsTemplate.putAll(tempTemplates);
   }

   public static void validateTableDefinition(TableDefinition tableDefinition) throws MetaDataException {
      metaDataInfo.validateTableDefinition(tableDefinition);
   }

   public static void addTemplateInstance(String templateTableName, String instanceId) throws MetaDataException {
      metaDataInfo.addTemplateInstance(templateTableName, instanceId);
   }

   public static boolean removeTemplateInstance(String templateTableName, String instanceId) throws MetaDataException {
      return metaDataInfo.removeTemplateInstance(templateTableName, instanceId);
   }

   public static List<TemplateMetaHandler> getTemplateHandlers() {
      return metaDataInfo.getTemplateHandlers();
   }

   public static TemplateMetaHandler getTemplateHandler(String ddName) throws MetaDataException {
      return metaDataInfo.getTemplateHandler(ddName);
   }

   @Deprecated
   public static int getJavaSQLType(String dataType) {
      return DataTypeUtil.getJavaSQLType(dataType);
   }

   public static void validateAlterTableQuery(AlterTableQuery alterTableQuery) throws MetaDataException {
      metaDataInfo.validateAlterTableQuery(alterTableQuery);
   }

   @Deprecated
   public static void updateCache(DataObject dataObject) throws DataAccessException {
      OUT.log(Level.INFO, "This method(MetadataUtil.updateCache) doesn't do anything. It is retained to handle only backward compatability in Updatemanager .");
   }

   public static List<String> getAllSlaveTableNames(String tableName) throws MetaDataException, DataAccessException {
      List<String> tableNames = new ArrayList<>();
      getAllSlaveTableName(tableName, tableNames);
      return PersistenceUtil.sortTables(tableNames);
   }

   private static void getAllSlaveTableName(String tableName, List<String> listToAddTableNames) throws MetaDataException {
      List<String> slaveTableNames = getSlaveTableNames(tableName);

      for (String slaveName : slaveTableNames) {
         if (!listToAddTableNames.contains(slaveName)) {
            listToAddTableNames.add(slaveName);
         }
      }

      for (String slaveNamex : slaveTableNames) {
         getAllSlaveTableName(slaveNamex, listToAddTableNames);
      }
   }

   @Deprecated
   public static String getSQLTypeAsString(int sqlTypeVal) throws IllegalArgumentException {
      return DataTypeUtil.getSQLTypeAsString(sqlTypeVal);
   }

   public static void clearConstrainsMap() {
      metaDataInfo.clearConstrainsMap();
   }

   public static String getAttribute(String tableName, String columnName, String attributeName) throws MetaDataException {
      return metaDataInfo.getAttribute(tableName, columnName, attributeName);
   }

   public static String getAttribute(String tableName, String attributeName) throws MetaDataException {
      return metaDataInfo.getAttribute(tableName, attributeName);
   }

   public static String getAttribute(String attrName) throws MetaDataException {
      return metaDataInfo.getAttribute(attrName);
   }

   public static boolean isAttributePresentFor(String tableName) throws MetaDataException {
      return metaDataInfo.isAttributePresentFor(tableName);
   }

   public static boolean setAttribute(String tableName, String columnName, String attributeName, String value) throws MetaDataException, IOException, DataAccessException {
      return metaDataInfo.setAttribute(tableName, columnName, attributeName, value);
   }

   public static boolean setAttribute(String tableName, String attributeName, String value) throws MetaDataException, IOException, DataAccessException {
      return metaDataInfo.setAttribute(tableName, attributeName, value);
   }

   private static void initializeCustomAttributeConfigurations() throws Exception {
      if (piiValueHandler == null) {
         String piiValueHandlerClass = PersistenceInitializer.getConfigurationValue("piivaluehandler");
         if (piiValueHandlerClass == null) {
            piiValueHandlerClass = "com.adventnet.db.persistence.metadata.extended.DefaultPiiValueHandler";
         }

         piiValueHandler = (PiiValueHandler)Class.forName(piiValueHandlerClass).newInstance();
      }

      if (customAttrVsValidator.isEmpty()) {
         Properties validators = PersistenceInitializer.getProps("CustomAttributeValidator");
         if (validators != null) {
            for (String extAttr : validators.stringPropertyNames()) {
               String handlerName = validators.getProperty(extAttr);
               if (handlerName != null && !handlerName.isEmpty()) {
                  CustomAttributeValidator handler = (CustomAttributeValidator)Class.forName(handlerName).newInstance();
                  customAttrVsValidator.put(extAttr, handler);
               }
            }
         }

         if (customAttrVsValidator.get("defaultvalidator") == null) {
            customAttrVsValidator.put(
               "defaultvalidator", (CustomAttributeValidator)Class.forName("com.adventnet.db.persistence.metadata.extended.DefaultCAValidator").newInstance()
            );
         }

         if (customAttrVsValidator.get("pii") == null) {
            customAttrVsValidator.put(
               "pii", (CustomAttributeValidator)Class.forName("com.adventnet.db.persistence.metadata.extended.PIIValidator").newInstance()
            );
         }
      }
   }

   public static HashMap<String, String> getCustomAttributes(List<URL> listOfExtendedDDFiles, boolean validate) throws Exception {
      HashMap<String, String> tempCustomAttributes = new HashMap<>();
      initializeCustomAttributeConfigurations();
      if (listOfExtendedDDFiles != null && !listOfExtendedDDFiles.isEmpty()) {
         addAttribute(listOfExtendedDDFiles, validate, tempCustomAttributes);
      }

      return tempCustomAttributes;
   }

   private static void validateAndAddExtendedAttr(Map<String, String> tempCustomAttributes, String attrName, String attrValue) throws MetaDataException {
      String extAttr = attrName.substring(attrName.lastIndexOf(".") + 1);
      CustomAttributeValidator instance = customAttrVsValidator.get(extAttr);
      if (instance == null) {
         instance = customAttrVsValidator.get("defaultvalidator");
      }

      if (instance.validateStaticAttribute(attrName, tempCustomAttributes.get(attrName), attrValue)) {
         tempCustomAttributes.put(attrName, attrValue);
      }
   }

   private static void addAttribute(List<URL> listOfExtendedDDFiles, boolean validate, Map<String, String> tempCustomAttributes) throws IOException, InstantiationException, MetaDataException {
      for (URL filePath : listOfExtendedDDFiles) {
         Properties properties = new Properties();

         try (InputStream is = filePath.openStream()) {
            properties.load(is);
         }

         loadToMap(tempCustomAttributes, properties, validate);
      }
   }

   private static void loadToMap(Map<String, String> tempCustomAttributes, Properties properties, boolean validate) throws MetaDataException {
      for (String key : properties.stringPropertyNames()) {
         if (validate) {
            validateAndAddExtendedAttr(tempCustomAttributes, key, properties.getProperty(key));
         } else {
            tempCustomAttributes.put(key, properties.getProperty(key));
         }
      }
   }

   public static CustomAttributeValidator getValidator(String customAttribute) {
      return customAttrVsValidator.get(customAttribute) != null ? customAttrVsValidator.get(customAttribute) : customAttrVsValidator.get("defaultvalidator");
   }

   public static PiiValueHandler getPiiValueHandler() {
      return piiValueHandler;
   }

   public static void loadCustomAttributes(List<URL> listOfExtendedDDFiles, boolean validate, boolean loadDynamicAttributes) throws Exception {
      metaDataInfo.loadCustomAttributes(listOfExtendedDDFiles, validate, loadDynamicAttributes);
   }

   public static boolean removeAttribute(String tableName, String columnName, String attributeName) throws IOException, DataAccessException, MetaDataException {
      return metaDataInfo.removeAttribute(tableName, columnName, attributeName);
   }

   public static boolean removeAttribute(String tableName, String attributeName) throws IOException, DataAccessException, MetaDataException {
      return metaDataInfo.removeAttribute(tableName, attributeName);
   }

   public static void removeCustomAttributeConfigurations() {
      metaDataInfo.removeCustomAttributeConfigurations();
   }

   static {
      String metaDataClass = Configuration.getString("LocalMetaData") != null
         ? Configuration.getString("LocalMetaData")
         : Configuration.getString("LocalMetaData");
      boolean throughSqlCreation = Boolean.getBoolean("generate.datadic.diffs");
      if (throughSqlCreation) {
         metaDataInfo = new ISUMetaDataInfo();
      } else if (metaDataClass == null) {
         metaDataInfo = new LocalMetaDataInfo();
      } else {
         try {
            metaDataInfo = (MetaDataInfo)Class.forName(metaDataClass).newInstance();
         } catch (Exception var3) {
            OUT.log(Level.SEVERE, "Exception occured while getting the Local interface", (Throwable)var3);
         }
      }
   }
}
