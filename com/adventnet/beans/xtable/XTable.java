package com.adventnet.beans.xtable;

import com.adventnet.beans.xtable.events.ColumnSortedEvent;
import com.adventnet.beans.xtable.events.ColumnSortedListener;
import com.adventnet.beans.xtable.events.ColumnViewListener;
import com.adventnet.renderers.RowStripingRenderer;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.EventListener;
import java.util.HashMap;
import java.util.Locale;
import java.util.Vector;
import javax.swing.Icon;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.border.Border;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;

public class XTable extends JTable implements ColumnSortedListener {
   private boolean single_sort = false;
   private boolean multiple_sort = false;
   private Cursor prevTableCursor;
   private Cursor prevHeaderCursor;
   private Dimension oldCellSpacing;
   private boolean editable = true;
   private int resizeMode;
   private boolean fitToSizeEnabled = false;
   private Graphics graph;
   protected RowStripingRenderer rowStripRenderer;
   protected boolean rowStripsEnabled;
   private XTableColumn prevSortedCol;
   private Locale sortLocale;
   protected XHeaderRenderer hr = new XHeaderRenderer();
   private XTable.HeaderClickHandler hchandler = new XTable.HeaderClickHandler();
   // $VF: synthetic field
   static Class class$com$adventnet$beans$xtable$events$ColumnSortedListener;

   public XTable() {
      this(4, 4);
   }

   public XTable(XTableModel var1) {
      this(var1, null, null);
   }

   public XTable(XTableModel var1, XTableColumnModel var2) {
      this(var1, var2, null);
   }

   public XTable(XTableModel var1, XTableColumnModel var2, ListSelectionModel var3) {
      super(var1, var2, var3);
      if (var2 == null) {
         this.createXColumnModel();
      }

      this.initialize();
   }

   public XTable(int var1, int var2) {
      this(new DefaultXTableModel(var1, var2));
   }

   public XTable(Vector var1, Vector var2) {
      this(new DefaultXTableModel(var1, var2));
   }

   public XTable(Object[][] var1, Object[] var2) {
      this(new DefaultXTableModel(var1, var2));
   }

   public void paint(Graphics var1) {
      if (this.graph == null && this.isFitToSizeEnabled()) {
         this.graph = var1;
         this.fitToSizeAll();
      }

      this.graph = var1;
      super.paint(var1);
   }

   void initialize() {
      this.resizeMode = this.getAutoResizeMode();
      this.addColumnSortedListener(this);
      this.rowStripRenderer = new RowStripingRenderer(Color.lightGray, Color.white);
      this.setAutoCreateColumnsFromModel(false);
      this.setTableHeader(new XTableHeader(this.getColumnModel()));
      this.getXTableHeader().addMouseListener(this.hchandler);
   }

   public void setMandatoryColumn(int var1, boolean var2) {
      this.getColumn(var1).setMandatoryColumn(var2);
   }

   public void setMandatoryColumn(Object var1, boolean var2) {
      int var3 = this.getColumnModel().getColumnIndex(var1);
      this.getColumn(var3).setMandatoryColumn(var2);
   }

   public RightCornerHeaderComponent getRightCornerHeaderComponent() {
      return this.hr.getRightCornerHeaderComponent();
   }

   public Icon getRightCornerHeaderComponentIcon() {
      return this.getRightCornerHeaderComponent().getIcon();
   }

   public void setRightCornerHeaderComponentIcon(Icon var1) {
      if (var1 != null) {
         this.getRightCornerHeaderComponent().setIcon(var1);
      }
   }

   public void setRightCornerHeaderComponentVisible(boolean var1) {
      this.hr.getRightCornerHeaderComponent().setVisible(var1);
      this.getXTableHeader().repaint();
   }

   public boolean isRightCornerHeaderComponentVisible() {
      return this.hr.getRightCornerHeaderComponent().isVisible();
   }

   public void setHeaderBorder(Border var1) {
      this.hr.setHeaderBorder(var1);
   }

   public void setHeaderHeight(int var1) {
      XTableHeader var2 = this.getXTableHeader();
      var2.setHeight(var1);
   }

   public int getHeaderHeight() {
      XTableHeader var1 = this.getXTableHeader();
      return var1.getHeight();
   }

   public void setAscendingIconForModelSort(Icon var1) {
      this.hr.setAscendingIconForModelSort(var1);
   }

   public Icon getAscendingIconForModelSort() {
      return this.hr.getAscendingIconForModelSort();
   }

