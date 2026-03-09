package com.adventnet.beans.treetable;

import com.adventnet.beans.xtable.XTable;
import java.awt.Component;
import java.awt.Rectangle;
import java.util.EventObject;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.ListSelectionModel;
import javax.swing.LookAndFeel;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.tree.DefaultTreeSelectionModel;
import javax.swing.tree.TreePath;

public class TreeTable extends XTable {
   protected TreeTableCellRenderer tree;
   private TreeTableModel treeTableModel = null;
   private boolean sortEnabled;
   private TreeTableModel cacheableModel = null;
   // $VF: synthetic field
   static Class class$com$adventnet$beans$treetable$TreeTableModel;

   public TreeTable() {
   }

   public TreeTable(TreeTableModel var1) {
      this.setTreeTableModel(var1);
   }

   public TreeTableModel getTreeTableModel() {
      return this.treeTableModel;
   }

   public void setTreeTableModel(TreeTableModel var1) {
      this.treeTableModel = var1;
      this.tree = new TreeTableCellRenderer(var1, this);
      TreeTableModelAdapter var2 = new TreeTableModelAdapter(var1, this.tree);
      super.setModel(var2);
      this.init();
   }

   private void init() {
      TreeTable.ListToTreeSelectionModelWrapper var1 = new TreeTable.ListToTreeSelectionModelWrapper();
      this.tree.setSelectionModel(var1);
      this.setSelectionModel(var1.getListSelectionModel());
      this.setDefaultRenderer(
         class$com$adventnet$beans$treetable$TreeTableModel == null
            ? (class$com$adventnet$beans$treetable$TreeTableModel = class$("com.adventnet.beans.treetable.TreeTableModel"))
            : class$com$adventnet$beans$treetable$TreeTableModel,
         this.tree
      );
      this.setDefaultEditor(
         class$com$adventnet$beans$treetable$TreeTableModel == null
            ? (class$com$adventnet$beans$treetable$TreeTableModel = class$("com.adventnet.beans.treetable.TreeTableModel"))
            : class$com$adventnet$beans$treetable$TreeTableModel,
         new TreeTableCellEditor(this.tree)
      );
      if (this.tree.getRowHeight() < 1) {
         this.setRowHeight(20);
      }
   }

   public Object nodeForRow(int var1) {
      return ((TreeTableModelAdapter)this.getModel()).nodeForRow(var1);
   }

   public void expandTree() {
      for (int var1 = 0; var1 < this.tree.getRowCount(); var1++) {
         this.tree.expandRow(var1);
      }

      this.tree.updateUI();
   }

   public void collapseTree() {
      for (int var1 = this.tree.getRowCount() - 1; var1 >= 0; var1--) {
         this.tree.collapseRow(var1);
      }

      this.tree.updateUI();
   }

   public void updateUI() {
      super.updateUI();
      if (this.tree != null) {
         this.tree.updateUI();
         this.setDefaultEditor(
            class$com$adventnet$beans$treetable$TreeTableModel == null
               ? (class$com$adventnet$beans$treetable$TreeTableModel = class$("com.adventnet.beans.treetable.TreeTableModel"))
               : class$com$adventnet$beans$treetable$TreeTableModel,
            new TreeTableCellEditor(this.tree)
         );
      }

      LookAndFeel.installColorsAndFont(this, "Tree.background", "Tree.foreground", "Tree.font");
   }

   public int getEditingRow() {
      return this.getColumnClass(this.editingColumn)
            == (
               class$com$adventnet$beans$treetable$TreeTableModel == null
                  ? (class$com$adventnet$beans$treetable$TreeTableModel = class$("com.adventnet.beans.treetable.TreeTableModel"))
                  : class$com$adventnet$beans$treetable$TreeTableModel
            )
         ? -1
         : this.editingRow;
   }

   private int realEditingRow() {
      return this.editingRow;
   }

   public void sizeColumnsToFit(int var1) {
      super.sizeColumnsToFit(var1);
      if (this.getEditingColumn() != -1
         && this.getColumnClass(this.editingColumn)
            == (
               class$com$adventnet$beans$treetable$TreeTableModel == null
                  ? (class$com$adventnet$beans$treetable$TreeTableModel = class$("com.adventnet.beans.treetable.TreeTableModel"))
                  : class$com$adventnet$beans$treetable$TreeTableModel
            )) {
         Rectangle var2 = this.getCellRect(this.realEditingRow(), this.getEditingColumn(), false);
         Component var3 = this.getEditorComponent();
         var3.setBounds(var2);
         var3.validate();
      }
   }

   public void setRowHeight(int var1) {
      super.setRowHeight(var1);
      if (this.tree != null && this.tree.getRowHeight() != var1) {
         this.tree.setRowHeight(this.getRowHeight());
      }
   }

