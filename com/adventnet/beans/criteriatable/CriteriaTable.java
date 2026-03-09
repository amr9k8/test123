package com.adventnet.beans.criteriatable;

import com.adventnet.beans.criteriatable.events.AttributeModelEvent;
import com.adventnet.beans.criteriatable.events.AttributeModelListener;
import com.adventnet.beans.criteriatable.events.CriteriaChangeEvent;
import com.adventnet.beans.criteriatable.events.CriteriaChangeListener;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Point;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.MissingResourceException;
import java.util.ResourceBundle;
import java.util.Stack;
import java.util.StringTokenizer;
import java.util.Vector;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JSeparator;
import javax.swing.JTable;
import javax.swing.border.LineBorder;
import javax.swing.event.ChangeEvent;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;

public class CriteriaTable extends JTable implements AttributeModelListener {
   protected Vector criteriaChangeListeners = new Vector(1);
   protected AttributeModel attributeModel;
   public static final String GROUP_START_INDEX = "GROUP_START_INDEX";
   public static final String GROUP_END_INDEX = "GROUP_END_INDEX";
   public static final String OPEN_BRACKET = "(";
   public static final String CLOSE_BRACKET = ")";
   public static final int ROW_HEADER_COLUMN = 0;
   public static final int ATTRIBUTE_COLUMN = 1;
   public static final int COMPARATORS_COLUMN = 2;
   public static final int VALUE_COLUMN = 3;
   public static final int OPERATOR_COLUMN = 4;
   private int group_start_row = -1;
   private int group_end_row = -1;
   private int minCriterionLimit;
   private Graphics graph;
   private boolean advancedMode;
   private boolean popupEnabled = true;
   private String defaultOperator;
   private RowHeaderRenderer rowHeaderRenderer = new RowHeaderRenderer();
   private CriteriaTableCellRenderer renderer = new CriteriaTableCellRenderer();
   private CriteriaTableCellEditor cellEditor = new CriteriaTableCellEditor();
   private AttributeValueCellEditor attributeValueEditor = new AttributeValueCellEditor();
   private ResourceBundle bundle;
   private CriteriaTable.RowHeaderRightClickHandler rightClickHandler = new CriteriaTable.RowHeaderRightClickHandler();
   private DateFormat dateFormat = new SimpleDateFormat("MM/dd/yy hh:mm");

   public CriteriaTable() {
      this(0);
   }

   public CriteriaTable(int var1) {
      super(0, 5);
      this.minCriterionLimit = var1;
      this.init();
   }

   void init() {
      ((DefaultTableModel)this.getModel()).setColumnIdentifiers(new Object[]{"", "Attribute", "Comparator", "Value", "Operator"});
      this.setShowHorizontalLines(false);
      this.setShowVerticalLines(false);
      this.getTableHeader().setReorderingAllowed(false);
      this.setRowHeight(20);
      this.setRenderers();
      this.setEditors();
      this.setAdvancedMode(false);
      this.setAttributeModel(new DefaultAttributeModel());
      this.setSelectionMode(1);
      this.addListeners();
   }

   public void setEditorForAttributesColumn(AttributeCellEditor var1) {
      this.cellEditor.setAttributeCellEditor(var1);
   }

   private void addListeners() {
      this.addMouseListener(this.rightClickHandler);
      this.getModel().addTableModelListener(new CriteriaTable$1(this));
   }

   private void addMinimumNumberOfRows() {
      for (int var1 = 0; var1 < this.getMinimumCriterionLimit(); var1++) {
         this.addNewCriterion();
      }
   }

   public void setFocusable(boolean var1) {
      super.setFocusable(var1);
      if (!var1) {
         this.removeMouseListener(this.rightClickHandler);
      } else {
         this.addMouseListener(this.rightClickHandler);
      }
   }

   public AttributeValueEditorComponentsTable getDefaultAttributeValueEditorComponents() {
      return this.attributeValueEditor.getAttributeValueEditorComponentsTable();
   }

   public void setDefaultAttributeValueEditorComponent(Class var1, AttributeValueEditorComponent var2) {
      this.attributeValueEditor.getAttributeValueEditorComponentsTable().setDefaultEditorForType(var1, var2);
   }

   public ComparatorsTable getDefaultComparators() {
      return this.cellEditor.getComparatorsTable();
   }

   public void setDefaultComparators(Class var1, String[] var2) {
      this.cellEditor.getComparatorsTable().setDefaultComparatorsForType(var1, var2);
   }

   private String[] getComparators(Attribute var1) {
      return this.cellEditor.getComparators(var1);
   }

   private void setRowHeadersWidth(int var1) {
      this.getColumnModel().getColumn(0).setMinWidth(var1);
      this.getColumnModel().getColumn(0).setMaxWidth(var1);
      this.getColumnModel().getColumn(0).setPreferredWidth(var1);
   }

