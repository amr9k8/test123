package com.adventnet.beans.criteriatable;

import java.awt.Component;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.util.ArrayList;
import javax.swing.DefaultCellEditor;
import javax.swing.JComboBox;
import javax.swing.JTable;

class CriteriaTableCellEditor extends DefaultCellEditor implements FocusListener, ActionListener {
   protected ComparatorsTable comparatorsByClassName = new ComparatorsTable();
   protected AttributeCellEditor attrCellEditor;
   private int column;

   public CriteriaTableCellEditor() {
      super(new JComboBox());
   }

   public void setAttributeCellEditor(AttributeCellEditor var1) {
      this.attrCellEditor = var1;
      this.attrCellEditor.addActionListener(this);
   }

   String[] getComparators(Attribute var1) {
      String[] var2 = var1.getComparators();
      if (var2 == null) {
         var2 = (String[])this.comparatorsByClassName.get(var1.getAttributeClass());
      }

      return var2;
   }

   ComparatorsTable getComparatorsTable() {
      return this.comparatorsByClassName;
   }

   public Component getTableCellEditorComponent(JTable var1, Object var2, boolean var3, int var4, int var5) {
      this.column = var5;
      JComboBox var6 = (JComboBox)super.getTableCellEditorComponent(var1, var2, var3, var4, var5);
      var6.setBackground(var1.getBackground());
      var6.setForeground(var1.getForeground());
      Font var7 = var6.getFont();
      Font var8 = new Font(var7.getName(), 0, var7.getSize());
      var6.setFont(var8);
      var6.removeAllItems();
      CriteriaTable var9 = (CriteriaTable)var1;
      AttributeModel var10 = var9.getAttributeModel();
      if (var5 == 1) {
         if (var1.getValueAt(var4, 0) != null) {
            if (var1.getValueAt(var4, 0).equals("GROUP_START_INDEX")) {
               var6.addItem("(");
            } else {
               var6.addItem(")");
            }

            for (int var11 = 0; var11 < var10.getGroupingElementsCount(); var11++) {
               var6.addItem(var10.getGroupingElement(var11));
            }
         } else {
            ArrayList var14 = new ArrayList();

            for (int var12 = 0; var12 < var10.getAttributeCount(); var12++) {
               Attribute var13 = var10.getAttribute(var12);
               var14.add(var13);
               var6.addItem(var13);
            }

            if (this.attrCellEditor != null) {
               return this.attrCellEditor.getAttributeCellEditorComponent(var1, var2, var3, var4, var5, var14.toArray(new Attribute[0]));
            }
         }
      } else if (var5 == 2) {
         Attribute var15 = (Attribute)var1.getValueAt(var4, 1);
         String[] var17 = this.getComparators(var15);
         if (var17 != null) {
            for (int var18 = 0; var18 < var17.length; var18++) {
               var6.addItem(var17[var18]);
            }
         }
      } else if (var5 == 4) {
         for (int var16 = 0; var16 < var10.getOperatorsCount(); var16++) {
            var6.addItem(var10.getOperator(var16));
         }
      }

      if (var2 != null) {
         var6.setSelectedItem(var2);
      }

      return var6;
   }

   public void focusGained(FocusEvent var1) {
   }

   public void focusLost(FocusEvent var1) {
      this.stopCellEditing();
   }

   public Object getCellEditorValue() {
      return this.column == 1 && this.attrCellEditor != null ? this.attrCellEditor.getCellEditorValue() : super.getCellEditorValue();
   }

   public void actionPerformed(ActionEvent var1) {
      this.stopCellEditing();
   }
}
