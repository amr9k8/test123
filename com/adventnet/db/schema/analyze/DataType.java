package com.adventnet.db.schema.analyze;

import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import java.sql.Timestamp;
import java.util.logging.Logger;
import org.apache.commons.lang3.StringUtils;

public class DataType {
   private static final Logger LOGGER = Logger.getLogger(DataType.class.getName());

   public static DataType.Type getDBSpecificDataType(SchemaAnalyzerUtil.DBType dbtype, String dataType) {
      switch (dbtype) {
         case MSSQL:
            for (DataType.Mssql msCons : DataType.Mssql.values()) {
               if (msCons.toString().equalsIgnoreCase(dataType)) {
                  return msCons;
               }
            }

            return DataType.Mssql.UNKNOWN;
         case POSTGRES:
            for (DataType.Postgres pgCons : DataType.Postgres.values()) {
               if (pgCons.toString().equalsIgnoreCase(dataType)) {
                  return pgCons;
               }
            }

            return DataType.Postgres.UNKNOWN;
         case FIREBIRD:
            for (DataType.Firebird fbCons : DataType.Firebird.values()) {
               if (fbCons.toString().equalsIgnoreCase(dataType)) {
                  return fbCons;
               }
            }

            return DataType.Firebird.UNKNOWN;
         case MYSQL:
            for (DataType.Mysql myCons : DataType.Mysql.values()) {
               if (myCons.toString().equalsIgnoreCase(dataType)) {
                  return myCons;
               }
            }

            return DataType.Mysql.UNKNOWN;
         default:
            throw new IllegalArgumentException("Unknown DBType [" + dbtype + "] specified.");
      }
   }

   protected static String getDefaultValueFromMetaDataString(String metaString, String dataType) {
      if (metaString != null) {
         String replacedStr = metaString.replace("'", "").replace("(", "").replace(")", "");
         return !dataType.equals("BOOLEAN") ? replacedStr : Boolean.toString(replacedStr.equals("1"));
      } else {
         return metaString;
      }
   }

   protected static String getEquivalentFKConstraintString(String constraintStr) {
      return constraintStr;
   }

   public static String getFKConstraintString(String constraintStr, SchemaAnalyzerUtil.DBType dbType) {
      switch (dbType) {
         case MSSQL:
            return DataType.Mssql.UNKNOWN.getEquivalentFKConstraintString(constraintStr);
         case POSTGRES:
            return DataType.Postgres.UNKNOWN.getEquivalentFKConstraintString(constraintStr);
         case FIREBIRD:
            return DataType.Firebird.UNKNOWN.getEquivalentFKConstraintString(constraintStr);
         case MYSQL:
            return DataType.Mysql.UNKNOWN.getEquivalentFKConstraintString(constraintStr);
         default:
            throw new IllegalArgumentException("Unknown DBType [" + dbType + "] specified.");
      }
   }