   public void setDescendingIconForModelSort(Icon var1) {
      this.hr.setDescendingIconForModelSort(var1);
   }

   public Icon getDescendingIconForModelSort() {
      return this.hr.getDescendingIconForModelSort();
   }

   public void setAscendingIconForViewSort(Icon var1) {
      this.hr.setAscendingIconForViewSort(var1);
   }

   public Icon getAscendingIconForViewSort() {
      return this.hr.getAscendingIconForViewSort();
   }

   public void setDescendingIconForViewSort(Icon var1) {
      this.hr.setDescendingIconForViewSort(var1);
   }

   public Icon getDescendingIconForViewSort() {
      return this.hr.getDescendingIconForViewSort();
   }

   public void allowToClearSort(boolean var1) {
      for (int var2 = 0; var2 < this.getColumnCount(); var2++) {
         this.getColumn(var2).allowToClearSort(var1);
      }
   }

   private void sort(int var1, SortColumn[] var2) throws ModelException {
      ColumnSortedEvent var3 = new ColumnSortedEvent(
         this, ((XTableModel)this.getModel()).getModelSortedColumns(), ((XTableModel)this.getModel()).getViewSortedColumns(), var1
      );
      this.fireBeforeColumnSortedEvent(var3);
      SortColumn[] var4 = null;
      if (var2 != null) {
         var4 = new SortColumn[var2.length];
         this.sortColumnArrayCopy(var2, var4);
      }

      var2 = this.convertViewIndexesIntoModelIndexes(var2);
      if (var1 == 0) {
         ((XTableModel)this.getModel()).sortView(var2);
         ColumnSortedEvent var5 = new ColumnSortedEvent(this, null, var4, var1);
         this.fireAfterColumnSortedEvent(var5);
      } else if (var1 == 1) {
         ((XTableModel)this.getModel()).sortModel(var2);
         ColumnSortedEvent var7 = new ColumnSortedEvent(this, var4, null, var1);
         this.fireAfterColumnSortedEvent(var7);
      }
   }

   public void sort(SortColumn[] var1, int var2) throws ModelException {
      this.restoreDefaultValuesForAllColumns();
      if (var1 != null) {
         if (var1.length > 1) {
            this.multiple_sort = true;
            this.single_sort = false;
            this.prevSortedCol = null;
         } else {
            this.single_sort = true;
            this.multiple_sort = false;
            this.prevSortedCol = this.getColumn(var1[0].getColumnIndex());
         }
      }

      switch (var2) {
         case 0:
            if (var1 != null && this.multiple_sort) {
               this.setViewSortNumbering(var1);
            }
            break;
         case 1:
            if (var1 != null && this.multiple_sort) {
               this.setModelSortNumbering(var1);
            }
      }

      for (int var3 = 0; var3 < var1.length; var3++) {
         XTableColumn var4 = this.getColumn(var1[var3].getColumnIndex());
         var4.setSortType(var2);
         if (var2 == 0 && var4.getViewClickCount() == 0) {
            var4.setViewClickCount(var1[var3].isAscending() ? 1 : 2);
         } else if (var2 == 1 && var4.getModelClickCount() == 0) {
            var4.setModelClickCount(var1[var3].isAscending() ? 1 : 2);
         }
      }

      this.sort(var2, var1);
   }

   private void sortColumnArrayCopy(SortColumn[] var1, SortColumn[] var2) {
      for (int var3 = 0; var3 < var1.length; var3++) {
         var2[var3] = new SortColumn(var1[var3].getColumnIndex(), var1[var3].isAscending());
      }
   }

   private SortColumn[] convertModelIndexesToViewIndex(SortColumn[] var1) {
      if (var1 != null) {
         for (int var2 = 0; var2 < var1.length; var2++) {
            int var3 = var1[var2].getColumnIndex();
            var1[var2].setColumnIndex(this.convertColumnIndexToView(var3));
         }
      }

      return var1;
   }

   private SortColumn[] convertViewIndexesIntoModelIndexes(SortColumn[] var1) {
      if (var1 != null) {
         for (int var2 = 0; var2 < var1.length; var2++) {
            int var3 = var1[var2].getColumnIndex();
            var1[var2].setColumnIndex(this.convertColumnIndexToModel(var3));
         }
      }

      return var1;
   }

