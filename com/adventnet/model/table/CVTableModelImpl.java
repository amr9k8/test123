package com.adventnet.model.table;

import com.adventnet.beans.rangenavigator.events.NavigationEvent;
import com.adventnet.beans.rangenavigator.events.NavigationListener;
import com.adventnet.customview.CustomViewException;
import com.adventnet.customview.CustomViewManager;
import com.adventnet.customview.CustomViewManagerUser;
import com.adventnet.customview.CustomViewRequest;
import com.adventnet.customview.ViewData;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.model.table.internal.CVTableModelRow;
import com.adventnet.model.table.update.internal.TableModelNotification;
import com.adventnet.model.table.update.internal.TableRowAction;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import java.lang.reflect.UndeclaredThrowableException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import javax.swing.event.TableModelEvent;
import javax.swing.event.TableModelListener;

public class CVTableModelImpl implements CVTableModel, CustomViewManagerUser {
   private static final String CLASS_NAME = CVTableModelImpl.class.getName();
   private static Logger OUT = Logger.getLogger(CLASS_NAME);
   private static int instanceIdCounter = 0;
   private int instanceId;
   private int currentBaseDataStateId;
   private Integer instanceIdObj;
   private static byte[] lockObj = new byte[0];
   protected transient CustomViewManager cvMgr;
   protected CustomViewRequest cvRequest;
   protected TableModelData tableModelData;
   protected SelectQuery selectQuery;
   protected List tableAliases = new ArrayList();
   protected Properties tableAliasesToTableNames = new Properties();
   protected int tableSize;
   protected Column[] columns;
   protected SortColumn[] sortColumns;
   protected transient com.adventnet.beans.xtable.SortColumn[] xSortColumns;
   protected SortColumn[] viewSortColumns;
   protected transient com.adventnet.beans.xtable.SortColumn[] xViewSortColumns;
   protected boolean viewSortEnabled;
   protected Vector viewSortedData;
   protected RowComparator comparator;
   protected Class[] colClasses = null;
   protected int[] colTypes = null;
   protected String[] col_Types = null;
   protected String[] colNames = null;
   protected Hashtable dataObjects = new Hashtable();
   protected Vector tableData;
   protected Vector keys;
   protected TableModelListener tableModelListener;
   protected long totalCount;
   protected long fetchSize;
   protected long startIndex;
   protected long endIndex;
   protected int columnCount;
   protected int[] keyColumnIndices;
   protected DataObject cvConfigDO;
   protected String cvName;
   protected ArrayList listeners = new ArrayList();
   protected ArrayList nListeners = new ArrayList();
   NavigationEvent ne = new NavigationEvent(this);
   private Map sortOrders;
   private static boolean useSwingThread = true;
   private transient CVTableModelImpl.SendFromQueue sfq = new CVTableModelImpl.SendFromQueue();
   private ArrayList queue = new ArrayList(100);
   private boolean carryOverCount = false;

   public CVTableModelImpl(TableModelData tableModelData, DataObject cvConfigDO, SelectQuery selectQuery) throws CustomViewException {
      synchronized (lockObj) {
         this.instanceId = instanceIdCounter++;
         this.instanceIdObj = new Integer(this.instanceId);
         OUT.log(Level.FINER, " Inside CVTableModelImpl[{0}]", this.instanceIdObj);
      }

      this.currentBaseDataStateId = this.instanceId;
      this.tableModelData = tableModelData;
      this.cvConfigDO = cvConfigDO;

      try {
         if (cvConfigDO.containsTable("CustomViewConfiguration")) {
            Row cvConfigRow = cvConfigDO.getFirstRow("CustomViewConfiguration");
            this.cvName = (String)cvConfigRow.get(2);
         } else {
            Row cvConfigRow = new Row("CustomViewConfiguration");
            this.cvName = "CVTableModelImpl_Temp_View";
            cvConfigRow.set(2, this.cvName);
            cvConfigDO.addRow(cvConfigRow);
         }

         this.selectQuery = selectQuery;
         this.initTableAliases();
         this.resetData();
      } catch (DataAccessException var6) {
         throw new CustomViewException(var6);
      } catch (Exception var7) {
         var7.printStackTrace();
         throw new CustomViewException(var7);
      }
   }

   public int getCurrentBaseDataStateId() {
      return this.currentBaseDataStateId;
   }

   private void initTableAliases() {
      List tables = this.selectQuery.getTableList();
      this.tableSize = tables.size();

      for (int i = 0; i < this.tableSize; i++) {
         Table selectTable = (Table)tables.get(i);
         String tableName = selectTable.getTableName();
         String aliasName = selectTable.getTableAlias();
         this.tableAliases.add(aliasName);
         this.tableAliasesToTableNames.setProperty(aliasName, tableName);
      }
   }

   @Override
   public void setCustomViewManager(CustomViewManager cvMgr) {
      this.cvMgr = cvMgr;
      this.sfq = new CVTableModelImpl.SendFromQueue();
      this.ne = new NavigationEvent(this);
   }

   @Override
   public void setCustomViewRequest(CustomViewRequest cvRequest) {
      this.cvRequest = cvRequest;
   }

