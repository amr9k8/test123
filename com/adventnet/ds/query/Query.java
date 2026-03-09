package com.adventnet.ds.query;

import java.io.Serializable;
import java.util.List;

public interface Query extends Serializable, Cloneable {
   void setRange(Range var1);

   Range getRange();

   @Override
   Object clone();

   void processDataType();

   void addSortColumn(SortColumn var1);

   void addSortColumn(SortColumn var1, int var2);

   List getSortColumns();

   List<Column> getSelectColumns();

   boolean removeSortColumn(SortColumn var1);

   SortColumn removeSortColumn(int var1);

   Column getSelectColumn(int var1);

   void setProcessState(int var1);
}
