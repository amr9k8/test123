package com.adventnet.beans.treetable;

import com.adventnet.beans.xtable.SortColumn;
import java.text.Collator;
import java.util.Comparator;
import java.util.Locale;
import java.util.Vector;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreeNode;

public class DefaultTreeTableModelSorter implements TreeTableModelSorter {
   private Locale locale;
   private Comparator comparator = new DefaultTreeTableModelSorter.ColumnSorter();

   public void sort(TreeTableModel var1, Object var2, SortColumn[] var3, Locale var4, int var5, int var6) {
      this.locale = var4;
      Vector var7 = new Vector();
      int var8 = var1.getChildCount(var2);

      for (int var9 = var5; var9 < var6; var9++) {
         Object var10 = var1.getChild(var2, var9);
         var7.add(var10);
         TreeNode var11 = (TreeNode)var10;
         if (var11.getChildCount() > 0) {
            this.sort(var1, var11, var3, var4, 0, var11.getChildCount());
         }
      }

      this.performSort(var1, var7, var2, var3, var5, var6);
   }

   private void performSort(TreeTableModel var1, Vector var2, Object var3, SortColumn[] var4, int var5, int var6) {
      for (int var7 = 0; var7 < var4.length; var7++) {
         int var8 = -1;
         if (var7 > 0) {
            var8 = var4[var7 - 1].getColumnIndex();
         }

         int var9 = var4[var7].getColumnIndex();

         for (int var10 = 0; var10 < var2.size(); var10++) {
            for (int var11 = var10 + 1; var11 < var2.size(); var11++) {
               Object var12 = null;
               Object var13 = null;
               if (var8 != -1) {
                  Object var14 = var2.get(var10);
                  Object var15 = var2.get(var11);
                  var12 = var1.getValueAt(var14, var8);
                  var13 = var1.getValueAt(var15, var8);
               }

               if (this.comparator.compare(var12, var13) != 0) {
                  break;
               }

               Object var24 = var1.getValueAt(var2.get(var10), var9);
               Object var26 = var1.getValueAt(var2.get(var11), var9);
               if (this.comparator.compare(var24, var26) < 0) {
                  if (var4[var7].isAscending()) {
                     Object var16 = var2.get(var10);
                     var2.set(var10, var2.get(var11));
                     var2.set(var11, var16);
                  }
               } else if (this.comparator.compare(var24, var26) > 0 && !var4[var7].isAscending()) {
                  Object var27 = var2.get(var10);
                  var2.set(var10, var2.get(var11));
                  var2.set(var11, var27);
               }
            }
         }
      }

      DefaultMutableTreeNode var17 = (DefaultMutableTreeNode)var3;
      Vector var18 = new Vector();

      for (int var19 = var6; var19 < var17.getChildCount(); var19++) {
         var18.add(var17.getChildAt(var19));
      }

      for (int var20 = var17.getChildCount() - 1; var20 >= var5; var20--) {
         var17.remove(var20);
      }

      for (int var21 = 0; var21 < var2.size(); var21++) {
         DefaultMutableTreeNode var22 = (DefaultMutableTreeNode)var2.get(var21);
         var17.add(var22);
      }

      for (int var23 = 0; var23 < var18.size(); var23++) {
         DefaultMutableTreeNode var25 = (DefaultMutableTreeNode)var18.get(var23);
         var17.add(var25);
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
            if (DefaultTreeTableModelSorter.this.locale == null) {
               var3 = Collator.getInstance();
            } else {
               var3 = Collator.getInstance(DefaultTreeTableModelSorter.this.locale);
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
