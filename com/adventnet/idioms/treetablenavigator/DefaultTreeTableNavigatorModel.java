package com.adventnet.idioms.treetablenavigator;

import com.adventnet.beans.rangenavigator.events.NavigationEvent;
import com.adventnet.beans.rangenavigator.events.NavigationListener;
import com.adventnet.beans.treetable.DefaultTreeTableModel;
import com.adventnet.beans.xtable.ModelException;
import com.adventnet.beans.xtable.SortColumn;
import java.util.EventListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.MutableTreeNode;
import javax.swing.tree.TreeNode;

public class DefaultTreeTableNavigatorModel extends DefaultTreeTableModel implements TreeTableNavigatorModel {
   private String dummy;
   private long pageLength = 10L;
   private long from;
   private long to;
   private long total;
   private SortColumn[] modelSortedCols;
   private SortColumn[] viewSortedCols;
   private boolean superCall = false;
   // $VF: synthetic field
   static Class class$com$adventnet$beans$rangenavigator$events$NavigationListener;

   public DefaultTreeTableNavigatorModel(TreeNode var1, String[] var2, String[] var3, String[] var4, Class[] var5) {
      super(var1, var2, var3, var4, var5);
      this.init();
   }

   private void init() {
      this.dummy = "";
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
      return super.getChildCount(this.getRoot());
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
            this.fireTreeStructureChanged(this, this.getPathToRoot((TreeNode)this.getRoot()), null, null);
         }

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
            this.fireTreeStructureChanged(this, this.getPathToRoot((TreeNode)this.getRoot()), null, null);
         }

         this.fireNavigationEvent();
      }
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

   public void sortView(Object var1, SortColumn[] var2) throws ModelException {
      this.viewSortedCols = var2;
      if (var2 != null) {
         this.superCall = true;
         if (var1 == this.getRoot()) {
            this.getTreeTableModelSorter().sort(this, var1, var2, null, (int)this.getStartIndex() - 1, (int)this.getEndIndex());
         } else {
            this.getTreeTableModelSorter().sort(this, var1, var2, null, 0, ((TreeNode)var1).getChildCount());
         }

         this.superCall = false;
         this.fireNavigationEvent();
      }
   }

   public void sortModel(Object var1, SortColumn[] var2) throws ModelException {
      this.modelSortedCols = var2;
      if (var2 != null) {
         this.superCall = true;
         this.getTreeTableModelSorter().sort(this, var1, var2, null, 0, ((TreeNode)var1).getChildCount());
         this.superCall = false;
         this.fireNavigationEvent();
      }
   }

   public SortColumn[] getViewSortedColumns() {
      return this.viewSortedCols;
   }

   public SortColumn[] getModelSortedColumns() {
      return this.modelSortedCols;
   }

   public int getChildCount(Object var1) {
      if (this.getRoot() != var1) {
         return super.getChildCount(var1);
      } else if (this.dummy != null && !this.superCall) {
         int var2 = (int)this.getEndIndex() - (int)this.getStartIndex();
         return var2 + 1;
      } else {
         return super.getChildCount(var1);
      }
   }

   public Object getChild(Object var1, int var2) {
      if (this.getRoot() == var1 && !this.superCall) {
         int var3 = var2 + (int)this.getStartIndex() - 1;
         return super.getChild(var1, var3);
      } else {
         return super.getChild(var1, var2);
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

   public void addNode(DefaultMutableTreeNode var1, MutableTreeNode var2) {
      var1.add(var2);
      this.adjustValues();
      this.fireNavigationEvent();
      this.fireTreeStructureChanged(this, this.getPathToRoot(var1), null, null);
   }

   public void removeNode(TreeNode var1) {
      this.superCall = true;
      this.removeNodeFromParent(var1);
      this.superCall = false;
      this.adjustValues();
      this.fireNavigationEvent();
      this.fireTreeStructureChanged(this, this.getPathToRoot((TreeNode)this.getRoot()), null, null);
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

   // $VF: synthetic method
   static Class class$(String var0) {
      try {
         return Class.forName(var0);
      } catch (ClassNotFoundException var2) {
         throw new NoClassDefFoundError(var2.getMessage());
      }
   }
}