   private void setOperatorColumnWidth() {
      if (this.graph != null) {
         Font var1 = this.getFont();
         FontMetrics var2 = this.graph.getFontMetrics(var1);
         int var3 = -1;

         for (int var4 = 0; var4 < this.attributeModel.getOperatorsCount(); var4++) {
            String var5 = this.attributeModel.getOperator(var4);
            if (var2.stringWidth(var5) > var3) {
               var3 = var2.stringWidth(var5);
            }
         }

         var3 += 30;
         TableColumn var7 = this.getColumnModel().getColumn(4);
         var7.setMinWidth(var3);
         var7.setMaxWidth(var3);
         var7.setPreferredWidth(var3);
      }
   }

   public void paint(Graphics var1) {
      if (this.graph == null) {
         this.graph = var1;
         if (this.isAdvancedMode()) {
            this.setOperatorColumnWidth();
         }
      }

      super.paint(var1);
   }

   private void setEditors() {
      for (int var1 = 1; var1 < this.getColumnCount(); var1++) {
         if (var1 != 3) {
            this.getColumnModel().getColumn(var1).setCellEditor(this.cellEditor);
         } else {
            this.getColumnModel().getColumn(var1).setCellEditor(this.attributeValueEditor);
         }
      }
   }

   private void setRenderers() {
      for (int var1 = 0; var1 < this.getColumnCount(); var1++) {
         if (var1 == 0) {
            this.getColumnModel().getColumn(var1).setCellRenderer(this.rowHeaderRenderer);
         } else if (var1 != 3) {
            this.getColumnModel().getColumn(var1).setCellRenderer(this.renderer);
         }
      }
   }

   public AttributeModel getAttributeModel() {
      return this.attributeModel;
   }

   public void setAttributeModel(AttributeModel var1) {
      if (var1 == null) {
         throw new IllegalArgumentException("Cannot set a null AttributeModel");
      } else {
         AttributeModel var2 = this.getAttributeModel();
         if (var1 != null && var2 != var1) {
            this.attributeModel = var1;
            this.attributeModel.addAttributeModelListener(this);
            this.addMinimumNumberOfRows();
            this.firePropertyChange("attributeModel", var2, var1);
         }
      }
   }

   public void setAdvancedMode(boolean var1) {
      this.advancedMode = var1;
      this.setMode();
   }

   public boolean isAdvancedMode() {
      return this.advancedMode;
   }

   private void setMode() {
      if (this.isAdvancedMode()) {
         this.showColumn(0);
         this.setRowHeadersWidth(30);
         this.showColumn(4);
         this.setOperatorColumnWidth();
         this.setGropingRowsHeight(20);
      } else {
         this.hideColumn(0);
         this.hideColumn(4);
         this.setGropingRowsHeight(1);
      }
   }

   private void setGropingRowsHeight(int var1) {
      for (int var2 = 0; var2 < this.getRowCount(); var2++) {
         if (this.getValueAt(var2, 0) != null) {
            this.setRowHeight(var2, var1);
         }
      }
   }

   private void hideColumn(int var1) {
      TableColumn var2 = this.getColumnModel().getColumn(var1);
      var2.setMinWidth(0);
      var2.setMaxWidth(0);
      var2.setPreferredWidth(0);
   }

   private void showColumn(int var1) {
      TableColumn var2 = this.getColumnModel().getColumn(var1);
      var2.setMinWidth(15);
      var2.setMaxWidth(Integer.MAX_VALUE);
      var2.setPreferredWidth(75);
   }

   public void moveCriterionUp(int var1, int var2) {
      int var3 = var1 - 1;
      this.getTableModel().moveRow(var1, var2, var3);
      if (var3 >= 0) {
         this.setRowSelectionInterval(var3, var3 + (var2 - var1));
      }

      CriteriaChangeEvent var4 = new CriteriaChangeEvent(this, 4);
      this.fireCriteriaChangeEvent(var4);
   }

   public void moveCriterionDown(int var1, int var2) {
      int var3 = var1 + 1;
      this.getTableModel().moveRow(var1, var2, var3);
      if (var3 >= 0) {
         this.setRowSelectionInterval(var3, var3 + (var2 - var1));
      }

      CriteriaChangeEvent var4 = new CriteriaChangeEvent(this, 5);
      this.fireCriteriaChangeEvent(var4);
   }

   public void addNewCriterion() {
      Attribute var1 = this.attributeModel.getAttribute(0);
      this.getTableModel().addRow(new Object[]{null, var1, this.getComparators(var1)[0], null, this.attributeModel.getOperator(0)});
      CriteriaChangeEvent var2 = new CriteriaChangeEvent(this, 0);
      this.fireCriteriaChangeEvent(var2);
   }

