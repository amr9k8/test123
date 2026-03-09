package com.adventnet.ds.query;

import com.adventnet.db.adapter.DTResultSetAdapter;
import com.adventnet.db.adapter.DTTransformationUtil;
import com.adventnet.db.adapter.ResultSetAdapter;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.zoho.mickey.api.DataTypeUtil;
import com.zoho.mickey.ds.Record;
import com.zoho.mickey.ds.Records;
import com.zoho.mickey.ds.Record.Type;
import java.io.InputStream;
import java.math.BigDecimal;
import java.sql.Blob;
import java.sql.Clob;
import java.sql.Date;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.sql.Timestamp;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Hashtable;
import java.util.List;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

public class DataSet implements AutoCloseable {
   private static final Logger OUT = Logger.getLogger(DataSet.class.getName());
   protected boolean closed = false;
   private ResultSetAdapter rs = null;
   private String[] columnNames = null;
   private int[] columnTypes = null;
   private String[] columnDataTypes = null;
   private int columnCount = -1;
   private Query query = null;
   private Statement stmt = null;
   private List selectColumns = null;
   private List sortColumns = null;
   private Hashtable orderHash = new Hashtable();
   int[] order = null;
   private Vector orderVect = new Vector();
   private boolean firstTime = true;
   int startIndex = -1;
   int noOfObjects = 0;
   static Collator coll = Collator.getInstance();
   private Object current = null;
   private boolean isI18nBase = false;
   private boolean isI18nPresent = false;
   private Vector currentVect = null;
   private int currentIndex = 0;
   private RowComparator rowComp = null;
   private Object nextCurrent = null;
   private int rowsProcessed = 0;
   private int checkStart = 0;

   public DataSet(ResultSetAdapter rs, Query query, List selectColumns, Statement stmt) throws SQLException {
      this(rs, selectColumns);
      this.query = query;
      this.stmt = stmt;
      this.checkPresenceOfI18nColumn();
      Range range = query.getRange();
      if (range != null) {
         this.startIndex = range.getStartIndex();
         this.noOfObjects = range.getNumberOfObjects();
      }

      this.rowComp = new RowComparator(this.sortColumns, this.orderVect, this.order);
   }

   private void checkPresenceOfI18nColumn() {
      if (this.query instanceof SelectQuery) {
         SelectQuery selectQuery = (SelectQuery)this.query;
         this.sortColumns = selectQuery.getSortColumns();
         if (this.sortColumns != null && this.sortColumns.size() != 0) {
            this.order = new int[this.sortColumns.size()];
            this.getSortOrder();
            if (this.orderVect.size() > 0 && this.orderVect.get(0) != null) {
               this.isI18nBase = true;
            }
         }
      }
   }

   private List getUnionSelectColumns() {
      List list = new ArrayList();
      return list;
   }

   private void getSortOrder() {
      int selSize = this.selectColumns.size();
      int sortSize = this.sortColumns.size();

      for (int i = 0; i < sortSize; i++) {
         SortColumn sortCol = (SortColumn)this.sortColumns.get(i);
         if (sortCol != SortColumn.NULL_COLUMN) {
            Column colInSort = sortCol.getColumn();

            for (int j = 0; j < selSize; j++) {
               Column col = (Column)this.selectColumns.get(j);
               if (colInSort.equals(col)) {
                  this.order[i] = j + 1;
                  if (sortCol.getSortOrder() == null) {
                     this.orderVect.add(null);
                  } else {
                     this.orderVect.add(sortCol.getSortOrder());
                     this.isI18nPresent = true;
                  }
                  break;
               }
            }
         }
      }
   }

   public DataSet(ResultSetAdapter rs, List selectColumns) throws SQLException {
      this.rs = rs;
      this.selectColumns = selectColumns;
      if (rs != null) {
         this.init();
      }
   }

   public DataSet(ResultSetAdapter rs, Statement stmt) throws SQLException {
      this.rs = rs;
      this.stmt = stmt;
      if (rs != null) {
         this.columnCount = rs.getColumnCount();
         this.columnNames = new String[this.columnCount];
         this.columnTypes = new int[this.columnCount];
         this.columnDataTypes = new String[this.columnCount];

         for (int i = 0; i < this.columnCount; i++) {
            this.columnNames[i] = rs.getColumnLabel(i + 1);
            this.columnTypes[i] = rs.getColumnType(i + 1);
            this.columnDataTypes[i] = rs.getMetaData().getColumnTypeName(i + 1);
         }
      }
   }

