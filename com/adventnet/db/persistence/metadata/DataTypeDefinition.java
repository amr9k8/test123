package com.adventnet.db.persistence.metadata;

import com.adventnet.db.adapter.DTAdapter;
import com.adventnet.db.adapter.DTResultSetAdapter;
import com.adventnet.db.adapter.DTSQLGenerator;
import com.adventnet.db.adapter.DTTransformer;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.persistence.DataTypeValidator;
import com.adventnet.persistence.PersistenceInitializer;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.json.JSONException;
import org.json.JSONObject;

public class DataTypeDefinition {
   private String dataType;
   private String baseType;
   private AllowedValues allowedValues;
   private Object defaultValue;
   private int maxLength = 0;
   private int precision = 0;
   private DataTypeValidator validator = null;
   private DataTypeMetaInfo meta = null;
   private DTAdapter[] dtAdapters = null;
   private DTSQLGenerator[] dtSQLGenerators = null;
   private DTResultSetAdapter[] dtResultSetAdapters = null;
   private DTTransformer[] dtTransformer = null;
   private boolean isValidated = false;
   Map<String, Integer> databaseVsIndex = null;

   public DataTypeDefinition(String dataType, String baseType, int maxLength, int precision, AllowedValues allowedValues, Object defaultValue) {
      if (dataType == null || dataType.equals("")) {
         throw new IllegalArgumentException("Type Name cannot be null");
      } else if (baseType != null && !baseType.equals("")) {
         this.dataType = dataType.toUpperCase(Locale.ENGLISH);
         this.baseType = baseType.toUpperCase(Locale.ENGLISH);
         this.maxLength = maxLength;
         this.precision = precision;
         this.allowedValues = allowedValues;
         MetaDataUtil.getJavaSQLType(this.baseType);
         if (!this.baseType.equals("CHAR") && !this.baseType.equals("NCHAR") && !this.baseType.equals("SCHAR")) {
            if (this.baseType.equals("DECIMAL")) {
               this.maxLength = this.maxLength == 0 ? 15 : this.maxLength;
               this.precision = this.precision == 0 ? 4 : this.precision;
            }
         } else {
            this.maxLength = this.maxLength == 0 ? 50 : this.maxLength;
         }

         if (this.allowedValues != null) {
            this.allowedValues.setMaxSize(this.maxLength);
            this.allowedValues.setDataType(this.baseType);
            this.allowedValues.init();
         }

         this.defaultValue = defaultValue;
      } else {
         throw new IllegalArgumentException("Base Type cannot be null");
      }
   }

   public DataTypeDefinition(String dataType, DataTypeMetaInfo meta) {
      if (dataType != null && !dataType.equals("")) {
         this.dataType = dataType.toUpperCase(Locale.ENGLISH);
         this.meta = meta;
         List<String> databases = new ArrayList<>();
         databases.add("mysql");
         databases.add("postgres");
         databases.add("mssql");
         this.dtAdapters = new DTAdapter[databases.size()];
         this.dtSQLGenerators = new DTSQLGenerator[databases.size()];
         this.dtResultSetAdapters = new DTResultSetAdapter[databases.size()];
         this.dtTransformer = new DTTransformer[databases.size()];
         this.databaseVsIndex = new HashMap<>();
         int index = 0;

         for (String database : databases) {
            this.databaseVsIndex.put(database, index++);
         }
      } else {
         throw new IllegalArgumentException("Type Name cannot be null");
      }
   }

   public String getDataType() {
      return this.dataType;
   }

   public String getBaseType() {
      return this.baseType;
   }

   public AllowedValues getAllowedValues() {
      try {
         return this.allowedValues == null ? null : (AllowedValues)this.allowedValues.clone();
      } catch (CloneNotSupportedException var2) {
         throw new IllegalArgumentException(var2.getMessage(), var2);
      }
   }

   public int getMaxLength() {
      return this.maxLength;
   }

   public int getPrecision() {
      return this.precision;
   }

   public Object getDefaultValue() {
      return this.defaultValue;
   }

