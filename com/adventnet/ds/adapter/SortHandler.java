package com.adventnet.ds.adapter;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SortColumn;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SortHandler {
   private DataSet[] dataSets = null;
   private SelectQuery query = null;
   private static SelectQuery modified = null;
   private List unProcessedList = new ArrayList();
   int[] sortIndexes = null;
   boolean[] sortOrders = null;
   private static final Logger OUT = Logger.getLogger(SortHandler.class.getName());

   public SortHandler(DataSet[] dataSets, SelectQuery query) throws DataSourceException {
      this.dataSets = dataSets;
      this.query = query;
      if (modified == null) {
         modified = query;
      }

      List selectCols = modified.getSelectColumns();
      List<SortColumn> sortCols = modified.getSortColumns();
      this.fillSortIndexes(selectCols, sortCols);
   }

   public static void doPreProcessing(SelectQuery modifiable) throws DataSourceException {
      modified = modifiable;
      List<SortColumn> sortCols = modified.getSortColumns();
      if (sortCols.size() != 0) {
         addSortColAsSelectCol();
      }
   }

   private static void addSortColumns() {
      List selectCols = modified.getSelectColumns();
      int selSize = selectCols.size();

      for (int i = 0; i < selSize; i++) {
         Column col = (Column)selectCols.get(i);
         if (col.getColumn() == null) {
            modified.addSortColumn(new SortColumn(col, true));
         } else if (col.getFunction() == 1) {
            modified.addSortColumn(new SortColumn(col.getColumn(), true));
         }
      }
   }

   private static void addSortColAsSelectCol() {
      List<SortColumn> sortCols = modified.getSortColumns();
      List selectCols = modified.getSelectColumns();
      int sortSize = sortCols.size();

      for (int i = 0; i < sortSize; i++) {
         SortColumn sortCol = sortCols.get(i);
         Column col = sortCol.getColumn();
         if (!selectCols.contains(col)) {
            modified.addSelectColumn(col);
         }
      }
   }

   public List getNextRows() throws DataSourceException {
      try {
         for (int i = 0; i < this.dataSets.length; i++) {
            DataSet ds = this.dataSets[i];
            OUT.log(Level.FINE, "DataSets : " + ds);
         }

         List toBeProcessed = new ArrayList();
         DataSet mainDataSet = this.dataSets[0];
         int dsSize = this.dataSets.length;
         this.callNext();
         if (!mainDataSet.isClosed()) {
            toBeProcessed.add(mainDataSet);
         }

         for (int i = 1; i < dsSize; i++) {
            DataSet dsSet = this.dataSets[i];
            if (!dsSet.isClosed()) {
               int compared = this.compareDataSets(mainDataSet, dsSet);
               if (compared == 0) {
                  toBeProcessed.add(dsSet);
                  mainDataSet = dsSet;
               } else if (compared < 0) {
                  this.unProcessedList.add(dsSet);
               } else if (compared > 0) {
                  this.unProcessedList.addAll(toBeProcessed);
                  toBeProcessed.clear();
                  toBeProcessed.add(dsSet);
                  mainDataSet = dsSet;
               }
            }
         }

         return this.formRowsList(toBeProcessed);
      } catch (SQLException var7) {
         throw new DataSourceException(var7.getMessage());
      }
   }

   private List processDataSets() throws SQLException {
      List rows = new ArrayList();
      int dsLength = this.dataSets.length;

      for (int i = 0; i < dsLength; i++) {
         DataSet ds = this.dataSets[i];
         int cnt = ds.getColumnCount();
         if (ds.next()) {
            List row = new ArrayList();

            for (int j = 0; j < cnt; j++) {
               row.add(ds.getValue(j + 1));
            }

            rows.add(row);
         }
      }

      return rows;
   }

   private List formRowsList(List dataSets) throws SQLException {
      List rowsList = new ArrayList();
      List selectCols = this.query.getSelectColumns();
      int selSize = selectCols.size();
      int dsSize = dataSets.size();
      OUT.logp(Level.FINE, SortHandler.class.getName(), "formRowsList", "SelectedColumns : {0} , DataSets : {1}", new Object[]{selectCols, dataSets});

      for (int i = 0; i < dsSize; i++) {
         DataSet current = (DataSet)dataSets.get(i);
         if (current != null) {
            List row = new ArrayList();

            for (int j = 0; j < selSize; j++) {
               Object value = current.getValue(j + 1);
               row.add(value);
            }

            rowsList.add(row);
         }
      }

      OUT.logp(Level.FINE, SortHandler.class.getName(), "formRowsList", "rowsList : {0}", new Object[]{rowsList});
      if (rowsList.size() == 0) {
         rowsList = null;
      }

      return rowsList;
   }

   private void callNext() throws DataSourceException {
      try {
         int dsSize = this.dataSets.length;

         for (int i = 0; i < dsSize; i++) {
            DataSet ds = this.dataSets[i];
            if (ds != null) {
               if (!this.unProcessedList.contains(ds)) {
                  if (!ds.isClosed() && !ds.next()) {
                     ds.close();
                  }
               } else {
                  this.unProcessedList.remove(ds);
               }
            }
         }
      } catch (SQLException var4) {
         throw new DataSourceException(var4.getMessage());
      }
   }

   private int compareDataSets(DataSet ds1, DataSet ds2) throws SQLException {
      if (ds1.isClosed()) {
         return 1;
      } else {
         int sortLength = this.sortIndexes.length;

         for (int i = 0; i < sortLength; i++) {
            int currIdx = this.sortIndexes[i];
            currIdx = currIdx == 0 ? 1 : currIdx;
            Object value1 = ds1.getValue(currIdx);
            Object value2 = ds2.getValue(currIdx);
            int compared = 0;
            if (value1 != null && value2 != null) {
               compared = ((Comparable)value1).compareTo((Comparable)value2);
            } else if (value1 == null) {
               compared = -1;
            } else {
               compared = 1;
            }

            if (compared != 0) {
               if (compared < 0) {
                  if (this.sortOrders[i]) {
                     return compared;
                  }

                  return -compared;
               }

               if (compared > 0) {
                  if (this.sortOrders[i]) {
                     return compared;
                  }

                  return -compared;
               }
            }
         }

         return 0;
      }
   }

   private void fillSortIndexes(List selectCols, List sortCols) {
      boolean orderSet = false;
      this.sortIndexes = new int[sortCols.size()];
      this.sortOrders = new boolean[sortCols.size()];
      int selSize = selectCols.size();
      int currIndex = 0;

      for (int i = 0; i < selSize; i++) {
         Column col = (Column)selectCols.get(i);
         SortColumn sortCol = this.getRelatedSortCol(col, sortCols);
         if (sortCol != null) {
            orderSet = true;
            this.sortIndexes[currIndex] = i + 1;
            this.sortOrders[currIndex] = sortCol.isAscending();
            currIndex++;
         }
      }

      if (!orderSet && this.sortOrders.length > 0) {
         this.sortOrders[0] = true;
      }
   }

   private SortColumn getRelatedSortCol(Column col, List sortCols) {
      SortColumn retSortCol = null;
      int sortSize = sortCols.size();

      for (int i = 0; i < sortSize; i++) {
         SortColumn sortCol = (SortColumn)sortCols.get(i);
         Column retCol = sortCol.getColumn();
         if (col.equals(retCol)) {
            retSortCol = sortCol;
            break;
         }
      }

      return retSortCol;
   }
}