   private void init() throws SQLException {
      this.fillColumnInfo();
   }

   protected void checkClosed() throws SQLException {
      if (this.closed) {
         throw new SQLException("DataSet is already closed");
      }
   }

   public boolean isClosed() {
      return this.closed;
   }

   public int getColumnCount() throws SQLException {
      this.checkClosed();
      return this.columnCount;
   }

   public String getColumnName(int columnIndex) throws SQLException {
      this.checkClosed();
      if (columnIndex >= 1 && columnIndex <= this.columnNames.length) {
         return this.columnNames[columnIndex - 1];
      } else {
         throw new SQLException("Invalid column index");
      }
   }

   public void fillColumnInfo() throws SQLException {
      this.columnCount = this.selectColumns.size();
      this.columnNames = new String[this.columnCount];
      this.columnTypes = new int[this.columnCount];
      this.columnDataTypes = new String[this.columnCount];

      for (int i = 0; i < this.columnCount; i++) {
         Column column = (Column)this.selectColumns.get(i);
         this.columnNames[i] = column.getColumnAlias();
         this.columnTypes[i] = column.getType();
         this.columnDataTypes[i] = column.getDataType();
         if (column.getDataType() == null && DataTypeManager.getDataTypeDefinition(column.getType()) != null) {
            this.columnDataTypes[i] = DataTypeManager.getDataTypeDefinition(column.getType()).getDataType();
         }
      }
   }

   public int getColumnType(int columnIndex) throws SQLException {
      this.checkClosed();
      if (columnIndex >= 1 && columnIndex <= this.columnNames.length) {
         return this.columnTypes[columnIndex - 1];
      } else {
         throw new SQLException("Invalid column index");
      }
   }

   public String getColumnDataType(int columnIndex) throws SQLException {
      this.checkClosed();
      if (columnIndex >= 1 && columnIndex <= this.columnNames.length) {
         return this.columnDataTypes[columnIndex - 1];
      } else {
         throw new SQLException("Invalid column index");
      }
   }

   public Query getSelectQuery() {
      return this.query;
   }

   public int findColumn(String columnName) throws SQLException {
      int index = this.indexOf(columnName);
      if (index != -1) {
         return index;
      } else if ((index = this.indexOf(columnName, true)) != -1) {
         return index;
      } else {
         throw new SQLException("Column Not Found: " + columnName);
      }
   }

   public int indexOf(String columnName) throws SQLException {
      return this.indexOf(columnName, false);
   }

   private int indexOf(String columnName, boolean ignoreCase) throws SQLException {
      this.checkClosed();
      if (this.columnNames != null && this.columnNames.length != 0) {
         for (int i = 0; i < this.columnNames.length; i++) {
            if (this.columnNames[i] != null && (ignoreCase && this.columnNames[i].equalsIgnoreCase(columnName) || this.columnNames[i].equals(columnName))) {
               return i + 1;
            }
         }

         return -1;
      } else {
         OUT.log(
            Level.FINER,
            "ColumnNames list is Empty.This probably means we have a function column, which does not have a associated name.\n Try using the columnIndex"
         );
         throw new SQLException("Column Not Found: " + columnName);
      }
   }

