package com.adventnet.ds.query;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class UnionQueryImpl implements UnionQuery, Cloneable {
   private Query leftQuery = null;
   private Query rightQuery = null;
   private boolean retainDuplicateRows = false;
   private Range range;
   private ArrayList<SortColumn> sortColumns = new ArrayList<>();

   public UnionQueryImpl(Query leftQuery, Query rightQuery, boolean retainDuplicateRows) {
      this.leftQuery = leftQuery;
      this.rightQuery = rightQuery;
      this.retainDuplicateRows = retainDuplicateRows;
   }

   @Override
   public UnionQuery union(Query query, boolean retainDuplicateRows) {
      return new UnionQueryImpl(this, query, retainDuplicateRows);
   }

   @Override
   public void setRange(Range range) {
      this.range = range;
   }

   @Override
   public Range getRange() {
      return this.range;
   }

   @Override
   public Query getLeftQuery() {
      return this.leftQuery;
   }

   @Override
   public Query getRightQuery() {
      return this.rightQuery;
   }

   @Override
   public boolean isRetainDuplicateRows() {
      return this.retainDuplicateRows;
   }

   @Override
   public Object clone() {
      UnionQueryImpl unionQuery = null;

      try {
         unionQuery = (UnionQueryImpl)super.clone();
      } catch (CloneNotSupportedException var3) {
         return null;
      }

      unionQuery.leftQuery = (Query)this.leftQuery.clone();
      unionQuery.rightQuery = (Query)this.rightQuery.clone();
      unionQuery.retainDuplicateRows = this.retainDuplicateRows;
      if (this.range != null) {
         unionQuery.range = (Range)this.range.clone();
      }

      return unionQuery;
   }

   @Override
   public String toString() {
      StringBuffer buff = new StringBuffer();
      buff = this.getStringBuffer(buff);
      return buff.toString();
   }

   @Override
   public int hashCode() {
      return Objects.hash(this.leftQuery, this.rightQuery, this.retainDuplicateRows, this.range, this.sortColumns);
   }

   @Override
   public boolean equals(Object obj) {
      if (obj == this) {
         return true;
      } else if (!(obj instanceof UnionQueryImpl)) {
         return false;
      } else {
         UnionQueryImpl uq = (UnionQueryImpl)obj;
         return Objects.equals(this.leftQuery, uq.leftQuery)
            && Objects.equals(this.rightQuery, uq.rightQuery)
            && Objects.equals(this.retainDuplicateRows, uq.retainDuplicateRows)
            && Objects.equals(this.range, uq.range)
            && Objects.equals(this.sortColumns, uq.sortColumns);
      }
   }

   private StringBuffer getStringBuffer(StringBuffer buff) {
      buff.append("( ");
      String leftString = null;
      String rightString = null;
      if (this.leftQuery != null) {
         leftString = this.leftQuery.toString();
      }

      if (this.rightQuery != null) {
         rightString = this.rightQuery.toString();
      }

      if (leftString != null && rightString != null) {
         buff.append("( ").append(leftString).append(" ) UNION ");
         if (this.retainDuplicateRows) {
            buff.append("ALL ");
         }

         buff.append("( ").append(rightString).append(" )");
      }

      buff.append(" )\n\tNumber of Objects=");
      buff.append(this.range == null ? 0 : this.range.getNumberOfObjects());
      buff.append("\n\tStarting row=");
      buff.append(this.range == null ? 1 : this.range.getStartIndex());
      buff.append("\n\tOrder by columnNames=");
      buff.append(String.valueOf(this.sortColumns));
      return buff;
   }

   @Override
   public void addSortColumn(SortColumn sortColumn) {
      this.sortColumns.add(sortColumn);
   }

   @Override
   public void addSortColumn(SortColumn sortColumn, int index) {
      this.sortColumns.add(index, sortColumn);
   }

   @Override
   public List<SortColumn> getSortColumns() {
      return (List<SortColumn>)this.sortColumns.clone();
   }

   @Override
   public List<Column> getSelectColumns() {
      return this.getSelectColumns(this.leftQuery);
   }

   private List<Column> getSelectColumns(Query query) {
      if (query instanceof UnionQuery) {
         return this.getSelectColumns(((UnionQuery)query).getLeftQuery());
      } else if (query instanceof SelectQuery) {
         SelectQuery select = (SelectQuery)query;
         return select.getSelectColumns();
      } else {
         return null;
      }
   }

   private List<Table> getTableList(Query query) {
      if (query instanceof SelectQuery) {
         return ((SelectQuery)query).getTableList();
      } else {
         return query instanceof UnionQuery ? this.getTableList(((UnionQuery)query).getLeftQuery()) : null;
      }
   }

   @Override
   public List<Table> getTableList() {
      Set<Table> tableList = new HashSet<>();
      this.getTableList(this.leftQuery, tableList);
      this.getTableList(this.rightQuery, tableList);
      return new ArrayList<>(tableList);
   }

   private void getTableList(Query queryInstance, Set tableList) {
      if (queryInstance != null && queryInstance instanceof SelectQuery) {
         tableList.addAll(((SelectQuery)queryInstance).getTableList());
      } else if (queryInstance != null && queryInstance instanceof UnionQuery) {
         this.getTableList(((UnionQuery)queryInstance).getLeftQuery(), tableList);
         this.getTableList(((UnionQuery)queryInstance).getRightQuery(), tableList);
      }
   }

   @Override
   public List<DerivedTable> getDerivedTables() {
      return this.getDerivedTables(this.leftQuery);
   }

   private List<DerivedTable> getDerivedTables(Query query) {
      if (query instanceof SelectQuery) {
         return ((SelectQuery)query).getDerivedTables();
      } else {
         return query instanceof UnionQuery ? this.getDerivedTables(((UnionQuery)query).getLeftQuery()) : null;
      }
   }

   @Override
   public String getTableNameForTableAlias(String tableAlias) {
      String tableName = null;
      tableName = this.getTableNameForTableAlias(tableAlias, this.leftQuery);
      return tableName == null ? this.getTableNameForTableAlias(tableAlias, this.rightQuery) : tableName;
   }

   private String getTableNameForTableAlias(String tableAlias, Query query) {
      String tableName = null;
      if (query instanceof UnionQuery) {
         tableName = this.getTableNameForTableAlias(tableAlias, ((UnionQuery)query).getLeftQuery());
         return tableName == null ? this.getTableNameForTableAlias(tableAlias, ((UnionQuery)query).getRightQuery()) : tableName;
      } else {
         return query instanceof SelectQuery ? ((SelectQuery)query).getTableNameForTableAlias(tableAlias) : null;
      }
   }

   @Override
   public void processDataType() {
      if (this.getLeftQuery() != null) {
         this.getLeftQuery().processDataType();
      }

      if (this.getRightQuery() != null) {
         this.getRightQuery().processDataType();
      }
   }

   @Override
   public boolean removeSortColumn(SortColumn sortColumn) {
      return this.sortColumns.remove(sortColumn);
   }

   @Override
   public SortColumn removeSortColumn(int sortIndex) {
      return this.sortColumns.remove(sortIndex);
   }

   @Override
   public Column getSelectColumn(int columnIndex) {
      return this.getSelectColumn(this.leftQuery, columnIndex);
   }

   private Column getSelectColumn(Query query, int columnIndex) {
      if (query instanceof UnionQuery) {
         return this.getSelectColumn(((UnionQuery)query).getLeftQuery(), columnIndex);
      } else if (query instanceof SelectQuery) {
         SelectQuery selectQuery = (SelectQuery)query;
         return selectQuery.getSelectColumn(columnIndex);
      } else {
         return null;
      }
   }

   @Override
   public void setProcessState(int state) {
   }
}