   public void validate() {
      if (getBasicDataTypes().contains(this.dataType)) {
         throw new IllegalArgumentException("UDT Data type cannot be a basic datatype supported by framework");
      } else {
         if (this.meta != null) {
            for (String database : this.databaseVsIndex.keySet()) {
               if (this.getDTAdapter(database) != null) {
                  if (this.getDTSQLGenerator(database) == null) {
                     throw new IllegalArgumentException("DTSQLGenerator not defined for the type " + this.dataType + " for database " + database);
                  }

                  if (this.getDTResultSetAdapter(database) == null) {
                     throw new IllegalArgumentException("DTResultSetAdapter not defined for the type " + this.dataType + " for database " + database);
                  }

                  if (this.getDTTransformer(database) == null) {
                     throw new IllegalArgumentException("DTTransformer not defined for the type :: " + this.dataType + " for database " + database);
                  }
               }
            }

            for (String databasex : PersistenceInitializer.getDatabases()) {
               if (this.getDTAdapter(databasex) == null) {
                  throw new IllegalArgumentException(this.dataType + " not defined for database :: " + databasex);
               }
            }
         } else {
            if (this.baseType != null && !getBasicDataTypes().contains(this.baseType)) {
               throw new IllegalArgumentException("BaseType can be a datatype supported by framework");
            }

            if (this.maxLength < -1) {
               throw new IllegalArgumentException("MaxLength can be -1 and above");
            }

            if (this.precision < 0) {
               throw new IllegalArgumentException("Precision can be 0 and above");
            }

            if (this.defaultValue != null) {
               if (this.baseType.equals("BLOB") || this.baseType.equals("SBLOB") || this.baseType.equals("SCHAR")) {
                  throw new IllegalArgumentException("DataType :: " + this.dataType + " with BaseType :: " + this.baseType + " can't have a default value");
               }

               try {
                  MetaDataUtil.validate(this.defaultValue, this.baseType);
               } catch (MetaDataException var3) {
                  throw new IllegalArgumentException(var3.getMessage(), var3);
               }
            }

            if (this.allowedValues != null) {
               this.validateAllowedValues();
               if (this.defaultValue != null) {
                  this.allowedValues.validateInput(this.defaultValue);
               }
            }
         }

         this.isValidated = true;
      }
   }

   public void validateAllowedValues() {
      if (this.allowedValues != null) {
         this.allowedValues.validate();
      }
   }

   @Override
   public String toString() {
      StringBuilder sb = new StringBuilder();
      sb.append("<dataType>");
      sb.append(this.dataType);
      sb.append("</dataType>\n");
      if (this.baseType != null) {
         sb.append("<baseType>");
         sb.append(this.baseType);
         sb.append("</baseType>\n");
         sb.append("<maxLength>");
         sb.append(this.maxLength);
         sb.append("</maxLength>\n");
         sb.append("<precision>");
         sb.append(this.precision);
         sb.append("</precision>\n");
         sb.append("<allowedValues>");
         sb.append(this.allowedValues);
         sb.append("</allowedValues>\n");
         sb.append("<defaultValue>");
         sb.append(this.defaultValue);
         sb.append("</defaultValue>");
      } else {
         sb.append("<meta>");
         sb.append(this.meta.getClass().getCanonicalName());
         sb.append("</meta>\n");

         for (String database : this.databaseVsIndex.keySet()) {
            if (this.getDTAdapter(database) != null) {
               sb.append("<database name=\"");
               sb.append(database);
               sb.append("\">\n");
               sb.append("\t\t<dtadapter>");
               sb.append(this.getDTAdapter(database).getClass().getCanonicalName());
               sb.append("</dtadapter>\n");
               sb.append("\t\t<dtsqlgenerator>");
               sb.append(this.getDTSQLGenerator(database).getClass().getCanonicalName());
               sb.append("</dtsqlgenerator>\n");
               sb.append("\t\t<dtresultsetadapter>");
               sb.append(this.getDTResultSetAdapter(database).getClass().getCanonicalName());
               sb.append("</dtresultsetadapter>\n");
               sb.append("\t\t<dttransformer>");
               sb.append(this.getDTTransformer(database).getClass().getCanonicalName());
               sb.append("</dttransformer>\n");
               sb.append("</database>\n");
            }
         }
      }

      return sb.toString();
   }

