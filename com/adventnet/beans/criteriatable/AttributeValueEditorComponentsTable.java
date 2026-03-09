package com.adventnet.beans.criteriatable;

import com.adventnet.beans.utils.JTextFieldFilter;
import java.util.Hashtable;
import javax.swing.SpinnerDateModel;

public class AttributeValueEditorComponentsTable extends Hashtable {
   public AttributeValueEditorComponentsTable() {
      ComboValueEditor var1 = new ComboValueEditor(new Object[]{Boolean.TRUE, Boolean.FALSE});
      SpinnerValueEditor var2 = new SpinnerValueEditor(new SpinnerDateModel());
      TextFieldValueEditor var3 = new TextFieldValueEditor();
      TextFieldValueEditor var4 = new TextFieldValueEditor(new JTextFieldFilter("0123456789"));
      TextFieldValueEditor var5 = new TextFieldValueEditor(new JTextFieldFilter("0123456789."));
      this.put(Attribute.STRING_TYPE, var3);
      this.put(Attribute.BOOLEAN_TYPE, var1);
      this.put(Attribute.INTEGER_TYPE, var4);
      this.put(Attribute.LONG_TYPE, var4);
      this.put(Attribute.FLOAT_TYPE, var5);
      this.put(Attribute.DOUBLE_TYPE, var5);
      this.put(Attribute.DATE_TYPE, var2);
      this.put(Attribute.OBJECT_TYPE, var2);
   }

   public void setDefaultEditorForType(Class var1, AttributeValueEditorComponent var2) {
      if (var1 != null && var2 != null) {
         this.put(var1, var2);
      }
   }

   public AttributeValueEditorComponent getDefaultEditorForType(Class var1) {
      return (AttributeValueEditorComponent)this.get(var1);
   }
}
