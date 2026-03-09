package com.adventnet.idioms.tablenavigator;

import com.adventnet.beans.rangenavigator.events.NavigationEvent;
import com.adventnet.beans.rangenavigator.events.NavigationListener;
import com.adventnet.beans.xtable.DefaultXTableModel;
import com.adventnet.beans.xtable.ModelException;
import com.adventnet.beans.xtable.SortColumn;
import java.util.EventListener;
import java.util.Vector;

public class DefaultTableNavigatorModel extends DefaultXTableModel implements TableNavigatorModel {
   private String dummy;
   private long pageLength = 10L;
   private long from = 1L;
   private long to = 20L;
   private SortColumn[] modelSortedCols;
   private SortColumn[] viewSortedCols;
   private boolean superCall = true;
   // $VF: synthetic field
   static Class class$com$adventnet$beans$rangenavigator$events$NavigationListener;

   public DefaultTableNavigatorModel() {
      this(20, 4);
   }

   public DefaultTableNavigatorModel(int var1, int var2) {
      super(var1, var2);
      this.superCall = false;
      this.dummy = "";
      this.init();
   }

   public DefaultTableNavigatorModel(Vector var1, Vector var2) {
      super(var1, var2);
      this.superCall = false;
      this.dummy = "";
      this.init();
   }

   public DefaultTableNavigatorModel(Object[][] var1, Object[] var2) {
      super(var1, var2);
      this.superCall = false;
      this.dummy = "";
      this.init();
   }

   private void init() {
      if (this.getTotalRecordsCount() == 0L) {
         this.from = 0L;
         this.to = 0L;
      } else {
         this.from = 1L;
         this.to = this.from + this.pageLength - 1L;
         if (this.to > this.getTotalRecordsCount()) {
            this.to = this.getTotalRecordsCount();
         }
      }

      this.showRange(this.getStartIndex(), this.getEndIndex());
   }

   public long getPageLength() {
      return this.pageLength;
   }

   public long getStartIndex() {
      return this.from;
   }

   public long getEndIndex() {
      return this.to;
   }

   public long getTotalRecordsCount() {
      return super.getRowCount();
   }

   public void setPageLength(long var1) {
      if (this.pageLength != var1) {
         if (this.validate(this.from, this.to, this.getTotalRecordsCount(), var1)) {
            this.pageLength = var1;
            this.to = this.from + var1 - 1L;
            if (this.to > this.getTotalRecordsCount()) {
               this.to = this.getTotalRecordsCount();
            }

            this.adjustValues();
         }

         this.fireTableDataChanged();
         this.fireNavigationEvent();
      }
   }

   public void showRange(long var1, long var3) {
      if (this.from != var1 || this.to != var3) {
         if (this.validate(var1, var3, this.getTotalRecordsCount(), this.pageLength)) {
            this.from = var1;
            this.to = var3;
            if (this.to > this.getTotalRecordsCount()) {
               this.to = this.getTotalRecordsCount();
            }

            this.pageLength = this.to - this.from + 1L;
            this.adjustValues();
         }

         this.fireTableDataChanged();
         this.fireNavigationEvent();
      }
   }

   public int getRowCount() {
      return this.dummy != null && !this.superCall && this.getTotalRecordsCount() != 0L
         ? (int)this.getEndIndex() - (int)this.getStartIndex() + 1
         : super.getRowCount();
   }

   public Object getValueAt(int var1, int var2) {
      if (this.dummy != null && !this.superCall && this.getTotalRecordsCount() != 0L) {
         int var3 = var1 + (int)this.getStartIndex() - 1;
         return super.getValueAt(var3, var2);
      } else {
         return super.getValueAt(var1, var2);
      }
   }

   public void setValueAt(Object var1, int var2, int var3) {
      if (this.dummy == null || this.superCall || this.getTotalRecordsCount() == 0L) {
         super.setValueAt(var1, var2, var3);
      }

      int var4 = var2 + (int)this.getStartIndex() - 1;
      super.setValueAt(var1, var4, var3);
   }