   public synchronized void addTableModelListener(TableModelListener tml) {
      OUT.log(Level.FINER, " CVTableModelImpl : adding TableModelListener : {0}", tml);
      if (!this.listeners.contains(tml)) {
         this.listeners.add(tml);
      }

      OUT.log(Level.FINER, " CVTableModelImpl : listeners : {0}", this.listeners);
   }

   public synchronized void removeTableModelListener(TableModelListener tml) {
      OUT.log(Level.FINER, " CVTableModelImpl : removing TableModelListener : {0}", tml);
      this.listeners.remove(tml);
      OUT.log(Level.FINER, " CVTableModelImpl : listeners : {0}", this.listeners);
   }

   protected void fireHeaderRowEvent() {
      this.updateTableModelData();
      this.fireTableChanged(new TableModelEvent(this, -1));
   }

   protected void updateTableModelData() {
      this.tableModelData.setTableData(this.tableData);
      this.tableModelData.setTotal(this.totalCount);
      this.tableModelData.setStartIndex(this.startIndex);
      this.tableModelData.setEndIndex(this.endIndex);
   }

   protected void fireTableChanged(TableModelEvent tableModelEvent) {
      this.updateTableModelData();
      int size = this.listeners.size();

      for (int i = 0; i < size; i++) {
         ((TableModelListener)this.listeners.get(i)).tableChanged(tableModelEvent);
      }

      this.fireNavigationEvent();
   }

   protected void fireNavigationEvent() {
      int nSize = this.nListeners.size();

      for (int i = 0; i < nSize; i++) {
         ((NavigationListener)this.nListeners.get(i)).navigationChanged(this.ne);
      }
   }

   protected void resetData() {
      List columnsList = this.selectQuery.getSelectColumns();
      this.columns = columnsList.toArray(new Column[columnsList.size()]);
      List sortColumnsList = this.selectQuery.getSortColumns();
      int size;
      if (sortColumnsList != null && (size = sortColumnsList.size()) > 0) {
         OUT.log(Level.FINER, " sortColumnsList : {0}", sortColumnsList);
         OUT.log(Level.FINER, " size : {0}", new Integer(size));
         this.sortColumns = sortColumnsList.toArray(new SortColumn[size]);
         this.xSortColumns = this.getXSortColumns(this.sortColumns);
      }

      if (this.selectQuery.getRange() != null) {
         this.fetchSize = this.selectQuery.getRange().getNumberOfObjects();
      }

      this.tableData = this.tableModelData.getTableData();
      this.keys = this.tableModelData.getKeys();
      this.totalCount = this.tableModelData.getTotal();
      this.startIndex = this.tableModelData.getStartIndex();
      this.endIndex = this.tableModelData.getEndIndex();
      this.colClasses = this.tableModelData.getColumnClasses();
      this.colTypes = this.tableModelData.getColumnSQLTypes();
      this.col_Types = this.tableModelData.getColSQLTypes();
      this.columnCount = this.columns.length;
      this.colNames = getColumnNames(this.columns);
      this.keyColumnIndices = this.tableModelData.getKeyColumnIndices();

      try {
         if (this.cvConfigDO.containsTable("TableViewSortColumn")) {
            this.viewSortColumns = getViewSortColumnsFromDO(this.cvName, this.cvConfigDO);
            this.setSortOrderToSortColumns(this.sortColumns);
            this.xViewSortColumns = this.getXSortColumns(this.viewSortColumns);
         }
      } catch (DataAccessException var5) {
         var5.printStackTrace();
      }

      this.sortInternal();
      this.fireHeaderRowEvent();
   }

   private void setSortOrderToSortColumns(SortColumn[] sortColumnsToUpdate) {
      if (sortColumnsToUpdate != null && this.sortOrders != null) {
         int len = sortColumnsToUpdate.length;

         for (int i = 0; i < len; i++) {
            Column col = sortColumnsToUpdate[i].getColumn();
            Vector sortOrder = (Vector)this.sortOrders.get(col);
            if (sortOrder != null) {
               sortColumnsToUpdate[i].setSortOrder(sortOrder);
            }
         }
      }
   }

   private com.adventnet.beans.xtable.SortColumn[] getXSortColumns(SortColumn[] dsSortColumns) {
      if (dsSortColumns == null) {
         return null;
      } else {
         int len = dsSortColumns.length;
         com.adventnet.beans.xtable.SortColumn[] xTableSortColumns = new com.adventnet.beans.xtable.SortColumn[len];

         for (int i = 0; i < len; i++) {
            xTableSortColumns[i] = new com.adventnet.beans.xtable.SortColumn(this.findIndex(dsSortColumns[i].getColumn()), dsSortColumns[i].isAscending());
         }

         return xTableSortColumns;
      }
   }