   public static enum Firebird implements DataType.Type {
      INTEGER(
         new DataType.Mysql[]{DataType.Mysql.INT},
         new DataType.Postgres[]{DataType.Postgres.INT4, DataType.Postgres.BOOL},
         new DataType.Mssql[]{DataType.Mssql.INT, DataType.Mssql.BIT}
      ),
      BIGINT(new DataType.Mysql[]{DataType.Mysql.BIGINT}, new DataType.Postgres[]{DataType.Postgres.INT8}, new DataType.Mssql[]{DataType.Mssql.BIGINT}),
      DOUBLE_PRECISION(
         new DataType.Mysql[]{DataType.Mysql.DOUBLE},
         new DataType.Postgres[]{DataType.Postgres.FLOAT8},
         new DataType.Mssql[]{DataType.Mssql.FLOAT},
         "DOUBLE PRECISION"
      ),
      FLOAT(new DataType.Mysql[]{DataType.Mysql.FLOAT}, new DataType.Postgres[]{DataType.Postgres.FLOAT4}, new DataType.Mssql[]{DataType.Mssql.REAL}),
      DECIMAL(new DataType.Mysql[]{DataType.Mysql.DECIMAL}, new DataType.Postgres[]{DataType.Postgres.NUMERIC}, new DataType.Mssql[]{DataType.Mssql.DECIMAL}),
      SMALLINT(
         new DataType.Mysql[]{DataType.Mysql.TINYINT},
         new DataType.Postgres[]{DataType.Postgres.SMALLINT, DataType.Postgres.INT2},
         new DataType.Mssql[]{DataType.Mssql.TINYINT}
      ),
      VARCHAR(
         new DataType.Mysql[]{DataType.Mysql.VARCHAR, DataType.Mysql.TEXT},
         new DataType.Postgres[]{DataType.Postgres.CITEXT, DataType.Postgres.BYTEA},
         new DataType.Mssql[]{DataType.Mssql.VARCHAR, DataType.Mssql.NVARCHAR, DataType.Mssql.VARBINARY, DataType.Mssql.TEXT, DataType.Mssql.NTEXT}
      ),
      BLOB(
         new DataType.Mysql[]{DataType.Mysql.BLOB, DataType.Mysql.LONGBLOB},
         new DataType.Postgres[]{DataType.Postgres.BYTEA},
         new DataType.Mssql[]{DataType.Mssql.VARBINARY},
         "BLOB SUB_TYPE 0"
      ),
      BLOB1(
         new DataType.Mysql[]{DataType.Mysql.BLOB, DataType.Mysql.LONGBLOB},
         new DataType.Postgres[]{DataType.Postgres.BYTEA, DataType.Postgres.CITEXT},
         new DataType.Mssql[]{DataType.Mssql.VARBINARY, DataType.Mssql.VARCHAR, DataType.Mssql.TEXT, DataType.Mssql.NVARCHAR, DataType.Mssql.NTEXT},
         "BLOB SUB_TYPE 1"
      ),
      DATE(new DataType.Mysql[]{DataType.Mysql.DATE}, new DataType.Postgres[]{DataType.Postgres.DATE}, new DataType.Mssql[]{DataType.Mssql.DATETIME}),
      TIME(new DataType.Mysql[]{DataType.Mysql.TIME}, new DataType.Postgres[]{DataType.Postgres.TIME}, new DataType.Mssql[]{DataType.Mssql.DATETIME}),
      TIMESTAMP(
         new DataType.Mysql[]{DataType.Mysql.DATETIME}, new DataType.Postgres[]{DataType.Postgres.TIMESTAMP}, new DataType.Mssql[]{DataType.Mssql.DATETIME}
      ),
      UNKNOWN(new DataType.Mysql[0], new DataType.Postgres[0], new DataType.Mssql[0]);

      DataType.Mysql[] mysqlTypes;
      DataType.Postgres[] pgsqlType;
      DataType.Mssql[] mssqlTypes;
      String toString = null;

      private Firebird() {
      }

      private Firebird(DataType.Mysql[] myTypes, DataType.Postgres[] pgTypes, DataType.Mssql[] msType) {
         this.mysqlTypes = myTypes;
         this.pgsqlType = pgTypes;
         this.mssqlTypes = msType;
      }

      private Firebird(DataType.Mysql[] myTypes, DataType.Postgres[] pgTypes, DataType.Mssql[] msType, String stringRepresentation) {
         this.mysqlTypes = myTypes;
         this.pgsqlType = pgTypes;
         this.mssqlTypes = msType;
         this.toString = stringRepresentation;
      }

      @Override
      public boolean contains(SchemaAnalyzerUtil.DBType dbName, DataType.Type dataTypeString) {
         if (UNKNOWN.toString().equals(dataTypeString)) {
            DataType.LOGGER.info("Unknown datatype specified " + dbName + "." + dataTypeString);
            throw new IllegalArgumentException("Unknown datatype specified " + dbName + "." + dataTypeString);
         } else {
            switch (dbName) {
               case MSSQL:
                  return this.isContains(this.mssqlTypes, dataTypeString);
               case POSTGRES:
                  return this.isContains(this.pgsqlType, dataTypeString);
               case FIREBIRD:
               default:
                  return false;
               case MYSQL:
                  return this.isContains(this.mysqlTypes, dataTypeString);
            }
         }
      }

      private boolean isContains(DataType.Type[] dataTypes, DataType.Type dataType) {
         for (DataType.Type type : dataTypes) {
            if (type.toString().equalsIgnoreCase(dataType.toString()) || type == dataType) {
               return true;
            }
         }

         return false;
      }

      @Override
      public String toString() {
         return this.toString != null ? this.toString : super.toString();
      }

      @Override
      public Object getDefaultValue(String valueString) {
         Object defValue = valueString;
         if (this == DATE) {
            try {
               defValue = valueString != null && valueString.length() > 0 ? MetaDataUtil.convert(valueString, this.toString()) : valueString;
            } catch (MetaDataException var4) {
               var4.printStackTrace();
            }
         } else if (this == DECIMAL) {
            defValue = valueString != null && valueString.length() > 0 ? Double.parseDouble(valueString) : valueString;
         }

         return defValue != null && defValue.equals("") ? null : defValue;
      }

