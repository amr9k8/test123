package com.adventnet.db.persistence.metadata;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.zoho.mickey.api.DataTypeUtil;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ColumnDefinition implements Serializable, Cloneable {
   public static final String CHAR = "CHAR";
   public static final String INTEGER = "INTEGER";
   public static final String BIGINT = "BIGINT";
   public static final String BOOLEAN = "BOOLEAN";
   public static final String DATE = "DATE";
   public static final String DATETIME = "DATETIME";
   public static final String TIME = "TIME";
   public static final String TIMESTAMP = "TIMESTAMP";
   public static final String BLOB = "BLOB";
   public static final String FLOAT = "FLOAT";
   public static final String DOUBLE = "DOUBLE";
   public static final String TINYINT = "TINYINT";
   public static final String DECIMAL = "DECIMAL";
   public static final String SCHAR = "SCHAR";
   public static final String SBLOB = "SBLOB";
   public static final String NCHAR = "NCHAR";
   public static final String DCJSON = "DCJSON";
   private static final Logger out = Logger.getLogger(ColumnDefinition.class.getName());
   private String columnName;
   private String dataType;
   private int precision = 0;
   private int sqlType;
   private int maxLength = 0;
   private Object defaultValue = null;
   private AllowedValues allowedValues = null;
   private boolean nullable = true;
   private List constraints = null;
   private boolean unique;
   private String tableName;
   private boolean key;
   private boolean encrypted = false;
   private UniqueValueGeneration uniqueValueGeneration = null;
   private boolean isDynamic = false;
   private String physicalColumn = null;
   private String displayName;
   private String piiKey = null;
   private Long columnID = null;
   private ColumnDefinition rootColumn = null;
   private String description;
   private ColumnDefinition parentColumnDefn = null;
   private ColumnDefinition childColumnDefn = null;
   private int index = -1;
   private long metaDigest;

   public void setColumnID(Long id) {
      this.columnID = id;
   }

   @Deprecated
   public Long getColumnID() {
      return this.columnID;
   }

   @Override
   public Object clone() throws CloneNotSupportedException {
      ColumnDefinition copy = (ColumnDefinition)super.clone();
      if (this.constraints != null) {
         copy.constraints = new ArrayList(this.constraints);
      }

      if (this.allowedValues != null) {
         copy.allowedValues = (AllowedValues)this.allowedValues.clone();
      }

      return copy;
   }

   public void setTemplateName(String templateName) {
   }

   public ColumnDefinition getRootColumn() {
      return this.rootColumn;
   }

   public void setRootColumn(ColumnDefinition cd) {
      this.rootColumn = cd;
   }

   public String getDisplayName() {
      if (this.displayName == null) {
         this.displayName = this.columnName;
      }

      return this.displayName;
   }

   public void setDisplayName(String v) {
      this.displayName = v;
   }

   public String getDescription() {
      return this.description;
   }

   public void setDescription(String v) {
      this.description = v;
   }

   public String getTableName() {
      return this.tableName;
   }

   public void setTableName(String tableName) {
      this.tableName = tableName;
   }

   public String getColumnName() {
      return this.columnName;
   }

   public void setColumnName(String columnName) {
      this.columnName = columnName;
   }

   public String getDataType() {
      return this.dataType;
   }

   public void setDataType(String dataType) {
      dataType = dataType.toUpperCase(Locale.ENGLISH);
      this.dataType = dataType;
      DataTypeDefinition udt = DataTypeManager.getDataTypeDefinition(dataType);
      if (DataTypeUtil.isEDT(dataType)) {
         this.allowedValues = udt.getAllowedValues();
         this.sqlType = MetaDataUtil.getJavaSQLType(udt.getBaseType());
         this.maxLength = this.maxLength == 0 ? udt.getMaxLength() : this.maxLength;
         this.precision = this.precision == 0 ? udt.getPrecision() : this.precision;
         this.encrypted = udt.getBaseType().equals("SCHAR") || udt.getBaseType().equals("SBLOB");
         this.defaultValue = udt.getDefaultValue();
      } else if (DataTypeUtil.isUDT(dataType)) {
         this.sqlType = MetaDataUtil.getJavaSQLType(dataType);
         this.maxLength = udt.getMeta().getMaxLength(this.maxLength);
         this.precision = udt.getMeta().getPrecision(this.precision);
         this.encrypted = udt.getMeta().isEncrypted();
      } else {
         this.sqlType = MetaDataUtil.getJavaSQLType(dataType);
         this.encrypted = dataType.equals("SCHAR") || dataType.equals("SBLOB");
         if (!this.dataType.equals("CHAR") && !this.dataType.equals("NCHAR") && !this.dataType.equals("SCHAR")) {
            if (!dataType.equals("BIGINT") && !dataType.equals("INTEGER") && this.dataType.equals("DECIMAL")) {
               this.maxLength = this.maxLength == 0 ? 16 : this.maxLength;
               this.precision = this.precision == 0 ? 4 : this.precision;
            }
         } else {
            this.maxLength = this.maxLength == 0 ? 50 : this.maxLength;
         }
      }
   }

   public int getPrecision() {
      return this.precision;
   }

   public void setPrecision(int decimalPlaces) {
      this.precision = decimalPlaces;
   }

   public int getSQLType() {
      return this.sqlType;
   }

   public void setSQLType(int sqlType) {
      this.sqlType = sqlType;
   }

   public int getMaxLength() {
      return this.maxLength;
   }

   public void setMaxLength(int maxLength) {
      this.maxLength = maxLength;
   }

   public Object getDefaultValue() {
      return this.defaultValue;
   }

   public void setDefaultValue(Object defaultValue) throws MetaDataException {
      this.defaultValue = defaultValue;
   }

   public AllowedValues getAllowedValues() {
      return this.allowedValues;
   }

   public void validateAllowedValues() {
      if (this.allowedValues != null) {
         if (DataTypeUtil.isUDT(this.dataType)) {
            DataTypeManager.getDataType(this.dataType).getMeta().validateAllowedValues(this.allowedValues);
         } else {
            this.allowedValues.validate();
         }
      }
   }

   public void validateUniqueValueGeneration() {
      if (this.uniqueValueGeneration != null) {
         this.uniqueValueGeneration.validate();
      }
   }

   public void init() {
      if (this.allowedValues != null) {
         this.allowedValues.setTableName(this.tableName);
         this.allowedValues.setColumnName(this.columnName);
         if (DataTypeUtil.isEDT(this.dataType)) {
            this.allowedValues.setDataType(DataTypeManager.getDataTypeDefinition(this.dataType).getBaseType());
         } else if (DataTypeUtil.isUDT(this.dataType)) {
            this.allowedValues.setDataType(MetaDataUtil.getSQLTypeAsString(DataTypeManager.getSQLType(this.dataType)));
         } else {
            this.allowedValues.setDataType(this.dataType);
         }

         this.allowedValues.setMaxSize(this.maxLength);
         this.allowedValues.init();
      }

      if (this.defaultValue != null && this.defaultValue instanceof String) {
         try {
            this.defaultValue = convert((String)this.defaultValue, this.dataType);
         } catch (MetaDataException var2) {
            throw new IllegalArgumentException(var2.getMessage());
         }
      }
   }

   public void setAllowedValues(AllowedValues allowedValues) {
      this.allowedValues = allowedValues;
   }

   public boolean isNullable() {
      return this.nullable;
   }

   public void setNullable(boolean nullable) {
      this.nullable = nullable;
   }

   public boolean isUnique() {
      return this.unique;
   }

   public void setUnique(boolean unique) {
      this.unique = unique;
   }

   public List getConstraints() {
      return this.constraints;
   }

   public void setConstraints(List constraints) {
      this.constraints = constraints;
   }

   public boolean isKey() {
      return this.key;
   }

   public void setKey(boolean flag) {
      this.key = flag;
   }

   public boolean isEncryptedColumn() {
      return this.encrypted;
   }

   public UniqueValueGeneration getUniqueValueGeneration() {
      return this.uniqueValueGeneration;
   }

   public void setUniqueValueGeneration(UniqueValueGeneration v) {
      this.uniqueValueGeneration = v;
   }

   public boolean matches(ColumnDefinition toMatch) {
      if (DataTypeUtil.isUDT(toMatch.dataType)) {
         if (!DataTypeManager.getDataTypeDefinition(toMatch.dataType).getMeta().isReferenceable()) {
            throw new IllegalArgumentException("Datatype " + toMatch.dataType + " cannot be used as referenced column.");
         } else {
            List<String> dataTypes = DataTypeManager.getDataTypeDefinition(toMatch.dataType).getMeta().referenceableTypes();
            return this.dataType.equals(toMatch.dataType) || dataTypes != null && dataTypes.contains(this.dataType);
         }
      } else if (DataTypeUtil.isUDT(this.dataType)) {
         if (!DataTypeManager.getDataTypeDefinition(this.dataType).getMeta().isReferenceable()) {
            throw new IllegalArgumentException("Datatype " + this.dataType + " cannot be used in foreign key relation.");
         } else {
            List<String> dataTypes = DataTypeManager.getDataTypeDefinition(this.dataType).getMeta().referenceableTypes();
            return this.dataType.equals(toMatch.dataType) || dataTypes != null && dataTypes.contains(toMatch.dataType);
         }
      } else {
         return this == toMatch ? true : this.dataType.equals(toMatch.dataType);
      }
   }

   public static Object convert(String value, String dataType) throws MetaDataException {
      if (!dataType.equals("BLOB") && !dataType.equals("SBLOB")) {
         return MetaDataUtil.convert(value, dataType);
      } else {
         throw new MetaDataException("Default value not allowed for BLOB Types");
      }
   }

   private boolean isEquals(Object o1, Object o2) {
      return o1 == null ? o2 == null : o1.equals(o2);
   }

   @Override
   public boolean equals(Object o) {
      if (o == this) {
         return true;
      } else {
         if (o instanceof ColumnDefinition) {
            ColumnDefinition colDef = (ColumnDefinition)o;
            if (this.isEquals(colDef.getTableName(), this.getTableName())
               && this.isEquals(colDef.getColumnName(), this.getColumnName())
               && this.isEquals(colDef.getDataType(), this.getDataType())
               && this.isEquals(colDef.getMaxLength(), this.getMaxLength())
               && this.isEquals(colDef.getPrecision(), this.getPrecision())
               && this.isEquals(colDef.isNullable(), this.isNullable())
               && this.isEquals(colDef.getDefaultValue(), this.getDefaultValue())
               && this.isEquals(colDef.getAllowedValues(), this.getAllowedValues())
               && this.isEquals(colDef.getUniqueValueGeneration(), this.getUniqueValueGeneration())
               && this.isEquals(colDef.getDescription(), this.getDescription())
               && this.isEquals(colDef.getDisplayName(), this.getDisplayName())
               && this.isEquals(colDef.getParentColumn(), this.getParentColumn())
               && this.isEquals(colDef.getRootColumn(), this.getRootColumn())) {
               return true;
            }
         }

         return false;
      }
   }

   @Override
   public int hashCode() {
      return Objects.hash(
         this.tableName,
         this.columnName,
         this.dataType,
         this.maxLength,
         this.precision,
         this.nullable,
         this.defaultValue,
         this.allowedValues,
         this.uniqueValueGeneration,
         this.description,
         this.displayName,
         this.parentColumnDefn,
         this.rootColumn
      );
   }

   @Override
   public String toString() {
      StringBuffer sb = new StringBuffer("\n\t\t<ColumnDefinition>");
      sb.append("\n\t\t\t<tablename>" + this.tableName + "</tablename>");
      sb.append("\n\t\t\t<columnname>" + this.columnName + "</columnname>");
      sb.append("\n\t\t\t<datatype>" + this.dataType + "</datatype>");
      sb.append("\n\t\t\t<max-size>" + this.maxLength + "</max-size>");
      sb.append("\n\t\t\t<precision>" + this.precision + "</precision>");
      sb.append("\n\t\t\t<isnullable>" + this.isNullable() + "</isnullable>");
      sb.append("\n\t\t\t<isunique>" + this.isUnique() + "</isunique>");
      sb.append("\n\t\t\t<defaultvalue>" + this.defaultValue + "</defaultvalue>");
      sb.append("\n\t\t\t<sequencegenerator>" + this.uniqueValueGeneration + "</sequencegenerator>");
      sb.append("\n\t\t\t<constraints>" + this.constraints + "</constraints>");
      sb.append("\n\t\t\t<allowedvalues>" + this.allowedValues + "\t\t\t</allowedvalues>");
      sb.append("\n\t\t\t<isDynamic>" + this.isDynamic + "</isDynamic>");
      sb.append("\n\t\t\t<physicalColumn>" + this.physicalColumn + "</physicalColumn>");
      sb.append("\n\t\t</ColumnDefinition>");
      return sb.toString();
   }

   public void validate() {
      if (this.columnName == null) {
         throw new IllegalArgumentException("Column Name cannot be null for table " + this.tableName);
      } else if (this.dataType == null) {
         throw new IllegalArgumentException("DataType for the column " + this.columnName + " cannot be null for table " + this.tableName);
      } else {
         this.validateDataType();
         this.init();
         this.validateAllowedValues();
         this.validateDefaultValue();
         if (this.uniqueValueGeneration != null && !this.dataType.equals("BIGINT") && !this.dataType.equals("INTEGER")) {
            throw new IllegalArgumentException(
               "The Column " + this.columnName + " with data-type " + this.dataType + " cannot have uniqueValueGeneration for table " + this.tableName
            );
         } else if (this.uniqueValueGeneration != null && this.uniqueValueGeneration.getGeneratorClass() != null && !this.dataType.equals("BIGINT")) {
            throw new IllegalArgumentException(
               "The Column "
                  + this.columnName
                  + " with data-type "
                  + this.dataType
                  + " cannot have NonGapSequenceGenerator for table "
                  + this.tableName
                  + ". It can be set only for BIGINT DataType Column"
            );
         } else {
            this.validateUniqueValueGeneration();
            if (this.isDynamic && this.isUnique()) {
               throw new IllegalArgumentException(
                  "The dynamic column " + this.columnName + " with data-type " + this.dataType + "for table " + this.tableName + "cannot be unique"
               );
            }
         }
      }
   }

   public boolean isChildOf(String parentTable) {
      return this.parentColumnDefn == null ? false : this.parentColumnDefn.getTableName().equals(parentTable);
   }

   public void setParentColumn(ColumnDefinition parentColumnDefn) {
      this.parentColumnDefn = parentColumnDefn;
   }

   void setChildColumn(ColumnDefinition childColumnDefn) {
      this.childColumnDefn = childColumnDefn;
   }

   public ColumnDefinition getParentColumn() {
      return this.parentColumnDefn;
   }

   public ColumnDefinition getChildColumn() {
      return this.childColumnDefn;
   }

   public void validateDataType() {
      List<String> dataTypes = DataTypeDefinition.getBasicDataTypes();
      if (!dataTypes.contains(this.dataType) && !DataTypeManager.isDataTypeSupported(this.dataType)) {
         throw new IllegalArgumentException("DataType :: " + this.dataType + " is not supported");
      }
   }

   @Deprecated
   public String name() {
      return this.columnName;
   }

   void setIndex(int index) {
      this.index = index;
   }

   public int index() {
      if (this.index == -1) {
         throw new IllegalStateException("Index is not set for this column [" + this.columnName + "]");
      } else {
         return this.index;
      }
   }

   public Object defaultValue() {
      return this.defaultValue;
   }

   public boolean isChild() {
      return this.parentColumnDefn != null;
   }

   public String UVGName() {
      UniqueValueGeneration uvg = this.getUniqueValueGeneration();
      return uvg != null ? uvg.getGeneratorName() : null;
   }

   public long metaDigest() {
      if (this.metaDigest == 0L) {
         this.metaDigest = this.columnName.hashCode()
            + this.index()
            + this.sqlType
            + toDigestInt(this.isKey())
            + toDigestInt(this.isNullable())
            + toDigestInt(this.isChild());
      }

      return this.metaDigest;
   }

   public void resetMetaDigest() {
      this.metaDigest = 0L;
   }

   private static int toDigestInt(boolean value) {
      return value ? 2 : 1;
   }

   public void validateDefaultValue() {
      if (this.defaultValue != null) {
         if (this.dataType == null) {
            throw new IllegalArgumentException("Set the datatype and then set Default-value");
         }

         String dataType = this.dataType;
         if (DataTypeUtil.isEDT(dataType)) {
            dataType = DataTypeManager.getDataTypeDefinition(dataType).getBaseType();
         }

         if ((dataType.equals("CHAR") || dataType.equals("NCHAR")) && (this.maxLength > 255 || this.maxLength == -1)) {
            throw new IllegalArgumentException(
               "CHAR column '" + this.tableName + "." + this.columnName + "' with max-size equal to -1 or greater than 255 can't have a default value"
            );
         }

         if (dataType.equals("BLOB") || dataType.equals("SBLOB") || dataType.equals("SCHAR")) {
            throw new IllegalArgumentException("BLOB/TEXT column '" + this.tableName + "." + this.columnName + "' can't have a default value");
         }

         if (!(this.defaultValue instanceof String)) {
            try {
               AllowedValues.validateValueDataType(this.defaultValue, dataType);
            } catch (IllegalArgumentException var5) {
               throw new IllegalArgumentException(
                  "The given default-value \""
                     + this.defaultValue
                     + "\" is not an value of \""
                     + this.dataType
                     + "\" for the column \""
                     + this.columnName
                     + "\" of table \""
                     + this.tableName
                     + "\"",
                  var5
               );
            }
         }

         if (this.allowedValues != null) {
            try {
               this.allowedValues.validateInput(this.defaultValue);
            } catch (IllegalArgumentException var4) {
               String msg = var4.getMessage();
               msg = msg.replaceFirst("The given value ", "The given Default value ");
               throw new IllegalArgumentException(msg);
            }
         }
      }
   }

   public boolean isDynamic() {
      return this.isDynamic;
   }

   public void setDynamic(boolean isDynamic) {
      this.isDynamic = isDynamic;
   }

   public String getPhysicalColumn() {
      return this.physicalColumn;
   }

   public void setPhysicalColumn(String physicalColumn) {
      this.physicalColumn = physicalColumn;
   }

   public JSONObject toJSON() throws JSONException {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("tablename", this.tableName);
      jsonObject.put("columnname", this.columnName);
      jsonObject.put("datatype", this.dataType);
      jsonObject.put("maxlength", this.maxLength);
      jsonObject.put("precision", this.precision);
      jsonObject.put("isnullable", this.isNullable());
      jsonObject.put("isunique", this.isUnique());
      jsonObject.put("defaultvalue", this.defaultValue);
      if (this.uniqueValueGeneration != null) {
         jsonObject.put("uniquevaluegeneration", this.uniqueValueGeneration.toJSON());
      }

      jsonObject.put("sequencegenerator", this.tableName);
      if (this.constraints != null) {
         JSONArray jsonArray = new JSONArray();

         for (Object constraint : this.constraints) {
            jsonArray.put(constraint);
         }

         jsonObject.put("constraints", jsonArray);
      }

      if (this.allowedValues != null) {
         jsonObject.put("allowedvalues", this.allowedValues.toJSON());
      }

      jsonObject.put("isdynamic", this.isDynamic);
      jsonObject.put("physicalcolumn", this.physicalColumn);
      jsonObject.put("description", this.description);
      return jsonObject;
   }

   public String getPiiKey() {
      if (this.piiKey != null) {
         return this.piiKey;
      } else {
         this.piiKey = this.tableName + "." + this.columnName + ".pii";
         return this.piiKey;
      }
   }
}