   public boolean next() throws SQLException {
      this.checkClosed();
      if (this.noOfObjects != 0 && this.rowsProcessed == this.noOfObjects) {
         return false;
      } else if (this.isI18nPresent) {
         if (this.firstTime) {
            if (this.isI18nBase) {
               boolean next = this.doI18nProcessing(this.order[0], (Vector)this.orderVect.get(0));
               this.firstTime = false;
               if (next) {
                  if (this.currentVect == null) {
                     this.setCorrectCurrent();
                     Vector temp = (Vector)this.orderHash.get(this.current);
                     this.currentVect = (Vector)temp.remove(0);
                  }

                  this.rowsProcessed++;
               }

               return next;
            } else {
               boolean next = this.doNormalProcessing(this.order[0]);
               this.firstTime = false;
               this.rowsProcessed++;
               return next;
            }
         } else {
            this.currentVect = null;
            if (this.isI18nBase) {
               if (this.current == null && this.isI18nBase) {
                  this.setCorrectCurrent();
               }

               List tree = (Vector)this.orderHash.get(this.current);
               if (tree == null) {
                  this.processResultSet();
                  if (this.orderHash.get(this.current) == null) {
                     boolean set = this.setCorrectCurrent();
                     if (!set) {
                        return false;
                     }
                  }

                  if (this.orderHash.get(this.current) != null) {
                     Collections.sort((Vector)this.orderHash.get(this.current), this.rowComp);
                     Vector temp = (Vector)this.orderHash.get(this.current);
                     this.currentVect = (Vector)temp.remove(0);
                     this.rowsProcessed++;
                     return true;
                  }
               } else {
                  if (tree.size() != 0) {
                     Collections.sort(tree, this.rowComp);
                     this.currentVect = (Vector)tree.remove(0);
                     this.rowsProcessed++;
                     return true;
                  }

                  this.setCurrent();
                  this.processResultSet();
                  if (this.currentVect != null) {
                     return true;
                  }

                  if (this.orderHash.get(this.current) == null) {
                     boolean set = this.setCorrectCurrent();
                     if (!set) {
                        return false;
                     }
                  }

                  if (this.orderHash.get(this.current) != null) {
                     List tempSet = (Vector)this.orderHash.get(this.current);
                     if (tempSet.size() == 0) {
                        return false;
                     }

                     Collections.sort(tempSet, this.rowComp);
                     this.currentVect = (Vector)tempSet.remove(0);
                     this.rowsProcessed++;
                     return true;
                  }
               }

               return false;
            } else {
               Vector tempVect = (Vector)this.orderHash.get(this.current);
               if (tempVect == null || tempVect.size() == 0) {
                  this.rowsProcessed++;
                  return this.processCurrentSet(this.nextCurrent);
               } else if (tempVect.size() != 0) {
                  this.currentVect = (Vector)tempVect.remove(0);
                  this.rowsProcessed++;
                  return true;
               } else {
                  this.rowsProcessed++;
                  return this.processCurrentSet(this.nextCurrent);
               }
            }
         }
      } else {
         if (!this.rs.isRangeHandled()) {
            while (this.checkStart < this.startIndex - 1) {
               if (!this.rs.next()) {
                  return false;
               }

               this.checkStart++;
            }
         }

         this.rowsProcessed++;
         return this.rs.next();
      }
   }

   private boolean processCurrentSet(Object currVal) throws SQLException {
      List list = null;
      boolean next = false;
      if (currVal != null) {
         this.current = currVal;
         this.nextCurrent = null;
         next = true;
         if ((list = (Vector)this.orderHash.get(this.current)) == null) {
            list = new Vector();
            this.orderHash.put(this.current, list);
         }
      } else if (this.rs.next()) {
         next = true;
         this.setCurrent();
         list = (Vector)this.orderHash.get(this.current);
         if (list == null) {
            list = new Vector();
            this.orderHash.put(this.current, list);
         }

         this.processSingleRow(list);
      }

      while (this.rs.next()) {
         next = true;
         if (!this.getValue(this.order[0], this.columnTypes[this.order[0] - 1], true).equals(this.current)) {
            List tempList = new Vector();
            this.nextCurrent = this.getValue(this.order[0], this.columnTypes[this.order[0] - 1], true);
            this.orderHash.put(this.nextCurrent, tempList);
            this.processSingleRow(tempList);
            Collections.sort(list, this.rowComp);
            this.currentVect = (Vector)list.remove(0);
            return true;
         }

         this.processSingleRow(list);
      }

      if (list != null && list.size() > 0) {
         Collections.sort(list, this.rowComp);
         this.currentVect = (Vector)list.remove(0);
      }

      return next;
   }

   private boolean setCorrectCurrent() throws SQLException {
      try {
         while (this.current == null) {
            this.setCurrent();
         }

         while (this.orderHash.get(this.current) == null || ((Vector)this.orderHash.get(this.current)).size() == 0) {
            boolean set = this.setCurrent();
            if (!set) {
               return false;
            }
         }

         return true;
      } catch (Exception var2) {
         OUT.fine("DEBUG*inside excp of setCorrectCurrent**********");
         return false;
      }
   }

   private void processResultSet() throws SQLException {
      if (this.rs.next()) {
         if (this.getValue(this.order[0], this.columnTypes[this.order[0] - 1], true).equals(this.current)) {
            this.processCurrent();
         } else {
            this.processOthers(this.current);
         }
      }
   }

