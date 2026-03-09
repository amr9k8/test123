package com.adventnet.ds.query;

import java.util.List;
import java.util.Map;

public interface SelectQuery extends Query {
   @Override
   List<Column> getSelectColumns();

   void addSelectColumn(Column var1);

   void addSelectColumn(Column var1, int var2);

   void addSelectColumns(List<Column> var1);

   void addSelectColumns(List<Column> var1, int var2);

   boolean removeSelectColumn(Column var1);

   Column removeSelectColumn(int var1);

   Criteria getCriteria();

   void setCriteria(Criteria var1);

   /** @deprecated */
   List getGroupByColumns();

   /** @deprecated */
   void addGroupByColumn(Column var1);

   /** @deprecated */
   void addGroupByColumn(Column var1, int var2);

   /** @deprecated */
   boolean removeGroupByColumn(Column var1);

   /** @deprecated */
   Column removeGroupByColumn(int var1);

   /** @deprecated */
   void addGroupByColumns(List var1);

   /** @deprecated */
   void addGroupByColumns(List var1, int var2);

   GroupByClause getGroupByClause();

   void setGroupByClause(GroupByClause var1);

   @Override
   void addSortColumn(SortColumn var1);

   @Override
   void addSortColumn(SortColumn var1, int var2);

   @Override
   boolean removeSortColumn(SortColumn var1);

   @Override
   SortColumn removeSortColumn(int var1);

   void addSortColumns(List<SortColumn> var1);

   void addSortColumns(List<SortColumn> var1, int var2);

   @Override
   List<SortColumn> getSortColumns();

   List<Table> getTableList();

   String getTableNameForTableAlias(String var1);

   void addJoin(Join var1);

   List<Join> getJoins();

   @Override
   Object clone();

   Object deepClone();

   boolean getLockStatus();

   void setLock(boolean var1);

   boolean containsSubQuery();

   List getDerivedTables();

   List<DerivedColumn> getDerivedColumns();

   boolean isDistinct();

   void setDistinct(boolean var1);

   void setParent(SelectQuery var1);

   SelectQuery getParent();

   void setParallelSelect(boolean var1, int var2);

   boolean isParallelSelect();

   int getParallelWorkers();

   void addIndexHint(Table var1, IndexHintClause var2);

   void addIndexHint(Table var1, List<IndexHintClause> var2);

   Map<Table, List<IndexHintClause>> getIndexHintMap();

   List<IndexHintClause> getIndexHint(Table var1);

   List<IndexHintClause> removeIndexHint(Table var1);

   boolean removeIndexHint(Table var1, IndexHintClause var2);

   void setCached(boolean var1);

   boolean isCached();

   void processRemoveColumns();

   List<CommonTableExpression> getCteList();

   public static enum Clause {
      SELECT("select"),
      JOIN("join"),
      WHERE("where"),
      GROUPBY("groupby"),
      ORDERBY("orderby");

      String clause = null;

      private Clause(String cls) {
         this.clause = cls;
      }

      public boolean equals(String cls) {
         return this.clause.equalsIgnoreCase(cls);
      }
   }
}