   void insertNewCriterion(int var1, boolean var2) {
      Attribute var3 = this.attributeModel.getAttribute(0);
      if (var2) {
         this.getTableModel().insertRow(var1, new Object[]{null, var3, this.getComparators(var3)[0], null, this.attributeModel.getOperator(0)});
      } else {
         this.getTableModel().insertRow(var1 + 1, new Object[]{null, var3, this.getComparators(var3)[0], null, this.attributeModel.getOperator(0)});
      }

      CriteriaChangeEvent var4 = new CriteriaChangeEvent(this, 1);
      this.fireCriteriaChangeEvent(var4);
   }

   void removeCriterionAt(int var1) {
      if (this.getCriterionCount() > this.getMinimumCriterionLimit()) {
         Object var2 = this.getValueAt(var1, 0);

         while (var2 != null) {
            var2 = this.getValueAt(--var1, 0);
         }

         CriteriaChangeEvent var3 = new CriteriaChangeEvent(this, 2);
         if (var1 + 1 < this.getRowCount() && var1 - 1 >= 0) {
            if (this.getValueAt(var1 + 1, 0) != null
               && this.getValueAt(var1 - 1, 0) != null
               && this.getValueAt(var1 + 1, 0).equals("GROUP_END_INDEX")
               && this.getValueAt(var1 - 1, 0).equals("GROUP_START_INDEX")) {
               this.getTableModel().removeRow(var1 + 1);
               this.getTableModel().removeRow(var1);
               this.getTableModel().removeRow(var1 - 1);
               this.fireCriteriaChangeEvent(var3);
            } else {
               this.getTableModel().removeRow(var1);
               this.fireCriteriaChangeEvent(var3);
            }
         } else {
            this.getTableModel().removeRow(var1);
            this.fireCriteriaChangeEvent(var3);
         }
      }
   }

   public void cancelEditing() {
      if (this.isEditing()) {
         this.getCellEditor(this.getEditingRow(), this.getEditingColumn()).cancelCellEditing();
      }
   }

   public void removeLastCriterion() {
      this.cancelEditing();
      this.removeCriterionAt(this.getRowCount() - 1);
   }

   public void clearAllCriterions() {
      this.cancelEditing();

      for (int var1 = this.getTableModel().getRowCount() - 1; var1 >= 0; var1--) {
         this.getTableModel().removeRow(var1);
      }

      this.addMinimumNumberOfRows();
      CriteriaChangeEvent var2 = new CriteriaChangeEvent(this, 3);
      this.fireCriteriaChangeEvent(var2);
   }

   public void groupCriterions(int var1, int var2) {
      this.getTableModel().insertRow(var1, new Object[]{"GROUP_START_INDEX", "("});
      this.getTableModel().insertRow(var2 + 2, new Object[]{"GROUP_END_INDEX", ")", null, null, this.attributeModel.getOperator(0)});
      CriteriaChangeEvent var3 = new CriteriaChangeEvent(this, 6);
      this.fireCriteriaChangeEvent(var3);
   }

   public void ungroupCriterions(int var1, int var2) {
      this.getTableModel().removeRow(var2);
      this.getTableModel().removeRow(var1);
      CriteriaChangeEvent var3 = new CriteriaChangeEvent(this, 7);
      this.fireCriteriaChangeEvent(var3);
   }

   public int getCriterionCount() {
      int var1 = this.getRowCount();

      for (int var2 = 0; var2 < this.getRowCount(); var2++) {
         Object var3 = this.getValueAt(var2, 0);
         if (var3 != null) {
            var1--;
         }
      }

      return var1;
   }

   private DefaultTableModel getTableModel() {
      return (DefaultTableModel)this.getModel();
   }

   public boolean isCellEditable(int var1, int var2) {
      if (var2 == 0) {
         return false;
      } else if (var2 == 1 && this.getValueAt(var1, 0) != null && this.attributeModel.getGroupingElementsCount() <= 0) {
         return false;
      } else {
         if (var2 == 4) {
            if (var1 == this.getRowCount() - 1) {
               return false;
            }

            if (this.getValueAt(var1 + 1, 0) != null && this.getValueAt(var1 + 1, 0).equals("GROUP_END_INDEX")) {
               return false;
            }
         }

         if (var2 != 1 && this.getValueAt(var1, 0) != null) {
            if (this.getValueAt(var1, 0).equals("GROUP_START_INDEX")) {
               return false;
            } else {
               return var2 != 4 ? false : !this.getValueAt(var1, 0).equals("GROUP_START_INDEX");
            }
         } else {
            return true;
         }
      }
   }

   public void editingStopped(ChangeEvent var1) {
      int var2 = this.getEditingRow();
      int var3 = this.getEditingColumn();
      super.editingStopped(var1);
      if (var3 == 1 && this.getValueAt(var2, 0) == null) {
         Object var4 = this.getValueAt(var2, var3);
         if (var4 instanceof Attribute) {
            String[] var5 = this.getComparators((Attribute)var4);
            this.setValueAt(var5[0], var2, 2);
            this.setValueAt(null, var2, 3);
         }
      }

      this.repaint();
   }

   public void addCriteriaChangeListener(CriteriaChangeListener var1) {
      this.criteriaChangeListeners.add(var1);
   }

