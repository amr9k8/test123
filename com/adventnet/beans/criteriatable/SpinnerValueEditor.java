package com.adventnet.beans.criteriatable;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Date;
import java.util.Vector;
import javax.swing.JSpinner;
import javax.swing.SpinnerDateModel;
import javax.swing.SpinnerModel;
import javax.swing.JSpinner.DefaultEditor;

public class SpinnerValueEditor extends JSpinner implements AttributeValueEditorComponent {
   Vector listeners;

   public SpinnerValueEditor(SpinnerModel var1) {
      this.setModel(var1);
      this.listeners = new Vector(1);
      ((DefaultEditor)this.getEditor()).getTextField().addActionListener(new SpinnerValueEditor$1(this));
   }

   public Object getAttributeValue() {
      return this.getValue();
   }

   public void setAttributeValue(Object var1) {
      this.setValue(var1);
   }

   protected void fireActionEvent() {
      ActionEvent var1 = new ActionEvent(this, 1001, null);

      for (int var2 = 0; var2 < this.listeners.size(); var2++) {
         ((ActionListener)this.listeners.elementAt(var2)).actionPerformed(var1);
      }
   }

   public void addActionListener(ActionListener var1) {
      this.listeners.add(var1);
   }

   public void removeActionListener(ActionListener var1) {
      this.listeners.remove(var1);
   }

   public void initializeComponent() {
      if (this.getModel() instanceof SpinnerDateModel) {
         this.setValue(new Date());
      }
   }
}
