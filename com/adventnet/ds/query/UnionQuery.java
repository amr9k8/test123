package com.adventnet.ds.query;

import java.util.List;

public interface UnionQuery extends Query {
   UnionQuery union(Query var1, boolean var2);

   Query getLeftQuery();

   Query getRightQuery();

   boolean isRetainDuplicateRows();

   List<Table> getTableList();

   @Override
   void addSortColumn(SortColumn var1);

   @Override
   void addSortColumn(SortColumn var1, int var2);

   @Override
   List getSortColumns();

   @Override
   List<Column> getSelectColumns();

   List getDerivedTables();

   String getTableNameForTableAlias(String var1);
}
