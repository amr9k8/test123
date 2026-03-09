package com.adventnet.tools.update.installer;

import javax.swing.table.DefaultTableModel;

public class NonEditableTableModel extends DefaultTableModel {
   public NonEditableTableModel(int row, int column) {
      super(row, column);
   }

   public NonEditableTableModel(String[] headers, int row) {
      super(headers, row);
   }

   @Override
   public boolean isCellEditable(int rowIndex, int columnIndex) {
      return columnIndex != 1;
   }
}
