package com.adventnet.idioms.tablenavigator;

import com.adventnet.beans.xtable.XTable;
import com.adventnet.beans.xtable.events.ColumnSortedListener;
import com.adventnet.beans.xtable.events.ColumnViewListener;
import java.awt.Color;
import javax.swing.Icon;
import javax.swing.event.TableModelListener;

public class TableNavigator extends NavigationView {
   protected XTable xt;
   private TableModelListener modelListener;
   private TableNavigatorModel tableNavigatorModel;

   public TableNavigator() {
      this(new DefaultTableNavigatorModel());
   }

   public TableNavigator(TableNavigatorModel var1) {
      this.init(var1);
   }

   private void init(TableNavigatorModel var1) {
      this.xt = new XTable();
      this.add(this.xt);
      this.setModel(var1);
   }

   public TableNavigatorModel getModel() {
      return this.tableNavigatorModel;
   }

   public XTable getXTable() {
      return this.xt;
   }

   public void setModel(TableNavigatorModel var1) {
      this.tableNavigatorModel = var1;
      this.xt.setModel(var1);
      this.rangeNavigator.setModel(var1);
   }

   public void addColumnViewListener(ColumnViewListener var1) {
      this.xt.addColumnViewListener(var1);
   }

   public void removeColumnViewListener(ColumnViewListener var1) {
      this.xt.removeColumnViewListener(var1);
   }

   public void addColumnSortedListener(ColumnSortedListener var1) {
      this.xt.addColumnSortedListener(var1);
   }

   public void removeColumnSortedListener(ColumnSortedListener var1) {
      this.xt.removeColumnSortedListener(var1);
   }

   public void setTableEditable(boolean var1) {
      this.xt.setEditable(var1);
   }

   public boolean isTableEditable() {
      return this.xt.isEditable();
   }

   public void setFitToSizeEnabled(boolean var1) {
      this.xt.setFitToSizeEnabled(var1);
      if (var1) {
         this.getScrollPane().setHorizontalScrollBarPolicy(30);
      } else {
         this.getScrollPane().setHorizontalScrollBarPolicy(31);
      }
   }

   public boolean isFitToSizeEnabled() {
      return this.xt.isFitToSizeEnabled();
   }

   public void setRightCornerHeaderComponentIcon(Icon var1) {
      this.xt.setRightCornerHeaderComponentIcon(var1);
   }

   public Icon getRightCornerHeaderComponentIcon() {
      return this.xt.getRightCornerHeaderComponentIcon();
   }

   public void setRightCornerHeaderComponentVisible(boolean var1) {
      this.xt.setRightCornerHeaderComponentVisible(var1);
   }

   public boolean isRightCornerHeaderComponentVisible() {
      return this.xt.isRightCornerHeaderComponentVisible();
   }

   public void setRowStripsEnabled(boolean var1) {
      this.xt.setRowStripsEnabled(var1);
   }

   public boolean isRowStripsEnabled() {
      return this.xt.isRowStripsEnabled();
   }

   public void setStripColor1(Color var1) {
      this.xt.setStripColor1(var1);
   }

   public Color getStripColor1() {
      return this.xt.getStripColor1();
   }

   public void setStripColor2(Color var1) {
      this.xt.setStripColor2(var1);
   }

   public Color getStripColor2() {
      return this.xt.getStripColor2();
   }

   public void setAscendingIconForModelSort(Icon var1) {
      this.xt.setAscendingIconForModelSort(var1);
   }

   public Icon getAscendingIconForModelSort() {
      return this.xt.getAscendingIconForModelSort();
   }

   public void setDescendingIconForModelSort(Icon var1) {
      this.xt.setDescendingIconForModelSort(var1);
   }

   public Icon getDescendingIconForModelSort() {
      return this.xt.getDescendingIconForModelSort();
   }

   public void setAscendingIconForViewSort(Icon var1) {
      this.xt.setAscendingIconForViewSort(var1);
   }

   public Icon getAscendingIconForViewSort() {
      return this.xt.getAscendingIconForViewSort();
   }

   public void setDescendingIconForViewSort(Icon var1) {
      this.xt.setDescendingIconForViewSort(var1);
   }

   public Icon getDescendingIconForViewSort() {
      return this.xt.getDescendingIconForViewSort();
   }
}