   protected void updateSelectQuery() {
      if (this.columns != null) {
         for (Column sc : this.selectQuery.getSelectColumns()) {
            this.selectQuery.removeSelectColumn(sc);
         }

         this.selectQuery.addSelectColumns(Arrays.asList(this.columns));
      }

      if (this.sortColumns != null) {
         for (SortColumn sc : this.selectQuery.getSortColumns()) {
            this.selectQuery.removeSortColumn(sc);
         }

         this.selectQuery.addSortColumns(Arrays.asList(this.sortColumns));
      }

      OUT.finer(" ####cvtmi setting Range.... ");
      OUT.log(Level.FINER, " startIndex : {0}", new Long(this.startIndex));
      OUT.log(Level.FINER, " endIndex   : {0}", new Long(this.endIndex));
      OUT.log(Level.FINER, " fetchSize   : {0}", new Long(this.fetchSize));
      this.selectQuery.setRange(new Range((int)this.startIndex, (int)this.fetchSize));
      this.cvRequest.setSelectQuery(this.selectQuery);
      if (this.viewSortColumns != null) {
         try {
            addViewSortColumnsToDO(this.cvName, this.viewSortColumns, this.cvConfigDO);
         } catch (DataAccessException var3) {
            OUT.log(Level.FINE, "Exception during addViewSortColumnsToDO", (Throwable)var3);
         }
      }

      OUT.log(Level.FINER, " ####cvtmi cvConfigDO : {0}", this.cvConfigDO);
      this.cvRequest.setCustomViewConfiguration(this.cvConfigDO);
      OUT.log(Level.FINER, " ####cvtmi cvRequest : {0}", this.cvRequest);
   }

   private static void addViewSortColumnsToDO(String cvName, SortColumn[] tableViewSortColumns, DataObject cvConfigDataObject) throws DataAccessException {
      Row cvRow = cvConfigDataObject.getRow("CustomViewConfiguration");
      Iterator rowIterator = cvConfigDataObject.getRows("TableViewSortColumn");
      List tableColRows = new ArrayList();

      while (rowIterator.hasNext()) {
         tableColRows.add(rowIterator.next());
      }

      for (int i = tableColRows.size() - 1; i > -1; i--) {
         cvConfigDataObject.deleteRow((Row)tableColRows.get(i));
      }

      for (int i = tableViewSortColumns.length - 1; i > -1; i--) {
         Row tableViewSortColumnRow = new Row("TableViewSortColumn");
         tableViewSortColumnRow.set(1, cvRow.get(1));
         tableViewSortColumnRow.set("TABLEALIAS", tableViewSortColumns[i].getTableAlias());
         tableViewSortColumnRow.set("COLUMNNAME", tableViewSortColumns[i].getColumnName());
         tableViewSortColumnRow.set("ASCENDING_ORDER", tableViewSortColumns[i].isAscending());
         tableViewSortColumnRow.set("SORTINDEX", new Integer(i));
         cvConfigDataObject.addRow(tableViewSortColumnRow);
      }
   }

   private static SortColumn[] getViewSortColumnsFromDO(String cvName, DataObject cvConfigDataObject) throws DataAccessException {
      if (!cvConfigDataObject.containsTable("TableViewSortColumn")) {
         return null;
      } else {
         Row cvConfigRow = new Row("CustomViewConfiguration");
         cvConfigRow.set(2, cvName);
         Iterator rowIterator = cvConfigDataObject.getRows("TableViewSortColumn", cvConfigRow);
         List listForSorting = new ArrayList();

         while (rowIterator.hasNext()) {
            listForSorting.add(rowIterator.next());
         }

         OUT.log(Level.FINER, " listForSorting : {0}", listForSorting);
         if (listForSorting.isEmpty()) {
            return null;
         } else {
            Comparator viewSortColumnComparator = new Comparator() {
               @Override
               public int compare(Object o1, Object o2) {
                  Row r1 = (Row)o1;
                  Row r2 = (Row)o2;
                  int i1 = (Integer)r1.get(5);
                  int i2 = (Integer)r2.get(5);
                  return i1 - i2;
               }

               @Override
               public boolean equals(Object obj) {
                  return false;
               }
            };
            Collections.sort(listForSorting, viewSortColumnComparator);
            OUT.log(Level.FINER, " listForSorting : {0}", listForSorting);
            int len = listForSorting.size();
            SortColumn[] tableViewSortColumns = new SortColumn[len];

            for (int i = 0; i < len; i++) {
               Row viewSortColumnRow = (Row)listForSorting.get(i);
               tableViewSortColumns[i] = new SortColumn(
                  (String)viewSortColumnRow.get(2), (String)viewSortColumnRow.get(3), (Boolean)viewSortColumnRow.get("ASCENDING_ORDER")
               );
            }

            return tableViewSortColumns;
         }
      }
   }

   public Class getColumnClass(int index) {
      return this.colClasses[index];
   }

   @Override
   public int getColumnSQLClass(int index) {
      return this.colTypes[index];
   }

   @Override
   public String getColSQLClass(int index) {
      return this.col_Types[index];
   }

   public int getColumnCount() {
      return this.columnCount;
   }

   public String getColumnName(int index) {
      return this.colNames[index];
   }

   public static String[] getColumnNames(Column[] columns) {
      int len = columns.length;
      String[] colNames = new String[len];

      for (int i = 0; i < len; i++) {
         String aliasName = columns[i].getColumnAlias();
         if (aliasName != null) {
            colNames[i] = aliasName;
         } else {
            colNames[i] = columns[i].getColumnName();
         }
      }

      return colNames;
   }