   public void removeCriteriaChangeListener(CriteriaChangeListener var1) {
      this.criteriaChangeListeners.remove(var1);
   }

   private void fireCriteriaChangeEvent(CriteriaChangeEvent var1) {
      for (int var2 = 0; var2 < this.criteriaChangeListeners.size(); var2++) {
         ((CriteriaChangeListener)this.criteriaChangeListeners.elementAt(var2)).criteriaChanged(var1);
      }
   }

   private int findMatchingGroupEndIndex(int var1) {
      Stack var2 = new Stack();

      for (int var3 = var1; var3 < this.getRowCount(); var3++) {
         Object var4 = this.getValueAt(var3, 0);
         if (var4 != null) {
            if (var4.equals("GROUP_START_INDEX")) {
               var2.push(new Integer(var3));
            } else if (var4.equals("GROUP_END_INDEX")) {
               int var5 = (Integer)var2.pop();
               if (var5 == var1) {
                  return var3;
               }
            }
         }
      }

      return -1;
   }

   private int findMatchingGroupStartIndex(int var1) {
      Stack var2 = new Stack();

      for (int var3 = var1; var3 >= 0; var3--) {
         Object var4 = this.getValueAt(var3, 0);
         if (var4 != null) {
            if (var4.equals("GROUP_END_INDEX")) {
               var2.push(new Integer(var3));
            } else if (var4.equals("GROUP_START_INDEX")) {
               int var5 = (Integer)var2.pop();
               if (var5 == var1) {
                  return var3;
               }
            }
         }
      }

      return -1;
   }

   public Component prepareRenderer(TableCellRenderer var1, int var2, int var3) {
      Font var4 = null;
      Component var5 = super.prepareRenderer(var1, var2, var3);
      if (var3 == 0 && var5 instanceof JComponent) {
         ((JComponent)var5).setToolTipText(this.getString("Right click on the row header for more options"));
      }

      if (var3 != 0) {
         var4 = var5.getFont();
         Font var6 = new Font(var4.getName(), 0, var4.getSize());
         var5.setFont(var6);
      }

      var5.setForeground(this.getForeground());
      if (var2 == this.group_end_row) {
         if (var3 == 1) {
            var5.setForeground(Color.BLUE);
            Font var9 = new Font(var4.getName(), 1, var4.getSize());
            var5.setFont(var9);
            this.group_end_row = -1;
         }
      } else if (var2 == this.group_start_row) {
         if (var3 == 1) {
            var5.setForeground(Color.BLUE);
            Font var10 = new Font(var4.getName(), 1, var4.getSize());
            var5.setFont(var10);
            this.group_start_row = -1;
         }
      } else if (var3 == 3) {
         if (this.getValueAt(var2, 0) == null) {
            if (var5 instanceof JComponent) {
               ((JComponent)var5).setBorder(new LineBorder(this.getForeground()));
               Object var11 = this.getValueAt(var2, var3);
               if (var11 instanceof Date) {
                  Date var7 = (Date)var11;
                  String var8 = this.dateFormat.format(var7);
                  if (var5 instanceof JLabel) {
                     ((JLabel)var5).setText(var8);
                  }
               }
            }
         } else if (var5 instanceof JComponent) {
            ((JComponent)var5).setBorder(null);
         }
      }

      return var5;
   }

   public boolean isValidToUngroup(int var1, int var2) {
      Object var3 = this.getValueAt(var1, 0);
      Object var4 = this.getValueAt(var2, 0);
      return var3 != null && var4 != null && var3.equals("GROUP_START_INDEX") && var4.equals("GROUP_END_INDEX") ? this.isValidToGroup(var1, var2) : false;
   }

   public boolean isValidToGroup(int var1, int var2) {
      boolean var3 = false;
      boolean var4 = false;
      Stack var5 = new Stack();

      for (int var6 = var1; var6 <= var2; var6++) {
         Object var7 = this.getValueAt(var6, 0);
         if (var7 != null) {
            if (var7.equals("GROUP_START_INDEX")) {
               var5.push(var7);
            } else if (var7.equals("GROUP_END_INDEX")) {
               if (var5.isEmpty()) {
                  return false;
               }

               var5.pop();
            }
         }
      }

      return var5.isEmpty();
   }

   private Attribute getAttributeByValueString(String var1) {
      for (int var2 = 0; var2 < this.attributeModel.getAttributeCount(); var2++) {
         Attribute var3 = this.attributeModel.getAttribute(var2);
         Object var4 = var3.getValueObject();
         if (var4.toString().equals(var1)) {
            return var3;
         }
      }

      return null;
   }