   private void processCurrent() throws SQLException {
      List set = (Vector)this.orderHash.get(this.current);
      if (set == null) {
         set = new Vector();
         this.orderHash.put(this.current, set);
      }

      this.processSingleRow(set);

      while (this.rs.next()) {
         if (!this.getValue(this.order[0], this.columnTypes[this.order[0] - 1], true).equals(this.current)) {
            List tempSet = (Vector)this.orderHash.get(this.current);
            Collections.sort(tempSet, this.rowComp);
            this.currentVect = (Vector)tempSet.remove(0);
            this.addToHash(this.getValue(this.order[0], this.columnTypes[this.order[0] - 1], true));
            return;
         }

         this.processSingleRow(set);
      }
   }

   private void processOthers(Object value) throws SQLException {
      List set = (Vector)this.orderHash.get(this.getValue(this.order[0], this.columnTypes[this.order[0] - 1], true));
      if (set == null) {
         set = new Vector();
         this.orderHash.put(this.getValue(this.order[0], this.columnTypes[this.order[0] - 1], true), set);
      }

      this.processSingleRow(set);

      while (this.rs.next()) {
         if (this.getValue(this.order[0], this.columnTypes[this.order[0] - 1], true).equals(value)) {
            this.processCurrent();
            return;
         }

         List list = (Vector)this.orderHash.get(this.getValue(this.order[0], this.columnTypes[this.order[0] - 1], true));
         if (list == null) {
            list = new Vector();
            this.orderHash.put(this.getValue(this.order[0], this.columnTypes[this.order[0] - 1], true), list);
         }

         this.processSingleRow(list);
      }
   }

   private boolean setCurrent() throws SQLException {
      if (this.isI18nBase) {
         Vector vect = (Vector)this.orderVect.get(0);
         if (this.currentIndex + 1 >= vect.size()) {
            return false;
         }

         this.current = ((Vector)this.orderVect.get(0)).get(++this.currentIndex);
      } else {
         this.current = this.getValue(this.order[0], this.columnTypes[this.order[0] - 1], true);
      }

      return true;
   }

   private boolean doI18nProcessing(int index, Vector sortOrder) throws SQLException {
      List tempList = new Vector();
      Object curr = sortOrder.get(this.currentIndex);
      int currSize = 0;
      boolean next = false;

      while (this.rs.next()) {
         next = true;
         if (curr.equals(this.getValue(index, this.columnTypes[this.order[0] - 1], true))) {
            this.processSingleRow(tempList);
         } else {
            if (tempList.size() > 0) {
               if (currSize + tempList.size() >= this.startIndex) {
                  int elemToBeRemoved = this.startIndex - currSize - 1;
                  Collections.sort(tempList, this.rowComp);
                  if (elemToBeRemoved < tempList.size()) {
                     this.removeElements(tempList, elemToBeRemoved);
                  }

                  this.orderHash.put(curr, tempList);
                  this.current = curr;
                  this.currentVect = (Vector)tempList.remove(0);
                  this.addToHash(this.getValue(index, this.columnTypes[this.order[0] - 1], true));
                  return true;
               }

               currSize += tempList.size();
               tempList.clear();
               curr = sortOrder.get(++this.currentIndex);
               this.current = curr;
            } else if (this.current != null) {
               List alreadyProcessed = (Vector)this.orderHash.get(this.current);
               if (alreadyProcessed == null || alreadyProcessed.size() <= 0) {
                  this.addToHash(this.getValue(index, this.columnTypes[this.order[0] - 1], true));
                  continue;
               }

               if (currSize + alreadyProcessed.size() < this.startIndex - 1) {
                  currSize += alreadyProcessed.size();
                  alreadyProcessed.clear();
                  curr = sortOrder.get(++this.currentIndex);
                  this.current = curr;
               } else {
                  int elemToBeRemoved = this.startIndex - currSize - 1;
                  Collections.sort(alreadyProcessed, this.rowComp);
                  if (elemToBeRemoved < alreadyProcessed.size()) {
                     this.removeElements(alreadyProcessed, elemToBeRemoved);
                  }

                  if (alreadyProcessed.size() != 0) {
                     this.currentVect = (Vector)alreadyProcessed.remove(0);
                     this.addToHash(this.getValue(index, this.columnTypes[this.order[0] - 1], true));
                     return true;
                  }
               }
            }

            this.addToHash(this.getValue(index, this.columnTypes[this.order[0] - 1], true));
         }
      }

      if (currSize < this.startIndex) {
         if (tempList.size() > 0) {
            if (currSize + tempList.size() >= this.startIndex) {
               int elemToBeRemovedx = this.startIndex - currSize - 1;
               if (elemToBeRemovedx < tempList.size()) {
                  this.removeElements(tempList, elemToBeRemovedx);
               }

               this.orderHash.put(curr, tempList);
               this.current = curr;
               Collections.sort(tempList, this.rowComp);
               this.currentVect = (Vector)tempList.remove(0);
               return true;
            }

            currSize += tempList.size();
            tempList.clear();
            curr = sortOrder.get(++this.currentIndex);
         }

         this.setCorrectCurrent();

         while (currSize < this.startIndex - 1) {
            List removableList = (Vector)this.orderHash.get(this.current);
            if (removableList == null || removableList.size() <= 0) {
               return false;
            }

            if (removableList.size() + currSize >= this.startIndex) {
               int elemToBeRemovedx = this.startIndex - currSize - 1;
               if (elemToBeRemovedx < removableList.size()) {
                  this.removeElements(removableList, elemToBeRemovedx);
               }

               this.orderHash.put(curr, tempList);
               this.current = curr;
               Collections.sort(removableList, this.rowComp);
               this.currentVect = (Vector)removableList.remove(0);
               return true;
            }

            removableList.clear();
            this.setCorrectCurrent();
         }
      }

      return next;
   }

