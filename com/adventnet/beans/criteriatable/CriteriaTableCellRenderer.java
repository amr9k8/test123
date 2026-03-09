package com.adventnet.beans.criteriatable;

import java.awt.Component;
import java.awt.Font;
import javax.swing.JComboBox;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;

class CriteriaTableCellRenderer extends JComboBox implements TableCellRenderer {
   DefaultTableCellRenderer defaultRenderer = new DefaultTableCellRenderer();

   public CriteriaTableCellRenderer() {
      Font var1 = this.getFont();
      Font var2 = new Font(var1.getName(), 0, var1.getSize());
      this.setFont(var2);
   }

   public Component getTableCellRendererComponent(JTable var1, Object var2, boolean var3, boolean var4, int var5, int var6) {
      this.removeAllItems();
      this.addItem(var2);
      this.setSelectedItem(var2);
      this.setBackground(var1.getBackground());
      this.setForeground(var1.getForeground());
      DefaultTableCellRenderer var7 = this.defaultRenderer;
      var7.setText(null);
      if (var5 == var1.getRowCount() - 1 && var6 == 4) {
         return this.defaultRenderer;
      } else if (var6 == 1 && var1.getValueAt(var5, 0) != null && ((CriteriaTable)var1).getAttributeModel().getGroupingElementsCount() <= 0) {
         var7 = this.defaultRenderer;
         var7.setText(var2.toString());
         return this.defaultRenderer;
      } else if (var6 == 4 && var1.getValueAt(var5 + 1, 0) != null && var1.getValueAt(var5 + 1, 0).equals("GROUP_END_INDEX")) {
         return this.defaultRenderer;
      } else {
         if (var1.getValueAt(var5, 0) != null) {
            if (var6 != 1 && var6 != 4) {
               return this.defaultRenderer;
            }

            if (var6 == 4) {
               if (var5 == var1.getRowCount() - 1) {
                  return this.defaultRenderer;
               }

               if (var1.getValueAt(var5 + 1, 0) != null && var1.getValueAt(var5 + 1, 0).equals("GROUP_END_INDEX")
                  || !var1.getValueAt(var5, 0).equals("GROUP_END_INDEX")) {
                  return this.defaultRenderer;
               }
            }
         }

         return this;
      }
   }
}
