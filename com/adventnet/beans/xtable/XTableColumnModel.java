package com.adventnet.beans.xtable;

import com.adventnet.beans.xtable.events.ColumnViewEvent;
import com.adventnet.beans.xtable.events.ColumnViewListener;
import java.beans.PropertyChangeListener;
import java.util.EventListener;
import javax.swing.event.SwingPropertyChangeSupport;
import javax.swing.table.DefaultTableColumnModel;
import javax.swing.table.TableColumn;

public class XTableColumnModel extends DefaultTableColumnModel {
   private boolean addColumnEnabled = true;
   private String ADD_COLUMN_ENABLED_PROPERTY = "addColumnEnabled";
   private boolean removeColumnEnabled = true;
   private String REMOVE_COLUMN_ENABLED_PROPERTY = "removeColumnEnabled";
   private boolean moveColumnEnabled = true;
   private String MOVE_COLUMN_ENABLED_PROPERTY = "moveColumnEnabled";
   private boolean hideColumnEnabled = true;
   private String HIDE_COLUMN_ENABLED_PROPERTY = "hideColumnEnabled";
   protected SwingPropertyChangeSupport support = new SwingPropertyChangeSupport(this);
   protected XHeaderRenderer headerRenderer;
   // $VF: synthetic field
   static Class class$com$adventnet$beans$xtable$events$ColumnViewListener;

   public void setHeaderRenderer(XHeaderRenderer var1) {
      this.headerRenderer = var1;
   }

   public void addColumn(TableColumn var1) {
      if (this.isAddColumnEnabled()) {
         XTableColumn var2 = new XTableColumn(var1);
         this.addColumn(var2);
      }
   }

   public void addColumn(XTableColumn var1) {
      if (this.isAddColumnEnabled()) {
         var1.setHeaderRenderer(this.headerRenderer);
         super.addColumn(var1);
      }
   }

   public void setAddColumnEnabled(boolean var1) {
      boolean var2 = this.addColumnEnabled;
      this.addColumnEnabled = var1;
      this.support.firePropertyChange(this.ADD_COLUMN_ENABLED_PROPERTY, var2, this.addColumnEnabled);
   }

   public boolean isAddColumnEnabled() {
      return this.addColumnEnabled;
   }

   public void removeColumn(TableColumn var1) {
      if (this.isRemoveColumnEnabled()) {
         super.removeColumn(var1);
      }
   }

   public void setRemoveColumnEnabled(boolean var1) {
      boolean var2 = this.removeColumnEnabled;
      this.removeColumnEnabled = var1;
      this.support.firePropertyChange(this.REMOVE_COLUMN_ENABLED_PROPERTY, var2, this.removeColumnEnabled);
   }

   public boolean isRemoveColumnEnabled() {
      return this.removeColumnEnabled;
   }

   public void moveColumn(int var1, int var2) {
      if (this.isMoveColumnEnabled()) {
         super.moveColumn(var1, var2);
      }
   }

   public void setMoveColumnEnabled(boolean var1) {
      boolean var2 = this.moveColumnEnabled;
      this.moveColumnEnabled = var1;
      this.support.firePropertyChange(this.MOVE_COLUMN_ENABLED_PROPERTY, var2, this.moveColumnEnabled);
   }

   public boolean isMoveColumnEnabled() {
      return this.moveColumnEnabled;
   }

   public void setHideColumnEnabled(boolean var1) {
      boolean var2 = this.hideColumnEnabled;
      this.hideColumnEnabled = var1;
      this.support.firePropertyChange(this.HIDE_COLUMN_ENABLED_PROPERTY, var2, this.hideColumnEnabled);
   }

   public boolean isHideColumnEnabled() {
      return this.hideColumnEnabled;
   }

   public void hideColumn(int var1, int var2) {
      if (this.isHideColumnEnabled()) {
         for (int var3 = var1; var3 <= var2; var3++) {
            XTableColumn var4 = (XTableColumn)this.getColumn(var3);
            var4.hide();
         }

         ColumnViewEvent var5 = new ColumnViewEvent(this, var1, var2);
         this.fireColumnHiddenEvent(var5);
      }
   }

   public void hideColumn(int var1) {
      this.hideColumn(var1, var1);
   }

   public void showColumn(int var1, int var2) {
      for (int var3 = var1; var3 <= var2; var3++) {
         XTableColumn var4 = (XTableColumn)this.getColumn(var3);
         var4.show();
      }

      ColumnViewEvent var5 = new ColumnViewEvent(this, var1, var2);
      this.fireColumnShownEvent(var5);
   }

   public void showColumn(int var1) {
      this.showColumn(var1, var1);
   }

   public void fitToSize(int var1, int var2) {
      ((XTableColumn)this.getColumn(var1)).fitToSize(var2);
   }

   public void setNormalSize(int var1) {
      ((XTableColumn)this.getColumn(var1)).setNormalSize();
   }

   public XHeaderRenderer getXHeaderRenderer() {
      return this.headerRenderer;
   }

   public void addPropertyChangeListener(PropertyChangeListener var1) {
      this.support.addPropertyChangeListener(var1);
   }

   public void addPropertyChangeListener(String var1, PropertyChangeListener var2) {
      this.support.addPropertyChangeListener(var1, var2);
   }

   public void removePropertyChangeListener(PropertyChangeListener var1) {
      this.support.removePropertyChangeListener(var1);
   }

   public void removePropertyChangeListener(String var1, PropertyChangeListener var2) {
      this.support.removePropertyChangeListener(var1, var2);
   }

   public void addColumnViewListener(ColumnViewListener var1) {
      this.listenerList
         .add(
            class$com$adventnet$beans$xtable$events$ColumnViewListener == null
               ? (class$com$adventnet$beans$xtable$events$ColumnViewListener = class$("com.adventnet.beans.xtable.events.ColumnViewListener"))
               : class$com$adventnet$beans$xtable$events$ColumnViewListener,
            var1
         );
   }

   public void removeColumnViewListener(ColumnViewListener var1) {
      this.listenerList
         .remove(
            class$com$adventnet$beans$xtable$events$ColumnViewListener == null
               ? (class$com$adventnet$beans$xtable$events$ColumnViewListener = class$("com.adventnet.beans.xtable.events.ColumnViewListener"))
               : class$com$adventnet$beans$xtable$events$ColumnViewListener,
            var1
         );
   }

   void fireColumnShownEvent(ColumnViewEvent var1) {
      EventListener[] var2 = this.listenerList
         .getListeners(
            class$com$adventnet$beans$xtable$events$ColumnViewListener == null
               ? (class$com$adventnet$beans$xtable$events$ColumnViewListener = class$("com.adventnet.beans.xtable.events.ColumnViewListener"))
               : class$com$adventnet$beans$xtable$events$ColumnViewListener
         );

      for (int var3 = 0; var3 < var2.length; var3++) {
         ((ColumnViewListener)var2[var3]).columnShown(var1);
      }
   }

   void fireColumnHiddenEvent(ColumnViewEvent var1) {
      EventListener[] var2 = this.listenerList
         .getListeners(
            class$com$adventnet$beans$xtable$events$ColumnViewListener == null
               ? (class$com$adventnet$beans$xtable$events$ColumnViewListener = class$("com.adventnet.beans.xtable.events.ColumnViewListener"))
               : class$com$adventnet$beans$xtable$events$ColumnViewListener
         );

      for (int var3 = 0; var3 < var2.length; var3++) {
         ((ColumnViewListener)var2[var3]).columnHidden(var1);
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