   public int getRowCount() {
      return this.tableData.size();
   }

   public Object getValueAt(int rowIndex, int columnIndex) {
      try {
         CVTableModelRow tableModelRow = this.getCVTableModelRow(rowIndex);
         if (columnIndex == -999) {
            return tableModelRow.getTableList();
         } else {
            List row = tableModelRow.getRowContents();
            return row.get(columnIndex);
         }
      } catch (ArrayIndexOutOfBoundsException var5) {
         OUT.log(Level.FINE, "CVTableModelImpl : ArrayIndexOutOfBoundsException during getValueAt", (Throwable)var5);
         return null;
      }
   }

   public boolean isCellEditable(int rowIndex, int columnIndex) {
      return false;
   }

   public synchronized void setValueAt(Object p0, int p1, int p2) {
   }

   public long getTotalRecordsCount() {
      return this.totalCount;
   }

   public synchronized void refresh() {
      try {
         this.updateSelectQuery();
         if (this.carryOverCount) {
            this.cvRequest.set("TOTAL", new Long(this.totalCount));
         }

         ViewData data = this.cvMgr.getData(this.cvRequest);
         CVTableModelImpl model = (CVTableModelImpl)data.getModel();
         this.currentBaseDataStateId = model.getCurrentBaseDataStateId();
         this.tableModelData = model.getModelData();
         this.sortOrders = model.getSortOrders();
         OUT.log(Level.FINER, "CVTableModelImpl : sortOrders : {0}", this.sortOrders);
         this.resetData();
      } catch (UndeclaredThrowableException var3) {
         var3.printStackTrace();
      } catch (CustomViewException var4) {
         var4.printStackTrace();
      }
   }

   public long getStartIndex() {
      return this.startIndex;
   }

   public long getEndIndex() {
      return this.endIndex;
   }

   public synchronized void showRange(long startIndex, long endIndex) {
      if (startIndex == 0L && endIndex == 0L) {
         OUT.finest("CVTableModelImpl : invalid range startIndex : 0 ; endIndex : 0");
      } else if (startIndex == this.startIndex && endIndex == this.endIndex) {
         OUT.finest("CVTableModelImpl : showRange invoked with the same range values as in model - ignoring.");
      } else {
         OUT.finer(" ##################################################ssssssssssssssssss");
         OUT.finer(" Entering CVTableModelImpl.showRange...");
         OUT.log(Level.FINER, " startIndex : {0}", new Long(startIndex));
         OUT.log(Level.FINER, " endIndex   : {0}", new Long(endIndex));
         OUT.log(Level.FINER, " fetchSize   : {0}", new Long(this.fetchSize));
         if (startIndex > this.totalCount) {
            OUT.log(Level.INFO, " Invalid Range : startIndex {0} is greater than totalCount {1}", new Object[]{new Long(startIndex), new Long(this.totalCount)});
            this.fireNavigationEvent();
         } else if (startIndex <= 0L || endIndex <= 0L) {
            OUT.log(Level.INFO, " Invalid Range : negative or 0 values : startIndex {0}, endIndex {1}", new Object[]{new Long(startIndex), new Long(endIndex)});
            this.fireNavigationEvent();
         } else if (endIndex < startIndex) {
            OUT.log(Level.INFO, " Invalid Range : endIndex : {0} is less than startIndex {1}", new Object[]{new Long(endIndex), new Long(startIndex)});
            this.fireNavigationEvent();
         } else {
            if (endIndex == this.totalCount) {
               long newFetchSize = endIndex - startIndex + 1L;
               if (newFetchSize > this.fetchSize) {
                  this.fetchSize = newFetchSize;
               }
            } else {
               this.fetchSize = endIndex - startIndex + 1L;
            }

            this.startIndex = startIndex;
            this.endIndex = endIndex;
            OUT.log(Level.FINER, " startIndex : {0}", new Long(startIndex));
            OUT.log(Level.FINER, " endIndex   : {0}", new Long(endIndex));
            OUT.log(Level.FINER, " fetchSize   : {0}", new Long(this.fetchSize));
            OUT.finer(" Invoking CVTableModelImpl.refresh...");
            this.refresh();
            OUT.finer(" After invoking CVTableModelImpl.refresh...");
            OUT.finer(" Exiting CVTableModelImpl.showRange...");
            OUT.finer(" ##################################################");
         }
      }
   }

   @Override
   public Column[] getColumns() {
      OUT.log(Level.FINER, "getColumns called for model : {0}", this);
      return this.columns;
   }

   @Override
   public synchronized void setColumns(Column[] columns) {
      OUT.log(Level.FINER, "setColumns called for model : {0}", this);
      this.columns = columns;
      this.refresh();
   }

   @Override
   public Object getRow(long rowIndex) {
      OUT.log(Level.FINER, "getRow called for model : {0}", this);
      HashMap allValuesForRow = new HashMap();
      CVTableModelRow tableModelRow = this.getCVTableModelRow((int)rowIndex);
      List row = tableModelRow.getRowContents();

      for (int i = 0; i < this.columnCount; i++) {
         allValuesForRow.put(this.columns[i], row.get(i));
      }

      return allValuesForRow;
   }