      @Override
      public String getDefaultValueFromMetaDataString(String metaString, String dataType) {
         String defVal = DataType.getDefaultValueFromMetaDataString(metaString, dataType);
         return defVal == null
            ? null
            : (dataType.equalsIgnoreCase("INTEGER") ? (defVal.equals("0") ? "false" : (defVal.equals("1") ? "true" : defVal)) : defVal);
      }

      @Override
      public String getEquivalentFKConstraintString(String constraintStr) {
         return DataType.getEquivalentFKConstraintString(constraintStr);
      }
   }

   public static enum Mssql implements DataType.Type {
      INT(new DataType.Mysql[]{DataType.Mysql.INT}, new DataType.Postgres[]{DataType.Postgres.INT4}, new DataType.Firebird[]{DataType.Firebird.INTEGER}),
      BIGINT(new DataType.Mysql[]{DataType.Mysql.BIGINT}, new DataType.Postgres[]{DataType.Postgres.INT8}, new DataType.Firebird[]{DataType.Firebird.BIGINT}),
      FLOAT(
         new DataType.Mysql[]{DataType.Mysql.DOUBLE},
         new DataType.Postgres[]{DataType.Postgres.FLOAT8, DataType.Postgres.FLOAT4},
         new DataType.Firebird[]{DataType.Firebird.DOUBLE_PRECISION}
      ),
      REAL(new DataType.Mysql[]{DataType.Mysql.FLOAT}, new DataType.Postgres[]{DataType.Postgres.FLOAT4}, new DataType.Firebird[]{DataType.Firebird.FLOAT}),
      DECIMAL(
         new DataType.Mysql[]{DataType.Mysql.DECIMAL}, new DataType.Postgres[]{DataType.Postgres.NUMERIC}, new DataType.Firebird[]{DataType.Firebird.DECIMAL}
      ),
      TINYINT(
         new DataType.Mysql[]{DataType.Mysql.TINYINT},
         new DataType.Postgres[]{DataType.Postgres.SMALLINT, DataType.Postgres.INT2},
         new DataType.Firebird[]{DataType.Firebird.SMALLINT}
      ),
      BIT(
         new DataType.Mysql[]{DataType.Mysql.TINYINT},
         new DataType.Postgres[]{DataType.Postgres.BOOL, DataType.Postgres.INT2, DataType.Postgres.SMALLINT},
         new DataType.Firebird[]{DataType.Firebird.INTEGER}
      ),
      VARCHAR(
         new DataType.Mysql[]{DataType.Mysql.VARCHAR, DataType.Mysql.TEXT, DataType.Mysql.LONGTEXT},
         new DataType.Postgres[]{DataType.Postgres.CITEXT, DataType.Postgres.TEXT},
         new DataType.Firebird[]{DataType.Firebird.VARCHAR}
      ),
      UNIQUEIDENTIFIER(
         new DataType.Mysql[]{DataType.Mysql.BINARY}, new DataType.Postgres[]{DataType.Postgres.UUID}, new DataType.Firebird[]{DataType.Firebird.VARCHAR}
      ),
      NVARCHAR(
         new DataType.Mysql[]{DataType.Mysql.VARCHAR, DataType.Mysql.TEXT, DataType.Mysql.LONGTEXT},
         new DataType.Postgres[]{DataType.Postgres.CITEXT},
         new DataType.Firebird[]{DataType.Firebird.VARCHAR}
      ),
      VARBINARY(
         new DataType.Mysql[]{DataType.Mysql.BLOB, DataType.Mysql.LONGBLOB},
         new DataType.Postgres[]{DataType.Postgres.BYTEA},
         new DataType.Firebird[]{DataType.Firebird.BLOB}
      ),
      IMAGE(
         new DataType.Mysql[]{DataType.Mysql.BLOB, DataType.Mysql.LONGBLOB},
         new DataType.Postgres[]{DataType.Postgres.BYTEA},
         new DataType.Firebird[]{DataType.Firebird.BLOB}
      ),
      DATETIME(
         new DataType.Mysql[]{DataType.Mysql.DATE, DataType.Mysql.TIME, DataType.Mysql.TIMESTAMP, DataType.Mysql.DATETIME},
         new DataType.Postgres[]{DataType.Postgres.DATE, DataType.Postgres.TIME, DataType.Postgres.TIMESTAMP},
         new DataType.Firebird[]{DataType.Firebird.DATE, DataType.Firebird.TIME, DataType.Firebird.TIMESTAMP}
      ),
      TEXT(
         new DataType.Mysql[]{DataType.Mysql.TEXT, DataType.Mysql.LONGTEXT},
         new DataType.Postgres[]{DataType.Postgres.CITEXT},
         new DataType.Firebird[]{DataType.Firebird.VARCHAR}
      ),
      NTEXT(
         new DataType.Mysql[]{DataType.Mysql.TEXT, DataType.Mysql.LONGTEXT},
         new DataType.Postgres[]{DataType.Postgres.CITEXT},
         new DataType.Firebird[]{DataType.Firebird.VARCHAR}
      ),
      UNKNOWN(new DataType.Mysql[0], new DataType.Postgres[0], new DataType.Firebird[0]);

