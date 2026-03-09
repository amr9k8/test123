package com.adventnet.ds.query;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import java.io.Externalizable;
import java.io.IOException;
import java.io.ObjectInput;
import java.io.ObjectOutput;
import java.lang.ref.SoftReference;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class Column implements Externalizable, Cloneable {
   private static final long serialVersionUID = -1989098407084027698L;
   private static final transient Logger OUT = Logger.getLogger(Column.class.getName());
   public static final int DISTINCT = 1;
   public static final int COUNT = 2;
   public static final int MIN = 3;
   public static final int MAX = 4;
   public static final int SUM = 5;
   public static final int AVG = 6;
   private String tableAlias = null;
   private String columnName = null;
   private int columnIndex = -1;
   private String columnAlias = null;
   private Column column = null;
   private int function = 0;
   private int type = 1111;
   private ColumnDefinition columnDefinition = null;
   private boolean encrypted = false;
   private static final Map<String, SoftReference<Column>> KEYVSCOLUMN = new ConcurrentHashMap<>(2500, 0.25F, 5);
   private boolean immutable = false;
   private String key = null;
   int hashCode = -999999999;
   private String dataType = null;

   /** @deprecated */
   public Column() {
   }

   public Column(String tableAlias, String columnName) {
      this(tableAlias, columnName, columnName);
   }

   public Column(String tableAlias, int columnIndex) {
      this(tableAlias, null);
      this.columnIndex = columnIndex;
   }

   public Column(String tableAlias, String columnName, String columnAlias) {
      this.tableAlias = tableAlias;
      this.columnName = columnName;
      this.columnAlias = columnAlias;
   }

   public Column(String tableAlias, int columnIndex, String columnAlias) {
      this(tableAlias, null, columnAlias);
      this.columnIndex = columnIndex;
   }

   public static Column getColumn(String tableAlias, String columnName) {
      return getColumn(tableAlias, columnName, null);
   }

   public static Column getColumn(String tableAlias, String columnName, String columnAlias) {
      if (tableAlias != null && !tableAlias.equals("") && columnName != null && !columnName.equals("") || tableAlias == null && columnName.equals("*")) {
         String keyName = ((tableAlias == null ? "" : tableAlias + "_")
               + columnName
               + (columnAlias != null && !columnAlias.equals("") ? "_" + columnAlias : ""))
            .intern();
         SoftReference<Column> sr = KEYVSCOLUMN.get(keyName);
         Column retCol = null;
         if (sr != null) {
            retCol = sr.get();
            if (retCol == null) {
               OUT.log(
                  Level.FINER,
                  "SoftReference object cleared but finalize method not invoked hence  NULL Column obtained from Cache for the tableAlias :: [${0}] columnName :: [${1} ] columnAlias :: [${2}]",
                  new Object[]{tableAlias, columnName, columnAlias}
               );
               retCol = getNewColumnInstanceFromCache(tableAlias, columnName, columnAlias, keyName);
            }
         } else {
            retCol = getNewColumnInstanceFromCache(tableAlias, columnName, columnAlias, keyName);
         }

         return retCol;
      } else {
         throw new IllegalArgumentException("TableAlias and ColumnName cannot be null/empty.");
      }
   }

   private static Column getNewColumnInstanceFromCache(String tableName, String columnName, String columnAlias, String keyName) {
      Column retCol = null;
      if (columnAlias != null && !columnAlias.equals("")) {
         retCol = new Column(tableName, columnName, columnAlias);
      } else {
         retCol = new Column(tableName, columnName);
      }

      SoftReference<Column> sr = new SoftReference<>(retCol);
      KEYVSCOLUMN.put(keyName, sr);
      retCol.key = keyName;
      retCol.immutable = true;
      return retCol;
   }

   private Column(Column column, int function) {
      this.column = column;
      this.function = function;
   }

   @Deprecated
   public Column distinct() {
      return new Column(this, 1);
   }

   public Column count() {
      return new Column(this, 2);
   }

   public Column minimum() {
      return new Column(this, 3);
   }

   public Column maximum() {
      return new Column(this, 4);
   }

   public Column summation() {
      return new Column(this, 5);
   }

   public Column average() {
      return new Column(this, 6);
   }

   public Column getColumn() {
      return this.column;
   }

   public String getTableAlias() {
      return this.tableAlias;
   }

   /** @deprecated */
   public void setTableAlias(String tableAlias) {
      if (this.immutable) {
         throw new UnsupportedOperationException("Trying to change the tableAlias for a column instance which has been instantiated using Column.getColumn().");
      } else {
         this.tableAlias = tableAlias;
      }
   }

   public String getColumnName() {
      return this.columnName;
   }

   public int getColumnIndex() {
      return this.getDefinition() != null ? this.getDefinition().index() : this.columnIndex;
   }

   /** @deprecated */
   public void setColumnIndex(int columnIndex) {
      this.columnIndex = columnIndex;
   }

   /** @deprecated */
   public void setColumnName(String columnName) {
      if (this.immutable) {
         throw new UnsupportedOperationException("Trying to change the columnName for a column instance which has been instantiated using Column.getColumn().");
      } else {
         this.columnName = columnName;
      }
   }

   public String getColumnAlias() {
      return this.columnAlias;
   }

   public void setColumnAlias(String columnAlias) {
      if (this.immutable) {
         throw new UnsupportedOperationException("Trying to change the columnAlias for a column instance which has been instantiated using Column.getColumn().");
      } else {
         this.columnAlias = columnAlias;
      }
   }

   public int getFunction() {
      return this.function;
   }

   public int getType() {
      if (this.columnDefinition != null) {
         return this.columnDefinition.getSQLType();
      } else {
         return this.dataType != null ? MetaDataUtil.getJavaSQLType(this.dataType) : this.type;
      }
   }

   public void setType(int type) {
      this.type = type;
   }

   public void setDefinition(ColumnDefinition colDef) {
      this.columnDefinition = colDef;
      if (this.columnDefinition != null) {
         this.encrypted = this.columnDefinition.isEncryptedColumn();
      }
   }

   public ColumnDefinition getDefinition() {
      return this.columnDefinition;
   }

   public boolean isEncrypted() {
      return this.getDefinition() != null ? this.getDefinition().isEncryptedColumn() : this.encrypted;
   }

   @Override
   public boolean equals(Object obj) {
      Column col = null;
      if (this == obj) {
         return true;
      } else if (obj instanceof Column) {
         col = (Column)obj;
         if (col.getColumn() != null) {
            return col.getFunction() == this.getFunction() && this.getColumn() != null ? this.getColumn().equals(col.getColumn()) : false;
         } else {
            boolean equals = false;
            equals = this.equals(this.tableAlias, col.getTableAlias());
            if (!equals) {
               return false;
            } else if (col.getColumnIndex() != -1 && this.getColumnIndex() != -1) {
               return col.getColumnIndex() == this.getColumnIndex();
            } else {
               return this.columnName != null && col.getColumnName() != null && !"<DUMMY_COLUMN>".equalsIgnoreCase(col.getColumnName())
                  ? this.columnName.equals(col.getColumnName())
                  : this.equals(this.columnAlias, col.getColumnAlias());
            }
         }
      } else {
         return false;
      }
   }

   private boolean equals(Object o1, Object o2) {
      if (o1 == o2) {
         return true;
      } else {
         return o1 != null && o2 != null ? o1.equals(o2) : false;
      }
   }

   @Override
   public int hashCode() {
      if (this.hashCode == -999999999) {
         this.hashCode = this.hashCode(this.tableAlias);
      }

      return this.hashCode;
   }

   private int hashCode(Object obj) {
      return obj == null ? 0 : obj.hashCode();
   }

   @Override
   public String toString() {
      StringBuilder columnBuffer = new StringBuilder();
      this.processColumn(this, columnBuffer);
      this.getAliasedColumn(this, columnBuffer);
      return columnBuffer.toString();
   }

   private void processColumn(Column column, StringBuilder columnBuffer) {
      if (column != null) {
         Column subColumn = column.getColumn();
         if (subColumn != null) {
            this.processColumn(subColumn, columnBuffer);
         } else {
            String tAlias = column.getTableAlias();
            String cName = column.getColumnName();
            if (cName == null && this.getColumnIndex() != -1) {
               cName = String.valueOf(this.getColumnIndex());
            }

            if (tAlias != null) {
               columnBuffer.append(tAlias).append(".").append(cName);
            } else {
               columnBuffer.append(cName);
            }
         }

         int func = column.getFunction();
         if (func != 0 && func == 1) {
            columnBuffer.insert(0, "DISTINCT(").append(")");
         } else if (func != 0 && func == 2) {
            columnBuffer.insert(0, "COUNT(").append(")");
         } else if (func != 0 && func == 3) {
            columnBuffer.insert(0, "MIN(").append(")");
         } else if (func != 0 && func == 4) {
            columnBuffer.insert(0, "MAX(").append(")");
         } else if (func != 0 && func == 5) {
            columnBuffer.insert(0, "SUM(").append(")");
         } else if (func != 0 && func == 6) {
            columnBuffer.insert(0, "AVG(").append(")");
         }
      }
   }

   private void getAliasedColumn(Column column, StringBuilder colBuffer) {
      String colAlias = column.getColumnAlias();
      String colName = column.getColumnName();
      if (colAlias != null && colName != null && !colName.equals(colAlias) || column.getFunction() != 0 && column.getFunction() != 1 && colAlias != null) {
         colBuffer.append(" ").append(colAlias);
      }
   }

   @Override
   public Object clone() {
      try {
         Column newColumn = (Column)super.clone();
         newColumn.hashCode = -999999999;
         newColumn.immutable = false;
         return newColumn;
      } catch (CloneNotSupportedException var2) {
         return null;
      }
   }

   @Override
   public void writeExternal(ObjectOutput out) throws IOException {
      out.writeUTF(this.tableAlias);
      if (this.columnName == null) {
         this.columnName = "";
      }

      out.writeUTF(this.columnName);
      out.writeInt(this.columnIndex);
      if (this.columnAlias == null) {
         this.columnAlias = "";
      }

      out.writeUTF(this.columnAlias);
      if (this.column == null) {
         out.writeUTF("COLUMN_NULL");
      } else {
         out.writeUTF("COLUMN_NOT_NULL");
         this.column.writeExternal(out);
      }

      out.writeInt(this.function);
      out.writeInt(this.type);
      out.writeBoolean(this.encrypted);
   }

   @Override
   public void readExternal(ObjectInput in) throws IOException, ClassNotFoundException {
      this.tableAlias = in.readUTF();
      this.columnName = in.readUTF();
      if (this.columnName.trim().length() == 0) {
         this.columnName = null;
      }

      this.columnIndex = in.readInt();
      this.columnAlias = in.readUTF();
      if (this.columnAlias.trim().length() == 0) {
         this.columnAlias = null;
      }

      String colNull = in.readUTF();
      if (colNull.equals("COLUMN_NULL")) {
         this.column = null;
      } else {
         this.column = new Column();
         this.column.readExternal(in);
      }

      this.function = in.readInt();
      this.type = in.readInt();
      this.encrypted = in.readBoolean();
   }

   public String getDataType() {
      return this.columnDefinition != null ? this.columnDefinition.getDataType() : this.dataType;
   }

   public void setDataType(String dataType) {
      this.dataType = dataType;
   }

   public static Function createFunction(String functionName, Object... args) {
      return new Function(functionName, args);
   }

   public static Operation createOperation(Operation.operationType operation, Object lhsArg, Object rhsArg) {
      return new Operation(operation, lhsArg, rhsArg);
   }

   void setFunction(int function) {
      this.function = function;
   }

   void setColumn(Column subColumn) {
      this.column = subColumn;
   }
}