   public CVTableModelRow getCVTableModelRow(int index) {
      CVTableModelRow tableModelRow = null;
      if (this.viewSortEnabled) {
         tableModelRow = (CVTableModelRow)this.viewSortedData.get(index);
      } else {
         tableModelRow = (CVTableModelRow)this.tableData.get(index);
      }

      return tableModelRow;
   }

   @Override
   public DataObject getDataObjectForRow(int[] rowIndex) throws DataAccessException {
      OUT.entering("CVTableModelImpl", "getDataObjectForRow", new Object[]{rowIndex});
      DataObject dataObjForRow = new WritableDataObject();
      HashMap tableVsAllRows = new HashMap();

      for (int i = 0; i < rowIndex.length; i++) {
         HashMap tableVsRows = new HashMap();
         Row row = null;
         List rowContents = this.getCVTableModelRow(rowIndex[i]).getRowContents();
         OUT.log(Level.FINER, "getObjectForRow(int) rowContexts obtained for rowIndex {0} ->{1}", new Object[]{new Integer(rowIndex[i]), rowContents});
         String tableAlias = null;
         List tableAliasesToRemove = new ArrayList();

         for (int j = 0; j < this.columnCount; j++) {
            tableAlias = this.columns[j].getTableAlias();
            row = (Row)tableVsRows.get(tableAlias);
            String tableName = this.tableAliasesToTableNames.getProperty(tableAlias);
            if (row == null) {
               row = new Row(tableName, tableAlias);
               tableVsRows.put(tableAlias, row);
            }

            Object cellContent = rowContents.get(j);
            if (cellContent == null) {
               for (int q = 0; q < this.keyColumnIndices.length; q++) {
                  if (j == this.keyColumnIndices[q]) {
                     tableAliasesToRemove.add(tableAlias);
                  }
               }
            }

            row.set(this.columns[j].getColumnName(), cellContent);
         }

         for (int s = 0; s < tableAliasesToRemove.size(); s++) {
            tableVsRows.remove(tableAliasesToRemove.get(s));
         }

         Enumeration keys = this.tableAliasesToTableNames.keys();

         while (keys.hasMoreElements()) {
            String key = (String)keys.nextElement();
            HashMap allRows = (HashMap)tableVsAllRows.get(key);
            Row iRow = (Row)tableVsRows.get(key);
            if (iRow != null) {
               if (allRows == null) {
                  allRows = new HashMap();
                  allRows.put(iRow.getPKValues(), "a");
                  dataObjForRow.addRow(iRow);
                  tableVsAllRows.put(key, allRows);
               } else {
                  Object rowIden = iRow.getPKValues();
                  if (allRows.get(rowIden) == null) {
                     allRows.put(iRow.getPKValues(), "a");
                     dataObjForRow.addRow(iRow);
                  }
               }
            }
         }
      }

      OUT.log(Level.FINER, "getObjectForRow(int[]) constructed the DO, going to return -> {0}", dataObjForRow);
      return dataObjForRow;
   }

   private void addRow(CVTableModelRow cvtmr, int rowIndex, long startIndex, long endIndex, long total) {
      List row = cvtmr.getRowContents();
      List pk = cvtmr.getKey();
      OUT.log(
         Level.FINER,
         "adding ROW : {0}, PK: {1}, at {2}.\n SI : {3}, EI : {4}, T : {5}",
         new Object[]{row, pk, new Integer(rowIndex), new Long(startIndex), new Long(endIndex), new Long(total)}
      );
      this.tableData.add(rowIndex, cvtmr);
      this.keys.add(rowIndex, pk);
      int affectedRow = rowIndex;
      if (this.viewSortEnabled) {
         affectedRow = this.addRowInViewSortedData(cvtmr);
      }

      this.startIndex = startIndex;
      this.endIndex = endIndex;
      this.totalCount = total;
      TableModelEvent tme = new TableModelEvent(this, affectedRow, affectedRow, -1, 1);
      this.fireTableChanged(tme);
   }

   protected synchronized int addRowInViewSortedData(CVTableModelRow row) {
      OUT.log(Level.FINER, " addRowInViewSortedData, row : {0}", row);
      int rowsCount = this.viewSortedData.size();

      int insertIndex;
      for (insertIndex = 0; insertIndex < rowsCount; insertIndex++) {
         int compareVal = this.comparator.compare(row, this.viewSortedData.get(insertIndex));
         if (compareVal < 0) {
            break;
         }
      }

      OUT.log(Level.FINER, " insertIndex : {0}", new Integer(insertIndex));
      this.viewSortedData.add(insertIndex, row);
      return insertIndex;
   }

