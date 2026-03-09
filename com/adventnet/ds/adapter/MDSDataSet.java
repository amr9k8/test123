package com.adventnet.ds.adapter;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.DataSourceManager;
import com.adventnet.ds.adapter.mds.DBThreadLocal;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Query;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.UnionQuery;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MDSDataSet extends DataSet {
   private SelectQuery query = null;
   private SelectQuery modified = null;
   SortHandler sortHandler = null;
   List rows = null;
   List currentRow = null;
   boolean functionExist = false;
   List functionHandlers = new ArrayList();
   List unionResult = null;
   DataSet[] dataSets = null;
   private int startIndex = -1;
   private int noOfObjects = 0;
   int rowsProcessed = 0;
   private int checkStart;
   private MDSContext context;
   private static final Logger OUT = Logger.getLogger(MDSDataSet.class.getName());

   public MDSDataSet(MDSContext context, SelectQuery query, Hashtable dsAdapterMaps) throws DataSourceException, SQLException {
      super(null, query.getSelectColumns());
      int size = dsAdapterMaps.size();
      if (size > 0) {
         this.query = query;
         this.context = context;
         this.modified = (SelectQuery)query.clone();
         this.dataSets = new DataSet[size];
         String[] dsNames = new String[size];
         Range range = query.getRange();
         if (size > 1) {
            if (range != null) {
               this.startIndex = range.getStartIndex();
               this.noOfObjects = range.getNumberOfObjects();
            }

            if (this.startIndex > 1) {
               this.modified.setRange(new Range(1, this.noOfObjects + this.startIndex - 1));
            }
         }

         SortHandler.doPreProcessing(this.modified);
         this.processCommon(dsAdapterMaps, this.dataSets, dsNames, this.modified);
      }
   }

   private void executeAndGetResult(Hashtable dsAdapterMaps, DataSet[] dataSets, String[] dsNames, SelectQuery modified) throws DataSourceException {
      Enumeration enu = dsAdapterMaps.keys();
      int i = 0;
      HashMap dsProps = DBThreadLocal.get();

      try {
         while (enu.hasMoreElements()) {
            String dsName = (String)enu.nextElement();
            DBThreadLocal.set(dsName);

            try {
               SelectQuery clonedQuery = (SelectQuery)modified.clone();
               List selCols = RelationalAPI.getSelectColumns(clonedQuery);
               int size = clonedQuery.getSelectColumns().size();

               for (int j = 0; j < size; j++) {
                  clonedQuery.removeSelectColumn(0);
               }

               clonedQuery.addSelectColumns(selCols);
               DataSourceAdapter adapter = (DataSourceAdapter)dsAdapterMaps.get(dsName);
               dataSets[i] = adapter.executeQuery(this.context, clonedQuery);
               dataSets[i].fillColumnInfo();
               QueryUtil.setDataType(clonedQuery);
            } catch (QueryConstructionException var17) {
               throw new DataSourceException(var17);
            } catch (SQLException var18) {
               throw new DataSourceException(var18);
            }

            dsNames[i] = dsName;
            i++;
         }
      } finally {
         DBThreadLocal.set(dsProps);
      }
   }

   private void createFunctionHandlers(String[] dsNames) throws DataSourceException {
      List selCols = this.query.getSelectColumns();
      int selSize = selCols.size();

      for (int i = 0; i < selSize; i++) {
         Column col = (Column)selCols.get(i);
         if (col.getColumn() != null) {
            if (dsNames.length > 1 && col.getFunction() == 2 && col.getColumn().getFunction() == 1) {
               throw new DataSourceException("Count(Distinct()) is not supported as of now");
            }

            int functionName = col.getFunction();
            String function = this.getStrFunction(functionName);
            FunctionHandler funcHandler = this.getFunctionHandler(function);
            funcHandler.init(this.query, this.modified);
            this.functionHandlers.add(funcHandler);
         }
      }
   }

   private String getStrFunction(int functionName) {
      String function = null;
      if (functionName == 2) {
         function = "COUNT";
      } else if (functionName == 5) {
         function = "SUM";
      } else if (functionName == 3) {
         function = "MIN";
      } else if (functionName == 4) {
         function = "MAX";
      } else if (functionName == 6) {
         function = "AVG";
      } else if (functionName == 1) {
         function = "DISTINCT";
      }

      return function;
   }

   private FunctionHandler getFunctionHandler(String functionName) throws DataSourceException {
      FunctionHandler funcHandler = null;
      DataObject dsDo = DataSourceManager.getInstance().getDataSourceInfo("default");

      try {
         Iterator fnsIt = dsDo.getRows("FunctionHandler");

         while (fnsIt.hasNext()) {
            Row fnRow = (Row)fnsIt.next();
            String function = (String)fnRow.get("FUNCTIONNAME");
            if (function.equals(functionName)) {
               String handlerClass = (String)fnRow.get("HANDLERCLASS");

               try {
                  funcHandler = (FunctionHandler)Thread.currentThread().getContextClassLoader().loadClass(handlerClass).newInstance();
                  break;
               } catch (Exception var9) {
                  throw new DataSourceException(var9.getMessage());
               }
            }
         }
      } catch (DataAccessException var10) {
         OUT.log(Level.SEVERE, "Exception : ", (Throwable)var10);
      }

      return funcHandler;
   }

   @Override
   public boolean next() throws SQLException {
      OUT.log(Level.FINER, "NUM OBJECTS {0} and rowsProcessed {1}", new Object[]{new Integer(this.noOfObjects), new Integer(this.rowsProcessed)});
      if (this.noOfObjects != 0 && this.rowsProcessed == this.noOfObjects) {
         return false;
      } else {
         OUT.log(Level.FINER, "BEFORE WHILE checkStart {0} and startIndex {1}", new Object[]{new Integer(this.checkStart), new Integer(this.startIndex)});

         for (boolean valid = false; this.checkStart < this.startIndex - 1; this.checkStart++) {
            valid = this.processNext();
            if (!valid) {
               return false;
            }
         }

         boolean var3 = this.processNext();
         if (var3) {
            this.rowsProcessed++;
         }

         return var3;
      }
   }

   private boolean processNext() throws SQLException {
      try {
         this.currentRow = null;
         if (this.unionResult != null && this.unionResult.size() > 0) {
            this.currentRow = (List)this.unionResult.remove(0);
            return true;
         }

         if (this.rows != null && this.rows.size() > 0) {
            if (this.rows.size() > 0) {
               this.currentRow = (List)this.rows.remove(0);
               return true;
            }

            this.rows = null;
         }

         if (this.sortHandler != null) {
            this.rows = this.sortHandler.getNextRows();
         }

         if (this.functionExist) {
            if (this.rows == null) {
               this.processDataSets();
            }

            if (this.rows != null) {
               this.currentRow = this.callFunctionHandlers();
            }

            this.rows = null;
         } else {
            if (this.sortHandler == null) {
               this.processDataSets();
            }

            if (this.rows != null && this.rows.size() > 0) {
               this.currentRow = (List)this.rows.remove(0);
            }
         }

         OUT.log(Level.FINER, "CROW {0} ", this.currentRow);
         if (this.currentRow != null) {
            return true;
         }
      } catch (DataSourceException var2) {
         OUT.log(Level.SEVERE, "Exception : ", (Throwable)var2);
      }

      return false;
   }

   private void processDataSets() throws SQLException {
      for (int i = 0; this.dataSets != null && i < this.dataSets.length; i++) {
         DataSet ds = this.dataSets[i];
         if (!ds.isClosed()) {
            int cnt = ds.getColumnCount();
            if (ds.next()) {
               if (this.rows == null) {
                  this.rows = new ArrayList();
               }

               List row = new ArrayList();

               for (int j = 0; j < cnt; j++) {
                  row.add(ds.getValue(j + 1));
               }

               this.rows.add(row);
            }
         }
      }
   }

   @Override
   public Object getValue(int columnIndex) {
      return this.currentRow.get(columnIndex - 1);
   }

   @Override
   public Object getValue(String columnName) throws SQLException {
      int columnIndex = this.findColumn(columnName);
      return this.getValue(columnIndex);
   }

   @Override
   public int findColumn(String columnName) throws SQLException {
      this.checkClosed();
      List columnNames = this.query.getSelectColumns();

      for (int i = 0; i < columnNames.size(); i++) {
         Column col = (Column)columnNames.get(i);
         if (col.getColumnName().equals(columnName)) {
            return i + 1;
         }
      }

      throw new SQLException("Column Not Found:" + columnName);
   }

   @Override
   public void close() throws SQLException {
      if (!this.closed) {
         if (this.dataSets != null) {
            int size = this.dataSets.length;

            for (int i = 0; i < size; i++) {
               DataSet dataSet = this.dataSets[i];
               if (dataSet != null) {
                  dataSet.close();
               }
            }
         }

         super.close();
      }
   }

   private List callFunctionHandlers() throws DataSourceException {
      List dataList = new ArrayList();
      dataList.addAll(this.query.getSelectColumns());
      int handSize = this.functionHandlers.size();

      for (int i = 0; i < handSize; i++) {
         FunctionHandler functionHandler = (FunctionHandler)this.functionHandlers.get(i);
         functionHandler.processNextRow(this.rows, dataList);
      }

      return dataList;
   }

   private boolean doesFunctionExist(SelectQuery query) {
      List selectCols = query.getSelectColumns();
      int selSize = selectCols.size();

      for (int i = 0; i < selSize; i++) {
         Column col = (Column)selectCols.get(i);
         if (col.getColumn() != null) {
            return true;
         }
      }

      return false;
   }

   public MDSDataSet(UnionQuery query, Hashtable adapterMaps) throws DataSourceException, SQLException {
      super(null, getSelectCols(query));
      this.unionResult = this.processUnion(query, adapterMaps);
   }

   private List processUnion(UnionQuery query, Hashtable adapterMaps) throws DataSourceException {
      if (query == null) {
         return null;
      } else {
         Query leftQuery = query.getLeftQuery();
         Query rightQuery = query.getRightQuery();
         boolean retainDuplicates = query.isRetainDuplicateRows();
         List leftResult = null;
         List rightResult = null;
         if (leftQuery != null && rightQuery != null) {
            if (leftQuery instanceof UnionQuery) {
               this.processUnion((UnionQuery)leftQuery, adapterMaps);
            } else {
               leftResult = this.processQueryResult((SelectQuery)leftQuery, adapterMaps);
            }

            if (rightQuery instanceof UnionQuery) {
               this.processUnion((UnionQuery)rightQuery, adapterMaps);
            } else {
               rightResult = this.processQueryResult((SelectQuery)rightQuery, adapterMaps);
            }

            if (retainDuplicates) {
               leftResult.addAll(rightResult);
               return leftResult;
            } else {
               return this.mergeResults(leftResult, rightResult);
            }
         } else {
            return null;
         }
      }
   }

   private List processQueryResult(SelectQuery query, Hashtable dsAdapterMaps) throws DataSourceException {
      List rowList = new ArrayList();
      int size = dsAdapterMaps.size();
      DataSet[] dataSets = new DataSet[size];
      String[] dsNames = new String[size];
      SelectQuery modified = (SelectQuery)query.clone();
      SortHandler.doPreProcessing(modified);
      this.processCommon(dsAdapterMaps, dataSets, dsNames, modified);
      new ArrayList();
      boolean exist = true;

      while (exist) {
         if (this.sortHandler != null) {
            this.rows = this.sortHandler.getNextRows();
         }

         if (this.rows != null && this.rows.size() != 0) {
            if (this.functionExist) {
               List unionRow = this.callFunctionHandlers();
               rowList.add(unionRow);
            } else {
               rowList.addAll(this.rows);
            }

            this.rows = null;
         } else {
            exist = false;
         }
      }

      return rowList;
   }

   private void processCommon(Hashtable dsAdapterMaps, DataSet[] dataSets, String[] dsNames, SelectQuery modified) throws DataSourceException {
      if (this.query == null) {
         this.query = modified;
      }

      this.executeAndGetResult(dsAdapterMaps, dataSets, dsNames, modified);
      List<SortColumn> sortCols = modified.getSortColumns();
      if (sortCols.size() != 0 && dataSets.length > 1) {
         this.sortHandler = new SortHandler(dataSets, this.query);
      }
   }

   private void checkSupportedFunction(String[] dsNames, Query query) throws DataSourceException {
      List selectCols = null;
      if (query instanceof SelectQuery) {
         selectCols = ((SelectQuery)query).getSelectColumns();
      } else {
         selectCols = getSelectCols((UnionQuery)query);
      }

      int selSize = selectCols.size();

      for (int i = 0; i < selSize; i++) {
         Column col = (Column)selectCols.get(i);
         if (col.getColumn() != null) {
            int function = col.getFunction();
            String strFunction = this.getStrFunction(function);
            this.checkFunctionSupport(dsNames, strFunction);
         }
      }
   }

   private void checkFunctionSupport(String[] dsNames, String function) throws DataSourceException {
      boolean supported = false;
      String dsName = null;
      OUT.log(Level.FINER, "dsNames size {0}", new Integer(dsNames.length));

      for (int i = 0; i < dsNames.length; i++) {
         DataObject dsDo = DataSourceManager.getInstance().getDataSourceInfo(dsNames[i]);
         OUT.log(Level.FINER, "checkFunctionSupport with dsName {0} DataSource {1}", new Object[]{dsNames[i], dsDo});

         try {
            Iterator fnsIt = dsDo.getRows("FunctionHandler");

            while (fnsIt.hasNext()) {
               Row fnRow = (Row)fnsIt.next();
               String functionName = (String)fnRow.get("FUNCTIONNAME");
               if (function.equals(functionName)) {
                  supported = true;
                  break;
               }
            }
         } catch (DataAccessException var10) {
            OUT.log(Level.SEVERE, "Exception ", (Throwable)var10);
         }
      }

      if (!supported) {
         throw new DataSourceException("Function " + function + " is not supported in DataSource " + dsName);
      }
   }

   private List mergeResults(List leftResult, List rightResult) {
      HashSet hashSet = new HashSet(leftResult);
      hashSet.addAll(rightResult);
      return new ArrayList(hashSet);
   }

   private static List getSelectCols(UnionQuery query) {
      Query current = query;

      while (current != null && !(current instanceof SelectQuery)) {
         current = ((UnionQuery)current).getLeftQuery();
      }

      return ((SelectQuery)current).getSelectColumns();
   }

   @Override
   public String toString() {
      StringBuffer sb = new StringBuffer();
      sb.append("<MDSDataSet>\n");
      String currentDs = super.toString();
      sb.append(currentDs);
      int size = this.dataSets.length;
      if (size > 0) {
         sb.append("<DataSets>\n");

         for (int i = 0; i < size; i++) {
            DataSet dataSet = this.dataSets[i];
            if (dataSet != null) {
               String temp = dataSet.toString();
               sb.append(temp);
            }
         }

         sb.append("\n </DataSets>");
      }

      sb.append("\n </MDSDataSet>");
      return sb.toString();
   }
}
