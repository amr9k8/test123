package com.adventnet.idioms.treetolist;

import javax.swing.DefaultListModel;
import javax.swing.tree.TreeNode;

public interface TreeToListModel {
   boolean isNodeAddable(TreeNode var1);

   Object getObjectToAdd(TreeNode var1);

   String getNameForNode(TreeNode var1);

   DefaultListModel getListModel();

   void addOption(TreeNode var1);

   void removeOption(Object var1);
}