   private void createXColumnModel() {
      XTableColumnModel var1 = new XTableColumnModel();
      var1.setHeaderRenderer(this.hr);
      this.setColumnModel(var1);
      this.createDefaultColumnsFromModel();
   }

   public void setModel(XTableModel var1) {
      super.setModel(var1);
      this.createXColumnModel();
   }

   public Object getValueAt(int var1, int var2) {
      return this.getColumn(var2).isDummy() ? null : super.getValueAt(var1, var2);
   }

   public void setValueAt(Object var1, int var2, int var3) {
      if (!this.getColumn(var3).isDummy()) {
         super.setValueAt(var1, var2, var3);
         if (this.isFitToSizeEnabled()) {
            this.fitToSizeAll();
         }
      }
   }

   public void addDummyColumn(Object var1) {
      XTableColumn var2 = new XTableColumn();
      if (var1 != null) {
         var2.setHeaderValue(var1);
      }

      var2.setDummy(true);
      this.addColumn(var2);
   }

   public void addDummyColumnAt(Object var1, int var2) {
      XTableColumn var3 = new XTableColumn();
      if (var1 != null) {
         var3.setHeaderValue(var1);
      }

      var3.setDummy(true);
      this.addColumn(var3);
      this.moveColumn(this.getColumnCount() - 1, var2);
   }

   public void addColumn(TableColumn var1) {
      XTableColumn var2 = new XTableColumn(var1);
      if (this.getColumnModel() instanceof XTableColumnModel) {
         this.addColumn(var2);
      }
   }

   public void addColumn(XTableColumn var1) {
      if (var1.getHeaderValue() == null) {
         int var2 = var1.getModelIndex();
         String var3 = this.getModel().getColumnName(var2);
         var1.setHeaderValue(var3);
      }

      this.getXColumnModel().addColumn(var1);
   }

   public void addColumnAt(int var1, TableColumn var2) {
      this.addColumn(var2);
      this.moveColumn(this.getColumnCount() - 1, var1);
   }

   public void addColumnAt(int var1, XTableColumn var2) {
      this.addColumn(var2);
      this.moveColumn(this.getColumnCount() - 1, var1);
   }

   public void addColumnAtZerothIndex(TableColumn var1) {
      this.addColumn(var1);
      this.moveColumn(this.getColumnCount() - 1, 0);
   }

   public void addColumnAtZerothIndex(XTableColumn var1) {
      this.addColumn(var1);
      this.moveColumn(this.getColumnCount() - 1, 0);
   }

   public void addColumnAtAnchorIndex(TableColumn var1, boolean var2) {
      this.addColumn(var1);
      int var3 = 0;
      if (var2) {
         var3 = this.getSelectionModel().getAnchorSelectionIndex() - 1;
      } else {
         var3 = this.getSelectionModel().getAnchorSelectionIndex() + 1;
      }

      this.moveColumn(this.getColumnCount() - 1, var3);
   }

   public void removeColumnAt(int var1) {
      super.removeColumn(this.getColumn(var1));
   }

   public void addColumnAtAnchorIndex(XTableColumn var1, boolean var2) {
      this.addColumn(var1);
      int var3 = 0;
      if (var2) {
         var3 = this.getSelectionModel().getAnchorSelectionIndex() - 1;
      } else {
         var3 = this.getSelectionModel().getAnchorSelectionIndex() + 1;
      }

      this.moveColumn(this.getColumnCount() - 1, var3);
   }

   public void hideColumn(String var1) {
      for (int var2 = 0; var2 < this.getColumnCount(); var2++) {
         if (this.getColumn(var2).getHeaderValue().equals(var1)) {
            this.hideColumn(var2);
         }
      }
   }

   public void hideColumnByIdentifier(Object var1) {
      int var2 = this.getXColumnModel().getColumnIndex(var1);
      this.hideColumn(var2);
   }

   public void hideColumn(int var1) {
      this.getXColumnModel().hideColumn(var1);
   }

   public void hideColumn(int var1, int var2) {
      this.getXColumnModel().hideColumn(var1, var2);
   }

   public void showColumn(int var1) {
      this.getXColumnModel().showColumn(var1);
   }

   public void showColumn(String var1) {
      for (int var2 = 0; var2 < this.getColumnCount(); var2++) {
         if (this.getColumn(var2).getHeaderValue().equals(var1)) {
            this.showColumn(var2);
         }
      }
   }

   public void showColumnByIdentifier(Object var1) {
      int var2 = this.getXColumnModel().getColumnIndex(var1);
      this.showColumn(var2);
   }

