package com.adventnet.beans.xtable;

import java.util.Vector;
import javax.swing.table.DefaultTableModel;

public class DefaultXTableModel extends DefaultTableModel implements XTableModel {
   private DefaultTableModelSorter ds = new DefaultTableModelSorter();
   private SortColumn[] modelSortedCols;
   private SortColumn[] viewSortedCols;
   private TableModelSorter tableModelSorter;
   private boolean editable = true;

   public DefaultXTableModel() {
      this(4, 4);
   }

   public DefaultXTableModel(int var1, int var2) {
      super(var1, var2);
      this.setTableModelSorter(this.ds);
   }

   public DefaultXTableModel(Vector var1, Vector var2) {
      super(var1, var2);
      this.setTableModelSorter(this.ds);
   }

   public DefaultXTableModel(Object[][] var1, Object[] var2) {
      super(var1, var2);
      this.setTableModelSorter(this.ds);
   }

   public void setTableModelSorter(TableModelSorter var1) {
      if (var1 != null && var1 != this.getTableModelSorter()) {
         this.tableModelSorter = var1;
      }
   }

   public TableModelSorter getTableModelSorter() {
      return this.tableModelSorter;
   }

   public SortColumn[] getModelSortedColumns() {
      return this.modelSortedCols;
   }

   public void sortModel(SortColumn[] var1) throws ModelException {
      this.modelSortedCols = var1;
      if (var1 != null) {
         this.getTableModelSorter().sortModel(this, var1, null);
      }
   }

   public void sortView(SortColumn[] var1) throws ModelException {
      this.viewSortedCols = var1;
      if (var1 != null) {
         this.getTableModelSorter().sortView(this, var1, null);
      }
   }

   public SortColumn[] getViewSortedColumns() {
      return this.viewSortedCols;
   }
}
