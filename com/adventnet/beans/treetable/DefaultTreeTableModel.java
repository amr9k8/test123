package com.adventnet.beans.treetable;

import com.adventnet.beans.xtable.ModelException;
import com.adventnet.beans.xtable.SortColumn;
import java.io.Serializable;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import javax.swing.tree.MutableTreeNode;
import javax.swing.tree.TreeNode;
import javax.swing.tree.TreePath;

public class DefaultTreeTableModel extends AbstractTreeTableModel implements Serializable {
   private String[] columnNames;
   private String[] methodNames;
   private String[] setterMethodNames;
   private Class[] cTypes;
   private TreeTableModelSorter sorter;
   private SortColumn[] modelSortedCols;
   private SortColumn[] viewSortedCols;
   // $VF: synthetic field
   static Class class$java$lang$String;

   public DefaultTreeTableModel(TreeNode var1, String[] var2, String[] var3, String[] var4, Class[] var5) {
      super(var1);
      this.columnNames = var2;
      this.methodNames = var3;
      this.setterMethodNames = var4;
      this.cTypes = var5;
      this.init();
   }

   private void init() {
      this.sorter = new DefaultTreeTableModelSorter();
   }

   public void setTreeTableModelSorter(TreeTableModelSorter var1) {
      this.sorter = var1;
   }

   public TreeTableModelSorter getTreeTableModelSorter() {
      return this.sorter;
   }

   public int getChildCount(Object var1) {
      return var1 != null ? ((TreeNode)var1).getChildCount() : -1;
   }

   public Object getChild(Object var1, int var2) {
      return ((TreeNode)var1).getChildAt(var2);
   }

   public boolean isLeaf(Object var1) {
      return ((TreeNode)var1).isLeaf();
   }

   public int getColumnCount() {
      return this.columnNames.length;
   }

   public String getColumnName(int var1) {
      return this.cTypes != null && var1 >= 0 && var1 < this.cTypes.length ? this.columnNames[var1] : null;
   }

   public Class getColumnClass(int var1) {
      return this.cTypes != null && var1 >= 0 && var1 < this.cTypes.length ? this.cTypes[var1] : null;
   }

   public Object getValueAt(Object var1, int var2) {
      Method var3 = null;

      try {
         var3 = var1.getClass().getMethod(this.methodNames[var2], null);
         if (var3 != null) {
            return var3.invoke(var1, null);
         }
      } catch (Throwable var5) {
         new NoSuchMethodException(" The Method " + var3 + " is un invokable.");
      }

      return null;
   }

   public boolean isCellEditable(Object var1, int var2) {
      return ((TreeNode)var1).equals(this.root) ? false : this.setterMethodNames != null && this.setterMethodNames[var2] != null;
   }

   public void setValueAt(Object var1, Object var2, int var3) {
      boolean var4 = false;

      try {
         Method[] var5 = var2.getClass().getMethods();

         for (int var6 = var5.length - 1; var6 >= 0; var6--) {
            if (var5[var6].getName().equals(this.setterMethodNames[var3])
               && var5[var6].getParameterTypes() != null
               && var5[var6].getParameterTypes().length == 1) {
               Class var7 = var5[var6].getParameterTypes()[0];
               if (!var7.isInstance(var1)) {
                  if (var1 instanceof String && ((String)var1).length() == 0) {
                     var1 = null;
                  } else {
                     Constructor var8 = var7.getConstructor(
                        class$java$lang$String == null ? (class$java$lang$String = class$("java.lang.String")) : class$java$lang$String
                     );
                     if (var8 != null) {
                        var1 = var8.newInstance(var1);
                     } else {
                        var1 = null;
                     }
                  }
               }

               var5[var6].invoke(var2, var1);
               var4 = true;
               break;
            }
         }
      } catch (Throwable var9) {
         System.out.println("The object" + var1 + " is unable to set for the " + var2 + " at the column index " + var3);
      }

      if (var4) {
         TreeNode var10 = ((TreeNode)var2).getParent();
         this.fireTreeNodesChanged(this, this.getPathToRoot(var10), new int[]{this.getIndexOfChild(var10, var2)}, new Object[]{var2});
      }
   }

   public TreeNode[] getPathToRoot(TreeNode var1) {
      return this.getPathToRoot(var1, 0);
   }

