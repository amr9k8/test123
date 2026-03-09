package com.adventnet.persistence;

import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.persistence.internal.AppResources;
import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RowIterator implements Iterator {
   private static final String CLASS_NAME = RowIterator.class.getName();
   private static final Logger OUT = Logger.getLogger(CLASS_NAME);
   private int currentIndex = -1;
   private boolean hasNext = false;
   private boolean previousIdxValid = false;
   private int previousIndex = -1;
   private List valueList = null;
   private DataObject dataObject = null;
   private String tableName = null;
   private Row condition = null;
   private Join join;
   private boolean hasNextVal = false;
   private transient int expectedModCount;
   private transient boolean isMapFilledWithCondition = false;
   private Map criteriaMap = null;
   private List rowColList = null;
   private List conColList = null;
   private int[] baseColumnIndices = null;
   private int[] refColumnIndices = null;

   RowIterator(List valueList, String tableName, Row condition, Join join, DataObject dataObject) {
      if (valueList == null) {
         throw new NullPointerException("Can not iterate through a null list");
      } else {
         this.expectedModCount = ((WritableDataObject)dataObject).modCount;
         this.valueList = valueList;
         this.tableName = tableName;
         this.condition = condition;
         this.join = join;
         this.dataObject = dataObject;
         this.initJoin();
         this.findNext();
      }
   }

   private void checkForConcurrentMod() {
      if (AppResources.DO_ITERATOR_EXCEPTION_TYPE.equalsIgnoreCase("concurrent") && this.expectedModCount != ((WritableDataObject)this.dataObject).modCount) {
         throw new ConcurrentModificationException("Modifying data object during iteration is illegal/not supported.");
      }
   }

   @Override
   public boolean hasNext() {
      return this.hasNextVal;
   }

   @Override
   public Object next() {
      this.checkForConcurrentMod();
      if (!this.hasNextVal) {
         throw new NoSuchElementException("Already at the end");
      } else {
         Object nextVal = this.valueList.get(this.currentIndex);
         this.previousIndex = this.currentIndex;
         this.findNext();
         this.previousIdxValid = true;
         return nextVal;
      }
   }

   @Override
   public void remove() {
      this.checkForConcurrentMod();

      try {
         if (this.previousIdxValid) {
            Row removedRow = (Row)this.valueList.get(this.previousIndex);
            int deletedIndex = ((WritableDataObject)this.dataObject).deleteAndReturnIndex(removedRow, true);
            this.expectedModCount = ((WritableDataObject)this.dataObject).modCount;
            this.currentIndex = deletedIndex - 1;
            this.findNext();
            this.previousIdxValid = false;
         } else {
            throw new DataAccessException("Iterator.next() should be called before calling remove.");
         }
      } catch (DataAccessException var3) {
         String message = "Exception occured while trying to remove Row from iterator";
         throw new RuntimeException(message, var3);
      }
   }

   public void removeIgnoreFK() {
      this.checkForConcurrentMod();

      try {
         if (this.previousIdxValid) {
            Row removedRow = (Row)this.valueList.get(this.previousIndex);
            int deletedIndex = ((WritableDataObject)this.dataObject).deleteAndReturnIndex(removedRow, true, false);
            this.expectedModCount = ((WritableDataObject)this.dataObject).modCount;
            this.currentIndex = deletedIndex - 1;
            this.findNext();
            this.previousIdxValid = false;
         } else {
            throw new DataAccessException("Iterator.next() should be called before calling remove.");
         }
      } catch (DataAccessException var3) {
         String message = "Exception occured while trying to remove Row from iterator";
         throw new RuntimeException(message, var3);
      }
   }

   private void findNext() {
      if (this.tableName == null) {
         this.currentIndex++;
         this.hasNextVal = this.currentIndex < this.valueList.size();
      } else {
         this.hasNextVal = false;

         while (!this.hasNextVal && ++this.currentIndex < this.valueList.size()) {
            Row row = (Row)this.valueList.get(this.currentIndex);
            String tableName = row.getTableName();
            if (tableName.equals(this.tableName)) {
               if (this.condition == null) {
                  this.hasNextVal = true;
               } else {
                  try {
                     if (this.join == null) {
                        this.hasNextVal = PersistenceUtil.match(row, this.condition);
                     } else if (this.join.getCriteria() != null) {
                        this.fillMapWithValues(row, false);
                        if (!this.isMapFilledWithCondition) {
                           this.fillMapWithValues(this.condition, true);
                           this.isMapFilledWithCondition = true;
                        }

                        this.hasNextVal = this.join.getCriteria().matches(this.getMap());
                     } else {
                        this.hasNextVal = this.baseColumnIndices != null
                           && PersistenceUtil.matchRows(row, this.baseColumnIndices, this.condition, this.refColumnIndices);
                     }
                  } catch (DataAccessException var4) {
                     OUT.log(Level.WARNING, "Exception occured during iterating through rows in RowIterator. Setting hasNext=false.", (Throwable)var4);
                     this.hasNextVal = false;
                     return;
                  }
               }
            }
         }
      }
   }

   private void processJoin() throws DataAccessException {
      if (this.join != null && this.join.getCriteria() == null) {
         if (this.join.getBaseTableColumnIndices() == null) {
            PersistenceUtil.populateColumnIndicesInformation(this.join);
         }

         Row firstRowInValueList = (Row)this.valueList.get(0);
         if (firstRowInValueList.getTableName().equals(this.join.getBaseTableAlias())) {
            this.baseColumnIndices = this.join.getBaseTableColumnIndices();
            this.refColumnIndices = this.join.getReferencedTableColumnIndices();
         } else if (this.condition.getTableName().equals(this.join.getBaseTableAlias())) {
            this.refColumnIndices = this.join.getBaseTableColumnIndices();
            this.baseColumnIndices = this.join.getReferencedTableColumnIndices();
         }
      }
   }

   private Map getMap() throws DataAccessException {
      if (this.criteriaMap == null) {
         this.criteriaMap = new HashMap();
         this.rowColList = new ArrayList();
         this.conColList = new ArrayList();
         this.fillMapWithColumns(this.criteriaMap, this.rowColList, this.join, (Row)this.valueList.get(0));
         this.fillMapWithColumns(this.criteriaMap, this.conColList, this.join, this.condition);
         this.join.setCriteria(QueryUtil.syncForDataType(this.join.getCriteria(), this.dataObject));
      }

      return this.criteriaMap;
   }

   private void fillMapWithColumns(Map hMap, List colList, Join join, Row row) throws DataAccessException {
      String tabAlias = null;
      if (join.getBaseTableAlias().equals(row.getTableName())) {
         tabAlias = join.getBaseTableAlias();
      } else {
         if (!join.getReferencedTableAlias().equals(row.getTableName())) {
            throw new DataAccessException("The given row :: " + row + " has no relationship with the specified join :: " + join);
         }

         tabAlias = join.getReferencedTableAlias();
      }

      List colNames = row.getColumns();
      Column col = null;

      for (int i = 0; i < colNames.size(); i++) {
         String columnName = (String)colNames.get(i);
         col = new Column(tabAlias, i + 1);
         col.setColumnName(columnName);
         colList.add(col);
         hMap.put(col, null);
      }
   }

   private void fillMapWithValues(Row row, boolean isCondition) throws DataAccessException {
      List rowValues = row.getValues();

      for (int i = 0; i < rowValues.size(); i++) {
         this.getMap().put(isCondition ? this.conColList.get(i) : this.rowColList.get(i), rowValues.get(i));
      }
   }

   private void initJoin() {
      if (this.join == null && this.condition != null) {
         String conditionTable = this.condition.getTableName();
         if (!this.tableName.equals(conditionTable)) {
            try {
               ForeignKeyDefinition fkDef = PersistenceUtil.getSuitableFK(this.tableName, conditionTable);
               this.join = QueryConstructor.getJoin(fkDef);
            } catch (DataAccessException var5) {
               String mess = "Exception occured when trying to find connecting foreign key between tables " + this.tableName + " and " + conditionTable;
               OUT.log(Level.FINER, mess, (Throwable)var5);
               throw new RuntimeException(mess, var5);
            }

            OUT.log(Level.FINEST, "Join information for the RowIterator is {0}", this.join);
         }
      }

      try {
         this.processJoin();
      } catch (DataAccessException var4) {
         throw new RuntimeException("Exception occurred while processing joins.");
      }
   }

   boolean containsRow(Row row) {
      return this.valueList != null && !this.valueList.isEmpty() ? this.valueList.contains(row) : false;
   }
}
