package com.adventnet.beans.criteriatable;

import java.awt.Component;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.util.EventObject;
import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.event.CellEditorListener;
import javax.swing.event.ChangeEvent;
import javax.swing.event.EventListenerList;
import javax.swing.table.TableCellEditor;

class AttributeValueCellEditor implements ActionListener, TableCellEditor, FocusListener {
   protected EventListenerList listenerList;
   protected ChangeEvent changeEvent = new ChangeEvent(this);
   private JTextField tf = new JTextField();
   private AttributeValueEditorComponent component;
   private AttributeValueEditorComponentsTable valueEditorsByType = new AttributeValueEditorComponentsTable();
   // $VF: synthetic field
   static Class class$javax$swing$event$CellEditorListener;
   // $VF: synthetic field
   static Class class$java$lang$Object;

   public AttributeValueCellEditor() {
      this.listenerList = new EventListenerList();
   }

   AttributeValueEditorComponentsTable getAttributeValueEditorComponentsTable() {
      return this.valueEditorsByType;
   }

   protected void fireEditingStopped() {
      Object[] var2 = this.listenerList.getListenerList();

      for (int var3 = 0; var3 < var2.length; var3++) {
         if (var2[var3]
            == (
               class$javax$swing$event$CellEditorListener == null
                  ? (class$javax$swing$event$CellEditorListener = class$("javax.swing.event.CellEditorListener"))
                  : class$javax$swing$event$CellEditorListener
            )) {
            CellEditorListener var1 = (CellEditorListener)var2[var3 + 1];
            var1.editingStopped(this.changeEvent);
         }
      }
   }

   protected void fireEditingCanceled() {
      Object[] var2 = this.listenerList.getListenerList();

      for (int var3 = 0; var3 < var2.length; var3++) {
         if (var2[var3]
            == (
               class$javax$swing$event$CellEditorListener == null
                  ? (class$javax$swing$event$CellEditorListener = class$("javax.swing.event.CellEditorListener"))
                  : class$javax$swing$event$CellEditorListener
            )) {
            CellEditorListener var1 = (CellEditorListener)var2[var3 + 1];
            var1.editingCanceled(this.changeEvent);
         }
      }
   }

   public void addCellEditorListener(CellEditorListener var1) {
      this.listenerList
         .add(
            class$javax$swing$event$CellEditorListener == null
               ? (class$javax$swing$event$CellEditorListener = class$("javax.swing.event.CellEditorListener"))
               : class$javax$swing$event$CellEditorListener,
            var1
         );
   }

   public void cancelCellEditing() {
      this.fireEditingCanceled();
   }

   public Object getCellEditorValue() {
      return this.component == null ? this.tf.getText() : this.component.getAttributeValue();
   }

   private AttributeValueEditorComponent getEditor(Attribute var1) {
      AttributeValueEditorComponent var2 = var1.getValueEditorComponent();
      if (var2 == null) {
         var2 = (AttributeValueEditorComponent)this.valueEditorsByType.get(var1.getAttributeClass());
      }

      if (var2 == null) {
         var2 = (AttributeValueEditorComponent)this.valueEditorsByType
            .get(class$java$lang$Object == null ? (class$java$lang$Object = class$("java.lang.Object")) : class$java$lang$Object);
      }

      return var2;
   }

   public Component getTableCellEditorComponent(JTable var1, Object var2, boolean var3, int var4, int var5) {
      this.component = null;
      Object var6 = var1.getValueAt(var4, 1);
      if (var6 instanceof Attribute) {
         AttributeValueEditorComponent var7 = this.getEditor((Attribute)var6);
         if (var7 != null && var7 instanceof JComponent) {
            var7.addActionListener(this);
            if (var2 != null) {
               var7.setAttributeValue(var2);
            } else {
               var7.initializeComponent();
            }

            this.component = var7;
            return (Component)var7;
         }
      }

      if (var2 != null) {
         this.tf.setText(var2.toString());
      } else {
         this.tf.setText("");
      }

      return this.tf;
   }

   public boolean isCellEditable(EventObject var1) {
      return true;
   }

   public void removeCellEditorListener(CellEditorListener var1) {
      this.listenerList
         .remove(
            class$javax$swing$event$CellEditorListener == null
               ? (class$javax$swing$event$CellEditorListener = class$("javax.swing.event.CellEditorListener"))
               : class$javax$swing$event$CellEditorListener,
            var1
         );
   }

   public boolean shouldSelectCell(EventObject var1) {
      return true;
   }

   public boolean stopCellEditing() {
      this.fireEditingStopped();
      return true;
   }

   public void actionPerformed(ActionEvent var1) {
      this.stopCellEditing();
   }

   public void focusGained(FocusEvent var1) {
   }

   public void focusLost(FocusEvent var1) {
      this.stopCellEditing();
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