   public void setEditable(boolean var1) {
      this.editable = var1;
   }

   public boolean isEditable() {
      return this.editable;
   }

   public boolean isCellEditable(int var1, int var2) {
      return !this.isEditable() ? false : super.isCellEditable(var1, var2);
   }

   public String[] getHeaderNames() {
      String[] var1 = new String[this.getColumnCount()];

      for (int var2 = 0; var2 < this.getColumnCount(); var2++) {
         var1[var2] = this.getColumn(var2).getHeaderValue().toString();
      }

      return var1;
   }

   public XTableColumn[] getVisibleColumns() {
      int var1 = this.getVisibleColumnCount();
      XTableColumn[] var2 = new XTableColumn[var1];
      int var3 = 0;

      for (int var4 = 0; var4 < this.getColumnCount(); var4++) {
         if (!this.getColumn(var4).isHidden()) {
            var2[var3++] = this.getColumn(var4);
         }
      }

      return var2;
   }

   private int getVisibleColumnCount() {
      int var1 = 0;

      for (int var2 = 0; var2 < this.getColumnCount(); var2++) {
         if (!this.getColumn(var2).isHidden()) {
            var1++;
         }
      }

      return var1;
   }

   public String[] getVisibleHeaderNames() {
      int var1 = this.getVisibleColumnCount();
      String[] var2 = new String[var1];
      int var3 = 0;

      for (int var4 = 0; var4 < this.getColumnCount(); var4++) {
         if (!this.getColumn(var4).isHidden()) {
            var2[var3++] = this.getColumn(var4).getHeaderValue().toString();
         }
      }

      return var2;
   }

   public XTableColumn getColumn(int var1) {
      return (XTableColumn)this.getColumnModel().getColumn(var1);
   }

   public XTableColumnModel getXColumnModel() {
      return (XTableColumnModel)this.getColumnModel();
   }

   public XTableHeader getXTableHeader() {
      return (XTableHeader)this.getTableHeader();
   }

   public void setStandStill(int var1, int var2, boolean var3) {
      for (int var4 = var1; var4 <= var2; var4++) {
         this.getXTableHeader().setStandStill(var4, var3);
      }
   }

   public void setStandStill(int var1, boolean var2) {
      this.setStandStill(var1, var1, var2);
   }

   public boolean isStandStill(int var1) {
      return this.getXTableHeader().isStandStill(var1);
   }

   public void setFitToSizeEnabled(boolean var1) {
      if (var1 != this.isFitToSizeEnabled()) {
         boolean var2 = this.fitToSizeEnabled;
         this.fitToSizeEnabled = var1;
         if (!this.isFitToSizeEnabled()) {
            this.setNormalSizeAll();
         } else {
            this.fitToSizeAll();
         }

         this.firePropertyChange("fitToSizeEnabled", var2, this.fitToSizeEnabled);
         this.updateUI();
      }
   }

   public boolean isFitToSizeEnabled() {
      return this.fitToSizeEnabled;
   }

   private void fitToSizeAll() {
      if (this.isFitToSizeEnabled()) {
         this.resizeMode = this.getAutoResizeMode();

         for (int var1 = 0; var1 < this.getColumnCount(); var1++) {
            this.fitToSize(var1);
         }
      }
   }

   private void fitToSize(int var1) {
      if (this.isFitToSizeEnabled() && this.graph != null) {
         this.setAutoResizeMode(this.resizeMode);
         this.setAutoResizeMode(0);
         FontMetrics var2 = this.graph.getFontMetrics();
         int var3 = 0;
         int var4 = 0;

         for (int var5 = 0; var5 < this.getRowCount(); var5++) {
            if (this.getValueAt(var5, var1) != null) {
               var4 = var2.stringWidth(this.getValueAt(var5, var1).toString());
               if (var4 > var3) {
                  var3 = var4 + 20;
               }
            }
         }

         int var6 = var2.stringWidth((String)this.getColumn(var1).getHeaderValue());
         if (this.getColumn(var1).getViewClickCount() > 0) {
            var6 += 40;
         }

         if (this.getColumn(var1).getModelClickCount() > 0) {
            var6 += 40;
         }

         if (var3 < var6) {
            var3 = var6;
         }

         this.getXColumnModel().fitToSize(var1, var3);
      }
   }

   public void setNormalSizeAll() {
      this.setAutoResizeMode(4);

      for (int var1 = 0; var1 < this.getColumnCount(); var1++) {
         this.setNormalSize(var1);
      }
   }