      DataType.Mysql[] mysqlTypes;
      DataType.Postgres[] pgsqlType;
      DataType.Firebird[] firebirdTypes;
      String toString = null;

      private Mssql() {
      }

      private Mssql(DataType.Mysql[] myTypes, DataType.Postgres[] pgTypes, DataType.Firebird[] fbType) {
         this.mysqlTypes = myTypes;
         this.pgsqlType = pgTypes;
         this.firebirdTypes = fbType;
      }

      private Mssql(DataType.Mysql[] myTypes, DataType.Postgres[] pgTypes, DataType.Firebird[] fbType, String stringRepresentation) {
         this.mysqlTypes = myTypes;
         this.pgsqlType = pgTypes;
         this.firebirdTypes = fbType;
         this.toString = stringRepresentation;
      }

      @Override
      public boolean contains(SchemaAnalyzerUtil.DBType dbName, DataType.Type dataTypeString) {
         if (UNKNOWN.toString().equals(dataTypeString)) {
            DataType.LOGGER.info("Unknown datatype specified " + dbName + "." + dataTypeString);
            throw new IllegalArgumentException("Unknown datatype specified " + dbName + "." + dataTypeString);
         } else {
            switch (dbName) {
               case POSTGRES:
                  return this.isContains(this.pgsqlType, dataTypeString);
               case FIREBIRD:
                  return this.isContains(this.firebirdTypes, dataTypeString);
               case MYSQL:
                  return this.isContains(this.mysqlTypes, dataTypeString);
               default:
                  return false;
            }
         }
      }

      private boolean isContains(DataType.Type[] dataTypes, DataType.Type dataType) {
         for (DataType.Type type : dataTypes) {
            if (type.toString().equalsIgnoreCase(dataType.toString()) || type == dataType) {
               return true;
            }
         }

         return false;
      }

      @Override
      public String toString() {
         return this.toString != null ? this.toString : super.toString();
      }

      @Override
      public Object getDefaultValue(String valueString) {
         Object defValue = valueString;
         if (this == DECIMAL) {
            defValue = valueString != null ? Double.parseDouble(valueString) : valueString;
         } else if (this == DATETIME) {
            try {
               defValue = valueString != null && valueString.length() > 0 ? MetaDataUtil.convert(valueString, this.toString()) : valueString;
            } catch (MetaDataException var12) {
               try {
                  defValue = valueString != null && valueString.length() > 0 ? MetaDataUtil.convert(valueString, "DATE") : valueString;
               } catch (MetaDataException var11) {
                  try {
                     defValue = valueString != null && valueString.length() > 0 ? MetaDataUtil.convert(valueString, "TIMESTAMP") : valueString;
                  } catch (MetaDataException var10) {
                     try {
                        defValue = valueString != null && valueString.length() > 0 ? MetaDataUtil.convert(valueString, "TIME") : valueString;
                     } catch (MetaDataException var9) {
                        var9.printStackTrace();
                     }
                  }
               }
            }
         } else if (this == REAL) {
            try {
               defValue = valueString != null && valueString.length() > 0 ? MetaDataUtil.convert(valueString, "FLOAT") : valueString;
            } catch (MetaDataException var8) {
               var8.printStackTrace();
            }
         } else if (this == FLOAT) {
            try {
               defValue = valueString != null && valueString.length() > 0 ? MetaDataUtil.convert(valueString, "DOUBLE") : valueString;
            } catch (MetaDataException var7) {
               var7.printStackTrace();
            }
         }

         return defValue != null && defValue.equals("") ? null : defValue;
      }

