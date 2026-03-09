package com.adventnet.beans.xtable;

import java.awt.Dimension;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableColumn;
import javax.swing.table.TableColumnModel;

public class XTableHeader extends JTableHeader {
   public XTableHeader(TableColumnModel var1) {
      super(var1);
   }

   public void setStandStill(int var1, boolean var2) {
      if (this.getReorderingAllowed()) {
         ((XTableColumn)this.getColumnModel().getColumn(var1)).setStandStill(var2);
      }

      this.repaint();
   }

   public boolean isStandStill(int var1) {
      return ((XTableColumn)this.getColumnModel().getColumn(var1)).isStandStill();
   }

   public void setDraggedColumn(TableColumn var1) {
      if (var1 != null && ((XTableColumn)var1).isStandStill()) {
         var1 = null;
      }

      super.setDraggedColumn(var1);
   }

   public int getDraggedDistance() {
      int var1 = super.getDraggedDistance();
      TableColumn var2 = this.getDraggedColumn();
      int var3 = this.columnModel.getColumnIndex(var2.getIdentifier());
      if (var1 > 0) {
         if (var3 + 1 < this.columnModel.getColumnCount() && ((XTableColumn)this.columnModel.getColumn(var3 + 1)).isStandStill()) {
            this.setDraggedColumn(null);
            var1 = 0;
         }
      } else if (var3 - 1 >= 0 && ((XTableColumn)this.columnModel.getColumn(var3 - 1)).isStandStill()) {
         this.setDraggedColumn(null);
         var1 = 0;
      }

      return var1;
   }

   public void setHeight(int var1) {
      int var2 = (int)this.getPreferredSize().getWidth();
      this.setPreferredSize(new Dimension(var2, var1));
      this.updateUI();
   }

   public int getHeight() {
      return (int)this.getPreferredSize().getHeight();
   }
}
