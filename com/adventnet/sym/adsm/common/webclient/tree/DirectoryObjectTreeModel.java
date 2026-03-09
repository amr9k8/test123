package com.adventnet.sym.adsm.common.webclient.tree;

import com.adventnet.sym.adsm.common.server.model.TreeObject;
import javax.swing.event.TreeModelListener;
import javax.swing.tree.TreeModel;
import javax.swing.tree.TreePath;

public class DirectoryObjectTreeModel implements TreeModel {
   public DirectoryObjectTreeNode rootNode = null;

   public DirectoryObjectTreeModel(TreeObject object) {
      this.rootNode = new DirectoryObjectTreeNode(object, null);
   }

   @Override
   public void addTreeModelListener(TreeModelListener treemodellistener) {
   }

   @Override
   public Object getChild(Object parent, int index) {
      return null;
   }

   @Override
   public int getChildCount(Object parent) {
      return 0;
   }

   @Override
   public int getIndexOfChild(Object parent, Object child) {
      return 0;
   }

   @Override
   public Object getRoot() {
      return this.rootNode;
   }

   @Override
   public boolean isLeaf(Object node) {
      return false;
   }

   @Override
   public void removeTreeModelListener(TreeModelListener treemodellistener) {
   }

   @Override
   public void valueForPathChanged(TreePath treepath, Object obj) {
   }
}