   public JSONObject toJSON() throws JSONException {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("datatype", this.dataType);
      if (this.baseType != null) {
         jsonObject.put("baseType", this.baseType);
         jsonObject.put("maxlength", this.maxLength);
         jsonObject.put("precision", this.precision);
         jsonObject.put("allowedvalues", this.allowedValues.toJSON());
         jsonObject.put("defaultvalue", this.defaultValue);
      } else {
         jsonObject.put("meta", this.meta.getClass().getCanonicalName());

         for (String database : this.databaseVsIndex.keySet()) {
            if (this.getDTAdapter(database) != null) {
               jsonObject.put(database + ".dtadapter", this.getDTAdapter(database).getClass().getCanonicalName());
               jsonObject.put(database + ".dtsqlgenerator", this.getDTSQLGenerator(database).getClass().getCanonicalName());
               jsonObject.put(database + ".dtresultsetadapter", this.getDTResultSetAdapter(database).getClass().getCanonicalName());
               jsonObject.put(database + ".dttransformer", this.getDTTransformer(database).getClass().getCanonicalName());
            }
         }
      }

      return jsonObject;
   }

   public void setValidator(DataTypeValidator validator) {
      this.validator = validator;
   }

   public DataTypeValidator getValidator() {
      return this.validator;
   }

   public DTAdapter getDTAdapter(String database) {
      return this.getIndex(database) != -1 ? this.dtAdapters[this.getIndex(database)] : null;
   }

   public void setDTAdapter(DTAdapter dtAdapter, String database) {
      if (this.getIndex(database) != -1) {
         this.dtAdapters[this.getIndex(database)] = dtAdapter;
      }
   }

   public DTSQLGenerator getDTSQLGenerator(String database) {
      return this.getIndex(database) != -1 ? this.dtSQLGenerators[this.getIndex(database)] : null;
   }

   public void setDTSQLGenerator(DTSQLGenerator dtSQLGenerator, String database) {
      if (this.getIndex(database) != -1) {
         this.dtSQLGenerators[this.getIndex(database)] = dtSQLGenerator;
      }
   }

   public DTResultSetAdapter getDTResultSetAdapter(String database) {
      return this.getIndex(database) != -1 ? this.dtResultSetAdapters[this.getIndex(database)] : null;
   }

   public void setDTResultSetAdapter(DTResultSetAdapter dtResultSetAdapter, String database) {
      if (this.getIndex(database) != -1) {
         this.dtResultSetAdapters[this.getIndex(database)] = dtResultSetAdapter;
      }
   }

   public DTTransformer getDTTransformer(String database) {
      return this.getIndex(database) != -1 ? this.dtTransformer[this.getIndex(database)] : null;
   }

   public void setDTTransformer(DTTransformer transformer, String database) {
      if (this.getIndex(database) != -1) {
         this.dtTransformer[this.getIndex(database)] = transformer;
      }
   }

   public DataTypeMetaInfo getMeta() {
      return this.meta;
   }

   private int getIndex(String database) {
      return this.databaseVsIndex.get(database) != null ? this.databaseVsIndex.get(database) : -1;
   }

   public void validateDTAdapters(Connection c, String dbType) {
      if (this.dtAdapters != null) {
         this.getDTAdapter(dbType).validateVersion(c);
      }
   }

   public static List<String> getBasicDataTypes() {
      List<String> dataTypes = new ArrayList<>();
      dataTypes.add("CHAR");
      dataTypes.add("INTEGER");
      dataTypes.add("BIGINT");
      dataTypes.add("BOOLEAN");
      dataTypes.add("DATE");
      dataTypes.add("DATETIME");
      dataTypes.add("TIME");
      dataTypes.add("TIMESTAMP");
      dataTypes.add("BLOB");
      dataTypes.add("FLOAT");
      dataTypes.add("DOUBLE");
      dataTypes.add("TINYINT");
      dataTypes.add("DECIMAL");
      dataTypes.add("SCHAR");
      dataTypes.add("SBLOB");
      dataTypes.add("NCHAR");
      return dataTypes;
   }

   public boolean isValidated() {
      return this.isValidated;
   }
}
