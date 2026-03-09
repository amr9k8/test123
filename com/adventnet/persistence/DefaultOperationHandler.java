package com.adventnet.persistence;

import com.adventnet.persistence.internal.OperationHandlerConfiguration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DefaultOperationHandler implements OperationHandler {
   private static String CLASS_NAME = DefaultOperationHandler.class.getName();
   private static final Logger LOGGER = Logger.getLogger(CLASS_NAME);
   private int maxRowsPerTable = 50;
   private int maxRowsPerOperation = 1000;
   private Map tableCounter = new HashMap();
   private WritableDataObject dObj;
   private List tableNames = new ArrayList();
   private List origTableNames = new ArrayList();
   private List bulkTables = new ArrayList();
   private int totalCount = 0;
   private boolean isSuspended = false;
   private WritableDataObject filterDO;

   public DefaultOperationHandler() {
   }

   public DefaultOperationHandler(Properties props) {
      String perTab = props.getProperty("max-rows-per-table");
      if (perTab != null) {
         try {
            this.maxRowsPerTable = Integer.parseInt(perTab);
         } catch (NumberFormatException var6) {
            LOGGER.log(Level.WARNING, "Invalid number given for max-rows-per-table. Defaulting to 50", (Throwable)var6);
            this.maxRowsPerTable = 50;
         }
      }

      String perOp = props.getProperty("max-rows-per-operation");
      if (perOp != null) {
         try {
            this.maxRowsPerOperation = Integer.parseInt(perOp);
         } catch (NumberFormatException var5) {
            LOGGER.log(Level.WARNING, "Invalid number given for max-rows-per-operation. Defaulting to 1000", (Throwable)var5);
            this.maxRowsPerOperation = 1000;
         }
      }
   }

   @Override
   public void suspend() {
      LOGGER.log(Level.FINEST, "Operation suspended");
      this.isSuspended = true;
   }

   @Override
   public void resume() {
      LOGGER.log(Level.FINEST, "Operation resumed");
      this.isSuspended = false;
   }

   @Override
   public void addRow(int operation, Row row) throws DataAccessException {
      this.addRow(operation, row, -1);
   }

   @Override
   public void addRow(int operation, Row row, int constraints) throws DataAccessException {
      if (this.isSuspended) {
         LOGGER.log(Level.FINEST, "Operation is suspended hence not adding this row :: [{0}]", row);
      } else if (operation == 3) {
         if (constraints == 1) {
            this.filterRow(operation, row);
         } else {
            this.filterRow(2, row);
         }

         this.dObj = this.filterDO;
      } else {
         this.updateTableLists(row);
         if (this.dObj == null) {
            this.dObj = new WritableDataObject();
         }

         Row rr = (Row)row.clone();
         if (operation == 1) {
            this.dObj.addRow(rr);
         } else if (operation == 2) {
            this.dObj.add(rr);
            this.dObj.updateRow(rr);
         }
      }
   }

   private void updateTableLists(Row row) {
      String tName = row.getTableName();
      String origTableName = row.getOriginalTableName();
      if (!this.tableNames.contains(tName)) {
         this.tableNames.add(tName);
      }

      if (!this.origTableNames.contains(origTableName)) {
         this.origTableNames.add(origTableName);
      }
   }

   private void filterRow(int operation, Row row) throws DataAccessException {
      if (OperationHandlerConfiguration.isTableSpecificCountConfigured()) {
         this.checkAndFilterRow(operation, row);
      } else {
         String tabName = row.getTableName();
         this.updateTableLists(row);
         this.totalCount++;
         if (this.totalCount > this.maxRowsPerOperation) {
            if (this.totalCount == this.maxRowsPerOperation + 1) {
               LOGGER.log(
                  Level.FINEST,
                  "Number of rows affected, {0}, in the operation exceeded the limit {1}. Hence cleaning up the data.",
                  new Object[]{new Integer(this.totalCount), new Integer(this.maxRowsPerOperation)}
               );
               this.filterDO = null;
            } else {
               LOGGER.log(
                  Level.FINEST,
                  "Number of rows affected, {0}, in the operation exceeded the limit {1}. Hence ignoring the row {2}",
                  new Object[]{new Integer(this.totalCount), new Integer(this.maxRowsPerOperation), row}
               );
            }
         } else if (this.bulkTables.contains(tabName)) {
            LOGGER.log(Level.FINEST, "Operation is bulk w.r.t. table {0}. Hence ignoring the row {1}", new Object[]{tabName, row});
         } else {
            this.incrementCount(tabName);
            DefaultOperationHandler.Counter tabCount = (DefaultOperationHandler.Counter)this.tableCounter.get(tabName);
            if (tabCount.getValue() > this.maxRowsPerTable) {
               LOGGER.log(
                  Level.FINEST,
                  "Number of rows affected in the table {0} exceeded the limit {1}. Hence ignoring the row {2}",
                  new Object[]{tabName, new Integer(this.maxRowsPerTable), row}
               );
               this.bulkTables.add(tabName);
               this.filterDO.deleteRow(row);
               this.filterDO.deleteActionInfo(tabName);
            } else {
               if (this.filterDO == null) {
                  this.filterDO = new WritableDataObject();
               }

               row = (Row)row.clone();
               if (operation == 1) {
                  this.filterDO.addRow(row);
               } else if (operation == 2) {
                  this.filterDO.add(row);
                  this.filterDO.updateRow(row);
               } else if (operation == 3) {
                  this.filterDO.add(row);
                  this.filterDO.deleteRow(row);
               }
            }
         }
      }
   }

   public String getOperationString(int operation) {
      String operationString = "";
      switch (operation) {
         case 1:
            operationString = "insert";
            break;
         case 2:
            operationString = "update";
            break;
         case 3:
            operationString = "delete";
      }

      return operationString;
   }

   private void checkAndFilterRow(int operation, Row row) throws DataAccessException {
      String operationString = this.getOperationString(operation);
      String tabName = row.getTableName();
      this.updateTableLists(row);
      if ((!OperationHandlerConfiguration.isTablesIncludedExplicitly() || OperationHandlerConfiguration.isTableIncluded(operationString, tabName))
         && !OperationHandlerConfiguration.isTableSkipped(operationString, tabName)) {
         Long configuredCount = OperationHandlerConfiguration.getRowCount(operationString, tabName);
         this.incrementCount(tabName);
         DefaultOperationHandler.Counter tabCount = (DefaultOperationHandler.Counter)this.tableCounter.get(tabName);
         if (configuredCount == -1L || tabCount.getValue() <= configuredCount) {
            if (this.filterDO == null) {
               this.filterDO = new WritableDataObject();
            }

            row = (Row)row.clone();
            if (operation == 1) {
               this.filterDO.addRow(row);
            } else if (operation == 2) {
               this.filterDO.add(row);
               this.filterDO.updateRow(row);
            } else if (operation == 3) {
               this.filterDO.add(row);
               this.filterDO.deleteRow(row);
            }
         }
      }
   }

   @Override
   public void filterDataObject(DataObject allDO) throws DataAccessException {
      if (allDO != null) {
         this.filterDO = new WritableDataObject();
         this.totalCount = 0;
         this.tableCounter = new HashMap();
         List operations = allDO.getOperations();
         if (!operations.isEmpty()) {
            this.tableNames = new ArrayList();
            this.origTableNames = new ArrayList();
            int size = operations.size();

            for (int i = 0; i < size; i++) {
               ActionInfo info = (ActionInfo)operations.get(i);
               Row row = info.getValue();
               int operation = info.getOperation();
               this.filterRow(operation, row);
            }

            this.dObj = this.filterDO;
         } else {
            LOGGER.log(Level.FINER, "ATTN : OPERATIONS in Notification DO is empty");
         }
      }
   }

   @Override
   public void setDataObject(WritableDataObject dObj) {
      this.dObj = dObj;
   }

   @Override
   public DataObject getDataObject() throws DataAccessException {
      if (this.dObj != null && (!this.dObj.getTableNames().isEmpty() || !this.dObj.getOperations().isEmpty())) {
         this.dObj.clearIndices();
         return this.dObj;
      } else {
         return null;
      }
   }

   @Override
   public List getTableNames() {
      return this.tableNames;
   }

   @Override
   public List getOrigTableNames() {
      return this.origTableNames;
   }

   @Override
   public List getBulkTableNames() {
      return this.bulkTables;
   }

   @Override
   public void setTableNames(List tableNames) {
      this.tableNames = tableNames;
   }

   @Override
   public void setBulkTableNames(List bulkTableNames) {
      this.bulkTables = bulkTableNames;
   }

   @Override
   public boolean isBulk() {
      return this.totalCount > this.maxRowsPerOperation || this.bulkTables.size() > 0;
   }

   private void incrementCount(String tableName) {
      DefaultOperationHandler.Counter tabCount = (DefaultOperationHandler.Counter)this.tableCounter.get(tableName);
      if (tabCount == null) {
         tabCount = new DefaultOperationHandler.Counter();
         tabCount.increment();
         this.tableCounter.put(tableName, tabCount);
      } else {
         tabCount.increment();
      }
   }

   class Counter {
      private int count;

      int getValue() {
         return this.count;
      }

      void increment() {
         this.count++;
      }
   }
}