   public void addOperandToDisplay(String var1) {
      DefaultTableModel var2 = (DefaultTableModel)this.getModel();

      for (int var3 = 0; var3 < var1.length(); var3++) {
         if (var1.charAt(var3) == '(') {
            var2.addRow(new Object[]{"GROUP_START_INDEX", "("});
         } else if (var1.charAt(var3) == ')') {
            String var4 = null;
            if (var3 + 1 < var1.length() && var1.charAt(var3 + 1) != ')') {
               String var5 = var1.substring(var3 + 1);
               StringTokenizer var6 = new StringTokenizer(var5, "[(");
               var4 = var6.nextToken();
               if (var4 != null) {
                  var4 = var4.trim();
               }
            }

            var2.addRow(new Object[]{"GROUP_END_INDEX", ")", null, null, var4});
         } else if (var1.charAt(var3) == '[') {
            String var13 = null;
            int var14 = var1.indexOf("]", var3);
            String var15 = var1.substring(var3 + 1, var14);
            if (var15 == null || !var15.trim().equalsIgnoreCase("NULL")) {
               StringTokenizer var7 = new StringTokenizer(var15, "/");
               String var8 = var7.nextToken();
               Attribute var9 = this.getAttributeByValueString(var8.trim());
               String var10 = var7.nextToken();
               String var11 = var7.nextToken();
               if (var11 != null && var11.trim().equalsIgnoreCase("null")) {
                  var11 = null;
               } else {
                  var11 = var11.trim();
               }

               if (var14 + 1 < var1.length() && var1.charAt(var14 + 1) != ')') {
                  String var12 = var1.substring(var14 + 1);
                  var7 = new StringTokenizer(var12, "[(");
                  var13 = var7.nextToken();
                  if (var13 != null) {
                     var13 = var13.trim();
                  }
               }

               var2.addRow(new Object[]{null, var9, var10.trim(), var11, var13});
            }
         }
      }
   }

   public Criteria getCriteria() {
      return this.getCriterionCount() != 0 && this.getRowCount() != 0 ? this.createCriteriaObject(0, this.getRowCount() - 1) : null;
   }

   private Criteria createCriteriaObject(int var1, int var2) {
      Object var3 = null;
      Object var4 = null;
      Object var5 = null;
      if (var1 >= this.getRowCount()) {
         return new Criteria((Operand)var3, (Operand)var4, (String)var5);
      } else {
         Object var6 = this.getValueAt(var1, 0);

         while (!this.isAdvancedMode() && var6 != null) {
            var6 = this.getValueAt(++var1, 0);
         }

         if (var6 == null) {
            var3 = this.createCriterion(var1);
         } else if (var6.equals("GROUP_START_INDEX")) {
            int var7 = this.findMatchingGroupEndIndex(var1) - 1;
            int var8 = var1 + 1;
            var3 = this.createCriteriaObject(var8, var7);
            if (var8 - 2 >= 0) {
               Object var9 = this.getValueAt(var8 - 2, 0);
               if (var9 != null && var9.equals("GROUP_START_INDEX")) {
                  ((Operand)var3).setGroupStartsBeforeThis(true);
               }
            }

            if (var7 + 2 < this.getRowCount()) {
               Object var13 = this.getValueAt(var7 + 2, 0);
               if (var13 != null && var13.equals("GROUP_END_INDEX")) {
                  ((Operand)var3).setGroupEndsAfterThis(true);
               }
            }

            var1 = var7 + 1;
         }

         if (this.isAdvancedMode()) {
            var5 = (String)this.getValueAt(var1, 4);
         } else {
            var5 = this.defaultOperator;
         }

         if (++var1 >= this.getRowCount()) {
            return new Criteria((Operand)var3, (Operand)var4, (String)var5);
         } else {
            Object var12 = this.getValueAt(var1, 0);

            while (!this.isAdvancedMode() && var12 != null) {
               var12 = this.getValueAt(++var1, 0);
            }

            if (var12 == null) {
               if (var1 == var2) {
                  var4 = this.createCriterion(var1);
               } else {
                  var4 = this.createCriteriaObject(var1, var2);
               }
            } else if (var12.equals("GROUP_START_INDEX")) {
               var4 = this.createCriteriaObject(var1, var2);
            }

            return new Criteria((Operand)var3, (Operand)var4, (String)var5);
         }
      }
   }

   private Criterion createCriterion(int var1) {
      Attribute var2 = (Attribute)this.getValueAt(var1, 1);
      Object var3 = var2.getValueObject();
      String var4 = (String)this.getValueAt(var1, 2);
      Object var5 = this.getValueAt(var1, 3);
      if (var5 != null && !var5.equals("")) {
         if (var2.getAttributeClass() == Attribute.INTEGER_TYPE) {
            var5 = new Integer((String)var5);
         } else if (var2.getAttributeClass() == Attribute.LONG_TYPE) {
            var5 = new Long((String)var5);
         } else if (var2.getAttributeClass() == Attribute.FLOAT_TYPE) {
            var5 = new Float((String)var5);
         } else if (var2.getAttributeClass() == Attribute.DOUBLE_TYPE) {
            var5 = new Double((String)var5);
         }
      }

      if (!this.isAdvancedMode()) {
         return new Criterion(var3, var4, var5);
      } else {
         boolean var6 = false;
         boolean var7 = false;
         if (var1 > 0) {
            Object var8 = this.getValueAt(var1 - 1, 0);
            if (var8 != null && var8.equals("GROUP_START_INDEX")) {
               var6 = true;
            }
         }

         if (var1 < this.getRowCount() - 1) {
            Object var9 = this.getValueAt(var1 + 1, 0);
            if (var9 != null && var9.equals("GROUP_END_INDEX")) {
               var7 = true;
            }
         }

         return new Criterion(var3, var4, var5, var6, var7);
      }
   }

