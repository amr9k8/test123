package com.adventnet.ds.query;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

public class DeleteQueryImpl implements DeleteQuery {
   private int limit = -1;
   private String tableName;
   private Criteria criteria;
   private ArrayList<SortColumn> sortColumns = new ArrayList<>();
   private ArrayList<Table> tableList = new ArrayList<>();
   private ArrayList<Join> joins = new ArrayList<>();
   private List<CommonTableExpression> commonTableExpressions = new ArrayList<>(1);
   private static final long serialVersionUID = 1L;
   private static final Logger LOGGER = Logger.getLogger(DeleteQueryImpl.class.getName());

   public DeleteQueryImpl(String tableName) {
      this.tableName = tableName;
      this.tableList.add(new Table(tableName));
   }

   @Deprecated
   public DeleteQueryImpl(Table table) {
      this.tableName = table.getTableName();
      this.tableList.add(table);
   }

   @Override
   public Criteria getCriteria() {
      return this.criteria;
   }

   @Override
   public void setCriteria(Criteria criteria) {
      this.criteria = criteria;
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
   public boolean removeSortColumn(SortColumn sortColumn) {
      return this.sortColumns.remove(sortColumn);
   }

   @Override
   public SortColumn removeSortColumn(int sortIndex) {
      return this.sortColumns.remove(sortIndex);
   }

   @Override
   public void addSortColumns(List<SortColumn> sortColumns) {
      this.sortColumns.addAll(sortColumns);
   }

   @Override
   public void addSortColumns(List<SortColumn> sortColumns, int index) {
      sortColumns.addAll(index, sortColumns);
   }

   @Override
   public List<SortColumn> getSortColumns() {
      return this.sortColumns;
   }

   @Override
   public void setLimit(int numOfObjs) {
      this.limit = numOfObjs;
   }

   @Override
   public int getLimit() {
      return this.limit;
   }

   public void setTableName(String tableName) {
      this.tableName = tableName;
   }

   @Override
   public String getTableName() {
      return this.tableName;
   }

   @Override
   public Object clone() {
      DeleteQueryImpl query = null;

      try {
         query = (DeleteQueryImpl)super.clone();
      } catch (CloneNotSupportedException var3) {
         return null;
      }

      query.tableName = this.tableName;
      query.tableList = (ArrayList<Table>)this.tableList.clone();
      if (this.criteria != null) {
         query.criteria = (Criteria)this.criteria.clone();
      }

      query.limit = this.limit;
      query.sortColumns = (ArrayList<SortColumn>)this.sortColumns.clone();
      query.joins = (ArrayList<Join>)this.joins.clone();
      return query;
   }

   @Override
   public String toString() {
      StringBuilder buf = new StringBuilder();
      buf.append("DeleteQuery Object:");
      buf.append("\n\tTable=");
      buf.append(this.tableName);
      buf.append("\n\tTable List=");
      buf.append(String.valueOf(this.tableList));
      buf.append("\n\tCriteria=");
      buf.append(String.valueOf(this.criteria));
      buf.append("\n\tJoins= " + this.getJoinString());
      buf.append("\n\tLimit=");
      buf.append(this.limit);
      buf.append("\n\tOrder by columnNames=");
      buf.append(this.sortColumns + "\n");
      return buf.toString();
   }

   private String getJoinString() {
      int joinsSize = this.joins.size();
      StringBuilder overAllJoinBuffer = new StringBuilder();

      for (int i = 0; i < joinsSize; i++) {
         if (i != 0) {
            overAllJoinBuffer.append(" , ");
         }

         overAllJoinBuffer.append(this.joins.get(i).toString());
      }

      return overAllJoinBuffer.toString();
   }

   @Override
   public void addJoin(Join join) {
      if (join != null) {
         if (!this.checkTable(join.getBaseTableAlias())) {
            throw new IllegalArgumentException("Base table " + join.getBaseTableAlias() + " specified in this join is not already added to this query");
         }

         if (this.checkTable(join.getReferencedTableAlias())) {
            throw new IllegalArgumentException(
               "Referenced table " + join.getReferencedTableAlias() + " is already specified in this query. So it can't be added again"
            );
         }

         Table referencedTable = join.getReferencedTable();
         Table toAddTable = new Table(join.getReferencedTableName(), join.getReferencedTableAlias());
         if (referencedTable instanceof DerivedTable) {
            toAddTable = new DerivedTable(referencedTable.getTableAlias(), ((DerivedTable)referencedTable).getSubQuery());
         }

         if (referencedTable instanceof CommonTableExpression) {
            toAddTable = (CommonTableExpression)referencedTable;
            this.commonTableExpressions.add((CommonTableExpression)toAddTable);
         }

         this.joins.add(join);
         this.tableList.add(toAddTable);
      }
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
      return this.joins;
   }

   @Override
   public List<Table> getTableList() {
      return this.tableList;
   }

   @Override
   public List<CommonTableExpression> getCteList() {
      return new ArrayList<>(this.commonTableExpressions);
   }
}
