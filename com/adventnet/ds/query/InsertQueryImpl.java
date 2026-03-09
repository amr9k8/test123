package com.adventnet.ds.query;

import com.adventnet.db.persistence.metadata.AllowedValues;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueValueGeneration;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.DataTypeValidator;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.internal.GetUtil;
import com.adventnet.persistence.internal.UniqueValueHolder;
import com.zoho.mickey.api.DataTypeUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class InsertQueryImpl implements Cloneable {
   private String tableName;
   private InsertQueryImpl.Condition condition;
   private Object[] rowValues;
   private String[] columns;
   private int numberOfRows;
   private boolean hasDifferentPatternRowValues = false;
   private SelectQuery query;
   private TableDefinition td;
   private int hashCode = -1;

   public InsertQueryImpl(String tableName, SelectQuery query) {
      this(tableName, null, query);
   }

   public InsertQueryImpl(String tableName, SelectQuery query, InsertQueryImpl.Condition condition) {
      this(tableName, null, query, condition);
   }

   public InsertQueryImpl(String tableName, String[] cols, SelectQuery query) {
      this.tableName = tableName;
      this.query = query;
      this.setTableDefinition();
      if (cols == null) {
         List<String> columnNames = this.td.getColumnNames();
         this.columns = columnNames.toArray(new String[columnNames.size()]);
      } else {
         this.columns = cols;
      }

      this.validateInsertQuery();
   }

   public InsertQueryImpl(String tableName, String[] cols, SelectQuery query, InsertQueryImpl.Condition condition) {
      this.tableName = tableName;
      this.query = query;
      this.setTableDefinition();
      if (cols == null) {
         List<String> columnNames = this.td.getColumnNames();
         this.columns = columnNames.toArray(new String[columnNames.size()]);
      } else {
         this.columns = cols;
      }

      this.condition = condition;
      this.validateInsertQuery();
   }

   public InsertQueryImpl(String tableName, int numberOfRows) {
      this(tableName, numberOfRows, null, null);
   }

   public InsertQueryImpl(String tableName, int numberOfRows, String[] columns) {
      this(tableName, numberOfRows, null, columns);
   }

   public InsertQueryImpl(String tableName, int numberOfRows, InsertQueryImpl.Condition condition) {
      this(tableName, numberOfRows, condition, null);
   }

   public InsertQueryImpl(String tableName, int numberOfRows, InsertQueryImpl.Condition condition, String[] cols) {
      if (numberOfRows < 1) {
         throw new IllegalArgumentException("Number of rows should be greater than 0.");
      } else {
         this.tableName = tableName;
         this.setTableDefinition();
         if (cols == null) {
            List<String> columnNames = this.td.getColumnNames();
            this.columns = columnNames.toArray(new String[columnNames.size()]);
         } else {
            this.columns = cols;
         }

         this.rowValues = new Object[numberOfRows * this.columns.length];
         this.numberOfRows = 0;
         this.condition = condition;
      }
   }

   public void setTableDefinition() {
      if (this.td == null) {
         try {
            this.td = MetaDataUtil.getTableDefinitionByName(this.tableName);
         } catch (MetaDataException var2) {
            throw new IllegalArgumentException("Exception occurred while fetching the TableDefinition for the tableName :: [" + this.tableName + "]", var2);
         }

         if (this.td == null) {
            throw new IllegalArgumentException("Unknown table " + this.tableName);
         }
      }
   }

   public boolean hasDifferentPatternRowValues() {
      return this.hasDifferentPatternRowValues;
   }

   public void hasDifferentPatternRowValues(boolean value) {
      this.hasDifferentPatternRowValues = value;
   }

   public void addRow(Row row) {
      if (this.query != null) {
         throw new IllegalArgumentException("This function cannot be used for the InsertQuery containing selectquery as input.");
      } else if (!this.tableName.equals(row.getTableName())) {
         throw new IllegalArgumentException("Tablename of row " + row + " is different from InsertQuery tablename " + this.tableName);
      } else {
         int numberOfCols = this.columns.length;
         List<Integer> changedColumnIndices = row.getChangedColumnIndices();
         List<String> tableColumns = row.getColumns();

         for (Integer columnIndex : changedColumnIndices) {
            String changedColumn = tableColumns.get(columnIndex - 1);
            boolean isPresent = false;

            for (String column : this.columns) {
               if (column.equals(changedColumn)) {
                  isPresent = true;
                  break;
               }
            }

            if (!isPresent) {
               throw new IllegalArgumentException("The value of column " + changedColumn + " that is not present in insert columns is set.");
            }
         }

         int rowValueIndex = this.numberOfRows * numberOfCols;
         this.validateNumberOfRows();

         for (int i = 0; i < numberOfCols; i++) {
            this.rowValues[rowValueIndex++] = row.get(this.columns[i]);
         }

         this.numberOfRows++;
         this.validateInsertQuery();
      }
   }

   public void addRows(Row[] rows) {
      for (Row row : rows) {
         this.addRow(row);
      }
   }

   public void addValues(Object[] columnValues) {
      if (this.query != null) {
         throw new IllegalArgumentException("This function cannot be used for the InsertQuery containing selectquery as input.");
      } else if (columnValues.length != this.columns.length) {
         throw new IllegalArgumentException("Number of column values provided doesn't match the given columns in the insert query.");
      } else {
         int numberOfCols = this.columns.length;
         int rowValueIndex = this.numberOfRows * numberOfCols;
         this.validateNumberOfRows();

         for (int i = 0; i < numberOfCols; i++) {
            this.rowValues[rowValueIndex++] = columnValues[i];
         }

         this.numberOfRows++;
         this.validateInsertQuery();
      }
   }

   public void validateNumberOfRows() {
      int numberOfColumns = this.columns.length;
      int rowValuesLength = this.rowValues.length;
      if (this.numberOfRows * numberOfColumns >= rowValuesLength) {
         throw new IllegalArgumentException(
            "Number of rows reached maximum configured rows in the current InsertQueryImpl: "
               + this.numberOfRows
               + ". Please use new InsertQueryImpl instance."
         );
      }
   }

   public void validateInsertQuery() {
      if (this.query != null && this.query.getSelectColumns().size() != this.columns.length) {
         throw new IllegalArgumentException("Number of column names in insert is different from number of select columns in given selectquery.");
      } else {
         int numberOfColumns = this.columns.length;
         int startIndex = (this.numberOfRows - 1) * numberOfColumns;

         for (int j = 0; j < this.columns.length; j++) {
            String columnName = this.columns[j];
            ColumnDefinition cd = this.td.getColumnDefinitionByName(columnName);
            if (cd == null) {
               throw new IllegalArgumentException("Unknown column name specified in insert query columns :" + columnName);
            }

            if (this.query != null) {
               if (cd.isDynamic() && cd.getPhysicalColumn() != null) {
                  throw new UnsupportedOperationException("InsertQuery with Select is not supported for JSONDC columns.");
               }
            } else {
               String dataType = cd.getDataType();
               Object value = this.rowValues[startIndex++];
               UniqueValueGeneration uvg = cd.getUniqueValueGeneration();
               if (uvg != null && value == null) {
                  UniqueValueHolder uvh = new UniqueValueHolder();
                  uvh.setGeneratorName(uvg.getGeneratorName());
                  uvh.setTableName(this.td.getTableName());
                  this.rowValues[startIndex - 1] = uvh;
               } else if (value instanceof Column && ((Column)value).getType() != 1111) {
                  String fnDataType = ((Column)value).getDataType();
                  if (!fnDataType.equals(dataType)) {
                     throw new IllegalArgumentException(
                        "Given function type " + fnDataType + " does not match column type " + dataType + " for column " + columnName
                     );
                  }
               } else if (!(value instanceof UniqueValueHolder)) {
                  if (value == null) {
                     if (!DataTypeUtil.isUDT(dataType) && !cd.isNullable()) {
                        throw new IllegalArgumentException(
                           "The column, "
                              + columnName
                              + " in "
                              + this.td.getTableName()
                              + " has null value but is specified a not null constraint in data-dictionary"
                        );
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
                           try {
                              DataTypeManager.getDataTypeDefinition(dataType).getMeta().validate(value, cd.getMaxLength(), cd.getPrecision());
                           } catch (DataAccessException var11) {
                              throw new IllegalArgumentException(
                                 "EXception while validating value " + value + " for column: " + cd.getColumnName() + " with dataType: " + dataType, var11
                              );
                           }

                           DataTypeManager.getDataTypeDefinition(dataType).getMeta().validateInsertQuery(this.condition, value);
                        }
                     }

                     if (!DataTypeUtil.isUDT(dataType)) {
                        try {
                           MetaDataUtil.validate(value, dataType);
                        } catch (MetaDataException var10) {
                           throw new IllegalArgumentException(
                              "The given value "
                                 + value
                                 + " for column "
                                 + columnName
                                 + " in "
                                 + this.td.getTableName()
                                 + " is not compatible to "
                                 + dataType
                                 + " specified in the data-dictionary",
                              var10
                           );
                        }
                     }
                  }

                  AllowedValues allowedVal = cd.getAllowedValues();
                  if (allowedVal != null) {
                     allowedVal.validateInput(value);
                  }
               }
            }
         }
      }
   }

   public TableDefinition getTableDefinition() {
      return this.td;
   }

   public String getTableName() {
      return this.tableName;
   }

   public Object[] getRowValues() {
      return this.rowValues;
   }

   public List<Row> getRows() throws DataAccessException {
      List<Row> rows = new ArrayList<>();
      if (this.query != null) {
         DataObject dob = GetUtil.get(this.query);
         Iterator itr = dob.getRows(this.tableName);

         while (itr.hasNext()) {
            rows.add((Row)itr.next());
         }
      } else {
         int numberOfColumns = this.columns.length;

         for (int i = 0; i < this.numberOfRows; i++) {
            int rowIndex = i * numberOfColumns;
            Row row = new Row(this.tableName);

            for (int j = 0; j < this.columns.length; j++) {
               row.set(this.columns[j], this.rowValues[rowIndex++]);
            }

            rows.add(row);
         }
      }

      return rows;
   }

   public int getNumberOfRowsAdded() {
      return this.numberOfRows;
   }

   public SelectQuery getSelectQuery() {
      return this.query;
   }

   public String[] getColumns() {
      return this.columns;
   }

   public InsertQueryImpl.Condition getCondition() {
      return this.condition;
   }

   public void clearValues() {
      int i = 0;

      for (int j = 0; j < this.numberOfRows; j++) {
         for (int k = 0; k < this.columns.length; k++) {
            this.rowValues[i++] = null;
         }
      }

      this.numberOfRows = 0;
   }

   @Override
   public String toString() {
      StringBuilder buff = new StringBuilder();
      buff.append("InsertQuery Object:");
      buff.append("\n\tTable=");
      buff.append(this.tableName);
      buff.append(" <Columns>\n");

      for (int k = 0; k < this.columns.length; k++) {
         buff.append("  ").append(this.columns[k]);
         if (k != this.columns.length - 1) {
            buff.append(",");
         }
      }

      buff.append(" </Columns>\n");
      if (this.query != null) {
         buff.append(this.query);
      } else {
         Boolean piiForTable = Boolean.FALSE;

         try {
            piiForTable = MetaDataUtil.getAttribute(this.getTableDefinition().getPiiKey()) != null ? Boolean.TRUE : Boolean.FALSE;
         } catch (Exception var10) {
            piiForTable = Boolean.FALSE;
         }

         buff.append(" <Rows>\n");
         int i = 0;

         for (int j = 0; j < this.numberOfRows; j++) {
            buff.append("<");

            for (int kx = 0; kx < this.columns.length; kx++) {
               buff.append("  ");
               buff.append(this.columns[kx]);
               buff.append("=\"");
               if (piiForTable) {
                  if (this.getTableDefinition().getPrimaryKey().getColumnList().contains(this.columns[kx])) {
                     buff.append(this.rowValues[i++]);
                  } else {
                     buff.append("**");
                  }
               } else {
                  Object toAppend = this.rowValues[i++];

                  try {
                     boolean isencrypted = this.getTableDefinition().getColumnDefinitionByName(this.columns[kx]).isEncryptedColumn();
                     String piiValue = MetaDataUtil.getAttribute(this.getTableDefinition().getColumnDefinitionByName(this.columns[kx]).getPiiKey());
                     if (isencrypted) {
                        toAppend = "******";
                     } else if (piiValue != null) {
                        toAppend = MetaDataUtil.getPiiValueHandler().getMaskedValue(toAppend, piiValue);
                     }
                  } catch (Exception var9) {
                     toAppend = null;
                  }

                  buff.append(toAppend);
               }

               buff.append("\" ");
            }

            buff.append("/>");
            buff.append("\n");
         }

         buff.append(" </Rows>\n");
      }

      buff.append("\n\tCondition=");
      if (this.condition == InsertQueryImpl.Condition.ON_DUPLICATE_PK_UPDATE) {
         buff.append("ON_DUPLICATE_UPDATE");
      } else if (this.condition == InsertQueryImpl.Condition.ON_DUPLICATE_PK_IGNORE) {
         buff.append("ON_DUPLICATE_IGNORE");
      }

      return buff.toString();
   }

   @Override
   public Object clone() {
      InsertQueryImpl iq = null;

      try {
         iq = (InsertQueryImpl)super.clone();
      } catch (CloneNotSupportedException var3) {
         return null;
      }

      iq.tableName = this.tableName;
      iq.condition = this.condition;
      iq.numberOfRows = this.numberOfRows;
      iq.columns = (String[])this.columns.clone();
      if (this.query != null) {
         iq.query = (SelectQuery)this.query.clone();
      } else {
         iq.rowValues = (Object[])this.rowValues.clone();
      }

      iq.td = this.td;
      return iq;
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (!(obj instanceof InsertQueryImpl)) {
         return false;
      } else if (this.hashCode() != obj.hashCode()) {
         return false;
      } else {
         InsertQueryImpl iq = (InsertQueryImpl)obj;
         if (this.columns.length != iq.getColumns().length) {
            return false;
         } else {
            for (int i = 0; i < this.columns.length; i++) {
               if (!this.columns[i].equals(iq.getColumns()[i])) {
                  return false;
               }
            }

            if (this.tableName.equals(iq.getTableName()) && this.condition == iq.getCondition()) {
               if (this.query != null) {
                  if (!this.query.equals(iq.getSelectQuery())) {
                     return false;
                  }
               } else {
                  for (int ix = 0; ix < this.numberOfRows * this.columns.length; ix++) {
                     if (!this.rowValues[ix].equals(iq.getRowValues()[ix])) {
                        return false;
                     }
                  }
               }

               return true;
            } else {
               return false;
            }
         }
      }
   }

   @Override
   public int hashCode() {
      if (this.hashCode == -1) {
         this.hashCode = this.tableName.hashCode();
         if (this.condition != null) {
            this.hashCode = this.hashCode + this.condition.hashCode();
         }

         for (String column : this.columns) {
            this.hashCode = this.hashCode + column.hashCode();
         }

         if (this.query != null) {
            this.hashCode = this.hashCode + this.query.hashCode();
         } else {
            for (int i = 0; i < this.rowValues.length; i++) {
               this.hashCode = this.hashCode + (i + 1) * (this.rowValues[i] != null ? this.rowValues[i].hashCode() : 0);
            }
         }
      }

      return this.hashCode;
   }

   public static enum Condition {
      ON_DUPLICATE_PK_UPDATE,
      ON_DUPLICATE_PK_IGNORE;
   }
}
