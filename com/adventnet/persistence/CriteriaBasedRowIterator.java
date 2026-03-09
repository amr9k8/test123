package com.adventnet.persistence;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.internal.UniqueValueHolder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.ConcurrentModificationException;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CriteriaBasedRowIterator implements Iterator {
   private static final String CLASS_NAME = CriteriaBasedRowIterator.class.getName();
   private static final Logger OUT = Logger.getLogger(CLASS_NAME);
   private DataObject dataObject = null;
   private List<Row> projectedTableRows = null;
   private Criteria criteria = null;
   private Join join = null;
   private CriteriaBasedRowIterator.ITERATOR_FOR iteratorFor = null;
   private Iterator<Row> iterator = null;
   private List criteriaTableRows = null;
   private Iterator<Row> projectedTableRowsIterator = null;
   private transient int expectedModCount;
   private String projectedTableName = null;
   private String criteriaTableName = null;
   private Row currentRow = null;
   private boolean findNext = true;
   private CriteriaBasedRowIterator.ColumnBasedComparator<Row> comparator = new CriteriaBasedRowIterator.ColumnBasedComparator<>();
   private CriteriaBasedRowIterator.SortedRows<Row> matchedCriteriaRows = null;

   CriteriaBasedRowIterator(CriteriaBasedRowIterator.ITERATOR_FOR iteratorFor, List criteriaTableRows, Criteria criteria, DataObject dataObject) throws DataAccessException {
      try {
         this.dataObject = dataObject;
         this.criteria = criteria;
         this.expectedModCount = ((WritableDataObject)dataObject).modCount;
         if (criteria != null) {
            this.criteria.validateInput();
         }

         this.iteratorFor = iteratorFor;
         this.iterator = new ArrayList<>(criteriaTableRows).iterator();
      } catch (Exception var6) {
         throw new DataAccessException(var6.getMessage(), var6);
      }
   }

   CriteriaBasedRowIterator(
      CriteriaBasedRowIterator.ITERATOR_FOR iteratorFor,
      String projectedTableName,
      List projectedTableRows,
      Criteria criteria,
      List criteriaTableRows,
      DataObject dataObject,
      Join join
   ) throws DataAccessException {
      try {
         this.iteratorFor = iteratorFor;
         this.join = join;
         this.dataObject = dataObject;
         this.projectedTableName = projectedTableName;
         this.criteria = criteria;
         this.expectedModCount = ((WritableDataObject)dataObject).modCount;
         if (criteria != null) {
            this.criteria.validateInput();
         }

         this.criteriaTableName = getTableName(criteria, dataObject);
         if (join != null && join.getCriteria() != null) {
            try {
               if (this.criteriaTableName.equals(this.projectedTableName)) {
                  this.projectedTableRows = this.getMatchingRows(this.criteriaTableName, criteria, criteriaTableRows);
               } else {
                  List retCriteriaList = this.getMatchingRows(this.criteriaTableName, criteria, criteriaTableRows);
                  this.projectedTableRows = new CriteriaBasedRowIterator.SortedRows<>(null);
                  int retListSize = retCriteriaList.size();

                  for (int i = 0; i < retListSize; i++) {
                     Row condn = (Row)retCriteriaList.get(i);
                     Iterator itrRow = dataObject.getRows(projectedTableName, condn, join);

                     while (itrRow.hasNext()) {
                        Row nextRow = (Row)itrRow.next();
                        if (!this.projectedTableRows.contains(nextRow)) {
                           this.projectedTableRows.add(nextRow);
                        }
                     }
                  }
               }

               this.projectedTableRowsIterator = this.projectedTableRows.iterator();
            } catch (Exception var14) {
               throw new DataAccessException(var14.getMessage(), var14);
            }
         } else if (iteratorFor == CriteriaBasedRowIterator.ITERATOR_FOR.MULTIPLE_ROWS) {
            this.comparator.iterableTableColumns = this.getJoinColumnIndices(projectedTableName);
            this.projectedTableRows = new ArrayList<>(projectedTableRows);
            this.criteriaTableRows = new ArrayList(criteriaTableRows);
         } else {
            this.projectedTableRows = new CriteriaBasedRowIterator.SortedRows<>(null);
            this.projectedTableRows.addAll(projectedTableRows);
            this.iterator = criteriaTableRows.iterator();
         }
      } catch (Exception var15) {
         throw new DataAccessException(var15.getMessage(), var15);
      }
   }

   static String getTableName(Criteria cr, DataObject data) throws DataAccessException {
      String tabName = null;
      if (cr.getLeftCriteria() != null && cr.getRightCriteria() != null) {
         tabName = getTableName(cr.getLeftCriteria(), data);
         String rightTabName = getTableName(cr.getRightCriteria(), data);
         if (!tabName.equals(rightTabName)) {
            throw new DataAccessException("The Criteria specified has conditions from different tables including " + tabName + " and " + rightTabName);
         }
      } else {
         Column col = cr.getColumn();
         if (col == null) {
            throw new DataAccessException("Column is null in criteria : " + cr);
         }

         tabName = getTableName(col);
         if (tabName == null) {
            throw new DataAccessException("TableName should not be null");
         }

         String origTabName = ((WritableDataObject)data).getOrigTableName(tabName);
         TableDefinition td = getTableDefinition(origTabName);
         if (td != null) {
            ColumnDefinition cd = null;
            if (col.getColumnName() != null) {
               cd = td.getColumnDefinitionByName(col.getColumnName());
               if (cd == null) {
                  throw new DataAccessException("Unknown column [" + col.getColumnName() + "] in the table :: [" + td.getTableName() + "]");
               }

               col.setColumnIndex(cd.index());
            } else if (col.getColumnIndex() > 0) {
               cd = (ColumnDefinition)td.getColumnList().get(col.getColumnIndex() - 1);
            }

            if (cd == null) {
               throw new DataAccessException("Unkown column [" + col + "] specified in the criteria [" + cr + "]");
            }

            col.setType(cd.getSQLType());
            col.setDataType(cd.getDataType());
            Object value = cr.getValue();
            if (value instanceof Column) {
               Column v = (Column)value;
               if (v.getColumnName() != null) {
                  cd = td.getColumnDefinitionByName(v.getColumnName());
                  if (cd == null) {
                     throw new DataAccessException("Column does not exist");
                  }

                  v.setColumnIndex(cd.index());
               } else if (v.getColumnIndex() > 0) {
                  cd = (ColumnDefinition)td.getColumnList().get(v.getColumnIndex() - 1);
               }

               if (cd == null) {
                  throw new DataAccessException("Unkown column [" + v + "] specified in the value part of the criteria [" + cr + "]");
               }

               v.setType(cd.getSQLType());
            }
         }
      }

      return tabName;
   }

   private static String getTableName(Column column) {
      String tabName = null;

      while (column.getColumn() != null) {
         column = column.getColumn();
      }

      return column.getTableAlias();
   }

   private static TableDefinition getTableDefinition(String tableName) {
      try {
         return MetaDataUtil.getTableDefinitionByName(tableName);
      } catch (MetaDataException var2) {
         throw new IllegalArgumentException(var2);
      }
   }

   private CriteriaBasedRowIterator.SortedRows<Row> getMatchingRows(String tableName, Criteria criteria, List valueList) throws DataAccessException {
      try {
         Row initRow = null;
         Map compMap = new HashMap();
         new ArrayList();
         CriteriaBasedRowIterator.SortedRows<Row> retRow = new CriteriaBasedRowIterator.SortedRows<>(null);
         String origTableName = ((WritableDataObject)this.dataObject).getOrigTableName(tableName);
         origTableName = origTableName == null ? tableName : origTableName;
         SelectQuery query = new SelectQueryImpl(Table.getTable(origTableName, tableName));
         Criteria newCriteria = criteria != null ? (Criteria)criteria.clone() : null;
         query.setCriteria(newCriteria);
         Column[] columns = this.createColumns(origTableName, tableName);
         QueryUtil.setDataType(query);
         int size = valueList.size();

         for (int i = 0; i < size; i++) {
            initRow = (Row)valueList.get(i);
            if (initRow.getTableName().equals(tableName)) {
               List listarray = initRow.getColumns();

               for (int j = 0; j < columns.length; j++) {
                  Column column = columns[j];
                  compMap.put(column, initRow.get(column.getColumnName()));
               }

               if (newCriteria == null || newCriteria.matches(compMap)) {
                  retRow.add(initRow);
               }
            }
         }

         return retRow;
      } catch (Exception var16) {
         throw new DataAccessException(var16.getMessage(), var16);
      }
   }

   private Column[] createColumns(String origTableName, String tableName) throws MetaDataException {
      TableDefinition td = MetaDataUtil.getTableDefinitionByName(origTableName);
      List<String> columnList = td.getColumnNames();
      int columnSize = columnList.size();
      Column[] columns = new Column[columnSize];

      for (int j = 0; j < columnSize; j++) {
         Column column = new Column(tableName, j + 1);
         column.setColumnName(columnList.get(j));
         columns[j] = column;
      }

      return columns;
   }

   private Row getNextRow() {
      Row row = null;
      if (this.join == null) {
         while (this.iterator.hasNext()) {
            row = this.iterator.next();
            if (this.criteria == null || this.criteria.matches(row)) {
               return row;
            }
         }
      } else {
         if (this.join.getCriteria() != null) {
            return this.projectedTableRowsIterator.hasNext() ? this.projectedTableRowsIterator.next() : null;
         }

         Row criteriaRow = null;
         if (this.iteratorFor != CriteriaBasedRowIterator.ITERATOR_FOR.SINGLE_ROW) {
            Iterator iterator = this.getIterator();

            while (iterator.hasNext()) {
               row = (Row)iterator.next();
               if (Collections.binarySearch(this.matchedCriteriaRows, row, this.comparator) >= 0) {
                  return row;
               }
            }

            return null;
         }

         while (this.iterator.hasNext()) {
            criteriaRow = this.iterator.next();
            if (this.criteria.matches(criteriaRow)) {
               Criteria criteriaOnProjectedTable = this.getCriteriaForProjectedTable(criteriaRow);
               this.projectedTableRowsIterator = this.projectedTableRows.iterator();

               while (this.projectedTableRowsIterator.hasNext()) {
                  row = this.projectedTableRowsIterator.next();
                  if (criteriaOnProjectedTable.matches(row)) {
                     return row;
                  }
               }
            }
         }
      }

      return null;
   }

   void checkForConcurrentMod() {
      if (AppResources.DO_ITERATOR_EXCEPTION_TYPE.equalsIgnoreCase("concurrent") && this.expectedModCount != ((WritableDataObject)this.dataObject).modCount) {
         throw new ConcurrentModificationException("Modifying data object during iteration is illegal/not supported.");
      }
   }

   private Iterator<Row> getIterator() {
      if (this.iterator == null) {
         this.fillMatchedCriteriaRows();
         this.iterator = this.projectedTableRows.iterator();
         this.comparator.iterableTableColumns = this.getJoinColumnIndices(this.projectedTableName);
         this.comparator.searchableTableColumns = this.getJoinColumnIndices(this.criteriaTableName);
      }

      return this.iterator;
   }

   @Override
   public boolean hasNext() {
      if (this.findNext) {
         this.currentRow = this.getNextRow();
         this.findNext = false;
      }

      return this.currentRow != null;
   }

   @Override
   public Object next() {
      this.checkForConcurrentMod();
      if (this.findNext) {
         this.currentRow = this.getNextRow();
      }

      if (this.currentRow == null) {
         throw new NoSuchElementException("All (matching) rows are exhausted and no more rows to return");
      } else {
         this.findNext = true;
         return this.currentRow;
      }
   }

   @Override
   public void remove() {
      if (this.currentRow == null) {
         throw new IllegalAccessError("This method [iterator.remove] can be called only once per call to next().");
      } else {
         this.checkForConcurrentMod();

         try {
            this.dataObject.deleteRow(this.currentRow);
            this.expectedModCount = ((WritableDataObject)this.dataObject).modCount;
            this.currentRow = null;
            if (this.join != null && this.join.getCriteria() != null && this.projectedTableRowsIterator != null) {
               this.projectedTableRowsIterator.remove();
            } else {
               this.iterator.remove();
            }
         } catch (DataAccessException var3) {
            String message = "Exception occured while trying to remove Row from iterator";
            throw new RuntimeException(message, var3);
         }
      }
   }

   public void removeIgnoreFK() {
      if (this.currentRow == null) {
         throw new IllegalAccessError("This method [iterator.remove] can be called only once per call to next().");
      } else {
         this.checkForConcurrentMod();

         try {
            this.dataObject.deleteRowIgnoreFK(this.currentRow);
            this.expectedModCount = ((WritableDataObject)this.dataObject).modCount;
            this.currentRow = null;
            if (this.join != null && this.join.getCriteria() != null && this.projectedTableRowsIterator != null) {
               this.projectedTableRowsIterator.remove();
            } else {
               this.iterator.remove();
            }
         } catch (DataAccessException var3) {
            String message = "Exception occured while trying to remove Row from iterator";
            throw new RuntimeException(message, var3);
         }
      }
   }

   private CriteriaBasedRowIterator.SortedRows<Row> fillMatchedCriteriaRows() {
      if (this.matchedCriteriaRows == null) {
         Row row = null;
         this.comparator.iterableTableColumns = this.getJoinColumnIndices(this.criteriaTableName);
         this.matchedCriteriaRows = new CriteriaBasedRowIterator.SortedRows<>(this.comparator);
         this.iterator = this.criteriaTableRows.iterator();

         while (this.iterator.hasNext()) {
            row = this.iterator.next();
            if (this.criteria.matches(row)) {
               this.matchedCriteriaRows.add(row);
            }
         }

         this.iterator = null;
      }

      return this.matchedCriteriaRows;
   }

   private Criteria getCriteriaForProjectedTable(Row criteriaRow) {
      Criteria criteria = null;
      String[] projTableColNames = null;
      String[] criTableColNames = null;
      String baseTableName = this.join.getBaseTableName();
      if (baseTableName == null) {
         baseTableName = this.join.getBaseTable().getTableName();
      }

      if (baseTableName.equals(this.projectedTableName)) {
         projTableColNames = this.join.getBaseTableColumns();
         criTableColNames = this.join.getReferencedTableColumns();
      } else {
         projTableColNames = this.join.getReferencedTableColumns();
         criTableColNames = this.join.getBaseTableColumns();
      }

      TableDefinition td = getTableDefinition(this.projectedTableName);

      for (int index = 0; index < projTableColNames.length; index++) {
         Column col = Column.getColumn(this.projectedTableName, projTableColNames[index]);
         if (td != null && col.getType() == 1111) {
            int columnIndex = td.getColumnNames().indexOf(projTableColNames[index]);
            if (columnIndex == -1) {
               if (AppResources.ERROR_FOR_UNKNOWN_REF_COL_IN_GETROW_JOIN) {
                  throw new IllegalArgumentException("column does not exist : " + projTableColNames[index]);
               }

               OUT.log(
                  Level.WARNING,
                  "Setting coldef of column, {0} as column name, {1} used in join does not exist",
                  new Object[]{td.getColumnNames().get(index), projTableColNames[index]}
               );
               col.setDefinition((ColumnDefinition)td.getColumnList().get(index));
            } else {
               col.setDefinition((ColumnDefinition)td.getColumnList().get(columnIndex));
            }
         }

         if (index == 0) {
            criteria = new Criteria(col, criteriaRow.get(criTableColNames[index]), 0);
         } else {
            criteria = criteria.and(col, criteriaRow.get(criTableColNames[index]), 0);
         }
      }

      return criteria;
   }

   private int[] getJoinColumnIndices(String tableName) {
      String origTableName = ((WritableDataObject)this.dataObject).getOrigTableName(tableName);
      TableDefinition td = null;

      try {
         td = MetaDataUtil.getTableDefinitionByName(origTableName);
      } catch (MetaDataException var7) {
         var7.printStackTrace();
      }

      String[] cols = this.getJoinColumns(tableName);
      int[] indices = new int[cols.length];

      for (int index = 0; index < cols.length; index++) {
         indices[index] = td.getColumnIndex(cols[index]);
      }

      return indices;
   }

   private String[] getJoinColumns(String tableName) {
      return !tableName.equals(this.join.getBaseTableName())
            && (this.join.getBaseTable() == null || !this.join.getBaseTable().getTableName().equals(tableName))
         ? this.join.getReferencedTableColumns()
         : this.join.getBaseTableColumns();
   }

   private static class ColumnBasedComparator<Row> implements Comparator<Row> {
      public int[] iterableTableColumns = null;
      public int[] searchableTableColumns = null;

      private ColumnBasedComparator() {
      }

      public int compare(Row searchableRow, Row iterableRow) {
         for (int index = 0; index < this.iterableTableColumns.length; index++) {
            Comparable iterableRowValue = (Comparable)iterableRow.get(this.iterableTableColumns[index]);
            Comparable searchableRowValue = (Comparable)searchableRow.get(
               this.searchableTableColumns == null ? this.iterableTableColumns[index] : this.searchableTableColumns[index]
            );
            int compareValue = iterableRowValue instanceof UniqueValueHolder
               ? iterableRowValue.compareTo(searchableRowValue)
               : searchableRowValue.compareTo(iterableRowValue);
            if (compareValue != 0) {
               return compareValue;
            }
         }

         return 0;
      }

      @Override
      public String toString() {
         StringBuilder sb = new StringBuilder();
         sb.append("<ColumnBasedComparator iterableTableColumns=[");
         this.toString(this.iterableTableColumns, sb);
         sb.append("] searchableTableColumns=[");
         this.toString(this.searchableTableColumns, sb);
         sb.append("]/>");
         return sb.toString();
      }

      private void toString(int[] a, StringBuilder sb) {
         for (int index = 0; index < a.length; index++) {
            if (index > 0) {
               sb.append(", ");
            }

            sb.append(a[index]);
         }
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public int compare(Object var1, Object var2) {
         return this.compare((Row)var1, (Row)var2);
      }
   }

   static enum ITERATOR_FOR {
      SINGLE_ROW,
      MULTIPLE_ROWS;
   }

   private static class SortedRows<Row> extends ArrayList<Row> {
      Comparator c = null;

      public SortedRows(CriteriaBasedRowIterator.ColumnBasedComparator c) {
         this.c = c;
      }

      @Override
      public boolean add(Row row) {
         if (this.c == null) {
            return super.add(row);
         } else {
            int index = Collections.binarySearch(this, row, this.c);
            if (index >= 0) {
               return false;
            } else {
               index = Math.abs(index) - 1;
               super.add(index, row);
               return true;
            }
         }
      }
   }
}
