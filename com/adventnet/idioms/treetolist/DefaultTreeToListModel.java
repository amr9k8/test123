package com.adventnet.idioms.treetolist;

import javax.swing.DefaultListModel;
import javax.swing.event.ListDataListener;
import javax.swing.tree.TreeNode;

public class DefaultTreeToListModel implements TreeToListModel {
   private DefaultListModel listModel = null;

   public DefaultTreeToListModel() {
      this.listModel = new DefaultListModel();
   }

   public void setListModel(DefaultListModel var1) {
      this.clearAll();
      this.listModel = var1;
   }

   public DefaultListModel getListModel() {
      return this.listModel;
   }

   public void addOption(TreeNode var1) {
      if (var1 != null && this.isNodeAddable(var1) && !this.isNodeAdded(var1)) {
         this.listModel.addElement(this.getObjectToAdd(var1));
      }
   }

   public void removeOption(Object var1) {
      this.listModel.removeElement(var1);
   }

   public boolean isNodeAdded(TreeNode var1) {
      return this.listModel.contains(this.getObjectToAdd(var1));
   }

   public void clearAll() {
      this.listModel.removeAllElements();
   }

   public void addListDataListener(ListDataListener var1) {
      this.listModel.addListDataListener(var1);
   }

   public void removeListDataListener(ListDataListener var1) {
      this.listModel.removeListDataListener(var1);
   }

   public String getNameForNode(TreeNode var1) {
      return var1.toString();
   }

   public Object getObjectToAdd(TreeNode var1) {
      return var1;
   }

   public boolean isNodeAddable(TreeNode var1) {
      return !this.isNodeAdded(var1);
   }
}
