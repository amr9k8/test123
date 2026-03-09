package com.adventnet.beans.criteriatable;

import java.awt.event.ActionListener;

public interface AttributeValueEditorComponent {
   void setAttributeValue(Object var1);

   Object getAttributeValue();

   void initializeComponent();

   void addActionListener(ActionListener var1);

   void removeActionListener(ActionListener var1);
}
