package com.adventnet.beans.treetable;

import com.adventnet.beans.xtable.DefaultXTableModel;
import com.adventnet.beans.xtable.ModelException;
import com.adventnet.beans.xtable.SortColumn;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.tree.TreePath;

public class TreeTableModelAdapter extends DefaultXTableModel {
   private JTree tree;
   private TreeTableModel treeTableModel;

   public TreeTableModelAdapter(TreeTableModel var1, JTree var2) {
      this.tree = var2;
      this.treeTableModel = var1;
      var2.addTreeExpansionListener(new TreeTableModelAdapter$1(this));
      var1.addTreeModelListener(new TreeTableModelAdapter$2(this));
   }

   public int getColumnCount() {
      return this.treeTableModel == null ? super.getColumnCount() : this.treeTableModel.getColumnCount();
   }

   public String getColumnName(int var1) {
      return this.treeTableModel.getColumnName(var1);
   }

   public Class getColumnClass(int var1) {
      return this.treeTableModel.getColumnClass(var1);
   }

   public int getRowCount() {
      return this.tree == null ? super.getRowCount() : this.tree.getRowCount();
   }

   protected Object nodeForRow(int var1) {
      TreePath var2 = this.tree.getPathForRow(var1);
      return var2.getLastPathComponent();
   }

   public Object getValueAt(int var1, int var2) {
      return this.treeTableModel.getValueAt(this.nodeForRow(var1), var2);
   }

   public boolean isCellEditable(int var1, int var2) {
      return this.treeTableModel.isCellEditable(this.nodeForRow(var1), var2);
   }

   public void setValueAt(Object var1, int var2, int var3) {
      if (var1 != null) {
         this.treeTableModel.setValueAt(var1, this.nodeForRow(var2), var3);
      }
   }

   protected void delayedFireTableDataChanged() {
      SwingUtilities.invokeLater(new TreeTableModelAdapter$3(this));
   }

   public TreeTableModel getModel() {
      return this.treeTableModel;
   }

   public void sortModel(SortColumn[] var1) throws ModelException {
      Object var2 = this.tree.getModel().getRoot();
      this.getModel().sortModel(var2, var1);
   }

   public void sortView(SortColumn[] var1) throws ModelException {
      Object var2 = this.tree.getModel().getRoot();
      this.getModel().sortView(var2, var1);
   }

   public SortColumn[] getModelSortedColumns() {
      return this.getModel().getModelSortedColumns();
   }

   public SortColumn[] getViewSortedColumns() {
      return this.getModel().getViewSortedColumns();
   }
}