   private void deleteRow(int rowIndex, long startIndex, long endIndex, long total) {
      OUT.log(
         Level.FINER,
         "deleting ROW at {0}.\n SI : {1}, EI : {2}, T : {3}",
         new Object[]{new Integer(rowIndex), new Long(startIndex), new Long(endIndex), new Long(total)}
      );
      CVTableModelRow cvtmr = (CVTableModelRow)this.tableData.remove(rowIndex);
      List removedRow = cvtmr.getRowContents();
      int affectedRow = rowIndex;
      if (this.viewSortEnabled) {
         OUT.log(Level.FINER, " removing {0} from viewSortedData", cvtmr);
         int removedRowIndex = this.viewSortedData.indexOf(cvtmr);
         if (removedRowIndex > -1) {
            this.viewSortedData.remove(removedRowIndex);
            affectedRow = removedRowIndex;
         } else {
            OUT.log(Level.SEVERE, " Client sorting failed - Could not remove {0} from {1} during delete notification", new Object[]{cvtmr, this.viewSortedData});
         }
      }

      this.keys.remove(rowIndex);
      this.startIndex = startIndex;
      this.endIndex = endIndex;
      this.totalCount = total;
      TableModelEvent tme = new TableModelEvent(this, affectedRow, affectedRow, -1, -1);
      this.fireTableChanged(tme);
   }

   private void updateRow(CVTableModelRow cvtmr, int rowIndex, long startIndex, long endIndex, long total) {
      List row = cvtmr.getRowContents();
      List pk = cvtmr.getKey();
      CVTableModelRow oldCvtmr = (CVTableModelRow)this.tableData.get(rowIndex);
      List oldRow = oldCvtmr.getRowContents();
      OUT.log(
         Level.FINER,
         "updating OLDROW : {0} at {1} with ROW : {2}.\n SI : {3}, EI : {4}, T : {5}",
         new Object[]{oldRow, new Integer(rowIndex), row, new Long(startIndex), new Long(endIndex), new Long(total)}
      );
      int startRow = rowIndex;
      int endRow = rowIndex;
      if (this.viewSortEnabled) {
         OUT.log(Level.FINER, " removing {0} from viewSortedData", oldCvtmr);
         int rowIndexInViewSortedData = this.viewSortedData.indexOf(oldCvtmr);
         if (rowIndexInViewSortedData > -1) {
            int compareVal = this.comparator.compare(oldCvtmr, cvtmr);
            if (compareVal == 0) {
               OUT.log(Level.FINER, " client sorted columns' values HAS NOT CHANGED. New state of row is {0} ", cvtmr);
               this.viewSortedData.set(rowIndexInViewSortedData, cvtmr);
               startRow = rowIndexInViewSortedData;
               endRow = rowIndexInViewSortedData;
            } else {
               OUT.log(Level.FINER, " client sorted columns' values HAS CHANGED. New state of row is {0} ", cvtmr);
               this.viewSortedData.remove(rowIndexInViewSortedData);
               int addedIndex = this.addRowInViewSortedData(cvtmr);
               startRow = 0;
               endRow = this.viewSortedData.size() - 1;
            }
         } else {
            OUT.log(
               Level.SEVERE, " Client sorting failed - Could not update {0} in {1} during update notification", new Object[]{oldCvtmr, this.viewSortedData}
            );
         }
      }

      this.tableData.set(rowIndex, cvtmr);
      this.keys.add(rowIndex, pk);
      this.startIndex = startIndex;
      this.endIndex = endIndex;
      this.totalCount = total;
      OUT.log(Level.FINER, " Firing TME with startRow : {0}, endRow : {1} ", new Object[]{new Integer(startRow), new Integer(endRow)});
      TableModelEvent tme = new TableModelEvent(this, startRow, endRow, -1, 0);
      this.fireTableChanged(tme);
   }

   private void updateIndices(long startIndex, long endIndex, long total) {
      OUT.log(Level.FINER, "updating INDICES....\n SI : {0}, EI : {1}, T : {2}", new Object[]{new Long(startIndex), new Long(endIndex), new Long(total)});
      this.startIndex = startIndex;
      this.endIndex = endIndex;
      this.totalCount = total;
      TableModelEvent tme = new TableModelEvent(this, 0, 0, -1, 0);
      this.fireTableChanged(tme);
   }

   public synchronized TableModelData getModelData() {
      return this.tableModelData;
   }

   public synchronized void sortModel(com.adventnet.beans.xtable.SortColumn[] xTableSortColumns) {
      if (xTableSortColumns == null) {
         OUT.finer("Model SortColumns cannot be null");
      } else {
         this.sortColumns = this.getSortColumns(xTableSortColumns);
         this.xSortColumns = xTableSortColumns;
         this.refresh();
      }
   }

   protected SortColumn[] getSortColumns(com.adventnet.beans.xtable.SortColumn[] xTableSortColumns) {
      if (xTableSortColumns == null) {
         return null;
      } else {
         int len = xTableSortColumns.length;
         SortColumn[] newSortColumns = new SortColumn[len];

         for (int i = 0; i < len; i++) {
            newSortColumns[i] = new SortColumn(this.columns[xTableSortColumns[i].getColumnIndex()], xTableSortColumns[i].isAscending());
            if (this.sortOrders != null) {
               Vector sortOrder = (Vector)this.sortOrders.get(this.columns[xTableSortColumns[i].getColumnIndex()]);
               if (sortOrder != null) {
                  newSortColumns[i].setSortOrder(sortOrder);
               }
            }
         }

         return newSortColumns;
      }
   }

   public com.adventnet.beans.xtable.SortColumn[] getModelSortedColumns() {
      if (this.sortColumns != null && this.xSortColumns == null) {
         this.xSortColumns = this.getXSortColumns(this.sortColumns);
      }

      return this.xSortColumns;
   }

