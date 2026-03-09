package com.adventnet.persistence;

import com.adventnet.db.persistence.metadata.AllowedValues;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueValueGeneration;
import com.adventnet.db.persistence.metadata.extended.PiiValueHandler;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Function;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.internal.UniqueValueHolder;
import com.zoho.mickey.api.DataTypeUtil;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.Externalizable;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInput;
import java.io.ObjectOutput;
import java.io.Serializable;
import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Time;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class Row implements Externalizable, Cloneable {
   private static final long serialVersionUID = -6195622954204006929L;
   private static final transient Logger OUT = Logger.getLogger(Row.class.getName());
   private String originalTableName;
   private transient TableDefinition tableDefinition;
   private String tableName;
   private Object[] values;
   private transient Row.RowIdentifier t_pkValues = null;
   private transient Row.RowIdentifier t_oldPkValues = null;
   private Object[] originalValues = null;
   private int[] dirtyArrColumns = null;
   String deletedAt = "-1";
   int operationIndex = -1;
   int listIndex = -1;
   private transient List columnTypes = null;
   private transient List tableColumns = null;
   private int rowState = 0;
   private boolean isFetchedRow = false;
   private final PiiValueHandler piiValueHandler = MetaDataUtil.getPiiValueHandler();
   private boolean containsUVGColInPK = false;
   transient boolean useOldPK = false;
   private boolean immutable = false;

   public Row() {
   }

   public Row(String tableName) {
      this(tableName, tableName);
   }

   public Row(String originalTableName, String tableName) {
      if (originalTableName == null) {
         OUT.log(Level.INFO, "Row object instantiated with table name as null");
         throw new IllegalArgumentException("Row instantiated with null table name");
      } else if (tableName == null) {
         OUT.log(Level.INFO, "Row object instantiated with table alias as null");
         throw new IllegalArgumentException("Row instantiated with null table alias");
      } else {
         this.originalTableName = originalTableName;
         this.tableName = tableName;
         TableDefinition td = this.getTableDefinition();
         if (td == null) {
            OUT.log(Level.INFO, "Row object instantiated for an unknown table {0}", originalTableName);
            throw new IllegalArgumentException("Row instantiated for an unknown table: " + originalTableName);
         } else if (td.isTemplate() && originalTableName.equals(td.getTableName())) {
            throw new IllegalArgumentException("Specified table-name is a template-table [" + td.getTableName() + "]");
         } else {
            this.initFields(td);
            this.setDummyPKValues();
         }
      }
   }

   Row(String originalTableName, String tableName, Object[] values) {
      this.originalTableName = originalTableName;
      this.tableName = tableName;
      this.values = values;
      this.setDummyPKValues();
   }

   private void setDummyPKValues() {
      int[] pkColumns = this.getKeyIndices();

      for (int i = 0; i < pkColumns.length; i++) {
         String dataType = this.getColumnType(pkColumns[i]);
         if (DataTypeManager.getDataTypeDefinition(dataType) != null
            && DataTypeManager.getDataTypeDefinition(dataType).getMeta() != null
            && !DataTypeManager.getDataTypeDefinition(dataType).getMeta().processInput()) {
            Object dummyVal = DataTypeManager.getDataTypeDefinition(dataType).getMeta().getValueHolder();
            this.setBlindly(pkColumns[i], dummyVal, false);
         }
      }
   }

   public Object get(String columnName) {
      return this.get(this.findColumn(columnName));
   }

   private void checkRowState() {
      if (this.tableDefinition != null && this.rowState != this.tableDefinition.getState()) {
         throw new IllegalStateException("Row Structure has been modified and hence it can be no more used.");
      }
   }

   public boolean hasUVGColInPK() {
      return this.containsUVGColInPK;
   }

   boolean hasUVHValueInPK() {
      int[] keyIndices = this.getKeyIndices();

      for (int i = 0; i < keyIndices.length; i++) {
         if (this.values[i] instanceof UniqueValueHolder) {
            return true;
         }
      }

      return false;
   }

   public Object get(int columnIndex) {
      try {
         return this.values[columnIndex - 1];
      } catch (ArrayIndexOutOfBoundsException var3) {
         this.validateIndex(columnIndex);
         return null;
      }
   }

   public Integer getInt(int columnIndex) {
      return this.getAs(columnIndex, Integer.class);
   }

   public Integer getInt(String columnName) {
      return this.getAs(columnName, Integer.class);
   }

   public Long getLong(int columnIndex) {
      return this.getAs(columnIndex, Long.class);
   }

   public Long getLong(String columnName) {
      return this.getAs(columnName, Long.class);
   }

   public Float getFloat(int columnIndex) {
      return this.getAs(columnIndex, Float.class);
   }

   public Float getFloat(String columnName) {
      return this.getAs(columnName, Float.class);
   }

   public Double getDouble(int columnIndex) {
      return this.getAs(columnIndex, Double.class);
   }

   public Double getDouble(String columnName) {
      return this.getAs(columnName, Double.class);
   }

   public BigDecimal getBigDecimal(int columnIndex) {
      return this.getAs(columnIndex, BigDecimal.class);
   }

   public BigDecimal getBigDecimal(String columnName) {
      return this.getAs(columnName, BigDecimal.class);
   }

   public String getString(int columnIndex) {
      return this.getAs(columnIndex, String.class);
   }

   public String getString(String columnName) {
      return this.getAs(columnName, String.class);
   }

   public Boolean getBoolean(int columnIndex) {
      return this.getAs(columnIndex, Boolean.class);
   }

   public Boolean getBoolean(String columnName) {
      return this.getAs(columnName, Boolean.class);
   }

   public Date getDate(int columnIndex) {
      return this.getAs(columnIndex, Date.class);
   }

   public Date getDate(String columnName) {
      return this.getAs(columnName, Date.class);
   }

   public Time getTime(int columnIndex) {
      return this.getAs(columnIndex, Time.class);
   }

   public Time getTime(String columnName) {
      return this.getAs(columnName, Time.class);
   }

   public Timestamp getTimestamp(int columnIndex) {
      return this.getAs(columnIndex, Timestamp.class);
   }

   public Timestamp getTimestamp(String columnName) {
      return this.getAs(columnName, Timestamp.class);
   }

   public InputStream getBlob(int columnIndex) {
      return this.getAs(columnIndex, InputStream.class);
   }

   public InputStream getBlob(String columnName) {
      return this.getAs(columnName, InputStream.class);
   }

   public <T> T getAs(int columnIndex, Class<T> clazz) {
      Object value = this.get(columnIndex);
      return value == null ? null : this.getAs(value, clazz);
   }

   public <T> T getAs(String columnName, Class<T> clazz) {
      Object value = this.get(columnName);
      return value == null ? null : this.getAs(value, clazz);
   }

   private <T> T getAs(Object value, Class<T> clazz) {
      if (clazz.isInstance(value)) {
         return (T)value;
      } else {
         throw new IllegalStateException("Value of type " + value.getClass().getName() + " cannot be cast to " + clazz.getName());
      }
   }

   public Object getOriginalValue(String columnName) {
      return this.getOriginalValue(this.findColumn(columnName));
   }

   public Object getOriginalValue(int columnIndex) {
      this.validateIndex(columnIndex);
      this.initOriginalValues();
      return this.originalValues == null ? null : this.originalValues[columnIndex - 1];
   }

   private void initOriginalValues() {
      if (AppResources.INIT_DEFAULT_VALUES_IN_CONSTRUCTED_ROW) {
         if (this.originalValues == null) {
            this.originalValues = this.cloneArray(this.values);
         }
      } else if (this.isFetchedRow && this.originalValues == null) {
         this.originalValues = this.cloneArray(this.values);
      }
   }

   public void set(String columnName, Object value) {
      this.set(this.findColumn(columnName), value);
   }

   public void set(int columnIndex, Object value) {
      try {
         this.initOriginalValues();
         this.setBlindly(columnIndex, value);
      } catch (ArrayIndexOutOfBoundsException var4) {
         this.validateIndex(columnIndex);
      }
   }

   void setAppropValue(String columnName, Object value) {
      int index = this.findColumn(columnName);
      this.setAppropValue(index, value);
   }

   void setAppropValue(int columnIndex, Object value) {
      OUT.log(Level.FINE, "Set Approp value for Column {0}, value {1}", new Object[]{new Integer(columnIndex), value});
      if (!this.isExpectedType(columnIndex, value)) {
         value = this.convertType(columnIndex, value);
      }

      this.setBlindly(columnIndex, value, false);
   }

   void setAppropOrigValue(String columnName, Object value) {
      int index = this.findColumn(columnName);
      this.setAppropOrigValue(index, value);
   }

   void setAppropOrigValue(int columnIndex, Object value) {
      if (!this.isExpectedType(columnIndex, value)) {
         value = this.convertType(columnIndex, value);
      }

      int pkColIndex = this.getPKColumnIndex(columnIndex);
      if (pkColIndex != -1) {
         this.setOldPKValue(pkColIndex, value);
      }

      if (this.originalValues == null) {
         this.originalValues = new Object[this.getColumns().size()];
      }

      this.originalValues[columnIndex - 1] = value;
   }

   private void setOldPKValue(int columnIndex, Object val) {
      if (this.t_oldPkValues == null) {
         this.t_oldPkValues = new Row.RowIdentifier(this.tableName, this.getKeyIndices());
      }

      this.t_oldPkValues.set(columnIndex, val);
   }

   private boolean isExpectedType(int columnIndex, Object value) {
      if (value == null) {
         return true;
      } else {
         Class cls = this.getClassType(columnIndex);
         boolean isAssignableFrom = cls.isAssignableFrom(value.getClass());
         OUT.log(Level.FINE, "Is Assignable {0} from {1} = {2}", new Object[]{cls, value.getClass(), isAssignableFrom});
         return isAssignableFrom;
      }
   }

   private Class getClassType(int columnIndex) {
      String dataType = this.getColumnType(columnIndex);
      OUT.log(Level.FINE, "GetClassType for {0} is {1} ", new Object[]{new Integer(columnIndex), dataType});
      if (dataType.equals("CHAR") || dataType.equals("SCHAR") || dataType.equals("NCHAR")) {
         return String.class;
      } else if (dataType.equals("INTEGER") || dataType.equals("TINYINT")) {
         return Integer.class;
      } else if (dataType.equals("BIGINT")) {
         return Long.class;
      } else if (dataType.equals("BOOLEAN")) {
         return Boolean.class;
      } else if (dataType.equals("FLOAT")) {
         return Float.class;
      } else if (dataType.equals("DOUBLE")) {
         return Double.class;
      } else if (dataType.equals("DATE")) {
         return java.util.Date.class;
      } else if (dataType.equals("DATETIME") || dataType.equals("TIMESTAMP")) {
         return Timestamp.class;
      } else if (dataType.equals("TIME")) {
         return Time.class;
      } else {
         return dataType.equals("BLOB") ? InputStream.class : String.class;
      }
   }

   private Object convertType(int columnIndex, Object value) {
      if (value == null) {
         return null;
      } else {
         try {
            return MetaDataUtil.convert((String)value, this.getColumnType(columnIndex));
         } catch (MetaDataException var4) {
            throw new IllegalArgumentException(
               "Exception occured while converting the given object to its appropriate DataType . Value is "
                  + value
                  + " and columntype is "
                  + this.getColumnType(columnIndex)
            );
         }
      }
   }

   void setBlindly(int columnIndex, Object value) {
      this.setBlindly(columnIndex, value, true);
   }

   void setBlindly(int columnIndex, Object value, boolean dirtyFlag) {
      this.checkImmutable();
      Object oldValue = this.values[columnIndex - 1];
      if (AppResources.UPDATE_DEFAULTVALUES_IN_CONSTRUCTED_ROW_ON_SET && !this.isFetchedRow) {
         this.values[columnIndex - 1] = value;
         if (dirtyFlag) {
            this.markAsDirty(columnIndex);
         }
      } else {
         boolean useCompareTo = false;
         if (oldValue != null
            && oldValue.getClass().getName().equals("java.math.BigDecimal")
            && value != null
            && value.getClass().getName().equals("java.math.BigDecimal")) {
            useCompareTo = true;
         }

         if (oldValue == null ? value != null : (useCompareTo ? ((BigDecimal)oldValue).compareTo((BigDecimal)value) != 0 : !oldValue.equals(value))) {
            this.values[columnIndex - 1] = value;
            if (dirtyFlag) {
               this.markAsDirty(columnIndex);
            }
         } else {
            OUT.log(
               Level.FINEST,
               "The old value {0} is same as the new value for the column index {1} in the table {2} with original table name {3}. Ignoring.",
               new Object[]{value, new Integer(columnIndex), this.tableName, this.originalTableName}
            );
         }
      }
   }

   public void setAll(List values) {
      this.checkImmutable();
      this.initOriginalValues();
      this.values = values.toArray(new Object[values.size()]);
      this.markAsDirty(-99);
   }

   public void setAll(Map colVsValues) {
      this.checkImmutable();

      for (Entry entry : colVsValues.entrySet()) {
         String columnName = (String)entry.getKey();
         this.set(columnName, entry.getValue());
      }
   }

   public String getTableName() {
      return this.tableName;
   }

   void setTableName(String tableName) {
      this.tableName = tableName;
   }

   public String getOriginalTableName() {
      return this.originalTableName;
   }

   public int getOperationIndex() {
      return this.operationIndex;
   }

   public List getColumns() {
      if (this.tableColumns == null) {
         this.tableColumns = this.getTableDefinition().getColumnNames();
      }

      return this.tableColumns;
   }

   public List getColumnTypes() {
      if (this.columnTypes != null) {
         return this.columnTypes;
      } else {
         List colList = this.getColumns();
         this.columnTypes = new ArrayList();
         TableDefinition td = this.getTableDefinition();
         int colSize = colList.size();

         for (int i = 0; i < colSize; i++) {
            String columnName = (String)colList.get(i);
            ColumnDefinition cd = td.getColumnDefinitionByName(columnName);
            this.columnTypes.add(cd.getDataType());
         }

         return this.columnTypes;
      }
   }

   public String getColumnType(String columnName) {
      int index = this.findColumn(columnName);
      return this.getColumnType(index);
   }

   public String getColumnType(int columnIndex) {
      return (String)this.getColumnTypes().get(columnIndex - 1);
   }

   public int getSQLType(int columnIndex) {
      return this.tableDefinition.getSQLType(columnIndex);
   }

   public List getPKColumns() {
      PrimaryKeyDefinition pkDef = this.getTableDefinition().getPrimaryKey();
      return pkDef.getColumnList();
   }

   void useOldPK(boolean flag) {
      this.useOldPK = flag;
   }

   public Row.RowIdentifier getPKValues() {
      if (this.useOldPK && this.t_oldPkValues != null) {
         return this.t_oldPkValues;
      } else if (this.t_pkValues != null) {
         return this.t_pkValues;
      } else {
         this.t_pkValues = new Row.RowIdentifier(this.tableName, this.getKeyIndices());
         return this.t_pkValues;
      }
   }

   public boolean isPKColumn(int columnIndex) {
      int[] keys = this.getKeyIndices();

      for (int i = 0; i < keys.length; i++) {
         if (columnIndex == keys[i]) {
            return true;
         }
      }

      return false;
   }

   private int getPKColumnIndex(int columnIndex) {
      int[] keys = this.getKeyIndices();

      for (int i = 0; i < keys.length; i++) {
         if (columnIndex == keys[i]) {
            return i + 1;
         }
      }

      return -1;
   }

   public int[] getKeyIndices() {
      return this.getTableDefinition().getKeyIndices();
   }

   public List getValues() {
      return Arrays.asList(this.values);
   }

   public List getOriginalValues() {
      this.initOriginalValues();
      return this.originalValues == null ? null : Arrays.asList(this.originalValues);
   }

   public List getChangedColumnIndices() {
      if (this.dirtyArrColumns == null) {
         return null;
      } else {
         int length = this.dirtyArrColumns.length;
         ArrayList dirtyArrList = new ArrayList(length);

         for (int i = 0; i < length; i++) {
            dirtyArrList.add(new Integer(this.dirtyArrColumns[i]));
         }

         return dirtyArrList;
      }
   }

   public int[] getChangedColumnIndex() {
      return this.dirtyArrColumns;
   }

   public JSONObject getAsJSON() {
      JSONObject json = new JSONObject();
      List<Object> values = this.getValues();
      List<String> columns = this.getColumns();

      for (int i = 0; i < values.size(); i++) {
         if (values.get(i) != null) {
            try {
               json.put(columns.get(i).toString().toLowerCase(), values.get(i));
            } catch (JSONException var6) {
               OUT.log(Level.SEVERE, "Exception occurred while getJSON", (Throwable)var6);
            }
         }
      }

      return json.length() == 0 ? null : json;
   }

   public void validate() throws DataAccessException {
      Object[] newValues = this.values;
      if (newValues == null) {
         throw new DataAccessException("List of values set in a Row is null for the table " + this.tableName);
      } else {
         this.checkRowState();
         if (this.operationIndex != 1 && this.operationIndex != -1) {
            if (this.dirtyArrColumns != null && this.dirtyArrColumns.length > 0) {
               for (int i : this.dirtyArrColumns) {
                  this.validate(i, this.values[i - 1]);
               }
            }
         } else {
            int size = this.values.length;
            if (size != this.getColumns().size()) {
               throw new DataAccessException("Values for the row should match with the columns in number and type");
            }

            for (int i = 0; i < size; i++) {
               this.validate(i + 1, this.values[i]);
            }
         }
      }
   }

   public void validate(int index) throws DataAccessException {
      List valList = this.getValues();
      Object valueAtIndex = valList.get(index - 1);
      this.validate(index, valueAtIndex);
   }

   @Override
   public String toString() {
      StringBuffer buff = new StringBuffer();
      buff.append("<").append(this.tableName).append(" ");
      List columns = this.getColumns();
      int size = columns.size();
      Boolean piiForTable = Boolean.FALSE;

      try {
         piiForTable = MetaDataUtil.getAttribute(this.getTableDefinition().getPiiKey()) != null ? Boolean.TRUE : Boolean.FALSE;
      } catch (Exception var11) {
         piiForTable = Boolean.FALSE;
      }

      for (int i = 0; i < size; i++) {
         String columnName = (String)columns.get(i);
         buff.append(columnName);
         buff.append("=\"");
         if (piiForTable) {
            if (this.getTableDefinition().getPrimaryKey().getColumnList().contains(columnName)) {
               buff.append(this.get(i + 1));
            } else {
               buff.append("**");
            }
         } else {
            Object toAppend;
            try {
               boolean isencrypted = this.getTableDefinition().getColumnDefinitionByName(columnName).isEncryptedColumn();
               String piiValue = MetaDataUtil.getAttribute(this.getTableDefinition().getColumnDefinitionByName(columnName).getPiiKey());
               if (isencrypted) {
                  toAppend = "******";
               } else if (piiValue == null) {
                  toAppend = this.get(i + 1);
               } else {
                  toAppend = this.piiValueHandler.getMaskedValue(this.get(i + 1), piiValue);
               }
            } catch (Exception var10) {
               toAppend = null;
            }

            buff.append(toAppend);
         }

         buff.append("\" ");
      }

      buff.append("/>");
      return buff.toString();
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else {
         Row compareRow = null;

         try {
            compareRow = (Row)obj;
         } catch (ClassCastException var4) {
            return false;
         }

         if (this.hashCode() != compareRow.hashCode()) {
            return false;
         } else {
            String tableName = compareRow.getTableName();
            if (!tableName.equals(this.tableName)) {
               return false;
            } else {
               return !compareRow.deletedAt.equals(this.deletedAt) ? false : Arrays.equals(this.values, compareRow.values);
            }
         }
      }
   }

   @Override
   public Object clone() {
      return this.doClone(true);
   }

   public Object doClone(boolean isValue) {
      Row newRow = null;

      try {
         newRow = (Row)super.clone();
         newRow.tableName = this.tableName;
         newRow.values = isValue ? this.cloneArray(this.values) : this.values;
         if (this.originalValues == null && this.immutable) {
            newRow.originalValues = isValue ? this.cloneArray(this.values) : this.values;
         } else {
            newRow.originalValues = this.cloneArray(this.originalValues);
         }

         if (this.dirtyArrColumns == null) {
            newRow.dirtyArrColumns = null;
         } else {
            int length = this.dirtyArrColumns.length;
            newRow.dirtyArrColumns = new int[length];
            System.arraycopy(this.dirtyArrColumns, 0, newRow.dirtyArrColumns, 0, length);
         }

         newRow.t_pkValues = null;
         newRow.t_oldPkValues = null;
         newRow.operationIndex = -1;
         newRow.listIndex = -1;
         newRow.immutable = false;
      } catch (CloneNotSupportedException var4) {
         OUT.log(Level.FINE, "Exception occured while cloning Row", (Throwable)var4);
      }

      return newRow;
   }

   @Override
   public int hashCode() {
      return this.getPKValues().hashCode();
   }

   private Object[] cloneArray(Object[] originalArray) {
      if (originalArray == null) {
         return null;
      } else {
         Object[] newArr = new Object[originalArray.length];
         System.arraycopy(originalArray, 0, newArr, 0, originalArray.length);
         return newArr;
      }
   }

   public TableDefinition getTableDefinition() {
      if (this.tableDefinition != null) {
         return this.tableDefinition;
      } else {
         try {
            this.tableDefinition = MetaDataUtil.getTableDefinitionByName(this.originalTableName);
            if (this.tableDefinition != null) {
               this.rowState = this.tableDefinition.getState();
            }
         } catch (MetaDataException var3) {
            OUT.log(
               Level.FINER, "Exception occured during getting definition for the table {0}\nMetaDataException: {1}", new Object[]{this.originalTableName, var3}
            );
            IllegalArgumentException iae = new IllegalArgumentException("Exception occured during getting definition for the table " + this.originalTableName);
            iae.initCause(var3);
            throw iae;
         }

         return this.tableDefinition;
      }
   }

   private void initFields(TableDefinition td) {
      List columnList = td.getColumnList();
      int size = columnList.size();
      this.values = new Object[size];

      for (int i = 0; i < size; i++) {
         ColumnDefinition cd = (ColumnDefinition)columnList.get(i);
         this.values[i] = cd.getDefaultValue();
         UniqueValueGeneration uvg = cd.getUniqueValueGeneration();
         if (uvg != null) {
            UniqueValueHolder uvh = new UniqueValueHolder();
            if (uvg.isInstanceSpecificSequenceGeneratorEnabled()) {
               uvh.setGeneratorName(uvg.getGeneratorNameForTemplateInstance(this.originalTableName, cd.getColumnName()));
               uvh.setTableName(this.originalTableName);
            } else {
               uvh.setGeneratorName(uvg.getGeneratorName());
               uvh.setTableName(td.getTableName());
            }

            this.values[i] = uvh;
            this.containsUVGColInPK = Arrays.binarySearch(this.getKeyIndices(), i + 1) >= 0;
         }
      }
   }

   public int findColumn(String columnName) {
      if (columnName == null) {
         throw new IllegalArgumentException("Column name can not be null");
      } else {
         int index = this.getColumns().indexOf(columnName);
         if (index == -1) {
            IllegalArgumentException iae = new IllegalArgumentException("Unknown column " + columnName + " in the table " + this.originalTableName);
            OUT.log(Level.FINER, "Value can't be set to unknown column {0} in the row {1}", new Object[]{columnName, this});
            OUT.log(Level.FINER, "Exception thrown", (Throwable)iae);
            throw iae;
         } else {
            return index + 1;
         }
      }
   }

   private void validateIndex(int columnIndex) {
      if (columnIndex < 1) {
         throw new ArrayIndexOutOfBoundsException("Column index starts from 1. Given index: " + columnIndex + ". Table: " + this.tableName);
      } else if (columnIndex > this.values.length) {
         throw new ArrayIndexOutOfBoundsException(
            "Column index out of bounds. Index: " + columnIndex + ", Column count: " + this.values.length + ". Table: " + this.tableName
         );
      }
   }

   private void validate(int columnIndex, Object value) throws DataAccessException {
      this.checkRowState();
      TableDefinition td = this.getTableDefinition();
      List<String> colList = td.getColumnNames();
      String colName = colList.get(columnIndex - 1);
      if (!(value instanceof UniqueValueHolder)) {
         ColumnDefinition colDefn = td.getColumnDefinitionByName(colName);
         String dataType = colDefn.getDataType();
         if (value instanceof Function) {
            if (colDefn.getAllowedValues() != null) {
               OUT.log(
                  Level.WARNING,
                  "The column, {0} in {1} has allowed values specified in data-dictionary, but as the given value {3} is of Function type, allowed values validation is skipped.",
                  new Object[]{colName, td.getTableName(), value}
               );
            }

            OUT.log(Level.WARNING, "Value validation is skipped for {0} as the given value is of Function type.", new Object[]{value});
            return;
         }

         if (value == null) {
            if (!colDefn.isNullable()) {
               if (colDefn.isDynamic()) {
                  throw new DataAccessException(
                     "The column, " + colName + " in " + td.getTableName() + " has null value but is specified a not null constraint in data-dictionary"
                  );
               }

               OUT.log(
                  Level.WARNING,
                  "The column, {0} in {1} has null value but is specified a not null constraint in data-dictionary",
                  new Object[]{colName, td.getTableName()}
               );
               return;
            }
         } else {
            if (DataTypeManager.getDataTypeDefinition(dataType) != null) {
               if (DataTypeManager.getDataTypeDefinition(dataType).getBaseType() != null) {
                  DataTypeValidator dtv = DataTypeManager.getDataTypeDefinition(dataType).getValidator();
                  if (dtv != null) {
                     dtv.validate(value);
                  }

                  dataType = DataTypeManager.getDataTypeDefinition(dataType).getBaseType();
               } else if (DataTypeManager.getDataTypeDefinition(dataType).getMeta() != null) {
                  if (DataTypeManager.getDataTypeDefinition(dataType).getMeta().processInput()) {
                     this.set(columnIndex, DataTypeManager.getDataTypeDefinition(dataType).getMeta().convert(value));
                  }

                  DataTypeManager.getDataTypeDefinition(dataType).getMeta().validate(value, colDefn.getMaxLength(), colDefn.getPrecision());
               }
            }

            if (!DataTypeUtil.isUDT(dataType)) {
               try {
                  MetaDataUtil.validate(value, dataType);
               } catch (MetaDataException var15) {
                  throw new DataAccessException(
                     "The given value "
                        + value
                        + " for column "
                        + colName
                        + " in "
                        + td.getTableName()
                        + " is not compatible to "
                        + dataType
                        + " specified in the data-dictionary",
                     var15
                  );
               }
            }

            if (dataType.equals("INTEGER") && value instanceof Long) {
               Integer val = ((Long)value).intValue();
               this.set(columnIndex, val);
            } else if ((dataType.equals("CHAR") || dataType.equals("SCHAR") || dataType.equals("NCHAR")) && value instanceof String) {
               String val = (String)value;
               int maxLength = colDefn.getMaxLength();
               boolean maxlengthcheck = AppResources.VALIDATE_TEXTCOLUMN_MAXLENGTH;
               if ("true".equalsIgnoreCase(PersistenceInitializer.getConfigurationValue("trim-data-if-length-exceeds"))
                  && maxLength != -1
                  && val.length() > maxLength) {
                  this.values[columnIndex - 1] = ((String)value).substring(0, maxLength);
                  OUT.log(
                     Level.WARNING,
                     "The length of the data specified for the column [{0}.{1}] is more than the specified length [{2}].",
                     new Object[]{td.getTableName(), colName, maxLength}
                  );
               } else if (colDefn.getMaxLength() != -1
                  && val.length() > colDefn.getMaxLength()
                  && (maxlengthcheck || colDefn.getMaxLength() > 0 && colDefn.getMaxLength() < 256)) {
                  DataAccessException dataAccessException = new DataAccessException(
                     "The size of the value ["
                        + value
                        + "] of the column ["
                        + colName
                        + "] specified in the row ["
                        + this
                        + "] is more than the maxLength ["
                        + new Integer(colDefn.getMaxLength())
                        + "] of the column."
                  );
                  dataAccessException.setTableName(td.getTableName());
                  dataAccessException.setColumnNames(new String[]{colName});
                  throw dataAccessException;
               }
            } else if ((dataType.equals("CHAR") || dataType.equals("SCHAR") || dataType.equals("NCHAR")) && !(value instanceof String)) {
               try {
                  this.set(columnIndex, MetaDataUtil.convert(String.valueOf(value), dataType));
                  OUT.log(
                     Level.WARNING,
                     "The given value "
                        + value
                        + " for column "
                        + colName
                        + " in "
                        + td.getTableName()
                        + " is converted from "
                        + value.getClass().getName()
                        + " to "
                        + dataType
                        + " specified in the data-dictionary"
                  );
               } catch (MetaDataException var14) {
                  OUT.log(
                     Level.WARNING,
                     "The given value "
                        + value
                        + " for column "
                        + colName
                        + " in "
                        + td.getTableName()
                        + " cannot be converted from "
                        + value.getClass().getName()
                        + " to "
                        + dataType
                        + " specified in the data-dictionary"
                  );
                  var14.printStackTrace();
               }
            } else if ((dataType.equals("DATE") || dataType.equals("TIME") || dataType.equals("DATETIME") || dataType.equals("TIMESTAMP"))
               && value instanceof String) {
               try {
                  this.set(columnIndex, MetaDataUtil.convert(String.valueOf(value), dataType));
               } catch (MetaDataException var13) {
                  OUT.log(
                     Level.WARNING,
                     "The given value "
                        + value
                        + " for column "
                        + colName
                        + " in "
                        + td.getTableName()
                        + " cannot be converted from "
                        + value.getClass().getName()
                        + " to "
                        + dataType
                        + " specified in the data-dictionary"
                  );
                  var13.printStackTrace();
               }
            } else if (dataType.equals("BOOLEAN") && !(value instanceof Boolean)) {
               try {
                  this.set(columnIndex, MetaDataUtil.convert(String.valueOf(value), dataType));
                  OUT.log(
                     Level.WARNING,
                     "The given value "
                        + value
                        + " for column "
                        + colName
                        + " in "
                        + td.getTableName()
                        + " is converted from "
                        + value.getClass().getName()
                        + " to "
                        + dataType
                        + " specified in the data-dictionary"
                  );
               } catch (MetaDataException var12) {
                  OUT.log(
                     Level.WARNING,
                     "The column {0} in {1} is given a value that is instance of {2} that contradicts with {3} specified in the data-dictionary",
                     new Object[]{colName, td.getTableName(), value.getClass().getName(), dataType}
                  );
                  var12.printStackTrace();
               }
            }

            AllowedValues allowedVal = colDefn.getAllowedValues();
            if (allowedVal != null) {
               try {
                  allowedVal.validateInput(value);
               } catch (IllegalArgumentException var16) {
                  if (PersistenceInitializer.onSAS()) {
                     DataAccessException dataAccessException = new DataAccessException(
                        "Illegal AllowedValue for the column " + colDefn.getTableName() + "." + colDefn.getColumnName() + " :: " + var16.getMessage(), var16
                     );
                     dataAccessException.setTableName(td.getTableName());
                     dataAccessException.setColumnNames(new String[]{colName});
                     throw dataAccessException;
                  }

                  throw var16;
               }
            }
         }
      }
   }

   void markAsClean() {
      this.originalValues = this.cloneArray(this.values);
      this.dirtyArrColumns = null;
      this.t_oldPkValues = null;
      this.operationIndex = -1;
      this.listIndex = -1;
   }

   void markAsDirty(String columnName) {
      int columnIndex = this.findColumn(columnName);
      this.markAsDirty(columnIndex);
   }

   public void markAsDirty(int columnIndex) {
      if (columnIndex == -99) {
         int size = this.getColumns().size();
         this.dirtyArrColumns = new int[size];
         int i = 1;

         while (i <= size) {
            this.dirtyArrColumns[i - 1] = i++;
         }
      } else if (this.dirtyArrColumns == null) {
         this.dirtyArrColumns = new int[1];
         this.dirtyArrColumns[0] = columnIndex;
      } else {
         Arrays.sort(this.dirtyArrColumns);
         if (Arrays.binarySearch(this.dirtyArrColumns, columnIndex) < 0) {
            int length = this.dirtyArrColumns.length;
            int[] tempArr = new int[length + 1];
            System.arraycopy(this.dirtyArrColumns, 0, tempArr, 0, length);
            tempArr[length] = columnIndex;
            this.dirtyArrColumns = tempArr;
         }
      }

      int pkColumnIndex = this.getPKColumnIndex(columnIndex);
      if (pkColumnIndex != -1 && this.t_pkValues != null) {
         this.t_oldPkValues = this.t_oldPkValues == null ? this.t_pkValues : this.t_oldPkValues;
         this.t_pkValues = null;
      }
   }

   void makeImmutable() {
      this.immutable = true;
   }

   private void checkImmutable() {
      if (this.immutable) {
         if (!PersistenceInitializer.onSAS()) {
            throw new IllegalStateException("Row " + this + " is immutable. Cannot modify its content");
         }

         OUT.log(Level.WARNING, "Modifying an immutable Row. [{0}]", this);
      }
   }

   void clearOldPKValues() {
      this.t_oldPkValues = null;
   }

   Row.RowIdentifier getOldPKValues() {
      return this.t_oldPkValues;
   }

   boolean hasPKChanged() {
      return this.t_oldPkValues != null;
   }

   private void writeData(ObjectOutput out, Object[] values) throws IOException {
      for (Object value : values) {
         if (value instanceof Integer) {
            out.writeInt(4);
            out.writeInt((Integer)value);
         } else if (value instanceof String) {
            out.writeInt(12);
            out.writeUTF((String)value);
         } else if (value instanceof Boolean) {
            out.writeInt(16);
            out.writeBoolean((Boolean)value);
         } else if (value instanceof Long) {
            out.writeInt(-5);
            out.writeLong((Long)value);
         } else if (value instanceof Double) {
            out.writeInt(8);
            out.writeDouble((Double)value);
         } else if (value instanceof Float) {
            out.writeInt(6);
            out.writeFloat((Float)value);
         } else if (value instanceof InputStream) {
            OUT.log(Level.FINER, "Serializing BLOB value");
            Row.BlobVal bv = new Row.BlobVal((InputStream)value);
            out.writeInt(2004);
            out.writeObject(bv);
         } else {
            out.writeInt(1111);
            out.writeObject(value);
         }
      }
   }

   @Override
   public void writeExternal(ObjectOutput out) throws IOException {
      out.writeUTF("_addons");
      out.writeUTF(this.tableName);
      out.writeUTF(this.originalTableName);
      out.writeInt(this.values.length);
      this.writeData(out, this.values);
      boolean hasDirtyColumns = this.dirtyArrColumns != null && this.dirtyArrColumns.length > 0;
      out.writeBoolean(hasDirtyColumns);
      if (hasDirtyColumns) {
         out.writeObject(this.dirtyArrColumns);
      }

      boolean hasOrigValues = this.originalValues != null && this.originalValues.length > 0;
      out.writeBoolean(hasOrigValues);
      if (hasOrigValues) {
         out.writeInt(this.originalValues.length);
         this.writeData(out, this.originalValues);
      }

      out.writeUTF("MetaDigest");
      out.writeLong(this.tableDefinition.metaDigestWithDataType());
      OUT.log(Level.FINE, "MetaDigest Written :: {0}", this.tableDefinition.metaDigestWithDataType());
      out.writeUTF(this.deletedAt);
      out.flush();
   }

   @Override
   public void readExternal(ObjectInput in) throws IOException, ClassNotFoundException {
      long metaDigest = 0L;
      boolean old = Boolean.TRUE;
      this.tableName = in.readUTF();
      if (this.tableName.equalsIgnoreCase("_addons")) {
         this.tableName = in.readUTF();
         old = Boolean.FALSE;
      }

      this.originalTableName = in.readUTF();
      this.values = this.fillData(in);
      if (!old) {
         boolean hasDirtyColumns = in.readBoolean();
         if (hasDirtyColumns) {
            this.dirtyArrColumns = (int[])in.readObject();
         }

         boolean hasOrigValues = in.readBoolean();
         if (hasOrigValues) {
            this.originalValues = this.fillData(in);
         }

         String metaCheck = in.readUTF();
         if (metaCheck.equals("MetaDigest")) {
            metaDigest = in.readLong();
            OUT.log(Level.FINE, "MetaOriginal :: {0}", this.getTableDefinition().metaDigest());
            OUT.log(Level.FINE, "MetaOriginal with datatype :: {0}", this.getTableDefinition().metaDigestWithDataType());
            OUT.log(Level.FINE, "MetaSerialized :: {0}", metaDigest);
            if (this.getTableDefinition().metaDigest() != metaDigest && this.getTableDefinition().metaDigestWithDataType() != metaDigest) {
               throw new IOException("Table Definition altered! Cannot Deserialize!!!");
            }

            this.deletedAt = in.readUTF();
         } else {
            this.deletedAt = metaCheck;
         }
      } else {
         this.deletedAt = in.readUTF();
      }
   }

   private Object[] fillData(ObjectInput in) throws IOException, ClassNotFoundException {
      try {
         int size = in.readInt();
         Object[] values = new Object[size];
         OUT.log(Level.FINEST, "DataType Size {0}", new Integer(size));

         for (int i = 0; i < size; i++) {
            int type = in.readInt();
            switch (type) {
               case -6:
               case 4:
                  values[i] = new Integer(in.readInt());
                  break;
               case -5:
                  values[i] = new Long(in.readLong());
                  break;
               case 6:
                  values[i] = new Float(in.readFloat());
                  break;
               case 8:
                  values[i] = new Double(in.readDouble());
                  break;
               case 12:
                  values[i] = in.readUTF();
                  break;
               case 16:
                  values[i] = in.readBoolean();
                  break;
               case 2004:
                  OUT.log(Level.FINER, "Deserializing BLOB value");
                  Row.BlobVal v = (Row.BlobVal)in.readObject();
                  values[i] = v.getBinaryStream();
                  break;
               default:
                  values[i] = in.readObject();
            }
         }

         return values;
      } catch (IOException var7) {
         OUT.log(Level.SEVERE, "Exception while fill data", (Throwable)var7);
         throw var7;
      }
   }

   void reinit(String tableName, String tableAlias, Object[] values) {
      this.isFetchedRow = true;
      this.originalTableName = tableName;
      this.tableName = tableAlias;
      this.values = values;
      this.tableDefinition = null;
      this.columnTypes = null;
      this.tableColumns = null;
      if (this.t_pkValues != null) {
         int[] keyIndices = this.getKeyIndices();
         this.t_pkValues.init(tableAlias, keyIndices);
      }

      this.t_oldPkValues = null;
   }

   int size() {
      return this.values.length;
   }

   @Deprecated
   void clearOriginalValues() {
      this.originalValues = null;
   }

   class BlobVal implements Serializable {
      byte[] bytes = null;
      transient ByteArrayInputStream bis = null;

      BlobVal(InputStream is) throws IOException {
         try {
            BufferedInputStream bis = new BufferedInputStream(is, 2048);
            ByteArrayOutputStream bos = new ByteArrayOutputStream(2048);
            int bytesRead = 0;
            long offset = 0L;
            byte[] readBytes = new byte[2048];

            do {
               bytesRead = bis.read(readBytes);
               if (bytesRead > 0) {
                  bos.write(readBytes, (int)offset, bytesRead);
               }
            } while (bytesRead == 2048);

            this.bytes = bos.toByteArray();
            bis.close();
         } catch (IOException var9) {
            Row.OUT.log(Level.WARNING, "Exception occured while serializing BLOB column {0}", (Throwable)var9);
            throw var9;
         }
      }

      InputStream getBinaryStream() {
         if (this.bis == null) {
            this.bis = new ByteArrayInputStream(this.bytes);
         }

         return this.bis;
      }
   }

   public class RowIdentifier implements Serializable {
      private static final long serialVersionUID = -6195622954204006929L;
      Object[] values;
      int hashCode = 0;

      RowIdentifier(String tableName, int[] keys) {
         this.init(tableName, keys);
      }

      void init(String tableName, int[] keys) {
         this.values = new Object[keys.length + 1];
         this.values[0] = tableName;

         for (int i = 0; i < keys.length; i++) {
            this.values[i + 1] = Row.this.get(keys[i]);
         }

         this.hashCode = 0;
      }

      @Override
      public int hashCode() {
         try {
            int length = this.values.length;
            if (this.hashCode == 0) {
               for (int i = 0; i < length; i++) {
                  this.hashCode = this.hashCode + (i + 1) * (this.values[i] != null ? this.values[i].hashCode() : 0);
               }
            }

            return this.hashCode;
         } catch (RuntimeException var3) {
            Row.OUT.log(Level.FINE, "Error:[{0}], values:[{1}]", new Object[]{var3.getMessage(), this.values == null ? "NULL" : Arrays.toString(this.values)});
            throw var3;
         }
      }

      public void set(int index, Object value) {
         Row.this.checkImmutable();
         this.values[index] = value;
      }

      @Override
      public boolean equals(Object obj) {
         if (this == obj) {
            return true;
         } else if (this.hashCode() != obj.hashCode()) {
            return false;
         } else {
            Row.RowIdentifier rid = (Row.RowIdentifier)obj;
            return Arrays.equals(this.values, rid.values);
         }
      }

      @Override
      public String toString() {
         StringBuffer buff = new StringBuffer();
         buff.append("<");
         buff.append(this.values[0]);
         buff.append("_PK ");
         List columns = Row.this.getPKColumns();

         for (int i = 1; i < this.values.length; i++) {
            String columnName = (String)columns.get(i - 1);
            buff.append(columnName);
            buff.append("=\"");
            buff.append(this.values[i]);
            buff.append("\"");
            if (i < this.values.length - 1) {
               buff.append(", ");
            }
         }

         buff.append("/>");
         return buff.toString();
      }
   }
}
