package com.adventnet.beans.rangenavigator;

import java.awt.Color;
import java.awt.Component;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JList;
import javax.swing.JToggleButton;
import javax.swing.ListCellRenderer;
import javax.swing.border.Border;

class ComboBoxRenderer extends JToggleButton implements ListCellRenderer {
   Border lineBorder = BorderFactory.createLineBorder(Color.black, 1);
   Border emptyBorder = BorderFactory.createEmptyBorder(2, 2, 2, 2);

   public ComboBoxRenderer() {
      this.setOpaque(true);
      this.setHorizontalAlignment(0);
      this.setVerticalAlignment(0);
   }

   public Component getListCellRendererComponent(JList var1, Object var2, int var3, boolean var4, boolean var5) {
      this.setComponentOrientation(var1.getComponentOrientation());
      if (var4) {
         this.setBackground(var1.getSelectionBackground());
         this.setForeground(var1.getSelectionForeground());
      } else {
         this.setBackground(var1.getBackground());
         this.setForeground(var1.getForeground());
      }

      if (var2 instanceof Icon) {
         this.setIcon((Icon)var2);
         this.setText("");
      } else {
         if (var2 instanceof JToggleButton) {
            return (JToggleButton)var2;
         }

         this.setIcon(null);
         this.setText(var2 == null ? "" : var2.toString());
      }

      this.setEnabled(var1.isEnabled());
      this.setFont(var1.getFont());
      if (var5) {
         this.setBorder(this.lineBorder);
      } else {
         this.setBorder(this.emptyBorder);
      }

      return this;
   }
}
