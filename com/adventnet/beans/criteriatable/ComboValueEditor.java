package com.adventnet.beans.criteriatable;

import java.awt.Color;
import java.awt.Font;
import javax.swing.JComboBox;

public class ComboValueEditor extends JComboBox implements AttributeValueEditorComponent {
   public ComboValueEditor(Object[] var1) {
      for (int var2 = 0; var2 < var1.length; var2++) {
         this.addItem(var1[var2]);
      }

      this.setBackground(Color.white);
      Font var3 = this.getFont();
      Font var4 = new Font(var3.getName(), 0, var3.getSize());
      this.setFont(var4);
   }

   public Object getAttributeValue() {
      return this.getSelectedItem();
   }

   public void setAttributeValue(Object var1) {
      this.setSelectedItem(var1);
   }

   public void initializeComponent() {
      this.setSelectedIndex(0);
   }
}
