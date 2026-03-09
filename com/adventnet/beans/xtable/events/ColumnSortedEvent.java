package com.adventnet.beans.xtable.events;

import com.adventnet.beans.xtable.SortColumn;
import java.util.EventObject;

public class ColumnSortedEvent extends EventObject {
   public static final int VIEW_SORT = 0;
   public static final int MODEL_SORT = 1;
   private SortColumn[] modelSortedCols;
   private SortColumn[] viewSortedCols;
   private int columnViewIndex;
   private int sortType;
   private boolean asc;

   public ColumnSortedEvent(Object var1, SortColumn[] var2, SortColumn[] var3, int var4) {
      super(var1);
      this.modelSortedCols = var2;
      this.viewSortedCols = var3;
      if (var4 >= 0 && var4 <= 1) {
         this.sortType = var4;
      } else {
         throw new IllegalArgumentException("Illegal value for sort type");
      }
   }

   public SortColumn[] getModelSortedColumns() {
      return this.modelSortedCols;
   }

   public SortColumn[] getViewSortedColumns() {
      return this.viewSortedCols;
   }

   public int getColumnViewIndex() {
      return this.columnViewIndex;
   }

   public int getSortType() {
      return this.sortType;
   }

   public boolean isAscending() {
      return this.asc;
   }
}