   public void addNavigationListener(NavigationListener var1) {
      this.listenerList
         .add(
            class$com$adventnet$beans$rangenavigator$events$NavigationListener == null
               ? (class$com$adventnet$beans$rangenavigator$events$NavigationListener = class$("com.adventnet.beans.rangenavigator.events.NavigationListener"))
               : class$com$adventnet$beans$rangenavigator$events$NavigationListener,
            var1
         );
   }

   public void removeNavigationListener(NavigationListener var1) {
      this.listenerList
         .remove(
            class$com$adventnet$beans$rangenavigator$events$NavigationListener == null
               ? (class$com$adventnet$beans$rangenavigator$events$NavigationListener = class$("com.adventnet.beans.rangenavigator.events.NavigationListener"))
               : class$com$adventnet$beans$rangenavigator$events$NavigationListener,
            var1
         );
   }

   private void fireNavigationEvent() {
      EventListener[] var1 = this.listenerList
         .getListeners(
            class$com$adventnet$beans$rangenavigator$events$NavigationListener == null
               ? (class$com$adventnet$beans$rangenavigator$events$NavigationListener = class$("com.adventnet.beans.rangenavigator.events.NavigationListener"))
               : class$com$adventnet$beans$rangenavigator$events$NavigationListener
         );

      for (int var2 = 0; var2 < var1.length; var2++) {
         NavigationListener var3 = (NavigationListener)var1[var2];
         var3.navigationChanged(new NavigationEvent(this));
      }
   }

   public void sortModel(SortColumn[] var1) throws ModelException {
      DefaultXTableModel var2 = new DefaultXTableModel(super.getDataVector(), super.columnIdentifiers);
      this.modelSortedCols = var1;
      if (var1 != null) {
         DefaultXTableModel var3 = (DefaultXTableModel)this.getTableModelSorter().sortModel(var2, var1, null);

         for (int var4 = 0; var4 < var3.getRowCount(); var4++) {
            for (int var5 = 0; var5 < var3.getColumnCount(); var5++) {
               super.setValueAt(var3.getValueAt(var4, var5), var4, var5);
            }
         }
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

   public SortColumn[] getModelSortedColumns() {
      return this.modelSortedCols;
   }

   public void addRow(Object[] var1) {
      this.superCall = true;
      super.addRow(var1);
      this.superCall = false;
      this.adjustValues();
      this.fireNavigationEvent();
   }

   public void removeRow(int var1) {
      this.superCall = true;
      super.removeRow(var1);
      this.superCall = false;
      this.adjustValues();
      this.fireNavigationEvent();
   }

   private void adjustValues() {
      if (this.getTotalRecordsCount() == 0L) {
         this.from = 0L;
         this.to = 0L;
      } else {
         if (this.from <= 0L && this.getTotalRecordsCount() > 0L) {
            this.from = 1L;
            this.to = this.from + this.pageLength - 1L;
         }

         if (this.to > this.getTotalRecordsCount()) {
            this.to = this.getTotalRecordsCount();
            this.from = this.to - this.pageLength;
            if (this.from < 0L) {
               this.from = this.getTotalRecordsCount() > 0L ? 1L : 0L;
            }
         }

         if (this.to - this.from + 1L < this.pageLength && this.getTotalRecordsCount() - this.pageLength < this.from) {
            this.to = this.getTotalRecordsCount();
         }
      }
   }

   public boolean validate(long var1, long var3, long var5, long var7) {
      if (var1 >= 0L && var3 >= 0L && var7 > 0L && var5 >= 0L) {
         if ((var1 == 0L || var3 == 0L) && var5 != 0L) {
            return false;
         } else {
            return var1 > var3 ? false : var5 >= var1;
         }
      } else {
         return false;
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
}
