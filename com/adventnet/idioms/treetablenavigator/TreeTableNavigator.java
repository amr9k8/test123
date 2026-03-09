package com.adventnet.idioms.treetablenavigator;

import com.adventnet.beans.treetable.TreeTable;
import com.adventnet.beans.xtable.XTableColumn;
import com.adventnet.idioms.tablenavigator.NavigationView;

public class TreeTableNavigator extends NavigationView {
   private TreeTableNavigatorModel model;
   protected TreeTable treeTable = null;

   public TreeTableNavigator() {
      this.init();
   }

   public TreeTableNavigator(TreeTableNavigatorModel var1) {
      this.init();
      this.setModel(var1);
   }

   private void init() {
      this.treeTable = new TreeTable();
      this.add(this.treeTable);
   }

   public void setModel(TreeTableNavigatorModel var1) {
      this.model = var1;
      this.treeTable.setTreeTableModel(var1);
      this.getRangeNavigator().setModel(var1);
   }

   public TreeTableNavigatorModel getModel() {
      return this.model;
   }

   public void setModelSortEnabled(boolean var1) {
      this.treeTable.setModelSortEnabled(var1);
   }

   public void enableModelSortOnColumn(int var1, boolean var2) {
      this.treeTable.enableModelSortOnColumn(var1, var2);
   }

   public boolean isModelSortEnabled() {
      return this.treeTable.isModelSortEnabled();
   }

   public void setViewSortEnabled(boolean var1) {
      for (int var2 = 0; var2 < this.treeTable.getColumnCount(); var2++) {
         this.enableViewSortOnColumn(var2, var1);
      }

      this.treeTable.getXTableHeader().repaint();
   }

   public void enableViewSortOnColumn(int var1, boolean var2) {
      XTableColumn var3 = (XTableColumn)this.treeTable.getColumnModel().getColumn(var1);
      var3.setViewSortEnabled(var2);
   }

   public boolean isViewSortEnabled() {
      boolean var1 = true;

      for (int var2 = 0; var2 < this.treeTable.getColumnCount(); var2++) {
         XTableColumn var3 = (XTableColumn)this.treeTable.getColumnModel().getColumn(var2);
         if (!var3.isViewSortEnabled()) {
            var1 = false;
            break;
         }
      }

      return var1;
   }

   public TreeTable getTreeTable() {
      return this.treeTable;
   }

   public TreeTableNavigatorModel getTreeTableNavigatorModel() {
      return this.model;
   }
}