   private boolean doNormalProcessing(int index) throws SQLException {
      Object curr = null;
      List list = new Vector();
      int currSize = 0;
      boolean next = false;

      while (this.rs.next()) {
         next = true;
         if (curr == null) {
            curr = this.getValue(index, this.columnTypes[this.order[0] - 1], true);
         }

         if (curr.equals(this.getValue(index, this.columnTypes[this.order[0] - 1], true))) {
            this.processSingleRow(list);
         } else {
            if (currSize + list.size() >= this.startIndex) {
               List tempList = new Vector();
               this.nextCurrent = this.getValue(index, this.columnTypes[this.order[0] - 1], true);
               this.orderHash.put(this.nextCurrent, tempList);
               this.processSingleRow(tempList);
               int elemToBeRemoved = this.startIndex - currSize - 1;
               Collections.sort(list, this.rowComp);
               if (elemToBeRemoved < list.size()) {
                  this.removeElements(list, elemToBeRemoved);
               }

               this.orderHash.put(curr, list);
               this.current = curr;
               this.currentVect = (Vector)list.remove(0);
               return next;
            }

            currSize += list.size();
            list.clear();
            curr = this.getValue(index, this.columnTypes[this.order[0] - 1], true);
            this.processSingleRow(list);
         }
      }

      if (next) {
         this.current = curr;
         this.orderHash.put(this.current, list);
         Collections.sort(list, this.rowComp);
         this.currentVect = (Vector)list.remove(0);
      }

      return next;
   }

   private void removeElements(List list, int noOfElem) {
      for (int i = 0; i < noOfElem; i++) {
         list.remove(i);
      }
   }

   private void addToHash(Object value) throws SQLException {
      List list = (Vector)this.orderHash.get(value);
      if (list == null) {
         list = new Vector();
         this.orderHash.put(value, list);
      }

      this.processSingleRow(list);
   }

   private void processSingleRow(List list) throws SQLException {
      Vector vect = new Vector();
      int selColSize = this.selectColumns.size();

      for (int i = 0; i < selColSize; i++) {
         Object obj = this.getValue(i + 1, this.columnTypes[i], true);
         vect.add(obj);
      }

      list.add(vect);
   }

   public int getRow() throws SQLException {
      this.checkClosed();
      return this.rs.getRow();
   }

   public boolean relative(int rows) throws SQLException {
      this.checkClosed();
      return this.rs.relative(rows);
   }

   @Override
   public void close() throws SQLException {
      if (!this.closed) {
         if (this.rs != null) {
            this.rs.close();
         }

         if (this.stmt != null) {
            this.stmt.close();
         }

         this.closed = true;
      }
   }

   @Override
   public String toString() {
      StringBuffer buff = new StringBuffer();
      buff.append("<DATASET").append("\n   closed=").append(this.closed);
      if (this.query != null) {
         buff.append("\n  <SELECT-QUERY ").append(this.query);
         buff.append(">");
         buff.append("\n  </SELECT-QUERY>");
      } else {
         buff.append("\n  <SELECT-ATTRIBUTES ").append(this.selectColumns);
         buff.append(">");
         buff.append("\n  </SELECT-ATTRIBUTES>");
      }

      buff.append("\n   >");
      buff.append("</DATASET>");
      return buff.toString();
   }

