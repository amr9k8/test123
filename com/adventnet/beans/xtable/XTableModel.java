package com.adventnet.beans.xtable;

import javax.swing.table.TableModel;

public interface XTableModel extends TableModel {
   void sortModel(SortColumn[] var1) throws ModelException;

   SortColumn[] getModelSortedColumns();

   void sortView(SortColumn[] var1) throws ModelException;

   SortColumn[] getViewSortedColumns();
}
