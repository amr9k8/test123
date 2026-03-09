package com.adventnet.ds.query;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.ds.query.util.TypeUtil;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.internal.AppResources;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SelectQueryImpl implements SelectQuery {
   private transient SelectQueryImpl.PreparedStatementSQL psSQLs = null;
   private transient boolean immutable = false;
   private ArrayList<Column> selectColumns = new ArrayList<>();
   private transient ArrayList removeColumns = null;
   private Criteria criteria;
   private Range range;
   private ArrayList<SortColumn> sortColumns = new ArrayList<>();
   private ArrayList groupByColumns = new ArrayList();
   private GroupByClause groupByClause;
   private ArrayList<Table> tableList = new ArrayList<>();
   private ArrayList<Join> joins = new ArrayList<>();
   private boolean lockState;
   private boolean isDistinct = false;
   private int derivedObjectsCount = 0;
   private List<DerivedTable> derivedTables = new ArrayList<>(1);
   private List<CommonTableExpression> commonTableExpressions = new ArrayList<>(1);
   private List<DerivedColumn> derivedColumns = new ArrayList<>(1);
   private SelectQuery parentQuery = null;
   private boolean isParallel = false;
   private int parallelWorkers = -1;
   private transient boolean isCached = false;
   static final int NOT_SET = 0;
   static final int INITIATED = 1;
   static final int SET = 2;
   int isProcessed = 0;
   protected Map<Table, List<IndexHintClause>> indexHintMap = null;
   private boolean isSubQuery = false;
   private int hashCode = -1;

   protected SelectQueryImpl() {
   }

   public SelectQueryImpl(Table table) {
      if (table instanceof DerivedTable) {
         this.derivedObjectsCount++;
         this.derivedTables.add((DerivedTable)table);
      }

      if (table instanceof CommonTableExpression) {
         this.commonTableExpressions.add((CommonTableExpression)table);
      }

      this.tableList.add(table);
   }

   private void validateIndexHint(Table table, IndexHintClause idxHint) {
      SelectQuery.Clause forClause = idxHint.getIndexHintFor();
      if (table instanceof DerivedTable) {
         throw new IllegalArgumentException("Index Hint can be given only for Table instance not for DerviedTable.");
      } else if (forClause != null
         && forClause != SelectQuery.Clause.JOIN
         && forClause != SelectQuery.Clause.GROUPBY
         && forClause != SelectQuery.Clause.ORDERBY) {
         throw new IllegalArgumentException("Index Hint can have JOIN or GROUPBY or ORDERBY as for clause.");
      } else {
         List<IndexHintClause> idxHintList = this.indexHintMap.get(table);
         if (idxHintList != null) {
            for (int i = 0; i < idxHintList.size(); i++) {
               if (idxHint.equals(idxHintList.get(i))) {
                  throw new IllegalArgumentException(
                     "Already an IndexHint Clause has been added for the table : " + table.getTableName() + " index hint:: " + idxHint
                  );
               }
            }
         }
      }
   }

   private void checkImmutable() {
      if (this.immutable) {
         throw new UnsupportedOperationException(
            "Trying to change the SelectQuery that is made immutable because of PreparedStement constants. It is not allowed."
         );
      }
   }

   @Override
   public void addIndexHint(Table table, IndexHintClause idxHint) {
      this.checkImmutable();
      if (idxHint != null) {
         if (this.indexHintMap == null) {
            this.indexHintMap = new HashMap<>();
         }

         this.validateIndexHint(table, idxHint);
         List<IndexHintClause> idxHintList = this.indexHintMap.get(table);
         if (idxHintList == null) {
            idxHintList = new ArrayList<>();
            this.indexHintMap.put(table, idxHintList);
         }

         idxHintList.add(idxHint);
      }
   }

   @Override
   public void addIndexHint(Table table, List<IndexHintClause> idxHint) {
      this.checkImmutable();
      if (idxHint != null) {
         for (int i = 0; i < idxHint.size(); i++) {
            this.addIndexHint(table, idxHint.get(i));
         }
      }
   }

   @Override
   public Map<Table, List<IndexHintClause>> getIndexHintMap() {
      return this.indexHintMap;
   }

   @Override
   public List<IndexHintClause> getIndexHint(Table table) {
      return this.indexHintMap == null ? null : this.indexHintMap.get(table);
   }

   @Override
   public List<IndexHintClause> removeIndexHint(Table table) {
      this.checkImmutable();
      return this.indexHintMap == null ? null : this.indexHintMap.remove(table);
   }

   @Override
   public boolean removeIndexHint(Table table, IndexHintClause idxHint) {
      this.checkImmutable();
      if (this.indexHintMap == null) {
         return false;
      } else {
         List<IndexHintClause> indexHintClauses = this.indexHintMap.get(table);
         return indexHintClauses != null ? indexHintClauses.remove(idxHint) : false;
      }
   }

   public void markAsSubQuery() {
      this.isSubQuery = true;
   }

   public void clearSubQueryFlag() {
      this.isSubQuery = false;
   }

   public boolean isSubQuery() {
      return this.isSubQuery;
   }

   @Override
   public List<Column> getSelectColumns() {
      return new ArrayList<>(this.selectColumns);
   }

   @Override
   public void addSelectColumn(Column column) {
      this.checkImmutable();
      this.selectColumns.add(column);
      this.setParentQueryForDerivedColumn(column, false);
      this.isProcessed = 0;
   }

   @Override
   public void addSelectColumn(Column column, int index) {
      this.checkImmutable();
      this.selectColumns.add(index, column);
      this.setParentQueryForDerivedColumn(column, false);
      this.isProcessed = 0;
   }

   private void setParentQueryForDerivedColumn(Column column, boolean isRemove) {
      if (column != null) {
         if (column instanceof DerivedColumn) {
            DerivedColumn dc = (DerivedColumn)column;
            SelectQuery query = (SelectQuery)dc.getSubQuery();
            if (isRemove) {
               this.derivedObjectsCount--;
               this.derivedColumns.remove(column);
            } else {
               query.setParent(this);
               if (!this.derivedColumns.contains(column)) {
                  this.derivedObjectsCount++;
                  this.derivedColumns.add((DerivedColumn)column);
               }
            }
         } else if (column instanceof Function) {
            Function function = (Function)column;

            for (Object arg : function.getFunctionArguments()) {
               if (arg instanceof Criteria) {
                  this.setParentQuery((Criteria)arg, isRemove);
               } else if (arg instanceof Column) {
                  this.setParentQueryForDerivedColumn((Column)arg, isRemove);
               }
            }
         } else if (column instanceof Operation) {
            Operation operation = (Operation)column;
            if (operation.getLHSArgument() instanceof Column) {
               this.setParentQueryForDerivedColumn((Column)operation.getLHSArgument(), isRemove);
            }

            if (operation.getRHSArgument() instanceof Column) {
               this.setParentQueryForDerivedColumn((Column)operation.getRHSArgument(), isRemove);
            }
         } else if (column instanceof CaseExpression) {
            CaseExpression ce = (CaseExpression)column;

            for (CaseExpression.WhenExpr we : ce.getWhenExpressions()) {
               if (we.getExpr() instanceof Criteria) {
                  this.setParentQuery((Criteria)we.getExpr(), isRemove);
               } else if (we.getExpr() instanceof Column) {
                  Column modifiedColumn = (Column)we.getExpr();
                  this.setParentQueryForDerivedColumn(modifiedColumn, isRemove);
               }

               if (we.getValue() instanceof Column) {
                  Column modifiedColumn = (Column)we.getValue();
                  this.setParentQueryForDerivedColumn(modifiedColumn, isRemove);
               }
            }

            if (ce.getElseVal() != null && ce.getElseVal() instanceof Column) {
               Column modifiedColumn = (Column)ce.getElseVal();
               this.setParentQueryForDerivedColumn(modifiedColumn, isRemove);
            }
         } else if (column.getColumn() != null) {
            this.setParentQueryForDerivedColumn(column.getColumn(), isRemove);
         }
      }
   }

   @Override
   public boolean removeSelectColumn(Column column) {
      this.checkImmutable();
      this.isProcessed = 0;
      if (AppResources.PROCESS_REMOVE_COLUMN_INSTANTLY.equalsIgnoreCase("false")) {
         if (this.removeColumns == null) {
            this.removeColumns = new ArrayList();
         }

         this.removeColumns.add(column);
         return true;
      } else {
         this.setParentQueryForDerivedColumn(column, true);
         return this.selectColumns.remove(column);
      }
   }

   @Override
   public void processRemoveColumns() {
      if (this.removeColumns != null && !this.removeColumns.isEmpty()) {
         ArrayList<Integer> numList = new ArrayList<>();

         for (Object col : this.removeColumns) {
            if (col instanceof Integer) {
               numList.add((Integer)col);
            }
         }

         this.removeColumns.removeAll(numList);
         Collections.sort(numList, Collections.reverseOrder());

         for (int obj : numList) {
            Object column = this.selectColumns.remove(obj);
            this.setParentQueryForDerivedColumn((Column)column, true);
         }

         for (Object column : this.removeColumns) {
            this.setParentQueryForDerivedColumn((Column)column, true);
            this.selectColumns.remove(column);
         }

         this.removeColumns = null;
         ArrayList<Integer> var5 = null;
      }
   }

   @Override
   public Column removeSelectColumn(int colIndex) {
      this.checkImmutable();
      this.isProcessed = 0;
      if (AppResources.PROCESS_REMOVE_COLUMN_INSTANTLY.equalsIgnoreCase("false")) {
         if (this.removeColumns == null) {
            this.removeColumns = new ArrayList();
         }

         this.removeColumns.add(colIndex);
         return this.selectColumns.get(colIndex);
      } else {
         Object column = this.selectColumns.remove(colIndex);
         this.setParentQueryForDerivedColumn((Column)column, true);
         return (Column)column;
      }
   }

   @Override
   public void addSelectColumns(List<Column> columns) {
      this.checkImmutable();
      this.selectColumns.addAll(columns);

      for (Column column : columns) {
         this.setParentQueryForDerivedColumn(column, false);
      }

      this.isProcessed = 0;
   }

   @Override
   public void addSelectColumns(List<Column> columns, int index) {
      this.checkImmutable();
      this.selectColumns.addAll(index, columns);

      for (Column column : columns) {
         this.setParentQueryForDerivedColumn(column, false);
      }

      this.isProcessed = 0;
   }

   @Override
   public Criteria getCriteria() {
      return this.criteria;
   }

   @Override
   public void setCriteria(Criteria criteria) {
      this.checkImmutable();
      this.criteria = criteria;
      if (null != criteria) {
         this.setParentQuery(this.criteria, false);
      }

      this.isProcessed = 0;
   }

   @Override
   public Range getRange() {
      return this.range;
   }

   @Override
   public void setRange(Range range) {
      this.checkImmutable();
      this.range = range;
   }

   @Override
   public List getGroupByColumns() {
      return (List)this.groupByColumns.clone();
   }

   @Override
   public void addGroupByColumn(Column column) {
      this.checkImmutable();
      this.groupByColumns.add(column);
      this.setParentQueryForDerivedColumn(column, false);
      this.isProcessed = 0;
   }

   @Override
   public void addGroupByColumn(Column groupByColumn, int index) {
      this.checkImmutable();
      this.groupByColumns.add(index, groupByColumn);
      this.setParentQueryForDerivedColumn(groupByColumn, false);
      this.isProcessed = 0;
   }

   @Override
   public boolean removeGroupByColumn(Column groupByColumn) {
      this.checkImmutable();
      this.isProcessed = 0;
      this.setParentQueryForDerivedColumn(groupByColumn, true);
      return this.groupByColumns.remove(groupByColumn);
   }

   @Override
   public Column removeGroupByColumn(int groupIndex) {
      this.checkImmutable();
      this.isProcessed = 0;
      Column column = (Column)this.groupByColumns.remove(groupIndex);
      this.setParentQueryForDerivedColumn(column, true);
      return column;
   }

   @Override
   public void addGroupByColumns(List groupByColumns) {
      this.checkImmutable();
      this.groupByColumns.addAll(groupByColumns);

      for (Object column : groupByColumns) {
         if (column instanceof GroupByColumn) {
            this.setParentQueryForDerivedColumn(((GroupByColumn)column).getGroupByColumn(), false);
         } else if (column instanceof Column) {
            this.setParentQueryForDerivedColumn((Column)column, false);
         }
      }

      this.isProcessed = 0;
   }

   @Override
   public void addGroupByColumns(List groupByColumns, int index) {
      this.checkImmutable();
      this.groupByColumns.addAll(index, groupByColumns);

      for (Object column : groupByColumns) {
         if (column instanceof GroupByColumn) {
            this.setParentQueryForDerivedColumn(((GroupByColumn)column).getGroupByColumn(), false);
         } else if (column instanceof Column) {
            this.setParentQueryForDerivedColumn((Column)column, false);
         }
      }

      this.isProcessed = 0;
   }

   @Override
   public GroupByClause getGroupByClause() {
      return this.groupByClause;
   }

   @Override
   public void setGroupByClause(GroupByClause newGroupByClause) {
      this.checkImmutable();
      this.groupByClause = newGroupByClause;
      if (newGroupByClause != null) {
         for (Object column : newGroupByClause.getGroupByColumns()) {
            if (column instanceof GroupByColumn) {
               this.setParentQueryForDerivedColumn(((GroupByColumn)column).getGroupByColumn(), false);
            } else if (column instanceof Column) {
               this.setParentQueryForDerivedColumn((Column)column, false);
            }
         }

         Criteria havingCri = newGroupByClause.getCriteriaForHavingClause();
         this.setParentQuery(havingCri, false);
      }

      this.isProcessed = 0;
   }

   private boolean isSortColumAlreadyAdded(SortColumn sortColumn) {
      Column column = sortColumn.getColumn();
      if (column.getColumnName() != null) {
         column.getColumnName();
      } else {
         column.getColumnAlias();
      }

      String tableName = column.getTableAlias();

      for (SortColumn sc : this.sortColumns) {
         Column actualColumn = sc.getColumn();
         if (sc.equals(sortColumn)) {
            return true;
         }

         if (column.equals(actualColumn)) {
            return true;
         }
      }

      return false;
   }

   @Override
   public void addSortColumn(SortColumn sortColumn) {
      this.checkImmutable();
      if (!this.isSortColumAlreadyAdded(sortColumn)) {
         this.sortColumns.add(sortColumn);
      }

      if (sortColumn != null) {
         this.setParentQueryForDerivedColumn(sortColumn.getColumn(), false);
      }

      this.isProcessed = 0;
   }

   @Override
   public void addSortColumn(SortColumn sortColumn, int index) {
      this.checkImmutable();
      if (!this.isSortColumAlreadyAdded(sortColumn)) {
         this.sortColumns.add(index, sortColumn);
      }

      if (sortColumn != null) {
         this.setParentQueryForDerivedColumn(sortColumn.getColumn(), false);
      }

      this.isProcessed = 0;
   }

   @Override
   public boolean removeSortColumn(SortColumn sortColumn) {
      this.checkImmutable();
      this.isProcessed = 0;
      if (sortColumn != null) {
         this.setParentQueryForDerivedColumn(sortColumn.getColumn(), true);
      }

      return this.sortColumns.remove(sortColumn);
   }

   @Override
   public SortColumn removeSortColumn(int sortIndex) {
      this.checkImmutable();
      this.isProcessed = 0;
      SortColumn sortColumn = this.sortColumns.remove(sortIndex);
      if (sortColumn != null) {
         this.setParentQueryForDerivedColumn(sortColumn.getColumn(), true);
      }

      return sortColumn;
   }

   @Override
   public void addSortColumns(List<SortColumn> sortColumns) {
      this.checkImmutable();

      for (SortColumn column : sortColumns) {
         if (!this.isSortColumAlreadyAdded(column)) {
            this.sortColumns.add(column);
         }

         if (column != null) {
            this.setParentQueryForDerivedColumn(column.getColumn(), false);
         }
      }

      this.isProcessed = 0;
   }

   @Override
   public void addSortColumns(List<SortColumn> sortColumns, int index) {
      this.checkImmutable();

      for (SortColumn column : sortColumns) {
         if (!this.isSortColumAlreadyAdded(column)) {
            this.sortColumns.add(index, column);
            index++;
         }

         if (column != null) {
            this.setParentQueryForDerivedColumn(column.getColumn(), false);
         }
      }

      this.isProcessed = 0;
   }

   @Override
   public List<SortColumn> getSortColumns() {
      return new ArrayList<>(this.sortColumns);
   }

   @Override
   public List<Table> getTableList() {
      return new ArrayList<>(this.tableList);
   }

   @Override
   public String getTableNameForTableAlias(String tableAlias) {
      Table table = this.findTableByAlias(tableAlias);
      return table != null ? table.getTableName() : null;
   }

   private Table findTableByAlias(String tableAlias) {
      for (int i = 0; i < this.tableList.size(); i++) {
         Table table = this.tableList.get(i);
         if (table.getTableAlias().equals(tableAlias)) {
            return table;
         }
      }

      throw new IllegalArgumentException("Specified table alias haven't added into this object yet");
   }

   @Override
   public void addJoin(Join join) {
      this.checkImmutable();
      if (join != null) {
         if (!this.checkTable(join.getBaseTableAlias())) {
            throw new IllegalArgumentException(
               "Base table " + join.getBaseTableAlias() + " specified in this join [" + join + "]  is not already added to this query :: " + this
            );
         }

         if (this.checkTable(join.getReferencedTableAlias())) {
            throw new IllegalArgumentException(
               "Referenced table " + join.getReferencedTableAlias() + " is already specified in this query. So it can't be added again"
            );
         }

         Table referencedTable = join.getReferencedTable();
         Table toAddTable = new Table(join.getReferencedTableName(), join.getReferencedTableAlias());
         if (referencedTable instanceof DerivedTable) {
            this.derivedObjectsCount++;
            this.derivedTables.add((DerivedTable)referencedTable);
            toAddTable = new DerivedTable(referencedTable.getTableAlias(), ((DerivedTable)referencedTable).getSubQuery());
         }

         if (referencedTable instanceof CommonTableExpression) {
            this.commonTableExpressions.add((CommonTableExpression)referencedTable);
            CommonTableExpression cte = (CommonTableExpression)referencedTable;
            toAddTable = new CommonTableExpression(cte.getCTEName(), cte.getColumns(), cte.getQuery(), cte.isRecursion());
         }

         this.joins.add(join);
         this.tableList.add(toAddTable);
         if (join.getCriteria() != null) {
            this.setParentQuery(join.getCriteria(), false);
         }
      }

      this.isProcessed = 0;
   }

   private boolean checkTable(String tableAlias) {
      int size = this.tableList.size();

      for (int i = 0; i < size; i++) {
         if (tableAlias.equals(this.tableList.get(i).getTableAlias())) {
            return true;
         }
      }

      return false;
   }

   @Override
   public List<Join> getJoins() {
      return new ArrayList<>(this.joins);
   }

   protected void setBaseTable(Table table) {
      if (this.tableList.size() > 0) {
         throw new IllegalArgumentException("The base table has already been set. So, this can not be set.");
      } else {
         this.tableList.add(table);
      }
   }

   @Override
   public String toString() {
      StringBuffer buf = new StringBuffer();
      buf.append("SelectQuery Object:");
      buf.append("\n\tSelect columnNames=");
      buf.append(String.valueOf(this.selectColumns));
      buf.append("\n\tCriteria=");
      buf.append(String.valueOf(this.criteria));
      buf.append("\n\tNumber of Objects=");
      buf.append(this.range == null ? 0 : this.range.getNumberOfObjects());
      buf.append("\n\tStarting row=");
      buf.append(this.range == null ? 1 : this.range.getStartIndex());
      buf.append("\n\tOrder by columnNames=");
      buf.append(String.valueOf(this.sortColumns));
      if (!this.groupByColumns.isEmpty()) {
         buf.append("\n\tGroup by columns=");
         buf.append(String.valueOf(this.groupByColumns));
      } else if (this.groupByClause != null) {
         buf.append("\n\tGroup by clause=");
         buf.append(this.groupByClause);
      }

      buf.append("\n\tTable List=");
      buf.append(String.valueOf(this.tableList));
      buf.append("\n\tJoins= " + this.getJoinString());
      buf.append("\n\tSetLock= " + this.getLockStatus());
      buf.append("\n\tIsCached= ").append(this.isCached());
      return buf.toString();
   }

   private String getJoinString() {
      int joinsSize = this.joins.size();
      StringBuffer overAllJoinBuffer = new StringBuffer();

      for (int i = 0; i < joinsSize; i++) {
         if (i != 0) {
            overAllJoinBuffer.append(" , ");
         }

         overAllJoinBuffer.append(this.joins.get(i).toString());
      }

      return overAllJoinBuffer.toString();
   }

   @Override
   public Object clone() {
      SelectQueryImpl query = null;

      try {
         query = (SelectQueryImpl)super.clone();
      } catch (CloneNotSupportedException var15) {
         return null;
      }

      query.selectColumns = new ArrayList<>(this.selectColumns);
      if (this.removeColumns != null && AppResources.PROCESS_REMOVE_COLUMN_INSTANTLY.equalsIgnoreCase("false")) {
         query.removeColumns = new ArrayList(this.removeColumns);
      }

      if (this.criteria != null) {
         query.criteria = (Criteria)this.criteria.clone();
      }

      if (this.groupByClause != null) {
         query.groupByClause = (GroupByClause)this.groupByClause.clone();
      }

      if (this.range != null) {
         query.range = (Range)this.range.clone();
      }

      query.lockState = this.lockState;
      query.sortColumns = new ArrayList<>(this.sortColumns);
      query.groupByColumns = (ArrayList)this.groupByColumns.clone();
      if (PersistenceInitializer.onSAS()) {
         ArrayList<String> mainTableListNames = new ArrayList<>();

         for (Table curTable : (ArrayList)this.getTableList()) {
            mainTableListNames.add(curTable.getTableAlias());
         }

         ArrayList<Table> table = new ArrayList<>();
         ArrayList<Join> joinsList = new ArrayList<>();
         ArrayList<DerivedTable> dTableList = new ArrayList<>();
         ArrayList<String> tableAliases = new ArrayList<>();
         ArrayList<String> dTableListNames = new ArrayList<>();

         for (Join j : this.joins) {
            Join clonedJoin = (Join)j.clone();
            joinsList.add(clonedJoin);
            Table referencedTable = clonedJoin.getReferencedTable();
            Table baseTable = clonedJoin.getBaseTable();
            if (referencedTable instanceof DerivedTable) {
               dTableList.add((DerivedTable)referencedTable);
               dTableListNames.add(referencedTable.getTableName());
            }

            if (baseTable instanceof DerivedTable) {
               dTableList.add((DerivedTable)baseTable);
               dTableListNames.add(baseTable.getTableName());
            }

            if (!tableAliases.contains(baseTable.getTableAlias()) && mainTableListNames.contains(baseTable.getTableAlias())) {
               table.add(baseTable);
               tableAliases.add(baseTable.getTableAlias());
            }

            if (!tableAliases.contains(referencedTable.getTableAlias()) && mainTableListNames.contains(referencedTable.getTableAlias())) {
               table.add(referencedTable);
               tableAliases.add(referencedTable.getTableAlias());
            }
         }

         for (Object t : this.tableList) {
            Table tab = (Table)t;
            if (!tableAliases.contains(tab.getTableAlias())) {
               if (tab instanceof DerivedTable) {
                  if (!dTableListNames.contains(tab.getTableName())) {
                     DerivedTable derivedTableClone = (DerivedTable)tab.clone();
                     dTableList.add(derivedTableClone);
                     if (mainTableListNames.contains(derivedTableClone.getTableAlias())) {
                        table.add(derivedTableClone);
                        tableAliases.add(derivedTableClone.getTableAlias());
                        dTableListNames.add(derivedTableClone.getTableName());
                     }
                  }
               } else {
                  Table clone = (Table)tab.clone();
                  if (mainTableListNames.contains(clone.getTableAlias())) {
                     table.add(clone);
                     tableAliases.add(clone.getTableAlias());
                  }
               }
            }
         }

         for (DerivedTable dTable : this.derivedTables) {
            if (!dTableListNames.contains(dTable.getTableName())) {
               dTableList.add((DerivedTable)dTable.clone());
            }
         }

         query.tableList = table;
         query.derivedTables = dTableList;
         query.joins = joinsList;
      } else {
         query.tableList = new ArrayList<>(this.tableList);
         query.joins = new ArrayList<>(this.joins);
         query.derivedTables = new ArrayList<>(this.derivedTables);
      }

      query.commonTableExpressions = new ArrayList<>(this.commonTableExpressions);
      query.isDistinct = this.isDistinct;
      query.derivedObjectsCount = this.derivedObjectsCount;
      query.derivedColumns = new ArrayList<>(this.derivedColumns);
      query.isParallel = this.isParallel;
      query.parallelWorkers = this.parallelWorkers;
      query.isCached = this.isCached;
      query.isProcessed = 0;
      if (this.indexHintMap != null) {
         query.indexHintMap = new HashMap<>();

         for (Table key : this.indexHintMap.keySet()) {
            List<IndexHintClause> clonedList = new ArrayList<>();

            for (IndexHintClause ihc : this.indexHintMap.get(key)) {
               try {
                  clonedList.add((IndexHintClause)ihc.clone());
               } catch (CloneNotSupportedException var14) {
                  var14.printStackTrace();
                  return null;
               }
            }

            query.indexHintMap.put(key, clonedList);
         }
      }

      return query;
   }

   @Override
   public Object deepClone() {
      SelectQueryImpl query = null;

      try {
         query = (SelectQueryImpl)super.clone();
      } catch (CloneNotSupportedException var16) {
         return null;
      }

      ArrayList<Column> selList = new ArrayList<>();

      for (Column sel : this.selectColumns) {
         selList.add((Column)sel.clone());
      }

      query.selectColumns = selList;
      ArrayList remList = new ArrayList();
      if (this.removeColumns != null) {
         for (Object rem : this.removeColumns) {
            remList.add(((Column)rem).clone());
         }

         if (AppResources.PROCESS_REMOVE_COLUMN_INSTANTLY.equalsIgnoreCase("false")) {
            query.removeColumns = remList;
         }
      }

      if (this.criteria != null) {
         query.criteria = (Criteria)this.criteria.clone();
      }

      if (this.groupByClause != null) {
         query.groupByClause = (GroupByClause)this.groupByClause.clone();
      }

      if (this.range != null) {
         query.range = (Range)this.range.clone();
      }

      query.lockState = this.lockState;
      query.sortColumns = new ArrayList<>(this.sortColumns);
      ArrayList grpList = new ArrayList();

      for (Object grp : this.groupByColumns) {
         grpList.add(((Column)grp).clone());
      }

      query.groupByColumns = grpList;
      ArrayList<Table> tabList = new ArrayList<>();

      for (Table table : this.tableList) {
         tabList.add((Table)table.clone());
      }

      query.tableList = tabList;
      ArrayList<Join> joinList = new ArrayList<>();

      for (Join j : this.joins) {
         joinList.add((Join)j.clone());
      }

      query.joins = joinList;
      query.isDistinct = this.isDistinct;
      query.derivedObjectsCount = this.derivedObjectsCount;
      ArrayList<DerivedColumn> dColList = new ArrayList<>();

      for (DerivedColumn dCol : this.derivedColumns) {
         dColList.add((DerivedColumn)dCol.clone());
      }

      query.derivedColumns = dColList;
      ArrayList<DerivedTable> dTableList = new ArrayList<>();

      for (DerivedTable dTable : this.derivedTables) {
         dTableList.add((DerivedTable)dTable.deepClone());
      }

      query.derivedTables = dTableList;
      query.isParallel = this.isParallel;
      query.parallelWorkers = this.parallelWorkers;
      query.isCached = this.isCached;
      if (this.indexHintMap != null) {
         query.indexHintMap = new HashMap<>();

         for (Table key : this.indexHintMap.keySet()) {
            List<IndexHintClause> clonedList = new ArrayList<>();

            for (IndexHintClause ihc : this.indexHintMap.get(key)) {
               try {
                  clonedList.add((IndexHintClause)ihc.clone());
               } catch (CloneNotSupportedException var15) {
                  var15.printStackTrace();
                  return null;
               }
            }

            query.indexHintMap.put(key, clonedList);
         }
      }

      query.immutable = false;
      return query;
   }

   @Override
   public int hashCode() {
      if (this.hashCode == -1) {
         this.hashCode = this.hashCode(this.tableList)
            + this.hashCode(this.selectColumns)
            + this.hashCode(this.joins)
            + this.hashCode(this.criteria)
            + this.hashCode(this.groupByClause)
            + this.hashCode(this.sortColumns)
            + this.hashCode(this.range)
            + this.hashCode(this.groupByColumns);
      }

      return this.hashCode;
   }

   private int hashCode(Object obj) {
      return obj != null ? obj.hashCode() : 0;
   }

   @Override
   public boolean equals(Object object) {
      boolean compareSQEquals = AppResources.SQ_EQUALS_IGNORE_COLUMNORDER;
      if (object == null) {
         return false;
      } else if (this == object) {
         return true;
      } else if (!(object instanceof SelectQueryImpl)) {
         return false;
      } else {
         SelectQueryImpl passedSQ = (SelectQueryImpl)object;
         if (!QueryUtil.compareList(this.tableList, passedSQ.tableList, true)) {
            return false;
         } else if (!QueryUtil.compareList(this.selectColumns, passedSQ.selectColumns, compareSQEquals)) {
            return false;
         } else if (!QueryUtil.compareList(this.joins, passedSQ.joins, true)) {
            return false;
         } else if ((this.criteria != null || passedSQ.criteria == null) && (this.criteria == null || passedSQ.criteria != null)) {
            if (!this.equals(this.criteria, passedSQ.criteria)) {
               return false;
            } else if (!this.equals(this.groupByClause, passedSQ.groupByClause)) {
               return false;
            } else if ((this.getRange() != null || passedSQ.getRange() == null) && (this.getRange() == null || passedSQ.getRange() != null)) {
               if (this.getRange() != null && passedSQ.getRange() != null) {
                  if (this.getRange().getNumberOfObjects() != passedSQ.getRange().getNumberOfObjects()) {
                     return false;
                  }

                  if (this.getRange().getStartIndex() != passedSQ.getRange().getStartIndex()) {
                     return false;
                  }
               }

               return !QueryUtil.compareList(this.sortColumns, passedSQ.sortColumns, compareSQEquals)
                  ? false
                  : QueryUtil.compareList(this.groupByColumns, passedSQ.groupByColumns, compareSQEquals);
            } else {
               return false;
            }
         } else {
            return false;
         }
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
   public void setLock(boolean lockState) {
      this.lockState = lockState;
   }

   @Override
   public boolean getLockStatus() {
      return this.lockState;
   }

   @Override
   public boolean containsSubQuery() {
      return this.derivedObjectsCount > 0;
   }

   @Override
   public List<DerivedTable> getDerivedTables() {
      return this.derivedTables;
   }

   @Override
   public List<DerivedColumn> getDerivedColumns() {
      return this.derivedColumns;
   }

   @Override
   public boolean isDistinct() {
      return this.isDistinct;
   }

   @Override
   public void setDistinct(boolean isDistinct) {
      this.isDistinct = isDistinct;
   }

   @Override
   public void setParent(SelectQuery query) {
      this.parentQuery = query;
   }

   @Override
   public SelectQuery getParent() {
      return this.parentQuery;
   }

   private void setParentQuery(Criteria criteria, boolean isRemove) {
      if (null != criteria) {
         if (null == criteria.getLeftCriteria()) {
            if (criteria.getValue() instanceof Column) {
               this.setParentQueryForDerivedColumn((Column)criteria.getValue(), isRemove);
            }

            this.setParentQueryForDerivedColumn(criteria.getColumn(), isRemove);
         } else {
            this.setParentQuery(criteria.getLeftCriteria(), isRemove);
            this.setParentQuery(criteria.getRightCriteria(), isRemove);
         }
      }
   }

   @Override
   public void setParallelSelect(boolean isParallel, int workerThreads) {
      this.isParallel = isParallel;
      this.parallelWorkers = workerThreads;
   }

   @Override
   public boolean isParallelSelect() {
      return this.isParallel;
   }

   @Override
   public int getParallelWorkers() {
      return this.parallelWorkers;
   }

   @Override
   public void setCached(boolean isCached) {
      this.isCached = isCached;
   }

   @Override
   public boolean isCached() {
      return this.isCached;
   }

   @Override
   public Column getSelectColumn(int columnIndex) {
      if (columnIndex < this.selectColumns.size()) {
         return this.selectColumns.get(columnIndex);
      } else {
         throw new IllegalArgumentException(
            "Provided index [" + columnIndex + "] has exceeded the number of columns [" + this.selectColumns.size() + "] present"
         );
      }
   }

   @Override
   public void setProcessState(int state) {
      if (state == 0) {
         this.isProcessed = 0;
      }
   }

   @Override
   public void processDataType() {
      if (this.isProcessed == 0) {
         this.isProcessed = 1;
         List colList = this.getSelectColumns();
         List tableList = new ArrayList();
         if (null == this.getParent()) {
            tableList.addAll(this.getTableList());
         } else {
            for (SelectQuery queryRecurssion = this.getParent(); null != queryRecurssion; queryRecurssion = queryRecurssion.getParent()) {
               tableList.addAll(queryRecurssion.getTableList());
            }

            tableList.addAll(this.getTableList());
         }

         for (int i = 0; i < tableList.size(); i++) {
            Table selectTable = (Table)tableList.get(i);
            if (selectTable instanceof DerivedTable) {
               DerivedTable subQTable = (DerivedTable)selectTable;
               subQTable.getSubQuery().processDataType();
            }

            if (selectTable instanceof CommonTableExpression) {
               CommonTableExpression cteTable = (CommonTableExpression)selectTable;
               cteTable.getQuery().processDataType();
            }
         }

         List sortColumns = this.getSortColumns();
         int selectSize = colList.size();
         int sortSize = sortColumns.size();

         for (int i = 0; i < selectSize; i++) {
            Column column = (Column)colList.get(i);
            ColumnDefinition cd = column.getDefinition();
            if (column.getType() == 1111 || cd == null || cd.getColumnID() != null) {
               TypeUtil.setType(column.getTableAlias(), column, tableList);
            }
         }

         List joins = this.getJoins();
         if (joins != null && joins.size() > 0) {
            for (int ix = 0; ix < joins.size(); ix++) {
               Join join = (Join)joins.get(ix);
               Criteria joinCriteria = join.getCriteria();
               if (joinCriteria != null) {
                  TypeUtil.setTypeForCriteria(joinCriteria, tableList, this);
               }
            }
         }

         if (this.getCriteria() != null) {
            TypeUtil.setTypeForCriteria(this.getCriteria(), tableList, this);
         }

         for (int ixx = 0; ixx < sortSize; ixx++) {
            SortColumn sortCol = (SortColumn)sortColumns.get(ixx);
            if (sortCol != SortColumn.NULL_COLUMN) {
               Column col = sortCol.getColumn();
               if (col instanceof LocaleColumn) {
                  col = ((LocaleColumn)col).getColumn();
               }

               TypeUtil.setType(col.getTableAlias(), col, tableList);
            }
         }

         GroupByClause groupbyclause = this.getGroupByClause();
         if (groupbyclause != null) {
            List groupbycolumns = groupbyclause.getGroupByColumns();
            int groupSize = groupbycolumns.size();
            Criteria groupbyCriteria = groupbyclause.getCriteriaForHavingClause();
            Column col = null;
            if (groupbyCriteria != null) {
               this.setTypeForHavingCriteria(groupbyCriteria, tableList);
            }

            for (int ixxx = 0; ixxx < groupSize; ixxx++) {
               if (groupbycolumns.get(ixxx) instanceof GroupByColumn) {
                  GroupByColumn groupCol = (GroupByColumn)groupbycolumns.get(ixxx);
                  col = groupCol.getGroupByColumn();
               }

               if (groupbycolumns.get(ixxx) instanceof Column) {
                  col = (Column)groupbycolumns.get(ixxx);
               }

               TypeUtil.setType(col.getTableAlias(), col, tableList);
            }
         }

         this.isProcessed = 2;
      }
   }

   private void setTypeForHavingCriteria(Criteria criteria, List tableList) {
      if (criteria != null) {
         Criteria leftCriteria = criteria.getLeftCriteria();
         Criteria rightCriteria = criteria.getRightCriteria();
         Table table = null;
         if (leftCriteria == null && rightCriteria == null) {
            Column column = criteria.getColumn();
            if (column instanceof DerivedColumn) {
               DerivedColumn dc = (DerivedColumn)column;
               SelectQuery subQuery = (SelectQuery)dc.getSubQuery();
               QueryUtil.setDataType(subQuery);
               Column sqColumn = subQuery.getSelectColumns().get(0);
               if (dc.getType() == 1111) {
                  dc.setType(sqColumn.getType());
               }
            } else if (column instanceof Function) {
               Function function = (Function)column;

               for (Object arg : function.getFunctionArguments()) {
                  if (arg instanceof Criteria) {
                     TypeUtil.setTypeForCriteria((Criteria)arg, tableList, null);
                  } else if (!(arg instanceof Function.ReservedParameter) && arg instanceof Column) {
                     TypeUtil.setType(((Column)arg).getTableAlias(), (Column)arg, tableList);
                  }
               }
            } else if (column instanceof Operation) {
               Operation operation = (Operation)column;
               if (operation.getLHSArgument() instanceof Column) {
                  TypeUtil.setType(((Column)operation.getLHSArgument()).getTableAlias(), (Column)operation.getLHSArgument(), tableList);
               }

               if (operation.getRHSArgument() instanceof Column) {
                  TypeUtil.setType(((Column)operation.getRHSArgument()).getTableAlias(), (Column)operation.getRHSArgument(), tableList);
               }
            } else if (!(column instanceof CaseExpression)) {
               if (column.getColumn() != null && column.getFunction() == 2) {
                  column.setType(4);
               } else {
                  Column modifiedColumn = column;
                  if (column.getColumn() != null) {
                     modifiedColumn = column.getColumn();
                  }

                  if (modifiedColumn.getTableAlias() != null && (modifiedColumn.getColumnName() == null || !modifiedColumn.getColumnName().equals("*"))) {
                     table = TypeUtil.getTable(modifiedColumn.getTableAlias(), tableList);
                     if (table instanceof DerivedTable) {
                        TypeUtil.setDerivedTablesColumnType((DerivedTable)table, column);
                     } else if (table instanceof CommonTableExpression) {
                        TypeUtil.setCommonTableExpressionColumnType((CommonTableExpression)table, modifiedColumn);
                     } else {
                        TypeUtil.setType(table.getTableName(), modifiedColumn);
                     }
                  }
               }
            } else {
               CaseExpression ce = (CaseExpression)column;
               ce.setType(1);

               for (CaseExpression.WhenExpr we : ce.getWhenExpressions()) {
                  if (we.getExpr() instanceof Criteria) {
                     TypeUtil.setTypeForCriteria((Criteria)we.getExpr(), tableList, null);
                  } else if (we.getExpr() instanceof Column) {
                     Column modifiedColumnx = (Column)we.getExpr();
                     TypeUtil.setType(modifiedColumnx.getTableAlias(), modifiedColumnx, tableList);
                  }

                  if (we.getValue() instanceof Column) {
                     Column modifiedColumnx = (Column)we.getValue();
                     TypeUtil.setType(modifiedColumnx.getTableAlias(), modifiedColumnx, tableList);
                  }
               }

               if (ce.getElseVal() != null && ce.getElseVal() instanceof Column) {
                  Column modifiedColumnx = (Column)ce.getElseVal();
                  TypeUtil.setType(modifiedColumnx.getTableAlias(), modifiedColumnx, tableList);
               }

               if (column.getTableAlias() != null) {
                  table = TypeUtil.getTable(column.getTableAlias(), tableList);
                  TypeUtil.setType(table.getTableName(), column);
               }
            }

            if (criteria.getValue() instanceof Column) {
               if (((Column)criteria.getValue()).getColumn() != null && ((Column)criteria.getValue()).getFunction() == 2) {
                  ((Column)criteria.getValue()).setType(4);
               }

               if (criteria.getValue() instanceof DerivedColumn) {
                  DerivedColumn dc = (DerivedColumn)criteria.getValue();
                  SelectQuery subQuery = (SelectQuery)dc.getSubQuery();
                  Column sqColumn = subQuery.getSelectColumns().get(0);
                  QueryUtil.setDataType(subQuery);
                  if (dc.getType() == 1111) {
                     dc.setType(sqColumn.getType());
                  }
               } else if (criteria.getValue() instanceof Function) {
                  Function function = (Function)criteria.getValue();

                  for (Object argx : function.getFunctionArguments()) {
                     if (argx instanceof Criteria) {
                        TypeUtil.setTypeForCriteria((Criteria)argx, tableList, null);
                     } else if (!(argx instanceof Function.ReservedParameter) && argx instanceof Column) {
                        TypeUtil.setType(((Column)argx).getTableAlias(), (Column)argx, tableList);
                     }
                  }
               } else if (criteria.getValue() instanceof Operation) {
                  Operation operationx = (Operation)criteria.getValue();
                  if (operationx.getLHSArgument() instanceof Column) {
                     TypeUtil.setType(((Column)operationx.getLHSArgument()).getTableAlias(), (Column)operationx.getLHSArgument(), tableList);
                  }

                  if (operationx.getRHSArgument() instanceof Column) {
                     TypeUtil.setType(((Column)operationx.getRHSArgument()).getTableAlias(), (Column)operationx.getRHSArgument(), tableList);
                  }
               } else {
                  Column modifiedColumnx = (Column)criteria.getValue();
                  if (modifiedColumnx.getColumn() != null) {
                     modifiedColumnx = modifiedColumnx.getColumn();
                  }

                  if (modifiedColumnx.getTableAlias() != null && (modifiedColumnx.getColumnName() == null || !modifiedColumnx.getColumnName().equals("*"))) {
                     table = TypeUtil.getTable(modifiedColumnx.getTableAlias(), tableList);
                     if (table instanceof DerivedTable) {
                        TypeUtil.setDerivedTablesColumnType((DerivedTable)table, column);
                     } else if (table instanceof CommonTableExpression) {
                        TypeUtil.setCommonTableExpressionColumnType((CommonTableExpression)table, modifiedColumnx);
                     } else {
                        TypeUtil.setType(table.getTableName(), modifiedColumnx);
                     }
                  }
               }
            } else {
               criteria.transformValue();
            }
         } else {
            if (leftCriteria != null) {
               this.setTypeForHavingCriteria(leftCriteria, tableList);
            }

            if (rightCriteria != null) {
               this.setTypeForHavingCriteria(rightCriteria, tableList);
            }
         }
      }
   }

   public boolean isImmutable() {
      return this.immutable;
   }

   public SelectQueryImpl.PreparedStatementSQL getPreparedStatementSQL() {
      if (this.psSQLs == null) {
         this.psSQLs = new SelectQueryImpl.PreparedStatementSQL();
      }

      return this.psSQLs;
   }

   public void makeImmutable() {
      this.immutable = true;
   }

   @Override
   public List<CommonTableExpression> getCteList() {
      return new ArrayList<>(this.commonTableExpressions);
   }

   public class PreparedStatementSQL {
      private String mysqlSQL = null;
      private String postgresSQL = null;
      private String mssqlSQL = null;
      private SelectQuery processedQuery = null;

      public String getMysqlSQL() {
         return this.mysqlSQL;
      }

      public String getPostgresSQL() {
         return this.postgresSQL;
      }

      public String getMssqlSQL() {
         return this.mssqlSQL;
      }

      public SelectQuery getProcessedQuery() {
         return this.processedQuery;
      }

      public void setMysqlSQL(String sql) {
         if (this.mysqlSQL != null) {
            SelectQueryImpl.this.checkImmutable();
         }

         this.mysqlSQL = sql;
      }

      public void setPostgresSQL(String sql) {
         if (this.postgresSQL != null) {
            SelectQueryImpl.this.checkImmutable();
         }

         this.postgresSQL = sql;
      }

      public void setMssqlSQL(String sql) {
         if (this.mssqlSQL != null) {
            SelectQueryImpl.this.checkImmutable();
         }

         this.mssqlSQL = sql;
      }

      public void setProcessedQuery(SelectQuery sq) {
         SelectQueryImpl.this.checkImmutable();
         ((SelectQueryImpl)sq).makeImmutable();
         this.processedQuery = sq;
      }
   }
}
