package com.adventnet.renderers;

import java.awt.Color;
import java.awt.Component;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;

public class RowStripingRenderer extends DefaultTableCellRenderer {
   private Color color1;
   private Color color2;

   public RowStripingRenderer(Color var1, Color var2) {
      this.color1 = var1;
      this.color2 = var2;
   }

   public void setStripColor1(Color var1) {
      this.color1 = var1;
   }

   public Color getStripColor1() {
      return this.color1;
   }

   public Color getStripColor2() {
      return this.color2;
   }

   public void setStripColor2(Color var1) {
      this.color2 = var1;
   }

   public Component getTableCellRendererComponent(JTable var1, Object var2, boolean var3, boolean var4, int var5, int var6) {
      Component var7 = super.getTableCellRendererComponent(var1, var2, var3, var4, var5, var6);
      if (!var1.isCellSelected(var5, var6)) {
         if (var5 % 2 == 0) {
            var7.setBackground(this.color2);
            return var7;
         } else {
            var7.setBackground(this.color1);
            return var7;
         }
      } else {
         return var7;
      }
   }
}