   public boolean wasNull() throws SQLException {
      this.checkClosed();
      return this.rs.wasNull();
   }

   public Object getValue(int columnIndex) throws SQLException {
      this.checkClosed();
      return this.getValue(columnIndex, this.columnTypes[columnIndex - 1]);
   }

   public Object getValue(String columnName) throws SQLException {
      int columnIndex = this.findColumn(columnName);
      return this.getValue(columnIndex);
   }

   public Object getValue(int columnIndex, int type) throws SQLException {
      return this.currentVect != null ? this.currentVect.get(columnIndex - 1) : this.getValue(columnIndex, type, false);
   }

   public Object getValue(String columnAlias, int type) throws SQLException {
      return this.currentVect != null ? this.currentVect.get(this.findColumn(columnAlias) - 1) : this.getValue(this.findColumn(columnAlias), type, false);
   }

   private Object getValue(int columnIndex, int type, boolean i18n) throws SQLException {
      Object value = null;
      switch (type) {
         case -16:
         case -9:
         case -3:
         case -1:
         case 1:
         case 12:
            value = this.rs.getString(columnIndex);
            break;
         case -7:
         case 16:
            value = this.rs.getBoolean(columnIndex);
            break;
         case -6:
         case 4:
         case 5:
            int intVal = this.rs.getInt(columnIndex);
            value = new Integer(intVal);
            break;
         case -5:
            long longVal = this.rs.getLong(columnIndex);
            value = new Long(longVal);
            break;
         case -4:
         case -2:
         case 2004:
            value = this.rs.getBlobAsInputStream(columnIndex);
            break;
         case 2:
         case 8:
            double doubleVal = this.rs.getDouble(columnIndex);
            value = new Double(doubleVal);
            break;
         case 3:
            value = this.rs.getBigDecimal(columnIndex);
            break;
         case 6:
         case 7:
            float floatVal = this.rs.getFloat(columnIndex);
            value = new Float(floatVal);
            break;
         case 91:
            value = this.rs.getDate(columnIndex);
            break;
         case 92:
            value = this.rs.getTime(columnIndex);
            break;
         case 93:
            value = this.rs.getTimestamp(columnIndex);
            break;
         case 2005:
            value = this.rs.getClob(columnIndex);
            break;
         default:
            String dataType = this.columnDataTypes[columnIndex - 1];
            String database = this.rs.getDBType();
            if (!DataTypeUtil.isUDT(dataType)) {
               if (this.selectColumns == null) {
                  return this.rs.getObject(columnIndex);
               }

               throw new SQLException(
                  "Unknown type ["
                     + dataType
                     + " - "
                     + type
                     + "] received for column ["
                     + this.rs.getColumnName(columnIndex)
                     + "] columnIndex [index "
                     + columnIndex
                     + "]"
               );
            }

            DTResultSetAdapter rsResultSetAdapter = this.rs.getDTResultSetAdapter(dataType);
            if (rsResultSetAdapter == null) {
               throw new IllegalArgumentException(
                  "DTResultSetAdapter is not defined for the type :: " + DataTypeManager.getDataTypeDefinition(dataType).getDataType()
               );
            }

            Column selectCol = null;
            if (this.query instanceof SelectQuery) {
               selectCol = ((SelectQuery)this.query).getSelectColumn(columnIndex - 1);
            } else if (this.query instanceof UnionQuery) {
               selectCol = ((UnionQuery)this.query).getSelectColumn(columnIndex - 1);
            }

            value = this.rs.getDTResultSetAdapter(dataType).getValue(this.rs, columnIndex, dataType);
            String tableName = null;
            String columnName = null;
            ColumnDefinition cd = selectCol.getDefinition();
            if (cd != null) {
               tableName = cd.getTableName();

               try {
                  TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
                  if (td.isTemplate()) {
                     tableName = selectCol.getTableAlias();
                     String tableNameForAlias = null;
                     if (this.query instanceof SelectQuery) {
                        tableNameForAlias = ((SelectQuery)this.query).getTableNameForTableAlias(tableName);
                     } else if (this.query instanceof UnionQuery) {
                        tableNameForAlias = ((UnionQuery)this.query).getTableNameForTableAlias(tableName);
                     }

                     if (tableNameForAlias != null) {
                        tableName = tableNameForAlias;
                     }
                  }
               } catch (MetaDataException var22) {
                  throw new SQLException("Exception while getting table defintion of table: " + tableName);
               }

               columnName = cd.getColumnName();

               try {
                  value = DTTransformationUtil.unTransform(tableName, this.getColumnName(columnIndex), value, dataType, this.rs.getDBType());
               } catch (Exception var21) {
                  throw new SQLException("Exception during transforming data." + var21);
               }
            } else {
               OUT.log(
                  Level.WARNING,
                  "Column Definition is null for column: " + selectCol.getColumnName() + ". So passing tablename and columnname as null for transformation."
               );

               try {
                  value = DTTransformationUtil.unTransform(null, null, value, dataType, this.rs.getDBType());
               } catch (Exception var20) {
                  throw new SQLException("Exception during transforming data." + var20);
               }
            }
      }

      if (this.rs.wasNull()) {
         value = null;
      }

      return value;
   }

