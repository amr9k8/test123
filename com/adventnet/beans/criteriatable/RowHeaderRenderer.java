package com.adventnet.beans.criteriatable;

import java.awt.Component;
import javax.swing.JButton;
import javax.swing.JTable;
import javax.swing.table.TableCellRenderer;

public class RowHeaderRenderer extends JButton implements TableCellRenderer {
   public Component getTableCellRendererComponent(JTable var1, Object var2, boolean var3, boolean var4, int var5, int var6) {
      this.getModel().setPressed(false);
      this.getModel().setArmed(false);
      if (var3) {
         this.getModel().setPressed(true);
         this.getModel().setArmed(true);
      }

      return this;
   }
}