   private void setNormalSize(int var1) {
      this.getXColumnModel().setNormalSize(var1);
   }

   public RowStripingRenderer getRowStripingRenderer() {
      return this.rowStripRenderer;
   }

   public void setStripColor1(Color var1) {
      this.rowStripRenderer.setStripColor1(var1);
   }

   public Color getStripColor1() {
      return this.rowStripRenderer.getStripColor1();
   }

   public void setStripColor2(Color var1) {
      this.rowStripRenderer.setStripColor2(var1);
   }

   public Color getStripColor2() {
      return this.rowStripRenderer.getStripColor2();
   }

   public void setRowStripsEnabled(boolean var1) {
      if (var1 != this.isRowStripsEnabled()) {
         boolean var2 = this.rowStripsEnabled;
         this.rowStripsEnabled = var1;
         this.showStrips();
         if (var1) {
            this.setShowGrid(false);
            this.oldCellSpacing = this.getIntercellSpacing();
            this.setIntercellSpacing(new Dimension(0, 0));
         } else {
            this.setShowGrid(true);
            this.setIntercellSpacing(this.oldCellSpacing);
         }

         this.updateUI();
         this.firePropertyChange("rowStripsEnabled", var2, this.rowStripsEnabled);
      }
   }

   void showStrips() {
      if (this.isRowStripsEnabled()) {
         for (int var1 = 0; var1 < this.getColumnCount(); var1++) {
            if (this.getColumn(var1).getCellRenderer() == null) {
               this.getColumn(var1).setCellRenderer(this.rowStripRenderer);
            }
         }
      } else {
         for (int var2 = 0; var2 < this.getColumnCount(); var2++) {
            if (this.getColumn(var2).getCellRenderer() == this.rowStripRenderer) {
               this.getColumn(var2).setCellRenderer(null);
            }
         }
      }
   }

   public boolean isRowStripsEnabled() {
      return this.rowStripsEnabled;
   }

   public HashMap getRowProperties(int var1) {
      HashMap var2 = new HashMap();

      for (int var3 = 0; var3 < this.getColumnCount(); var3++) {
         var2.put(this.getColumn(var3).getIdentifier(), this.getValueAt(var1, var3));
      }

      return var2;
   }

   public Object[] getSelectedValues() {
      int[] var1 = super.getSelectedRows();
      int[] var2 = super.getSelectedColumns();
      Object var3 = null;
      if (this.getColumnSelectionAllowed() && !this.getRowSelectionAllowed()) {
         int var11 = 0;
         var3 = new Object[var2.length * this.getRowCount()];

         for (int var13 = 0; var13 < var2.length; var13++) {
            for (int var15 = 0; var15 < this.getRowCount(); var15++) {
               ((Object[])var3)[var11++] = this.getValueAt(var15, var2[var13]);
            }
         }

         return (Object[])var3;
      } else if (!this.getColumnSelectionAllowed() && this.getRowSelectionAllowed()) {
         int var10 = 0;
         var3 = new Object[var1.length * this.getColumnCount()];

         for (int var12 = 0; var12 < var1.length; var12++) {
            for (int var14 = 0; var14 < this.getColumnCount(); var14++) {
               ((Object[])var3)[var10++] = this.getValueAt(var1[var12], var14);
            }
         }

         return (Object[])var3;
      } else if (!this.getCellSelectionEnabled()) {
         return (Object[])var3;
      } else {
         int var4 = 0;
         var3 = new Object[var1.length * var2.length];

         for (int var5 = 0; var5 < var1.length; var5++) {
            for (int var6 = 0; var6 < var2.length; var6++) {
               ((Object[])var3)[var4++] = this.getValueAt(var1[var5], var2[var6]);
            }
         }

         return (Object[])var3;
      }
   }

   public void setViewSortEnabled(boolean var1) {
      for (int var2 = 0; var2 < this.getColumnCount(); var2++) {
         this.enableViewSortOnColumn(var2, var1);
      }

      this.getXTableHeader().repaint();
   }

   public void enableViewSortOnColumn(int var1, boolean var2) {
      XTableColumn var3 = this.getColumn(var1);
      var3.setViewSortEnabled(var2);
   }

   public boolean isViewSortEnabled() {
      boolean var1 = true;

      for (int var2 = 0; var2 < this.getColumnCount(); var2++) {
         XTableColumn var3 = this.getColumn(var2);
         if (!var3.isViewSortEnabled()) {
            var1 = false;
            break;
         }
      }

      return var1;
   }

