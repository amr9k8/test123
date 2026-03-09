package com.adventnet.beans.treetable;

import com.adventnet.beans.xtable.ModelException;
import com.adventnet.beans.xtable.SortColumn;
import javax.swing.tree.TreeModel;

public interface TreeTableModel extends TreeModel {
   int getColumnCount();

   String getColumnName(int var1);

   Class getColumnClass(int var1);

   Object getValueAt(Object var1, int var2);

   boolean isCellEditable(Object var1, int var2);

   void setValueAt(Object var1, Object var2, int var3);

   void sortView(Object var1, SortColumn[] var2) throws ModelException;

   SortColumn[] getViewSortedColumns();

   void sortModel(Object var1, SortColumn[] var2) throws ModelException;

   SortColumn[] getModelSortedColumns();
}
