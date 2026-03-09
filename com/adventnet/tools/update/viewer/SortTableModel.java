package com.adventnet.tools.update.viewer;

import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Collections;
import java.util.Comparator;
import java.util.Vector;
import javax.swing.JTable;
import javax.swing.event.TableModelEvent;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableColumnModel;

public class SortTableModel extends DefaultTableModel implements Comparator {
   protected int currentColumn;
   protected Vector stateVect;
   protected Integer one = new Integer(1);
   protected Integer minusOne = new Integer(-1);

   public SortTableModel(Vector data, Vector names) {
      super(data, names);
      this.stateVect = new Vector();

      for (int i = 0; i < names.size(); i++) {
         this.stateVect.add(i, new Integer(1));
      }
   }

   @Override
   public boolean isCellEditable(int rowIndex, int colIndex) {
      return false;
   }

   @Override
   public void addColumn(Object columnName) {
      super.addColumn(columnName);
      this.stateVect.add(this.one);
   }

   @Override
   public void addColumn(Object columnName, Object[] columnData) {
      super.addColumn(columnName, columnData);
      this.stateVect.add(this.one);
   }

   @Override
   public void addColumn(Object columnName, Vector columnData) {
      super.addColumn(columnName, columnData);
      this.stateVect.add(this.one);
   }

   @Override
   public int compare(Object v1, Object v2) {
      int ascending = (Integer)this.stateVect.get(this.currentColumn);
      if (v1 == null && v2 == null) {
         return 0;
      } else if (v2 == null) {
         return 1 * ascending;
      } else if (v1 == null) {
         return -1 * ascending;
      } else {
         Object firstObj = ((Vector)v1).get(this.currentColumn);
         Object secondObj = ((Vector)v2).get(this.currentColumn);
         if (firstObj == null && secondObj == null) {
            return 0;
         } else if (secondObj == null) {
            return 1 * ascending;
         } else if (firstObj == null) {
            return -1 * ascending;
         } else if (firstObj instanceof Number && secondObj instanceof Number) {
            Number n1 = (Number)firstObj;
            double d1 = n1.doubleValue();
            Number n2 = (Number)secondObj;
            double d2 = n2.doubleValue();
            if (d1 == d2) {
               return 0;
            } else {
               return d1 > d2 ? 1 * ascending : -1 * ascending;
            }
         } else if (firstObj instanceof Boolean && secondObj instanceof Boolean) {
            Boolean bool1 = (Boolean)firstObj;
            boolean b1 = bool1;
            Boolean bool2 = (Boolean)secondObj;
            boolean b2 = bool2;
            if (b1 == b2) {
               return 0;
            } else {
               return b1 ? 1 * ascending : -1 * ascending;
            }
         } else {
            if (firstObj instanceof Comparable && secondObj instanceof Comparable) {
               Comparable c1 = (Comparable)firstObj;
               Comparable c2 = (Comparable)secondObj;

               try {
                  return c1.compareTo(c2) * ascending;
               } catch (ClassCastException var12) {
               }
            }

            String s1 = firstObj.toString();
            String s2 = secondObj.toString();
            return s1.compareTo(s2) * ascending;
         }
      }
   }

   public void sort() {
      Collections.sort(this.dataVector, this);
      Integer val = (Integer)this.stateVect.get(this.currentColumn);
      this.stateVect.remove(this.currentColumn);
      if (val.equals(this.one)) {
         this.stateVect.add(this.currentColumn, this.minusOne);
      } else {
         this.stateVect.add(this.currentColumn, this.one);
      }
   }

   public void sortByColumn(int column) {
      this.currentColumn = column;
      this.sort();
      this.fireTableChanged(new TableModelEvent(this));
   }

   public void addMouseListenerToHeaderInTable(final JTable table) {
      table.setColumnSelectionAllowed(false);
      MouseAdapter listMouseListener = new MouseAdapter() {
         @Override
         public void mouseClicked(MouseEvent e) {
            TableColumnModel columnModel = table.getColumnModel();
            int viewColumn = columnModel.getColumnIndexAtX(e.getX());
            int column = table.convertColumnIndexToModel(viewColumn);
            if (e.getClickCount() == 1 && column != -1) {
               int shiftPressed = e.getModifiers() & 1;
               boolean ascending = shiftPressed == 0;
               SortTableModel.this.sortByColumn(column);
            }
         }
      };
      JTableHeader th = table.getTableHeader();
      th.addMouseListener(listMouseListener);
   }
}