   public void setModelSortEnabled(boolean var1) {
      for (int var2 = 0; var2 < this.getColumnCount(); var2++) {
         this.enableModelSortOnColumn(var2, var1);
      }

      this.getXTableHeader().repaint();
   }

   public void enableModelSortOnColumn(int var1, boolean var2) {
      XTableColumn var3 = this.getColumn(var1);
      var3.setModelSortEnabled(var2);
   }

   public boolean isModelSortEnabled() {
      boolean var1 = true;

      for (int var2 = 0; var2 < this.getColumnCount(); var2++) {
         XTableColumn var3 = this.getColumn(var2);
         if (!var3.isModelSortEnabled()) {
            var1 = false;
            break;
         }
      }

      return var1;
   }

   public void setSortEnabled(boolean var1) {
      this.setViewSortEnabled(var1);
      this.setModelSortEnabled(var1);
   }

   public boolean isSortEnabled() {
      return this.isModelSortEnabled() && this.isViewSortEnabled();
   }

   public void setCellRenderer(int var1, TableCellRenderer var2) {
      this.getColumn(var1).setCellRenderer(var2);
   }

   public void addColumnViewListener(ColumnViewListener var1) {
      this.getXColumnModel().addColumnViewListener(var1);
   }

   public void removeColumnViewListener(ColumnViewListener var1) {
      this.getXColumnModel().removeColumnViewListener(var1);
   }

   public void addColumnSortedListener(ColumnSortedListener var1) {
      this.listenerList
         .add(
            class$com$adventnet$beans$xtable$events$ColumnSortedListener == null
               ? (class$com$adventnet$beans$xtable$events$ColumnSortedListener = class$("com.adventnet.beans.xtable.events.ColumnSortedListener"))
               : class$com$adventnet$beans$xtable$events$ColumnSortedListener,
            var1
         );
   }

   public void removeColumnSortedListener(ColumnSortedListener var1) {
      this.listenerList
         .remove(
            class$com$adventnet$beans$xtable$events$ColumnSortedListener == null
               ? (class$com$adventnet$beans$xtable$events$ColumnSortedListener = class$("com.adventnet.beans.xtable.events.ColumnSortedListener"))
               : class$com$adventnet$beans$xtable$events$ColumnSortedListener,
            var1
         );
   }

   void fireBeforeColumnSortedEvent(ColumnSortedEvent var1) {
      EventListener[] var2 = this.listenerList
         .getListeners(
            class$com$adventnet$beans$xtable$events$ColumnSortedListener == null
               ? (class$com$adventnet$beans$xtable$events$ColumnSortedListener = class$("com.adventnet.beans.xtable.events.ColumnSortedListener"))
               : class$com$adventnet$beans$xtable$events$ColumnSortedListener
         );

      for (int var3 = 0; var3 < var2.length; var3++) {
         ((ColumnSortedListener)var2[var3]).beforeColumnSorted(var1);
      }
   }

   void fireAfterColumnSortedEvent(ColumnSortedEvent var1) {
      EventListener[] var2 = this.listenerList
         .getListeners(
            class$com$adventnet$beans$xtable$events$ColumnSortedListener == null
               ? (class$com$adventnet$beans$xtable$events$ColumnSortedListener = class$("com.adventnet.beans.xtable.events.ColumnSortedListener"))
               : class$com$adventnet$beans$xtable$events$ColumnSortedListener
         );

      for (int var3 = 0; var3 < var2.length; var3++) {
         ((ColumnSortedListener)var2[var3]).afterColumnSorted(var1);
      }
   }

   public void afterColumnSorted(ColumnSortedEvent var1) {
      SwingUtilities.invokeLater(new XTable$1(this));
   }

   public void beforeColumnSorted(ColumnSortedEvent var1) {
      this.prevTableCursor = this.getCursor();
      this.prevHeaderCursor = this.getXTableHeader().getCursor();
      this.setCursor(new Cursor(3));
      this.getXTableHeader().setCursor(new Cursor(3));
   }

   public XTableModel getXTableModel() {
      return (XTableModel)this.getModel();
   }

   private void setViewSortNumbering(SortColumn[] var1) {
      if (var1 != null) {
         for (int var2 = 0; var2 < var1.length; var2++) {
            XTableColumn var3 = this.getColumn(var1[var2].getColumnIndex());
            var3.setViewSortOrder(var2 + 1);
         }
      }
   }