   private int findIndex(Column column) {
      for (int i = 0; i < this.columns.length; i++) {
         if (this.columns[i].equals(column)) {
            return i;
         }
      }

      for (int ix = 0; ix < this.columns.length; ix++) {
         if (this.columns[ix].getColumnName() == null || this.columns[ix].getTableAlias() == null) {
            return -1;
         }

         if (this.columns[ix].getTableAlias().equals(column.getTableAlias()) && this.columns[ix].getColumnName().equals(column.getColumnName())) {
            return ix;
         }
      }

      return -1;
   }

   public synchronized void sortView(com.adventnet.beans.xtable.SortColumn[] xTableSortColumns) {
      OUT.log(Level.FINER, "Inside sortView : xTableSortColumns : {0}", xTableSortColumns);
      this.viewSortColumns = this.getSortColumns(xTableSortColumns);
      this.xViewSortColumns = xTableSortColumns;
      this.sortInternal();
   }

   public com.adventnet.beans.xtable.SortColumn[] getViewSortedColumns() {
      if (this.viewSortColumns != null && this.xViewSortColumns == null) {
         this.xViewSortColumns = this.getXSortColumns(this.viewSortColumns);
      }

      return this.xViewSortColumns;
   }

   protected synchronized void sortInternal() {
      OUT.finer("Inside sortInternal...");
      this.viewSortEnabled = this.viewSortColumns != null;
      if (!this.viewSortEnabled) {
         OUT.finer("sortInternal : viewSortEnabled is disabled");
         this.viewSortedData = null;
      } else {
         this.viewSortedData = (Vector)this.tableData.clone();
         OUT.log(Level.FINER, "sortInternal : before sorting, viewSortedData : {0}", this.viewSortedData);
         int len = this.xViewSortColumns.length;

         for (int i = 0; i < len; i++) {
            int colIndex = this.xViewSortColumns[i].getColumnIndex();
            OUT.log(Level.FINER, " setting {0} with column type...{1}", new Object[]{this.viewSortColumns[i], new Integer(this.columns[colIndex].getType())});
            this.viewSortColumns[i].getColumn().setType(this.columns[colIndex].getType());
         }

         this.comparator = new RowComparator(this.xViewSortColumns, this.viewSortColumns);
         Collections.sort(this.viewSortedData, this.comparator);
         OUT.log(Level.FINER, "sortInternal : after sorting, viewSortedData : {0}", this.viewSortedData);
      }
   }

   @Override
   public String toString() {
      StringBuffer buff = new StringBuffer();
      buff.append("<CVTABLEMODELIMPL instanceId=\"").append(this.instanceId);
      buff.append("\" currentBaseDataStateId=\"").append(this.currentBaseDataStateId).append("\" >");
      buff.append(this.tableModelData);
      if (this.viewSortColumns != null) {
         buff.append("\n<VIEWSORTEDDATA viewSortColumns=\"" + Arrays.<SortColumn>asList(this.viewSortColumns) + "\"");
         buff.append("\n                sortOrders=\"" + this.sortOrders + "\" >");
         buff.append("\n\t<ROWS>");
         int len = this.viewSortedData.size();

         for (int i = 0; i < len; i++) {
            buff.append("\n\t\t<ROW index=\"" + i + "\">");
            buff.append(this.viewSortedData.get(i));
            buff.append("</ROW>");
         }

         buff.append("\n\t</ROWS>");
         buff.append("\n</VIEWSORTEDDATA>");
      } else {
         buff.append("\n<VIEWSORTEDDATA viewSortColumns=\"null\" />");
      }

      buff.append("\n");
      buff.append(this.selectQuery);
      buff.append("\n</CVTABLEMODELIMPL>");
      return buff.toString();
   }

   public Class[] getColumnClasses() {
      return this.colClasses;
   }

   public synchronized void setColumnClasses(Class[] colClasses) {
      this.colClasses = colClasses;
   }

   public Map getSortOrders() {
      return this.sortOrders;
   }

   public void setSortOrders(Map v) {
      this.sortOrders = v;
      this.setSortOrderToSortColumns(this.sortColumns);
      if (this.sortColumns != null && this.xSortColumns == null) {
         this.xSortColumns = this.getXSortColumns(this.sortColumns);
      }

      this.setSortOrderToSortColumns(this.viewSortColumns);
      if (this.viewSortColumns != null && this.xViewSortColumns == null) {
         this.xViewSortColumns = this.getXSortColumns(this.viewSortColumns);
      }

      this.sortInternal();
   }

   public long getPageLength() {
      return this.fetchSize;
   }

   public void setPageLength(long pageLength) {
      if (pageLength <= 0L) {
         OUT.log(Level.INFO, " Invalid PageLength : {0}", new Long(pageLength));
      } else {
         this.showRange(this.startIndex, this.startIndex + pageLength - 1L);
      }
   }

   public synchronized void addNavigationListener(NavigationListener nl) {
      OUT.log(Level.FINER, " CVTableModelImpl : adding NavigationListener : {0}", nl);
      if (!this.nListeners.contains(nl)) {
         this.nListeners.add(nl);
      }

      OUT.log(Level.FINER, " CVTableModelImpl : nListeners : {0}", this.nListeners);
   }

