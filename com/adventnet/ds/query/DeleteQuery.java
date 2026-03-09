package com.adventnet.ds.query;

import java.util.List;

public interface DeleteQuery extends Cloneable {
   void setCriteria(Criteria var1);

   Criteria getCriteria();

   void addSortColumn(SortColumn var1);

   void addSortColumn(SortColumn var1, int var2);

   boolean removeSortColumn(SortColumn var1);

   SortColumn removeSortColumn(int var1);

   void addSortColumns(List<SortColumn> var1);

   void addSortColumns(List<SortColumn> var1, int var2);

   List<SortColumn> getSortColumns();

   void setLimit(int var1);

   int getLimit();

   String getTableName();

   void addJoin(Join var1);

   List<Join> getJoins();

   List<Table> getTableList();

   List<CommonTableExpression> getCteList();
}