   private void setModelSortNumbering(SortColumn[] var1) {
      if (var1 != null) {
         for (int var2 = 0; var2 < var1.length; var2++) {
            XTableColumn var3 = this.getColumn(var1[var2].getColumnIndex());
            var3.setModelSortOrder(var2 + 1);
         }
      }
   }

   private void restoreDefaultValuesForAllColumns() {
      for (int var1 = 0; var1 < this.getColumnCount(); var1++) {
         XTableColumn var2 = this.getColumn(var1);
         var2.setViewClickCount(0);
         var2.setViewSortOrder(-1);
         var2.setModelClickCount(0);
         var2.setModelSortOrder(-1);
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

   class HeaderClickHandler extends MouseAdapter {
      private int colClicked = 0;
      private int dist;
      private int xlen;
      private Rectangle rec;
      private int xpos;
      private int ypos;
      private int lastVisibleCol;

      public void mousePressed(MouseEvent var1) {
         this.colClicked = XTable.this.columnAtPoint(var1.getPoint());

         for (int var2 = XTable.this.getColumnCount() - 1; var2 >= 0; var2--) {
            if (!XTable.this.getColumn(var2).isHidden()) {
               this.lastVisibleCol = var2;
               break;
            }
         }

         if (this.colClicked >= 0) {
            this.rec = XTable.this.getCellRect(-1, this.colClicked, true);
            RightCornerHeaderComponent var3 = XTable.this.getRightCornerHeaderComponent();
            int var4 = var3.getWidth();
            this.dist = (int)this.rec.getWidth() - var4;
            this.xlen = var1.getX() - (int)this.rec.getX();
            this.xpos = var1.getX();
            this.ypos = var1.getY();
            if (XTable.this.getRightCornerHeaderComponent().isVisible()
               && this.colClicked == this.lastVisibleCol
               && this.xlen >= this.dist
               && var1.getButton() == 1) {
               XTable.this.hr.setPushed(true);
               XTable.this.getXTableHeader().repaint();
            }
         }
      }

      private SortColumn[] getUpdatedSortArray(SortColumn[] var1, int var2, int var3) {
         XTableColumn var4 = XTable.this.getColumn(var2);
         if (var1 == null) {
            var1 = new SortColumn[0];
         }

         boolean var5 = false;

         for (int var6 = 0; var6 < var1.length; var6++) {
            if (var1[var6].getColumnIndex() == var2) {
               switch (var3) {
                  case 0:
                     SortColumn[] var7 = new SortColumn[var1.length - 1];
                     int var8 = 0;
                     int var9 = 0;

                     for (; var9 < var1.length; var9++) {
                        if (var9 != var6) {
                           var7[var8++] = var1[var9];
                        }
                     }

                     var1 = var7;
                     break;
                  case 1:
                     var1[var6] = new SortColumn(var2, true);
                     break;
                  case 2:
                     var1[var6] = new SortColumn(var2, false);
               }

               var5 = true;
               break;
            }
         }

         if (!var5) {
            SortColumn[] var10 = new SortColumn[var1.length + 1];
            int var11 = 0;

            for (var11 = 0; var11 < var1.length; var11++) {
               var10[var11] = var1[var11];
            }

            switch (var3) {
               case 0:
               default:
                  break;
               case 1:
                  var10[var11] = new SortColumn(var2, true);
                  break;
               case 2:
                  var10[var11] = new SortColumn(var2, false);
            }

            var1 = var10;
         }

         return var1;
      }

      public void mouseReleased(MouseEvent var1) {
         if (this.colClicked >= 0) {
            if (var1.getButton() == 1
               && XTable.this.getRightCornerHeaderComponent().isVisible()
               && this.colClicked == this.lastVisibleCol
               && this.xlen >= this.dist) {
               XTable.this.hr.setPushed(false);
               XTable.this.getXTableHeader().repaint();
               XTable.this.getRightCornerHeaderComponent().fireRightCornerHeaderComponentActionEvent(XTable.this.getXTableHeader(), this.xpos, this.ypos);
            }
         }
      }

      public void mouseClicked(MouseEvent var1) {
         boolean var2 = false;
         this.colClicked = XTable.this.columnAtPoint(var1.getPoint());
         if (!XTable.this.getRightCornerHeaderComponent().isVisible() || this.colClicked != this.lastVisibleCol || this.xlen < this.dist) {
            if (var1.getButton() == 1) {
               XTableColumn var3 = XTable.this.getColumn(this.colClicked);
               if (!var3.isViewSortEnabled() && !var3.isModelSortEnabled()) {
                  return;
               }

               if (!var3.isViewSortEnabled() && var3.isModelSortEnabled()) {
                  var2 = true;
               }

               if (var3.isViewSortEnabled() && !var3.isModelSortEnabled() && var1.isControlDown()) {
                  return;
               }

               if (var3.isDummy()) {
                  return;
               }

               if (!var1.isShiftDown()) {
                  if (XTable.this.multiple_sort) {
                     XTable.this.restoreDefaultValuesForAllColumns();
                     XTable.this.multiple_sort = false;
                  }

                  XTable.this.single_sort = true;
                  if (XTable.this.prevSortedCol != null && XTable.this.prevSortedCol != var3) {
                     XTable.this.prevSortedCol.setViewClickCount(0);
                     XTable.this.prevSortedCol.setModelClickCount(0);
                  }

                  if (!var1.isControlDown() && !var2) {
                     if (var3.isViewSortEnabled()) {
                        var3.incrementViewClickCount();
                     }
                  } else if (var3.isModelSortEnabled()) {
                     var3.setViewClickCount(0);
                     var3.incrementModelClickCount();
                  }

                  switch (var3.getModelClickCount()) {
                     case 0:
                        XTable.this.new sorterThread(null, 1).start();
                        break;
                     case 1:
                        XTable.this.new sorterThread(new SortColumn[]{new SortColumn(this.colClicked, true)}, 1).start();
                        break;
                     case 2:
                        XTable.this.new sorterThread(new SortColumn[]{new SortColumn(this.colClicked, false)}, 1).start();
                  }

                  switch (var3.getViewClickCount()) {
                     case 0:
                        XTable.this.new sorterThread(null, 0).start();
                        break;
                     case 1:
                        XTable.this.new sorterThread(new SortColumn[]{new SortColumn(this.colClicked, true)}, 0).start();
                        break;
                     case 2:
                        XTable.this.new sorterThread(new SortColumn[]{new SortColumn(this.colClicked, false)}, 0).start();
                  }

                  XTable.this.prevSortedCol = var3;
               } else {
                  if (XTable.this.single_sort) {
                     XTable.this.single_sort = false;
                  }

                  XTable.this.multiple_sort = true;
                  SortColumn[] var4 = ((XTableModel)XTable.this.getModel()).getViewSortedColumns();
                  var4 = XTable.this.convertModelIndexesToViewIndex(var4);
                  SortColumn[] var5 = ((XTableModel)XTable.this.getModel()).getModelSortedColumns();
                  var5 = XTable.this.convertModelIndexesToViewIndex(var5);
                  if (!var1.isControlDown() && !var2) {
                     if (var3.isViewSortEnabled()) {
                        var3.incrementViewClickCount();
                        var4 = this.getUpdatedSortArray(var4, this.colClicked, var3.getViewClickCount());
                     }
                  } else if (var3.isModelSortEnabled()) {
                     if (var3.getViewClickCount() != 0) {
                        var3.setViewClickCount(0);
                        var4 = this.getUpdatedSortArray(var4, this.colClicked, var3.getViewClickCount());
                     }

                     var3.incrementModelClickCount();
                     var5 = this.getUpdatedSortArray(var5, this.colClicked, var3.getModelClickCount());
                  }

                  if (var4 != null && XTable.this.multiple_sort) {
                     XTable.this.setViewSortNumbering(var4);
                  }

                  if (var5 != null && XTable.this.multiple_sort) {
                     XTable.this.setModelSortNumbering(var5);
                  }

                  if (var3.isModelSortEnabled()) {
                     XTable.this.new sorterThread(var5, 1).start();
                  }

                  if (var3.isViewSortEnabled()) {
                     XTable.this.new sorterThread(var4, 0).start();
                  }
               }
            }
         }
      }
   }

   class sorterThread extends Thread {
      private SortColumn[] cols;
      private int type;

      sorterThread(SortColumn[] var2, int var3) {
         super("SorterThread");
         this.cols = var2;
         this.type = var3;
      }

      public void run() {
         try {
            XTable.this.sort(this.type, this.cols);
         } catch (ModelException var2) {
            new Error(var2.getMessage());
         }
      }
   }
}