   public synchronized void removeNavigationListener(NavigationListener nl) {
      OUT.log(Level.FINER, " CVTableModelImpl : removing NavigationListener : {0}", nl);
      this.nListeners.remove(nl);
      OUT.log(Level.FINER, " CVTableModelImpl : nListeners : {0}", this.nListeners);
   }

   public String getTableNameForAlias(String tableName) {
      return this.tableAliasesToTableNames.getProperty(tableName);
   }

   public static synchronized void useSwingThread(boolean useSwingThread) {
      CVTableModelImpl.useSwingThread = useSwingThread;
   }

   public synchronized void update(TableModelNotification tmn) {
      int currentBaseDataStateIdInTMN = tmn.getCurrentBaseDataStateId();
      if (this.currentBaseDataStateId != currentBaseDataStateIdInTMN) {
         OUT.log(
            Level.FINER,
            " CVTableModelImpl[{0}] : currentBaseDataStateId != currentBaseDataStateIdInTMN : {1} != {2} ",
            new Object[]{this.instanceIdObj, new Integer(this.currentBaseDataStateId), new Integer(currentBaseDataStateIdInTMN)}
         );
      } else {
         if (useSwingThread) {
            this.queue.add(tmn);
            SwingUtilities.invokeLater(this.sfq);
         } else {
            this.process(tmn);
         }
      }
   }

   private synchronized void process(TableModelNotification tmn) {
      int currentBaseDataStateIdInTMN = tmn.getCurrentBaseDataStateId();
      if (this.currentBaseDataStateId != currentBaseDataStateIdInTMN) {
         OUT.log(
            Level.FINER,
            " CVTableModelImpl[{0}] : currentBaseDataStateId != currentBaseDataStateIdInTMN : {1} != {2} ",
            new Object[]{this.instanceIdObj, new Integer(this.currentBaseDataStateId), new Integer(currentBaseDataStateIdInTMN)}
         );
      } else {
         List tableRowActions = tmn.getTableRowActions();
         OUT.log(Level.FINER, " CVTableModelImpl[{0}] : tableRowActions : {1}", new Object[]{this.instanceIdObj, tableRowActions});
         int raSize = tableRowActions.size();

         for (int j = 0; j < raSize; j++) {
            TableRowAction rowAction = (TableRowAction)tableRowActions.get(j);
            int actionType = rowAction.getType();
            long startIndex = rowAction.getStartIndex();
            long endIndex = rowAction.getEndIndex();
            long total = rowAction.getTotal();
            CVTableModelRow row = rowAction.getRow();
            int rowIndex = rowAction.getRowIndex();
            OUT.log(Level.FINER, " CVTableModelImpl[{0}] : rowAction : {1}", new Object[]{this.instanceIdObj, rowAction});
            switch (actionType) {
               case 0:
                  OUT.log(Level.FINER, " CVTableModelImpl[{0}] : INSERT : invoking addRow()..", this.instanceIdObj);
                  this.addRow(row, rowIndex, startIndex, endIndex, total);
                  break;
               case 1:
                  OUT.log(Level.FINER, " CVTableModelImpl[{0}] : UPDATE : invoking updateRow()..", this.instanceIdObj);
                  this.updateRow(row, rowIndex, startIndex, endIndex, total);
                  break;
               case 2:
                  OUT.log(Level.FINER, " CVTableModelImpl[{0}] : DELETE : invoking deleteRow()..", this.instanceIdObj);
                  this.deleteRow(rowIndex, startIndex, endIndex, total);
                  break;
               case 3:
                  OUT.log(Level.FINER, " CVTableModelImpl[{0}] : REFRESH", this.instanceIdObj);
                  OUT.log(Level.FINER, " CVTableModelImpl[{0}] : INDICES_CHANGE : invoking updateIndices()..", this.instanceIdObj);
                  this.updateIndices(startIndex, endIndex, total);
                  OUT.log(Level.FINER, " CVTableModelImpl[{0}] : INDICES_CHANGE : invoking refresh()..", this.instanceIdObj);
                  this.refresh();
                  break;
               case 4:
                  OUT.log(Level.FINER, " CVTableModelImpl[{0}] : INDICES_CHANGE : invoking updateIndices()..", this.instanceIdObj);
                  this.updateIndices(startIndex, endIndex, total);
                  break;
               default:
                  OUT.log(Level.INFO, "Unknown type received in updates, TableRowAction : {0}", rowAction);
            }
         }
      }
   }

   public void setCarryoverCountOnRefresh(boolean flag) {
      this.carryOverCount = flag;
   }

   public boolean canCarryoverCountOnRefresh() {
      return this.carryOverCount;
   }

   private class SendFromQueue implements Runnable {
      private SendFromQueue() {
      }

      @Override
      public void run() {
         synchronized (CVTableModelImpl.this) {
            if (CVTableModelImpl.this.queue.size() > 0) {
               TableModelNotification tmn = (TableModelNotification)CVTableModelImpl.this.queue.remove(0);
               CVTableModelImpl.this.process(tmn);
            }
         }
      }
   }
}
