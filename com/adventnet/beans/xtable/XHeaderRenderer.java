package com.adventnet.beans.xtable;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Font;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.border.BevelBorder;
import javax.swing.border.Border;
import javax.swing.table.TableCellRenderer;

public class XHeaderRenderer extends HeaderPanel implements TableCellRenderer {
   private boolean pushed;
   private Icon modelSortUp;
   private Icon modelSortDown;
   private Icon viewSortUp;
   private Icon viewSortDown;
   private int lastVisibleCol = -1;
   private int oldMinValueOfLastVisibleCol;
   private XTableColumn lvc;
   private Border br;
   private RightCornerHeaderComponent rchc;

   public XHeaderRenderer() {
      this.init();
   }

   private void init() {
      this.setHeaderBorder(new BevelBorder(0));
      this.rchc = new RightCornerHeaderComponent();
      this.setAscendingIconForModelSort(new ImageIcon(this.getClass().getResource("server_up.png")));
      this.setDescendingIconForModelSort(new ImageIcon(this.getClass().getResource("server_down.png")));
      this.setAscendingIconForViewSort(new ImageIcon(this.getClass().getResource("client_up.png")));
      this.setDescendingIconForViewSort(new ImageIcon(this.getClass().getResource("client_down.png")));
   }

   void setHeaderBorder(Border var1) {
      this.br = var1;
   }

   RightCornerHeaderComponent getRightCornerHeaderComponent() {
      return this.rchc;
   }

   void setPushed(boolean var1) {
      this.pushed = var1;
   }

   void setAscendingIconForModelSort(Icon var1) {
      if (var1 != null) {
         Icon var2 = this.modelSortUp;
         this.modelSortUp = var1;
         if (var2 != this.modelSortUp) {
            this.repaint();
         }
      }
   }

   Icon getAscendingIconForModelSort() {
      return this.modelSortUp;
   }

   void setDescendingIconForModelSort(Icon var1) {
      if (var1 != null) {
         Icon var2 = this.modelSortDown;
         this.modelSortDown = var1;
         if (var2 != this.modelSortDown) {
            this.repaint();
         }
      }
   }

   Icon getDescendingIconForModelSort() {
      return this.modelSortDown;
   }

   void setAscendingIconForViewSort(Icon var1) {
      if (var1 != null) {
         Icon var2 = this.viewSortUp;
         this.viewSortUp = var1;
         if (var2 != this.viewSortUp) {
            this.repaint();
         }
      }
   }

   Icon getAscendingIconForViewSort() {
      return this.viewSortUp;
   }

   void setDescendingIconForViewSort(Icon var1) {
      if (var1 != null) {
         Icon var2 = this.viewSortDown;
         this.viewSortDown = var1;
         if (var2 != this.viewSortDown) {
            this.repaint();
         }
      }
   }

   Icon getDescendingIconForViewSort() {
      return this.viewSortDown;
   }

   private void refreshColumn(XTableColumn var1) {
      if (var1 != null) {
         var1.setResizable(true);
         var1.setMinWidth(this.oldMinValueOfLastVisibleCol);
      }
   }

   private int findLastVisibleColumn(XTable var1) {
      int var2 = -1;
      var2 = var1.getColumnCount() - 1;

      while (var2 >= 0 && var1.getColumn(var2).isHidden()) {
         var2--;
      }

      return var2;
   }

   private void setParameters(XTableColumn var1) {
      var1.setResizable(false);
      this.oldMinValueOfLastVisibleCol = var1.getMinWidth();
      var1.setMinWidth(75);
   }

   public Component getTableCellRendererComponent(JTable var1, Object var2, boolean var3, boolean var4, int var5, int var6) {
      if (var5 == -1 && var6 == 0) {
         this.refreshColumn(this.lvc);
         this.lastVisibleCol = this.findLastVisibleColumn((XTable)var1);
         if (this.lastVisibleCol > 0) {
            this.lvc = ((XTable)var1).getColumn(this.lastVisibleCol);
            this.setParameters(this.lvc);
         }
      }

      XTableHeader var7 = ((XTable)var1).getXTableHeader();
      XTableColumnModel var8 = ((XTable)var1).getXColumnModel();
      XTableColumn var9 = ((XTable)var1).getColumn(var6);
      this.header.setHorizontalAlignment(0);
      this.header.setEnabled(true);
      this.header.setBackground(var7.getBackground());
      this.header.setForeground(var7.getForeground());
      this.header.setFont(var7.getFont());
      this.header.setText(var2.toString());
      this.setBorder(this.br);
      Font var10 = this.header.getFont();
      int var11 = this.viewSort.getFont().getSize();
      if (var9.isStandStill()) {
         this.header.setEnabled(false);
      }

      switch (var9.getViewClickCount()) {
         case 0:
            this.viewSort.setIcon(null);
            this.viewSort.setText("");
            break;
         case 1:
            this.viewSort.setIcon(this.viewSortUp);
            if (var9.getViewSortOrder() > 0) {
               this.viewSort.setText("<html><b><font size=" + (var11 - 10) + "><sup>" + var9.getViewSortOrder() + "</sup></font></b></html>");
            }

            this.header.setFont(new Font(var10.getName(), 1, var10.getSize()));
            break;
         case 2:
            this.viewSort.setIcon(this.viewSortDown);
            if (var9.getViewSortOrder() > 0) {
               this.viewSort.setText("<html><b><font size=" + (var11 - 10) + "><sup>" + var9.getViewSortOrder() + "</sup></font></b></html>");
            }

            this.header.setFont(new Font(var10.getName(), 1, var10.getSize()));
      }

      var11 = this.modelSort.getFont().getSize();
      switch (var9.getModelClickCount()) {
         case 0:
            this.modelSort.setIcon(null);
            this.modelSort.setText("");
            break;
         case 1:
            this.modelSort.setIcon(this.modelSortUp);
            if (var9.getModelSortOrder() > 0) {
               this.modelSort.setText("<html><b><font size=" + (var11 - 10) + "><sup>" + var9.getModelSortOrder() + "</sup></font></b></html>");
            }

            this.header.setFont(new Font(var10.getName(), 1, var10.getSize()));
            break;
         case 2:
            this.modelSort.setIcon(this.modelSortDown);
            if (var9.getModelSortOrder() > 0) {
               this.modelSort.setText("<html><font size=" + (var11 - 10) + "><sup>" + var9.getModelSortOrder() + "</sup></font></html>");
            }

            this.header.setFont(new Font(var10.getName(), 1, var10.getSize()));
      }

      if (var6 == this.lastVisibleCol && this.rchc.isVisible()) {
         JPanel var12 = new JPanel();
         var12.setLayout(new BorderLayout());
         var12.add(this);
         Object var13 = null;
         if (this.pushed) {
            var13 = new BevelBorder(1);
         } else {
            var13 = new BevelBorder(0);
         }

         this.rchc.setBorder((Border)var13);
         var12.add("East", this.rchc);
         return var12;
      } else {
         return this;
      }
   }
}