      @Override
      public String getDefaultValueFromMetaDataString(String metaString, String dataType) {
         String defVal = DataType.getDefaultValueFromMetaDataString(metaString, dataType);
         return defVal == null
            ? null
            : (
               dataType.equalsIgnoreCase("DATETIME") && defVal.equals("1970-01-01 05:30:00.0")
                  ? "1970-01-01 05:30:00"
                  : (dataType.equalsIgnoreCase("DOUBLE") && defVal.equals("0.0") ? "0" : defVal)
            );
      }

      @Override
      public String getEquivalentFKConstraintString(String constraintStr) {
         return "".equalsIgnoreCase(constraintStr) ? "ON DELETE CASCADE" : DataType.getEquivalentFKConstraintString(constraintStr);
      }
   }

   public static enum Mysql implements DataType.Type {
      INT(new DataType.Mssql[]{DataType.Mssql.INT}, new DataType.Postgres[]{DataType.Postgres.INT4}, new DataType.Firebird[]{DataType.Firebird.INTEGER}),
      BIGINT(new DataType.Mssql[]{DataType.Mssql.BIGINT}, new DataType.Postgres[]{DataType.Postgres.INT8}, new DataType.Firebird[]{DataType.Firebird.BIGINT}),
      DOUBLE(
         new DataType.Mssql[]{DataType.Mssql.FLOAT},
         new DataType.Postgres[]{DataType.Postgres.FLOAT8},
         new DataType.Firebird[]{DataType.Firebird.DOUBLE_PRECISION}
      ),
      FLOAT(
         new DataType.Mssql[]{DataType.Mssql.REAL, DataType.Mssql.FLOAT},
         new DataType.Postgres[]{DataType.Postgres.FLOAT4},
         new DataType.Firebird[]{DataType.Firebird.FLOAT}
      ),
      DECIMAL(
         new DataType.Mssql[]{DataType.Mssql.DECIMAL}, new DataType.Postgres[]{DataType.Postgres.NUMERIC}, new DataType.Firebird[]{DataType.Firebird.DECIMAL}
      ),
      TINYINT(
         new DataType.Mssql[]{DataType.Mssql.TINYINT, DataType.Mssql.BIT},
         new DataType.Postgres[]{DataType.Postgres.SMALLINT, DataType.Postgres.BOOL, DataType.Postgres.INT2},
         new DataType.Firebird[]{DataType.Firebird.SMALLINT, DataType.Firebird.INTEGER}
      ),
      BIT(
         new DataType.Mssql[]{DataType.Mssql.TINYINT, DataType.Mssql.BIT},
         new DataType.Postgres[]{DataType.Postgres.SMALLINT, DataType.Postgres.BOOL, DataType.Postgres.INT2},
         new DataType.Firebird[]{DataType.Firebird.SMALLINT, DataType.Firebird.INTEGER}
      ),
      VARCHAR(
         new DataType.Mssql[]{DataType.Mssql.VARCHAR, DataType.Mssql.NVARCHAR},
         new DataType.Postgres[]{DataType.Postgres.CITEXT},
         new DataType.Firebird[]{DataType.Firebird.VARCHAR}
      ),
      TEXT(
         new DataType.Mssql[]{DataType.Mssql.VARCHAR, DataType.Mssql.NVARCHAR, DataType.Mssql.TEXT, DataType.Mssql.NTEXT},
         new DataType.Postgres[]{DataType.Postgres.CITEXT},
         new DataType.Firebird[]{DataType.Firebird.VARCHAR, DataType.Firebird.BLOB}
      ),
      LONGTEXT(
         new DataType.Mssql[]{DataType.Mssql.VARCHAR, DataType.Mssql.TEXT},
         new DataType.Postgres[]{DataType.Postgres.CITEXT},
         new DataType.Firebird[]{DataType.Firebird.BLOB}
      ),
      BLOB(
         new DataType.Mssql[]{DataType.Mssql.VARBINARY, DataType.Mssql.IMAGE},
         new DataType.Postgres[]{DataType.Postgres.BYTEA},
         new DataType.Firebird[]{DataType.Firebird.VARCHAR, DataType.Firebird.BLOB}
      ),
      LONGBLOB(
         new DataType.Mssql[]{DataType.Mssql.VARBINARY, DataType.Mssql.IMAGE},
         new DataType.Postgres[]{DataType.Postgres.BYTEA},
         new DataType.Firebird[]{DataType.Firebird.BLOB}
      ),
      DATE(new DataType.Mssql[]{DataType.Mssql.DATETIME}, new DataType.Postgres[]{DataType.Postgres.DATE}, new DataType.Firebird[]{DataType.Firebird.DATE}),
      TIME(
         new DataType.Mssql[]{DataType.Mssql.DATETIME},
         new DataType.Postgres[]{DataType.Postgres.TIMESTAMP, DataType.Postgres.TIME},
         new DataType.Firebird[]{DataType.Firebird.TIMESTAMP}
      ),
      TIMESTAMP(
         new DataType.Mssql[]{DataType.Mssql.DATETIME},
         new DataType.Postgres[]{DataType.Postgres.TIMESTAMP},
         new DataType.Firebird[]{DataType.Firebird.TIMESTAMP}
      ),
      DATETIME(
         new DataType.Mssql[]{DataType.Mssql.DATETIME},
         new DataType.Postgres[]{DataType.Postgres.TIMESTAMP},
         new DataType.Firebird[]{DataType.Firebird.TIMESTAMP}
      ),
      BINARY(
         new DataType.Mssql[]{DataType.Mssql.UNIQUEIDENTIFIER},
         new DataType.Postgres[]{DataType.Postgres.UUID},
         new DataType.Firebird[]{DataType.Firebird.VARCHAR}
      ),
      UNKNOWN(new DataType.Mssql[0], new DataType.Postgres[0], new DataType.Firebird[0]);

