package com.adventnet.beans.criteriatable;

import java.awt.Component;
import java.awt.event.ActionListener;
import javax.swing.JTable;

public interface AttributeCellEditor {
   void addActionListener(ActionListener var1);

   void removeActionListener(ActionListener var1);

   Component getAttributeCellEditorComponent(JTable var1, Object var2, boolean var3, int var4, int var5, Attribute[] var6);

   Attribute getCellEditorValue();
}