   public void useOperatorForAllCriterions(String var1) {
      this.defaultOperator = var1;
   }

   public void setPopupEnabled(boolean var1) {
      this.popupEnabled = var1;
   }

   public boolean isPopupEnabled() {
      return this.popupEnabled;
   }

   public void setDateFormat(DateFormat var1) {
      this.dateFormat = var1;
   }

   public DateFormat getDateFormat() {
      return this.dateFormat;
   }

   public int getMinimumCriterionLimit() {
      return this.minCriterionLimit;
   }

   public void setResourceBundle(ResourceBundle var1) {
      this.bundle = var1;
      this.rightClickHandler.setUpTexts();
   }

   public ResourceBundle getResourceBundle() {
      return this.bundle;
   }

   public String getString(String var1) {
      String var2 = null;
      if (this.bundle != null) {
         try {
            var2 = this.bundle.getString(var1);
         } catch (MissingResourceException var4) {
         }
      }

      return var2 != null && !var2.equals("") ? var2 : var1.trim();
   }

   public void attributeModelChanged(AttributeModelEvent var1) {
      if (var1.getType() == 1) {
         Attribute var2 = var1.getAttribute();
         this.cancelEditing();

         for (int var3 = this.getRowCount() - 1; var3 >= 0; var3--) {
            if (var3 >= this.getRowCount()) {
               var3 = this.getRowCount() - 1;
            }

            if (var3 >= 0 && this.getValueAt(var3, 0) == null) {
               Attribute var4 = (Attribute)this.getValueAt(var3, 1);
               if (var4 == var2) {
                  if (this.getCriterionCount() > this.getMinimumCriterionLimit()) {
                     this.removeCriterionAt(var3);
                  } else if (this.getAttributeModel().getAttributeCount() > 0) {
                     Attribute var5 = this.getAttributeModel().getAttribute(0);
                     this.setValueAt(var5, var3, 1);
                     this.setValueAt(this.getComparators(var5)[0], var3, 2);
                  } else {
                     this.removeCriterionAt(var3);
                  }
               }
            }
         }
      }
   }

   public void addCriterionToDisplay(Criterion var1) {
      if (var1.isGroupStartsBeforeThis()) {
         ((DefaultTableModel)this.getModel()).addRow(new Object[]{"GROUP_START_INDEX", "("});
      }

      Attribute var2 = this.attributeModel.getAttributeByValue(var1.getAttributeObject());
      String var3 = var1.getComparator();
      Object var4 = var1.getValue();
      ((DefaultTableModel)this.getModel()).addRow(new Object[]{null, var2, var3, var4, this.defaultOperator});
      if (var1.isGroupEndsAfterThis()) {
         ((DefaultTableModel)this.getModel()).addRow(new Object[]{"GROUP_END_INDEX", ")", null, null, null});
      }

      CriteriaChangeEvent var5 = new CriteriaChangeEvent(this, 0);
      this.fireCriteriaChangeEvent(var5);
   }

   public void addCriteriaToDisplay(Criteria var1) {
      Operand var2 = var1.getLeftOperand();
      Operand var3 = var1.getRightOperand();
      if (var1.isGroupStartsBeforeThis()) {
         ((DefaultTableModel)this.getModel()).addRow(new Object[]{"GROUP_START_INDEX", "("});
      }

      if (var2 instanceof Criterion) {
         this.addCriterionToDisplay((Criterion)var2);
      } else if (var2 instanceof Criteria) {
         this.addCriteriaToDisplay((Criteria)var2);
      }

      ((DefaultTableModel)this.getModel()).setValueAt(var1.getOperator(), ((DefaultTableModel)this.getModel()).getRowCount() - 1, 4);
      if (var3 instanceof Criterion) {
         this.addCriterionToDisplay((Criterion)var3);
      } else if (var3 instanceof Criteria) {
         this.addCriteriaToDisplay((Criteria)var3);
      }

      if (var1.isGroupEndsAfterThis()) {
         ((DefaultTableModel)this.getModel()).addRow(new Object[]{"GROUP_END_INDEX", ")", null, null, null});
      }
   }

   // $VF: synthetic method
   static void access$000(CriteriaTable var0, CriteriaChangeEvent var1) {
      var0.fireCriteriaChangeEvent(var1);
   }

