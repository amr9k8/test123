package com.adventnet.beans.treetable;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import javax.swing.JTable;
import javax.swing.JTree;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableModel;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.TreeCellRenderer;
import javax.swing.tree.TreeModel;

public class TreeTableCellRenderer extends JTree implements TableCellRenderer {
   protected int visibleRow;
   protected Border highlightBorder;
   protected JTable table = null;

   public TreeTableCellRenderer(TreeModel var1, JTable var2) {
      super(var1);
      this.table = var2;
   }

   public void updateUI() {
      super.updateUI();
      TreeCellRenderer var1 = this.getCellRenderer();
      if (var1 instanceof DefaultTreeCellRenderer) {
         DefaultTreeCellRenderer var2 = (DefaultTreeCellRenderer)var1;
         var2.setTextSelectionColor(UIManager.getColor("Table.selectionForeground"));
         var2.setBackgroundSelectionColor(UIManager.getColor("Table.selectionBackground"));
      }
   }

   public void setRowHeight(int var1) {
      if (var1 > 0) {
         super.setRowHeight(var1);
         if (this.table != null && this.table.getRowHeight() != var1) {
            this.table.setRowHeight(this.getRowHeight());
         }
      }
   }

   public void setBounds(int var1, int var2, int var3, int var4) {
      super.setBounds(var1, 0, var3, this.table.getHeight());
   }

   public void paint(Graphics var1) {
      var1.translate(0, -this.visibleRow * this.getRowHeight());
      super.paint(var1);
      if (this.highlightBorder != null) {
         this.highlightBorder.paintBorder(this, var1, 0, this.visibleRow * this.getRowHeight(), this.getWidth(), this.getRowHeight());
      }
   }

   public Component getTableCellRendererComponent(JTable var1, Object var2, boolean var3, boolean var4, int var5, int var6) {
      Color var7;
      Color var8;
      if (var3) {
         var7 = var1.getSelectionBackground();
         var8 = var1.getSelectionForeground();
      } else {
         var7 = var1.getBackground();
         var8 = var1.getForeground();
      }

      this.highlightBorder = null;
      this.visibleRow = var5;
      this.setBackground(var7);
      TreeCellRenderer var9 = this.getCellRenderer();
      if (var9 instanceof DefaultTreeCellRenderer) {
         DefaultTreeCellRenderer var10 = (DefaultTreeCellRenderer)var9;
         if (var3) {
            var10.setTextSelectionColor(var8);
            var10.setBackgroundSelectionColor(var7);
         } else {
            var10.setTextNonSelectionColor(var8);
            var10.setBackgroundNonSelectionColor(var7);
         }
      }

      return this;
   }

   public TableModel getTableModel(TreeTableModel var1) {
      return new TreeTableModelAdapter(var1, this);
   }
}
