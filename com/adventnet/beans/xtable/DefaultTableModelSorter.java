package com.adventnet.beans.xtable;

import java.text.Collator;
import java.util.Comparator;
import java.util.Locale;
import java.util.Vector;
import javax.swing.table.TableModel;

public class DefaultTableModelSorter implements TableModelSorter {
   private int pKey = -1;
   private int sKey = 0;
   private XTable xt;
   private Comparator comparator = new DefaultTableModelSorter.ColumnSorter();
   public Locale locale;

   public TableModel sortView(TableModel var1, SortColumn[] var2, Locale var3) {
      Vector var4 = new Vector(0);

      for (int var5 = 0; var5 < var1.getRowCount(); var5++) {
         Vector var6 = new Vector(1);

         for (int var7 = 0; var7 < var1.getColumnCount(); var7++) {
            var6.add(var1.getValueAt(var5, var7));
         }

         var4.add(var6);
      }

      this.sort(var4, var2);

      for (int var8 = 0; var8 < var1.getRowCount(); var8++) {
         for (int var9 = 0; var9 < var1.getColumnCount(); var9++) {
            var1.setValueAt(((Vector)var4.get(var8)).get(var9), var8, var9);
         }
      }

      return var1;
   }

   public TableModel sortModel(TableModel var1, SortColumn[] var2, Locale var3) {
      Vector var4 = new Vector(0);

      for (int var5 = 0; var5 < var1.getRowCount(); var5++) {
         Vector var6 = new Vector(1);

         for (int var7 = 0; var7 < var1.getColumnCount(); var7++) {
            var6.add(var1.getValueAt(var5, var7));
         }

         var4.add(var6);
      }

      this.sort(var4, var2);

      for (int var8 = 0; var8 < var1.getRowCount(); var8++) {
         for (int var9 = 0; var9 < var1.getColumnCount(); var9++) {
            var1.setValueAt(((Vector)var4.get(var8)).get(var9), var8, var9);
         }
      }

      return var1;
   }

   private void sort(Vector var1, SortColumn[] var2) {
      for (int var3 = 0; var3 < var2.length; var3++) {
         int var4 = -1;
         if (var3 > 0) {
            var4 = var2[var3 - 1].getColumnIndex();
         }

         int var5 = var2[var3].getColumnIndex();

         for (int var6 = 0; var6 < var1.size(); var6++) {
            for (int var7 = var6 + 1; var7 < var1.size(); var7++) {
               Object var8 = null;
               Object var9 = null;
               if (var4 != -1) {
                  var8 = ((Vector)var1.get(var6)).get(var4);
                  var9 = ((Vector)var1.get(var7)).get(var4);
               }

               if (this.comparator.compare(var8, var9) != 0) {
                  break;
               }

               Object var10 = ((Vector)var1.get(var6)).get(var5);
               Object var11 = ((Vector)var1.get(var7)).get(var5);
               if (this.comparator.compare(var10, var11) < 0) {
                  if (var2[var3].isAscending()) {
                     Object var12 = var1.get(var6);
                     var1.set(var6, var1.get(var7));
                     var1.set(var7, var12);
                  }
               } else if (this.comparator.compare(var10, var11) > 0 && !var2[var3].isAscending()) {
                  Object var13 = var1.get(var6);
                  var1.set(var6, var1.get(var7));
                  var1.set(var7, var13);
               }
            }
         }
      }
   }

   public class ColumnSorter implements Comparator {
      private int prevSortColumn;
      private int sortCol;
      boolean ascending;
      int baseCol;

      public int compare(Object var1, Object var2) {
         if (var1 instanceof String && ((String)var1).length() == 0) {
            var1 = null;
         }

         if (var2 instanceof String && ((String)var2).length() == 0) {
            var2 = null;
         }

         if (var1 == null && var2 == null) {
            return 0;
         } else if (var1 == null) {
            return 1;
         } else if (var2 == null) {
            return -1;
         } else {
            Object var3 = null;
            if (DefaultTableModelSorter.this.locale == null) {
               var3 = Collator.getInstance();
            } else {
               var3 = Collator.getInstance(DefaultTableModelSorter.this.locale);
            }

            if (!(var1 instanceof String) || !(var2 instanceof String)) {
               String var4 = var1.getClass().getName();
               String var5 = var2.getClass().getName();
               if (var1 instanceof Comparable && var2 instanceof Comparable && var4.equals(var5)) {
                  return this.ascending ? ((Comparable)var1).compareTo(var2) : ((Comparable)var2).compareTo(var1);
               } else {
                  return this.ascending ? var3.compare(var1.toString(), var2.toString()) : var3.compare(var2.toString(), var1.toString());
               }
            } else {
               return this.ascending ? var3.compare(var1, var2) : var3.compare(var2, var1);
            }
         }
      }
   }
}