   class RowHeaderRightClickHandler extends MouseAdapter {
      JPopupMenu popup;
      JMenuItem insertAbove;
      JMenuItem insertBelow;
      JMenuItem delete;
      JMenuItem group;
      JMenuItem ungroup;
      JMenuItem moveUp;
      JMenuItem moveDown;
      private int row;
      private int column;

      public RowHeaderRightClickHandler() {
         Object var2 = null;
         this.popup = new JPopupMenu();
         this.insertAbove = new JMenuItem();
         this.popup.add(this.insertAbove);
         Font var3 = this.insertAbove.getFont();
         var2 = new Font(var3.getName(), 0, var3.getSize());
         this.insertAbove.setFont((Font)var2);
         this.insertAbove.addActionListener(new CriteriaTable$2(this));
         this.insertBelow = new JMenuItem();
         this.popup.add(this.insertBelow);
         this.insertBelow.setFont((Font)var2);
         this.insertBelow.addActionListener(new CriteriaTable$3(this));
         this.popup.add(new JSeparator());
         this.delete = new JMenuItem();
         this.popup.add(this.delete);
         this.delete.setFont((Font)var2);
         this.delete.addActionListener(new CriteriaTable$4(this));
         this.popup.add(new JSeparator());
         this.group = new JMenuItem();
         this.popup.add(this.group);
         this.group.setFont((Font)var2);
         this.group.addActionListener(new CriteriaTable$5(this));
         this.ungroup = new JMenuItem();
         this.popup.add(this.ungroup);
         this.ungroup.setFont((Font)var2);
         this.ungroup.addActionListener(new CriteriaTable$6(this));
         this.popup.add(new JSeparator());
         this.moveUp = new JMenuItem();
         this.popup.add(this.moveUp);
         this.moveUp.setFont((Font)var2);
         this.moveUp.addActionListener(new CriteriaTable$7(this));
         this.moveDown = new JMenuItem();
         this.popup.add(this.moveDown);
         this.moveDown.setFont((Font)var2);
         this.moveDown.addActionListener(new CriteriaTable$8(this));
         this.setUpTexts();
      }

      void setUpTexts() {
         this.insertAbove.setText(CriteriaTable.this.getString("Insert Above"));
         this.insertBelow.setText(CriteriaTable.this.getString("Insert Below"));
         this.delete.setText(CriteriaTable.this.getString("Delete"));
         this.group.setText(CriteriaTable.this.getString("Group"));
         this.ungroup.setText(CriteriaTable.this.getString("Ungroup"));
         this.moveUp.setText(CriteriaTable.this.getString("Move Up"));
         this.moveDown.setText(CriteriaTable.this.getString("Move Down"));
      }

      private void moveUpActionPerformed(ActionEvent var1) {
         if (CriteriaTable.this.getSelectedRowCount() > 0) {
            int var2 = CriteriaTable.this.getSelectedRows()[0];
            int var3 = CriteriaTable.this.getSelectedRows()[CriteriaTable.this.getSelectedRowCount() - 1];
            CriteriaTable.this.moveCriterionUp(var2, var3);
         }
      }

      private void moveDownActionPerformed(ActionEvent var1) {
         if (CriteriaTable.this.getSelectedRowCount() > 0) {
            int var2 = CriteriaTable.this.getSelectedRows()[0];
            int var3 = CriteriaTable.this.getSelectedRows()[CriteriaTable.this.getSelectedRowCount() - 1];
            CriteriaTable.this.moveCriterionDown(var2, var3);
         }
      }

      private void insertAboveActionPerformed(ActionEvent var1) {
         CriteriaTable.this.insertNewCriterion(this.row, true);
      }

      private void insertBelowActionPerformed(ActionEvent var1) {
         CriteriaTable.this.insertNewCriterion(this.row, false);
      }

      private void deleteActionPerformed(ActionEvent var1) {
         CriteriaTable.this.removeCriterionAt(this.row);
      }

      private void ungroupActionPerformed(ActionEvent var1) {
         if (CriteriaTable.this.getSelectedRowCount() > 0) {
            int var2 = CriteriaTable.this.getSelectedRows()[0];
            int var3 = CriteriaTable.this.getSelectedRows()[CriteriaTable.this.getSelectedRowCount() - 1];
            CriteriaTable.this.ungroupCriterions(var2, var3);
         }
      }

      private void groupActionPerformed(ActionEvent var1) {
         if (CriteriaTable.this.getSelectedRowCount() > 0) {
            int var2 = CriteriaTable.this.getSelectedRows()[0];
            int var3 = CriteriaTable.this.getSelectedRows()[CriteriaTable.this.getSelectedRowCount() - 1];
            CriteriaTable.this.groupCriterions(var2, var3);
         }
      }