   private TreeNode[] getPathToRoot(TreeNode var1, int var2) {
      TreeNode[] var3;
      if (var1 == null) {
         if (var2 == 0) {
            return null;
         }

         var3 = new TreeNode[var2];
      } else {
         var2++;
         if (var1 == this.root) {
            var3 = new TreeNode[var2];
         } else {
            var3 = this.getPathToRoot(var1.getParent(), var2);
         }

         var3[var3.length - var2] = var1;
      }

      return var3;
   }

   public void removeNodeFromParent(TreeNode var1) {
      MutableTreeNode var2 = (MutableTreeNode)var1.getParent();
      if (var2 == null) {
         throw new IllegalArgumentException("node does not have a parent.");
      } else {
         int[] var3 = new int[1];
         Object[] var4 = new Object[1];
         var3[0] = var2.getIndex(var1);
         var2.remove(var3[0]);
         var4[0] = var1;
         this.nodesWereRemoved(var2, var3, var4);
      }
   }

   public void nodesWereRemoved(TreeNode var1, int[] var2, Object[] var3) {
      if (var1 != null && var2 != null) {
         this.fireTreeNodesRemoved(this, this.getPathToRoot(var1), var2, var3);
      }
   }

   public void valueForPathChanged(TreePath var1, Object var2) {
      MutableTreeNode var3 = (MutableTreeNode)var1.getLastPathComponent();
      var3.setUserObject(var2);
      this.nodeChanged(var3);
   }

   public void nodeChanged(TreeNode var1) {
      if (this.listenerList != null && var1 != null) {
         TreeNode var2 = var1.getParent();
         if (var2 != null) {
            int var3 = var2.getIndex(var1);
            if (var3 != -1) {
               int[] var4 = new int[]{var3};
               this.nodesChanged(var2, var4);
            }
         } else if (var1 == this.getRoot()) {
            this.nodesChanged(var1, null);
         }
      }
   }

   public void nodesChanged(TreeNode var1, int[] var2) {
      if (var1 != null) {
         if (var2 != null) {
            int var3 = var2.length;
            if (var3 > 0) {
               Object[] var4 = new Object[var3];

               for (int var5 = 0; var5 < var3; var5++) {
                  var4[var5] = var1.getChildAt(var2[var5]);
                  this.fireTreeNodesChanged(this, this.getPathToRoot(var1), var2, var4);
               }
            }
         } else if (var1 == this.getRoot()) {
            this.fireTreeNodesChanged(this, this.getPathToRoot(var1), null, null);
         }
      }
   }

   public void reload(TreeNode var1) {
      if (var1 != null) {
         this.fireTreeStructureChanged(this, this.getPathToRoot(var1), null, null);
      }
   }

   public void insertNodeInto(MutableTreeNode var1, MutableTreeNode var2, int var3) {
      var2.insert(var1, var3);
      int[] var4 = new int[]{var3};
      this.nodesWereInserted(var2, var4);
   }

   public void nodesWereInserted(TreeNode var1, int[] var2) {
      if (this.listenerList != null && var1 != null && var2 != null && var2.length > 0) {
         int var3 = var2.length;
         Object[] var4 = new Object[var3];

         for (int var5 = 0; var5 < var3; var5++) {
            var4[var5] = var1.getChildAt(var2[var5]);
         }

         this.fireTreeNodesInserted(this, this.getPathToRoot(var1), var2, var4);
      }
   }

   public void sortModel(Object var1, SortColumn[] var2) throws ModelException {
      this.modelSortedCols = var2;
      if (var2 != null) {
         this.sorter.sort(this, var1, var2, null, 0, ((TreeNode)var1).getChildCount());
      }
   }

   public SortColumn[] getModelSortedColumns() {
      return this.modelSortedCols;
   }

   public void sortView(Object var1, SortColumn[] var2) throws ModelException {
      this.viewSortedCols = var2;
      if (var2 != null) {
         this.sorter.sort(this, var1, var2, null, 0, ((TreeNode)var1).getChildCount());
      }
   }

   public SortColumn[] getViewSortedColumns() {
      return this.viewSortedCols;
   }

   // $VF: synthetic method
   static Class class$(String var0) {
      try {
         return Class.forName(var0);
      } catch (ClassNotFoundException var2) {
         throw new NoClassDefFoundError(var2.getMessage());
      }
   }
}