   public JTree getTree() {
      return this.tree;
   }

   public boolean editCellAt(int var1, int var2, EventObject var3) {
      boolean var4 = super.editCellAt(var1, var2, var3);
      if (var4
         && this.getColumnClass(var2)
            == (
               class$com$adventnet$beans$treetable$TreeTableModel == null
                  ? (class$com$adventnet$beans$treetable$TreeTableModel = class$("com.adventnet.beans.treetable.TreeTableModel"))
                  : class$com$adventnet$beans$treetable$TreeTableModel
            )) {
         this.repaint(this.getCellRect(var1, var2, false));
      }

      return var4;
   }

   public void setRowStripsEnabled(boolean var1) {
      for (int var2 = 0; var2 < this.getColumnCount(); var2++) {
         Class var3 = this.getColumnClass(var2);
         if (!var3.equals(
               class$com$adventnet$beans$treetable$TreeTableModel == null
                  ? (class$com$adventnet$beans$treetable$TreeTableModel = class$("com.adventnet.beans.treetable.TreeTableModel"))
                  : class$com$adventnet$beans$treetable$TreeTableModel
            )
            && this.getColumn(var2).getCellRenderer() == null) {
            if (var1) {
               this.setCellRenderer(var2, this.rowStripRenderer);
            } else {
               this.setCellRenderer(var2, null);
            }
         }
      }

      this.rowStripsEnabled = var1;
   }

   public void setTreeColumnAsMandatory() {
      int var1 = this.findTreeColumn();
      if (var1 >= 0) {
         this.setMandatoryColumn(var1, true);
      }
   }

   public void setTreeColumnStandStill(boolean var1) {
      int var2 = this.findTreeColumn();
      if (var2 > 0) {
         this.setStandStill(var2, var1);
      }
   }

   public int findTreeColumn() {
      for (int var1 = 0; var1 < this.getColumnCount(); var1++) {
         Class var2 = this.getColumnClass(var1);
         if (var2.equals(
            class$com$adventnet$beans$treetable$TreeTableModel == null
               ? (class$com$adventnet$beans$treetable$TreeTableModel = class$("com.adventnet.beans.treetable.TreeTableModel"))
               : class$com$adventnet$beans$treetable$TreeTableModel
         )) {
            return var1;
         }
      }

      return -1;
   }

   // $VF: synthetic method
   static Class class$(String var0) {
      try {
         return Class.forName(var0);
      } catch (ClassNotFoundException var2) {
         throw new NoClassDefFoundError(var2.getMessage());
      }
   }

   class ListToTreeSelectionModelWrapper extends DefaultTreeSelectionModel {
      protected boolean updatingListSelectionModel;

      public ListToTreeSelectionModelWrapper() {
         this.getListSelectionModel().addListSelectionListener(this.createListSelectionListener());
      }

      ListSelectionModel getListSelectionModel() {
         return this.listSelectionModel;
      }

      public void resetRowSelection() {
         if (!this.updatingListSelectionModel) {
            this.updatingListSelectionModel = true;

            try {
               super.resetRowSelection();
            } finally {
               this.updatingListSelectionModel = false;
            }
         }
      }

      protected ListSelectionListener createListSelectionListener() {
         return new TreeTable.ListToTreeSelectionModelWrapper.ListSelectionHandler();
      }

      protected void updateSelectedPathsFromSelectedRows() {
         if (!this.updatingListSelectionModel) {
            this.updatingListSelectionModel = true;

            try {
               int var1 = this.listSelectionModel.getMinSelectionIndex();
               int var2 = this.listSelectionModel.getMaxSelectionIndex();
               this.clearSelection();
               if (var1 != -1 && var2 != -1) {
                  for (int var3 = var1; var3 <= var2; var3++) {
                     if (this.listSelectionModel.isSelectedIndex(var3)) {
                        TreePath var4 = TreeTable.this.tree.getPathForRow(var3);
                        if (var4 != null) {
                           this.addSelectionPath(var4);
                        }
                     }
                  }
               }
            } finally {
               this.updatingListSelectionModel = false;
            }
         }
      }

      class ListSelectionHandler implements ListSelectionListener {
         public void valueChanged(ListSelectionEvent var1) {
            ListToTreeSelectionModelWrapper.this.updateSelectedPathsFromSelectedRows();
         }
      }
   }

   static class TreeTableTextField extends JTextField {
      public int offset;

      public void reshape(int var1, int var2, int var3, int var4) {
         int var5 = Math.max(var1, this.offset);
         super.reshape(var5, var2, var3 - (var5 - var1), var4);
      }
   }
}
