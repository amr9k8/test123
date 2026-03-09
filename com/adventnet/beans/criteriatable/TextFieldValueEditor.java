package com.adventnet.beans.criteriatable;

import javax.swing.JTextField;
import javax.swing.text.Document;

public class TextFieldValueEditor extends JTextField implements AttributeValueEditorComponent {
   public TextFieldValueEditor() {
   }

   public TextFieldValueEditor(Document var1) {
      this.setDocument(var1);
   }

   public Object getAttributeValue() {
      return this.getText();
   }

   public void setAttributeValue(Object var1) {
      this.setText(var1.toString());
   }

   public void initializeComponent() {
      this.setText("");
   }
}