   /** @deprecated */
   public String getString(int columnIndex) throws SQLException {
      Object val = this.getValue(columnIndex);
      return val == null ? null : String.valueOf(val);
   }

   /** @deprecated */
   public long getLong(int columnIndex) throws SQLException {
      Number value = (Number)this.getValue(columnIndex);
      return value == null ? 0L : value.longValue();
   }

   /** @deprecated */
   public float getFloat(int columnIndex) throws SQLException {
      Number value = (Number)this.getValue(columnIndex);
      return value == null ? 0.0F : value.floatValue();
   }

   /** @deprecated */
   public double getDouble(int columnIndex) throws SQLException {
      Number value = (Number)this.getValue(columnIndex);
      return value == null ? 0.0 : value.doubleValue();
   }

   public Date getDate(int columnIndex) throws SQLException {
      Date value = (Date)this.getValue(columnIndex);
      return value == null ? null : value;
   }

   public String getAsString(int columnIndex) throws SQLException {
      if (this.query != null) {
         String dataType = this.columnDataTypes[columnIndex - 1];
         int type = this.columnTypes[columnIndex - 1];
         if (null != dataType ? DataTypeUtil.isUDT(dataType) : DataTypeUtil.isUDT(type)) {
            Object value = this.getValue(columnIndex);
            if (value == null) {
               return null;
            }

            return String.valueOf(value);
         }
      }

      return this.rs.getString(columnIndex);
   }

   public Boolean getAsBoolean(int columnIndex) throws SQLException {
      return this.rs.getBoolean(columnIndex);
   }

   public Date getAsDate(int columnIndex) throws SQLException {
      return this.rs.getDate(columnIndex);
   }

   public Time getAsTime(int columnIndex) throws SQLException {
      return this.rs.getTime(columnIndex);
   }

   public Timestamp getAsTimestamp(int columnIndex) throws SQLException {
      return this.rs.getTimestamp(columnIndex);
   }

   public Long getAsLong(int columnIndex) throws SQLException {
      return this.rs.getLong(columnIndex);
   }

   public BigDecimal getAsDecimal(int columnIndex) throws SQLException {
      return this.rs.getBigDecimal(columnIndex);
   }

   public InputStream getAsBlob(int columnIndex) throws SQLException {
      return this.rs.getBlobAsInputStream(columnIndex);
   }

   public String getAsString(String columnAlias) throws SQLException {
      int columnIndex = this.findColumn(columnAlias);
      if (this.query != null && columnIndex != -1) {
         String dataType = this.columnDataTypes[columnIndex - 1];
         int type = this.columnTypes[columnIndex - 1];
         if (null != dataType ? DataTypeUtil.isUDT(dataType) : DataTypeUtil.isUDT(type)) {
            Object value = this.getValue(columnIndex);
            if (value == null) {
               return null;
            }

            return String.valueOf(value);
         }
      }

      return this.rs.getString(columnAlias);
   }

   public Boolean getAsBoolean(String columnAlias) throws SQLException {
      return this.rs.getBoolean(columnAlias);
   }

   public Date getAsDate(String columnAlias) throws SQLException {
      return this.rs.getDate(columnAlias);
   }

   public Time getAsTime(String columnAlias) throws SQLException {
      return this.rs.getTime(columnAlias);
   }

   public Timestamp getAsTimestamp(String columnAlias) throws SQLException {
      return this.rs.getTimestamp(columnAlias);
   }

   public Long getAsLong(String columnAlias) throws SQLException {
      return this.rs.getLong(columnAlias);
   }

   public BigDecimal getAsDecimal(String columnAlias) throws SQLException {
      return this.rs.getBigDecimal(columnAlias);
   }

   public InputStream getAsBlob(String columnAlias) throws SQLException {
      return this.rs.getBlobAsInputStream(columnAlias);
   }