      DataType.Mssql[] mssqlTypes;
      DataType.Postgres[] postgresType;
      DataType.Firebird[] firebirdTypes;

      private Mysql(DataType.Mssql[] msTypes, DataType.Postgres[] pgTypes, DataType.Firebird[] fbTypes) {
         this.mssqlTypes = msTypes;
         this.postgresType = pgTypes;
         this.firebirdTypes = fbTypes;
      }

      private Mysql() {
      }

      @Override
      public boolean contains(SchemaAnalyzerUtil.DBType dbName, DataType.Type dataTypeString) {
         if (UNKNOWN.toString().equals(dataTypeString)) {
            DataType.LOGGER.info("Unknown datatype specified " + dbName + "." + dataTypeString);
            throw new IllegalArgumentException("Unknown datatype specified " + dbName + "." + dataTypeString);
         } else {
            switch (dbName) {
               case MSSQL:
                  return this.isContains(this.mssqlTypes, dataTypeString);
               case POSTGRES:
                  return this.isContains(this.postgresType, dataTypeString);
               case FIREBIRD:
                  return this.isContains(this.firebirdTypes, dataTypeString);
               default:
                  return false;
            }
         }
      }

      private boolean isContains(DataType.Type[] dataTypes, DataType.Type dataType) {
         for (DataType.Type type : dataTypes) {
            if (type.toString().equalsIgnoreCase(dataType.toString())) {
               return true;
            }
         }

         return false;
      }

      @Override
      public Object getDefaultValue(String valueString) {
         Object defValue = valueString;
         if (this == DATE) {
            try {
               defValue = "0000-00-00".equals(valueString)
                  ? null
                  : (valueString != null && valueString.length() > 0 ? MetaDataUtil.convert(valueString, this.toString()) : valueString);
            } catch (MetaDataException var5) {
               var5.printStackTrace();
            }
         } else if (this == TIMESTAMP || this == TIME || this == DATETIME || this == DOUBLE || this == FLOAT) {
            try {
               defValue = "0000-00-00 00:00:00".equals(valueString)
                  ? null
                  : (valueString != null && valueString.length() > 0 ? MetaDataUtil.convert(valueString, this.toString()) : valueString);
            } catch (MetaDataException var4) {
               var4.printStackTrace();
            }
         } else if (this == DECIMAL) {
            defValue = valueString != null && !valueString.equals("") ? Double.parseDouble(valueString) : valueString;
         }

         return defValue != null && defValue.equals("") ? null : defValue;
      }

      @Override
      public String getDefaultValueFromMetaDataString(String metaString, String dataType) {
         String defVal = DataType.getDefaultValueFromMetaDataString(metaString, dataType);
         return defVal == null ? null : (defVal.equalsIgnoreCase("CURRENT_TIMESTAMP") ? null : defVal);
      }

      @Override
      public String getEquivalentFKConstraintString(String constraintStr) {
         return DataType.getEquivalentFKConstraintString(constraintStr);
      }
   }

