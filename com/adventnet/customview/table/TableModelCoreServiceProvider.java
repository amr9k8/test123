package com.adventnet.customview.table;

import com.adventnet.customview.CustomViewException;
import com.adventnet.customview.CustomViewManager;
import com.adventnet.customview.CustomViewManagerContext;
import com.adventnet.customview.CustomViewRequest;
import com.adventnet.customview.ViewData;
import com.adventnet.customview.service.ServiceProvider;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DerivedTable;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.model.table.CVTableModelImpl;
import com.adventnet.model.table.TableModelData;
import com.adventnet.model.table.internal.CVTableModelRow;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.personality.PersonalityConfigurationUtil;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TableModelCoreServiceProvider implements ServiceProvider {
   private static final String CLASS_NAME = TableModelCoreServiceProvider.class.getName();
   private static final Logger OUT = Logger.getLogger(CLASS_NAME);
   private ServiceProvider nextServiceProvider = null;
   private CustomViewManagerContext customViewManagerContext = null;
   private String TABLEMODEL_SERVICECONFIGURATIONAME = "TABLEMODEL_SERVICE";
   protected boolean queryPIDX = true;
   private boolean processTotalCount = true;
   private boolean fetchPrevPage = false;
   private boolean setOldRange = true;
   private boolean isNoCount = false;
   protected ThreadLocal cvRequestThLocal = new ThreadLocal();
   private CustomViewManager cvMgr = new CustomViewManager() {
      @Override
      public ViewData getData(CustomViewRequest customViewRequest) throws CustomViewException {
         return TableModelCoreServiceProvider.this.process(customViewRequest);
      }

      @Override
      public CustomViewManagerContext getCustomViewManagerContext() {
         return TableModelCoreServiceProvider.this.customViewManagerContext;
      }
   };

   @Override
   public String getServiceName() {
      return "TABLE";
   }

   public ServiceProvider getNextServiceProvider() {
      return this.nextServiceProvider;
   }

   @Override
   public void setCustomViewManagerContext(CustomViewManagerContext customViewManagerContext) {
      this.customViewManagerContext = customViewManagerContext;
   }

   @Override
   public void setNextServiceProvider(ServiceProvider sp) {
      this.nextServiceProvider = sp;
   }

   @Override
   public void cleanup() {
      OUT.finer(" Inside cleanup...");
      this.nextServiceProvider = null;
      this.customViewManagerContext = null;
   }

   private String readServiceConfiguration(CustomViewRequest customViewRequest) throws CustomViewException {
      OUT.finer("TEST SOP1 , readServiceConfiguration called");
      TableModelServiceConfiguration serviceConfigurationForTable = (TableModelServiceConfiguration)customViewRequest.getServiceConfiguration(
         this.TABLEMODEL_SERVICECONFIGURATIONAME
      );
      String baseTableName = null;
      if (serviceConfigurationForTable != null) {
         baseTableName = serviceConfigurationForTable.getBaseTableName();
         OUT.log(Level.FINER, "The baseTable has been set as : {0} in the TableModelServicConfiguration", baseTableName);
         if (baseTableName == null) {
            SelectQuery sq = customViewRequest.getSelectQuery();
            List tables = sq.getTableList();
            Table table = (Table)tables.get(0);
            baseTableName = table.getTableName();
            OUT.log(Level.FINEST, "Since baseTableName is null in TableModelServicConfiguration, Taking default.{0}", baseTableName);
         }
      }

      return baseTableName;
   }

   @Override
   public ViewData process(CustomViewRequest customViewRequest) throws CustomViewException {
      ViewData var24;
      try {
         OUT.log(Level.FINER, "THE COMPLETE REQUEST --- {0}", customViewRequest);
         this.cvRequestThLocal.set(customViewRequest);
         DataObject cvConfigDO = customViewRequest.getCustomViewConfiguration();
         if (cvConfigDO == null) {
            try {
               cvConfigDO = DataAccess.constructDataObject();
            } catch (Exception var18) {
               throw new CustomViewException("Cannot construct DataObject", var18);
            }
         }

         SelectQuery selectQuery = customViewRequest.getSelectQuery();
         OUT.log(Level.FINER, " Inside process , selectQuery : {0}", selectQuery);
         String baseTableName = this.readServiceConfiguration(customViewRequest);
         String pidxTableName = null;
         if (baseTableName != null) {
            pidxTableName = this.getPIDXTableName(baseTableName);
         }

         long oldTotal = (Long)customViewRequest.getWithDefault("TOTAL", 0L);
         this.isNoCount = oldTotal == -1L;
         boolean fetchCountOnly = (Boolean)customViewRequest.getWithDefault("fetchCountOnly", false);
         this.fetchPrevPage = (Boolean)customViewRequest.getWithDefault("fetchPrevPage", false);
         TableModelData tableModelData = null;
         int no_of_times_to_fetch_prevPage = (Integer)customViewRequest.getWithDefault("no_of_times_to_fetch_prevPage", 1);
         if (fetchCountOnly) {
            if (oldTotal > 0L) {
               throw new CustomViewException("CustomView request already has total. So fetchCount request will not be processed");
            }

            tableModelData = new TableModelData(null);
            tableModelData.setTotal(this.getTotalCount(selectQuery));
         } else {
            tableModelData = this.getModelData(selectQuery, baseTableName, pidxTableName, oldTotal);
            int startIndex = (int)tableModelData.getStartIndex();
            if (this.fetchPrevPage && this.isNoCount && startIndex > 1) {
               for (int iteration_count = 0; tableModelData.getTableData().size() == 0 && iteration_count <= no_of_times_to_fetch_prevPage; iteration_count++) {
                  int viewLength = selectQuery.getRange().getNumberOfObjects();
                  startIndex = Math.max(startIndex - viewLength + 1, 1);
                  selectQuery.setRange(new Range(startIndex, viewLength));
                  if (iteration_count == no_of_times_to_fetch_prevPage) {
                     oldTotal = 0L;
                  }

                  tableModelData = this.getModelData(selectQuery, baseTableName, pidxTableName, oldTotal);
               }
            }
         }

         OUT.log(Level.FINER, " tableModelData : {0}", tableModelData);
         OUT.log(Level.FINER, " the getModelData method returned ----> : {0}", tableModelData);
         CVTableModelImpl tableModel = new CVTableModelImpl(tableModelData, cvConfigDO, selectQuery);
         tableModel.setCustomViewRequest(customViewRequest);
         tableModel.setCustomViewManager(this.cvMgr);
         OUT.log(Level.FINER, " tableModel : {0}", tableModel);
         ViewData viewData = new ViewData(cvConfigDO, tableModel);
         OUT.log(Level.FINER, "Dbg msg from process method, viewData to return == {0}", viewData);
         var24 = viewData;
      } catch (Exception var19) {
         var19.printStackTrace();
         OUT.log(Level.FINER, "THEEXCPMSG : {0}", var19.getMessage());
         throw new CustomViewException("Exception : " + var19.getMessage() + " while processing request", var19);
      } finally {
         this.cvRequestThLocal.set(null);
      }

      return var24;
   }

   private String getPIDXTableName(String baseTableName) throws CustomViewException {
      try {
         String pidxTableName = null;
         String dominantTable = PersonalityConfigurationUtil.getDominantTable(baseTableName);
         if (PersonalityConfigurationUtil.isIndexed(dominantTable)) {
            pidxTableName = dominantTable + "_PIDX";
            OUT.log(Level.FINER, "pidxTableName -> {0}", pidxTableName);
         }

         return pidxTableName;
      } catch (DataAccessException var4) {
         throw new CustomViewException(var4);
      }
   }

   private SelectQuery getSelectQueryToFindTablesList(String pidxTableName) {
      SelectQuery selectQueryForFetchingTablesList = new SelectQueryImpl(Table.getTable(pidxTableName));
      selectQueryForFetchingTablesList.addSelectColumn(Column.getColumn(pidxTableName, "TABLE_NAME"));
      return selectQueryForFetchingTablesList;
   }

   private void initializeRange(SelectQuery selectQuery) {
      Range range = selectQuery.getRange();
      int _SI = 0;
      int _VL = 0;
      if (range == null) {
         _SI = 1;
         _VL = 10;
      } else {
         _SI = selectQuery.getRange().getStartIndex();
         _VL = selectQuery.getRange().getNumberOfObjects();
         if (_SI == 0 && _VL == 0) {
            _VL = 10;
         }

         _SI = Math.max(range.getStartIndex(), 1);
      }

      selectQuery.setRange(new Range(_SI, _VL));
   }

   private long checkRangeBasedOnTotal(SelectQuery selectQuery, long total) throws CustomViewException {
      this.initializeRange(selectQuery);
      Range range = selectQuery.getRange();
      int startIndex = range.getStartIndex();
      int viewLength = selectQuery.getRange().getNumberOfObjects();
      if (total == 0L) {
         total = this.getTotalCount(selectQuery);
         if (total == 0L) {
            startIndex = 0;
         } else if (total != -1L && startIndex > total) {
            int pageLength = this.isNoCount ? viewLength - 1 : viewLength;
            int pageNum = (int)total / pageLength;
            if ((int)total % pageLength == 0) {
               pageNum--;
            }

            startIndex = pageNum * pageLength + 1;
         }
      }

      selectQuery.setRange(new Range(startIndex, viewLength));
      OUT.log(Level.FINE, "startIndex : {0} , viewLength : {1} ", new Object[]{new Integer(startIndex), new Integer(viewLength)});
      return total;
   }

   protected HashMap getTableAliasToPKColsMapping(SelectQuery selectQuery) throws CustomViewException {
      List tables = selectQuery.getTableList();
      int tablesCount = tables.size();
      HashMap tableAliasToPKCols = new HashMap();

      for (int i = 0; i < tablesCount; i++) {
         Table table = (Table)tables.get(i);
         OUT.log(Level.FINER, " table : {0}", table);
         if (table instanceof DerivedTable) {
            OUT.log(Level.FINER, "Stumbled on a sub-query. So ignoring the processing here.");
         } else {
            String tableName = table.getTableName();
            OUT.log(Level.FINER, " tableName : {0}", tableName);
            String tableAlias = table.getTableAlias();
            OUT.log(Level.FINER, " tableAlias : {0}", tableAlias);

            TableDefinition tableDefinition;
            try {
               tableDefinition = MetaDataUtil.getTableDefinitionByName(tableName);
            } catch (MetaDataException var12) {
               throw new CustomViewException(var12);
            }

            OUT.log(Level.FINER, " tableDefinition : {0}", tableDefinition);
            PrimaryKeyDefinition pkDefinition = tableDefinition.getPrimaryKey();
            if (pkDefinition != null) {
               List keyColumnNamesList = pkDefinition.getColumnList();
               OUT.log(Level.FINER, " keyColumnNamesList : {0}", keyColumnNamesList);
               tableAliasToPKCols.put(tableAlias, keyColumnNamesList);
            }
         }
      }

      return tableAliasToPKCols;
   }

   private Map getData(List selectColumns, Map tableAliasToPKCols, String baseTableName, boolean formTableList) {
      Map data = new HashMap();
      int selectColumnsSize = selectColumns.size();
      int[] columnTypes = new int[selectColumnsSize];
      String[] colTypes = new String[selectColumnsSize];
      Class[] columnClasses = new Class[selectColumnsSize];
      List keyColumnsList = new ArrayList();
      List keyColumnIndicesList = new ArrayList();
      List dominantTableKeyIndices = new ArrayList();
      List dominantKeyColumnNames = new ArrayList();
      int indexLocator = 0;

      for (int i = 0; i < selectColumnsSize; i++) {
         Column selectColumn = (Column)selectColumns.get(i);
         OUT.log(Level.FINER, " selectColumn : {0}", selectColumn);
         String tableAlias = selectColumn.getTableAlias();
         OUT.log(Level.FINER, " tableAlias : {0}", tableAlias);
         String columnName = selectColumn.getColumnName();
         OUT.log(Level.FINER, " columnName : {0}", columnName);
         columnTypes[i] = selectColumn.getType();
         colTypes[i] = selectColumn.getDataType();
         OUT.log(Level.FINER, " columnType : {0}", new Integer(columnTypes[i]));
         columnClasses[i] = this.getClassForType(columnTypes[i]);
         OUT.log(Level.FINER, " columnClass : {0}", columnClasses[i]);
         List keyColumnNamesList = (List)tableAliasToPKCols.get(tableAlias);
         if (keyColumnNamesList == null) {
            OUT.log(Level.FINER, " keyColumns not found for column : {0}. Ignoring to be functional column.", selectColumn);
         } else if (keyColumnNamesList.contains(columnName)) {
            OUT.finer(" keyColumnNamesList.contains(columnName)");
            keyColumnsList.add(selectColumn);
            keyColumnIndicesList.add(new Integer(i));
            if (formTableList && tableAlias.equals(baseTableName)) {
               dominantTableKeyIndices.add(new Integer(indexLocator));
               dominantKeyColumnNames.add(columnName);
            }

            indexLocator++;
         }
      }

      OUT.log(Level.FINER, " keyColumnsList : {0}", keyColumnsList);
      OUT.log(Level.FINER, " keyColumnIndicesList : {0}", keyColumnIndicesList);
      data.put("keyColumnsList", keyColumnsList);
      data.put("keyColumnIndicesList", keyColumnIndicesList);
      data.put("dominantTableKeyIndices", dominantTableKeyIndices);
      OUT.log(Level.FINER, "DTKI obtained from the list of keys --- > {0}", dominantTableKeyIndices);
      data.put("dominantKeyColumnNames", dominantKeyColumnNames);
      data.put("columnClassesList", Arrays.asList(columnClasses));
      data.put("columnSQLTypes", columnTypes);
      data.put("colSQLTypes", colTypes);
      OUT.log(Level.FINER, "Displaying DTKI before adding it to the keysList --->{0}", dominantTableKeyIndices);
      return data;
   }

   private List getKeysValueList(
      int[] keyColumnIndices, List dominantTableKeyIndices, DataSet ds, int numberOfKeyColumns, int selectColumnsSize, boolean formTableList
   ) throws CustomViewException {
      OUT.log(Level.FINER, "Displaying the DTKI obtained as input to the getKeysValueList method -> {0}", dominantTableKeyIndices);
      Vector keys = new Vector();
      Vector tableContents = new Vector();
      Hashtable keyColVsValues = new Hashtable();
      List keysValueList = new ArrayList();

      try {
         int columnCount = selectColumnsSize;

         for (int i = 0; formTableList && i < dominantTableKeyIndices.size(); i++) {
            keyColVsValues.put(dominantTableKeyIndices.get(i), new ArrayList());
         }

         for (int i = 0; ds.next(); i++) {
            Vector row = new Vector();

            for (int j = 0; j < columnCount; j++) {
               row.addElement(ds.getValue(j + 1));
            }

            OUT.log(Level.FINER, "adding row[{0}] : {1}", new Object[]{new Integer(i), row});
            Vector keyForRow = new Vector();

            for (int j = 0; j < numberOfKeyColumns; j++) {
               keyForRow.add(ds.getValue(keyColumnIndices[j] + 1));
            }

            if (formTableList) {
               int dSize = dominantTableKeyIndices.size();

               for (int d = 0; d < dSize; d++) {
                  int elementID = (Integer)dominantTableKeyIndices.get(d);
                  List keyList = (List)keyColVsValues.get(new Integer(elementID));
                  keyList.add(keyForRow.elementAt(elementID));
               }
            }

            OUT.log(Level.FINER, "adding keyForRow[{0}] : {1}", new Object[]{new Integer(i), keyForRow});
            tableContents.addElement(new CVTableModelRow(row, keyForRow));
            keys.addElement(keyForRow);
         }
      } catch (SQLException var19) {
         throw new CustomViewException("SQLException occured when working on the DataSet", var19);
      }

      keysValueList.add(keys);
      keysValueList.add(tableContents);
      OUT.log(Level.FINER, "DISPLAYING keyColVsValues before adding to keysList list : {0}", keyColVsValues);
      keysValueList.add(keyColVsValues);
      return keysValueList;
   }

   private Class[] getColumnClassesFromList(List columnClassesList) {
      int columnClassesSize = columnClassesList.size();
      Class[] columnClasses = new Class[columnClassesSize];

      for (int i = 0; i < columnClassesSize; i++) {
         columnClasses[i] = (Class)columnClassesList.get(i);
      }

      return columnClasses;
   }

   private void tempMeth() {
   }

   private void fillTableList(
      List tableContents, List dominantTableKeyIndices, List dominantKeyColumnNames, Hashtable keyColVsValues, int keyListSize, String pidxTableName
   ) throws CustomViewException {
      try {
         SelectQuery selectQueryForFetchingTablesList = this.getSelectQueryToFindTablesList(pidxTableName);
         OUT.log(Level.FINER, "keyColsVsValues list obtained as input to the getTableListDO method -> {0}", keyColVsValues);
         Criteria tableListCriteria = null;
         int indicesListSize = dominantTableKeyIndices.size();
         List criteriaList = new ArrayList();
         tableListCriteria = new Criteria(
            Column.getColumn(pidxTableName, (String)dominantKeyColumnNames.get(0)), ((List)keyColVsValues.get(dominantTableKeyIndices.get(0))).get(0), 0
         );

         for (int y = 1; y < indicesListSize; y++) {
            String dominantKeyColumnName = (String)dominantKeyColumnNames.get(y);
            OUT.log(Level.FINER, "aaa DomTableKeyColName -> {0}", dominantKeyColumnName);
            List keyValuesList = (List)keyColVsValues.get(dominantTableKeyIndices.get(y));
            OUT.log(Level.FINER, "bbb keyValuesList -> {0}", keyValuesList);
            Object keyValue = keyValuesList.get(0);
            OUT.log(Level.FINER, "ccc keyValue -> {0}", keyValue);
            tableListCriteria.and(
               new Criteria(
                  Column.getColumn(pidxTableName, (String)dominantKeyColumnNames.get(y)), ((List)keyColVsValues.get(dominantTableKeyIndices.get(y))).get(0), 0
               )
            );
         }

         OUT.log(Level.FINEST, "criteria[0] : {0}", tableListCriteria);
         criteriaList.add(tableListCriteria);

         for (int r = 1; r < keyListSize; r++) {
            Criteria c = new Criteria(
               Column.getColumn(pidxTableName, (String)dominantKeyColumnNames.get(0)), ((List)keyColVsValues.get(dominantTableKeyIndices.get(0))).get(r), 0
            );

            for (int z = 1; z < dominantTableKeyIndices.size(); z++) {
               String keyColumnName = (String)dominantKeyColumnNames.get(z);
               Object keyValue = ((List)keyColVsValues.get(dominantTableKeyIndices.get(z))).get(r);
               c = c.and(new Criteria(Column.getColumn(pidxTableName, keyColumnName), keyValue, 0));
            }

            OUT.log(Level.FINEST, "criteria[{0}] : {1}", new Object[]{new Integer(r), c});
            criteriaList.add(c);
            tableListCriteria = tableListCriteria.or(c);
         }

         selectQueryForFetchingTablesList.setCriteria(tableListCriteria);

         for (int z = 0; z < dominantTableKeyIndices.size(); z++) {
            Column groupByCol = Column.getColumn(pidxTableName, (String)dominantKeyColumnNames.get(z));
            selectQueryForFetchingTablesList.addSelectColumn(groupByCol);
         }

         DataObject tableListDataObject = null;
         tableListDataObject = DataAccess.get(selectQueryForFetchingTablesList);
         OUT.log(Level.FINEST, "tableListDataObject : {0}", tableListDataObject);
         int criteriaListSize = criteriaList.size();

         for (int i = 0; i < criteriaListSize; i++) {
            Iterator iter = tableListDataObject.getRows(pidxTableName, (Criteria)criteriaList.get(i));
            List tableList = new ArrayList();

            while (iter.hasNext()) {
               Row row = (Row)iter.next();
               String tableName = (String)row.get("TABLE_NAME");
               tableList.add(tableName);
            }

            OUT.log(Level.FINEST, "tableList[{0}] : {1}", new Object[]{new Integer(i), tableList});
            CVTableModelRow row = (CVTableModelRow)tableContents.get(i);
            row.setTableList(tableList);
         }
      } catch (DataAccessException var18) {
         throw new CustomViewException(var18);
      }
   }

   Object getContext() throws CustomViewException {
      try {
         return RelationalAPI.getInstance().getConnection();
      } catch (SQLException var2) {
         throw new CustomViewException(var2.getMessage(), var2);
      }
   }

   private boolean hasAggregateFunction(SelectQuery selectQuery) {
      List selectColumnList = selectQuery.getSelectColumns();
      int size = selectColumnList.size();

      for (int i = 0; i < size; i++) {
         Column sc = (Column)selectColumnList.get(i);
         int function = sc.getFunction();
         if (function != 0 && function != 1) {
            return true;
         }
      }

      return false;
   }

   private long getTotalCount(SelectQuery selectQuery) throws CustomViewException {
      List groupByColumns = selectQuery.getGroupByColumns();
      if ((groupByColumns == null || groupByColumns.size() <= 0) && selectQuery.getGroupByClause() == null && !selectQuery.isDistinct()) {
         if (this.hasAggregateFunction(selectQuery)) {
            return 1L;
         } else {
            long total = 0L;
            SelectQuery selectQueryForTotal = this.getSelectQueryForTotal(selectQuery);
            Object conn = null;
            DataSet ds = null;

            try {
               conn = this.getContext();
               ds = this.execute(selectQueryForTotal, conn);

               while (ds.next()) {
                  total += ds.getValue(1, -5);
               }
            } catch (QueryConstructionException var13) {
               throw new CustomViewException("Exception occured during QueryConstruction, Query is \"" + selectQueryForTotal + "\"", var13);
            } catch (SQLException var14) {
               throw new CustomViewException("Exception occured when executing query, Query is \"" + selectQueryForTotal + "\"", var14);
            } finally {
               this.cleanup(ds, conn);
            }

            return total;
         }
      } else {
         OUT.log(Level.FINEST, "group by columns found, invoking getTotalIneffiently");
         return this.getTotalIneffiently(selectQuery);
      }
   }

   private int getTotalIneffiently(SelectQuery orgSq) throws CustomViewException {
      SelectQuery sq = (SelectQuery)((SelectQueryImpl)orgSq).clone();
      sq.setRange(null);
      List<SortColumn> sortColumns = sq.getSortColumns();
      if (sortColumns != null && !sortColumns.isEmpty()) {
         for (SortColumn sortColumn : sortColumns) {
            sq.removeSortColumn(sortColumn);
         }
      }

      try {
         sq = (SelectQuery)RelationalAPI.getInstance().getModifiedQuery(sq);
      } catch (QueryConstructionException var18) {
         var18.printStackTrace();
      }

      String aliasName = "column";
      List<Column> selectColumnList = sq.getSelectColumns();
      int columnIndex = 1;

      for (Column selectColumn : selectColumnList) {
         Column columnToBeReplaced = (Column)selectColumn.clone();
         columnToBeReplaced.setColumnAlias(aliasName + columnIndex);
         sq.removeSelectColumn(selectColumn);
         sq.addSelectColumn(columnToBeReplaced);
         columnIndex++;
      }

      Column count = Column.getColumn(null, "*").count();
      count.setColumnAlias("count");
      SelectQuery outerQuery = new SelectQueryImpl(new DerivedTable("INNER_QUERY", sq));
      outerQuery.addSelectColumn(count);
      DataSet ds = null;
      int total = 0;
      Object conn = null;

      try {
         conn = this.getContext();
         OUT.fine("count query for the customView ::" + RelationalAPI.getInstance().getSelectSQL(outerQuery));
         ds = this.execute(outerQuery, conn);
         if (ds.next()) {
            total = (Integer)ds.getValue(1, 4);
         }
      } catch (QueryConstructionException var19) {
         throw new CustomViewException("Exception occured during QueryConstruction, Query is \"" + sq + "\"", var19);
      } catch (SQLException var20) {
         throw new CustomViewException("Exception occured when executing query, Query is \"" + sq + "\"", var20);
      } finally {
         this.cleanup(ds, conn);
      }

      OUT.log(Level.FINEST, "returning total as {0}", total);
      return total;
   }

   DataSet execute(SelectQuery sql, Object conn) throws CustomViewException, QueryConstructionException {
      try {
         return RelationalAPI.getInstance().executeQuery(sql, (Connection)conn);
      } catch (SQLException var5) {
         CustomViewException cusExp = new CustomViewException(var5.getMessage(), var5);
         throw cusExp;
      }
   }

   private TableModelData getModelData(SelectQuery selectQuery, String baseTableName, String pidxTableName, long oldTotal) throws CustomViewException {
      OUT.entering("TableModelCoreServiceProvider", "getModel", new Object[]{selectQuery});
      OUT.log(Level.FINER, " Inside getModelData {0}", selectQuery);
      TableModelData modelData = null;
      long total = this.checkRangeBasedOnTotal(selectQuery, oldTotal);
      HashMap tableAliasToPKCols = this.getTableAliasToPKColsMapping(selectQuery);
      Object conn = null;
      DataSet ds = null;

      TableModelData qce;
      try {
         conn = this.getContext();
         OUT.log(Level.FINER, "conn : {0}", conn);
         ds = this.execute(selectQuery, conn);
         OUT.log(Level.FINER, "DataSet : {0}", ds);
         modelData = this.constructTableModelData(ds, selectQuery, tableAliasToPKCols, baseTableName, pidxTableName, total);
         OUT.finer("Returning modelData....");
         qce = modelData;
      } catch (QueryConstructionException var16) {
         throw new CustomViewException("Exception occured during QueryConstruction, Query is \"" + selectQuery + "\"", var16);
      } finally {
         this.cleanup(ds, conn);
      }

      return qce;
   }

   public void fetchTotalCount(boolean fetchStatus) {
      this.processTotalCount = fetchStatus;
   }

   private TableModelData constructTableModelData(
      DataSet ds, SelectQuery selectQuery, Map tableAliasToPKCols, String baseTableName, String pidxTableName, long total
   ) throws CustomViewException {
      List selectColumns = selectQuery.getSelectColumns();
      boolean formTableList = pidxTableName != null;
      Map data = this.getData(selectColumns, tableAliasToPKCols, baseTableName, formTableList);
      List keyColumnsList = (List)data.get("keyColumnsList");
      List keyColumnIndicesList = (List)data.get("keyColumnIndicesList");
      List columnClassesList = (List)data.get("columnClassesList");
      Class[] columnClasses = this.getColumnClassesFromList(columnClassesList);
      int[] columnTypes = (int[])data.get("columnSQLTypes");
      String[] colTypes = (String[])data.get("colSQLTypes");
      int numberOfKeyColumns = keyColumnsList.size();
      int[] keyColumnIndices = new int[numberOfKeyColumns];

      for (int i = 0; i < numberOfKeyColumns; i++) {
         keyColumnIndices[i] = (Integer)keyColumnIndicesList.get(i);
      }

      List dominantTableKeyIndices = null;
      List dominantKeyColumnNames = null;
      if (formTableList) {
         dominantTableKeyIndices = (List)data.get("dominantTableKeyIndices");
         OUT.log(Level.FINER, "DTKI obtained from the list of keys --- > {0}", dominantTableKeyIndices);
         dominantKeyColumnNames = (List)data.get("dominantKeyColumnNames");
      }

      List keysValueList = this.getKeysValueList(keyColumnIndices, dominantTableKeyIndices, ds, numberOfKeyColumns, selectColumns.size(), formTableList);
      Vector keys = (Vector)keysValueList.get(0);
      Vector tableContents = (Vector)keysValueList.get(1);
      int tableContentsSize = tableContents.size();
      if (formTableList && tableContentsSize > 0 && this.queryPIDX) {
         Hashtable keyColVsValues = (Hashtable)keysValueList.get(2);
         OUT.log(Level.FINER, "Got the hashTable keyValuesVsValues as follows : {0}", keyColVsValues);
         int keyListSize = keys.size();
         this.fillTableList(tableContents, dominantTableKeyIndices, dominantKeyColumnNames, keyColVsValues, keyListSize, pidxTableName);
      }

      TableModelData modelData = new TableModelData(tableContents);
      modelData.setKeys(keys);
      modelData.setKeyColumns(keyColumnsList);
      modelData.setKeyColumnIndices(keyColumnIndices);
      modelData.setColumnClasses(columnClasses);
      modelData.setColumnSQLTypes(columnTypes);
      modelData.setColSQLTypes(colTypes);
      int startIndex = selectQuery.getRange().getStartIndex();
      if (startIndex == 1 && tableContentsSize == 0) {
         startIndex = 0;
      }

      OUT.log(Level.FINER, "startIndex : {0}", new Integer(startIndex));
      OUT.log(Level.FINER, "total      : {0}", new Long(total));
      modelData.setStartIndex(startIndex);
      modelData.setTotal(total);
      int endIndex = startIndex + tableContentsSize - 1;
      endIndex = Math.max(endIndex, 0);
      modelData.setEndIndex(endIndex);
      return modelData;
   }

   protected SelectQuery getSelectQueryForTotal(SelectQuery selectQuery) {
      List tables = selectQuery.getTableList();
      List joins = selectQuery.getJoins();
      List groupByColumns = selectQuery.getGroupByColumns();
      Criteria criteria = selectQuery.getCriteria();
      Table baseTable = (Table)tables.remove(0);
      List selectColumns = selectQuery.getSelectColumns();
      SelectQuery var15 = new SelectQueryImpl(baseTable);
      int size = tables.size();

      for (int i = 0; i < size; i++) {
         Join join = (Join)joins.get(i);
         var15.addJoin(join);
      }

      var15.addGroupByColumns(groupByColumns);
      var15.setCriteria(criteria);
      Column pkColumn = Column.getColumn(null, "*");
      Column countStar = pkColumn.count();
      int s = selectColumns.size();

      for (int j = 0; j < s; j++) {
         Column sc = (Column)selectColumns.get(j);
         if (sc.getFunction() == 1) {
            countStar = sc.count();
         }
      }

      var15.addSelectColumn(countStar);
      return var15;
   }

   private Class getClassForType(int type) {
      switch (type) {
         case -5:
            return Long.class;
         case -4:
         case -3:
         case -2:
         case -1:
         case 0:
         case 1:
         case 2:
         case 5:
         case 7:
         case 9:
         case 10:
         case 11:
         case 13:
         case 14:
         case 15:
         default:
            return String.class;
         case 3:
            return BigDecimal.class;
         case 4:
            return Integer.class;
         case 6:
            return Float.class;
         case 8:
            return Double.class;
         case 12:
            return String.class;
         case 16:
            return Boolean.class;
      }
   }

   protected void cleanup(DataSet ds, Object conn) {
      OUT.log(Level.FINER, " cleanup({0}, {1})", new Object[]{ds, conn});
      if (ds != null) {
         try {
            OUT.log(Level.FINER, " closing {0}", ds);
            ds.close();
            OUT.log(Level.FINER, " closed {0}", ds);
         } catch (SQLException var5) {
            OUT.log(Level.SEVERE, "Exception when cleaning up resources : {0}", (Throwable)var5);
         }
      }

      if (conn != null) {
         try {
            OUT.log(Level.FINER, " closing {0}", conn);
            ((Connection)conn).close();
            OUT.log(Level.FINER, " closed {0}", conn);
         } catch (SQLException var4) {
            OUT.log(Level.SEVERE, "Exception when cleaning up resources : {0}", (Throwable)var4);
         }
      }
   }
}