      private void enableDisableOptions() {
         int var1 = CriteriaTable.this.getSelectedRows()[0];
         int var2 = CriteriaTable.this.getSelectedRows()[CriteriaTable.this.getSelectedRowCount() - 1];
         if (CriteriaTable.this.getSelectedRowCount() < 1) {
            this.group.setEnabled(false);
            this.ungroup.setEnabled(false);
         } else {
            this.group.setEnabled(CriteriaTable.this.isValidToGroup(var1, var2));
            this.ungroup.setEnabled(CriteriaTable.this.isValidToUngroup(var1, var2));
         }

         if (CriteriaTable.this.getValueAt(this.row, 0) != null || CriteriaTable.this.getSelectedRowCount() > 1) {
            this.delete.setEnabled(false);
         } else if (CriteriaTable.this.getCriterionCount() <= 1) {
            this.delete.setEnabled(false);
         } else {
            this.delete.setEnabled(true);
         }

         if (CriteriaTable.this.getSelectedRowCount() > 1) {
            this.insertAbove.setEnabled(false);
            this.insertBelow.setEnabled(false);
         } else {
            this.insertAbove.setEnabled(true);
            this.insertBelow.setEnabled(true);
         }

         if (CriteriaTable.this.isAdvancedMode() && CriteriaTable.this.getSelectedRowCount() > 0) {
            if (CriteriaTable.this.isValidToGroup(var1, var2)) {
               if (var1 - 1 >= 0) {
                  this.moveUp.setEnabled(true);
               } else {
                  this.moveUp.setEnabled(false);
               }

               if (var2 + 1 < CriteriaTable.this.getRowCount()) {
                  this.moveDown.setEnabled(true);
               } else {
                  this.moveDown.setEnabled(false);
               }
            } else {
               this.moveUp.setEnabled(false);
               this.moveDown.setEnabled(false);
            }
         }
      }

      public void mouseClicked(MouseEvent var1) {
         this.column = CriteriaTable.this.columnAtPoint(new Point(var1.getX(), var1.getY()));
         this.row = CriteriaTable.this.rowAtPoint(new Point(var1.getX(), var1.getY()));
         Object var2 = CriteriaTable.this.getValueAt(this.row, 0);
         if (var2 != null) {
            if (var2.equals("GROUP_START_INDEX")) {
               CriteriaTable.this.group_start_row = this.row;
               CriteriaTable.this.group_end_row = CriteriaTable.this.findMatchingGroupEndIndex(this.row);
            } else if (var2.equals("GROUP_END_INDEX")) {
               CriteriaTable.this.group_end_row = this.row;
               CriteriaTable.this.group_start_row = CriteriaTable.this.findMatchingGroupStartIndex(this.row);
            }
         }

         CriteriaTable.this.repaint();
      }

      public void mouseReleased(MouseEvent var1) {
         this.column = CriteriaTable.this.columnAtPoint(new Point(var1.getX(), var1.getY()));
         this.row = CriteriaTable.this.rowAtPoint(new Point(var1.getX(), var1.getY()));
         if (CriteriaTable.this.isPopupEnabled()) {
            boolean var2 = false;

            for (int var3 = 0; var3 < CriteriaTable.this.getSelectedRowCount(); var3++) {
               if (this.row == CriteriaTable.this.getSelectedRows()[var3]) {
                  var2 = true;
                  break;
               }
            }

            if (!var2 && this.row >= 0) {
               CriteriaTable.this.setRowSelectionInterval(this.row, this.row);
            }

            if (var1.getButton() == 3 && CriteriaTable.this.getSelectedRowCount() > 0 && this.column == 0) {
               this.enableDisableOptions();
               this.popup.show(var1.getComponent(), var1.getX(), var1.getY());
            }
         }
      }

      // $VF: synthetic method
      static void access$100(CriteriaTable.RowHeaderRightClickHandler var0, ActionEvent var1) {
         var0.insertAboveActionPerformed(var1);
      }

      // $VF: synthetic method
      static void access$200(CriteriaTable.RowHeaderRightClickHandler var0, ActionEvent var1) {
         var0.insertBelowActionPerformed(var1);
      }

      // $VF: synthetic method
      static void access$300(CriteriaTable.RowHeaderRightClickHandler var0, ActionEvent var1) {
         var0.deleteActionPerformed(var1);
      }

      // $VF: synthetic method
      static void access$400(CriteriaTable.RowHeaderRightClickHandler var0, ActionEvent var1) {
         var0.groupActionPerformed(var1);
      }

      // $VF: synthetic method
      static void access$500(CriteriaTable.RowHeaderRightClickHandler var0, ActionEvent var1) {
         var0.ungroupActionPerformed(var1);
      }

      // $VF: synthetic method
      static void access$600(CriteriaTable.RowHeaderRightClickHandler var0, ActionEvent var1) {
         var0.moveUpActionPerformed(var1);
      }

      // $VF: synthetic method
      static void access$700(CriteriaTable.RowHeaderRightClickHandler var0, ActionEvent var1) {
         var0.moveDownActionPerformed(var1);
      }
   }
}