   public static enum Postgres implements DataType.Type {
      INT4(new DataType.Mysql[]{DataType.Mysql.INT}, new DataType.Mssql[]{DataType.Mssql.INT}, new DataType.Firebird[]{DataType.Firebird.INTEGER}),
      INT8(new DataType.Mysql[]{DataType.Mysql.BIGINT}, new DataType.Mssql[]{DataType.Mssql.BIGINT}, new DataType.Firebird[]{DataType.Firebird.BIGINT}),
      FLOAT8(
         new DataType.Mysql[]{DataType.Mysql.DOUBLE}, new DataType.Mssql[]{DataType.Mssql.FLOAT}, new DataType.Firebird[]{DataType.Firebird.DOUBLE_PRECISION}
      ),
      FLOAT4(
         new DataType.Mysql[]{DataType.Mysql.FLOAT},
         new DataType.Mssql[]{DataType.Mssql.REAL, DataType.Mssql.FLOAT},
         new DataType.Firebird[]{DataType.Firebird.FLOAT}
      ),
      NUMERIC(new DataType.Mysql[]{DataType.Mysql.DECIMAL}, new DataType.Mssql[]{DataType.Mssql.DECIMAL}, new DataType.Firebird[]{DataType.Firebird.DECIMAL}),
      SMALLINT(new DataType.Mysql[]{DataType.Mysql.TINYINT}, new DataType.Mssql[]{DataType.Mssql.TINYINT}, new DataType.Firebird[]{DataType.Firebird.SMALLINT}),
      INT2(new DataType.Mysql[]{DataType.Mysql.TINYINT}, new DataType.Mssql[]{DataType.Mssql.TINYINT}, new DataType.Firebird[]{DataType.Firebird.SMALLINT}),
      BOOL(
         new DataType.Mysql[]{DataType.Mysql.TINYINT, DataType.Mysql.BIT},
         new DataType.Mssql[]{DataType.Mssql.BIT},
         new DataType.Firebird[]{DataType.Firebird.INTEGER}
      ),
      CITEXT(
         new DataType.Mysql[]{DataType.Mysql.VARCHAR, DataType.Mysql.TEXT, DataType.Mysql.LONGTEXT},
         new DataType.Mssql[]{DataType.Mssql.VARCHAR, DataType.Mssql.NVARCHAR, DataType.Mssql.TEXT, DataType.Mssql.NTEXT},
         new DataType.Firebird[]{DataType.Firebird.VARCHAR}
      ),
      UUID(
         new DataType.Mysql[]{DataType.Mysql.BINARY}, new DataType.Mssql[]{DataType.Mssql.UNIQUEIDENTIFIER}, new DataType.Firebird[]{DataType.Firebird.VARCHAR}
      ),
      BYTEA(
         new DataType.Mysql[]{DataType.Mysql.BLOB, DataType.Mysql.LONGBLOB},
         new DataType.Mssql[]{DataType.Mssql.VARBINARY, DataType.Mssql.IMAGE},
         new DataType.Firebird[]{DataType.Firebird.BLOB}
      ),
      DATE(new DataType.Mysql[]{DataType.Mysql.DATE}, new DataType.Mssql[]{DataType.Mssql.DATETIME}, new DataType.Firebird[]{DataType.Firebird.DATE}),
      TIME(new DataType.Mysql[]{DataType.Mysql.TIME}, new DataType.Mssql[]{DataType.Mssql.DATETIME}, new DataType.Firebird[]{DataType.Firebird.TIME}),
      TIMESTAMP(
         new DataType.Mysql[]{DataType.Mysql.TIMESTAMP, DataType.Mysql.DATETIME},
         new DataType.Mssql[]{DataType.Mssql.DATETIME},
         new DataType.Firebird[]{DataType.Firebird.TIMESTAMP}
      ),
      TEXT(
         new DataType.Mysql[]{DataType.Mysql.VARCHAR, DataType.Mysql.TEXT, DataType.Mysql.LONGTEXT},
         new DataType.Mssql[]{DataType.Mssql.VARCHAR, DataType.Mssql.NVARCHAR, DataType.Mssql.TEXT, DataType.Mssql.NTEXT},
         new DataType.Firebird[]{DataType.Firebird.VARCHAR}
      ),
      UNKNOWN(new DataType.Mysql[0], new DataType.Mssql[0], new DataType.Firebird[0]);

