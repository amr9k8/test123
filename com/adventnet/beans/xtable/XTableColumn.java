package com.adventnet.beans.xtable;

import java.beans.BeanInfo;
import java.beans.Introspector;
import java.beans.PropertyChangeListener;
import java.beans.PropertyDescriptor;
import java.lang.reflect.Method;
import javax.swing.event.SwingPropertyChangeSupport;
import javax.swing.table.TableCellEditor;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;

public class XTableColumn extends TableColumn {
   private int sortType;
   private boolean hidden;
   private boolean standStill;
   private boolean dummy;
   private boolean viewSortEnabled;
   private boolean modelSortEnabled;
   private SwingPropertyChangeSupport support;
   private int oldMinWidth;
   private int oldMaxWidth;
   private int oldWidth;
   private int viewClickCount;
   private int modelClickCount;
   private int viewSortOrder = -1;
   private int modelSortOrder = -1;
   private boolean allowClearSort = false;
   private boolean mandatoryColumn = false;

   public XTableColumn() {
      this(0);
   }

   public XTableColumn(int var1) {
      this(var1, 75, null, null);
   }

   public XTableColumn(int var1, int var2) {
      this(var1, var2, null, null);
   }

   public XTableColumn(int var1, int var2, TableCellRenderer var3, TableCellEditor var4) {
      super(var1, var2, var3, var4);
      this.support = new SwingPropertyChangeSupport(this);
   }

   public XTableColumn(TableColumn var1) {
      Method var2 = null;
      Method var3 = null;

      try {
         BeanInfo var4 = Introspector.getBeanInfo(var1.getClass());
         PropertyDescriptor[] var5 = var4.getPropertyDescriptors();

         for (int var6 = 0; var6 < var5.length; var6++) {
            var2 = var5[var6].getReadMethod();
            if (var2 != null) {
               Object var7 = var2.invoke(var1, null);
               var3 = var5[var6].getWriteMethod();
               if (var3 != null) {
                  var3.invoke(this, var7);
               }
            }
         }
      } catch (Exception var8) {
         throw new RuntimeException(var8);
      }
   }

   void show() {
      if (this.isHidden()) {
         this.setMinWidth(this.oldMinWidth);
         this.setMaxWidth(this.oldMaxWidth);
         this.setWidth(this.oldWidth);
         this.setPreferredWidth(this.oldWidth);
         this.setHidden(false);
      }
   }

   void hide() {
      if (!this.isHidden()) {
         this.oldMinWidth = this.getMinWidth();
         this.oldMaxWidth = this.getMaxWidth();
         this.oldWidth = this.getWidth();
         this.setMinWidth(0);
         this.setMaxWidth(0);
         this.setWidth(0);
         this.setHidden(true);
      }
   }

   void setHidden(boolean var1) {
      boolean var2 = this.hidden;
      this.hidden = var1;
      this.support.firePropertyChange("hidden", var2, this.hidden);
   }

   public boolean isHidden() {
      return this.hidden;
   }

   public void setStandStill(boolean var1) {
      boolean var2 = this.standStill;
      this.standStill = var1;
      this.support.firePropertyChange("standStill", var2, this.standStill);
   }

   public boolean isStandStill() {
      return this.standStill;
   }

   void fitToSize(int var1) {
      this.setPreferredWidth(var1);
   }

   void setNormalSize() {
      this.setPreferredWidth(75);
   }

   public void setSortEnabled(boolean var1) {
      this.setViewSortEnabled(var1);
      this.setModelSortEnabled(var1);
   }

   public void setViewSortEnabled(boolean var1) {
      this.viewSortEnabled = var1;
   }

   public boolean isViewSortEnabled() {
      return this.viewSortEnabled;
   }

   public void setModelSortEnabled(boolean var1) {
      this.modelSortEnabled = var1;
   }

   public boolean isModelSortEnabled() {
      return this.modelSortEnabled;
   }

   public boolean isSortEnabled() {
      return this.modelSortEnabled && this.viewSortEnabled;
   }

   public void setSortType(int var1) {
      int var2 = this.sortType;
      this.sortType = var1;
      this.support.firePropertyChange("standStill", var2, this.sortType);
   }

   public int getSortType() {
      return this.sortType;
   }

   public void setDummy(boolean var1) {
      boolean var2 = this.dummy;
      this.dummy = var1;
      this.support.firePropertyChange("dummy", var2, this.dummy);
   }

   public boolean isDummy() {
      return this.dummy;
   }

   public synchronized void addPropertyChangeListener(PropertyChangeListener var1) {
      super.addPropertyChangeListener(var1);
      if (this.support == null) {
         this.support = new SwingPropertyChangeSupport(this);
      }

      this.support.addPropertyChangeListener(var1);
   }

   public synchronized void removePropertyChangeListener(PropertyChangeListener var1) {
      super.removePropertyChangeListener(var1);
      if (this.support != null) {
         this.support.removePropertyChangeListener(var1);
      }
   }

   public synchronized PropertyChangeListener[] getPropertyChangeListeners() {
      PropertyChangeListener[] var1 = super.getPropertyChangeListeners();
      Object var2 = null;
      if (this.support == null) {
         var2 = new PropertyChangeListener[0];
      } else {
         var2 = this.support.getPropertyChangeListeners();
      }

      PropertyChangeListener[] var3 = new PropertyChangeListener[var1.length + ((Object[])var2).length];
      int var4 = 0;

      for (var4 = 0; var4 < var1.length; var4++) {
         var3[var4] = var1[var4];
      }

      for (int var5 = 0; var5 < ((Object[])var2).length; var5++) {
         var3[var4++] = (PropertyChangeListener)((Object[])var2)[var4];
      }

      return var3;
   }

   void incrementViewClickCount() {
      this.viewClickCount = ++this.viewClickCount % 3;
      if (!this.allowClearSort && this.viewClickCount == 0) {
         this.viewClickCount = 1;
      }
   }

   int getViewClickCount() {
      return this.viewClickCount;
   }

   void setViewClickCount(int var1) {
      this.viewClickCount = var1;
   }

   void incrementModelClickCount() {
      this.modelClickCount = ++this.modelClickCount % 3;
      if (!this.allowClearSort && this.modelClickCount == 0) {
         this.modelClickCount = 1;
      }
   }

   int getModelClickCount() {
      return this.modelClickCount;
   }

   void setModelClickCount(int var1) {
      this.modelClickCount = var1;
   }

   void setViewSortOrder(int var1) {
      this.viewSortOrder = var1;
   }

   int getViewSortOrder() {
      return this.viewSortOrder;
   }

   void setModelSortOrder(int var1) {
      this.modelSortOrder = var1;
   }

   int getModelSortOrder() {
      return this.modelSortOrder;
   }

   public void allowToClearSort(boolean var1) {
      this.allowClearSort = var1;
   }

   public boolean isClearSortAllowed() {
      return this.allowClearSort;
   }

   public void setMandatoryColumn(boolean var1) {
      this.mandatoryColumn = var1;
   }

   public boolean isMandatoryColumn() {
      return this.mandatoryColumn;
   }
}
