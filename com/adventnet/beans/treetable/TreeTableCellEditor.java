package com.adventnet.beans.treetable;

import java.awt.Component;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.util.EventObject;
import javax.swing.DefaultCellEditor;
import javax.swing.Icon;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.TreeCellRenderer;

public class TreeTableCellEditor extends DefaultCellEditor {
   JTree tree = null;
   JTable table = null;
   // $VF: synthetic field
   static Class class$com$adventnet$beans$treetable$TreeTableModel;

   public TreeTableCellEditor(JTree var1) {
      super(new TreeTableCellEditor.TreeTableTextField());
      this.tree = var1;
   }

   public Component getTableCellEditorComponent(JTable var1, Object var2, boolean var3, int var4, int var5) {
      Component var6 = super.getTableCellEditorComponent(var1, var2, var3, var4, var5);
      JTree var7 = this.tree;
      this.table = var1;
      boolean var8 = var7.isRootVisible();
      int var9 = var8 ? var4 : var4 - 1;
      Rectangle var10 = var7.getRowBounds(var9);
      int var11 = var10.x;
      TreeCellRenderer var12 = var7.getCellRenderer();
      if (var12 instanceof DefaultTreeCellRenderer) {
         Object var13 = var7.getPathForRow(var9).getLastPathComponent();
         Icon var14;
         if (var7.getModel().isLeaf(var13)) {
            var14 = ((DefaultTreeCellRenderer)var12).getLeafIcon();
         } else if (this.tree.isExpanded(var9)) {
            var14 = ((DefaultTreeCellRenderer)var12).getOpenIcon();
         } else {
            var14 = ((DefaultTreeCellRenderer)var12).getClosedIcon();
         }

         if (var14 != null) {
            var11 += ((DefaultTreeCellRenderer)var12).getIconTextGap() + var14.getIconWidth();
         }
      }

      ((TreeTableCellEditor.TreeTableTextField)this.getComponent()).offset = var11;
      return var6;
   }

   public boolean isCellEditable(EventObject var1) {
      if (var1 instanceof MouseEvent) {
         MouseEvent var2 = (MouseEvent)var1;
         if (this.table == null) {
            this.table = (JTable)var2.getSource();
         }

         if (var2.getModifiers() == 0 || var2.getModifiers() == 16) {
            for (int var3 = this.table.getColumnCount() - 1; var3 >= 0; var3--) {
               if (this.table.getColumnClass(var3)
                  == (
                     class$com$adventnet$beans$treetable$TreeTableModel == null
                        ? (class$com$adventnet$beans$treetable$TreeTableModel = class$("com.adventnet.beans.treetable.TreeTableModel"))
                        : class$com$adventnet$beans$treetable$TreeTableModel
                  )) {
                  MouseEvent var4 = new MouseEvent(
                     this.tree,
                     var2.getID(),
                     var2.getWhen(),
                     var2.getModifiers(),
                     var2.getX() - this.table.getCellRect(0, var3, true).x,
                     var2.getY(),
                     var2.getClickCount(),
                     var2.isPopupTrigger()
                  );
                  this.tree.dispatchEvent(var4);
                  break;
               }
            }
         }

         return var2.getClickCount() >= 3;
      } else {
         return var1 == null;
      }
   }

   // $VF: synthetic method
   static Class class$(String var0) {
      try {
         return Class.forName(var0);
      } catch (ClassNotFoundException var2) {
         throw new NoClassDefFoundError(var2.getMessage());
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