   /** @deprecated */
   public Blob getBlob(int columnIndex) throws SQLException {
      return (Blob)this.getValue(columnIndex);
   }

   /** @deprecated */
   public Clob getClob(int columnIndex) throws SQLException {
      return (Clob)this.getValue(columnIndex);
   }

   /** @deprecated */
   public int getInt(int columnIndex) throws SQLException {
      Number value = (Number)this.getValue(columnIndex);
      return value == null ? 0 : value.intValue();
   }

   /** @deprecated */
   public String getString(String columnName) throws SQLException {
      int columnIndex = this.findColumn(columnName);
      return this.getString(columnIndex);
   }

   /** @deprecated */
   public Blob getBlob(String columnName) throws SQLException {
      return (Blob)this.getValue(columnName);
   }

   /** @deprecated */
   public Clob getClob(String columnName) throws SQLException {
      return (Clob)this.getValue(columnName);
   }

   /** @deprecated */
   public double getDouble(String columnName) throws SQLException {
      int columnIndex = this.findColumn(columnName);
      return this.getDouble(columnIndex);
   }

   /** @deprecated */
   public float getFloat(String columnName) throws SQLException {
      int columnIndex = this.findColumn(columnName);
      return this.getFloat(columnIndex);
   }

   /** @deprecated */
   public int getInt(String columnName) throws SQLException {
      int columnIndex = this.findColumn(columnName);
      return this.getInt(columnIndex);
   }

   /** @deprecated */
   public long getLong(String columnName) throws SQLException {
      int columnIndex = this.findColumn(columnName);
      return this.getLong(columnIndex);
   }

   public Date getDate(String columnName) throws SQLException {
      int columnIndex = this.findColumn(columnName);
      return this.getDate(columnIndex);
   }

   public boolean isNumber(int columnIndex) throws SQLException {
      return this.rs.isNumber(columnIndex);
   }

   public boolean isNumber(String columnAlias) throws SQLException {
      return this.rs.isNumber(this.findColumn(columnAlias));
   }

   public boolean isDate(int columnIndex) throws SQLException {
      return this.rs.isDate(columnIndex);
   }

   public boolean isDate(String columnAlias) throws SQLException {
      return this.rs.isDate(this.findColumn(columnAlias));
   }

   public boolean isTime(int columnIndex) throws SQLException {
      return this.rs.isTime(columnIndex);
   }

   public boolean isTime(String columnAlias) throws SQLException {
      return this.rs.isTime(this.findColumn(columnAlias));
   }

   public boolean isTimestamp(int columnIndex) throws SQLException {
      return this.rs.isTimestamp(columnIndex);
   }

   public boolean isTimestamp(String columnAlias) throws SQLException {
      return this.rs.isTimestamp(this.findColumn(columnAlias));
   }

   public boolean isChar(int columnIndex) throws SQLException {
      return this.rs.isChar(columnIndex);
   }

   public boolean isChar(String columnAlias) throws SQLException {
      return this.rs.isChar(this.findColumn(columnAlias));
   }

   public boolean isBlob(int columnIndex) throws SQLException {
      return this.rs.isBlob(columnIndex);
   }

   public boolean isBlob(String columnAlias) throws SQLException {
      return this.rs.isBlob(this.findColumn(columnAlias));
   }

   public boolean isBoolean(int columnIndex) throws SQLException {
      return this.rs.isBoolean(columnIndex);
   }

   public boolean isBoolean(String columnAlias) throws SQLException {
      return this.rs.isBoolean(this.findColumn(columnAlias));
   }

   public String getColumnClassName(int columnIndex) throws SQLException {
      return this.rs.getClassType(columnIndex);
   }

   public String getColumnClassName(String columnAlias) throws SQLException {
      return this.rs.getClassType(this.findColumn(columnAlias));
   }

   public int getFetchSize() throws SQLException {
      return this.rs.getFetchSize();
   }

   public int getType() throws SQLException {
      return this.rs.getType();
   }

   public ResultSetAdapter getResultSetAdapter() {
      return this.rs;
   }

   public Stream<Record> stream() throws SQLException {
      return this.stream(Type.LITE);
   }

   public Stream<Record> stream(Type type) throws SQLException {
      return this.stream(type, true);
   }

   public Stream<Record> stream(Type type, boolean useConfiguredValueSupplier) throws SQLException {
      return Records.stream(this, type, useConfiguredValueSupplier);
   }
}