      DataType.Mysql[] mysqlTypes;
      DataType.Mssql[] mssqlType;
      DataType.Firebird[] firebirdTypes;
      String toString = null;

      private Postgres() {
      }

      private Postgres(DataType.Mysql[] myTypes, DataType.Mssql[] msTypes, DataType.Firebird[] fbType) {
         this.mysqlTypes = myTypes;
         this.mssqlType = msTypes;
         this.firebirdTypes = fbType;
      }

      private Postgres(DataType.Mysql[] myTypes, DataType.Mssql[] msTypes, DataType.Firebird[] fbType, String stringRepresentation) {
         this.mysqlTypes = myTypes;
         this.mssqlType = msTypes;
         this.firebirdTypes = fbType;
         this.toString = stringRepresentation;
      }

      @Override
      public boolean contains(SchemaAnalyzerUtil.DBType dbName, DataType.Type dataTypeString) {
         if (UNKNOWN.toString().equals(dataTypeString)) {
            DataType.LOGGER.info("Unknown datatype specified " + dbName + "." + dataTypeString);
            throw new IllegalArgumentException("Unknown datatype specified " + dbName + "." + dataTypeString);
         } else {
            switch (dbName) {
               case MSSQL:
                  return this.isContains(this.mssqlType, dataTypeString);
               case POSTGRES:
               default:
                  return false;
               case FIREBIRD:
                  return this.isContains(this.firebirdTypes, dataTypeString);
               case MYSQL:
                  return this.isContains(this.mysqlTypes, dataTypeString);
            }
         }
      }

      private boolean isContains(DataType.Type[] dataTypes, DataType.Type dataType) {
         for (DataType.Type type : dataTypes) {
            if (type.toString().equalsIgnoreCase(dataType.toString()) || type == dataType) {
               return true;
            }
         }

         return false;
      }

      @Override
      public String toString() {
         return this.toString != null ? this.toString : super.toString();
      }

      @Override
      public Object getDefaultValue(String valueString) {
         Object defValue = valueString;
         if (this == DATE || this == TIME) {
            try {
               defValue = valueString != null && valueString.length() > 0 ? MetaDataUtil.convert(valueString, this.toString()) : valueString;
            } catch (MetaDataException var7) {
               var7.printStackTrace();
            }
         } else if (this == TIMESTAMP) {
            try {
               if (!StringUtils.isEmpty(valueString)) {
                  Timestamp ts = (Timestamp)MetaDataUtil.convert(valueString, this.toString());
                  if (ts != null) {
                     ts.setNanos(0);
                  }

                  return ts;
               }

               defValue = valueString;
            } catch (MetaDataException var4) {
               var4.printStackTrace();
            }
         } else if (this == BOOL) {
            defValue = valueString != null
               ? (valueString.equalsIgnoreCase("true") ? "1" : (valueString.equalsIgnoreCase("false") ? "0" : valueString))
               : valueString;
         } else if (this == FLOAT4) {
            try {
               defValue = valueString != null && valueString.length() > 0 ? MetaDataUtil.convert(valueString, "FLOAT") : valueString;
            } catch (MetaDataException var6) {
               var6.printStackTrace();
            }
         } else if (this == FLOAT8) {
            try {
               defValue = valueString != null && valueString.length() > 0 ? MetaDataUtil.convert(valueString, "DOUBLE") : valueString;
            } catch (MetaDataException var5) {
               var5.printStackTrace();
            }
         } else if (this == NUMERIC) {
            defValue = valueString != null ? Double.parseDouble(valueString) : valueString;
         }

         return defValue != null && defValue.equals("") ? null : defValue;
      }

      @Override
      public String getDefaultValueFromMetaDataString(String metaString, String dataType) {
         return dataType.equals("BOOLEAN") && metaString != null
            ? Boolean.toString(Boolean.valueOf(metaString.replace("'", "").replace("(", "").replace(")", "")))
            : DataType.getDefaultValueFromMetaDataString(metaString != null ? metaString.replaceAll("::.*$", "") : metaString, dataType);
      }

      @Override
      public String getEquivalentFKConstraintString(String constraintStr) {
         return DataType.getEquivalentFKConstraintString(constraintStr);
      }
   }

   interface Type {
      boolean contains(SchemaAnalyzerUtil.DBType var1, DataType.Type var2);

      Object getDefaultValue(String var1);

      String getDefaultValueFromMetaDataString(String var1, String var2);

      String getEquivalentFKConstraintString(String var1);
   }
}
